package app.setmate

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import app.setmate.platform.platform
import app.setmate.web.WebPlatform
import kotlinx.browser.document

private fun hideBootScreen(): Unit = js("(() => { const b = document.getElementById('boot'); if (b) b.remove(); })()")
private fun showStartError(message: String): Unit =
    js("(() => { if (window.__setmateFail) window.__setmateFail('Setmate couldn’t start', 'Please <a href=\"/\">reload the page</a>. (' + message + ')'); })()")

/** Asks the service worker to keep what this page loaded before it took over (the fonts and such), so it opens offline. */
private fun saveForOffline(): Unit = js(
    """(() => {
        if (!('serviceWorker' in navigator)) return;
        navigator.serviceWorker.ready.then((r) => {
            const files = performance.getEntriesByType('resource').map((e) => e.name).filter((u) => u.startsWith(location.origin + '/'));
            if (r.active) r.active.postMessage({ save: files });
        }).catch(() => {});
    })()""",
)

/** The web app starts here (see index.html). The start-up screen stays until the fonts are in. */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    try {
        platform = WebPlatform()
        ComposeViewport(document.getElementById("app")!!) { App(onReady = { hideBootScreen(); saveForOffline() }) }
    } catch (e: Throwable) {
        showStartError(e.message ?: e.toString())
        throw e
    }
}
