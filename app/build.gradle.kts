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
        versionCode = 1
        versionName = "0.1"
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
