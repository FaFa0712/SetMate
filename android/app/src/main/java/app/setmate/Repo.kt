package app.setmate

import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

// Firebase access. Writes exactly the same documents as the web app
// (public/firebase.js), so firestore.rules apply unchanged.

data class Account(val uid: String, val email: String, val username: String, val me: Map<String, Any?>)
data class Post(
    val id: String, val uid: String, val name: String, val handle: String, val color: String,
    val title: String, val ex: List<String>, val good: String, val avoid: List<String>,
    val at: Long, val rx: Map<String, List<String>>, val cc: Long,
)
data class Comment(val n: String, val t: String, val k: Boolean, val at: Long)
data class Person(val uid: String, val n: String, val u: String, val c: String, val chW: String = "")
data class Request(val from: String, val to: String, val fromN: String, val fromU: String, val fromC: String, val toN: String, val toU: String, val toC: String)
data class Entry(val id: String, val meal: String, val name: String, val qty: Double, val unit: String, val kcal: Double, val p: Double, val c: Double, val f: Double, val at: Long)

object Repo {
    private val auth get() = Firebase.auth
    private val db get() = Firebase.firestore
    private const val PAGE = 25L
    fun uid(): String = auth.currentUser?.uid ?: throw Oops("Please log in")
    val signedIn get() = auth.currentUser != null

    class Oops(msg: String) : Exception(msg)

    /** Friendly text for any Firebase error. */
    fun friendly(e: Throwable): String = when (e) {
        is Oops -> e.message ?: "Something went wrong"
        is FirebaseAuthWeakPasswordException -> "Password needs at least 8 characters"
        is FirebaseAuthUserCollisionException -> "That email already has an account"
        is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException -> "Wrong email or password"
        is FirebaseNetworkException -> "No connection. Check your internet and try again"
        is FirebaseFirestoreException -> if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) "You don’t have permission to do that" else "No connection. Check your internet and try again"
        else -> e.message ?: "Something went wrong"
    }

    // Waits up to 2 s for the server; offline the write stays queued on the phone
    // and is sent later. Returns true when it is still waiting to sync.
    private suspend fun commit(t: Task<*>): Boolean = withTimeoutOrNull(2000) { t.await(); false } ?: true

    private val backHere = ActionCodeSettings.newBuilder().setUrl("https://setmate.web.app/").build()

    // ---- Accounts ----
    private fun checkUsername(u: String): String {
        val name = u.trim().removePrefix("@")
        if (!USERNAME.matches(name)) throw Oops("Username needs 3–24 letters, numbers, dots or underscores")
        return name
    }

    private suspend fun createAccountDocs(uid: String, email: String, username: String) {
        val nameRef = db.collection("usernames").document(username.lowercase())
        db.runTransaction { tx ->
            if (tx.get(nameRef).exists()) throw Oops("That username is taken")
            tx.set(nameRef, mapOf("uid" to uid))
            tx.set(db.collection("users").document(uid), mapOf(
                "username" to username, "email" to email, "createdAt" to FieldValue.serverTimestamp(),
                "me" to mapOf("name" to "", "handle" to "@$username"), "posts" to emptyList<Any>(),
            ))
            tx.set(db.collection("profiles").document(uid), publicCard(username, "", uid))
        }.await()
    }

    suspend fun register(email: String, username: String, password: String) {
        val name = checkUsername(username)
        if (password.length < 8) throw Oops("Password needs at least 8 characters")
        if (db.collection("usernames").document(name.lowercase()).get().await().exists()) throw Oops("That username is taken")
        val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user!!
        try {
            createAccountDocs(user.uid, user.email ?: email.trim(), name)
        } catch (e: Exception) {
            runCatching { user.delete().await() } // if this fails too, "finish setup" picks it up
            throw e
        }
    }

    suspend fun finishSetup(username: String) {
        val u = auth.currentUser ?: throw Oops("Please log in")
        createAccountDocs(u.uid, u.email ?: "", checkUsername(username))
    }

    suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun logout() = auth.signOut()
    suspend fun resetPassword(email: String) { auth.sendPasswordResetEmail(email.trim(), backHere).await() }

    /** Logs out here too when the login was cancelled elsewhere (password changed, account deleted). */
    suspend fun checkSession() {
        val u = auth.currentUser ?: return
        try { u.getIdToken(true).await() } catch (e: FirebaseAuthInvalidUserException) { auth.signOut() } catch (_: Exception) {}
    }

    suspend fun load(): Account {
        val u = auth.currentUser ?: throw Oops("Please log in")
        val d = db.collection("users").document(u.uid).get().await()
        @Suppress("UNCHECKED_CAST")
        return Account(u.uid, u.email ?: "", d.getString("username") ?: "", (d.get("me") as? Map<String, Any?>) ?: emptyMap())
    }

    /** Saves profile fields like "name" or "m.weight" without touching the rest. */
    suspend fun saveMe(fields: Map<String, Any?>) {
        val upd = HashMap<String, Any?>()
        fields.forEach { (k, v) -> upd["me.$k"] = v }
        upd["updatedAt"] = FieldValue.serverTimestamp()
        commit(db.collection("users").document(uid()).update(upd))
    }

    suspend fun savePublic(username: String, name: String, chW: String) {
        commit(db.collection("profiles").document(uid()).set(publicCard(username, name, uid(), chW)))
    }

    suspend fun changePassword(current: String, next: String) {
        if (next.length < 8) throw Oops("New password needs at least 8 characters")
        val u = auth.currentUser ?: throw Oops("Please log in")
        u.reauthenticate(EmailAuthProvider.getCredential(u.email ?: "", current)).await()
        u.updatePassword(next).await()
    }

    // ---- Shared feed ----
    @Suppress("UNCHECKED_CAST")
    private fun toPost(d: DocumentSnapshot): Post {
        val a = d.get("author") as? Map<String, Any?> ?: emptyMap()
        return Post(
            d.id, d.getString("uid") ?: "", a["n"] as? String ?: "", a["u"] as? String ?: "", a["c"] as? String ?: "#8B5CF6",
            d.getString("title") ?: "", (d.get("ex") as? List<String>) ?: emptyList(), d.getString("good") ?: "",
            (d.get("avoid") as? List<String>) ?: emptyList(), d.getLong("at") ?: 0,
            (d.get("rx") as? Map<String, List<String>>) ?: emptyMap(), d.getLong("cc") ?: 0,
        )
    }

    suspend fun feed(after: DocumentSnapshot?): Triple<List<Post>, DocumentSnapshot?, Boolean> {
        var q = db.collection("posts").orderBy("at", Query.Direction.DESCENDING).limit(PAGE)
        if (after != null) q = q.startAfter(after)
        val s = q.get().await()
        return Triple(s.documents.map(::toPost), s.documents.lastOrNull(), s.size().toLong() == PAGE)
    }

    suspend fun myPosts(): List<Post> =
        db.collection("posts").whereEqualTo("uid", uid()).get().await().documents.map(::toPost).sortedByDescending { it.at }

    suspend fun createPost(author: Map<String, String>, title: String, ex: List<String>, good: String, avoid: List<String>): Boolean {
        val ref = db.collection("posts").document()
        return commit(ref.set(mapOf(
            "uid" to uid(), "author" to author, "title" to title.take(60), "ex" to ex.take(30).map { it.take(80) },
            "good" to good.take(300), "avoid" to avoid.take(8), "at" to System.currentTimeMillis(),
            "createdAt" to FieldValue.serverTimestamp(), "rx" to emptyMap<String, Any>(), "cc" to 0,
        )))
    }

    suspend fun deletePost(id: String) {
        val cs = db.collection("posts").document(id).collection("comments").get().await()
        cs.documents.forEach { it.reference.delete().await() }
        db.collection("posts").document(id).delete().await()
    }

    suspend fun react(id: String, list: List<String>) {
        commit(db.collection("posts").document(id).update(FieldPath.of("rx", uid()), if (list.isEmpty()) FieldValue.delete() else list))
    }

    suspend fun comments(id: String): List<Comment> =
        db.collection("posts").document(id).collection("comments").orderBy("at").get().await().documents.map {
            Comment(it.getString("n") ?: "", it.getString("t") ?: "", it.getBoolean("k") ?: false, it.getLong("at") ?: 0)
        }

    suspend fun addComment(id: String, n: String, t: String, k: Boolean = false): Boolean {
        val post = db.collection("posts").document(id)
        val b = db.batch()
        b.set(post.collection("comments").document(), mapOf("uid" to uid(), "n" to n.take(40), "t" to t.take(2000), "k" to k, "at" to System.currentTimeMillis()))
        b.update(post, "cc", FieldValue.increment(1))
        return commit(b.commit())
    }

    // ---- Food log ----
    suspend fun food(day: String): List<Entry> =
        db.collection("users").document(uid()).collection("food").whereEqualTo("day", day).get().await().documents.map {
            Entry(it.id, it.getString("meal") ?: "snack", it.getString("name") ?: "", it.getDouble("qty") ?: 0.0, it.getString("unit") ?: "g",
                it.getDouble("kcal") ?: 0.0, it.getDouble("protein") ?: 0.0, it.getDouble("carbs") ?: 0.0, it.getDouble("fat") ?: 0.0, it.getLong("at") ?: 0)
        }.sortedBy { it.at }

    suspend fun addFood(day: String, meal: String, portion: Map<String, Any>): Boolean =
        commit(db.collection("users").document(uid()).collection("food").document()
            .set(portion + mapOf("day" to day, "meal" to meal, "at" to System.currentTimeMillis())))

    suspend fun removeFood(id: String) { commit(db.collection("users").document(uid()).collection("food").document(id).delete()) }

    // ---- Buddies ----
    private fun toPerson(d: DocumentSnapshot) =
        Person(d.id, d.getString("n") ?: "", d.getString("u") ?: "", d.getString("c") ?: "#8B5CF6", d.getString("chW") ?: "")

    suspend fun searchPeople(q: String): List<Person> {
        val s = q.trim().lowercase().removePrefix("@")
        if (s.length < 2) return emptyList()
        val col = db.collection("profiles")
        val snap = if (s.contains(' ')) col.whereGreaterThanOrEqualTo("nl", s).whereLessThanOrEqualTo("nl", s + "").limit(15).get().await()
        else col.whereArrayContains("kw", s.take(15)).limit(15).get().await()
        return snap.documents.filter { it.id != uid() }.map(::toPerson)
    }

    private fun toRequest(d: DocumentSnapshot) = Request(
        d.getString("from") ?: "", d.getString("to") ?: "", d.getString("fromN") ?: "", d.getString("fromU") ?: "", d.getString("fromC") ?: "#8B5CF6",
        d.getString("toN") ?: "", d.getString("toU") ?: "", d.getString("toC") ?: "#8B5CF6",
    )

    suspend fun requests(): Pair<List<Request>, List<Request>> {
        val col = db.collection("buddyRequests")
        return col.whereEqualTo("to", uid()).get().await().documents.map(::toRequest) to
            col.whereEqualTo("from", uid()).get().await().documents.map(::toRequest)
    }

    suspend fun sendRequest(p: Person, me: Person) {
        commit(db.collection("buddyRequests").document("${uid()}_${p.uid}").set(mapOf(
            "from" to uid(), "to" to p.uid, "fromN" to me.n, "fromU" to me.u, "fromC" to me.c,
            "toN" to p.n, "toU" to p.u, "toC" to p.c, "at" to System.currentTimeMillis(),
        )))
    }

    suspend fun cancelRequest(to: String) { commit(db.collection("buddyRequests").document("${uid()}_$to").delete()) }
    suspend fun declineRequest(from: String) { commit(db.collection("buddyRequests").document("${from}_${uid()}").delete()) }

    private fun pairId(a: String, b: String) = if (a < b) "${a}_$b" else "${b}_$a"

    suspend fun acceptRequest(from: String, alsoSent: Boolean) {
        val me = uid()
        val b = db.batch()
        b.set(db.collection("buddies").document(pairId(from, me)), mapOf("members" to listOf(from, me).sorted(), "since" to System.currentTimeMillis()))
        b.delete(db.collection("buddyRequests").document("${from}_$me"))
        if (alsoSent) b.delete(db.collection("buddyRequests").document("${me}_$from"))
        commit(b.commit())
    }

    suspend fun removeBuddy(other: String) { commit(db.collection("buddies").document(pairId(other, uid())).delete()) }

    suspend fun buddies(): List<Person> {
        val me = uid()
        val ids = db.collection("buddies").whereArrayContains("members", me).get().await().documents
            .mapNotNull { d -> (d.get("members") as? List<*>)?.firstOrNull { it != me } as? String }
        return ids.mapNotNull { id -> db.collection("profiles").document(id).get().await().takeIf { it.exists() }?.let(::toPerson) }
    }

    /** Days a person checked in (your own: all; a buddy: only the ones they share). */
    suspend fun checkinDays(owner: String): List<String> {
        val col = db.collection("users").document(owner).collection("checkins")
        val q = if (owner == uid()) col else col.whereEqualTo("sh", true)
        return q.get().await().documents.map { it.id }
    }

    // ---- Delete account: the same clean-up as the web app ----
    suspend fun deleteAccount(password: String) {
        val u = auth.currentUser ?: throw Oops("Please log in")
        u.reauthenticate(EmailAuthProvider.getCredential(u.email ?: "", password)).await()
        val me = u.uid
        val userDoc = db.collection("users").document(me)
        val username = userDoc.get().await().getString("username")
        for (ck in userDoc.collection("checkins").get().await().documents)
            ck.reference.collection("replies").get().await().documents.forEach { it.reference.delete().await() }
        db.collectionGroup("replies").whereEqualTo("uid", me).get().await().documents.forEach { it.reference.delete().await() }
        val reqs = db.collection("buddyRequests")
        (reqs.whereEqualTo("to", me).get().await().documents + reqs.whereEqualTo("from", me).get().await().documents +
            db.collection("buddies").whereArrayContains("members", me).get().await().documents).forEach { it.reference.delete().await() }
        runCatching { db.collection("profiles").document(me).delete().await() }
        for (sub in listOf("food", "checkins", "replies")) userDoc.collection(sub).get().await().documents.forEach { it.reference.delete().await() }
        db.collection("posts").whereEqualTo("uid", me).get().await().documents.forEach { deletePost(it.id) }
        for (c in db.collectionGroup("comments").whereEqualTo("uid", me).get().await().documents) {
            val b = db.batch()
            b.delete(c.reference)
            b.update(c.reference.parent.parent!!, "cc", FieldValue.increment(-1))
            b.commit().await()
        }
        db.collection("posts").whereNotEqualTo(FieldPath.of("rx", me), null).get().await().documents
            .forEach { it.reference.update(FieldPath.of("rx", me), FieldValue.delete()).await() }
        db.collection("feedback").whereEqualTo("uid", me).get().await().documents.forEach { it.reference.delete().await() }
        if (username != null) runCatching { db.collection("usernames").document(username.lowercase()).delete().await() }
        userDoc.delete().await()
        u.delete().await()
    }
}
