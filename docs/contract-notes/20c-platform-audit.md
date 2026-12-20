# 20c — Android 17 (API 37) platform audit

Read-only audit of `AndroidManifest.xml`, `res/xml/accessibility_service_config.xml`,
`actions/*.kt`, `service/*.kt`, `data/AppRepository.kt`, `data/ShortcutRepository.kt`,
`MainActivity.kt` (plus call sites in `AppRoot.kt` where they change platform behavior).
Verified against SDK `platforms/android-37.0/android.jar` (javap/constant inspection) and
`aapt2` compile of the service config XML (exit 0). No code was edited.

## Findings

### H1 — HIGH: HOME role request is silently dropped (NEW_TASK + no activity result)
**Where:** `actions/PermissionChecker.kt:57-66`, `actions/PermissionChecker.kt:73-78`,
call site `ui/app/AppRoot.kt:194`; confirmed by `docs/contract-notes/05-system-actions.md`.

`requestDefaultLauncher()` builds `RoleManager.createRequestRoleIntent(ROLE_HOME)` and
launches it through `launch()`, which always adds `FLAG_ACTIVITY_NEW_TASK` and calls
`startActivity()`. RoleManager documentation (API 29 through 37) states the intent is
"suitable for passing to `Activity.startActivityForResult(Intent, int)`"; the
PermissionController `RequestRoleActivity` resolves the calling package via
`getCallingPackage()`. That returns **null** when the intent was started without a result
or with `FLAG_ACTIVITY_NEW_TASK` (new task / no result forwarding). The controller logs
`Package name cannot be null or empty: null`, reports the request as failed/cancelled and
finishes without showing the picker. Because `startActivity()` itself succeeded, no
exception is thrown, so the `ACTION_HOME_SETTINGS` fallback in `PermissionChecker.kt:63-65`
never runs. Net effect on Android 10+ (including 17): tapping "Set Zupp as default launcher"
in onboarding does nothing. This is the exact risk described in `05-system-actions.md`.

**Fix (concrete):**
- Preferred: in `AppRoot` register
  `rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult())`
  and launch the `createRequestRoleIntent(ROLE_HOME)` intent with
  `launcher.launch(intent)` — no flags, implicitly `startActivityForResult`. Expose the
  intent from `PermissionChecker` (new helper `homeRoleRequestIntent(context): Intent?`)
  while keeping the frozen `requestDefaultLauncher(context)` entry point.
- Minimum in-place fix inside `PermissionChecker`: unwrap `context` to an `Activity`
  (walk `ContextWrapper`). If an `Activity` is available, call
  `activity.startActivityForResult(request, REQ_HOME_ROLE)` with **no flags** (or
  `activity.startActivity(request)` without `NEW_TASK` only if you also accept no result;
  `startActivityForResult` is the documented contract). If the context is not an
  `Activity`, skip the role intent entirely and open
  `Intent(Settings.ACTION_HOME_SETTINGS)` with `NEW_TASK`.
- Also fix `launch()` (`PermissionChecker.kt:73-78`): add `FLAG_ACTIVITY_NEW_TASK` only
  when `context !is Activity`. This also stops `openAccessibilitySettings()` from
  needlessly starting Settings in a separate task when called from the host Activity.
- Keep `ACTION_HOME_SETTINGS` as fallback when the role is unavailable / no handler /
  `startActivityForResult` throws.

### M1 — MEDIUM: Back press on the home root is not consumed (launcher can finish/restart)
**Where:** `ui/app/AppRoot.kt:172-183` (BackHandler `enabled` is false on
`Screen.HOME` with no overlay), `MainActivity.kt:20` (no back callback),
`AndroidManifest.xml:22` (`enableOnBackInvokedCallback="true"`).

When Zupp is on the home screen with no overlay/detail, no `BackHandler` is enabled and
`MainActivity` has no enabled `OnBackPressedCallback`. With predictive back enabled, the
default `ComponentActivity` fallback handles Back and finishes the root activity (or the
system moves the task back). For a HOME activity this either causes the system to
immediately relaunch the home activity (visible flash / lost Compose state such as
compiled state, onboarding screen reset) or drops the home task. A launcher must consume
Back while at its root.

**Fix:** add one always-enabled no-op callback in `MainActivity.onCreate`:
```kotlin
onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
    override fun handleOnBackPressed() = Unit
})
```
Compose `BackHandler`s registered later still take priority when enabled (overlays,
settings, onboarding), so only the root home case is swallowed. Alternatively make
AppRoot's `BackHandler` always enabled with a no-op `else` branch.

### M2 — MEDIUM: Accessibility service declared `android:exported="false"`
**Where:** `AndroidManifest.xml:46-58` (line 49).

The service has the required `BIND_ACCESSIBILITY_SERVICE` permission and intent-filter,
but official Android docs declare accessibility services with
`android:exported="true"` ("Exported as required by accessibility framework"). The
system's `AccessibilityManagerService` queries the service through `PackageManager` and
binds as system UID; with `exported="false"` some builds/OEMs/package-visibility paths
can hide the service from Settings or refuse the bind, which would make the entire
`GLOBAL_ACTION_*` path unreachable. `android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"`
is a signature|privileged permission, so exporting is safe (only the system can bind).

**Fix:** change `AndroidManifest.xml:49` to `android:exported="true"`. Optionally add
`android:isAccessibilityTool="false"` in `accessibility_service_config.xml` (default is
already false; explicit is clearer and correct for a launcher — do **not** set it true,
Google Play policy forbids accessibility-tool declarations for launchers; expect the
Android 14+ system privacy notification for non-tool services, which is normal).

### L1 — LOW: `<queries>` missing the HOME intent used by `isDefaultLauncher` fallback
**Where:** `actions/PermissionChecker.kt:39-45`, `AndroidManifest.xml:6-17`.

`isDefaultLauncher` falls back to
`pm.resolveActivity(Intent(ACTION_MAIN).addCategory(CATEGORY_HOME), MATCH_DEFAULT_ONLY)`.
`<queries>` only exposes MAIN/LAUNCHER, ASSIST and VOICE_COMMAND. On API 30+ package
visibility can make the HOME resolve return null for a non-default launcher, so the
fallback would report "not default" on devices where `RoleManager` is unavailable/throws.
Primary path (`RoleManager.isRoleHeld(HOME)`, line 33) is correct on API 29+.

**Fix:** add to `<queries>`:
```xml
<intent>
    <action android:name="android.intent.action.MAIN" />
    <category android:name="android.intent.category.HOME" />
    <category android:name="android.intent.category.DEFAULT" />
</intent>
```
(Note: `<queries>` has no `<category>`? It does support `<category>` inside `<intent>`;
if you prefer minimal, matching on action MAIN alone also grants visibility.)

### L2 — LOW: HOME + LAUNCHER categories combined in one filter makes Zupp list itself
**Where:** `AndroidManifest.xml:38-43`, `data/AppRepository.kt:28-31`.

Combining `CATEGORY_HOME` and `CATEGORY_LAUNCHER` in one `<intent-filter>` is legal and
makes Zupp resolvable as HOME (with DEFAULT) and as a launcher app. Consequently
`PackageManager.queryIntentActivities(MAIN/LAUNCHER)` returns Zupp itself, so Zupp appears
in its own app drawer / pickers and can be bound as `LAUNCH_APP` to itself. Not a crash,
but an avoidable oddity. `AppActions.launchApp` then resolves to Zupp's own HOME activity
(explicit `makeMainActivity` with HOME component); Android may deliver it via
`onNewIntent` (action MAIN + category LAUNCHER, no HOME → filtered by `isHome`, so safe,
but it brings the launcher to front instead of launching anything).

**Fix:** either separate into two intent-filters (HOME+DEFAULT filter, LAUNCHER filter) —
self-entry still exists — and/or filter `it.packageName != context.packageName` in
`AppRepository.loadApps()`/picker lists. Optional.

### L3 — LOW: `onNewIntent` Home detection — delivery is correct, but non-key HOME launches can trigger it
**Where:** `MainActivity.kt:45-57`, `MainActivity.kt:40-43`.

Confirmed behavior: with `launchMode="singleTask"`, pressing Home while Zupp is already
the foreground HOME activity delivers `ACTION_MAIN` + `CATEGORY_HOME` to
`onNewIntent()` (same as AOSP Launcher3's old launcher, and documented singleTask
routing). Returning from another app delivers `onNewIntent` **before**
`onResume` (client transaction order: NewIntent → Resume), so
`lifecycle.currentState` is `STARTED` (not `RESUMED`) and the `resumed` check at line 52
correctly suppresses it; `lastResumeAt` (line 42/53) also guards ordering differences.
The `300ms` debounce slightly drops a genuine Home press if the user presses Home within
300 ms of Zupp resuming (e.g. immediately after launching or returning); acceptable, or
reduce to a smaller window keyed on the previous intent.

Residual risk: any other system HOME start while Zupp is already resumed (e.g. keyguard
dismiss/unlock path that starts home while the activity stayed `RESUMED`, OEM home
re-delivery) also arrives as `onNewIntent` and will fire `HOME_PRESS`. Default binding
for `HOME_PRESS` is unset, so impact is limited to users who bind it. If you want to
tighten it, ignore HOME intents whose timestamp is within N ms of `ACTION_USER_PRESENT`
broadcast, or only accept when `intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0` and
the screen was already interactive (no official key-press API exists). Document as a
known limitation if left as-is.

### L4 — LOW: `AppRepository` / `ShortcutRepository` icon & query details on API 37
**Where:** `data/AppRepository.kt:27-34,45-49`, `data/ShortcutRepository.kt:13-43,48-54,56-63`.

- `queryIntentActivities(intent, 0)` uses the deprecated int-flags overload; it still
  exists and works on API 37 (compileSdk 37 `@Suppress("DEPRECATION")`), and MAIN/LAUNCHER
  visibility is granted by `<queries>`. Optional modernization:
  `queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))` on API 33+.
- `getApplicationInfo(packageName, 0)` in `ShortcutRepository` is similarly deprecated
  but functional; caught on visibility failure.
- `getShortcutBadgedIconDrawable(shortcut, density)` and `getShortcutIntent(...)` and
  `startShortcut(...)` all exist on API 37 (verified with `javap` against
  `platforms/android-37.0/android.jar`). Passing `displayMetrics.densityDpi` as density
  is correct. Icon conversion failures are caught → null icon.
- `appsWithShortcuts()` does one binder `getShortcuts()` + N drawable conversions per app
  on the caller thread. `ShortcutPicker` calls it from composition/LaunchedEffect on the
  main thread; with ~100 apps this can jank. Contract allows on-thread calls, but moving
  it to `Dispatchers.IO`/`Default` in the picker is a cheap improvement.

### L5 — LOW: `MainActivity` calls `enableEdgeToEdge` before `super.onCreate`
**Where:** `MainActivity.kt:27-32`.

`enableEdgeToEdge()` touches the window/insets controller; it is normally called after
`super.onCreate(savedInstanceState)`. It generally works because the window is attached
before `onCreate`, but ordering it after `super.onCreate` matches the documented usage
and avoids any OEM window-install edge case. No functional failure observed on stock
platform; move `super.onCreate(savedInstanceState)` above `enableEdgeToEdge(...)`.

### L6 — LOW: Accessibility config subscribes to window-state events with an empty handler
**Where:** `res/xml/accessibility_service_config.xml:2-8`,
`service/ZuppAccessibilityService.kt:23`.

XML attributes all validate (`aapt2 compile` exit 0): `accessibilityEventTypes`,
`accessibilityFeedbackType="feedbackGeneric"`, `accessibilityFlags="flagDefault"`,
`canRetrieveWindowContent="false"`, `notificationTimeout="100"`, `description` are valid
for `<accessibility-service>` in API 37; `android:description` on `<service>` is valid.
No `canPerformGestures` is needed because only `performGlobalAction` is used. Subscribe
to no events (`onAccessibilityEvent` empty) is fine, though requesting
`typeWindowStateChanged` only adds IPC traffic for a no-op callback; harmless. All six
global action constants used (`GLOBAL_ACTION_NOTIFICATIONS=4`,
`QUICK_SETTINGS=5`, `LOCK_SCREEN=8`, `RECENTS=3`, `HOME=2`, `BACK=1`) exist in API 37
`AccessibilityService` (javap verified); `GLOBAL_ACTION_LOCK_SCREEN` is API 28+ and
minSdk is 31.

### I1 — INFO: action dispatch / background-activity-launch audit (no blockers)
**Where:** `actions/ActionExecutor.kt:16-46`, `actions/AppActions.kt:10-42`,
`actions/SystemActions.kt:17-28`, `service/ZuppAccessibilityService.kt:33-48`.

- Every route in `ActionExecutor.execute` is inside a `try/catch (Throwable)` and returns
  the callee Boolean; `ZuppActions` callbacks are also covered; `AppActions` wraps both
  `launchApp` and `launchShortcut` (including the `getShortcutIntent` + `PendingIntent.send`
  fallback) in `try/catch (Throwable)`; `SystemActions` catches `Exception` around both
  `openAssistant` and `perform`. No unguarded `startActivity`/binder calls found.
- `startActivity` is always given `FLAG_ACTIVITY_NEW_TASK` from the application context
  (`ActionExecutor` is built with `context.applicationContext` in AppRoot), which is
  required. Background-activity-launch (BAL) restrictions on API 31–37 are satisfied
  because every trigger originates while Zupp's HOME activity is visible/foreground
  (home gestures, practice pad button, Home press). `PendingIntent.send()` from the
  launcher process while foreground is permitted; `CanceledException` is caught.
  `ACTION_ASSIST` implicit intent is covered by the ASSIST `<queries>` entry.
- `SystemActions.openAssistant()` returns `true` after `startActivity` returns even if
  the assist target immediately no-ops/cancels; acceptable. If no handler exists,
  `ActivityNotFoundException` → false.
- No `RECEIVER_EXPORTED`/dynamic receivers, no exported providers/activities other than
  MainActivity. `VIBRATE` permission is declared (needed for haptics? `performHapticFeedback`
  does not require VIBRATE, but harmless).

## Verified OK

1. **HOME declaration:** `MAIN` + `HOME` + `DEFAULT` (+ `LAUNCHER`) filter, `exported=true`,
   `launchMode=singleTask`, `resumeWhilePausing=true`, `stateNotNeeded=true`,
   `excludeFromRecents=true` — all valid API 37 attributes and correct for a HOME activity.
   (`stateNotNeeded` means saved instance state is not persisted across relaunch; expected
   for a launcher that resets to home.)
2. **Accessibility service + config:** declaration has permission, intent-filter, meta-data;
   config XML compiles and attributes are valid; instance tracking via
   `@Volatile instance` is set in `onServiceConnected` and cleared in `onUnbind`/`onDestroy`;
   all `GLOBAL_ACTION_*` constants valid for API 37.
3. **RoleManager ROLE_HOME:** `isRoleAvailable`/`isRoleHeld`/`createRequestRoleIntent`
   APIs exist and are used correctly except the launch mechanism (H1).
4. **LauncherApps:** `getShortcuts`, `startShortcut(pkg,id,null,null,user)`,
   `getShortcutIntent(pkg,id,null,user)` + `send()`,
   `getShortcutBadgedIconDrawable(shortcut, density)` all present and correctly typed on
   API 37; `SecurityException`/failures caught → empty/false.
5. **PackageManager / `<queries>`:** MAIN/LAUNCHER query is covered by `<queries>`;
   self-listing note in L2; HOME fallback query missing (L1).
6. **Home press via `onNewIntent`:** delivered by `singleTask` HOME activity; `RESUMED`
   check correctly filters return-from-app delivery (onNewIntent precedes onResume);
   residual false-positive/300ms caveats in L3.
7. **Dispatch safety:** all intent/action paths wrapped; BAL fine while Zupp foreground
   (I1).

## Recommended priority

1. H1 (role request from Activity via Activity Result, no `NEW_TASK`; non-Activity →
   HOME settings fallback).
2. M2 (`exported="true"` for accessibility service).
3. M1 (consume Back on home root).
4. L1 (`<queries>` HOME), L2 (self-listing), L3 (document/gate Home-press edge cases).
