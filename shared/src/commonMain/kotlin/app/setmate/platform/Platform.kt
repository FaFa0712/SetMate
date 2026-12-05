package app.setmate.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/** Everything Setmate needs from the device it runs on. Set once at start-up. */
interface Platform {
    val auth: Auth
    val store: Store
    val isWeb: Boolean

    /** The web address of Setmate, ending in "/" (used for links in emails and shared links). */
    val siteUrl: String

    fun getPref(key: String): String?
    fun setPref(key: String, value: String?)
    fun isOnline(): Boolean

    /** Opens the share sheet, or copies the link. Returns a message to show, if any. */
    suspend fun share(title: String, text: String, url: String): String?
    suspend fun fetchText(url: String): String?
    fun decodeImage(bytes: ByteArray): ImageBitmap?

    /** True when the person asked their device for less motion. */
    fun reducedMotion(): Boolean

    /** Matches the status bar / browser bar to the theme. */
    fun setChromeDark(dark: Boolean)

    /** Web only: true when the browser offers to install Setmate. */
    val canInstall: State<Boolean>
    fun install()

    /** A home-screen shortcut the app was opened with: "food", "new" or null. Read once. */
    fun takeLaunchAction(): String?

    /** Called whenever the app comes back to the foreground. */
    fun onForeground(listener: () -> Unit)

    /** Called when the app goes to the background or the page is closed (a chance to save). */
    fun onBackground(listener: () -> Unit)

    /** Current time in milliseconds since 1970. */
    fun now(): Long

    /** Minutes to add to UTC for local time at [millis] (e.g. 120 in Romania in summer). */
    fun utcOffsetMinutes(millis: Long): Int
}

lateinit var platform: Platform

/** True once [platform] has been set (Android can re-create the activity in a running app). */
val platformReady: Boolean get() = ::platform.isInitialized

/** Photo picker: [pick] opens the gallery / file chooser; [takePhoto] opens the camera where there is one. */
interface PhotoPicker {
    val hasCamera: Boolean
    fun pick()
    fun takePhoto()
}

/**
 * The returned picker delivers a small JPEG (longest side 640 px) as a data URL,
 * or null if the photo couldn't be read. Nothing is delivered if the person cancels.
 */
@Composable
expect fun rememberPhotoPicker(onPicked: (String?) -> Unit): PhotoPicker

/** A looping, muted exercise animation from [url]. */
@Composable
expect fun ExerciseVideo(url: String, description: String, modifier: Modifier)

/** Handles the phone's back button (Android) or the browser's back button (web). */
@Composable
expect fun BackHandler(enabled: Boolean, onBack: () -> Unit)
