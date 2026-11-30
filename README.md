# Hori

An Instagram-Reels-style player, except the reels come from folders on your own
device instead of a server.

No account, no upload, no network access at all — the app does not even declare
the `INTERNET` permission.

## What it does

- **First run** asks you to pick one or more folders (Storage Access Framework).
  You can add or remove folders later in Settings.
- **Reels** are the playable files inside those folders: videos *and* photos,
  five folder levels deep.
- Reels play in a **random order** — freshly shuffled each launch or rescan, but
  stable while you are watching so nothing jumps under your thumb.
- **Swipe up/down** to move between reels. Neighbouring pages are pre-decoded, so
  swipes land on a rendered frame.
- **Tap** to pause/resume, **long-press** for 2× speed, **drag** the bottom line
  to seek.
- **Mute is global and sticky.** Toggle it once and it survives every swipe and
  every restart. First run starts muted.

## Requirements

- Android Studio Ladybug (or newer)
- JDK 17
- Android SDK 35, min SDK 24

## Build

```bash
# The wrapper binaries are not committed, so generate them once:
gradle wrapper --gradle-version 8.9

./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

Or just open the project in Android Studio and press Run — it will offer to
generate the missing wrapper.

## Structure

```
app/src/main/java/com/hori/app/
  HoriApp.kt              Application; registers Coil's video-frame decoder
  MainActivity.kt         Single activity, edge-to-edge
  data/
    ReelMedia.kt          ReelMedia + SourceFolder models
    Saf.kt                Tree display name, persist/release read grants
    PreferencesStore.kt   DataStore: folders, mute, onboarding flag
    MediaScanner.kt       Recursive SAF walk (depth 5), incremental emission
  playback/
    PlayerPool.kt         Lease-based ExoPlayer pool
  ui/
    HoriRoot.kt           Routing: loading -> onboarding / reels / settings
    ReelsViewModel.kt     Derived media flow, folder actions, shuffle seed
    components/
      ReelPage.kt         Video + photo pages, gestures, scrubber, chrome
      FolderRow.kt        Folder list row
      FolderPicker.kt     SAF folder picker with persisted grant
    screens/
      OnboardingScreen.kt
      ReelsScreen.kt      VerticalPager, empty states, settings entry
      SettingsScreen.kt
    theme/Theme.kt
```

## Design notes

**Why SAF instead of MediaStore.** The requirement was "the user chooses the
locations". MediaStore can only be scoped to everything-or-nothing without
`MANAGE_EXTERNAL_STORAGE`, which Google restricts heavily. A granted tree uri is
precise, needs no manifest permission, and is Play-approval friendly.

**Why a player pool.** One shared ExoPlayer blanks the surface on every media
swap. A pool gives each composed page its own player, so neighbours are already
prepared. Leasing (not `index % N`) prevents two pages from sharing a player
while a fling settles.

**Why the shuffle is seed-based.** A plain `shuffled()` per emission would
reorder the list mid-scan and swap the reel under the user's thumb. Deriving the
order from a per-scan seed keeps it stable for the whole pass, and changing the
seed gives a new order on the next launch or rescan.

**Playback ownership.** Exactly one page is active: `foreground && !scrolling &&
index == currentPage`. Every page drives its player from that single flag, so
backgrounding the app pauses everything without extra lifecycle plumbing.

## Before shipping to Play

- Generate a real adaptive icon (`res/drawable/ic_launcher.xml` is a placeholder).
- Add a `signingConfig` for release builds.
- Remove `-dontobfuscate` from `app/proguard-rules.pro`.
- Host a privacy policy URL for the listing. The app collects nothing and has no
  network permission, which makes the policy trivial to write.
