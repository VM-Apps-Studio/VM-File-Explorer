# Design Notes — VM File Explorer

Deviations from `Universal_App_UI_UX_CORE_v1.5.md` baseline values, recorded with reasons per CORE §0:

1. **AMOLED Pure Black Mode (`#000000` background / `#0D0F12` surface):** Enabled as an optional toggle inside Dark mode (CORE §3.7 allows AMOLED when justified by the product), inspired by the MiXplorer `.mic` AMOLED Black skin in `mixplorer-releases-main.zip` and power-user OLED battery savings during long file browsing sessions.
2. **In-App Language Switcher (`System / English / हिन्दी`):** Added in Appearance/Settings alongside Text Size (CORE §1.1 & §3.9) so bilingual users can switch UI language without changing device-wide Android settings.
3. **Typography `titleSmall` (17sp) & `labelLarge` (15sp):** Chosen as the exact midpoints of CORE §3.4's `16–18` and `14–16` baseline ranges for consistent Material 3 mapping.
