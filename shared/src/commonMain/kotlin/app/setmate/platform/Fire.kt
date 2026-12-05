package app.setmate.platform

import kotlinx.coroutines.Deferred

// The small slice of Firebase that Setmate uses, described once for both apps.
// Android implements it with the Firebase Android SDK, the web app with the
// Firebase JS SDK. Data is plain Kotlin: String, Long, Double, Boolean, null,
// List and Map<String, Any?>; numbers read back as Long or Double.

/** What went wrong, in terms the app can explain to people. */
enum class Problem {
    WrongLogin, EmailTaken, BadEmail, WeakPassword, TooManyTries, Offline,
    NeedsRecentLogin, NotAllowed, SessionEnded, NotFound, AlreadyExists, Other,
}

class FireException(val problem: Problem, message: String? = null, cause: Throwable? = null) :
    Exception(message ?: problem.name, cause)

/** Field values the server fills in. */
object ServerTime
data class Increment(val by: Long)
object DeleteField

sealed interface Write {
    val path: String

    /** Replaces the whole document. */
    data class Set(override val path: String, val data: Map<String, Any?>) : Write

    /** Changes only the given fields; keys may be dotted paths like "me.name". */
    data class Update(override val path: String, val fields: Map<String, Any?>) : Write

    data class Delete(override val path: String) : Write
}

enum class Op { Eq, Ne, Lt, Lte, Gt, Gte, ArrayContains, ArrayContainsAny }

/** The document id, for filters and ordering. */
const val DOC_ID = "__name__"

data class Where(val field: String, val op: Op, val value: Any?)

data class Query(
    val path: String,
    val collectionGroup: Boolean = false,
    val where: List<Where> = emptyList(),
    /** Field name to descending? */
    val orderBy: List<Pair<String, Boolean>> = emptyList(),
    val limit: Int? = null,
    /** Starts after this document (from an earlier page of the same query). */
    val startAfter: Doc? = null,
)

/** A document as read from the database. [data] is null when it doesn't exist. */
class Doc(val id: String, val path: String, val data: Map<String, Any?>?, val native: Any? = null) {
    val exists: Boolean get() = data != null
}

interface Store {
    suspend fun get(path: String): Doc
    suspend fun query(q: Query): List<Doc>

    /** Calls [onChange] now and whenever the results change. Returns a function that stops listening. */
    fun listen(q: Query, onChange: (List<Doc>) -> Unit, onError: (FireException) -> Unit): () -> Unit

    /** A fresh document id in [collection]. */
    fun newId(collection: String): String

    /**
     * Applies all [writes] together (all or nothing). The change is kept on the
     * device straight away; the result completes once the server has it.
     */
    fun write(writes: List<Write>): Deferred<Unit>

    /** In one transaction: fails with [Problem.AlreadyExists] if [guard] exists, otherwise sets [writes]. */
    suspend fun createIfAbsent(guard: String, writes: List<Write.Set>)
}

interface Auth {
    val uid: String?
    val email: String?

    /** Called with the signed-in user's id (or null) now and whenever it changes. */
    fun onChange(listener: (String?) -> Unit)

    suspend fun register(email: String, password: String)
    suspend fun signIn(email: String, password: String)
    suspend fun signOut()
    suspend fun sendPasswordReset(email: String, continueUrl: String)
    suspend fun reauthenticate(password: String)
    suspend fun changePassword(password: String)

    /** Sends a link to [email]; the change happens when it's tapped. */
    suspend fun changeEmail(email: String, continueUrl: String)
    suspend fun deleteAccount()

    /** Asks Google whether this login is still valid; fails with [Problem.SessionEnded] if not. */
    suspend fun refresh()
}
