# VM File Explorer

**VM File Explorer** is an offline-first, bilingual (Hindi + English) Android file manager built with Kotlin, Jetpack Compose, and Material 3. It is inspired by MiXplorer's multi-tab browsing, drawer bookmarks, ZIP archive handling, and AMOLED dark aesthetics, paired with a strict token-driven UI/UX and Tier M architecture.

## Implemented Features (Phases 1–4)
- **Multi-Tab File Browser:** Open, switch, and close multiple directory tabs with clickable breadcrumb navigation.
- **Navigation Drawer:** Storage roots (Internal / SD Card) with free-space bars, default & custom pinned bookmarks, Storage Analyzer, Appearance settings, and debug Component Gallery.
- **File Operations & Batch Selection:** Long-press selection, Copy / Move / Paste banner, Rename, Delete (with confirmation), New Folder / New File, Properties, and recursive Search.
- **ZIP Engine:** Create `.zip` archives and extract `.zip` files with progress dialog and Zip Slip path-traversal protection.
- **View & Sort:** `List`, `Compact`, and `Grid` modes; sort by `Name`, `Date`, `Size`, `Type` (Asc/Desc); Show Hidden Files toggle.
- **Built-in Viewer & Storage Analyzer:** Text/Code/Log viewer (up to 512 KB + copy), Image viewer, and Storage Analyzer with category breakdown & 10 MB+ large files list.
- **Theme & Bilingual System:** System / Light / Dark / AMOLED Pure Black modes, 6 WCAG-checked accent themes, Text Size (`Small / Default / Large`), live Light+Dark preview, and instant EN/HI language switcher.

## Tech Stack
- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose + Material 3 (BOM 2024.10.01)
- **Persistence:** Jetpack DataStore Preferences
- **Navigation:** Navigation Compose
- **Min/Target SDK:** 26 / 35

## How to Build & Run
1. Open `vm-file-explorer/` in Android Studio (Ladybug or newer) with JDK 17+, or push to GitHub to trigger `.github/workflows/build-apk.yml`.
2. Run unit tests (`StringResourcesTest`, `ZipEngineTest`, `FileFormattersTest`):
   ```bash
   ./gradlew testDebugUnitTest
   ```
3. Build Debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
