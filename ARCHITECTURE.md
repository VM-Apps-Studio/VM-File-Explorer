# Architecture — VM File Explorer

## Size Tier
**Tier M (Medium)** — Single-module Android app organized by feature (`feature/*`) with a shared `core/` and `data/` layer.

## Folder Map
```text
app/src/main/java/com/vm/fileexplorer/
├── App.kt, MainActivity.kt        # Single Activity, edge-to-edge, pre-frame theme application
├── core/
│   ├── common/                    # AppResult, UiState, AppLogger, Constants
│   ├── di/                        # AppContainer (manual constructor injection)
│   ├── navigation/                # VmRoutes, VmNavHost
│   ├── ui/components/             # Shared composables used by 2+ features
│   └── ui/theme/                  # Color.kt, Type.kt, Shape.kt, Dimens.kt, Theme.kt
├── data/
│   ├── local/                     # ThemePreferencesDataStore
│   ├── filesystem/                # (Phase 2) Storage & ZIP wrappers
│   └── repository/                # PreferencesRepository, (Phase 2) FileRepository
└── feature/
    ├── explorer/                  # File browser (Phase 1 placeholder -> Phase 3 full browser)
    ├── settings/                  # AppearanceScreen, AppearanceViewModel
    ├── gallery/                   # Debug-only ComponentGalleryScreen
    ├── viewer/                    # (Phase 3) Text/Image viewer
    └── analyzer/                  # (Phase 3) Storage analyzer
```

## Data Flow (Unidirectional)
`UI (Composable)` → sends events → `ViewModel` → calls `Repository` → updates `StateFlow<UiState>` → `UI` collects with `collectAsStateWithLifecycle()`.

- UI composables never access DataStore, `java.io.File`, or business logic directly.
- All colors, typography, spacing, and shapes come exclusively from `core/ui/theme/` tokens.

## How to Add a Feature
1. Create `feature/<name>/` with `<Name>Screen.kt`, `<Name>ViewModel.kt`, and `<Name>UiState.kt`.
2. Add any needed repository interface/implementation in `data/repository/` and wire it in `core/di/AppContainer.kt`.
3. Register the route in `core/navigation/VmRoutes.kt` and `VmNavHost.kt`.
4. Add all UI strings to both `res/values/strings.xml` and `res/values-hi/strings.xml`.

## Debugging Aids
- `AppLogger`: Tagged logging wrapper disabled in release builds.
- `ComponentGalleryScreen`: Debug-only (`BuildConfig.DEBUG`) screen to inspect all components across Light, Dark, AMOLED, and all 6 accent themes.
- `StringResourcesTest`: Unit test verifying EN/HI string parity and Devanagari presence in `values-hi`.

## Known Risks
- Scoped storage & `MANAGE_EXTERNAL_STORAGE` behavior varies across Android 11–15 OEMs; must be tested on a physical device in Phase 2/3.
- Gradle compilation and Compose UI previews could not run in the sandbox VM (no Android SDK/Gradle installed); requires verification in Android Studio / GitHub Actions CI.
