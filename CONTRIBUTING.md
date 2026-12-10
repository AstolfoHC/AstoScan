# Contributing to AstoScan

Thanks for your interest! AstoScan is a fork of [FairScan](https://github.com/pynicolas/FairScan)
and is distributed under the **GNU GPL v3.0 only**. By contributing, you agree that your
contributions are licensed under the same terms.

## Before you start

- Search existing issues first.
- For large changes, open an issue describing the design before writing code.
- Never add trackers, ads, analytics or any network call that sends documents or personal
  data. AstoScan is privacy-first: pull requests breaking this are rejected.
- Do not copy code, icons or assets from non-free applications (including CamScanner).
  Only GPL-compatible, properly attributed sources are accepted.

## Build

```bash
echo "sdk.dir=/path/to/Android/sdk" > local.properties
./gradlew :app:assembleDebug
```

Requirements: JDK 17+ (21 recommended), Android SDK platform 37, build-tools 37.

## Tests

```bash
./gradlew :imageprocessing:test :app:testDebugUnitTest
```

Add tests for new logic. Pure algorithms belong to `imageprocessing` (JVM tests),
Android-dependent code to `app` (Robolectric or plain JUnit where possible).

## Code style

- Kotlin official style, 4-space indentation.
- Keep the existing architecture: `data`, `domain`, `platform`, `ui`.
- Every new source file must keep the GPL header used by the project.
- Prefer small, testable functions and coroutines for I/O.

## Translations

Translations live in `app/src/main/res/values-<locale>/strings.xml`. The English
`values/strings.xml` is the reference. French is maintained in-tree; other languages are
progressively updated. Untranslated strings fall back to English.

## Pull requests

- One feature or fix per pull request.
- Describe the change, how it was tested, and any device requirement.
- Do not commit build outputs, keystores, `local.properties` or SDK files.
