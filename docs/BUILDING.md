# Building AstoScan

## Requirements

- **JDK 17 or newer** (JDK 21 is what CI uses)
- **Android SDK** with:
  - Platform 37 (`platforms;android-37.0`)
  - Build-tools 37 (`build-tools;37.0.0`)
  - Platform-tools
- A machine with at least 4 GB of free RAM and ~5 GB of disk for Gradle caches

## Setup

```bash
# Clone
git clone https://github.com/AstolfoHC/AstoScan
cd AstoScan

# Point Gradle to your Android SDK (or export ANDROID_HOME)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
```

`local.properties` is machine-specific and must never be committed.

## Common commands

```bash
# Debug APK (all ABIs, signed with the debug key)
./gradlew :app:assembleDebug

# Single-ABI debug APK
./gradlew :app:assembleDebug -Pandroid.injected.build.abi=arm64-v8a

# Unit tests (JVM + Robolectric)
./gradlew :imageprocessing:test :app:testDebugUnitTest

# Lint
./gradlew :app:lintDebug

# License headers
./gradlew licenseCheckForKotlin

# Unsigned release APK (requires no signing config)
./gradlew :app:assembleRelease

# Universal APK for all ABIs (single file, larger)
./gradlew :app:assembleRelease -PuniversalApk=true
```

Outputs:

- `app/build/outputs/apk/debug/AstoScan-<version>-<abi>.apk`
- `app/build/outputs/apk/release/` (unsigned unless signing is configured)

## Signing a release

Create or obtain a keystore, then pass the four Gradle properties (or put them in
`~/.gradle/gradle.properties`, never in the repository):

```properties
RELEASE_STORE_FILE=/absolute/path/to/release.keystore
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

Then:

```bash
./gradlew :app:assembleRelease
```

Verify the result:

```bash
scripts/verify-apk.sh app/build/outputs/apk/release/AstoScan-1.0.0-arm64-v8a.apk
```

## Troubleshooting

- **`SDK location not found`**: create `local.properties` or export `ANDROID_HOME`.
- **Out of memory**: increase `org.gradle.jvmargs` in `gradle.properties`.
- **Robolectric downloads**: the first unit test run downloads Android runtime jars;
  they are cached in `~/.m2`/Gradle caches afterwards.
- **Segmentation model**: it is downloaded at build time from the FairScan model
  repository and cached in `app/build/downloads/tflite`.
