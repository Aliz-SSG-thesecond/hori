import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    // B1: uncomment together with the `benchmark` build type below and the
    // :baselineprofile include in settings.gradle.kts. See
    // baselineprofile/README.md - the plugin is not in the offline cache.
    // alias(libs.plugins.androidx.baselineprofile)
}

// Release signing is read from CI environment variables first, then from an
// untracked keystore.properties (see keystore.properties.example). When neither
// is present the release build is simply unsigned, so `assembleRelease` still
// works on a fresh clone.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

// Single source of truth for the app version. `versionName` is the display
// string (About screen) and matches the git tag; `versionCode` is derived from
// it, so the two can never drift apart or collide:
//   1.3.1 -> 10301, 1.4.0 -> 10400, 2.0.0 -> 20000
val horiVersionName = "1.3.1"
val horiVersionCode: Int = horiVersionName.split('.')
    .map { it.toIntOrNull() ?: 0 }
    .let { parts ->
        parts.getOrElse(0) { 0 } * 10_000 +
            parts.getOrElse(1) { 0 } * 100 +
            parts.getOrElse(2) { 0 }
    }

android {
    namespace = "com.hori.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hori.app"
        minSdk = 24
        targetSdk = 35
        versionCode = horiVersionCode
        versionName = horiVersionName
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("RELEASE_KEYSTORE_PATH")
                ?: keystoreProperties.getProperty("storeFile")
            if (storePath != null) {
                storeFile = rootProject.file(storePath)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                    ?: keystoreProperties.getProperty("storePassword")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                    ?: keystoreProperties.getProperty("keyAlias")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
                    ?: keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Only sign when a keystore was actually configured.
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }

        // B1: the build type the baseline-profile generator profiles. Uncomment
        // together with the plugin above.
        // create("benchmark") {
        //     initWith(getByName("release"))
        //     signingConfig = signingConfigs.getByName("debug")
        //     matchingFallbacks += listOf("release")
        //     isDebuggable = false
        // }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Hori ships no native libraries (ExoPlayer, Compose and Coil are pure
    // JVM/Kotlin; Room uses the platform SQLite), so per-ABI APKs would be
    // byte-for-byte identical. One universal APK is the right artifact.
    // If native code is ever added, enable splits like this:
    //
    // splits {
    //     abi {
    //         isEnable = true
    //         reset()
    //         include("arm64-v8a", "armeabi-v7a", "x86_64")
    //         isUniversalApk = true
    //     }
    // }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    // Core icon subset only. The extended pack (thousands of glyphs) is not
    // worth its dex and build cost for the seven extras Hori uses; those live
    // in ui/icons/HoriIcons.kt.
    implementation(libs.androidx.compose.material.icons.core)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)

    implementation(libs.coil.compose)
    implementation(libs.coil.video)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
