package app.setmate.platform

import android.net.Uri
import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.setmate.ui.C
import app.setmate.ui.Ty
import app.setmate.ui.Txt
import androidx.core.content.FileProvider
import androidx.activity.ComponentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

@Composable
actual fun rememberPhotoPicker(onPicked: (String?) -> Unit): PhotoPicker {
    val ctx = LocalContext.current
    val activity = ctx as? ComponentActivity
    val scope = rememberCoroutineScope()
    val deliver by rememberUpdatedState(onPicked)
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    fun read(uri: Uri?) {
        if (uri == null || activity == null) return
        scope.launch { deliver(photoToDataUrl(activity, uri)) }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { read(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) read(cameraUri?.let(Uri::parse))
    }
    return remember(gallery, camera) {
        object : PhotoPicker {
            override val hasCamera = true
            override fun pick() = gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            override fun takePhoto() {
                val dir = File(ctx.cacheDir, "photos").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() } // only the newest shot is needed
                val file = File(dir, "shot-${System.currentTimeMillis()}.jpg")
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.photos", file)
                cameraUri = uri.toString()
                runCatching { camera.launch(uri) }.onFailure { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            }
        }
    }
}

@Composable
actual fun ExerciseVideo(url: String, description: String, modifier: Modifier) {
    val ctx = LocalContext.current
    val still = remember { platform.reducedMotion() }
    // Downloaded once into the app's cache, then played from there: it starts instantly
    // the next time, loops without re-downloading and works offline.
    var file by remember(url) { mutableStateOf<File?>(null) }
    var failed by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        val f = cachedVideo(ctx, url)
        if (f != null) file = f else failed = true
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val f = file
        when {
            f != null -> AndroidView(
                factory = { c -> LoopingVideo(c, f.path, autoplay = !still).apply { contentDescription = description } },
                modifier = Modifier.fillMaxSize(),
                onRelease = { it.release() },
            )
            failed -> Txt("Couldn’t load the video. Check your connection.", Ty.label, C.muted, Modifier.padding(20.dp), align = TextAlign.Center)
            else -> Txt("Loading the video…", Ty.label, C.muted)
        }
    }
}

private val videoLocks = HashMap<String, Mutex>()

/** The cached copy of [url], downloading it first if needed; null if that fails. */
private suspend fun cachedVideo(ctx: Context, url: String): File? =
    videoLocks.getOrPut(url) { Mutex() }.withLock {
        withContext(Dispatchers.IO) {
            val dir = File(ctx.cacheDir, "exercises").apply { mkdirs() }
            val f = File(dir, url.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_"))
            if (f.length() > 0 || download(url, f)) f else null
        }
    }

/** Saves [url] to [to], whole or not at all. */
private fun download(url: String, to: File): Boolean {
    val part = File(to.path + ".part")
    try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        try {
            if (c.responseCode !in 200..299) return false
            c.inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }
            val expected = c.contentLengthLong
            if (expected > 0 && part.length() != expected) return false // the connection dropped
        } finally {
            c.disconnect()
        }
        return part.renameTo(to)
    } catch (_: IOException) {
        return false
    } finally {
        part.delete()
    }
}

/**
 * A muted, looping video. Drawn on a TextureView so it clips to the rounded corners and
 * moves with the sheet (a VideoView's separate surface does neither). Tap to pause.
 */
private class LoopingVideo(c: Context, private val path: String, private val autoplay: Boolean) :
    TextureView(c), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var surface: Surface? = null
    private var videoW = 0
    private var videoH = 0

    init {
        surfaceTextureListener = this
        setOnClickListener { player?.let { if (it.isPlaying) it.pause() else it.start() } }
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        val s = Surface(st).also { surface = it }
        player = MediaPlayer().apply {
            setSurface(s)
            setVolume(0f, 0f)
            isLooping = true
            setOnVideoSizeChangedListener { _, vw, vh -> videoW = vw; videoH = vh; fit() }
            setOnPreparedListener { if (autoplay) it.start() else it.seekTo(1) } // reduced motion: first frame, tap to play
            setOnErrorListener { _, _, _ -> true }
            try {
                setDataSource(path)
                prepareAsync()
            } catch (_: Exception) {
                // a broken cache file: drop it so the next open downloads it again
                File(path).delete()
            }
        }
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = fit()
    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        release()
        return true
    }
    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    /** Fill the view and crop the overflow, like object-fit: cover on the web. */
    private fun fit() {
        if (videoW == 0 || videoH == 0 || width == 0 || height == 0) return
        val scale = maxOf(width.toFloat() / videoW, height.toFloat() / videoH)
        setTransform(Matrix().apply { setScale(videoW * scale / width, videoH * scale / height, width / 2f, height / 2f) })
    }

    fun release() {
        player?.release()
        player = null
        surface?.release()
        surface = null
    }
}

/**
 * The back button goes to whatever was opened last: a handler takes priority from the
 * moment it becomes enabled (a sheet opened over a tab closes before the tab changes),
 * the same order as the web app's browser history.
 */
@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher ?: return
    DisposableEffect(enabled, dispatcher) {
        if (!enabled) return@DisposableEffect onDispose {}
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = current()
        }
        dispatcher.addCallback(callback)
        onDispose { callback.remove() }
    }
}
