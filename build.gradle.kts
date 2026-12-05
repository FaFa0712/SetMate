// Setmate: one Kotlin codebase for the Android app and the web app.
//   shared/      all screens, logic and the Firebase data layer (Android + web)
//   androidApp/  the Android app that wraps it
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.kotlin.multiplatform.library") version "9.5.3" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.compose") version "1.13.0" apply false
    id("com.google.gms.google-services") version "4.6.0" apply false
}
