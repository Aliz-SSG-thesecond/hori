<div align="center">

<h1>Hori</h1>

<p><strong>An Instagram-Reels-style player for the videos and photos already on your phone.</strong></p>

<p>No account · no upload · no network access</p>

<img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
<img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white">
<img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white">
<img alt="License: MIT" src="https://img.shields.io/badge/License-MIT-yellow?style=flat-square">
<img alt="No INTERNET permission" src="https://img.shields.io/badge/permissions-none-critical?style=flat-square">

<br><br>

<a href="https://github.com/Aliz-SSG-thesecond/hori/releases/latest/download/Hori.apk">
  <img alt="Download the latest APK" src="https://img.shields.io/badge/%E2%AC%87%20Download-APK-3DDC84?style=for-the-badge&logo=android&logoColor=white">
</a>
&nbsp;
<a href="https://github.com/Aliz-SSG-thesecond/hori/releases">
  <img alt="All releases" src="https://img.shields.io/badge/All%20releases-GitHub-181717?style=for-the-badge&logo=github&logoColor=white">
</a>

</div>

---

Hori turns folders on your phone into a full-screen, swipeable reel feed. It has
no account, no upload, no analytics, and no network access — it does not even
declare the `INTERNET` permission.

## Download

1. Download the latest **APK** from the [Releases page](https://github.com/Aliz-SSG-thesecond/hori/releases/latest)
   — or tap the button above for a direct link to `Hori.apk`.
2. Open the file on your phone and allow installing from this source when prompted.
3. Android may show a Play Protect "unsafe app" warning for any app installed
   outside the Play Store. This is expected for sideloaded APKs; tap **Install
   anyway**. Verify the download against `SHA256SUMS.txt` on the release page.

**Requirements:** Android 7.0 (API 24) or newer.

**One APK for every device.** Hori has no native libraries (ExoPlayer, Compose,
and Coil are pure JVM/Kotlin; Room uses the platform SQLite), so per-architecture
APKs would be byte-for-byte identical. The release is a single universal APK.

## Features

- **Your folders, your feed.** Pick folders with the Storage Access Framework;
  Hori recurses through nested folders (up to 20 levels deep). Add or remove
  folders any time in Settings.
- **Videos and photos together.** Everything playable becomes a reel.
- **Reel gestures.** Swipe up/down, tap to pause, long-press for 2×, drag the
  scrubber to seek, and pinch-to-zoom photos.
- **Pull down to reshuffle.** Rescans your folders and reshuffles the feed in
  place, so the view never jumps away from the reel you are on.
- **Sticky, global mute.** Toggle once; it survives every swipe and restart.
- **Saved groups and likes.** Bookmark any reel into a group, then browse them
  from the grid.
- **Filter and sort.** All / videos / photos, ordered random, newest, oldest, or
  by name.
- **Stable shuffle.** A per-scan seed means the order never jumps under your
  thumb while you watch.
- **Reel details.** Name, type, folder, size, duration, resolution, and
  modified time, from the per-reel menu.
- **Share a copy, or delete.** Both live in the per-reel menu.
- **English and Persian**, with an in-app language picker independent of the
  system locale.

<!-- Screenshots: drop phone images into docs/screenshots/ and publish a gallery
     here, for example:

     ## Screenshots

     <p align="center">
       <img src="docs/screenshots/01-feed.png" width="240" alt="Reel feed">
       <img src="docs/screenshots/02-settings.png" width="240" alt="Settings">
       <img src="docs/screenshots/03-groups.png" width="240" alt="Saved groups">
     </p>
-->

## Privacy by design

- The manifest declares **no `INTERNET` permission**, so nothing can be uploaded.
- Folder access is granted per-tree through SAF and is revocable at any time.
- No account, no analytics, no crash-reporting SDK.
- Saved groups, likes, and watched state live only in a local Room database.

See [`SECURITY.md`](SECURITY.md) for the full security policy and how to
report a vulnerability.

## Build from source

Requirements: **JDK 17** and **Android SDK 35**. The Gradle wrapper is committed.

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug        # with a device connected
```

The debug APK lands in `app/build/outputs/apk/debug/`.

## Release process

Releases are built and signed in CI. New to GitHub Actions? The
[release walkthrough](docs/RELEASING.md) explains every step, including how the
signing keystore and secrets work.

Publishing is a two-step flow:

1. Bump `versionCode` / `versionName` in `app/build.gradle.kts`
   (`BuildConfig.VERSION_NAME` feeds the About screen) and update `CHANGELOG.md`.
2. Commit, then tag and push:

   ```bash
   git tag -a v1.3 -m "Hori 1.3"
   git push origin v1.3
   ```

The **Release** workflow (`.github/workflows/release.yml`) builds a minified,
R8-full-mode APK, signs it, and attaches `Hori.apk`, `Hori-<tag>.apk`, and
`SHA256SUMS.txt` to the GitHub release.

### Signing secrets

Add these repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | `base64 -w0 hori-release.jks` |
| `RELEASE_KEYSTORE_PASSWORD` | keystore password |
| `RELEASE_KEY_ALIAS` | key alias (`hori`) |
| `RELEASE_KEY_PASSWORD` | key password |

Generate a keystore once (keep it safe — losing it means you cannot update an
already-installed app):

```bash
keytool -genkeypair -v -keystore hori-release.jks -alias hori \
  -keyalg RSA -keysize 2048 -validity 10000
```

For local signed builds, copy `keystore.properties.example` to
`keystore.properties` and fill it in, then run `./gradlew :app:assembleRelease`.

## Project layout

```
app/src/main/java/com/hori/app/
  HoriApp.kt              Application; Coil image loader + video decoder
  MainActivity.kt         Single activity, edge-to-edge
  data/                   Models, SAF helpers, scanner, Room, preferences
  playback/               ExoPlayer + PlayerView pools
  ui/                     Root routing, ViewModel, theme, icons
  ui/components/          Reel feed/page/grid, save sheet, images
  ui/screens/             Onboarding, reels, settings, groups
```

See [`ROADMAP.md`](ROADMAP.md) for planned work and
[`CHANGELOG.md`](CHANGELOG.md) for release notes.

## Contributing

Issues and pull requests are welcome. Please read
[`CONTRIBUTING.md`](CONTRIBUTING.md) first — the one hard rule is that Hori stays
offline.

## License

[MIT](LICENSE)
