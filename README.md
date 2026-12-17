# VM File Explorer

**VM File Explorer** is an offline-first Android file manager built with Kotlin, Jetpack Compose, and Material 3. It pairs multi-tab and dual-pane power-user features with **Modern Android UI Engine 2.0** (borderless tonal surfaces, soft pill controls, and clean typography). The app supports both English and Hindi inside the UI, while this repository documentation stays in English.

## Current Features (v2.33.0)
- **Dual-Pane, Multi-Tab & Virtual Groups:** Open, switch, and close multiple directory tabs, toggle side-by-side split view, organize selected items into color-coded Virtual Groups (expand, rename, recolor, add items, ungroup, or delete), and apply color tags with type filters (`All`, `Folders`, `Files`).
- **Direct 1-Tap Paste & Hidden Gestures:**
  - Tapping the top-bar **Paste** icon pastes or moves immediately with a brief confirmation notice (no interrupting popup).
  - **Long-press** the **Paste** icon to clear the clipboard with haptic feedback.
  - **Long-press** items to multi-select, then **hold and slide up or down** to reorder items manually inside a folder (guide line appears), or drop onto a folder / second pane to move.
  - **Pull to refresh** on directory listings.
- **In-App Step-by-Step User Guide:** Searchable, expandable **User Guide** right inside the navigation drawer covering every feature and hidden gesture (automatically updated with each release, bilingual inside the app).
- **Advanced Search & Content Filters:** Recursive search with borderless filter pills for **Size**, **Date**, multi-select **Category**, and **In Text** content search inside text/code files (up to 512 KB).
- **Network Tools (FTP Client & Wi-Fi Share):**
  - Pure-JDK passive-mode **FTP Client** supporting browse, upload, download to `Download/`, mkdir, and delete with confirmation.
  - **Saved FTP Servers** persisted in DataStore with Base64-safe encoding, optional password masking/remembering, and **1-tap connect**.
  - Local **Wi-Fi Share** HTTP server for browser-based transfers on the same Wi-Fi network.
- **Privacy Vault, Folder Lock & Encrypted Backups:**
  - Real **Android Keystore AES-GCM** encryption for hidden files/folders with output verification before deleting originals.
  - In-place **Folder Lock** with `.nomedia` protection.
  - **Export Backup:** Creates an **AES-256 password-encrypted ZIP** (`VM_Vault_Backup_*.zip`) in `Download/`.
  - **Restore Backup:** Import and re-encrypt backup ZIPs directly back into Vault (available even when Vault is empty after a reinstall or on a new phone).
- **Recycle Bin (Trash) & Safe File Operations:** Atomic temp-file copy with `fd.sync()` and size verification before removing sources during Move/Replace/Merge. Every permanent delete action (Explorer, Trash, Vault, Duplicates, FTP) requires explicit confirmation.
- **Virtual Archive Browsing (`ZipEngine`):** Browse, add, remove, create, and extract `.zip` (with AES/ZipCrypto password support via `zip4j`), plus read/extract `.tar`, `.tar.gz`, and `.tgz` (via `commons-compress`), with Zip Slip protection.
- **Batch Rename & Properties Hash:** Regex find/replace, prefix/suffix, numbering, case conversion, and `{date}`/`{time}` tokens with live preview; Properties dialog with MD5, SHA-1, and SHA-256 computation, 1-tap copy, and hash comparison.
- **Built-in Viewers, Tools & SAF Provider:** Text/code editor (edit + save), Markdown preview/source toggle (with a fixed 1-tap Copy button header on every code block), interactive HTML Live/Code viewer (`WebView` with clipboard bridge so in-page Copy buttons work), Image viewer, PDF renderer (`PdfRenderer`), Audio/Video player, APK Inspector with direct install (`REQUEST_INSTALL_PACKAGES`), Storage Analyzer, Duplicate Finder (size + SHA-256), Apps Manager, and `VmDocumentsProvider` with a **Downloads (VM)** root.
- **Appearance, Clock Format & Security:** System / Light / Dark / AMOLED Pure Black themes, 6 accent colors, Text Size (`Small / Default / Large`), **12-hour (AM/PM) / 24-hour** clock format switch (12H default), App Lock + Privacy PIN, and instant in-app language switching.

## Tech Stack
- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose + Material 3 (BOM 2024.10.01)
- **Persistence:** Jetpack DataStore Preferences
- **Archives:** `zip4j` 2.11.5, `commons-compress` 1.27.1
- **Navigation:** Navigation Compose (`ComponentGallery` is gated behind `BuildConfig.DEBUG`)
- **Min/Target SDK:** 26 / 35
- **CI/CD:** GitHub Actions (Node 24-compatible `checkout@v6`, `setup-java@v5`, `setup-gradle@v6`, `upload-artifact@v6`), dynamic Gradle version via `gradle/wrapper/gradle-wrapper.properties`, Dependabot (`github-actions` + `gradle`), and auto-approve + squash auto-merge workflow.


## In-App Updates (Hybrid Release Architecture)
VM File Explorer includes a **user-triggered** `Check for Updates` dialog in the navigation drawer. It never silently auto-updates: it reads `versions.json` from the shared public `VM-Apps-Studio/vm-app-releases` repository (no API rate limit and safe even if this source repository is later switched to Private), downloads the APK to `Download/` with progress, and launches the standard Android installer prompt.

One-time setup to activate automated release publishing:
1. Create one public repository named `VM-Apps-Studio/vm-app-releases` with an empty `versions.json` (`{}`).
2. Create a Fine-grained GitHub Personal Access Token scoped **only** to `VM-Apps-Studio/vm-app-releases` with **Contents: Read & Write**.
3. Save that token as a repository secret named `RELEASES_TOKEN` in this repository (and in any other VM Apps Studio repository).

Once configured, `.github/workflows/publish-release.yml` automatically publishes `vm-file-explorer-v<version>.apk` and updates `versions.json` whenever `app/build.gradle.kts` changes on `main`.

## Tests & Build
Unit tests live under `app/src/test/java/com/vm/fileexplorer/`:
- `StringResourcesTest` (string key parity & locale script verification)
- `ZipEngineTest` (ZIP round-trip + Zip Slip protection)
- `FileFormattersTest` (size/count formatting)
- `BatchRenameEngineTest` (batch rename rules & tokens)
- `ArchiveAndFormatSafetyTest` (supported archive extensions + 12H/24H time format + virtual path parsing)
- `SearchFilterTest` (search size/date/category/content filtering)
- `FtpClientTest` (Unix LIST entry parsing)
- `SavedFtpServerTest` (Base64-safe DataStore bookmark encoding & sorting)
- `AppUpdateCheckerTest` (`versions.json` parsing & version code comparison)

Run tests and build locally:
```bash
gradle testDebugUnitTest --no-daemon
gradle assembleDebug --no-daemon
```
