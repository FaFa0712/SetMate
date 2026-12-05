import java.io.ByteArrayOutputStream
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// Everything Setmate shows and does, written once in Kotlin:
//   commonMain   screens, logic and the data layer (both apps)
//   androidMain  Android parts: Firebase Android SDK, photo picker, video player
//   wasmJsMain   web parts: Firebase JS SDK, file picker, video, browser history
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

val composeVersion = "1.13.0"

// Exercise animations live in web/exercises. The app reads exercises/list.json
// to know which ones exist (Firebase Hosting can't list a folder), so the list
// is written at build time from whatever files are there. MP4s are copied with
// their index first ("faststart"), so players start without fetching the end.
val exercisesDir = rootProject.layout.projectDirectory.dir("web/exercises")
val exerciseList = tasks.register("exerciseList") {
    val src = exercisesDir
    val out = layout.buildDirectory.dir("generated/exerciseList")
    inputs.dir(src)
    outputs.dir(out)
    doLast {
        val ok = Regex("^[a-z0-9-]+\\.(gif|png|jpe?g|webp|svg|mp4|webm)$", RegexOption.IGNORE_CASE)
        val files = src.asFile.listFiles().orEmpty().map { it.name }.filter { ok.matches(it) }.sorted()
        val dir = out.get().dir("exercises").asFile
        dir.mkdirs()
        dir.resolve("list.json").writeText(files.joinToString(",\n", "[\n", "\n]\n") { "  \"$it\"" })
        // ---- MP4 "faststart": put the index (moov) before the media (mdat) ----
        fun u32(b: ByteArray, o: Int): Long =
            ((b[o].toLong() and 0xFF) shl 24) or ((b[o + 1].toLong() and 0xFF) shl 16) or
                ((b[o + 2].toLong() and 0xFF) shl 8) or (b[o + 3].toLong() and 0xFF)
        fun u64(b: ByteArray, o: Int): Long = (u32(b, o) shl 32) or u32(b, o + 4)
        fun put32(b: ByteArray, o: Int, v: Long) { for (i in 0..3) b[o + i] = (v shr (24 - 8 * i)).toByte() }
        fun put64(b: ByteArray, o: Int, v: Long) { put32(b, o, v ushr 32); put32(b, o + 4, v and 0xFFFFFFFFL) }
        fun type(b: ByteArray, o: Int) = String(b, o + 4, 4, Charsets.ISO_8859_1)

        // Adds [by] to every chunk offset (stco/co64) in the atoms between [from] and [to].
        fun shift(m: ByteArray, from: Int, to: Int, by: Long): Boolean {
            var o = from
            while (o + 8 <= to) {
                val size = u32(m, o)
                if (size < 8 || o + size > to) return false
                val end = o + size.toInt()
                when (type(m, o)) {
                    "trak", "mdia", "minf", "stbl" -> if (!shift(m, o + 8, end, by)) return false
                    "stco" -> for (i in 0 until u32(m, o + 12).toInt()) {
                        val p = o + 16 + 4 * i
                        if (p + 4 > end) return false
                        val v = u32(m, p) + by
                        if (v > 0xFFFFFFFFL) return false
                        put32(m, p, v)
                    }
                    "co64" -> for (i in 0 until u32(m, o + 12).toInt()) {
                        val p = o + 16 + 8 * i
                        if (p + 8 > end) return false
                        put64(m, p, u64(m, p) + by)
                    }
                }
                o = end
            }
            return true
        }

        // The file rewritten with moov first, or null to copy it as it is (already
        // faststart, or a layout this doesn't handle: then nothing is risked).
        fun faststart(b: ByteArray): ByteArray? {
            val atoms = mutableListOf<Pair<String, IntRange>>()
            var o = 0
            while (o + 8 <= b.size) {
                val size = u32(b, o)
                if (size < 8 || o + size > b.size) return null // 64-bit or open-ended sizes: leave alone
                atoms += type(b, o) to (o until o + size.toInt())
                o += size.toInt()
            }
            if (o != b.size) return null
            val moov = atoms.singleOrNull { it.first == "moov" } ?: return null
            val mdats = atoms.filter { it.first == "mdat" }
            if (mdats.isEmpty() || mdats.any { it.second.first > moov.second.first }) return null
            val at = atoms.indexOfFirst { it.first != "ftyp" }
            if (atoms[at] === moov) return null // already first
            val m = b.copyOfRange(moov.second.first, moov.second.last + 1)
            if (!shift(m, 8, m.size, m.size.toLong())) return null
            val out = ByteArrayOutputStream(b.size)
            atoms.forEachIndexed { i, a ->
                if (i == at) out.write(m)
                if (a !== moov) out.write(b, a.second.first, a.second.last - a.second.first + 1)
            }
            return out.toByteArray()
        }

        files.forEach { name ->
            val bytes = src.file(name).asFile.readBytes()
            val fixed = if (name.endsWith(".mp4", ignoreCase = true)) faststart(bytes) else null
            dir.resolve(name).writeBytes(fixed ?: bytes)
            if (fixed != null) logger.lifecycle("exercises: $name now starts with its index")
        }
    }
}

// The service worker is Kotlin too (webWorker/), compiled to JavaScript as sw.js.
val serviceWorker = tasks.register<Sync>("serviceWorker") {
    dependsOn(":webWorker:jsBrowserDistribution")
    from(rootProject.layout.projectDirectory.dir("webWorker/build/dist/js/productionExecutable")) { include("sw.js") }
    into(layout.buildDirectory.dir("generated/serviceWorker"))
}

// Kotlin/Wasm's optimize step only notices changes to the .wasm, so a change that only touches
// js("…") glue code would ship the old glue. Rerun it whenever the compiler output changes at all.
tasks.matching { it.name == "compileProductionExecutableKotlinWasmJsOptimize" }.configureEach {
    inputs.files(tasks.named("compileProductionExecutableKotlinWasmJs"))
}

kotlin {
    android {
        namespace = "app.setmate.shared"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 26
        androidResources { enable = true }
        withHostTest {}
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "setmate"
        browser {
            commonWebpackConfig { outputFileName = "setmate.js" }
        }
        binaries.executable()
    }

    sourceSets {
        all {
            languageSettings.optIn("kotlin.io.encoding.ExperimentalEncodingApi")
        }
        commonMain.dependencies {
            implementation("org.jetbrains.compose.runtime:runtime:$composeVersion")
            implementation("org.jetbrains.compose.foundation:foundation:$composeVersion")
            implementation("org.jetbrains.compose.ui:ui:$composeVersion")
            implementation("org.jetbrains.compose.components:components-resources:$composeVersion")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            implementation(project.dependencies.platform("com.google.firebase:firebase-bom:35.2.0"))
            implementation("com.google.firebase:firebase-auth")
            implementation("com.google.firebase:firebase-firestore")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")
            implementation("androidx.activity:activity-compose:1.13.0")
            implementation("androidx.exifinterface:exifinterface:1.4.2")
        }
        wasmJsMain {
            languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop")
            resources.srcDir(exerciseList)
            resources.srcDir(serviceWorker)
            dependencies {
                npm("firebase", "13.4.0")
                implementation("org.jetbrains.kotlinx:kotlinx-browser:0.6.1")
            }
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "app.setmate.res"
    generateResClass = always
}
