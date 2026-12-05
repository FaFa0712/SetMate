plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "app.setmate"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    defaultConfig {
        applicationId = "app.setmate"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "2.0"
    }
    buildFeatures { compose = true }
    buildTypes {
        release {
            // R8 shrinks and optimises the app; the libraries bring their own keep rules
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Same key as the first Setmate APK, so it installs as an update over it.
            // For the Play Store, make a real upload key and sign with that instead.
            signingConfig = signingConfigs.getByName("debug")
        }
        // The release build, but debuggable: for testing it against the local emulators
        create("staging") {
            initWith(getByName("release"))
            isDebuggable = true
            matchingFallbacks += "release"
        }
    }
}

dependencies {
    implementation(project(":shared"))
    implementation("androidx.activity:activity-compose:1.13.0")
}
