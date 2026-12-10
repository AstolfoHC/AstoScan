# Third-party licenses

AstoScan is a fork of FairScan and is licensed under **GPL-3.0-only**. The following
components are used. Their full license texts are shipped inside the APK and browsable from
*Settings → Open-source licenses* (generated with AboutLibraries).

## Runtime libraries

| Component | Version | License |
|-----------|---------|---------|
| AndroidX Core, Activity, Lifecycle, DataStore, DocumentFile | various | Apache License 2.0 |
| Jetpack Compose (UI, Foundation, Material 3) | Compose BOM 2026.09.00 | Apache License 2.0 |
| CameraX (core, camera2, lifecycle, view) | 1.6.2 | Apache License 2.0 |
| Kotlin standard library, kotlinx.coroutines | 2.4.21 / 1.11.0 | Apache License 2.0 |
| kotlinx.serialization | 1.12.0 | Apache License 2.0 |
| kotlinx.collections.immutable | 0.5.2 | Apache License 2.0 |
| Room (runtime, ktx, compiler) | 2.8.5 | Apache License 2.0 |
| OpenCV (org.opencv:opencv) | 4.12.0 | Apache License 2.0 |
| LiteRT / TensorFlow Lite (litert, litert-support, litert-metadata) | 1.4.1 | Apache License 2.0 |
| Tesseract4Android (tesseract + leptonica + libjpeg/libpng) | 4.9.0 | Apache License 2.0 |
| PDFBox-Android | 2.0.27.0 | Apache License 2.0 |
| Zoomable (net.engawapg.lib) | 2.16.0 | Apache License 2.0 |
| Reorderable (sh.calvin.reorderable) | 3.1.0 | Apache License 2.0 |
| AboutLibraries (com.mikepenz) | 15.3.0 | Apache License 2.0 |

## Test-only libraries

| Component | Version | License |
|-----------|---------|---------|
| JUnit 4 | 4.13.2 | Eclipse Public License 1.0 |
| AssertJ | 3.27.7 | Apache License 2.0 |
| Robolectric | 4.16 | MIT License |
| AndroidX Test Core | 1.7.0 | Apache License 2.0 |
| Room testing | 2.8.5 | Apache License 2.0 |

## Models and data

| Component | Origin | License |
|-----------|--------|---------|
| Document segmentation model (LiteRT) | https://github.com/pynicolas/fairscan-segmentation-model | GPL-3.0 |
| Tesseract language data (`tessdata_fast`) | https://github.com/tesseract-ocr/tessdata_fast | Apache License 2.0 |

## Fonts

| Component | License |
|-----------|---------|
| TesseractGlyphLessFont (invisible OCR text layer) | Apache License 2.0 |

## Notes

- The segmentation model is downloaded at build time from the upstream FairScan model
  repository. It is itself GPL-3.0, compatible with AstoScan.
- OCR language files are downloaded at runtime only when the user requests them.
- No proprietary or non-free component is intentionally used. If you notice one, please
  report it so it can be removed or documented.
