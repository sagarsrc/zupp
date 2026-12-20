# 01 — Android Platform Requirements for the Default Launcher (Android 17 / API 37)

## 1. Qualifying for ROLE_HOME and ranking
- Role: `android.app.role.HOME` (`RoleManager.ROLE_HOME`). An app qualifies only with an **enabled, exported** activity matching `ACTION_MAIN` + `CATEGORY_HOME` + `CATEGORY_DEFAULT` (not `LAUNCHER`). `RoleManager.createRequestRoleIntent(ROLE_HOME)` must be used to ask; never bypass with manifest tricks. (source.android.com/docs/core/permissions/android-roles; developer.android.com/reference/androidx/core/role/RoleManagerCompat)
- System ranking/grant: `RoleManagerService` grants default roles on user start/boot (`maybeGrantDefaultRoles`) from the device's default-home config; ties/alternatives are surfaced via the role UI (Settings → Default home app). The system prefers the OEM default when present; user choice is final. A launcher disabled/crashing is replaced by fallback-home; it must recover (`stateNotNeeded`, `resumeWhilePausing`).
- SEMANTICS of HOME role: `RoleManager.isRoleHeld(ROLE_HOME)` is the gate for launcher-only APIs (private-space settings, `ACCESS_HIDDEN_PROFILES`, work-profile profile lists, `LauncherApps.getProfiles`, shortcut host permission via `LauncherApps.hasShortcutHostPermission`).

## 2. CDD requirements (Android 17 CDD, source.android.com/docs/compatibility/17/android-17-cdd)
Section 3.8.1 Launcher (Home Screen) / 3.8.2 Widgets / 3.8.8 Activity Switching — device requirements a reference launcher must meet:
- **3.8.1/H-0-1 (added in 17): MUST implement a default launcher that supports in-app pinning of widgets.**
- 3.8.1/C-1-1: device MUST declare `android.software.home_screen`; C-1-2 MUST return `AdaptiveIconDrawable` for `<adaptive-icon>`.
- 3.8.1/H-SR-1..3: strongly recommended — in-app pinning of shortcuts/widgets/widgetFeatures, quick access via `ShortcutManager`, icon badges.
- 3.8.1/C-2-1..3: if pinning shortcuts supported, `ShortcutManager.isRequestPinShortcutSupported()` true, user confirmation before pin, full static/dynamic/pinned shortcut support; C-4-1 full `ShortcutManager` API; C-5-1 badges must honor `NotificationChannel.setShowBadge()`; C-6-1 monochrome icons only on explicit user enable.
- **3.8.2/H-0-1 (changed in 17): MUST support third-party app widgets.** C-1-1 declare `android.software.app_widgets`; C-1-2 add/configure/preview/remove/view/resize; **C-1-4 dynamic widget previews; C-1-5 confirm before `requestPinAppWidget()`; C-1-6 in-app pinning; C-1-7 `isRequestPinAppWidgetSupported()` true.** (C-1-3 4×4 grid removed.)
- 3.8.8 Activity Switching: recents/overview is a **system** surface (up to 7 tasks, thumbnail UI); the launcher does not own recents, but must handle recents/back-to-home and multi-window/split-screen entry gracefully.
- 3.8.3.1/C-1-1..: if showing notification badges, read via `NotificationListenerService` + `NotificationManager`; respect channel badges.
- 3.8.7 Live Wallpapers: wallpaper picking is expected via `WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER` / `ACTION_LIVE_WALLPAPER_CHOOSER`; a launcher should render wallpaper (`android:windowShowWallpaper`, `WallpaperManager.getDrawable()` or `getWallpaperFile`) and support long-press → wallpaper picker.

## 3. Manifest + permissions checklist
- Activity: `ACTION_MAIN` + `CATEGORY_HOME` + `CATEGORY_DEFAULT` + `CATEGORY_LAUNCHER`, `android:exported="true"`, `launchMode="singleTask"`, `stateNotNeeded="true"`, `resumeWhilePausing="true"`, `excludeFromRecents="true"`, `configChanges` handled or state saved. Also handle `ACTION_MAIN`/`CATEGORY_HOME` with `FLAG_ACTIVITY_NEW_TASK` from system.
- `android:enableOnBackInvokedCallback="true"` (required targeting 36+; `onBackPressed`/`KEYCODE_BACK` no longer dispatched — use `OnBackPressedCallback`).
- `android:recreateOnConfigChanges` (new API 37 opt-in if you need full restart on keyboard/navigation/touchscreen/colorMode changes).
- `<uses-permission>`:
  - `android.permission.BIND_APPWIDGET` (required on the `<application>` or AppWidgetHost-bound service; `AppWidgetHost` requires host binding; needed for widget host — today Zupp has none).
  - `android.permission.REQUEST_DELETE_PACKAGES` (for uninstall from long-press menu; `ACTION_DELETE` alone may no-op on modern PackageInstaller).
  - `android.permission.QUERY_ALL_PACKAGES` — only if PackageManager-wide enumeration needed; prefer `LauncherApps.getActivityList(null, user)` (designed for launchers, profile-aware) + existing `<queries>` for `MAIN/LAUNCHER`, `HOME`, `ASSIST`, `VOICE_COMMAND`. Play-reviewed permission.
  - `android.permission.VIBRATE` (have), `POST_NOTIFICATIONS` only if Zupp posts notifications, `EXPAND_STATUS_BAR`/`STATUS_BAR` only for status-bar gesture, `ACCESS_HIDDEN_PROFILES` (with ROLE_HOME for Private Space), `BIND_ACCESSIBILITY_SERVICE` (have).
- Feature/uses: `android.software.home_screen` is a device feature (check with `PackageManager.hasSystemFeature`); declare `<supports-screens>`/`android:resizeableActivity="true"` — phones and large screens.
- Other APIs expected of a full launcher: `LauncherApps.Callback` (package/shortcut/profile change, `onPackageLoadingProgressChanged`), `ShortcutManager`/`LauncherApps.getShortcuts`/`startShortcut`/`PinItemRequest`, `AppWidgetHost` + `AppWidgetManager.bindAppWidgetIdIfAllowed` + `requestPinAppWidget`, `WallpaperManager` + `ACTION_CHANGE_LIVE_WALLPAPER`/`ACTION_WALLPAPER_PICKER`, `NotificationListenerService` for dots, `AlarmManager`/`ACTION_TIME_TICK`/`TIME_CHANGED` for clock.

## 4. Android 15→17 behaviour changes affecting launchers (verified)
- **Edge-to-edge enforced** for target 35+; `windowOptOutEdgeToEdgeEnforcement` disabled for target 36+ (API 36). Must handle insets.
- **Predictive back on by default** for target 36+; system back-to-home animation is owned by system; launcher's `OnBackInvokedCallback` must not swallow home back.
- **Large screen (sw ≥ 600dp)**: orientation/resizability/aspect-ratio restrictions ignored for target 36+, opt-out removed for target 37; launcher must be adaptive (tablets/foldables/desktop windowing).
- **Activity recreation**: API 37 no longer restarts activities for keyboard/navigation/touchscreen/colorMode changes; use `onConfigurationChanged` unless `recreateOnConfigChanges`.
- **Widget bitmap memory cap (API 37, target 37+)**: per-widget `6 × width × height` bytes at boot from default display; `AppWidgetManager.updateAppWidget` throws `IllegalArgumentException` over cap; URI images decoded by host — downsample, `RGB_565`, full updates. (developer.android.com/about/versions/17/behavior-changes-17)
- **Launcher long-press → App Bubbles** (Android 17): users can bubble any app from launcher icon long-press; expose long-press/shortcut path rather than blocking. (developer.android.com/blog/posts/android-17-is-here)
- **Private Space**: hidden `UserManager.USER_TYPE_PROFILE_PRIVATE` requires `ACCESS_HIDDEN_PROFILES` + `ROLE_HOME`; use `LauncherApps.getPrivateSpaceSettingsIntent()`.
- **Notification dots / notification permission** unaffected; monochrome/themed icons gated on user opt-in (CDD C-6-1).
- **`LauncherApps` (API 37 stubs)**: `getPrivateSpaceSettingsIntent()`, `getAppMarketActivityIntent()`, `getAllPackageInstallerSessions()`, `onPackageLoadingProgressChanged()`, `shouldHideFromSuggestions()` — use these instead of reflection/PackageManager.

## 5. Google Play policy
- Default-handler policy: app must actually perform the handler's core function, have a privacy policy, describe core functionality, and request the role before associated permissions. (developer.android.com/guide/topics/permissions/default-handlers)
- `QUERY_ALL_PACKAGES` is a Play-restricted permission; must fit a permitted use and justify why a less intrusive method fails; launchers should primarily use `LauncherApps`. (support.google.com/googleplay/android-developer/answer/10158779; developer.android.com/training/package-visibility/declaring)
- No deceptive device-settings changes; anything changing home-screen presentation/icons/widgets must be explicit and reversible. Accessibility service must be disclosed and used only for its stated function.

## 6. Gap notes vs Zupp today
- Have: HOME+DEFAULT+LAUNCHER, exported, singleTask, stateNotNeeded, resumeWhilePausing, excludeFromRecents, `<queries>` MAIN/LAUNCHER + HOME + ASSIST + VOICE_COMMAND, accessibility service, VIBRATE.
- Missing for baseline: `REQUEST_DELETE_PACKAGES`; `enableOnBackInvokedCallback`; explicit `resizeableActivity`/adaptive handling; `LauncherApps` usage (callbacks, profiles, shortcuts, hidden/private space) vs PackageManager; `AppWidgetHost` + `BIND_APPWIDGET` + pin-widget flow (CDD 17 H-0-1); `requestPinShortcut`/`PinItemRequest`; wallpaper display + picker intents; notification badges (optional, H-SR-3); dynamic widget previews; work-profile and Private Space containers; long-press app menu (uninstall/app info/shortcuts). No multi-page grid/folders/backup — baseline gap vs Pixel Launcher, decide product-wise.
