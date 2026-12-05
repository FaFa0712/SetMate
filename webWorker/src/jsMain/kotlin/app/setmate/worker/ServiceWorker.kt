package app.setmate.worker

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.js.Promise
import kotlin.js.json

// Setmate's service worker, so the web app opens without a connection (Firestore
// keeps your data on the device and syncs it later):
//   pages, setmate.js and other files  network first, the saved copy when offline
//   .wasm files                        named after their content, so saved once and served from the cache
// Exercise videos are left to the browser, and Firebase traffic goes to other servers.

/** Bump to start over; older Setmate caches are deleted when this worker takes over. */
private const val CACHE = "setmate-kotlin-v2"

private val self: dynamic = js("self")
private val caches: dynamic = js("caches")

fun main() {
    self.addEventListener("install") { e: dynamic -> e.waitUntil(promise { install() }) }
    self.addEventListener("activate") { e: dynamic -> e.waitUntil(promise { activate() }) }
    self.addEventListener("fetch") { e: dynamic -> onFetch(e) }
    self.addEventListener("message") { e: dynamic -> onMessage(e) }
}

/** Saves what the app needs to open offline, then takes over straight away. */
private suspend fun install() {
    val cache = await(caches.open(CACHE))
    await(cache.addAll(arrayOf("/", "/icons/mark.svg", "/icons/favicon-32.png")))
    val res = await(self.fetch("/setmate.js", json("cache" to "no-cache")))
    if (res.ok == true) {
        await(cache.put("/setmate.js", res.clone()))
        keepWasmFor(await(res.text()))
    }
    await(self.skipWaiting())
}

/** Deletes caches of older Setmate versions (other caches, like Compose's fonts, stay). */
private suspend fun activate() {
    val names: Array<String> = await(caches.keys())
    for (name in names) if (name.startsWith("setmate-") && name != CACHE) await(caches.delete(name))
    await(self.clients.claim())
}

private fun onFetch(e: dynamic) {
    val req = e.request
    val url: String = req.url
    val origin: String = self.location.origin
    if (req.method != "GET" || !url.startsWith("$origin/")) return
    val nav = req.mode == "navigate"
    val path = if (nav) "/" else url.removePrefix(origin).substringBefore('?').substringBefore('#')
    if (path.startsWith("/exercises/")) return
    e.respondWith(promise { respond(e, req, path, nav) })
}

/** The page lists the files it loaded before this worker took over (fonts and such): save those too. */
private fun onMessage(e: dynamic) {
    val files: Array<String> = e.data?.save ?: return
    e.waitUntil(promise { saveFiles(files) })
}

private suspend fun saveFiles(urls: Array<String>) {
    val origin: String = self.location.origin
    val cache = await(caches.open(CACHE))
    for (url in urls) {
        val path = pathOf(url)
        if (!url.startsWith("$origin/") || path.startsWith("/exercises/") || path.endsWith(".map")) continue
        val saved = await(cache.match(path))
        if (saved != null) continue
        try {
            val res = await(self.fetch(path))
            if (res.status == 200) await(cache.put(path, res))
        } catch (offline: Throwable) {
            // try again next time
        }
    }
}

private suspend fun respond(e: dynamic, req: dynamic, path: String, nav: Boolean): dynamic {
    val cache = await(caches.open(CACHE))
    if (path.endsWith(".wasm")) {
        val saved = await(cache.match(path))
        if (saved != null) return saved
        val res = await(self.fetch(req))
        if (res.status == 200) e.waitUntil(cache.put(path, res.clone()))
        return res
    }
    return try {
        val res = await(self.fetch(req))
        if (res.status == 200) {
            val copy = res.clone()
            e.waitUntil(promise { save(cache, path, copy) })
        }
        res
    } catch (offline: Throwable) {
        await(cache.match(path)) ?: (if (nav) await(cache.match("/")) else null) ?: js("Response.error()")
    }
}

private suspend fun save(cache: dynamic, path: String, copy: dynamic) {
    await(cache.put(path, copy.clone()))
    // a new version of the app: save its .wasm files now, so it opens offline too
    if (path == "/setmate.js") keepWasmFor(await(copy.text()))
}

/** Saves the .wasm files [setmateJs] loads and deletes saved ones it no longer uses. */
private suspend fun keepWasmFor(setmateJs: String) {
    val keep = wasmFiles(setmateJs)
    if (keep.isEmpty()) return
    val cache = await(caches.open(CACHE))
    for (file in keep) {
        // (kept as two statements: Kotlin/JS mis-compiles a suspend call inside this if condition)
        val saved = await(cache.match(file))
        if (saved == null) await(cache.add(file))
    }
    val all: Array<dynamic> = await(cache.keys())
    for (req in all) {
        val path = pathOf(req.url as String)
        if (path.endsWith(".wasm") && path !in keep) await(cache.delete(req))
    }
}

/** "/6c56c39d16176f79727d.wasm" and the like: the content-hashed files a setmate.js loads. */
internal fun wasmFiles(js: String): Set<String> {
    val found = LinkedHashSet<String>()
    var end = js.indexOf(".wasm")
    while (end >= 0) {
        val start = end - 20
        if (start >= 0 && (start until end).all { js[it] in '0'..'9' || js[it] in 'a'..'f' }) found += "/" + js.substring(start, end + 5)
        end = js.indexOf(".wasm", end + 5)
    }
    return found
}

private fun pathOf(url: String) = "/" + url.substringAfter("://").substringAfter('/', "").substringBefore('?')

// ---- Promises as suspending calls ----
private suspend fun await(p: Promise<dynamic>): dynamic = suspendCoroutine<dynamic> { c ->
    val _ = p.then<Unit>({ c.resume(it) }, { c.resumeWithException(it) })
}

private fun promise(block: suspend () -> dynamic): Promise<dynamic> = Promise { resolve, reject ->
    block.startCoroutine(Continuation(EmptyCoroutineContext) { r -> r.fold({ resolve(it) }, { reject(it) }) })
}
