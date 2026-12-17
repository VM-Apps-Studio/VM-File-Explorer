# VM File Explorer

**VM File Explorer** is an offline-first, bilingual (English + Hindi) Android file manager built with Kotlin, Jetpack Compose, and Material 3. It pairs MiXplorer-style multi-tab and dual-pane power features with **Modern Android UI Engine 2.0** (borderless tonal surfaces, soft pill controls, and 1:1 bilingual typography).

## Current Features (v2.26.0)
- **Dual-Pane & Multi-Tab Browser:** Open, switch, and close multiple directory tabs, toggle dual-pane split view, navigate via clickable breadcrumbs, and drag-and-drop items across folders.
- **Direct 1-Tap Paste & Clipboard:** Tapping the top-bar Paste icon pastes/moves immediately with a brief confirmation toast; long-press clears the clipboard. Name collisions still open a safe conflict resolver (`Replace`, `Merge`, `Keep Both`, `Skip`).
- **System File Picker & SAF Provider:** Includes `ACTION_GET_CONTENT` picker mode and a registered `VmDocumentsProvider` with a direct **Downloads (VM)** root sorted newest-first.
- **Safe File Operations & Confirmations:** Atomic temp-file copy with `fd.sync()` and size verification before removing sources during Move/Replace/Merge. All permanent delete actions (Explorer, Recycle Bin, Privacy Vault, Duplicate Finder) require explicit confirmation dialogs.
- **Virtual Archive Browsing (`ZipEngine`):** Browse, add, remove, create, and extract `.zip` (with AES/ZipCrypto password support via `zip4j`), plus read/extract `.tar`, `.tar.gz`, and `.tgz` (via `commons-compress`), with Zip Slip path-traversal protection.
- **Privacy Vault & Folder Lock:** Real Android Keystore AES-GCM encryption for hidden files/folders with output verification before deleting originals.
- **Recycle Bin (Trash):** Soft delete with individual restore, Restore All, and permanent delete confirmation.
- **Advanced Batch Rename:** Find/replace (with regex), prefix/suffix, numbering formats, case conversion, extension scoping, and `{date}`/`{time}` tokens with live preview.
- **Built-in Viewers & Tools:** Text/code editor (edit + save), Markdown preview/source toggle, Image viewer, PDF renderer (`PdfRenderer`), Audio/Video player, APK Inspector with direct `installApk` flow (`REQUEST_INSTALL_PACKAGES`), Storage Analyzer, Duplicate Finder (size + SHA-256 hash), Apps Manager, and Local Wi-Fi Share Server.
- **Properties & Integrity:** File properties dialog with MD5, SHA-1, and SHA-256 hash computation, 1-tap copy, and hash comparison.
- **Theme, Time Format & Bilingual UI:** System / Light / Dark / AMOLED Pure Black modes, 6 accent themes, Text Size (`Small / Default / Large`), **12-hour (AM/PM) / 24-hour** time format switch (12H default), App Lock + Privacy PIN, and instant EN/HI switching (407 matched keys).

## Tech Stack
- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose + Material 3 (BOM 2024.10.01)
- **Persistence:** Jetpack DataStore Preferences
- **Archives:** `zip4j` 2.11.5, `commons-compress` 1.27.1
- **Navigation:** Navigation Compose (`ComponentGallery` is gated behind `BuildConfig.DEBUG`)
- **Min/Target SDK:** 26 / 35
- **CI/CD:** GitHub Actions (Node 24-compatible `checkout@v6`, `setup-java@v5`, `setup-gradle@v6`, `upload-artifact@v6`), dynamic Gradle version via `gradle/wrapper/gradle-wrapper.properties`, Dependabot (`github-actions` + `gradle`), and auto-approve + squash auto-merge workflow.

## Tests & Build
Unit tests live under `app/src/test/java/com/vm/fileexplorer/`:
- `StringResourcesTest` (EN/HI key parity + Devanagari verification)
- `ZipEngineTest` (ZIP round-trip + Zip Slip protection)
- `FileFormattersTest` (size/count formatting)
- `BatchRenameEngineTest` (batch rename rules & tokens)
- `ArchiveAndFormatSafetyTest` (supported archive extensions + 12H/24H time format + virtual path parsing)

Run tests and build locally:
```bash
gradle testDebugUnitTest --no-daemon
gradle assembleDebug --no-daemon
```
