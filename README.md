<p align="center">
  <img src="app/src/main/ic_launcher-playstore.png" alt="AstoScan icon" width="120" />
</p>

<h1 align="center">AstoScan</h1>

<p align="center">
  A modern, private, offline-first document scanner for Android.
<br/><b>Scan. Organize. Edit. Export.</b>
</p>

<p align="center">
  <a href="https://github.com/AstolfoHC/AstoScan/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/AstolfoHC/AstoScan/actions/workflows/ci.yml/badge.svg" /></a>
  <a href="LICENSE"><img alt="License: GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue" /></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-green" />
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Compose-purple" />
</p>

---

## About

**AstoScan** is an Android document scanner with a Material You interface, a real document
gallery, a page editor and multi-format exports. Everything runs **on the device**: no account,
no ads, no tracking, no cloud.

> **AstoScan is a modified fork of [FairScan](https://github.com/pynicolas/FairScan).**
> The scanning pipeline (camera, document detection, perspective correction, image
> enhancement, OCR, PDF generation) comes from FairScan. AstoScan adds a completely new
> Material 3 interface, a persistent document gallery, folders, favorites, search, a document
> editor, PNG/JPEG/ZIP exports and more. See [NOTICE](NOTICE) for details.
> AstoScan is distributed under the **GNU GPL v3.0 only**, like the original project.

## Features

### Scanning
- CameraX preview with a custom LiteRT segmentation model for **real-time document detection**
- **Automatic perspective correction**, cropping and enhancement
- Multipage capture, photo import, flash, tap-to-focus
- Filters: original, color, grayscale, black & white
- Manual crop with magnifying glass, page rotation and reordering

### Gallery and organization
- Persistent gallery backed by **Room** and local files
- Grid or list view, search (including OCR text), sorting by date, name, size or modification
- **Folders** (create, rename, delete, move documents)
- **Favorites**
- Rename, duplicate, share, export and delete documents
- Multi-selection for batch operations

### Editor
- Page preview with zoom
- Reorder pages by drag and drop, delete, rotate, re-crop and change filters per page
- Add pages to an existing document
- Non-destructive pipeline: original captures are kept next to processed pages

### Exports
- **PDF**: automatic/A4/A5/Letter paper, portrait or landscape, configurable margins,
  searchable text layer (OCR) when a language is installed
- **PNG** and **JPEG**: one file per page, configurable JPEG quality
- **ZIP**: archive of the page images, or one global archive for several documents
- Quality presets (resolution + compression), page selection, custom filename
- Save through the **Storage Access Framework** or Android Downloads, share through the
  Android Sharesheet

### Text recognition
- Offline OCR powered by Tesseract
- French, English and many other languages, downloaded on demand
- Recognized text is displayed per page, copyable, attachable to the document for search
- Exported PDFs embed an invisible searchable text layer

### Privacy
- No account, no ads, no tracker, no telemetry
- Internet permission is only used for optional OCR language downloads
- See [PRIVACY.md](PRIVACY.md)

## Screenshots

Screenshots are not bundled yet. The previous upstream screenshots were removed because they
show FairScan's identity, not AstoScan's. Generate new ones on a device and drop them in
`metadata/en-US/images/phoneScreenshots/` before publishing.

## Tech stack

| Area | Technology |
|------|------------|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 (dynamic color, dark mode) |
| Camera | CameraX |
| Document detection | LiteRT (TensorFlow Lite) |
| Image processing | OpenCV |
| OCR | Tesseract (tesseract4android) |
| PDF | PDFBox-Android |
| Storage | Room, DataStore, Storage Access Framework |
| Async | Coroutines, Flow / StateFlow |

## Architecture

Detailed architecture: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

```
app/
  src/main/java/app/astoscan/
    data/            Room database, document repository, scan session, file management
    domain/          Page model, export engine, OCR service, image abstractions
    platform/        Android implementations (PDF writer, image processor, loader)
    ui/
      components/    Shared Compose components
      screens/       home, gallery, camera, crop, document, export, ocr, settings, about
      theme/         Material 3 theme and colors
    MainActivity.kt  Navigation and activity-level wiring
imageprocessing/     Pure image processing algorithms (OpenCV), reusable and unit tested
evaluation/          Development-only evaluation tools inherited from FairScan
```

- Documents live in `filesDir/documents/<id>/` (`scanned_pages/`, `sources/`, `cover.jpg`);
  Room stores their metadata.
- The current scan session is either a scratch directory or an opened document directory.
- Camera frames, page processing, PDF generation and OCR run on background dispatchers.

## Build

Full instructions: [docs/BUILDING.md](docs/BUILDING.md).
Requirements: JDK 17+ (JDK 21 recommended), Android SDK with platform 37 and build-tools 37.

```bash
# 1. Point Gradle to your SDK
echo "sdk.dir=/path/to/Android/sdk" > local.properties

# 2. Build the debug APK
./gradlew :app:assembleDebug

# Output: app/build/outputs/apk/debug/AstoScan-1.0.0-<abi>.apk
```

The segmentation model is downloaded automatically by the build from the upstream FairScan
model repository.

### Tests

```bash
./gradlew :imageprocessing:test :app:testDebugUnitTest
```

### Release

Release builds are minified and need a signing configuration (see
`app/build.gradle.kts`, `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
`RELEASE_KEY_PASSWORD`). Never publish an unsigned APK as a release.

## Known limitations

- Capture is manual (shutter button or volume keys); configurable auto-capture is not
  implemented yet.
- Page adjustments are the four filters (original, color, grayscale, black & white) plus
  automatic enhancement; there are no separate brightness/contrast sliders yet.
- French and English are the maintained translations. Other locales inherited from FairScan
  are kept, and untranslated strings fall back to English.
- The camera pipeline cannot be exercised in a headless CI; it is inherited from FairScan
  2.5.0 and must be validated on a real device.
- Release signing requires your own keystore. Builds produced by `assembleDebug` are signed
  with the Android debug key and must not be published as release APKs.

## Install

The app requires Android 8.0 (API 26) or newer.

> No signed Release APK is published yet: a production signing key has not been
> configured. Do not distribute debug builds. Once the maintainers publish a signed
> release, it will be available on the GitHub Releases page with its SHA-256 checksum.

Until then, you can install a locally built APK:

```bash
./gradlew :app:assembleDebug
adb install app/build/outputs/apk/debug/AstoScan-1.0.0-arm64-v8a.apk
```

The debug APK is signed with the Android debug key and is only meant for development.

## Privacy

AstoScan processes everything locally. See [PRIVACY.md](PRIVACY.md) for the full policy.

## License

AstoScan is free software: you can redistribute it and/or modify it under the terms of the
**GNU General Public License as published by the Free Software Foundation, version 3 only**
(`GPL-3.0-only`), the same license as FairScan.

```
Copyright 2026 The AstoScan authors

This program is free software: you can redistribute it and/or modify it under the terms of
the GNU General Public License as published by the Free Software Foundation, either version 3
of the License, or (at your option) any later version.
```

Original project: **FairScan**, Copyright 2025-2026 The FairScan authors,
<https://github.com/pynicolas/FairScan>.

Third-party components are listed in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

## Contributing

Pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) and the
[Code of Conduct](CODE_OF_CONDUCT.md) first. Release and signing instructions are in
[docs/RELEASING.md](docs/RELEASING.md).
