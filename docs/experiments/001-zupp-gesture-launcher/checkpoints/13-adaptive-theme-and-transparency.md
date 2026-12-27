---
title: "Adaptive theme, accent, icon and scrim controls (v1.0.33)"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28"
---

# Checkpoint 13 — Adaptive theme, accent & transparency (v1.0.33, versionCode 34)

## What shipped
- **Personalization controls** in `SettingsScreen` (replacing the binary Wallpaper colours / Themed
  icons toggles, all rendered with `ZuppColors` tokens so Settings itself adapts):
  - **Theme** tri-state chips `System` / `Dark` / `Light` (`SystemThemeMode`).
  - **Accent colour** tri-state chips `System` / `Wallpaper` / `Zupp` (`AccentPreference`).
  - **Themed icons** tri-state chips `System` / `On` / `Off` (`ThemedIconsPreference`, follows the
    system `themed_icons` setting unless explicitly overridden; refreshed on `ON_RESUME`).
  - **Spotlight background opacity** and **App drawer background opacity** sliders (`0.15..0.99`
    and `0.15..1.00`) with live `Auto` / `%` status and an accent **Auto** chip resetting to `-1f`
    (adaptive: follows active palette + wallpaper dim/off state).
  - Each chip exposes a stable `contentDescription` (`Theme: Light`, `Accent: Zupp`,
    `Icons: System`, `Spotlight Auto opacity`, …) and sliders expose `Spotlight opacity slider` /
    `App drawer opacity slider` for UI automation.
- **AppRoot wiring**: collects `themedIconsMode`, `appThemeMode`, `accentPreference`,
  `spotlightScrim`, `drawerScrim`; resolves the effective boolean `themedIcons` via
  `AppearanceResolver` (kept name for existing Home/Drawer/Search/monochrome reload paths);
  computes adaptive scrim colors from `ZuppColors.darkSurfaces` and the live scrim prefs; passes
  `scrimColor` into `ZuppSearch` and a single edge-to-edge `drawerSheetBg` behind the transparent
  `AppDrawer`. Window `FLAG_SHOW_WALLPAPER` plumbing now also keys on palette: transparent +
  wallpaper only when wallpaper is ON on Home, warm light window base (`#F7F6F2`) for Home without
  wallpaper in light mode, otherwise opaque black (Settings paints its own background).
- **Light-mode legibility fixes found during device QA**:
  - `ZuppBackground` non-wallpaper gradient is now light-aware (warm light canvas instead of the
    hard-coded graphite gradient), so Settings/pickers read correctly in light mode.
  - System status/navigation bar icon appearance follows the resolved dark/light mode in
    `MainActivity` (`WindowInsetsControllerCompat`), fixing white status icons on light surfaces.
  - `ZuppColors` default light-palette stroke tokens softened to subtle `0x14000000` /
    `0x33000000` (matching classic light) instead of Material `outlineVariant`/`outline`.
  - Top Hit card keeps subtle `ZuppColors.Stroke` border and adaptive Top Hit highlight ring
    (`0x80FFFFFF` in dark, accent ring on light) from the approved Spotlight design.
- **Version**: `versionCode = 34`, `versionName = "1.0.33"` (`output-metadata.json` verified).
- README Personalization bullet updated.

## Tests & build
- `:app:assembleRelease :app:testDebugUnitTest :app:lintDebug`: **170/170 tests**, **0 failures**,
  **0 lint errors** (34 warnings, 5 hints), R8 release APK built.
- Wave-1 unit tests (`AppearanceModeTest`) cover theme/accent/icon resolution and scrim Auto/override
  clamping.

## Device QA (Pixel 10, portrait, release APK over Wi-Fi adb)
- **System-follow proof** (Theme = System, Accent = System, scrims Auto):
  - System forced light (`cmd uimode night no`): Spotlight + drawer paint light frosted scrim
    (`#F7F6F2`), light cards/pills with dark labels and dark clear/close icons; measured background
    luminance **213.2** (Spotlight) / **236.6** (drawer).
  - System forced dark (`cmd uimode night yes`): Spotlight paints dark translucent scrim
    (wallpaper faintly visible), dark Material You card surfaces and readable light labels;
    measured background luminance **37.5**.
  - System restored to original `ui_night_mode=0` / `cmd uimode night auto`: Zupp followed live to
    the auto-computed mode (measured **37.5** dark night scrim) with Theme still set to System.
- **Explicit Light override**: light Spotlight/drawer/Settings all legible (dark text on light
  cards, dark status bar icons, light search pill with dark typed text); Settings light canvas
  verified via screenshot. Background luminance **213.2** (Spotlight) / **236.6** (drawer).
- **Explicit Dark + Zupp accent**: classic dark cards with lime accent (cursor/active controls);
  Spotlight scrim luminance **37.4** auto.
- **Explicit opacity override**: dragged Spotlight slider to **48%** (status showed `48%` instead of
  `Auto`), Spotlight background luminance rose to **59.0** (more transparent over dark wallpaper
  than Auto 70% → **37.4**). Tapped `Spotlight Auto opacity` chip → status returned to `Auto`.
- **Top Hit ring/border**: adaptive ring/border retained and verified on light and dark palettes.
- **Cleanup**: Zupp left at Theme = System, Accent = System, Themed icons = System, Spotlight scrim =
  Auto, Drawer scrim = Auto, wallpaper ON (~40% dim), logo-only Home preserved ON (as user had set
  on device before QA), clean Home without overlays. Original
  `screen_off_timeout` restored (`60000`), original `ui_night_mode` restored (`0` / auto). No
  FATAL/ANR for `com.zupp.gestures` in logcat.
- Screenshots (local `/tmp/zupp-adaptive/` only): `auto_system_spotlight.png`,
  `auto_system_drawer.png`, `light_spotlight.png`, `light_drawer.png`, `light_settings.png`,
  `light_settings_scrolled.png`, `dark_zupp_spotlight.png`, `explicit_spot_over.png`,
  `sys_light_spotlight.png`, `sys_dark_spotlight.png`, `auto_restored_night.png`.
