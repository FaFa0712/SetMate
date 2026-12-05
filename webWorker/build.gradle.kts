// The web app's service worker, in Kotlin: compiled to JavaScript as sw.js and
// shipped inside the web build (see the serviceWorker task in shared/).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
}

kotlin {
    js {
        browser {
            commonWebpackConfig { outputFileName = "sw.js" }
        }
        binaries.executable()
    }
}
