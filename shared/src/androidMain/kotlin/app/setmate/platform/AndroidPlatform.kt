package app.setmate.platform

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.Settings
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.exifinterface.media.ExifInterface
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.app
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone
import kotlin.math.max

class AndroidPlatform(private val ctx: Context) : Platform {
    /**
     * Debug builds only: with a file named use-emulator in the app's files folder
     * (adb shell run-as app.setmate touch files/use-emulator) the app talks to the
     * local Firebase emulators on the computer, in the same demo project as the web
     * app opened with ?emulator, so both can be tested together without real data.
     */
    private val firebase: FirebaseApp = run {
        val debuggable = (ctx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable || !File(ctx.filesDir, "use-emulator").exists()) return@run Firebase.app
        val options = FirebaseOptions.Builder(Firebase.app.options).setProjectId("demo-gimmy").build()
        val app = FirebaseApp.getApps(ctx).firstOrNull { it.name == "emulator" } ?: FirebaseApp.initializeApp(ctx, options, "emulator")
        Firebase.auth(app).useEmulator("10.0.2.2", 9099)
        Firebase.firestore(app).useEmulator("10.0.2.2", 8080)
        app
    }
    override val auth: Auth = AndroidAuth(Firebase.auth(firebase))
    override val store: Store = AndroidStore(Firebase.firestore(firebase))
    override val isWeb = false
    override val siteUrl = "https://setmate.web.app/"

    /** The activity on screen, set by MainActivity. */
    var activity: ComponentActivity? = null
    private var launchAction: String? = null
    private val foreground = mutableListOf<() -> Unit>()
    private val prefs get() = ctx.getSharedPreferences("setmate", Context.MODE_PRIVATE)

    override fun getPref(key: String): String? = prefs.getString(key, null)
    override fun setPref(key: String, value: String?) {
        prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }

    override fun isOnline(): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    override suspend fun share(title: String, text: String, url: String): String? {
        val a = activity ?: return null
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, "$text $url")
        a.startActivity(Intent.createChooser(send, title))
        return null
    }

    override suspend fun fetchText(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            try {
                if (c.responseCode in 200..299) c.inputStream.bufferedReader().readText() else null
            } finally {
                c.disconnect()
            }
        }.getOrNull()
    }

    override fun decodeImage(bytes: ByteArray): ImageBitmap? =
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()

    override fun reducedMotion(): Boolean =
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    override fun setChromeDark(dark: Boolean) {
        val a = activity ?: return
        val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        a.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override val canInstall: State<Boolean> = mutableStateOf(false)
    override fun install() {}

    override fun takeLaunchAction(): String? = launchAction.also { launchAction = null }

    /** Reads which home-screen shortcut opened the app. */
    fun handleIntent(intent: Intent?) {
        launchAction = intent?.getStringExtra("setmate.action")
        intent?.removeExtra("setmate.action")
    }

    override fun onForeground(listener: () -> Unit) {
        foreground += listener
    }

    fun resumed() = foreground.toList().forEach { it() }

    private val background = mutableListOf<() -> Unit>()
    override fun onBackground(listener: () -> Unit) {
        background += listener
    }

    fun paused() = background.toList().forEach { it() }

    override fun now(): Long = System.currentTimeMillis()
    override fun utcOffsetMinutes(millis: Long): Int = TimeZone.getDefault().getOffset(millis) / 60000
}

/** Reads a photo, turns it the right way up, shrinks it to 640 px and returns a JPEG data URL. */
internal suspend fun photoToDataUrl(activity: Activity, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val cr = activity.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 640) sample *= 2
        val raw = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return@runCatching null
        val rotation = cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val scale = minOf(1f, 640f / max(raw.width, raw.height))
        val m = Matrix().apply { postScale(scale, scale); postRotate(rotation) }
        val out = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
        val bytes = ByteArrayOutputStream().use { s -> out.compress(Bitmap.CompressFormat.JPEG, 72, s); s.toByteArray() }
        if (out !== raw) out.recycle()
        raw.recycle()
        "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }.getOrNull()
}
