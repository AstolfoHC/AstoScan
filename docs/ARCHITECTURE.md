# Architecture

AstoScan is a fork of FairScan. The scanning pipeline comes from upstream; the
document management, gallery, editor, export engine and Material 3 UI were added
by AstoScan.

## Modules

| Module | Role |
|--------|------|
| `:app` | Android application: UI, ViewModels, document storage, export, OCR wiring |
| `:imageprocessing` | Pure Kotlin/OpenCV algorithms: detection, perspective, enhancement, bitonal packing, OCR geometry |
| `:evaluation` | Development-only tools to evaluate detection/enhancement quality on datasets (not shipped in the APK) |

## Layers in `:app`

```
app/src/main/java/app/astoscan/
├── AstoScanApp.kt        Application + AppContainer (dependency wiring)
├── MainActivity.kt       Activity-level wiring, Compose navigation, sharing/SAF
├── MainViewModel.kt      Scan session: pages, navigation, editor operations
├── SessionViewModel.kt   Owns the ScanSession (scratch or opened document)
├── data/
│   ├── db/               Room entities, DAOs, database
│   ├── DocumentRepository.kt   Gallery metadata + file lifecycle
│   ├── ScanSession.kt    Active session (scratch scan or saved document)
│   ├── ImageRepository.kt      Page files, metadata, caches (upstream)
│   ├── OcrLanguageRepository.kt
│   └── ...
├── domain/
│   ├── export/           ExportOptions, ExportEngine, ZipWriter
│   ├── OcrService.kt     Tesseract wrapper (upstream)
│   ├── Page.kt           Page model (upstream)
│   └── ...
├── platform/             Android implementations (PDF writer, image processor)
└── ui/
    ├── Navigation.kt     Sealed screens + navigation stack
    ├── components/       Shared Compose components
    ├── screens/          home, gallery, camera, crop, document, export, ocr, settings, about
    └── theme/            Material 3 theme, dynamic color
```

## Storage model

- `filesDir/documents/<documentId>/` contains `scanned_pages/` (processed images),
  `sources/` (original captures), `document.json` (page metadata) and `cover.jpg`.
- Room (`astoscan.db`) stores document metadata: name, dates, page count, folder,
  favorite flag, cover path, size, OCR text and last export format.
- The active session is either the scratch directory (`filesDir/session`) for a new
  scan or an opened document directory. Switching documents is handled by
  `ScanSession`, which recreates the page repository at the new root.
- Exports are generated in `cacheDir/pdfs` and then shared or copied to the
  destination chosen by the user (SAF tree or MediaStore Downloads).

## Data flow

1. CameraX produces frames; LiteRT segments the document; OpenCV detects the quad
   and corrects the perspective (`CameraViewModel` → `ImageProcessor`).
2. Captured pages are stored by `ImageRepository` inside the active session.
3. `MainViewModel` exposes pages, thumbnails and the current page to Compose.
4. When a scan is saved, `DocumentRepository` moves the session directory into the
   gallery and inserts its metadata in Room.
5. `ExportEngine` opens any document directory, rebuilds page images at the chosen
   quality and writes PDF/PNG/JPEG/ZIP files.
6. OCR text can be extracted with `OcrService`, displayed, copied and attached to a
   document; PDF export embeds an invisible searchable text layer.

## Threading

- Camera analysis, image processing, PDF generation, OCR and file I/O run on
  `Dispatchers.IO`/`Dispatchers.Default`.
- Compose state is updated from `viewModelScope`; heavy work is never done on the
  main thread.
- Page images are cached as compressed bytes (LRU) and decoded one page at a time.

## Navigation

`NavigationState` is a small stack of sealed `Screen` values. Tabs (Home, Gallery,
Settings) replace the stack; scanning screens (Camera, Editor, Crop, Export, OCR) and
overlays (About, Licenses, OCR languages) are pushed and popped.
