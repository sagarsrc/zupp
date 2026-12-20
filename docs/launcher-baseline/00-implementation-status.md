# Launcher baseline — implementation status (after this round)

Research reports: `01-android-launcher-requirements.md`, `02-pixel-launcher-feature-inventory.md`,
`03-platform-api-implementation-map.md`, `04-aosp-launcher3-blueprint.md`,
`05-zupp-gap-analysis-roadmap.md`.

## Shipped in this round (Phase 1 + key Phase 2)

| Capability | Status | Where |
|---|---|---|
| Home workspace: multi-page grid (4×4), seeded first page, page dots, Edit mode (add/remove page) | ✅ | `data/WorkspaceModels.kt`, `data/WorkspaceRepository.kt`, `ui/home/Workspace.kt` |
| Folders: create by dropping an app on another app, open sheet (rename, remove), app grid inside | ✅ | `ui/home/Workspace.kt`, `ui/home/FolderSheet.kt` |
| Drag & drop within page: move/swap, drop on app → folder, drop on folder → add, drop on Remove pill → delete | ✅ | `ui/home/Workspace.kt` |
| Long-press app menu: header, launcher shortcuts (loads via `LauncherApps`), Add to Home screen, App info, Uninstall | ✅ | `ui/home/AppContextMenu.kt`; works from home grid, dock, folder, drawer, search |
| Long-press empty home space: Wallpaper & style, Zupp settings, Change home app | ✅ | `ui/home/HomeMenuSheet.kt` via `GestureView.onLongPress` (so home gestures still reach empty space) |
| Swipe between pages when SWIPE_LEFT/RIGHT are unbound | ✅ | AppRoot `onHomeGesture` turns pages; when bound those gestures keep their actions |
| App drawer: Recent row, long-press menu, themed icons, badge dots, 1-line labels, quick chips, close X, scrub rail, search | ✅ | `ui/drawer/AppDrawer.kt`, `data/RecentAppsRepository.kt` |
| Search: apps (ranked + highlight), Zupp/system entries, recents, "Search the web for …" (`ACTION_WEB_SEARCH`) | ✅ | `ui/search/ZuppSearch.kt` |
| App source: `LauncherApps.getActivityList` (fallback PackageManager), 96px icons, adaptive **monochrome** layer extraction (API 33+ guard) | ✅ | `data/AppRepository.kt`, `data/AppModels.kt` |
| Themed icons toggle (monochrome tinted) | ✅ | `LocalThemedIcons`/`AppInfo.iconMonochrome`; Settings → Personalization |
| Wallpaper visible behind home (translucent scrim, `windowShowWallpaper`), Pixel "Wallpaper and style" direct intent (fallback chooser/display settings) | ✅ | `themes.xml`, `ZuppBackground(wallpaper = true)`, `PermissionChecker.openWallpaperPicker` |
| Wallpaper colours accent (Material You dynamic primary drives `ZuppColors.Accent`) | ✅ | `ZuppTheme(dynamicAccent)`, Settings toggle |
| Notification dots: opt-in `NotificationListenerService`, per-package counts, dot on dock/grid/drawer/search icons, Settings → Notifications with access status + system deep-link | ✅ | `service/ZuppNotificationListener.kt`, `data/NotificationBadges.kt`, `PermissionChecker` |
| Manifest baseline: `REQUEST_DELETE_PACKAGES`, notification listener service, `WEB_SEARCH`/`SET_WALLPAPER` queries, `resizeableActivity`, predictive back | ✅ | `AndroidManifest.xml` |
| Backup rules already on (`allowBackup`, dataExtractionRules) | ✅ | unchanged |

## Added after the first baseline round
| Capability | Status | Where |
|---|---|---|
| Stock-style home grouping (Spotify, Agents folder, WhatsApp/WA Business, Slack/Files/Health, Gmail/Gallery/Play Store) on a 4×5 grid | ✅ | `data/StockLayouts.kt` (one-time migration `workspace_stock_layout_v1`) |
| Stock quick-launch dock: Phone, Messages, Chrome, Camera | ✅ | `StockLayouts.stockDock` (`dock_stock_seeded_v1`) |
| Drawer Suggested row: 4-app row above divider, then A–Z | ✅ | `ui/drawer/AppDrawer.kt` |
| Slide axis: Today (-1) ← home pages (0..n-1) → App Library (n); unbound SWIPE_LEFT/RIGHT navigate | ✅ | `AppRoot.onHomeGesture`, `HomeScreen` |
| Today page (Apple Today-View style): date, live clock, battery, next alarm, quick settings, suggested apps | ✅ | `ui/home/TodayPage.kt` |
| App Library (auto-grouped categories + group sheets) | ✅ | `ui/home/AppLibraryPage.kt`, `StockLayouts.appLibraryGroups` |
| No Google News / Discover integration | ✅ (intentional) | — |

## Verified live (Pixel 10, Android 17)

- Home: clock + hint + seeded 8-app grid, page dot, Edit chip, dock (Apps/Airbnb/Airtel/Add).
- Swipe up from empty grid area → drawer (gesture layer preserved under the workspace).
- Long-press empty space → Home screen sheet (Wallpaper & style / Zupp settings / Change home app).
- Wallpaper & style → Pixel `CustomizationPickerActivity` ("Wallpaper and style": Lock screen / Home screen / Live effects / More wallpapers / Theme pack).
- Long-press home app (Amazon) → shortcuts Deals/Cart/Search/Orders + Add to Home screen / App info / Uninstall.
- Long-press drawer app (Calendar) → Add to Home screen → snackbar "Calendar added to Home screen", Calendar now on page 1.
- Drawer: Recent row (Amazon), notification dot on ChatGPT, 124 apps, quick chips, close X, rail.
- Notification listener granted via adb (`cmd notification allow_listener`) → dots appear.
- Search "weather" → Pixel Weather app + "Search the web for “weather”".
- Settings: Personalization (Wallpaper & style, Wallpaper colours, Themed icons) + Notifications (Notification dots, Notification access → system Notification access screen) sections; Ready pills truthful.
- Build green, 50/50 unit tests, lint 0 errors / 7 warnings / 3 hints.

## Not yet implemented (next rounds)

- **Widgets** (CDD 3.8.2 H-0-1): `AppWidgetHost`, picker (getInstalledProviders + dynamic previews), bind flow, resize, remove, pin (`requestPinAppWidget`/`ACTION_CONFIRM_PIN_APPWIDGET`). APIs mapped in `03-platform-api-implementation-map.md`.
- **Icon packs** (ADW `appfilter.xml`) — deferred (high effort, non-platform API).
- **Work profile / Private Space** (`LauncherApps.getProfiles()`, badges, profile tab) — `AppInfo` has no user handle yet.
- **Widget/shortcut pinning** from other apps (`LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT`, `requestPinAppWidget`).
- **Backup/restore UI** (export/import JSON; layout backup already covered by auto-backup rules).
- **Transitions/motion** (screen changes still instant; page switch instant).
- **Settings search**, app picker recents/A–Z/current marker, dock drag-reorder, practice preview before destructive actions, extra inputs in practice.
- Edge cases: 4×4 grid fixed (no grid-size setting), landscape/large-screen tuning, dock 4 apps + folder.
