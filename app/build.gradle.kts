plugins {
    id("com.android.application")
}

android {
    namespace = "com.chesslens"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.chesslens"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.2"
        ndk { abiFilters += "arm64-v8a" }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // Stockfish is shipped as libstockfish.so (an executable) and run from the app's native-library folder.
    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/libstockfish.so"
        }
    }
}

tasks.withType<JavaCompile> { options.encoding = "UTF-8" }

// ---- APK naming: the deliverable is exactly build/export/ChessLens.apk (plus ChessLens_v0.2.apk) ----
// (AGP only lets you rename via internal variant APIs; a Copy task after assemble is stable across AGP versions.)
val exportApk = tasks.register<Copy>("exportApk") {
    from(layout.buildDirectory.dir("outputs/apk/debug")) { include("*.apk") }
    into(layout.buildDirectory.dir("export"))
    rename { "ChessLens.apk" }
    doLast {
        val out = layout.buildDirectory.file("export/ChessLens.apk").get().asFile
        check(out.exists() && out.length() > 100_000) { "ChessLens.apk missing or too small" }
        out.copyTo(layout.buildDirectory.file("export/ChessLens_v0.2.apk").get().asFile, overwrite = true)
    }
}
tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(exportApk) }
