# Contributing to Hori

Thanks for wanting to help. Hori is a small, deliberately offline app, so a few
rules keep it that way.

## Ground rules

- **No network.** Don't add the `INTERNET` permission or any cloud dependency.
- **No telemetry or analytics**, and no crash-reporting SDKs.
- **Keep it small.** Prefer the dependencies already in the project.
- **Respect the data.** Media is read through SAF grants; never widen access.

## Before you start

For anything larger than a typo:

1. Open an issue describing the problem.
2. Wait for a short discussion so we don't duplicate work.

## Development

Requirements: JDK 17 and Android SDK 35. The Gradle wrapper is committed.

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug        # with a device connected
```

There is no automated UI test suite yet. Please test on a real device or emulator
and note which one in your pull request.

## Code style

- Kotlin official style (`kotlin.code.style=official`).
- Compose: hoist state, keep side effects out of composition.
- Match the surrounding code; avoid drive-by reformatting.
- Comments explain *why*, not *what*.

## Commit messages

Short imperative subject, then a body when the change needs context:

```
Fix scrubber jank on long videos

Only update progress when it moves more than 0.5%, so the scrubber
doesn't recompose every 200 ms.
```

## Pull requests

- Keep them focused: one concern per PR.
- Fill in the PR template, including how you tested.
- CI must pass (`:app:assembleDebug`).
- By contributing you agree your work is licensed under the project license.

## Reporting bugs

Use the bug report template. Include device, Android version, Hori version, and
reproduction steps. Never paste personal file paths.
