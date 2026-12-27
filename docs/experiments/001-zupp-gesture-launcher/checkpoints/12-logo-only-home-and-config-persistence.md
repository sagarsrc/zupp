---
title: "Logo-only Home icons option & verified config backup/restore (v1.0.32)"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28"
---

# Checkpoint 12 — Logo-only Home + full config persistence (v1.0.32, versionCode 33)

## What shipped
- **Opt-in `logo_only_home` setting** in `SettingsRepository` (SharedPreferences `zupp_prefs`, default
  `false`): `logoOnlyHome: StateFlow<Boolean>` + `setLogoOnlyHome(enabled)`, exposed in `AppRoot` and
  threaded into `HomeScreen` / `SettingsScreen`.
- **Logo-only Home rendering**: when ON, Home workspace app/folder labels and dock app labels are not
  rendered (icons stay centered in their grid cells; `DragPreview` also hides labels). With labels
  hidden, each icon exposes `contentDescription = label` on its tile (workspace cell Column, dock icon
  Box) so TalkBack and uiautomator still identify apps. Dock add tile keeps its text. Labels unchanged
  when OFF (default).
- **Two toggles for the same setting**:
  - Settings → Personalization → `Logo-only Home icons` (`Hide text below icons and folders on Home`).
  - Home edit bar chip between `＋ Add` and `Done`: `Hide labels` / `Show labels` (fits beside gear
    without overlap; hint line below wraps to 2 lines).
- **Backup & restore**: no code change needed — `ConfigBackup` already snapshots every `zupp_prefs`
  entry (Bool/Int/Long/Float/String/StringSet) to typed JSON and `restartLauncher` reloads all
  repositories, so wallpaper backdrop, label shadow, logo-only Home, dock, workspace, groups and
  bindings all persist. README Personalization bullet updated.

## Tests & build
- New unit test `ConfigBackupCodecTest.roundTripsAppearanceAndLogoOnlyHomeSettings` (Bool + Float
  roundtrip with delta for `wallpaper_enabled`, `wallpaper_dim`, `label_shadow_strength`,
  `logo_only_home`).
- `:app:assembleRelease :app:testDebugUnitTest :app:lintDebug`: **154/154 tests**, **0 failures**,
  **0 lint errors**; `output-metadata.json` shows versionCode 33 / versionName 1.0.32.

## Device QA (Pixel 10, portrait, release APK)
- **Logo-only via Settings**: toggle ON → uiautomator shows no label Text nodes (`Clock`/`Maps`/dock
  labels gone), icons keep content-desc; screenshot: icons centered, dock logo-only, wallpaper intact.
- **Edit bar chip**: `Show labels` → labels reappear + chip flips to `Hide labels`; tap again → labels
  hidden; `Done` exits cleanly to logo-only Home; chips row does not overlap gear.
- **Save → change → Import roundtrip** (invalidates proof):
  - Exported backup while logo-only OFF, wallpaper ON, dim ~40%, shadow ~80% (JSON confirmed
    `wallpaper_enabled=true`, `wallpaper_dim≈0.404`, `logo_only_home=false`, workspace + 4-app dock
    present).
  - Changed in-app: logo-only ON, dim 15%, shadow 30% (Home visibly brighter, no labels).
  - Imported the same backup via Settings → Backup & restore → Import (confirm dialog → DocumentsUI);
    Zupp restarted, Home returned with labels drawn again (`Clock`/`Maps`/`Photos`/dock text visible),
    Settings Switch for `Logo-only Home icons` OFF, Wallpaper backdrop sheet restored to **40% dim /
    80% label shadow**, workspace grid items and dock (Phone/Messages/Chrome/Camera) unchanged.
  - Test backup JSON removed from Downloads; original `screen_off_timeout` restored; no FATAL/ANR in
    logcat.
- Screenshots (local /tmp only): `logo_on_home.png`, `logo_edit_hidden.png`,
  `changed_before_import.png`, `restored_after_import.png`.
