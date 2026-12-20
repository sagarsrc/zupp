# 02 — What the Default Launcher Provides (Pixel Launcher / AOSP Launcher3)

Scope: Pixel Launcher on Android 16/17 (Pixel 10), AOSP `packages/apps/Launcher3` at `android-17.0.0_r1`. "TP" = what third-party launchers (Lawnchair, Kvaesitso, Niagara, Olauncher, Smart Launcher, legacy Nova) ship.

## Feature inventory

| Feature | Pixel Launcher | AOSP Launcher3 | TP baseline | Notes |
|---|---|---|---|---|
| Home pages | Multi-page, page dots, add/remove/reorder | Same | Same (expectation) | Launcher3 17 QPR2 adds "Home Organizer / Condo Planner" (page grid + themed layout generation). |
| App grid | Sizes Small/Medium/Large/XL (was 5×5…), resize | Grid options | Grid size, rows/cols | 16 QPR1 shrunk At a Glance to free a row; grid names now size-based. |
| Folders | Named; drag apps in/out; folder preview; long-press to rename | Same | Same | Zupp has none. |
| Hotseat | 5 slots; persistent; drag out allowed? (non-removable search bar slot on Pixel) | 5 slots | 4–5 configurable | Zupp dock = 4 + folder + add. |
| At a Glance | Fixed top widget, not removable, size options | None (optional smartspace) | Widgets only | Pixel-exclusive; Zupp could skip. |
| Search bar | Bottom pill, Google search, mic, Lens, AI Mode button | Optional QSB | Optional (Nova had, Kvaesitso search-first) | Not required for table stakes. |
| Icons | Adaptive, legacy fallback; themed icons via Wallpaper & style | Adaptive; themed icons (13+) | Icon packs, shape, size, labels | Grow/label toggles expected in "custom launcher". |
| Icon shape | System setting (Android 16 adds custom icon shapes) | Shape option | Yes | |
| Notification dots | Per-grid dot; long-press shows notifications + "Pause app" | Yes | Yes (Lawnchair, Nova) | Needs `NotificationListenerService` (`BIND_NOTIFICATION_LISTENER_SERVICE`) + Settings `NOTIFICATION_BADGING_URI`; AOSP `notification/NotificationListener.java`. |
| Long-press app | Shortcuts, App info, Uninstall, Pause app, Widgets, Wallpaper & style | Shortcuts, App info, Uninstall, Widgets | Shortcuts, App info, Uninstall | `LauncherApps.getShortcuts(ShortcutQuery)`, `startShortcut`, `pinShortcuts`; `ShortcutManager`. |
| Drag & drop | Move, delete, drop onto folder, drag to uninstall | Full DnD engine | Full | Zupp has icon/folder swipe only. |
| Widgets | Long-press → Widgets picker; resize, pin; host updates | `AppWidgetHost` | Most TP (Lawnchair, Nova) | Manifest `BIND_APPWIDGET`; `bindAppWidgetIdIfAllowed`, `allocateAppWidgetId`, `ACTION_APPWIDGET_BIND`, `ACTION_APPWIDGET_CONFIGURE`, `ACTION_APPWIDGET_UPDATE`; `requestPinAppWidget`. |
| Wallpaper & style | System Settings overlay: wallpaper/live wallpaper, themed icons, dark theme, grid, icon shape | Launcher settings subset | Wallpaper picker intent | `WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER`, `ACTION_CHANGE_LIVE_WALLPAPER`, `ACTION_CROP_AND_SET_WALLPAPER`; `WallpaperColors` for Material You. |
| Backup/restore | Google backup of layout/widgets | `BackupHelper` | Some (Nova, Smart) | `android:allowBackup` + backup rules; widget IDs need `ACTION_APPWIDGET_HOST_RESTORED`/`EXTRA_APPWIDGET_OLD_IDS`. |
| Work profile / Private Space | Separate profile tab in drawer; badge on icons | `LauncherApps.getProfiles()` | Lawnchair/Smart partial | API 34 Private Space hidden until unlocked. |
| Landscape / rotation | Home rotates (Pixel toggle), layout adapts | Yes | Yes | Zupp locked? Needs rotation policy. |
| Secondary display | Mirrors launcher per display (taskbar on large screens) | Yes | No | Out of scope for phone. |
| App drawer | Alphabetical grid (sheet since 16 QPR1), suggestions/recents row, search-from-drawer, work tab, hidden apps, long-press, drag to home | Grid, A-Z, search, hidden apps | Alphabetical + search; Kvaesitso search-first, Niagara vertical, Olauncher text-only, Smart Launcher category wheel | Zupp already has A–Z grid, chips, scrub rail; missing suggestions, hidden apps, long-press. |
| Search / Assistant | Pixel Search: apps, web suggestions, calculator/units, voice, Lens; system Assistant via long-press nav; Circle to Search is SystemUI/Google, not launcher | Search bar + apps | Kvaesitso/Smart strong | Circle to Search is not available to third-party launchers. |
| Recents / Overview | Quickstep: live recents animation, Overview actions (screenshot, split, share) | Quickstep (`TouchInteractionService`, `RecentsView`) | Cannot replicate | Only default launcher (privileged Quickstep) draws live recents; TP launchers get system fallback recents (SystemUI) and only implement HOME intent + `assist` integration. |
| Default-home role | `RoleManager.ROLE_HOME`, HOME+DEFAULT+LAUNCHER | Same | Same | Zupp has this. |
| App install/uninstall | Live icon/badge updates | `LauncherApps.Callback` | Same | Zupp likely already listens. |
| Locale / RTL | Full, per-app labels, RTL mirroring | Yes | Most | Zupp should verify RTL layouts. |
| Accessibility / keyboard | TalkBack, Switch Access, D-pad focus, predictive back | Yes | Partial | Compose focus traversal + semantics are table stakes. |

## Must-haves Zupp is missing (ranked)

1. **Long-press app menu** — shortcuts + App info + Uninstall + Pause app (verify suspend API) and **notification dots** (`NotificationListenerService`). Highest expectation gap.
2. **Widgets** — `AppWidgetHost` + `BIND_APPWIDGET`; at least host lifecycle, add/remove/resize; QSB optional.
3. **Folders and multiple home pages** (or document single-page thesis).
4. **Wallpaper & style intent** — launch system picker; read `WallpaperColors` for dynamic theming.
5. **App drawer long-press menu + search suggestions + hidden apps**.
6. **Layout backup** via `allowBackup` rules.
7. **Landscape + RTL + TalkBack/D-pad** pass.

Deliberately out of reach: Quickstep recents/live animation, Circle to Search, At a Glance internals, privileged Overview actions.

## Sources
- Pixel/Launcher3 AOSP 17: https://android.googlesource.com/platform/packages/apps/Launcher3/+/refs/tags/android-17.0.0_r1
- Launcher3 architecture (Quickstep recents, Home Organizer): https://aospbooks.github.io/aosp-internal-book/49-launcher3/
- Pixel 16 QPR1 changes (At a Glance size, grid names, drawer sheet): https://9to5google.com/2025/09/03/android-16-qpr1-pixel/ ; https://9to5google.com/2025/05/20/google-pixel-at-a-glance-android-16-shrinks/
- Android 16 icon shapes/themed icons: https://blog.google/products-and-platforms/platforms/android/android-16-december/
- Widget host contract: https://developer.android.com/develop/ui/views/appwidgets/host
- NotificationListener source: `src/com/android/launcher3/notification/NotificationListener.java`
- API constants verified from local `android-37.2/android-stubs-src.jar` (`WallpaperManager`, `AppWidgetManager`, `LauncherApps`, `ShortcutManager`).
