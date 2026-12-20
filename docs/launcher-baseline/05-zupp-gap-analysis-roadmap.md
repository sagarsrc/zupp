# 05 — Zupp Gap Analysis vs. Default-Launcher Baseline → Roadmap

Angle 5. Read: `app/src/main/kotlin/com/zupp/gestures/**`, `docs/ux-audit/00-master-synthesis.md`, README.
Zupp today: single home page (clock, hint, Settings pill, dock of ≤4 apps + Apps folder + Add tile), raw-touch `GestureView` on Home, alphabetical 4-col drawer (`AppRepository` → `queryIntentActivities`), `ZuppSearch`, Settings widgets, accessibility service. `MainActivity` HOME+DEFAULT+LAUNCHER in one filter, `excludeFromRecents="true"`.

## 1. Gap matrix

| Capability | Pixel Launcher baseline | Zupp now | Sev | Effort | Depends on |
|---|---|---|---|---|---|
| Home workspace | Grid favorites, pages, folders, page dots | 4-slot dock only | P0 | L | LauncherApps, Workspace repo |
| Drawer & search | Recents row, on-device/web search | Self-filtered, no recents, no web | P0 | S–M | Remove ownPackage filter; `ACTION_WEB_SEARCH` |
| Self-entry & recovery | In drawer/settings; change-home path | Erased; tiny gear; audit P0-1..7 | P0 | S | `AppRoot`, `AppRepository` |
| Drag & drop | Drag apps/folders across pages/dock | None | P0 | M | Workspace model, pager |
| Long-press menu | App info, uninstall, deep shortcuts | None | P1 | M | `LauncherApps.getShortcuts`, `startShortcut` |
| Widgets | `AppWidgetHost`, resize, pin, bind flow | None | P1 | L | `AppWidgetHost`+`AppWidgetHostView` in `AndroidView`; manifest host; `ACTION_APPWIDGET_BIND` |
| Wallpaper & theming | Picker; Material You from wallpaper | Fixed dark `ZuppColors` | P1 | M | `WallpaperManager.getWallpaperColors`, picker intents, `onWallpaperColorsChanged` |
| Icon theming / icon packs | Themed (monochrome) icons, per-app icon change | Raw `loadIcon()` bitmaps | P2 | M | `AdaptiveIconDrawable` monochrome, icon-pack `appfilter.xml` parser |
| Notification dots | Per-icon dot + long-press peek | None | P1 | M | `NotificationListenerService` (user-granted) or app-badge fallback |
| Pinned widgets/shortcuts | Pin from long-press | None | P1 | M | `requestPinAppWidget`, shortcut pin |
| Backup / restore | Layout + settings backup | Prefs only, no export | P2 | S–M | JSON export (`ACTION_CREATE_DOCUMENT`) |
| Work profile | Cross-profile drawer section, badges, pause | None; `AppInfo` has no `UserHandle` | P3 | M | `LauncherApps.getProfiles()`, `UserManager` |
| Recents/Overview | System recents with app-close animation | Accessibility `GLOBAL_ACTION_RECENTS` only | limit | — | See §4 |
| Motion | Predictive/spring transitions | Instant swaps | P2 | M | `HorizontalPager`, shared bounds |
| Gesture layer (Zupp moat) | Fixed swipe-up=drawer, down=notifications | 13 home + 4 extra inputs → 11 actions | keep | S | Must stay first-class |

## 2. Phased roadmap

**Phase 1 — Minimum credible daily driver (P0).** Fix audit P0s (self-visibility, recovery, truthful permissions/feedback, a11y semantics, defaults). Replace single dock with a real **workspace**: multi-page app grid + folders, page indicator, drag/reorder/drop from drawer and between pages/dock; long-press app menu (App info, Uninstall, shortcuts); drawer/search fixes (recents row, no self-filter, close/dismiss, web search via `ACTION_WEB_SEARCH`). Edge-to-edge bars; back-on-home swallowed.

**Phase 2 — Feels like a modern launcher (P1).** Widgets (`AppWidgetHost` + bind/pin/resize/remove, `AppWidgetHostView` inside Compose); wallpaper picker + wallpaper-derived Material You palette (`ZuppColors` becomes dynamic tokens); notification dots via opt-in `NotificationListenerService`; deep shortcuts in long-press; home edit mode (add widget, wallpaper, settings); open/close motion; backup/restore; grid-size & icon-shape settings; dock recents row.

**Phase 3 — Polish & power (P2/P3).** Icon packs + monochrome themed icons; work profile & private-space approximation; per-page wallpaper blur/theming; predictive/animated transitions; lock layout; advanced search providers; tablet/fold adaptive layout; import/export polish; gesture cheat-sheet on home.

## 3. Implementation notes (preserve gestures)

**Invariant:** `GestureView` stays the bottom-most full-screen touch layer; workspace icons/folders/widgets are Compose children above it, empty space falls through (same as `IconGesture.iconSwipeTarget`). `AppRoot` routing and `GestureEngine` unchanged. Pager/drag/swipe-left-right conflict: **do not** make `HorizontalPager` consume home swipes when SWIPE_LEFT/RIGHT/PINCH are bound. Page turning lives in edit mode / page rail / two-finger horizontal reserved gesture; document this in Settings gesture rows.

*Phase 1 files:* `data/WorkspaceRepository.kt` (pages, grid items, folder membership, `SharedPreferences`/DataStore; model `HomeItem` sealed: App(package,user,activity), Folder(id,items), Widget(id)); migrate `SettingsRepository` dock→workspace (keep `dockPackages` reader, additive keys). `data/AppRepository.kt`: migrate to `LauncherApps.getActivityList(null, user)` + `LauncherApps.Callback`; add `userHandle`. `ui/home/HomePager.kt`, `WorkspaceGrid.kt`, `DragController.kt`, `FolderSheet.kt`, `PageIndicator.kt`; `EditMode.kt`. `ui/home/AppTile.kt`: add long-press (`combinedClickable`) bottom sheet with app info/uninstall/shortcuts; add `ShortcutRepository` shortcut list. `ui/onboarding`, `ui/settings/SettingsScreen.kt`: recovery rows. MainActivity: edge-to-edge, back handling. Risks: drag vs. `GestureView` arbitration (centralize hit-test); folder swipe via `FolderTile`; icon cache; `LauncherApps` needs HOME role; keep JVM model tests.

*Phase 2 files:* `widget/WidgetHost.kt` (AppWidgetHost + `AppWidgetHostView`), manifest `<uses-permission BIND_APPWIDGET>`/appwidget host, `res/xml/appwidget_provider` not needed as host; bind via `AppWidgetManager.ACTION_APPWIDGET_BIND` (user consent, `bindAppWidgetIdIfAllowed`). Risk: resize/options, `onDestroy`, process death. `theme/WallpaperTheme.kt`: `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` → Material color roles into `ZuppColors`; `onWallpaperColorsChanged`; picker intents. `service/ZuppNotificationListener.kt` + manifest `BIND_NOTIFICATION_LISTENER_SERVICE` + companion settings deep-link; store `Map<package, dot>`; fallback none if denied. `actions/` untouched; `ActionExecutor` unchanged. Add `backup/BackupCodec.kt` + Settings rows. Risks: NLS permission discoverability; dynamic theme contrast; widget memory.

## 4. Non-goals / platform limits (third-party launchers)

- **System Recents/Overview UI & close animations**: no public API; `makeRemoteAnimation` is system-only. Approximate with `GLOBAL_ACTION_RECENTS` (existing).
- **Circle to Search, At a Glance, Now Playing, private-space contents, Pixel back-to-home overlay**: exclusive/reserved. Approximate: web-search intent, own clock widget, recents row, `ACTION_ASSIST`, static shortcut. Private-space apps are invisible to `LauncherApps`.
- **Default assistant** is user-selected; Zupp can invoke `ACTION_ASSIST` only.
- **Third-party widget/icon pack APIs** are non-public conventions (`appfilter.xml`), best-effort.
- **Overview-swipe and nav-bar long-press** belong to SystemUI; not interceptable.
