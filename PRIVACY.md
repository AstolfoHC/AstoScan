# AstoScan Privacy Policy

AstoScan is a privacy-first document scanner. **All document processing happens on your
device.**

## Data collection

AstoScan does **not** collect, transmit, sell or share any personal data. There is:

- no account and no sign-in,
- no advertising and no advertising SDK,
- no analytics, telemetry or crash reporting,
- no tracker,
- no cloud storage or server processing of your documents,
- no access to your contacts, location, microphone or other apps' data.

Scanned pages, recognized text and document metadata stay in AstoScan's private storage on
your device, plus whatever files you explicitly export or share.

## Network access

AstoScan declares the `INTERNET` permission for a single optional feature: downloading
Tesseract OCR language files (from the official Tesseract `tessdata_fast` repository on
GitHub) when you explicitly request a language in Settings. Nothing is uploaded; the app only
downloads a data file. You can use the app fully offline, including scanning, editing,
exporting and OCR with already-installed languages.

When you share or export a file, the destination is chosen by you through the Android
system (Sharesheet or Storage Access Framework). AstoScan never sends documents anywhere by
itself.

## Permissions

| Permission | Why |
|------------|-----|
| `CAMERA` | Required to scan documents. |
| `INTERNET` | Only to download OCR language files on request. |
| `WRITE_EXTERNAL_STORAGE` (max SDK 28) | Only on Android 8–9, to save exported files to Downloads. |

Storage access on Android 10+ goes through the Storage Access Framework and MediaStore, so
AstoScan does not request broad storage access.

## Local storage

Documents are stored in the app's private directory (`filesDir/documents`). Metadata is stored
in a local Room database. Exported files are written to the location you choose. Uninstalling
the app removes its private data. Android backup may copy app data depending on your device
settings; AstoScan does not manage any remote backup.

## Android backup

AstoScan opts out of cloud backup for your documents, OCR data, logs and gallery database
(see `data_extraction_rules.xml` and `backup_rules.xml`), so Android's automatic backup
cannot silently upload your scans. Device-to-device transfer of the app data remains
possible if your device manufacturer supports it. Settings preferences are small and may be
backed up by the system.

## Children

AstoScan does not collect any data from anyone, including children.

## Changes

If this policy changes, the new version will be published with the source code of the app.

## Contact

Open an issue on the project repository or use the contact address published there. Because
AstoScan is open source, you can also audit the code yourself: it is in this repository.
