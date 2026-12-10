# Changelog

All notable changes to AstoScan are documented here.
Format based on [Keep a Changelog](https://keepachangelog.com/), versioning follows
[Semantic Versioning](https://semver.org/).

## [1.0.0] - 2026-12-10

First release of AstoScan, a fork of FairScan 2.5.0.

### Added
- New Material You / Material 3 identity: custom crimson theme, dark and light modes,
  dynamic color on Android 12+, new original launcher icon and empty-state illustrations.
- Home screen with quick scan action, recent documents, storage summary and resume card.
- Document gallery backed by Room: grid and list views, search (name, folder, OCR text),
  sorting by date, name, size and last modification.
- Folders and collections: create, rename, delete, move documents.
- Favorites.
- Multi-selection with batch delete, duplicate, favorite, move, share and export.
- Document editor for saved scans: page preview with zoom, reorder, delete, rotate,
  re-crop, per-page filters, rename, favorite, add pages, OCR extraction.
- Export engine with PDF, PNG, JPEG and ZIP output.
- PDF options: automatic/A4/A5/Letter paper, portrait/landscape, margins, searchable OCR
  text layer, quality presets.
- JPEG quality control, page selection, custom filenames.
- Multi-document export packed into a single ZIP, plus Android Sharesheet integration.
- OCR text screen: per-page recognized text, copy to clipboard, attach text to a document
  for later search.
- Settings: theme mode, dynamic color, default filter, export defaults, PDF defaults,
  JPEG quality, export directory, OCR languages, privacy and licenses.
- Offline OCR language management (download on demand only).
- Room metadata storage, document lifecycle (rename, duplicate, delete files), storage
  error handling.
- Unit tests for navigation, document repository (Room), PDF generation, OCR text
  grouping, ZIP writing, image encoding and the existing image-processing suite.

### Changed
- Rebranded the application to AstoScan (`app.astoscan`) with an independent visual
  identity, while keeping the FairScan scanning pipeline and its GPL-3.0 licensing.
- Export screen rewritten around explicit format/quality options.
- Navigation rewritten around Home / Gallery / Settings tabs plus scanning routes.

### Inherited from FairScan 2.5.0
- CameraX capture, LiteRT document segmentation, automatic perspective correction,
  OpenCV enhancement, Tesseract OCR, PDFBox PDF generation, manual crop screen,
  photo import, external "scan to PDF" intent support.
