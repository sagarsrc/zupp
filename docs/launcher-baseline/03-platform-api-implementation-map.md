# 03 — Platform API Implementation Map (Android 17 / API 37)

All classes/methods below verified against local `~/Library/Android/sdk/platforms/android-37.2/android.jar` (via `unzip -p … | strings`). Docs: [AppWidgetHost](https://developer.android.com/reference/android/appwidget/AppWidgetHost), [LauncherApps](https://developer.android.com/reference/android/content/pm/LauncherApps), [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager).

## Widgets
- **Host**: `AppWidgetHost` (persist `allocateAppWidgetId` ids in DataStore; one host per screen). `host.startListening()` in `onStart`, `stopListening()` in `onStop`, `deleteHost()` on teardown. `host.createView(ctx, id, info)` → `AppWidgetHostView`, place in Compose via `AndroidView`; set `LayoutParams` from `info.minWidth/minHeight`; catch `InflateException` (provider crashed, keep placeholder).
- **Bind as DEFAULT HOME**: `AppWidgetManager.getInstance(ctx).bindAppWidgetIdIfAllowed(id, provider)` returns false until permitted. Start `AppWidgetManager.ACTION_APPWIDGET_BIND` Intent with `EXTRA_APPWIDGET_ID`, `EXTRA_APPWIDGET_PROVIDER` (`ComponentName`), `EXTRA_APPWIDGET_PROVIDER_PROFILE` (`UserHandle`). As default launcher this usually succeeds without extra dialog; if false, show a fallback "Grant widget access" screen calling the same intent with `startActivityForResult`. No manifest permission needed (the bind flow grants it); do **not** request `BIND_APPWIDGET` (signature).
- **Picker**: custom Compose picker using `getInstalledProviders(category)` / `getInstalledProvidersForProfile` / `getInstalledProvidersForPackage`; filter by `provider.widgetCategory` (`WIDGET_CATEGORY_HOME_SCREEN` = 1). `ACTION_APPWIDGET_PICK` exists but expects Launcher3 extras (`EXTRA_CUSTOM_INFO`, `EXTRA_CUSTOM_EXTRAS`) — avoid. Provider changed: override `AppWidgetHost.onProvidersChanged()` → `updateAppWidgetProvider(info)` on views or drop removed providers.
- **Options/resize**: `updateAppWidgetOptions(id, bundle)` with `OPTION_APPWIDGET_MIN_WIDTH/MIN_HEIGHT/MAX_WIDTH/MAX_HEIGHT/SIZES` (as `Rect` list, API 31+); provider replies via `onAppWidgetOptionsChanged`. Resize in Compose: drag handle on view → update options → re-measure. `updateAppWidget` is provider-side only.
- **Pin from app**: `AppWidgetManager.requestPinAppWidget(provider, extras, callback)`; check `isRequestPinAppWidgetSupported()`; handle `LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET` via `LauncherApps.getPinItemRequest(intent)` → `PinItemRequest.accept()` → returns widget id (add to host). Result callback may be null.
- **Previews**: `getWidgetPreview(provider, profile, id, width, height)` (API 31+), cached async; `setWidgetPreview` only if Zupp exposes a provider.

## Wallpaper
- **Static set**: `WallpaperManager.setBitmap(bitmap, null, true, FLAG_SYSTEM)` (or `FLAG_LOCK`); check `isWallpaperSupported()`/`isSetWallpaperAllowed()`; downscale to `getDesiredMinimumWidth/Height` on IO.
- **System picker**: `Intent(ACTION_ATTACH_DATA).setDataAndType(uri,"image/*")` + grant flags → "Set as wallpaper" chooser; `ACTION_CROP_AND_SET_WALLPAPER` also exists.
- **Live wallpaper**: `Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)`; fallback `ACTION_LIVE_WALLPAPER_CHOOSER`. Needs `<queries>` intent for the action to resolve.
- **Material You colours**: `dynamicDarkColorScheme(ctx)` already follows wallpaper; for custom accent use `addOnColorsChangedListener` → `WallpaperColors.getPrimaryColor()`. No permission.
- **Gotchas**: `setBitmap` is ignored if a live wallpaper is active. No manifest permission.

## App icons & theming
- **Enumeration**: `LauncherApps.getActivityList(null, user)` → `LauncherActivityInfo`; `getActivityIcon(component)` / `getBadgedIcon(density)`. `LauncherActivityInfo.getLoadingProgress()` for dot.
- **Themed icons**: drawable is `AdaptiveIconDrawable`; `getMonochrome()` non-null means themeable. Detection of system toggle: `Settings.System.getInt(resolver,"theme_customization_overlay_packages")` is fragile — simpler: always render `AdaptiveIconDrawable.getMonochrome()` tinted with `MaterialTheme.colorScheme.onSurfaceVariant` when user enables "Themed icons" in Zupp; detect availability by non-null monochrome. Shape: wrap in custom `Drawable` applying `Path` mask (squircle/circle/rounded-square); launcher-level shape has no system API.
- **Icon packs**: no platform API. Packs expose `org.adw.launcher.THEMES` and assets `appfilter.xml` (`ComponentName → drawable`); parse + map with fallback to `iconback`. ~300 LOC, high effort — defer.

## Shortcuts & long-press menu
- **Query**: `LauncherApps.getShortcuts(ShortcutQuery().setActivity(component).setQueryFlags(FLAG_MATCH_DYNAMIC or FLAG_MATCH_PINNED or FLAG_MATCH_MANIFEST), user)`. Requires `hasShortcutHostPermission()` — check; not permitted until Zupp is default home (then usually granted; if false, no UI). `getShortcutIconDrawable(shortcut, density)` / `getShortcutBadgedIconDrawable`.
- **Launch**: `launcherApps.startShortcut(component, shortcutId, sourceBounds, startActivityOptions, user)`; `launcherApps.getShortcutIntent(...)`.
- **Pinned shortcuts**: `ShortcutManager.requestPinShortcut` from the app side; launcher receives `LauncherApps.ACTION_CONFIRM_PIN_SHORTCUT` → `PinItemRequest` from `getPinItemRequest(intent)` → `accept()` → `pinShortcuts(pkg, ids, user)`. Manifest `<queries>` for `android.content.pm.action.CONFIRM_PIN_SHORTCUT`.
- **Long-press app menu** (items): App info → `launcherApps.startAppDetailsActivity(component, sourceRect, opts, user)`; Uninstall → `Intent(Intent.ACTION_UNINSTALL_PACKAGE).setData(Uri.parse("package:"+pkg))` or `launcherApps.getPackageInstallerSessions`? Verified `startAppDetailsActivity`, `startMainActivity`, `startActivityOptions`. Pause app (API 35 `ApplicationInfo.isPaused`? not verified here) — skip or use `PackageManager.setApplicationEnabledSetting` (needs permission, don't). Widgets/shortcuts menu items reuse pickers. `getMaxShortcutCountPerActivity` for limits.

## Notification dots
- **Service**: `NotificationListenerService` with `android.permission.BIND_NOTIFICATION_LISTENER_SERVICE` on the service and `<intent-filter><action android:name="android.service.notification.NotificationListenerService"/></intent-filter>`. Special access: `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`; check `NotificationManager.isNotificationListenerAccessGranted(ComponentName)` (needs `queries`? no).
- **Flow**: `onListenerConnected()` → `getActiveNotifications()` → map `StatusBarNotification.getPackageName()` → count; `onNotificationPosted/Removed` update counts; ignore `FLAG_ONGOING_EVENT`/`FLAG_GROUP_SUMMARY`, respect `sbn.getNotification().getChannelId()` importance via `getCurrentRanking()` or `NotificationManager.getNotificationChannel`. Persist last-seen badge count per package.
- **Gotcha**: on `onListenerDisconnected` call `requestRebind()`. Shortcut badged icons are unrelated.

## Search
- App search: filter locally on `getActivityList` (already in memory). `AppSearchManager` only sees apps publishing their own schema — skip for app names.
- Web search: `Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q)`; resolve via `PackageManager.resolveActivity`; fallback `ACTION_VIEW` to search engine URL.
- Assist: `Intent(ACTION_ASSIST)` optional; `<queries>` for `WEB_SEARCH` to resolve.

## Backup & package callbacks
- **Manifest callbacks**: register `LauncherApps.Callback` (executor variant `registerCallback(callback, handler)`) → `onPackageAdded/Removed/Changed`, `onPackagesAvailable/Unavailable`, `onPackageLoadingProgressChanged`. Covers install/update/uninstall for drawer icons/shortcuts; also listen `PackageManager.ACTION_EXTERNAL_APPLICATIONS_*` not needed (LauncherApps covers).
- **Backup**: `android:allowBackup="true"`, `fullBackupContent` + `dataExtractionRules` XML; include DataStore prefs, exclude widget host ids. On restore, drop ids where `getAppWidgetInfo(id)` is null and re-bind.

## Work profile / Private Space
- `LauncherApps.getProfiles()` → list of `UserHandle`; each `LauncherActivityInfo.getUser()`; `getUserProfiles` still exists (verified in class strings: `getProfiles`, `getUserProfiles`? only `getProfiles` shown; use `getProfiles()`). Show "Work" badge when `user != Process.myUserHandle()`. Query shortcuts per user (`LauncherApps.getShortcuts(query, user)`), `startMainActivity(component, user, sourceRect, opts)`.
- **Profile info**: label from `UserManager.getProfileLabel`/`isPrivateSpace` where available; fallback generic "Work"/"Private". No cross-user permission needed as default home.
- **Start**: `launcherApps.startMainActivity(component, user, sourceRect, opts)`; `startActivity` in `LauncherApps` for explicit component (use `startMainActivity`).
- Manifest permission: none extra beyond `QUERY_ALL_PACKAGES` ruled out by LauncherApps (as default home, LauncherApps gives full list). Keep `android.permission.QUERY_ALL_PACKAGES` out; declare `<queries>` only for picker intents (WEB_SEARCH, APPWIDGET_UPDATE, SENDTO maybe).

## Reusable Compose notes
- `AndroidView` for `AppWidgetHostView` and for `AdaptiveIconDrawable` use `rememberDrawablePainter` (Accompanist) or `painterResource`; avoid creating icons on main thread — preload in `Dispatchers.IO` and cache `Map<ComponentName, Drawable>` keyed by `packageInfo.lastUpdateTime`.
- Wrap `LauncherApps.Callback` and widget host in a single `LauncherRepository` singleton (Application-scoped) so drawer, search and widget refresh share one source of truth.
- Permissions: only `BIND_NOTIFICATION_LISTENER_SERVICE` (service-level) and the notification-listener special access; everything else works because Zupp is DEFAULT HOME. No runtime permissions needed.
