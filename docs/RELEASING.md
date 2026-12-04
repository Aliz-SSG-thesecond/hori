# Releasing Hori

This page explains, in plain terms, how a release happens — what CI is, what the
workflow does, and the one-time setup that lets it sign the APK for you.

## What "CI" means here

CI (continuous integration) is code that runs on GitHub's servers. You do not
need a computer with Android Studio connected, and you do not build anything by
hand. You commit two files that describe *what to do*:

- `.github/workflows/ci.yml` — runs on every push to `master` and on pull
  requests. It builds a **debug** APK to prove the project still compiles.
- `.github/workflows/release.yml` — runs when you push a **tag** like `v1.2`.
  It builds a **signed, minified release** APK and publishes it as a GitHub
  Release.

GitHub reads those files and spins up a fresh Ubuntu machine for each run. The
logs and results appear under the repository's **Actions** tab.

## One-time setup: a signing key

Android requires release APKs to be signed. The key is yours to keep; it never
goes into the repo. Generate it once:

```bash
keytool -genkeypair -v -keystore hori-release.jks -alias hori \
  -keyalg RSA -keysize 2048 -validity 10000
```

You will be asked for a password and some identity details (name, org, etc.).
Remember the password and the alias (`hori`). **Back up `hori-release.jks`** —
if you lose it you cannot publish updates to an already-installed app; you would
have to ship a new package name.

## Put the key in repository secrets

GitHub Secrets are encrypted values that workflows can use but that never show up
in logs or in the code.

1. Turn the keystore into base64 text:

   ```bash
   # Linux
   base64 -w0 hori-release.jks > hori-release.jks.b64
   # macOS
   base64 -i hori-release.jks | tr -d '\n' > hori-release.jks.b64
   ```

2. In the repo: **Settings → Secrets and variables → Actions → New repository
   secret**. Create these four:

   | Name | Value |
   | --- | --- |
   | `RELEASE_KEYSTORE_BASE64` | contents of `hori-release.jks.b64` |
   | `RELEASE_KEYSTORE_PASSWORD` | the keystore password |
   | `RELEASE_KEY_ALIAS` | `hori` |
   | `RELEASE_KEY_PASSWORD` | the key password (often same as keystore) |

That is the only setup. From now on every tag is signed automatically.

## Cutting a release

1. Bump the version in `app/build.gradle.kts`:

   ```kotlin
   versionCode = 4      // must increase for every release
   versionName = "1.3"
   ```

   The About screen reads `BuildConfig.VERSION_NAME`, so it updates by itself.

2. Update `CHANGELOG.md`.

3. Commit and push to `master`:

   ```bash
   git add .
   git commit -m "Release 1.3"
   git push origin master
   ```

4. Create and push the tag:

   ```bash
   git tag -a v1.3 -m "Hori 1.3"
   git push origin v1.3
   ```

Pushing the tag is what triggers the release. Watch it under **Actions →
Release**.

## What the release workflow does

`.github/workflows/release.yml` runs these steps on a clean Ubuntu machine:

1. **Check out** the repo at the tagged commit.
2. **Install JDK 17** and set up Gradle caching.
3. **Decode the keystore** from `RELEASE_KEYSTORE_BASE64` into a temporary file.
   It is deleted with the machine when the job ends.
4. **Build** `./gradlew :app:assembleRelease` with the signing details passed as
   environment variables. Gradle signs the APK in place, so the output is
   `app/build/outputs/apk/release/app-release.apk`.
5. **Stage artifacts** as `Hori.apk`, `Hori-v1.3.apk`, and `SHA256SUMS.txt`.
6. **Publish a GitHub Release** for the tag and attach those files.

Because the asset is always named `Hori.apk`, this URL is stable forever and
always points at the newest version:

```
https://github.com/Aliz-SSG-thesecond/hori/releases/latest/download/Hori.apk
```

That is the link behind the download button in the README.

## How the build knows it is a release

The signing config in `app/build.gradle.kts` reads, in order:

1. environment variables (`RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`,
   `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) — used by CI;
2. `keystore.properties` at the repo root — used for local builds;
3. nothing — the release APK is then unsigned.

Release builds also enable R8 full mode, code minification, and resource
shrinking (see `gradle.properties` and `app/proguard-rules.pro`).

## Building a signed release locally (optional)

```bash
cp keystore.properties.example keystore.properties   # fill in the values
./gradlew :app:assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

Do not commit `keystore.properties` or the `.jks`; both are gitignored.

## Troubleshooting

- **No release appears.** Check the **Actions** tab. The tag must match `v*` and
  the workflow file must be on the default branch (`master`).
- **"Gradle wrapper JAR not found in the list of known checksums".** The
  committed `gradle/wrapper/gradle-wrapper.jar` does not match the declared
  Gradle version. An old wrapper can still download Gradle 8.9 locally, but
  `gradle/actions/setup-gradle` validates the JAR against Gradle's allowlist and
  rejects it. Regenerate the wrapper from the project root:

  ```bash
  ./gradlew wrapper --gradle-version 8.9 --distribution-type bin \
    --gradle-distribution-sha256-sum d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab
  git add gradle/wrapper/ && git commit -m "Regenerate Gradle 8.9 wrapper"
  ```

  After it runs, `sha256sum gradle/wrapper/gradle-wrapper.jar` should be
  `498495120a03b9a6ab5d155f5de3c8f0d986a449153702fb80fc80e134484f17` (the
  official 8.9 wrapper), and `./gradlew --version` should print `Gradle 8.9`.
- **"RELEASE_KEYSTORE_BASE64 secret is not set."** The secret name is wrong or
  was added to the wrong repository.
- **Signing fails / `storeFile` is null.** The base64 is malformed. Re-encode
  with `-w0` (Linux) so there are no line breaks.
- **`./gradlew: Permission denied`.** The wrapper script lost its executable
  bit: `git update-index --chmod=+x gradlew` and commit.
- **Missing Android SDK 35.** GitHub's Ubuntu image normally ships it. If not,
  add a step using `android-actions/setup-android@v3` to install
  `platforms;android-35`.
- **Re-running after a fix.** The release workflow only runs on a tag push. If
  the tag already exists, move it to the new commit:

  ```bash
  git tag -fa v1.2 -m "Hori 1.2"
  git push --force origin v1.2
  ```

## Why one APK instead of per-architecture APKs?

Hori has no native libraries, so every ABI would produce an identical APK. One
universal APK is smaller to manage and simpler to download. If native code is
ever added, the commented `splits { abi { … } }` block in `app/build.gradle.kts`
is ready to enable.
