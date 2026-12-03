# Roadmap

Hori's hard constraint is that it never talks to a network: no `INTERNET`
permission, no account, no analytics. Everything below fits inside that rule.

Effort is a rough guess: **S** ≈ a day, **M** ≈ a few days, **L** ≈ a week or
more.

## Near term

| Feature | Why it matters | Effort |
| --- | --- | --- |
| **Resume across launches** | `PlaybackMemory` is session-only today; remember the reel + position after a restart. | S |
| **Exclude sub-folders** | Camera rolls often contain screenshots or voice notes you don't want in the feed. | S |
| **Sleep timer** | Stop playback after N minutes, for falling asleep to video. | S |
| **Seek-preview thumbnails** | Show a frame under the scrubber while dragging. | M |
| **Per-folder filters** | "Videos only" for one folder, "all" for another. | M |
| **Batch actions in the grid** | Select several reels to share or delete at once. | M |

## Playback & UX

- **Playback speed memory per folder** — remember 1.5× for lecture folders.
- **Loop toggle** — loop one reel vs. advance to the next.
- **Background audio / picture-in-picture** — keep audio when leaving the app.
- **Subtitle sidecars** — pick up `.srt` / `.vtt` files next to a video.
- **A/B repeat** — loop a chosen section of a video.
- **Swipe direction option** — up-next vs. down-next.
- **Double-tap zones** — left rewinds 10 s, right forwards 10 s.
- **Haptics intensity setting.**

## Library & organization

- **Named roots** — label folders ("Camera", "Downloads").
- **Smart filters** — duration, orientation, resolution, recently added.
- **Tags / collections** — user-defined groups that survive a rescan.
- **Unwatched indicator** — badge or dim reels already seen.
- **Search by filename** with offline prefix matching.
- **Duplicate detection** via size + partial hash.

## Media management

- **Trash with undo** instead of the current permanent delete.
- **Rename files** through the SAF provider.
- **Move between granted folders.**
- **Export a saved group** as an `.m3u` playlist file.

## Accessibility & localization

- **More locales** — the string table is already externalised.
- **TalkBack audit** of seek, mute, and menu ordering.
- **Dynamic type / large fonts** pass.
- **High-contrast theme** and reduced-motion handling.
- **Screen-reader descriptions for photos.**

## Privacy & security

- **App lock** — biometric or PIN gate on launch.
- **Hide folders** from the feed without revoking the grant.
- **No-screenshot mode** for sensitive libraries.
- **Panic gesture** to blank the screen.

## Performance

- **Baseline profile** — ~20–30% faster cold start (needs the benchmark module).
- **Thumbnail disk cache** for the grid.
- **Prefetch next N metadata** while scrolling.
- **Startup tracing** with Macrobenchmark.

## Platform & distribution

- **Predictive back** for Android 14+.
- **Home-screen widget** that resumes the last reel.
- **Foldable / tablet layout** with a grid + player split.
- **Android TV** remote-friendly build.
- **F-Droid** and **Obtainium** listings.
- **Reproducible builds** with signed checksums.

## Deliberately out of scope

Cloud sync, recommendations, social features, and anything that needs an account
or the `INTERNET` permission. Those would change what Hori is.

## How to help

Pick a **Near term** item, open an issue, and send a pull request. See
[CONTRIBUTING.md](CONTRIBUTING.md).
