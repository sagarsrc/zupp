---
title: "iPhone Spotlight search + bottom-up App Drawer (no right-extreme pane) — v1.0.28"
experiment: 001-zupp-gesture-launcher
created: "2026-12-27"
---

# Checkpoint 09 — iPhone Spotlight search & bottom-up App Drawer (v1.0.28)

## State
- **Pane model**: left → right is now **Groups (0)** · **Home + extra panes (1..pages.size)**.
  The extreme-right App Drawer strip slot is removed (`paneCount = pages.size + 1`).
- **Swipe up on Home → App Drawer from bottom**: `SWIPE_UP` default is `OPEN_APP_DRAWER`.
  `AppRoot` hosts `AppDrawer` in `AnimatedVisibility` with `slideInVertically { it }` (full-height
  bottom-up slide in, slide down on exit). Dismiss via `Close app drawer` button, Back, Home, or
  app launch; `ON_STOP` closes it. `swipe_up_drawer_v2` seeds `OPEN_APP_DRAWER` on upgrade only
  when `SWIPE_UP` was unbound (custom bindings preserved).
- **Swipe down on Home → iPhone Spotlight (`ZuppSearch`)**: `SWIPE_DOWN` default changed from
  `EXPAND_NOTIFICATIONS` to `OPEN_ZUPP_SEARCH` (`swipe_down_search_v1` migrates old default only).
  UI matches iOS reference: dimmed translucent scrim, keyboard auto-open, **Top Hit** card (top app
  with highlight ring + up to 3 dynamic app shortcuts in circular bubbles loaded on `Dispatchers.IO`,
  fallback next matches), **Suggestions** (web search `↗` + inline query completion row), **Apps**
  list, and floating bottom pill above keyboard (`safeDrawingPadding + imePadding`, weighted
  `LazyColumn`, `Open` chip, circular `×` clear, `ImeAction.Go` / Go chip launches Top Hit).
  Empty query shows suggested apps. Ranking lives in pure `SpotlightSearch` (`fuzzyMatchScore` +
  `AppRanking` usage tie-break).
- **Gesture conflict guards**:
  - `SWIPE_UP` in `HomeGestureLayer` gated on `!onGroups` so upward scrolling on Groups works.
  - `allowHomeSwipeDown` excludes installs with `ICON_SWIPE_DOWN` or `FOLDER_SWIPE` bindings so
    Home pull-down never shadows icon swipe-down (24 dp) or double-fires folder swipe (16 dp).
  - Groups pane pull-down still opens Groups inline search; two-finger swipe up also opens new Spotlight.
- **Security**: `launchShortcut` now pauses Accessibility for `BankingApps` protected packages
  (same guard as `launchApp`), including shortcuts launched from Spotlight Top Hit.

## Verification (Pixel 10 over Wi-Fi adb, portrait, v1.0.28 / versionCode 29)
- `:app:assembleRelease`, `:app:testDebugUnitTest` (78 tests, incl. new `SpotlightSearchTest` and
  updated `DefaultBindingsTest`), `:app:lintDebug` — all pass, 0 lint errors/warnings.
- Device-verified on the real 1.0.27 → 1.0.28 upgrade: both binding migrations applied; RTL swipes
  never open drawer; swipe-up slides drawer from bottom (Close/Back/Home/app-launch dismiss);
  swipe-down opens Spotlight with keyboard shown and pill above Gboard; typing `chrom` rendered Top Hit
  (Chrome + New Incognito tab / New tab shortcuts), Suggestions `↗`, Apps, `Open` chip (launched Chrome),
  and clear `×`; zero FATAL/ANR in logcat; device left on clean Home in portrait.
- **Gotcha fixed (IME squeeze behind Spotlight)**: in Compose foundation-layout 1.13.1,
  `WindowInsets.safeDrawing` includes the IME. `HomeScreen` root `safeDrawingPadding()` was
  therefore adding keyboard height as bottom padding whenever Spotlight opened, crushing Home's
  workspace/dock into a thin strip above Gboard. Replaced with `systemBarsPadding() +
  displayCutoutPadding()`; dock bounds verified pixel-identical before/after keyboard opens.
- Related research: `docs/research/iphone-spotlight-and-navigation.md`.

## v1.0.29 (versionCode 30) — Spotlight capabilities 1–4
- **Cross-app shortcut search**: `SpotlightShortcutRepository` loads DYNAMIC + MANIFEST shortcuts
  for all packages in one `LauncherApps.getShortcuts` binder call on `Dispatchers.IO` (HOME role
  required — Zupp holds it), caches candidates, loads shortcut icons lazily with a 32-package LRU
  cache and no negative caching. `ShortcutSearch` fuzzy-matches labels (`min query length = 2`),
  rendered as a **Shortcuts** section. Shortcut launches now record host-app usage.
  `FLAG_MATCH_PINNED` dropped in both repositories (pinned shortcuts belong to another launcher).
- **Query → chosen-app memory**: `QueryChoiceMemory` stores `query_choice_memory_v1` in `zupp_prefs`
  (JDK URLEncoder/URLDecoder line codec, 200-entry access-order LRU, O(1) cached lookup), automatically
  covered by `zupp_prefs` config backup. `QueryChoiceBoost` prepends the remembered app as Top Hit
  for that exact normalized query (even cross-name like `cal` → Truecaller) and records app taps.
- **Offline calculator + unit conversion**: `SpotlightCalc` pure Kotlin recursive-descent parser
  (no `eval`, 200-char input cap, catches `Throwable`) + unit table (length, weight, temp, volume,
  data, speed, time; currency intentionally excluded). Result card above Top Hit shows big value +
  expression + Tap to copy (ClipboardManager write with `Copied ✓` feedback).
- **Settings deep links**: `SpotlightSettingsCatalog` (16 standard `android.settings.*` actions)
  filtered by runtime `resolveActivity` and rendered as a **Settings** section launching the
  matching Android Settings screen (closes Spotlight first).
- **Verification**: 129/129 unit tests pass, lint clean; v1.0.29 installed over Wi-Fi adb and verified
  on-device (incognito → Chrome New Incognito tab launches; `cal` → Truecaller remembered as Top Hit;
  `42*18` → `756` copied to clipboard; `5 km to mi` → `3.10686 mi`; `bluetooth` → Settings Bluetooth
  opened and Home returned cleanly; zero FATAL/ANR).
