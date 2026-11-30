// B1: baseline profile generator.
//
// This module is intentionally NOT included in settings.gradle.kts yet: the
// `androidx.baselineprofile` plugin and the benchmark dependencies are not in
// the offline Gradle cache, so including it would break `--offline` builds.
// See README.md in this directory for the three-line enable step.
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.hori.app.baselineprofile"
    compileSdk = 35

    defaultConfig {
        minSdk = 28
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The module the profile is generated for.
    targetProjectPath = ":app"

    // The benchmark instruments itself.
    experimentalProperties["android.experimental.self-instrumenting"] = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

baselineProfile {
    // Write app/src/release/baseline-prof.txt so release builds ship it.
    saveInSrc = true
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}
