package app.setmate.data

import app.setmate.quietly
import app.setmate.USERNAME
import app.setmate.cleanUsername
import app.setmate.colorFor
import app.setmate.fold
import app.setmate.matchesSearch
import app.setmate.platform.DOC_ID
import app.setmate.platform.DeleteField
import app.setmate.platform.Doc
import app.setmate.platform.FireException
import app.setmate.platform.Increment
import app.setmate.platform.Op
import app.setmate.platform.Problem
import app.setmate.platform.Query
import app.setmate.platform.ServerTime
import app.setmate.platform.Where
import app.setmate.platform.Write
import app.setmate.platform.platform
import app.setmate.publicCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// =====================================================================
// SETMATE DATA: accounts (Firebase Authentication) and data (Firestore)
//
//   users/{uid}                 username, email, me (profile), posts (old)
//   users/{uid}/checkins/{day}  gym check-ins with their photo
//   users/{uid}/checkins/{day}/replies/{id}  buddies' replies on a check-in
//   users/{uid}/replies/{id}    replies kept by older versions
//   users/{uid}/food/{id}       food log entries
//   users/{uid}/workouts/{id}   private workouts (only the owner can read them)
//   usernames/{name}            { uid }  keeps usernames unique
//   profiles/{uid}              public card: name, username, colour (searchable)
//   buddyRequests/{from_to}     a pending "be my gym buddy" request
//   buddies/{uidA_uidB}         two people who are buddies (ids sorted)
//   posts/{id}                  shared workout posts; rx = reactions, cc = comment count
//   posts/{id}/comments/{id}    comments and sent workouts
//   feedback/{id}               messages from Settings > Support the app
// =====================================================================

/** A problem the person can fix, shown exactly as written. */
class UserError(message: String) : Exception(message)

class FeedPage(val posts: List<Post>, val last: Doc?, val more: Boolean)

/** What's stored for an account. [username] is empty when the sign-up didn't finish. */
class Loaded(val username: String, val email: String, val me: Me, val oldPosts: List<Map<String, Any?>>)

class Repo(private val scope: CoroutineScope, private val onLateFailure: (what: String, error: Throwable) -> Unit) {
    private val auth get() = platform.auth
    private val store get() = platform.store

    val uid: String get() = auth.uid ?: throw FireException(Problem.SessionEnded, "Please log in")
    private fun sub(name: String) = "users/$uid/$name"
    private fun pairId(a: String, b: String) = if (a < b) "${a}_$b" else "${b}_$a"

    // ---- Saving when the connection is slow or gone ----
    // Firestore keeps every write on the device and sends it when it can. We wait
    // up to 2 s for the server (so a refusal still shows up right away), then carry
    // on. true = still waiting to sync. A later refusal goes to onLateFailure.
    suspend fun commit(d: Deferred<Unit>, what: String): Boolean {
        val wait = if (platform.isOnline()) 2000L else 200L
        if (withTimeoutOrNull(wait) { d.await() } != null) return false
        watch(d, what)
        return true
    }

    private fun watch(d: Deferred<Unit>, what: String) {
        scope.launch {
            try {
                d.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                onLateFailure(what, e)
            }
        }
    }

    private suspend fun commit(writes: List<Write>, what: String) = commit(store.write(writes), what)

    /** Writes and waits for the server (used where a half-done result would be wrong). */
    private suspend fun writeNow(writes: List<Write>) {
        writes.chunked(400).forEach { store.write(it).await() }
    }

    // =================================================================
    // ACCOUNT
    // =================================================================
    suspend fun register(email: String, usernameRaw: String, password: String) {
        val username = cleanUsername(usernameRaw).getOrElse { throw UserError(it.message ?: "") }
        if (email.isBlank()) throw UserError("Enter your email")
        if (password.length < 8) throw UserError("Password needs at least 8 characters")
        if (store.get("usernames/${username.lowercase()}").exists) throw UserError("That username is taken")
        auth.register(email.trim(), password)
        try {
            createAccountDocs(username)
        } catch (e: Throwable) {
            // Undo the login so the email can be used again. If even that fails
            // (e.g. the connection dropped), "finish setup" picks it up next time.
            if (e !is CancellationException) quietly { auth.deleteAccount() }
            throw e
        }
    }

    /** For an account whose sign-up was interrupted: choose the username now. */
    suspend fun finishSetup(usernameRaw: String) {
        val username = cleanUsername(usernameRaw).getOrElse { throw UserError(it.message ?: "") }
        createAccountDocs(username)
    }

    // The username, the profile and the public card are created together, or not at all
    private suspend fun createAccountDocs(username: String) {
        val id = uid
        val lower = username.lowercase()
        try {
            store.createIfAbsent(
                "usernames/$lower",
                listOf(
                    Write.Set("usernames/$lower", mapOf("uid" to id)),
                    Write.Set(
                        "users/$id",
                        mapOf(
                            "username" to username,
                            "email" to (auth.email ?: ""),
                            "createdAt" to ServerTime,
                            "me" to mapOf("name" to "", "handle" to "@$username"),
                            "posts" to emptyList<Any>(),
                        ),
                    ),
                    Write.Set("profiles/$id", publicCard(username, "", id)),
                ),
            )
        } catch (e: FireException) {
            throw if (e.problem == Problem.AlreadyExists) UserError("That username is taken") else e
        }
    }

    suspend fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isEmpty()) throw UserError("Enter your email and password")
        auth.signIn(email.trim(), password)
    }

    suspend fun signOut() = auth.signOut()

    suspend fun resetPassword(email: String) = auth.sendPasswordReset(email.trim(), platform.siteUrl)

    /** Checks the login is still valid (password not changed elsewhere, account not deleted). */
    suspend fun checkSession() {
        if (auth.uid == null) return
        try {
            auth.refresh()
        } catch (e: FireException) {
            if (e.problem == Problem.SessionEnded) auth.signOut()
        }
    }

    suspend fun load(): Loaded {
        val d = store.get("users/$uid").data ?: emptyMap()
        return Loaded(d.text("username"), auth.email ?: d.text("email"), Me.from(d.map("me")), d.maps("posts"))
    }

    /** Saves changed profile fields, e.g. "me.name" or "me.m.weight". */
    fun saveMe(fields: Map<String, Any?>) {
        watch(store.write(listOf(Write.Update("users/$uid", fields + ("updatedAt" to ServerTime)))), "profile changes")
    }

    /** Writes your public card (what friends find when they search). */
    suspend fun savePublic(username: String, name: String, chW: String) {
        val id = uid
        commit(listOf(Write.Set("profiles/$id", publicCard(username, name, id, chW))), "public profile")
    }

    private suspend fun reauth(password: String) {
        if (password.isEmpty()) throw UserError("Enter your password")
        try {
            auth.reauthenticate(password)
        } catch (e: FireException) {
            throw if (e.problem == Problem.WrongLogin) UserError("That password isn’t right") else e
        }
    }

    suspend fun changeEmail(email: String, password: String) {
        if (email.isBlank()) throw UserError("Enter your new email")
        reauth(password)
        auth.changeEmail(email.trim(), platform.siteUrl)
    }

    suspend fun changePassword(current: String, next: String) {
        if (next.length < 8) throw UserError("New password needs at least 8 characters")
        reauth(current)
        auth.changePassword(next)
    }

    suspend fun sendFeedback(message: String): Boolean {
        val id = store.newId("feedback")
        return commit(listOf(Write.Set("feedback/$id", mapOf("uid" to uid, "message" to message.take(2000), "at" to ServerTime))), "feedback")
    }

    // =================================================================
    // GYM CHECK-INS
    // =================================================================
    /** Your check-ins between two days (inclusive), by day. */
    suspend fun myCheckins(from: String, to: String): Map<String, Checkin> =
        store.query(Query(sub("checkins"), where = listOf(Where(DOC_ID, Op.Gte, from), Where(DOC_ID, Op.Lte, to))))
            .mapNotNull { d -> d.data?.let { d.id to Checkin.from(d.id, it) } }.toMap()

    suspend fun saveCheckin(ck: Checkin): Boolean = commit(listOf(Write.Set(sub("checkins") + "/" + ck.day, ck.toMap())), "check-in")

    suspend fun removeCheckin(day: String): Boolean {
        val path = sub("checkins") + "/" + day
        // replies go with it, so they don't come back if you check in again that day
        val replies = runCatching { store.query(Query("$path/replies")) }.getOrDefault(emptyList())
        return commit(replies.map { Write.Delete(it.path) } + Write.Delete(path), "check-in removal")
    }

    /** A buddy's check-ins from [from] on that they chose to share. */
    suspend fun buddyCheckins(owner: String, from: String): List<Checkin> {
        val col = "users/$owner/checkins"
        val docs = try {
            store.query(Query(col, where = listOf(Where("sh", Op.Eq, true), Where(DOC_ID, Op.Gte, from))))
        } catch (e: FireException) {
            if (e.problem == Problem.NotAllowed || e.problem == Problem.Offline) throw e
            store.query(Query(col, where = listOf(Where("sh", Op.Eq, true)))).filter { it.id >= from }
        }
        return docs.mapNotNull { d -> d.data?.let { Checkin.from(d.id, it) } }
    }

    suspend fun checkinReplies(owner: String, day: String): List<Reply> =
        store.query(Query("users/$owner/checkins/$day/replies", orderBy = listOf("at" to false)))
            .mapNotNull { d -> d.data?.let { Reply.from(d.id, it) } }

    suspend fun addReply(owner: String, day: String, n: String, t: String, photo: String?, g: Int): Reply {
        val col = "users/$owner/checkins/$day/replies"
        val id = store.newId(col)
        val data = mapOf("uid" to uid, "n" to n.take(40), "t" to t.take(300), "photo" to photo, "g" to g.toLong(), "at" to platform.now())
        val pending = commit(listOf(Write.Set("$col/$id", data)), "reply")
        return Reply.from(id, data).copy(pending = pending)
    }

    // =================================================================
    // BUDDIES
    // =================================================================
    fun listenIncoming(onChange: (List<BuddyRequest>) -> Unit, onError: (FireException) -> Unit): () -> Unit =
        store.listen(Query("buddyRequests", where = listOf(Where("to", Op.Eq, uid))), { l -> onChange(l.mapNotNull { it.data?.let(BuddyRequest::from) }) }, onError)

    fun listenOutgoing(onChange: (List<BuddyRequest>) -> Unit, onError: (FireException) -> Unit): () -> Unit =
        store.listen(Query("buddyRequests", where = listOf(Where("from", Op.Eq, uid))), { l -> onChange(l.mapNotNull { it.data?.let(BuddyRequest::from) }) }, onError)

    /**
     * A buddy's shared check-ins from [from] on, live. If the server can't run the
     * date-range query it falls back to all shared check-ins, filtered here.
     */
    fun listenBuddyCheckins(owner: String, from: String, onChange: (List<Checkin>) -> Unit, onError: (FireException) -> Unit): () -> Unit {
        val col = "users/$owner/checkins"
        val read: (List<Doc>) -> List<Checkin> = { l -> l.filter { it.id >= from }.mapNotNull { d -> d.data?.let { Checkin.from(d.id, it) } } }
        var stop: () -> Unit = {}
        var stopped = false
        stop = store.listen(Query(col, where = listOf(Where("sh", Op.Eq, true), Where(DOC_ID, Op.Gte, from))), { onChange(read(it)) }) { e ->
            if (stopped) return@listen
            if (e.problem == Problem.NotAllowed || e.problem == Problem.Offline) onError(e)
            else stop = store.listen(Query(col, where = listOf(Where("sh", Op.Eq, true))), { onChange(read(it)) }, onError)
        }
        return { stopped = true; stop() }
    }

    /** Your buddies' ids, live. */
    fun listenPairs(onChange: (List<String>) -> Unit, onError: (FireException) -> Unit): () -> Unit {
        val me = uid
        return store.listen(
            Query("buddies", where = listOf(Where("members", Op.ArrayContains, me))),
            { l -> onChange(l.mapNotNull { d -> d.data?.strings("members")?.firstOrNull { it != me } }.distinct()) },
            onError,
        )
    }

    suspend fun card(id: String): Person? = store.get("profiles/$id").data?.let { Person.from(id, it) }

    suspend fun cards(ids: List<String>): Map<String, Person> = coroutineScope {
        ids.map { id -> async { id to runCatching { card(id) }.getOrNull() } }.awaitAll()
            .mapNotNull { (id, p) -> p?.let { id to it } }.toMap()
    }

    /**
     * Finds people by the start of any word of their name or username (with or
     * without accents), or by their exact username.
     */
    suspend fun searchPeople(raw: String): List<Person> {
        val q = raw.trim().lowercase().removePrefix("@").trim()
        if (q.length < 2) return emptyList()
        val me = uid
        val found = LinkedHashMap<String, Person>()
        // The exact username first: works even for someone whose card is missing
        if (USERNAME.matches(q)) {
            val owner = runCatching { store.get("usernames/$q").data?.text("uid") }.getOrNull()
            if (!owner.isNullOrEmpty() && owner != me) found[owner] = runCatching { card(owner) }.getOrNull() ?: Person(owner, "", q, colorFor(owner))
        }
        val words = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val key = words.maxBy { it.length }.take(15)
        val keys = listOf(key, fold(key)).distinct()
        val docs = store.query(Query("profiles", where = listOf(Where("kw", Op.ArrayContainsAny, keys)), limit = 30))
        docs.mapNotNull { d -> d.data?.let { Person.from(d.id, it) } }
            .filter { it.uid != me && it.uid !in found && matchesSearch(q, it.u, it.n) }
            .sortedBy { it.name.lowercase() }
            .forEach { found[it.uid] = it }
        return found.values.toList()
    }

    suspend fun sendRequest(to: Person, mine: Author): Boolean {
        val me = uid
        return commit(
            listOf(
                Write.Set(
                    "buddyRequests/${me}_${to.uid}",
                    mapOf(
                        "from" to me, "to" to to.uid,
                        "fromN" to mine.n.take(40), "fromU" to mine.u, "fromC" to mine.c,
                        "toN" to to.n, "toU" to to.u, "toC" to to.c.ifEmpty { colorFor(to.uid) },
                        "at" to platform.now(),
                    ),
                ),
            ),
            "buddy request",
        )
    }

    suspend fun cancelRequest(to: String) = commit(listOf(Write.Delete("buddyRequests/${uid}_$to")), "request")

    suspend fun declineRequest(from: String) = commit(listOf(Write.Delete("buddyRequests/${from}_$uid")), "request")

    /**
     * Accepting creates the buddy pair and removes the requests between you, both
     * ways (the rules allow removing one that's already gone).
     */
    suspend fun acceptRequest(from: String): Boolean {
        val me = uid
        return commit(
            listOf(
                Write.Set("buddies/${pairId(from, me)}", mapOf("members" to listOf(from, me).sorted(), "since" to platform.now())),
                Write.Delete("buddyRequests/${from}_$me"),
                Write.Delete("buddyRequests/${me}_$from"),
            ),
            "buddy",
        )
    }

    suspend fun removeBuddy(other: String) = commit(listOf(Write.Delete("buddies/${pairId(other, uid)}")), "buddy removal")

    // =================================================================
    // SHARED FEED
    // =================================================================
    suspend fun feedPage(after: Doc?): FeedPage {
        val docs = store.query(Query("posts", orderBy = listOf("at" to true), limit = PAGE, startAfter = after))
        return FeedPage(docs.mapNotNull { d -> d.data?.let { Post.from(d.id, it) } }, docs.lastOrNull(), docs.size == PAGE)
    }

    suspend fun myPosts(): List<Post> =
        store.query(Query("posts", where = listOf(Where("uid", Op.Eq, uid))))
            .mapNotNull { d -> d.data?.let { Post.from(d.id, it) } }.sortedByDescending { it.at }

    suspend fun createPost(author: Author, title: String, ex: List<String>, good: String, avoid: List<String>, at: Long = platform.now()): Post {
        val id = store.newId("posts")
        val data = mapOf(
            "uid" to uid,
            "author" to author.toMap(),
            "title" to title.take(60),
            "ex" to ex.take(30).map { it.take(80) },
            "good" to good.take(300),
            "avoid" to avoid.take(8),
            "at" to at,
            "createdAt" to ServerTime,
            "rx" to emptyMap<String, Any>(),
            "cc" to 0L,
        )
        val pending = commit(listOf(Write.Set("posts/$id", data)), "workout post")
        return Post.from(id, data - "createdAt").copy(pending = pending)
    }

    suspend fun deletePost(id: String) {
        val cs = store.query(Query("posts/$id/comments"))
        writeNow(cs.map { Write.Delete(it.path) } + Write.Delete("posts/$id"))
    }

    /** Your reactions on a post, e.g. ["💪", "🔥"] (an empty list removes them). */
    suspend fun react(id: String, list: List<String>) =
        commit(listOf(Write.Update("posts/$id", mapOf("rx.$uid" to list.ifEmpty { DeleteField }))), "reaction")

    suspend fun comments(id: String): List<Comment> =
        store.query(Query("posts/$id/comments", orderBy = listOf("at" to false))).mapNotNull { d -> d.data?.let { Comment.from(d.id, it) } }

    suspend fun addComment(postId: String, n: String, t: String, k: Boolean = false): Comment {
        val col = "posts/$postId/comments"
        val id = store.newId(col)
        val data = mapOf("uid" to uid, "n" to n.take(40), "t" to t.take(2000), "k" to k, "at" to platform.now())
        val pending = commit(listOf(Write.Set("$col/$id", data), Write.Update("posts/$postId", mapOf("cc" to Increment(1)))), "comment")
        return Comment.from(id, data).copy(pending = pending)
    }

    /** Posts saved inside the profile by older versions move to the shared feed. */
    suspend fun movePosts(old: List<Map<String, Any?>>, author: Author) {
        val now = platform.now()
        old.forEachIndexed { i, p ->
            val ex = p.strings("ex").filter { it.isNotBlank() }
            if (ex.isEmpty()) return@forEachIndexed
            val made = createPost(
                author,
                p.text("title").ifBlank { "Workout" },
                ex,
                p.text("good").ifBlank { "No description yet." },
                p.strings("avoid"),
                now - i * 1000L,
            )
            for (c in p.maps("c")) {
                val t = c.text("t")
                if (t.isNotBlank()) addComment(made.id, c.text("u").ifBlank { author.n }, t, c["k"] == true || c.long("k") == 1L)
            }
        }
        store.write(listOf(Write.Update("users/$uid", mapOf("posts" to emptyList<Any>())))).await()
    }

    // =================================================================
    // PRIVATE WORKOUTS: only you can see them (users/{uid}/workouts)
    // =================================================================
    suspend fun myWorkouts(): List<Workout> =
        store.query(Query(sub("workouts"))).mapNotNull { d -> d.data?.let { Workout.from(d.id, it) } }.sortedByDescending { it.at }

    suspend fun saveWorkout(title: String, ex: List<String>, notes: String, at: Long): Workout {
        val id = store.newId(sub("workouts"))
        val w = Workout(id, title.take(60), ex.take(30).map { it.take(80) }, notes.take(300), at)
        val pending = commit(listOf(Write.Set(sub("workouts") + "/" + id, w.toMap() + ("createdAt" to ServerTime))), "private workout")
        return w.copy(pending = pending)
    }

    suspend fun deleteWorkout(id: String) = writeNow(listOf(Write.Delete(sub("workouts") + "/" + id)))

    // =================================================================
    // FOOD LOG
    // =================================================================
    suspend fun food(day: String): List<FoodEntry> =
        store.query(Query(sub("food"), where = listOf(Where("day", Op.Eq, day))))
            .mapNotNull { d -> d.data?.let { FoodEntry.from(d.id, it) } }.sortedBy { it.at }

    suspend fun addFood(e: FoodEntry): FoodEntry {
        val id = store.newId(sub("food"))
        val entry = e.copy(id = id, name = e.name.take(60), unit = e.unit.take(12), at = platform.now())
        val pending = commit(listOf(Write.Set(sub("food") + "/" + id, entry.toMap())), "food entry")
        return entry.copy(pending = pending)
    }

    suspend fun removeFood(id: String) = commit(listOf(Write.Delete(sub("food") + "/" + id)), "food removal")

    /** Puts a removed entry back as it was (same id and time), for Undo. */
    suspend fun restoreFood(e: FoodEntry): FoodEntry {
        val pending = commit(listOf(Write.Set(sub("food") + "/" + e.id, e.toMap())), "food entry")
        return e.copy(pending = pending)
    }

    // =================================================================
    // DELETE ACCOUNT: removes everything, then the login itself
    // =================================================================
    suspend fun deleteAccount(password: String) {
        reauth(password)
        val me = uid
        val userDoc = store.get("users/$me")
        // replies on your check-ins, and your replies on your buddies' check-ins
        val myCks = store.query(Query(sub("checkins")))
        for (ck in myCks) writeNow(store.query(Query(ck.path + "/replies")).map { Write.Delete(it.path) })
        writeNow(store.query(Query("replies", collectionGroup = true, where = listOf(Where("uid", Op.Eq, me)))).map { Write.Delete(it.path) })
        // buddy requests both ways, and buddy pairs
        val incoming = store.query(Query("buddyRequests", where = listOf(Where("to", Op.Eq, me))))
        val outgoing = store.query(Query("buddyRequests", where = listOf(Where("from", Op.Eq, me))))
        val pairs = store.query(Query("buddies", where = listOf(Where("members", Op.ArrayContains, me))))
        writeNow((incoming + outgoing + pairs).map { Write.Delete(it.path) })
        quietly { writeNow(listOf(Write.Delete("profiles/$me"))) }
        for (name in listOf("food", "checkins", "replies", "workouts")) writeNow(store.query(Query(sub(name))).map { Write.Delete(it.path) })
        // shared feed: your posts (with their comments), your comments elsewhere, your reactions
        for (p in store.query(Query("posts", where = listOf(Where("uid", Op.Eq, me))))) deletePost(p.id)
        for (c in store.query(Query("comments", collectionGroup = true, where = listOf(Where("uid", Op.Eq, me))))) {
            writeNow(listOf(Write.Delete(c.path), Write.Update(c.path.substringBeforeLast("/comments/"), mapOf("cc" to Increment(-1)))))
        }
        val reacted = store.query(Query("posts", where = listOf(Where("rx.$me", Op.Ne, null))))
        writeNow(reacted.map { Write.Update(it.path, mapOf("rx.$me" to DeleteField)) })
        writeNow(store.query(Query("feedback", where = listOf(Where("uid", Op.Eq, me)))).map { Write.Delete(it.path) })
        val username = userDoc.data?.text("username").orEmpty()
        if (username.isNotEmpty()) quietly { writeNow(listOf(Write.Delete("usernames/${username.lowercase()}"))) }
        writeNow(listOf(Write.Delete("users/$me")))
        auth.deleteAccount()
    }

    companion object {
        const val PAGE = 25
    }
}
