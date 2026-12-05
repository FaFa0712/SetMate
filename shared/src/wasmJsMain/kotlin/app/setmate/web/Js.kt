package app.setmate.web

import app.setmate.platform.FireException
import app.setmate.platform.Problem
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.floor

// Small bridges between Kotlin and JavaScript. Each js("...") body is plain
// JavaScript; everything else in the web app is Kotlin.

// ---- Firebase JS SDK modules (bundled from npm) ----
@JsModule("firebase/app")
external object FbApp : JsAny

@JsModule("firebase/auth")
external object FbAuth : JsAny

@JsModule("firebase/firestore")
external object FbStore : JsAny

// ---- Objects, arrays and values ----
internal fun jsObj(): JsAny = js("({})")
internal fun jsArr(): JsAny = js("[]")
internal fun jsSet(o: JsAny, k: String, v: JsAny?): Unit = js("void (o[k] = v)")
internal fun jsGet(o: JsAny, k: String): JsAny? = js("o[k]")
internal fun jsPush(a: JsAny, v: JsAny?): Unit = js("void a.push(v)")
internal fun jsLen(a: JsAny): Int = js("a.length")
internal fun jsAt(a: JsAny, i: Int): JsAny? = js("a[i]")
internal fun jsKeys(o: JsAny): JsAny = js("Object.keys(o)")
internal fun jsType(v: JsAny): String = js("typeof v")
internal fun jsIsArray(v: JsAny): Boolean = js("Array.isArray(v)")
internal fun jsIsTimestamp(v: JsAny): Boolean = js("typeof v.toMillis === 'function'")
internal fun jsMillis(v: JsAny): Double = js("v.toMillis()")
internal fun jsCall(f: JsAny): Unit = js("void f()")
internal fun jsThen(p: JsAny, ok: (JsAny?) -> Unit, fail: (JsAny?) -> Unit): Unit = js("void Promise.resolve(p).then(ok, fail)")
internal fun jsErrCode(e: JsAny?): String = js("(e && e.code) ? String(e.code) : ((e && e.name) ? String(e.name) : '')")
internal fun jsErrMsg(e: JsAny?): String = js("(e && e.message) ? String(e.message) : String(e)")
internal fun jsLog(msg: String): Unit = js("console.warn(msg)")

internal fun JsAny?.str(): String? = this?.unsafeCast<JsString>()?.toString()

/** Waits for a JavaScript promise; a rejection becomes a [FireException]. */
internal suspend fun JsAny.await(): JsAny? = suspendCancellableCoroutine { c ->
    jsThen(this, { v -> if (c.isActive) c.resume(v) }, { e -> if (c.isActive) c.resumeWithException(webProblem(e)) })
}

/** Runs a JavaScript call that may throw right away (e.g. a bad path). */
internal inline fun <T> jsTry(block: () -> T): T =
    try { block() } catch (e: FireException) { throw e } catch (e: Throwable) {
        throw FireException(Problem.Other, e.message, e)
    }

/** Firebase error codes (auth/..., permission-denied...) -> [Problem]. */
internal fun webProblem(e: JsAny?): FireException {
    val code = jsErrCode(e)
    val p = when (code) {
        "auth/email-already-in-use" -> Problem.EmailTaken
        "auth/invalid-email", "auth/missing-email" -> Problem.BadEmail
        "auth/weak-password" -> Problem.WeakPassword
        "auth/invalid-credential", "auth/wrong-password", "auth/user-not-found",
        "auth/invalid-login-credentials", "auth/missing-password" -> Problem.WrongLogin
        "auth/too-many-requests" -> Problem.TooManyTries
        "auth/network-request-failed", "unavailable", "deadline-exceeded" -> Problem.Offline
        "auth/requires-recent-login" -> Problem.NeedsRecentLogin
        "auth/user-token-expired", "auth/user-disabled", "auth/invalid-user-token",
        "auth/user-mismatch", "auth/user-token-revoked", "auth/invalid-refresh-token", "unauthenticated" -> Problem.SessionEnded
        "permission-denied" -> Problem.NotAllowed
        "not-found" -> Problem.NotFound
        "already-exists" -> Problem.AlreadyExists
        else -> Problem.Other
    }
    return FireException(p, if (code.isNotEmpty()) "$code: ${jsErrMsg(e)}" else jsErrMsg(e))
}

// ---- Kotlin <-> JavaScript values ----
internal fun Map<String, Any?>.toJsObject(convert: (Any?) -> JsAny?): JsAny {
    val o = jsObj()
    for ((k, v) in this) jsSet(o, k, convert(v))
    return o
}

/** Plain values: String, numbers, Boolean, null, List, Map. */
internal fun plainToJs(v: Any?): JsAny? = when (v) {
    null -> null
    is String -> v.toJsString()
    is Boolean -> v.toJsBoolean()
    is Int -> v.toJsNumber()
    is Long -> v.toDouble().toJsNumber()
    is Double -> v.toJsNumber()
    is Float -> v.toDouble().toJsNumber()
    is List<*> -> jsArr().also { a -> v.forEach { jsPush(a, plainToJs(it)) } }
    is Map<*, *> -> jsObj().also { o -> v.forEach { (k, x) -> jsSet(o, k.toString(), plainToJs(x)) } }
    else -> error("Can't send ${v::class.simpleName} to JavaScript")
}

/** JavaScript values -> plain Kotlin. Whole numbers become Long, timestamps milliseconds. */
internal fun jsToPlain(v: JsAny?): Any? {
    if (v == null) return null
    return when (jsType(v)) {
        "string" -> v.unsafeCast<JsString>().toString()
        "boolean" -> v.unsafeCast<JsBoolean>().toBoolean()
        "number" -> {
            val d = v.unsafeCast<JsNumber>().toDouble()
            if (d == floor(d) && abs(d) < 9.0e15) d.toLong() else d
        }
        "object" -> when {
            jsIsArray(v) -> List(jsLen(v)) { jsToPlain(jsAt(v, it)) }
            jsIsTimestamp(v) -> jsMillis(v).toLong()
            else -> {
                val keys = jsKeys(v)
                buildMap { repeat(jsLen(keys)) { i -> val k = jsAt(keys, i).str()!!; put(k, jsToPlain(jsGet(v, k))) } }
            }
        }
        else -> null
    }
}
