# :baselineprofile

Generates an ART baseline profile for Hori. The profile is compiled into release
builds and typically cuts cold-start time by 20-30% with no runtime cost.

It is **not wired into the build** by default, because it needs

- the `androidx.baselineprofile` Gradle plugin, and
- `androidx.benchmark:benchmark-macro-junit4` + `androidx.test.uiautomator`,

none of which are in the offline Gradle cache. Including the module would break
`./gradlew --offline` on a machine that has never resolved them.

## Enable (needs network + a device/emulator, API 28+)

1. `settings.gradle.kts` — uncomment the last line:

   ```kotlin
   include(":baselineprofile")
   ```

2. `app/build.gradle.kts` — uncomment the plugin alias:

   ```kotlin
   alias(libs.plugins.androidx.baselineprofile)
   ```

3. `app/build.gradle.kts` — uncomment the `benchmark` build type inside
   `buildTypes`:

   ```kotlin
   create("benchmark") {
       initWith(getByName("release"))
       signingConfig = signingConfigs.getByName("debug")
       matchingFallbacks += listOf("release")
       isDebuggable = false
   }
   ```

## Generate

```bash
# pick the device you have; the task name is :baselineprofile:<device>BenchmarkAndroidTest
./gradlew :baselineprofile:pixel6Api35BenchmarkAndroidTest
```

The result lands in `app/src/release/baseline-prof.txt`. Commit it. From then on
`assembleRelease` compiles it into the APK automatically, and the module can be
left enabled or disabled without affecting the app.

## Re-generate when

- the cold-start path changes materially (onboarding flow, feed composition), or
- a new large dependency is added to startup.
