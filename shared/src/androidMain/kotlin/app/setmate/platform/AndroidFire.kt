package app.setmate.platform

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.Timestamp
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthEmailException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.Query as FsQuery

/** Turns any Firebase failure into a [FireException] the app can explain. */
internal fun Throwable.toFire(): FireException {
    var e: Throwable? = this
    while (e != null) {
        when (e) {
            is FireException -> return e
            is FirebaseFirestoreException -> return FireException(
                when (e.code) {
                    Code.PERMISSION_DENIED -> Problem.NotAllowed
                    Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED -> Problem.Offline
                    Code.NOT_FOUND -> Problem.NotFound
                    Code.ALREADY_EXISTS -> Problem.AlreadyExists
                    Code.UNAUTHENTICATED -> Problem.SessionEnded
                    else -> Problem.Other
                },
                e.message, e,
            )
            is FirebaseAuthWeakPasswordException -> return FireException(Problem.WeakPassword, e.message, e)
            is FirebaseAuthUserCollisionException -> return FireException(Problem.EmailTaken, e.message, e)
            is FirebaseAuthRecentLoginRequiredException -> return FireException(Problem.NeedsRecentLogin, e.message, e)
            is FirebaseAuthInvalidUserException -> return FireException(Problem.SessionEnded, e.message, e)
            is FirebaseAuthInvalidCredentialsException -> return FireException(
                if (e.errorCode == "ERROR_INVALID_EMAIL") Problem.BadEmail else Problem.WrongLogin, e.message, e,
            )
            is FirebaseAuthEmailException -> return FireException(Problem.BadEmail, e.message, e)
            is FirebaseTooManyRequestsException -> return FireException(Problem.TooManyTries, e.message, e)
            is FirebaseNetworkException -> return FireException(Problem.Offline, e.message, e)
        }
        e = e.cause
    }
    return FireException(Problem.Other, message, this)
}

private inline fun <T> fire(block: () -> T): T =
    try { block() } catch (e: Throwable) { if (e is kotlinx.coroutines.CancellationException) throw e; throw e.toFire() }

/** Kotlin values -> what the Firebase SDK expects (server timestamps, increments...). */
private fun toNative(v: Any?): Any? = when (v) {
    ServerTime -> FieldValue.serverTimestamp()
    DeleteField -> FieldValue.delete()
    is Increment -> FieldValue.increment(v.by)
    is Map<*, *> -> v.entries.associate { (k, x) -> k as String to toNative(x) }
    is List<*> -> v.map(::toNative)
    is Int -> v.toLong()
    is Float -> v.toDouble()
    else -> v
}

/** Firebase values -> plain Kotlin (timestamps become milliseconds). */
private fun fromNative(v: Any?): Any? = when (v) {
    is Timestamp -> v.seconds * 1000 + v.nanoseconds / 1_000_000
    is Map<*, *> -> v.entries.associate { (k, x) -> k.toString() to fromNative(x) }
    is List<*> -> v.map(::fromNative)
    is Int -> v.toLong()
    else -> v
}

private fun DocumentSnapshot.toDoc() =
    Doc(id, reference.path, if (exists()) fromNative(data) as Map<String, Any?> else null, this)

private fun fieldPath(f: String): FieldPath =
    if (f == DOC_ID) FieldPath.documentId() else FieldPath.of(*f.split('.').toTypedArray())

class AndroidStore(private val db: FirebaseFirestore) : Store {
    private fun build(q: Query): FsQuery {
        var r: FsQuery = if (q.collectionGroup) db.collectionGroup(q.path) else db.collection(q.path)
        for (w in q.where) {
            val f = fieldPath(w.field)
            val v = toNative(w.value)
            r = when (w.op) {
                Op.Eq -> r.whereEqualTo(f, v)
                Op.Ne -> r.whereNotEqualTo(f, v)
                Op.Lt -> r.whereLessThan(f, v!!)
                Op.Lte -> r.whereLessThanOrEqualTo(f, v!!)
                Op.Gt -> r.whereGreaterThan(f, v!!)
                Op.Gte -> r.whereGreaterThanOrEqualTo(f, v!!)
                Op.ArrayContains -> r.whereArrayContains(f, v!!)
                Op.ArrayContainsAny -> r.whereArrayContainsAny(f, v as List<Any>)
            }
        }
        for ((f, desc) in q.orderBy) r = r.orderBy(fieldPath(f), if (desc) FsQuery.Direction.DESCENDING else FsQuery.Direction.ASCENDING)
        q.limit?.let { r = r.limit(it.toLong()) }
        q.startAfter?.let { r = r.startAfter(it.native as DocumentSnapshot) }
        return r
    }

    override suspend fun get(path: String): Doc = fire { db.document(path).get().await().toDoc() }

    override suspend fun query(q: Query): List<Doc> = fire { build(q).get().await().documents.map { it.toDoc() } }

    override fun listen(q: Query, onChange: (List<Doc>) -> Unit, onError: (FireException) -> Unit): () -> Unit {
        val reg = build(q).addSnapshotListener { snap, e ->
            if (e != null) onError(e.toFire()) else if (snap != null) onChange(snap.documents.map { it.toDoc() })
        }
        return { reg.remove() }
    }

    override fun newId(collection: String): String = db.collection(collection).document().id

    override fun write(writes: List<Write>): Deferred<Unit> {
        val done = CompletableDeferred<Unit>()
        try {
            val b = db.batch()
            for (w in writes) {
                val ref = db.document(w.path)
                when (w) {
                    is Write.Set -> b.set(ref, toNative(w.data)!!)
                    is Write.Update -> b.update(ref, toNative(w.fields) as Map<String, Any?>)
                    is Write.Delete -> b.delete(ref)
                }
            }
            b.commit().addOnSuccessListener { done.complete(Unit) }.addOnFailureListener { done.completeExceptionally(it.toFire()) }
        } catch (e: Throwable) {
            done.completeExceptionally(e.toFire())
        }
        return done
    }

    override suspend fun createIfAbsent(guard: String, writes: List<Write.Set>) {
        fire {
            db.runTransaction { tx ->
                if (tx.get(db.document(guard)).exists()) throw FirebaseFirestoreException("Already exists", Code.ALREADY_EXISTS)
                for (w in writes) tx.set(db.document(w.path), toNative(w.data)!!)
                null
            }.await()
        }
    }
}

class AndroidAuth(private val a: FirebaseAuth) : Auth {
    private val user: FirebaseUser get() = a.currentUser ?: throw FireException(Problem.SessionEnded, "Please log in")
    override val uid: String? get() = a.currentUser?.uid
    override val email: String? get() = a.currentUser?.email

    override fun onChange(listener: (String?) -> Unit) {
        a.addAuthStateListener { listener(it.currentUser?.uid) }
    }

    private fun link(url: String) = ActionCodeSettings.newBuilder().setUrl(url).build()

    override suspend fun register(email: String, password: String) {
        fire { a.createUserWithEmailAndPassword(email, password).await() }
    }

    override suspend fun signIn(email: String, password: String) {
        try {
            a.signInWithEmailAndPassword(email, password).await()
        } catch (e: Throwable) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val f = e.toFire()
            // Same message whether the email exists or not
            throw if (f.problem == Problem.SessionEnded) FireException(Problem.WrongLogin, f.message, e) else f
        }
    }

    override suspend fun signOut() = a.signOut()

    override suspend fun sendPasswordReset(email: String, continueUrl: String) {
        fire { a.sendPasswordResetEmail(email, link(continueUrl)).await() }
    }

    override suspend fun reauthenticate(password: String) {
        fire { user.reauthenticate(EmailAuthProvider.getCredential(user.email ?: "", password)).await() }
    }

    override suspend fun changePassword(password: String) {
        fire { user.updatePassword(password).await() }
    }

    override suspend fun changeEmail(email: String, continueUrl: String) {
        fire { user.verifyBeforeUpdateEmail(email, link(continueUrl)).await() }
    }

    override suspend fun deleteAccount() {
        fire { user.delete().await() }
    }

    override suspend fun refresh() {
        val u = a.currentUser ?: return
        fire { u.getIdToken(true).await() }
    }
}
