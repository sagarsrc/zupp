# 04 — AOSP Launcher3 Reference Architecture → Zupp Blueprint

Sources: `android.googlesource.com/platform/packages/apps/Launcher3` (main), Lawnchair `15-dev` (Launcher3 fork), Kvaesitso, Olauncher (gesture minimal launchers), Android `LauncherApps` docs.

## 1. Launcher3's model (what each piece does)

| Piece | Role |
|---|---|
| `Launcher` | Activity: lifecycle, intents, result handling, wires model↔UI. |
| `LauncherAppState` | Process singleton; owns `IconCache`, `InvariantDeviceProfile`, registers `LauncherApps.Callback` + install tracker. |
| `InvariantDeviceProfile` | Grid (rows×cols), hotseat count, icon size, device profiles; drives grid-change detection. |
| `BgDataModel` + `ItemInfo` tree | In-memory layout: `WorkspaceItemInfo`, `FolderInfo`, `LauncherAppWidgetInfo`, `CollectionInfo`; `screenId → items`, `FolderInfo.contents`. |
| `LauncherModel` / tasks (`LoaderTask`, `ModelWriter`, `ModelUpdateTask`) | Load DB off main thread into model; serialize mutations back; package-change tasks. |
| `DatabaseHelper` / `LauncherProvider` / `LauncherSettings.Favorites` | SQLite `favorites` table (container, screen, cellX/Y, spanX/Y, rank, profileId, restored flag); screens table; schema migrations by `DB_VERSION`. |
| `IconCache` + `LauncherIcons` | Bitmap/adaptive-icon cache keyed by `ComponentKey`+user; invalidated on package/theme change. |
| `CellLayout` / `Workspace` / `Hotseat` / `FolderIcon` | Views: cell grid, pages, pinned bar, folder preview + `Folder` paged popup. |
| `LauncherAppWidgetHost` (+ `DragLayer`) | Hosts widgets via `AppWidgetHost`, bind IDs, restore from backup (`RestoreDbTask`, `GridBackupTable`). |
| `DragController` / `DragDriver` / `DropTarget` / `DragLayer` | Long-press lift → drag view → hover targets (cell, folder, delete, hotseat) → drop; `SpringLoadedDragController` hovers 500 ms to open folders/pages; `FlingToDeleteHelper` fling-to-delete. |
| `AllAppsContainerView` / `AllAppsStore` / `AlphabeticalAppsList` | Searchable alphabetical app list, fast-scroll, updated from `LauncherApps`. |
| `WallpaperManager` | System wallpaper + parallax/zoom; no in-app wallpaper store. |

Persistence: DB, not JSON — queries by container/screen, transactions in `ModelWriter`, `RestoreDbTask.sanitizeDB()` after backup restore (fixes profile IDs, drops missing components), `GridBackupTable` for pre-migration snapshot.

Package changes: `ModelLauncherCallbacks : LauncherApps.Callback()` receives `onPackageAdded/Changed/Removed/Available/Unavailable/Suspended`, `onShortcutsChanged`; each enqueues a `ModelUpdateTask` (`PackageUpdatedTask`, `ShortcutsChangedTask`, `AddWorkspaceItemsTask`). Reload on resume is incremental: `LoaderTask` with `AppInfo` cache diff, not full redraw.

Grid change: `DeviceGridState` compares old/new `InvariantDeviceProfile`; `GridSizeMigrationLogic.migrateGrid()` relocates items into the new grid, preserving hotseat first; failures fall back to previous backup.

## 2. Interaction/animation models

- **Long-press → drag**: threshold (~long-press timeout) → `DragView` lift with scale 1.1 + elevation/alpha, touch slop hand-off; springs back if no target.
- **Remove**: drag over delete target (`X`/trash), or fling-to-delete; commit on drop with undo snackbar/timer.
- **Resize**: widget overlays with 4 corner handles → snap to cell spans, min size from `AppWidgetProviderInfo`.
- **Folder open/close**: `FolderAnimationManager` interpolates folder icon preview bounds → popup bounds (~300 ms, emphasized interpolator); page snap via `PagedView`/`Pager` with `PageIndicator`.
- **Home↔drawer**: `AllAppsTransitionController` vertical drag/scroll; sheet follows finger, snaps with spring.
- **Badges**: `NotificationBadgeInfo` / `IconCache` badge overlays driven by `LauncherApps.getShortcutBadge` / notification listener, not package-name counting.
- **Live updates**: `IconCache.updateIconsForPkg` + `LauncherApps.Callback` only touch affected cells.

## 3. Testing without an emulator

- On-device via adb (Pixel 10 is HOME): `./gradlew installDebug`, `adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME`, `adb shell cmd role add-role-holder android.app.role.HOME com.zupp.gestures`, `adb shell dumpsys activity top`, `adb logcat -s Zupp`.
- Compose UI tests on device (`connectedAndroidTest`) with `createAndroidComposeRule`; Robolectric for pure model/DB/migration tests (fast JVM).
- Screenshot tests via Roborazzi/Paparazzi; Launcher3 uses `tapl` (UI Automator) — do not import it.

## 4. Evaluation for Zupp (copy vs simplify)

Copy (concepts, not code):
- Model as pure immutable `ItemInfo` tree + repository; **Room/SQLite** (or proto DataStore) instead of raw `LauncherProvider`, with schema version + migration + pre-migration snapshot.
- `LauncherApps.Callback` + `LauncherApps.getActivityList`/`getShortcutBadge`; `AppWidgetHost` (mandatory for widgets); `IconCache` keyed by `ComponentKey`; grid-migration logic; `RestoreDbTask`-style sanitize on restore; package-change diffing.
- `DragController`-style DropTarget abstraction and spring-loaded hover for folders.

Simplify/avoid:
- **Single home page** (no PagedView/workspace screens, no screen IDs) — Zupp's gesture-first premise; keeps drag targets to one `CellGrid` + hotseat + folder + delete zone.
- **No Launcher3 DB/XML**, no `LauncherModel` singletons, no views/XML inflation: Compose state + `ViewModel`/repository.
- **Compose drag**: use `pointerInput` long-press + custom `DragLayer` overlay only if cell reordering crosses composables; otherwise `Reorderable` library or per-cell drag state in a single `Box` overlay. Avoid a separate `DragView` window.
- **Folders**: one Compose `FolderPopup` (grid, paged if >9) instead of `FolderPagedView` + preview animation manager; share bounds animation via `AnimatedContent`/`SharedTransitionLayout`.
- **No recents/QuickSwitch integration** unless explicitly scoped; accessibility service already covers global actions.
- **No work profile/app pairs** initially; model fields can exist but UI hides them.
- **Wallpaper**: read-only system wallpaper (`WallpaperManager`); optional `WallpaperService` later.

## 5. Recommended phased architecture (Compose)

1. **Domain models** (`data/model`): `LauncherItem` sealed (`App`, `Shortcut`, `Folder`, `Widget`), `CellSpan`, `HotseatItem`, `LayoutSnapshot(version, grid, items, hotseat)`; pure Kotlin, unit-testable.
2. **Persistence**: Room `items` table (id, type, component, container, cellX/Y, spanX/Y, rank, profile, restored) or DataStore JSON with version; migration from current prefs; backup/restore via `BackupAgent` + sanitize on restore.
3. **Repository + sync**: `LauncherAppsRepository` wraps `LauncherApps` + `LauncherApps.Callback` → `Flow<AppList>`; icon loader (`IconCache` with `LauncherIcons`/`AdaptiveIconDrawable`) on `Dispatchers.IO`; package-changed diff updates only touched items.
4. **Home compose surface**: single-page grid + hotseat + existing `GestureView` overlay (keep raw-touch gestures highest priority; drag only begins after long-press so no conflict).
5. **Widgets**: `AppWidgetHost` + `AppWidgetHostView` in `AndroidView`; pin flow via `requestPinAppWidget`, resize handles in Compose overlay, `AppWidgetManager` options.
6. **Folders, drag-and-drop: `DragDropState`, delete target, spring-loaded folder open, undo.
7. **Theming + icons**: `iconPack`/monochrome toggle via `IconCache`; notification badges via `ShortcutBadger`/`LauncherApps`.
8. **Backup**: export `LayoutSnapshot` JSON + restore sanitize; `GridSizeMigrationLogic` port for grid changes.

Targets: `app/src/main/java/com/zupp/gestures/data/` (models, Room), `.../launcher/` (repository, icon cache, widget host), `.../ui/home/` (grid, hotseat, drag state, folder popup). Keep `GestureView` untouched as the lowest layer.
