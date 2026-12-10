# Releasing AstoScan

## Versioning

- `versionCode` is an integer that must increase on every published build
  (`app/build.gradle.kts`).
- `versionName` follows semantic versioning (`MAJOR.MINOR.PATCH`).
- Because ABI splits are enabled, `versionCode` is incremented by `abiCodes`
  offsets (0 for arm64-v8a, -1 for armeabi-v7a, -2 for x86_64), so publish a base
  versionCode that stays positive for every ABI.

## Release checklist

1. `CHANGELOG.md` is updated.
2. `./gradlew :app:testDebugUnitTest :imageprocessing:test` passes.
3. `./gradlew :app:lintDebug` passes.
4. `versionCode`/`versionName` are bumped.
5. A signed release APK is built with a **production keystore**.
6. The signature is verified:
   ```bash
   scripts/verify-apk.sh app/build/outputs/apk/release/AstoScan-<version>-arm64-v8a.apk
   ```
7. The SHA-256 checksum is published next to the APK:
   ```bash
   sha256sum app/build/outputs/apk/release/*.apk
   ```
8. A GitHub Release is created with tag `v<versionName>`, the APK, the checksums
   and the changelog.
9. `metadata/en-US/changelogs/<versionCode>.txt` is added for F-Droid.

## GitHub Actions signing secrets

The CI can build and sign release APKs when these repository secrets are
configured (Settings → Secrets and variables → Actions):

| Secret | Content |
|--------|---------|
| `ASTOSCAN_KEYSTORE_BASE64` | The keystore file, base64-encoded (`base64 -w0 release.keystore`) |
| `ASTOSCAN_KEYSTORE_PASSWORD` | Keystore password |
| `ASTOSCAN_KEY_ALIAS` | Key alias |
| `ASTOSCAN_KEY_PASSWORD` | Key password |

The keystore is decoded only inside the CI runner, used, and discarded with the
ephemeral workspace. It is never committed, never uploaded, and passwords are
passed through environment variables, never echoed.

Without these secrets, CI produces an **unsigned** release APK only to prove the
release build compiles. The artifact is explicitly named `*-unsigned` and must not
be distributed.

## F-Droid

The repository already follows the F-Droid metadata layout (`metadata/en-US/`).
When submitting to F-Droid:

- Use the `app.astoscan` application ID.
- The build uses no prebuilt APK and no proprietary dependency.
- The segmentation model is downloaded at build time from the FairScan model
  repository (GPL-3.0). F-Droid builds may need network access for this step; the
  `downloadTFLiteModel` task caches the file under `app/build/downloads/tflite`.
- Provide real screenshots in `metadata/en-US/images/phoneScreenshots/`.

F-Droid compatibility must be validated by F-Droid's own tooling before claiming
the app is published there.
