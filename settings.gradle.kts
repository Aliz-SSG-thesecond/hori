pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Hori"
include(":app")

// B1: the baseline-profile generator lives in ./baselineprofile. It needs the
// `androidx.baselineprofile` plugin and the benchmark dependencies, which are
// not in the offline Gradle cache, so it is opt-in:
//
// 1. uncomment include(":baselineprofile") below,
// 2. apply libs.plugins.androidx.baselineprofile in app/build.gradle.kts,
// 3. uncomment the `benchmark` build type there too.
//
// Then run (device or emulator attached, network available):
//   ./gradlew :baselineprofile:pixel6Api35BenchmarkAndroidTest
// include(":baselineprofile")
