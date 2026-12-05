package app.setmate.web

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.setmate.platform.Auth
import app.setmate.platform.Platform
import app.setmate.platform.Store
import org.jetbrains.skia.Image

// ---- Browser bits ----
private fun lsGet(k: String): JsAny? = js("(() => { try { return localStorage.getItem(k); } catch (e) { return null; } })()")
private fun lsSet(k: String, v: String): Unit = js("(() => { try { localStorage.setItem(k, v); } catch (e) {} })()")
private fun lsRemove(k: String): Unit = js("(() => { try { localStorage.removeItem(k); } catch (e) {} })()")
private fun ssGet(k: String): JsAny? = js("(() => { try { return sessionStorage.getItem(k); } catch (e) { return null; } })()")
private fun ssSet(k: String, v: String): Unit = js("(() => { try { sessionStorage.setItem(k, v); } catch (e) {} })()")
private fun online(): Boolean = js("navigator.onLine !== false")
private fun origin(): String = js("location.origin")
private fun hostname(): String = js("location.hostname")
private fun search(): String = js("location.search")
private fun queryParam(k: String): JsAny? = js("new URLSearchParams(location.search).get(k)")
private fun clearQuery(): Unit = js("history.replaceState(history.state, '', location.pathname)")
private fun jsShare(title: String, text: String, url: String): JsAny = js(
    """(async () => {
        try {
            if (navigator.share) { await navigator.share({ title: title, text: text, url: url }); return ''; }
            await navigator.clipboard.writeText(text + ' ' + url);
            return 'Link copied';
        } catch (e) {
            return (e && e.name === 'AbortError') ? '' : 'Couldn’t share the link';
        }
    })()""",
)
private fun jsFetchText(url: String): JsAny = js("fetch(url, { cache: 'no-cache' }).then((r) => r.ok ? r.text() : null).catch(() => null)")
private fun jsReducedMotion(): Boolean = js("matchMedia('(prefers-reduced-motion: reduce)').matches")
private fun jsThemeColor(c: String): Unit = js(
    // the app's own light/dark choice wins over the page's per-device defaults
    "(() => { document.querySelectorAll('meta[name=theme-color]').forEach((m) => { m.removeAttribute('media'); m.setAttribute('content', c); }); document.documentElement.style.background = c; })()",
)
private fun jsOnVisible(cb: () -> Unit): Unit = js("document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') cb(); })")
private fun jsOnHidden(cb: () -> Unit): Unit = js("(() => { document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'hidden') cb(); }); window.addEventListener('pagehide', () => cb()); })()")
private fun jsWatchInstall(onAvailable: () -> Unit, onInstalled: () -> Unit): Unit = js(
    """(() => {
        if (window.__setmateInstall) onAvailable();
        window.addEventListener('beforeinstallprompt', (e) => { e.preventDefault(); window.__setmateInstall = e; onAvailable(); });
        window.addEventListener('appinstalled', () => { window.__setmateInstall = null; onInstalled(); });
    })()""",
)
private fun jsPromptInstall(): Unit = js("(() => { const e = window.__setmateInstall; if (e) { e.prompt(); window.__setmateInstall = null; } })()")
private fun jsOffset(ms: Double): Int = js("-new Date(ms).getTimezoneOffset()")
private fun jsNow(): Double = js("Date.now()")
private fun jsRegisterWorker(): Unit = js(
    """(() => {
        if ('serviceWorker' in navigator && (location.protocol === 'https:' || location.hostname === 'localhost'))
            navigator.serviceWorker.register('/sw.js').catch(() => {});
    })()""",
)

class WebPlatform : Platform {
    /** Local testing against the Firebase emulators: open http://localhost:PORT/?emulator */
    private val emulatorHost: String? = run {
        val local = hostname() == "localhost" || hostname() == "127.0.0.1"
        if (local && (search().contains("emulator") || ssGet("setmate-emulator").str() == "1")) {
            ssSet("setmate-emulator", "1")
            hostname()
        } else null
    }

    private val fire = startFirebase(
        if (emulatorHost != null) {
            mapOf("apiKey" to "demo-key", "authDomain" to "demo-gimmy.firebaseapp.com", "projectId" to "demo-gimmy", "appId" to "demo-app")
        } else {
            // Public identifiers of the Firebase project (not secrets; firestore.rules protect the data)
            mapOf(
                "apiKey" to "AIzaSyDaaxNHpk_9QtJTyq96kCBsL66wMPODz4c",
                "authDomain" to "gimmy-f54af.firebaseapp.com",
                "projectId" to "gimmy-f54af",
                "storageBucket" to "gimmy-f54af.firebasestorage.app",
                "messagingSenderId" to "446385089147",
                "appId" to "1:446385089147:web:8ba99be0a94a34882b50de",
            )
        },
        emulatorHost,
    )
    override val auth: Auth = fire.first
    override val store: Store = fire.second
    override val isWeb = true
    override val siteUrl: String = origin() + "/"
    val usingEmulator get() = emulatorHost != null

    private val launchAction: String? = run {
        val tab = queryParam("tab").str()
        val action = when {
            queryParam("new") != null -> "new"
            tab in listOf("feed", "bud", "food", "me") -> tab
            else -> null
        }
        if (queryParam("tab") != null || queryParam("new") != null) clearQuery()
        action
    }
    private var launchRead = false

    private val installable: MutableState<Boolean> = mutableStateOf(false)
    override val canInstall: State<Boolean> = installable

    init {
        jsWatchInstall({ installable.value = true }, { installable.value = false })
        jsRegisterWorker()
    }

    override fun getPref(key: String): String? = lsGet(key).str()
    override fun setPref(key: String, value: String?) = if (value == null) lsRemove(key) else lsSet(key, value)
    override fun isOnline(): Boolean = online()
    override suspend fun share(title: String, text: String, url: String): String? = jsShare(title, text, url).await().str()?.ifEmpty { null }
    override suspend fun fetchText(url: String): String? = runCatching { jsFetchText(url).await().str() }.getOrNull()
    override fun decodeImage(bytes: ByteArray): ImageBitmap? = runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
    override fun reducedMotion(): Boolean = jsReducedMotion()
    override fun setChromeDark(dark: Boolean) = jsThemeColor(if (dark) "#18191B" else "#EEEFEC")
    override fun install() {
        jsPromptInstall()
        installable.value = false
    }

    override fun takeLaunchAction(): String? = if (launchRead) null else launchAction.also { launchRead = true }
    override fun onForeground(listener: () -> Unit) = jsOnVisible(listener)
    override fun onBackground(listener: () -> Unit) = jsOnHidden(listener)
    override fun now(): Long = jsNow().toLong()
    override fun utcOffsetMinutes(millis: Long): Int = jsOffset(millis.toDouble())
}
