package app.setmate.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.HtmlElementView
import app.setmate.web.str
import kotlinx.browser.document
import org.w3c.dom.HTMLVideoElement

// Opens the browser's file chooser (camera or gallery on phones), then shrinks the
// photo to 640 px on a canvas and hands back a JPEG data URL.
private fun jsPickImage(cb: (JsAny?) -> Unit): Unit = js(
    """(() => {
        const i = document.createElement('input');
        i.type = 'file';
        i.accept = 'image/*';
        i.style.display = 'none';
        document.body.appendChild(i);
        const done = (v) => { i.remove(); cb(v); };
        i.onchange = () => {
            const f = i.files && i.files[0];
            if (!f) { i.remove(); return; }
            const r = new FileReader();
            r.onload = () => {
                const im = new Image();
                im.onload = () => {
                    const s = Math.min(1, 640 / Math.max(im.width, im.height));
                    const c = document.createElement('canvas');
                    c.width = Math.max(1, Math.round(im.width * s));
                    c.height = Math.max(1, Math.round(im.height * s));
                    c.getContext('2d').drawImage(im, 0, 0, c.width, c.height);
                    done(c.toDataURL('image/jpeg', 0.72));
                };
                im.onerror = () => done(null);
                im.src = r.result;
            };
            r.onerror = () => done(null);
            r.readAsDataURL(f);
        };
        i.click();
    })()""",
)

@Composable
actual fun rememberPhotoPicker(onPicked: (String?) -> Unit): PhotoPicker {
    val deliver by rememberUpdatedState(onPicked)
    return remember {
        object : PhotoPicker {
            override val hasCamera = false // the browser's chooser already offers the camera on phones
            override fun pick() = jsPickImage { deliver(it.str()) }
            override fun takePhoto() = pick()
        }
    }
}

@Composable
actual fun ExerciseVideo(url: String, description: String, modifier: Modifier) {
    val still = remember { platform.reducedMotion() }
    HtmlElementView(
        factory = {
            document.createElement("video").unsafeCast<HTMLVideoElement>().apply {
                setAttribute("muted", "")
                setAttribute("playsinline", "")
                setAttribute("aria-label", description)
                muted = true
                loop = true
                autoplay = !still
                controls = still
                src = url
                style.setProperty("width", "100%")
                style.setProperty("height", "100%")
                style.setProperty("object-fit", "cover")
                style.setProperty("border-radius", "16px")
                style.setProperty("background", "transparent")
            }
        },
        modifier = modifier,
        onRelease = { it.pause(); it.removeAttribute("src"); it.load() },
    )
}

// ---- Browser back button ----
// Each open sheet (or a tab other than Feed) adds a browser history entry, so the
// back button closes it instead of leaving Setmate.
private fun jsPushState(): Unit = js("history.pushState({ setmate: Date.now() }, '')")
private fun jsBack(): Unit = js("history.back()")
private fun jsOnPop(cb: () -> Unit): Unit = js("window.addEventListener('popstate', () => cb())")

private object WebBack {
    private class Entry(val onBack: () -> Unit)

    private val stack = mutableListOf<Any>()
    private var skip = 0
    private var listening = false

    fun push(onBack: () -> Unit): Any {
        if (!listening) {
            listening = true
            jsOnPop {
                if (skip > 0) skip-- else (stack.removeLastOrNull() as? Entry)?.onBack?.invoke()
            }
        }
        return Entry(onBack).also { stack += it; jsPushState() }
    }

    /** The app closed it itself: drop its history entry too. */
    fun remove(e: Any) {
        val i = stack.indexOf(e)
        if (i < 0) return
        if (i == stack.lastIndex) {
            stack.removeAt(i)
            skip++
            jsBack()
        } else {
            stack.removeAt(i) // an entry below the top: leave history alone, its slot just goes unused
        }
    }
}

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (!enabled) return@DisposableEffect onDispose {}
        val e = WebBack.push { current() }
        onDispose { WebBack.remove(e) }
    }
}
