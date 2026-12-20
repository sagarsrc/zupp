---
title: "Launcher baseline research and build"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# Launcher baseline — research and first implementation round

## User request
"basic launcher reqs research — see what default launcher provides all the behaviours, need to have
that and then this more" (gestures on top).

## Research (5 DeepSeek-1214 subagents → `docs/launcher-baseline/`)
1. `01-android-launcher-requirements.md` — ROLE_HOME qualification; Android 17 CDD clauses
   (3.8.1 H-0-1 in-app widget pinning, 3.8.2 H-0-1 must support third-party widgets, shortcut
   pinning, badges, live wallpapers); manifest/permission checklist; API 35–37 changes
   (edge-to-edge, predictive back, large-screen adaptivity, widget bitmap cap, App Bubbles,
   Private Space); Play policy; Zupp gaps.
2. `02-pixel-launcher-feature-inventory.md` — Pixel Launcher vs AOSP Launcher3 vs third-party
   feature table; ranked must-haves (long-press menu + notification dots, widgets, folders/pages,
   wallpaper & style, drawer improvements, backup, landscape/RTL/TalkBack).
3. `03-platform-api-implementation-map.md` — API-level map verified against the local API 37
   SDK: AppWidgetHost/bind/resize/previews, wallpaper setBitmap/picker/WallpaperColors,
   AdaptiveIconDrawable.getMonochrome, LauncherApps shortcuts/startAppDetails/uninstall/profiles,
   NotificationListenerService badges, web search, backup, Compose notes.
4. `04-aosp-launcher3-blueprint.md` — Launcher3 model (workspace, hotseat, folders, widgets,
   drag, persistence) and copy-vs-simplify plan for a Compose-native Zupp.
5. `05-zupp-gap-analysis-roadmap.md` — 18-row gap matrix + Phase 1/2/3 roadmap; non-goals
   (system Recents/Overview, Circle to Search, At a Glance internals, privileged Overview actions).
6. `00-implementation-status.md` — what shipped this round vs still open.

## Build (lead + 4 DeepSeek agents)
- **Workspace**: `WorkspaceModels.kt` (AppRef/HomeItem.App/Folder/HomePage/WorkspaceState +
  JSON codec), `WorkspaceRepository.kt` (SharedPreferences `workspace_pages_v1`, first-run seed
  of 8 apps), `ui/home/Workspace.kt` (4×4 grid per page, page dots, Edit mode add/remove page,
  drag & drop: move/swap, app-on-app → folder, app-on-folder → add, Remove pill; long-press
  menu; tile swipe gestures preserved), `ui/home/FolderSheet.kt`.
- **Gesture arbitration**: removed the HorizontalPager (it blocked `GestureView` under the
  workspace); pages switch via dots/edit and via SWIPE_LEFT/RIGHT when those gestures are unbound.
  Empty-space long-press moved into `GestureView.onLongPress` (fires on release) so home gestures
  keep working everywhere except tiles.
- **Context menu**: `ui/home/AppContextMenu.kt` (shortcuts via `ShortcutRepository`, Add to Home
  screen, App info, Uninstall) + `ui/home/HomeMenuSheet.kt` (Wallpaper & style, Zupp settings,
  Change home app).
- **Drawer**: recents row, long-press menu, themed icons, badge dots, 1-line labels.
- **Search**: recents, badges, themed icons, "Search the web for …" row via `ACTION_WEB_SEARCH`.
- **Repos**: `AppRepository` now prefers `LauncherApps.getActivityList` (fallback
  PackageManager), extracts adaptive monochrome layer (API 33 guard), `RecentAppsRepository`.
- **Personalisation**: wallpaper visible on home (translucent scrim, `windowShowWallpaper`),
  Pixel "Wallpaper and style" direct intent, wallpaper-colour dynamic accent
  (`ZuppTheme(dynamicAccent)`, snapshot-state `ZuppColors.Accent`), themed icons toggle.
- **Notification dots**: `ZuppNotificationListener` + `NotificationBadges` + Settings section
  (dots toggle, Notification access row → system settings).
- Manifest: `REQUEST_DELETE_PACKAGES`, notification listener service, `WEB_SEARCH` /
  `SET_WALLPAPER` / live-wallpaper queries, `resizeableActivity`, predictive back.

## Verified live on Pixel 10 (Android 17)
Seed grid + hint; swipe-up from empty grid opens drawer; empty long-press → Home sheet;
Wallpaper & style opens Pixel CustomizationPickerActivity directly; Amazon long-press shows real
shortcuts (Deals/Cart/Search/Orders) + menu rows; Calendar long-press in drawer → Add to Home
screen → snackbar + Calendar on page 1; drawer RECENT row + notification dot on ChatGPT after
granting listener access; search "weather" → app + web-search row; Settings Personalization &
Notifications sections; 50/50 tests, lint 0 errors / 7 warnings / 3 hints.

## Known bugs fixed during device testing
- Long-press callbacks firing mid-press caused the sheet to be dismissed by the trailing UP →
  all long-press callbacks (Workspace tiles, FolderSheet tiles, GestureView empty) fire on release.
- Empty-cell pointerInput intercepted all empty-area touches and starved `GestureView`; replaced
  by GestureView long-press + removed pager scrollable.

## Still open (next rounds)
Widgets (AppWidgetHost/picker/bind/resize/pin), icon packs, work profile / Private Space, shortcut
pinning, backup/restore UI, transitions/motion, settings search, app picker recents/A–Z, dock
drag-reorder, grid-size setting, practice safe preview.
