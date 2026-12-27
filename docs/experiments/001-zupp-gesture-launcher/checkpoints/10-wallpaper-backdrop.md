---
title: "User-controlled wallpaper backdrop, dimness & label shadows (v1.0.30)"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28"
---

# Checkpoint 10 — Wallpaper backdrop support (v1.0.30, versionCode 31)

## What changed
- **Opt-in wallpaper on Home** (`wallpaper_enabled` in `zupp_prefs`, default **false** so pitch-black
  remains the untouched default until the user enables it). Settings values live in `zupp_prefs`
  and are included automatically in config backup.
- **Real Android window wallpaper** (static or live): when `wallpaper_enabled && screen == HOME`,
  `AppRoot` sets `FLAG_SHOW_WALLPAPER` on `MainActivity.window` and a transparent window background
  `ColorDrawable` (`LaunchedEffect(wallpaperEnabled, screen)`). On any non-Home screen it clears the
  flag and restores opaque black window background so Settings/Onboarding/Practice stay crisp.
- **User-controlled sliders (no presets)**: `WallpaperSheet` (Material3 ModalBottomSheet in
  `ui/settings/WallpaperSheet.kt`) offers:
  - `Show wallpaper` toggle switch
  - `Wallpaper dimness` slider (`0%`–`90%` black overlay alpha, stored in `wallpaper_dim`, live % label,
    contentDescription `Wallpaper dimness slider`)
  - `Label shadow` slider (`0`–`100%` shadow alpha, stored in `label_shadow_strength`,
    contentDescription `Label shadow slider`)
  - Opened from **Home long-press → edit → ＋ Add → Wallpaper backdrop** (`HomeMenuSheet` row) and
    **Settings → Personalization → Wallpaper backdrop** row (opens the same sheet from either screen).
- **Adaptive icon text contrast**: `DockTile`/`AppTile`/`FolderTile` (`labelShadowAlpha`) and
  `Workspace` app/folder/drag-preview labels apply a black drop shadow (`Offset(0,2)`, blur `10dp`)
  scaled by the user's label-shadow setting whenever wallpaper is on. Existing `Themed icons` and
  `Wallpaper colours` (Material You accent) settings still compose on top.
- **Bottom-up App Drawer over wallpaper**: `AppRoot` draws a single edge-to-edge scrim before
  `safeDrawingPadding()` with alpha `maxOf(0.94f, wallpaperDim)` and passes `backgroundColor =
  Color.Transparent` to `AppDrawer` so Home icons/gear never ghost through behind A–Z icons and system
  bars share one uniform scrim. When wallpaper is off it stays pure `Color.Black`.

## Verification (Pixel 10 over Wi-Fi adb, portrait, user wallpaper image untouched)
- `:app:assembleRelease`, `:app:testDebugUnitTest` (134 tests, 0 failures), `:app:lintDebug` — pass.
- Default off verified: Home mean RGB `(0,0,0)` before opting in.
- Dimness slider quantitative proof (empty region x=300..700, y=800..1100): dim 0% mean luminance
  `184.16`, dim 90% mean luminance `18.09` (~10.2× darker) — Home label bounds pixel-identical at both.
- Persistence verified across `am force-stop` and reinstall; drawer + Spotlight search over wallpaper
  tested, Home back-navigation clean, no FATAL/ANR. Device left on Home with wallpaper enabled at
  user-adjustable dimness 40% / label shadow 80% (user changes freely via the sliders).
