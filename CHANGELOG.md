# Changelog

All notable changes to Hori are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.2] — 2026-12-04

### Added

- In-app language picker (English and Persian), independent of the system locale.
- Open-source licenses dialog in Settings.
- Splash screen matching the adaptive launcher icon.

### Changed

- Feed sorting and filtering run off the main thread.
- Random / newest / oldest / name ordering precomputes its sort keys, so large
  libraries no longer re-sort on every frame.
- Only the active reel prepares its decoder; neighbouring pages stay idle.
- Video posters decode at half the display size; the image disk cache grew from
  64 MB to 192 MB.
- A growing folder scan no longer shifts the reel you are watching.
- `PlayerView` / `SurfaceView` are recycled through a small pool while swiping.
- Release builds use R8 full mode.

### Fixed

- The scrubber no longer recomposes every 200 ms when the position barely moves.

## [1.1]

### Added

- Saved groups, liked reels, and a bookmark-based grid browser.
- Filter (all / videos / photos) and sort (random / newest / oldest / name).
- Folder access recovery when a persisted grant is lost.
- Share-a-copy fallback, delete-file action, and a per-reel overflow menu.

### Changed

- Reworked onboarding and settings copy, with accessibility labels throughout.

## [1.0]

### Added

- Initial release: Storage Access Framework folder playback, vertical reel feed,
  global mute, hold-to-2×, seek scrubber, and a stable random shuffle.
