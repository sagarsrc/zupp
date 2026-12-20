# Zupp — Build Contract (read fully before writing code)

Zupp is an Android 17 (API 37) home-screen replacement whose only job is gestures: 13
Nova-Launcher-Prime-style home-screen gestures plus 4 extra inputs (icon swipe up/down,
folder swipe, Home button), each bindable to one of 11 actions. UI copy is English,
dark-first, premium-minimal ("graphite + signal lime").

## Ground rules for every agent

1. **Only create/edit the files listed under your assignment.** Never edit files owned by
   another agent, and never edit these shared files: `settings.gradle.kts`,
   `build.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, `res/values/*`,
   `core/model/Gesture.kt`, `core/model/Action.kt`, `core/gesture/GestureContract.kt`,
   `actions/ActionCallbacks.kt`, `service/AccessibilityContract.kt`, `ui/theme/Theme.kt`,
   `ui/components/ZuppComponents.kt`, `ui/common/ActionVisuals.kt`, `MainActivity.kt`,
   `ZuppApp.kt`, `docs/`. The project is being written in parallel; these files already exist.
2. **Do NOT run Gradle** (other agents and the lead are compiling the same project). Write
   code carefully against the APIs below. You may read any file. If something in the
   contract seems wrong, write a note in `docs/contract-notes/<your-agent-name>.md` and
   follow the contract as written.
3. **No new dependencies.** Available: Kotlin stdlib, coroutines, Compose (UI, Foundation,
   Material3 1.5, material-icons-extended 1.7.8, animation), activity-compose, lifecycle
   (runtime-compose, viewmodel-compose, service, process), core-ktx 1.20, JUnit 4 for tests.
   No Hilt, no Room, no DataStore, no Navigation-Compose, no coil.
4. **Kotlin, package `com.zupp.gestures`**, 4-space indent, production quality: no TODOs, no
   stub bodies, no placeholder text. Keep files cohesive and commented only where non-obvious.
5. **Compose rules**: Material3 only; use `ZuppTheme` tokens (`ZuppColors`, `MaterialTheme`)
   and shared components (`GlassCard`, `SectionLabel`, `ZuppTopBar`, `Pressable`,
   `PrimaryButton`, `GhostButton`, `IconBadge`, `StatusPill`, `EmptyState`, `ZuppDivider`,
   `ZuppBackground`) instead of reinventing chrome. Every icon-only button needs a
   `contentDescription`. Root of every full screen: `ZuppBackground(Modifier.fillMaxSize())`
   and pad content with `Modifier.safeDrawingPadding()` (MainActivity calls
   `enableEdgeToEdge`). Do not use experimental APIs without `@OptIn`; prefer stable ones.
6. **Android 17 / API 37, minSdk 31**: modern APIs are fine. Always wrap intents /
   cross-process calls in try/catch so a missing target app never crashes the launcher.
7. **No `android.util.Log` spam** — at most a few `Log.w` on caught failures. (Unit-testable
   pure classes must not import `android.*`.)
8. **Final report** (your last message): list files written, public API actually exposed,
   anything you could not do, and any assumption. Keep it under 150 words.

## Environment (only needed by the lead / QA)

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_HOME=$HOME/Library/Android/sdk
GRADLE=~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle
$GRADLE :app:assembleDebug :app:testDebugUnitTest --console=plain
```

## Package map

```
com.zupp.gestures
├── core.model      GestureId, GestureCategory, ActionType, ActionSpec  (lead, frozen)
├── core.gesture    TouchSample, PointerSample, SampleAction, GestureThresholds (lead)
│                   GestureEngine (agent 1), GestureView (agent 2)
├── data            ActionCodec, SettingsRepository (agent 3)
│                   AppInfo, ShortcutInfo, AppRepository, ShortcutRepository (agent 7)
├── actions         ActionCallbacks (lead), ActionExecutor, AppActions, ZuppActions (agent 4)
│                   SystemActions, PermissionChecker (agent 5)
├── service         AccessibilityAction (lead), ZuppAccessibilityService (agent 6)
├── ui.theme        ZuppTheme, ZuppColors (lead)
├── ui.components   ZuppBackground, GlassCard, … (lead)
├── ui.common       actionIcon, gestureIcon, ActionSpec.displayTitle() (lead)
├── ui.home         HomeScreen, HomeState (agent 8); AppTile, FolderTile, iconSwipeTarget (agent 9)
├── ui.drawer       AppDrawer (agent 10)
├── ui.search       ZuppSearch (agent 11)
├── ui.settings     SettingsScreen (agent 12); GestureDetailScreen, pickers (agent 13)
├── ui.onboarding   OnboardingScreen (agent 14)
├── ui.testpad      GesturePracticeScreen (agent 15)
├── MainActivity, ZuppApp, AppRoot, LaunchController (lead)
└── app/src/test    GestureEngineTest (agent 16); ActionCodecTest / DefaultBindingsTest / ModelContractTest (agent 17)
```

---

## Frozen contracts

### `core.model` (already written — read the files)

```kotlin
enum class GestureId(val category: GestureCategory, val title: String, val hint: String) {
  // 13 home-screen gestures
  SWIPE_UP, SWIPE_DOWN, SWIPE_LEFT, SWIPE_RIGHT, DOUBLE_TAP,
  DOUBLE_TAP_SWIPE_UP, DOUBLE_TAP_SWIPE_DOWN,
  TWO_FINGER_SWIPE_UP, TWO_FINGER_SWIPE_DOWN, PINCH_IN, PINCH_OUT,
  ROTATE_CLOCKWISE, ROTATE_COUNTERCLOCKWISE,
  // 4 extra inputs
  ICON_SWIPE_UP, ICON_SWIPE_DOWN, FOLDER_SWIPE, HOME_PRESS
}
GestureId.entries / GestureId.homeScreen (13) / GestureId.extraInputs (4) / GestureId.grouped
GestureId.fromNameOrNull(String?): GestureId?

enum class ActionType(val title: String, val description: String, val configurable: Boolean, val requirement: ActionRequirement) {
  LAUNCH_APP, LAUNCH_SHORTCUT,
  OPEN_APP_DRAWER, EXPAND_NOTIFICATIONS, EXPAND_QUICK_SETTINGS, LOCK_SCREEN,
  OPEN_RECENTS, OPEN_ZUPP_SETTINGS, OPEN_ZUPP_SEARCH, TOGGLE_DOCK, OPEN_ASSISTANT
}
ActionType.pickerOrder  // display order for the picker

data class ActionSpec(
  val type: ActionType,
  val packageName: String? = null,   // LAUNCH_APP, LAUNCH_SHORTCUT
  val className: String? = null,     // LAUNCH_APP (activity class, may be null)
  val shortcutId: String? = null,    // LAUNCH_SHORTCUT
  val label: String? = null,         // display label (app name / shortcut name)
)
```

### `core.gesture.GestureContract.kt` (already written — read it)

`PointerSample(id, x, y)`, `SampleAction { DOWN, MOVE, UP, CANCEL }`,
`TouchSample(timeMs, action, pointers)`, `GestureThresholds(...)` (dp values, ms, degrees).

**`TouchSample` semantics** (GestureView must produce exactly this; GestureEngine must consume it):
- `DOWN`: `ACTION_DOWN` → 1 pointer; `ACTION_POINTER_DOWN` → all pointers currently down.
- `MOVE`: all pointers currently down.
- `UP`: after a pointer lifts (`ACTION_POINTER_UP` → remaining pointers still down;
  `ACTION_UP` → empty list). So in a two-finger gesture, `ACTION_POINTER_UP` produces
  `UP` with 1 pointer, and the final lift produces `UP` with 0 pointers.
- `CANCEL`: empty list.
- `timeMs = MotionEvent.eventTime` (ms). Coordinates are view-local px of the raw pointers.

### `GestureEngine` (agent 1) — must match this behavior exactly

```kotlin
package com.zupp.gestures.core.gesture
class GestureEngine(
    private val density: Float,
    private val thresholds: GestureThresholds = GestureThresholds(),
) {
    /** Feed one frame. Returns a recognized gesture, or null. At most one result per call. */
    fun onSample(sample: TouchSample): GestureId?
    /** Clear all in-flight state (e.g. when the host view detaches). */
    fun reset()
}
```
All thresholds in dp are converted with `dp * density` px. Pure Kotlin (no `android.*`).
The engine is stateful, single-instance per touch stream, driven solely by samples —
**no clocks, no timers, no coroutines**.

Algorithm (normative):

*Session*: from the first `DOWN` of a gesture until all pointers are up or `CANCEL`.

**Tap tracking**
- On a single-finger `UP` (pointers now empty, session never had 2+ pointers): if movement
  from the session's start point ≤ `tapSlopPx` AND `upTime - downTime ≤ tapMaxDurationMs`
  → it's a **tap**: remember `pendingTap = (upTime, upX, upY)`, return `null`.
- A non-tap single-pointer `UP` that emits a swipe always clears `pendingTap`.
- `pendingTap` is ignored (cleared) once `now - pendingTap.time > doubleTapTimeoutMs`.

**Single-finger session**
- On the first `DOWN`: if a valid `pendingTap` exists AND the new down point is within
  `doubleTapSlopPx` of the first tap's UP point → `doubleTapArmed = true`, consume
  `pendingTap`. Otherwise `doubleTapArmed = false` and any stale `pendingTap` is cleared.
- On `UP` where all pointers are up and the session never had ≥2 pointers:
  - Let `(dx, dy)` = last pointer position − session start position.
  - If `doubleTapArmed`:
    - If `hypot(dx, dy) ≥ swipeMinDistancePx`:
      - If `|dy| ≥ |dx|` → `DOUBLE_TAP_SWIPE_UP` when `dy < 0`, else `DOUBLE_TAP_SWIPE_DOWN`.
      - Else (predominantly horizontal) → `SWIPE_LEFT` when `dx < 0`, else `SWIPE_RIGHT`.
    - Else → `DOUBLE_TAP`.
    - Emit that result and clear all state (no new `pendingTap`).
  - Else if `hypot(dx, dy) ≥ swipeMinDistancePx`: emit `SWIPE_LEFT`/`SWIPE_RIGHT` when
    `|dx| > |dy|`, else `SWIPE_UP` when `dy < 0` / `SWIPE_DOWN` when `dy > 0`.
    (Duration does not matter for swipes.)
  - Else → apply the tap rule above (may set `pendingTap`, returns `null`); otherwise null.
- A session that starts while `doubleTapArmed` and then gets a second pointer becomes a
  two-finger gesture: clear `doubleTapArmed`, do not emit DOUBLE_TAP.

**Two-finger session**
- A session becomes two-finger on the first `DOWN` sample with ≥2 pointers. Capture the
  initial state from that sample using pointers `[0]` and `[1]`: centroid, pair distance
  (`max(dist, 1f)`), pair angle `atan2(p1.y - p0.y, p1.x - p0.x)` in degrees.
- Every later sample with ≥2 pointers updates: centroid, distance, angle (normalized delta
  into `(-180, 180]` relative to the initial angle using the shortest arc).
- The **first** `UP` sample with `< 2` pointers (or `CANCEL`) ends the two-finger gesture
  and resolves it from the last state with ≥2 pointers (i.e. the state right before the
  lift). Evaluate in this priority order:
  1. `scale = dist / initialDist`; `scale ≤ pinchMinScale` → `PINCH_IN`; `scale ≥ pinchMaxScale` → `PINCH_OUT`.
  2. `|rotationDelta| ≥ rotationMinDegrees` → `ROTATE_CLOCKWISE` when `rotationDelta > 0`,
     else `ROTATE_COUNTERCLOCKWISE`. (Screen coords: y grows downward; fingers rotating
     clockwise on screen increase `atan2(p1.y-p0.y, p1.x-p0.x)`.)
  3. `|centroidDy| ≥ twoFingerSwipeMinDistancePx` AND `|centroidDy| ≥ |centroidDx|` →
     `TWO_FINGER_SWIPE_UP` when `centroidDy < 0`, else `TWO_FINGER_SWIPE_DOWN`.
  4. Otherwise `null`.
- After resolution, ignore remaining single-pointer movement of that session until all
  pointers are up (never emit a single-finger swipe from the tail of a two-finger gesture).
- `CANCEL` resolves nothing (returns `null`) and resets all state. `reset()` clears state.
- 3+ pointers: only the first two entries in `pointers` are used.

### `data.ActionCodec` (agent 3)

```kotlin
object ActionCodec {
    fun encode(spec: ActionSpec): String
    fun decode(raw: String?): ActionSpec?   // null for blank / malformed / unknown
}
```
Wire format (fields URL-encoded UTF-8 with `java.net.URLEncoder`/`URLDecoder`, separator `|`):
- `app|<pkg>|<className-or-empty>|<label-or-empty>`
- `shortcut|<pkg>|<shortcutId>|<label-or-empty>`
- `builtin|<ActionType.name>` (builtins are any non-configurable type)
`decode` validates that the type exists, that configurable types have their required fields,
and that a `builtin` type is one of the non-configurable `ActionType`s.

### `data.SettingsRepository` (agent 3)

```kotlin
package com.zupp.gestures.data
class SettingsRepository private constructor(context: Context) {
    val bindings: StateFlow<Map<GestureId, ActionSpec>>   // only bound gestures present
    val dockPackages: StateFlow<List<String>>             // packages pinned to the dock (max 4)
    val dockVisible: StateFlow<Boolean>                   // default true
    val hapticsEnabled: StateFlow<Boolean>                // default true
    val onboardingComplete: StateFlow<Boolean>            // default false

    fun setBinding(gesture: GestureId, action: ActionSpec?)   // null clears the binding
    fun resetBindings()                                       // back to defaultBindings
    fun setDockPackages(packages: List<String>)               // dedupe, keep order
    fun setDockVisible(visible: Boolean)
    fun setHapticsEnabled(enabled: Boolean)
    fun setOnboardingComplete(complete: Boolean)

    companion object {
        fun get(context: Context): SettingsRepository        // process-wide singleton (appContext)
        /** Pure map — safe to read in JVM unit tests without Android. */
        val defaultBindings: Map<GestureId, ActionSpec>
    }
}
```
Backed by `SharedPreferences("zupp_prefs")`, encoded with `ActionCodec`. Defaults:
`SWIPE_UP→OPEN_APP_DRAWER, SWIPE_DOWN→EXPAND_NOTIFICATIONS, DOUBLE_TAP→LOCK_SCREEN,
DOUBLE_TAP_SWIPE_UP→OPEN_RECENTS, DOUBLE_TAP_SWIPE_DOWN→OPEN_ASSISTANT,
TWO_FINGER_SWIPE_UP→OPEN_ZUPP_SEARCH, TWO_FINGER_SWIPE_DOWN→EXPAND_QUICK_SETTINGS,
PINCH_IN→OPEN_ZUPP_SETTINGS`; all other gestures unbound. First read seeds defaults
(unless user cleared bindings — store a `bindings_initialized` marker). No `android.*`
import at class-load time for `defaultBindings` (plain map of the frozen model types).

### `data` app + shortcut models (agent 7)

```kotlin
package com.zupp.gestures.data
data class AppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.ImageBitmap? = null,
) { val key: String get() = "$packageName/$activityName" }

data class ShortcutInfo(
    val packageName: String,
    val shortcutId: String,
    val label: String,
    val appLabel: String = "",
    val icon: androidx.compose.ui.graphics.ImageBitmap? = null,
)

class AppRepository(context: Context) {
    /** Launchable apps (MAIN/LAUNCHER), sorted by label (case-insensitive), icons 96px. */
    fun loadApps(): List<AppInfo>
    fun loadApp(packageName: String, className: String? = null): AppInfo?
}

class ShortcutRepository(context: Context) {
    /** Dynamic + manifest shortcuts for [packageName] via LauncherApps; empty list on failure. */
    fun loadShortcuts(packageName: String): List<ShortcutInfo>
    fun findShortcut(packageName: String, shortcutId: String): ShortcutInfo?
    /** Apps that publish at least one shortcut (for the shortcut picker's app step). */
    fun appsWithShortcuts(): List<AppInfo>
}
```
Use `PackageManager.queryIntentActivities` + `<queries>` (already in manifest) for apps;
`LauncherApps` for shortcuts (works because Zupp is the default launcher; catch
`SecurityException`/anything → empty). `on`-thread calls are acceptable.

### `actions` (agents 4 & 5)

```kotlin
package com.zupp.gestures.actions
interface ActionCallbacks {           // lead, frozen
    fun openAppDrawer(); fun openZuppSettings(); fun openZuppSearch(); fun toggleDock()
}

class AppActions(private val context: Context) {          // agent 4
    fun launchApp(packageName: String, className: String? = null): Boolean
    fun launchShortcut(packageName: String, shortcutId: String): Boolean
}
class ZuppActions(private val callbacks: ActionCallbacks) {   // agent 4
    fun openAppDrawer(); fun openZuppSettings(); fun openZuppSearch(); fun toggleDock()
}
class ActionExecutor(private val context: Context, private val callbacks: ActionCallbacks) {  // agent 4
    /** Dispatches [action]; false on null or failed dispatch. Never throws. */
    fun execute(action: ActionSpec?): Boolean
}

class SystemActions(private val context: Context) {       // agent 5
    fun expandNotifications(): Boolean
    fun expandQuickSettings(): Boolean
    fun lockScreen(): Boolean
    fun openRecents(): Boolean
    fun openAssistant(): Boolean
}
object PermissionChecker {                                // agent 5
    fun isAccessibilityEnabled(context: Context): Boolean
    fun isDefaultLauncher(context: Context): Boolean
    fun isSatisfied(context: Context, requirement: ActionRequirement): Boolean
    fun openAccessibilitySettings(context: Context)
    fun requestDefaultLauncher(context: Context)          // RoleManager ROLE_HOME request, fallback home settings
}
```
`ActionExecutor.execute` routing: `LAUNCH_APP` → `AppActions.launchApp(pkg, className)`;
`LAUNCH_SHORTCUT` → `AppActions.launchShortcut(pkg, shortcutId)`; `OPEN_APP_DRAWER`,
`OPEN_ZUPP_SETTINGS`, `OPEN_ZUPP_SEARCH`, `TOGGLE_DOCK` → `ZuppActions`;
`EXPAND_NOTIFICATIONS`, `EXPAND_QUICK_SETTINGS`, `LOCK_SCREEN`, `OPEN_RECENTS`,
`OPEN_ASSISTANT` → `SystemActions`. Return the callee's Boolean.
`AppActions.launchApp`: if className given → `ComponentName(pkg, className)`; else
`packageManager.getLaunchIntentForPackage(pkg)`; add `FLAG_ACTIVITY_NEW_TASK`; catch
everything. `launchShortcut`: `LauncherApps.startShortcut(pkg, id, null, null, null)` (or
`getShortcutIntent` + `startActivity` fallback); catch everything.

```kotlin
package com.zupp.gestures.service
enum class AccessibilityAction { NOTIFICATIONS, QUICK_SETTINGS, LOCK_SCREEN, RECENTS, HOME, BACK }  // lead, frozen
class ZuppAccessibilityService : AccessibilityService() {         // agent 6
    companion object {
        @Volatile var instance: ZuppAccessibilityService? = null  // set onServiceConnected, cleared on unbind/destroy
        fun isRunning(): Boolean
        /** true only if connected and performGlobalAction returned true. */
        fun perform(action: AccessibilityAction): Boolean
    }
}
```
Mapping: NOTIFICATIONS→`GLOBAL_ACTION_NOTIFICATIONS`, QUICK_SETTINGS→`GLOBAL_ACTION_QUICK_SETTINGS`,
LOCK_SCREEN→`GLOBAL_ACTION_LOCK_SCREEN` (API 28+), RECENTS→`GLOBAL_ACTION_RECENTS`,
HOME→`GLOBAL_ACTION_HOME`, BACK→`GLOBAL_ACTION_BACK`. `onAccessibilityEvent`/`onInterrupt`
empty. `SystemActions` calls `ZuppAccessibilityService.perform(...)`. `openAssistant()`:
try `Intent(Intent.ACTION_ASSIST)` with `FLAG_ACTIVITY_NEW_TASK`, catch → false.
`PermissionChecker.isAccessibilityEnabled`: `ZuppAccessibilityService.isRunning()` OR
`saved enabled_accessibility_services` contains the component. `isDefaultLauncher`:
`RoleManager.isRoleHeld(ROLE_HOME)` (API 29+) with intent-resolve fallback.

---

## Agent assignments (exact files + signatures)

### 1. `gesture-engine` — `core/gesture/GestureEngine.kt`
Implement `GestureEngine` exactly per the normative algorithm above. Pure Kotlin only
(no `android.*`, no logging). KDoc concise. Keep helper functions private.

### 2. `gesture-view` — `core/gesture/GestureView.kt`
```kotlin
package com.zupp.gestures.core.gesture
class GestureView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var onGesture: ((GestureId) -> Unit)? = null
    var hapticsEnabled: Boolean = true       // var; when true, performHapticFeedback on emit
    var showTrail: Boolean = true            // subtle touch trail drawn on canvas (default true)
    fun reset()                              // engine.reset()
}
```
- Builds a `GestureEngine(resources.displayMetrics.density)` and feeds `TouchSample`s from
  `onTouchEvent` using the exact sample semantics above: handle `ACTION_DOWN`,
  `ACTION_POINTER_DOWN`, `ACTION_MOVE`, `ACTION_POINTER_UP`, `ACTION_UP`, `ACTION_CANCEL`;
  for UP samples exclude the pointer that lifted (`ACTION_POINTER_UP`) or send empty list
  (`ACTION_UP`). `event.eventTime` for `timeMs`. Use `event.getPointerId(i)`, `event.getX(i)`.
- On a non-null engine result: if `hapticsEnabled` → `performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)`;
  then `onGesture?.invoke(id)`.
- `showTrail`: draw a soft touch ripple/trail in `onDraw` (accent `0xFFC9F73A` at low alpha,
  fading over ~350ms via `postInvalidateOnAnimation`; `setWillNotDraw(!showTrail)` when
  toggled). Convert pointer positions to the engine. Keep it lightweight and never block touches.
- `onTouchEvent` returns true; call `parent?.requestDisallowInterceptTouchEvent(true)` on down.
- `onDetachedFromWindow` → `reset()`. Don't consume/emit on multi-pointer down beyond feeding samples.

### 3. `settings-store` — `core/model/ActionCodec.kt`, `data/SettingsRepository.kt`
Per contracts above. `SettingsRepository.defaultBindings` must be accessible in JVM tests
(no Android calls in its initializer). Bindings stored per gesture under `binding_<GestureId>`;
`resetBindings` writes the defaults back; `setBinding(g, null)` removes the key and keeps
the initialized marker so defaults are not re-seeded. Persist every change synchronously
enough that a process death right after `setBinding` keeps it (`commit()` or `apply()`, your call).
Dock packages stored as a newline-joined string; cap at 4; ignore duplicates.

### 4. `action-core` — `actions/ActionExecutor.kt`, `actions/AppActions.kt`, `actions/ZuppActions.kt`
Per contracts above. ActionExecutor constructs `AppActions`/`SystemActions`/`ZuppActions`
internally. All dispatches try/catch → false. `AppActions.launchApp` prefers `className`
when non-null, else launch intent for package. For shortcuts use `LauncherApps` with the
app's user (`Process.myUserHandle()`); `startShortcut` first, then `getShortcutIntent` +
`startActivity` fallback. No UI code here.

### 5. `system-actions` — `actions/SystemActions.kt`, `actions/PermissionChecker.kt`
Per contracts above. `PermissionChecker.openAccessibilitySettings` starts
`Settings.ACTION_ACCESSIBILITY_SETTINGS`. `requestDefaultLauncher`:
`RoleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)` with `FLAG_ACTIVITY_NEW_TASK`
(API 29+), catch → `Settings.ACTION_HOME_SETTINGS`. `isDefaultLauncher`: `RoleManager`
`isRoleHeld(ROLE_HOME)`, fallback to resolving the HOME intent. All safe.

### 6. `accessibility-service` — `service/ZuppAccessibilityService.kt`, `res/xml/accessibility_service_config.xml`
Per contracts above. XML config: `accessibilityEventTypes="typeWindowStateChanged"`,
`accessibilityFeedbackType="feedbackGeneric"`, `accessibilityFlags="flagDefault"`,
`canRetrieveWindowContent="false"`, `notificationTimeout="100"`,
`description="@string/accessibility_description"`. Track instance in
`onServiceConnected`/`onUnbind`/`onDestroy`. `perform` maps actions to
`performGlobalAction` constants and returns its result (false if no instance).

### 7. `app-repos` — `data/AppModels.kt`, `data/AppRepository.kt`, `data/ShortcutRepository.kt`
Per contracts above. App list: `PackageManager.queryIntentActivities(Intent(ACTION_MAIN).addCategory(CATEGORY_LAUNCHER), 0)`
→ for each, label via `activityInfo.loadLabel(pm)`, icon via `loadIcon(pm).toBitmap(96, 96).asImageBitmap()`
(catch icon failures → null), dedupe by packageName+activityName, sort by label.
Also include a private helper to build `AppInfo` from a `ResolveInfo`.
Shortcuts: `LauncherApps.getShortcuts(ShortcutQuery().setPackage(pkg).setQueryFlags(FLAG_MATCH_DYNAMIC or FLAG_MATCH_MANIFEST or FLAG_MATCH_PINNED), Process.myUserHandle())`;
label via `shortcut.shortLabel ?: shortcut.longLabel`; icon via `launcherApps.getShortcutIcon(shortcut.id, pkg, density, user)`? If unavailable use `getShortcutBadgedIconDrawable(shortcut, density).toBitmap(...)`. Convert safely. `findShortcut` = `loadShortcuts(pkg).firstOrNull { it.shortcutId == id }`.
`appsWithShortcuts`: iterate `loadApps()` and keep those with `loadShortcuts(pkg).isNotEmpty()` — fine if O(n); it's only called from the picker.

### 8. `home-screen` — `ui/home/HomeState.kt`, `ui/home/HomeScreen.kt`
```kotlin
package com.zupp.gestures.ui.home

data class HomeState(
    val dockApps: List<AppInfo> = emptyList(),
    val dockVisible: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

@Composable
fun HomeScreen(
    state: HomeState,
    onOpenApp: (AppInfo) -> Unit,
    onOpenDrawer: () -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onFolderSwipe: () -> Unit,
    onHomeGesture: (GestureId) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
)
```
- Fill screen with `ZuppBackground`; underneath the chrome, place a `GestureView` via
  `AndroidView` that fills the whole screen and forwards every recognized gesture through
  `onHomeGesture` (keep `onHomeGesture` fresh with `rememberUpdatedState`; update
  `hapticsEnabled = state.hapticsEnabled` in `update` and call `reset()` in `onRelease`).
- Editorial clock layout: small "ZUPP" wordmark + tiny status dot top-left; large clock
  (`displayLarge`, weight Light) + date line (`bodyMedium`, muted) in the upper-left third;
  a small settings `IconButton` (Icons.Rounded.Settings, contentDescription "Zupp settings")
  top-right. Clock updates every second with `produceState` using `java.time.LocalTime` /
  `LocalDate` formatting (e.g. `HH:mm`, "EEEE, d MMMM").
- Bottom: the dock. If `state.dockVisible`: a centered `Row` of `FolderTile(label = "Apps",
  onTap = onOpenDrawer, onSwipe = onFolderSwipe, hapticsEnabled = …)` followed by up to four
  `AppTile(app, onTap = { onOpenApp(app) }, onSwipe = { onIconSwipe(it, app) }, hapticsEnabled = …)`
  and, to complete 5 slots, subtle dashed empty slots (own drawing). When
  `!state.dockVisible` show a very quiet hint line near the bottom instead. Dock horizontal
  padding 20.dp, `navigationBarsPadding()` already covered by safeDrawingPadding; keep
  dock comfortably above the gesture-bar inset.
- Subtle "gesture affordance" hint under the clock: one small line like
  "Swipe · tap · pinch — it's all yours" in `labelMedium`, muted. No flat cards, no clutter.
- Root applies `Modifier.fillMaxSize().safeDrawingPadding()` inside `ZuppBackground`.
- Tapping empty space does nothing. Long-press on empty space (Compose `pointerInput` on a
  background layer *behind* icons but above the GestureView is risky — skip; instead the
  settings gear is the entry point). Do not put any Compose pointerInput over empty-space
  areas: the GestureView must receive them.

### 9. `icon-folder` — `ui/home/IconGesture.kt`, `ui/home/AppTile.kt`, `ui/home/FolderTile.kt`
```kotlin
package com.zupp.gestures.ui.home

@Composable
fun Modifier.iconSwipeTarget(
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,      // emits ICON_SWIPE_UP or ICON_SWIPE_DOWN
    onLongPress: (() -> Unit)? = null,
    hapticsEnabled: Boolean = true,
    enabled: Boolean = true,
): Modifier

@Composable
fun AppTile(
    app: AppInfo,
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    tileSize: Dp = 56.dp,
)

@Composable
fun FolderTile(
    label: String = "Apps",
    onTap: () -> Unit,
    onSwipe: () -> Unit,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    tileSize: Dp = 56.dp,
)
```
- `iconSwipeTarget`: `pointerInput` + `awaitEachGesture` (no clickable). On press: record
  down time/pos; long-press timer (500 ms) invokes `onLongPress` if provided; when vertical
  movement `|dy| ≥ 24.dp` and `|dy| > |dx|` → haptic + emit `ICON_SWIPE_UP` (dy<0) /
  `ICON_SWIPE_DOWN`, consume until up. If released with movement < touch slop and duration
  < 500 ms → `onTap` + haptic. Long press when `onLongPress == null`: do nothing.
  Consume the gesture so the GestureView underneath never fires.
- `AppTile`: Column centered, width `tileSize + 16.dp`: rounded icon tile (`tileSize × tileSize`,
  corner 18.dp) showing `app.icon` bitmap with `ContentScale.Crop` - or, when null, a letter
  fallback tile (PanelHi bg, first letter of label, 22.sp semi-bold); label under it in
  `labelMedium` (maxLines 2, center, ellipsis). Whole tile wrapped in `iconSwipeTarget`.
- `FolderTile`: same footprint: 2×2 mini-grid glyph on a PanelHi rounded tile with a 1.dp
  stroke, label = label param. `onSwipe` maps to the folder swipe (call haptic + onSwipe when
  vertical swipe, or any swipe ≥ 16dp — folder has a single FOLDER_SWIPE binding). Use
  `iconSwipeTarget(onTap, onSwipe = { onSwipe() })`.

### 10. `app-drawer` — `ui/drawer/AppDrawer.kt`
```kotlin
package com.zupp.gestures.ui.drawer
@Composable
fun AppDrawer(
    apps: List<AppInfo>,
    onOpenApp: (AppInfo) -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onDismiss: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
)
```
Full-screen overlay (AppRoot draws it above HomeScreen): frosted graphite surface
(`ZuppColors.InkSoft.copy(alpha=0.98f)` in a `ZuppBackground` is fine), `safeDrawingPadding`.
Top: drag handle pill (tap or vertical drag-down ≥ 48.dp → onDismiss), a search bar pill
("Search apps", Icons.Rounded.Search, clickable → onSearch) and a small "N apps" label.
Body: `LazyVerticalGrid(GridCells.Fixed(4))` of app cells (icon 56.dp rounded 18.dp from
`app.icon`, label under, `combinedClickable`-free: tap → onOpenApp; also support icon swipe
up/down → onIconSwipe(ICON_SWIPE_UP/DOWN, app) using the same 24.dp vertical-dominant
detection via a small local `pointerInput` — do not import agent 9's file). Section headers
per first letter in a sticky header style or simple full-width label rows. Alphabetical
index rail on the right edge (letters) that scrolls the grid (optional if time allows — core
is the grid). Back press is handled by AppRoot; do not add `BackHandler` here. Empty state:
`EmptyState`. Nothing else.

### 11. `zupp-search` — `ui/search/ZuppSearch.kt`
```kotlin
package com.zupp.gestures.ui.search
@Composable
fun ZuppSearch(
    apps: List<AppInfo>,
    onOpenApp: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
)
```
Full-screen overlay. Composition: top row with a back/close IconButton (`Icons.Rounded.Close`,
contentDescription "Close search") + a borderless `BasicTextField` (auto-focused via
`FocusRequester` + `LaunchedEffect` + `keyboardController?.show()`), placeholder "Search
apps…", text style `titleLarge`, accent cursor. Below:
- Query blank → `SectionLabel("All apps")` + a compact horizontal-wrap of quick app chips
  (first 8 apps) or a 2-column list; keep it elegant: a "Quick launch" list of the first 6
  apps with icons.
- Query non-blank → case-insensitive match on `label` (and `packageName`), ranked: prefix
  matches first, then contains, then package match. Rows: icon 44.dp, label, package in
  muted `bodySmall`; tap → `onOpenApp`. Highlight matched substring in the label with the
  accent color. IME action Search → open first result. No results → `EmptyState`.
- `BackHandler(onBack = onDismiss)` is allowed here (it is an overlay) plus tap on the close button.
- Keep result rows with keys (`app.key`).

### 12. `settings-ui` — `ui/settings/SettingsScreen.kt`
```kotlin
package com.zupp.gestures.ui.settings
@Composable
fun SettingsScreen(
    bindings: Map<GestureId, ActionSpec>,
    dockPackages: List<String>,
    dockVisible: Boolean,
    hapticsEnabled: Boolean,
    isDefaultLauncher: Boolean,
    isAccessibilityEnabled: Boolean,
    onGestureClick: (GestureId) -> Unit,
    onDockVisibleChange: (Boolean) -> Unit,
    onEditDock: () -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenPractice: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
)
```
- `ZuppBackground` + `safeDrawingPadding` + `LazyColumn` (contentPadding bottom 32.dp).
  `ZuppTopBar(title = "Settings", onBack = onBack)` (sticky or as first item).
- **Hero header** card: "Gestures & inputs" title + subtitle "13 gestures. Every one yours."
  and a small accent `IconBadge(Icons.Rounded.Gesture)`.
- **Setup status** card: two rows — "Default launcher" (StatusPill Ready/Needs setup) and
  "Accessibility actions" (Ready/Needs setup), each with chevron; whole card tap →
  `onOpenOnboarding` (label "Finish setup" when anything is missing).
- **Gesture list** by `GestureId.grouped`: for each category a `SectionLabel(category.label)`
  and a `GlassCard` containing rows (hairline dividers between rows): leading `IconBadge(gestureIcon(gesture))`,
  title = `gesture.title`, subtitle = bound action `spec?.displayTitle() ?: "Not set"` (muted when unset),
  trailing `Icons.Rounded.ChevronRight`; row click → `onGestureClick(gesture)`. Bound rows
  show the action icon (`actionIcon(spec.type)`) as a tiny 16.dp glyph before the subtitle
  or use accent tint on the badge: bound → accent, unbound → muted. All 17 rows present.
- **Dock** card: toggle row "Show dock" → `onDockVisibleChange`; divider; row "Dock apps"
  with subtitle "X of 4 pinned" + "Edit" text button / row chevron → `onEditDock`.
- **Feedback** card: toggle "Haptic feedback" → `onHapticsChange`.
- **Practice** card row: "Gesture practice" subtitle "Try every gesture on a live pad" + chevron → `onOpenPractice`.
- **Reset** row: "Reset gestures to defaults" in `ZuppColors.Danger` → confirm `AlertDialog`
  ("Reset all gesture bindings?" Cancel / Reset) → `onReset`.
- Use Material3 `Switch` with accent colors. Icons: `Icons.Rounded.ChevronRight`,
  `Icons.Rounded.Gesture`, `Icons.Rounded.PlayArrow`, `Icons.Rounded.RestartAlt` (verify names in
  material-icons-extended; if unsure use core `Icons.Rounded.KeyboardArrowRight`).
  Do not use any gesture icon literally other than via `gestureIcon()`.

### 13. `gesture-detail-pickers` — `ui/settings/GestureDetailScreen.kt`, `ui/settings/pickers/AppPicker.kt`, `ui/settings/pickers/ShortcutPicker.kt`, `ui/settings/pickers/DockEditorSheet.kt`
```kotlin
package com.zupp.gestures.ui.settings
@Composable
fun GestureDetailScreen(
    gesture: GestureId,
    current: ActionSpec?,
    apps: List<AppInfo>,
    onBind: (ActionSpec?) -> Unit,       // null = clear binding
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
)
```
```kotlin
package com.zupp.gestures.ui.settings.pickers
@Composable
fun AppPicker(
    apps: List<AppInfo>,
    title: String = "Choose an app",
    onPick: (AppInfo) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
)
@Composable
fun ShortcutPicker(
    apps: List<AppInfo>,                 // used for the app step if packageName == null
    packageName: String? = null,         // when set: load shortcuts for this app immediately
    onPick: (ShortcutInfo) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
)
@Composable
fun DockEditorSheet(
    current: List<String>,               // currently pinned package names
    apps: List<AppInfo>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
)
```
- `GestureDetailScreen`: full screen; header `ZuppTopBar(title = gesture.title, subtitle =
  gesture.hint, onBack = internalBack)`. Internal step state:
  1. **actions** — hero card (big gesture icon in accent badge, gesture title + hint,
     "Currently: <displayTitle or Not set>"). Then `SectionLabel("Choose an action")` and a
     `GlassCard` list of rows for `ActionType.pickerOrder` + a final "Not set" row:
     `IconBadge(actionIcon(type))`, title, description, trailing chevron; actions whose
     `requirement == ACCESSIBILITY` show a tiny "Accessibility" StatusPill (active=false) as a hint.
     Click: configurable `LAUNCH_APP` → step **app**; `LAUNCH_SHORTCUT` → step **shortcut**;
     builtin → `onBind(ActionSpec.builtin(type))`; "Not set" → `onBind(null)`.
  2. **app** — `AppPicker(apps, onPick = { onBind(ActionSpec(LAUNCH_APP, it.packageName, it.activityName, label = it.label)) }, onBack = { step = actions })`.
  3. **shortcut** — `ShortcutPicker(apps, onPick = { onBind(ActionSpec(LAUNCH_SHORTCUT, it.packageName, shortcutId = it.shortcutId, label = it.label)) }, onBack = { step = actions })`.
  `BackHandler` pops the internal step first, else calls `onBack`.
- `AppPicker`: header with back chevron + title; search `BasicTextField` filter pill;
  `LazyColumn` of apps (icon 44.dp or letter fallback, label, chevron); tap → `onPick`.
  Keys = `app.key`. Empty state when filter yields nothing.
- `ShortcutPicker`: if `packageName == null` → first reuse `AppPicker` limited to apps that
  have shortcuts (`remember { ShortcutRepository(ctx).appsWithShortcuts() }`) to choose an app;
  then load `ShortcutRepository(ctx).loadShortcuts(pkg)` (do it in `LaunchedEffect` /
  `produceState`, result on main), show list: icon 44.dp (fallback: app tile/letter),
  label, "from <package>" muted; tap → `onPick(ShortcutInfo)`. Empty state: "No shortcuts
  available for this app" with back to the app step. Loading state: small `CircularProgressIndicator`.
- `DockEditorSheet`: `ModalBottomSheet` (Material3) or full overlay; lists apps with
  leading icon, label, trailing check `IconButton`/checkbox; selection ordered list of up to
  4 package names (tapping a 5th shows nothing / disabled with helper text "Up to 4 apps in
  the dock"); a "Done" `PrimaryButton` → `onSave(selected)`; `onDismissRequest = onDismiss`.
  Pre-select from `current`. Use `remember { mutableStateListOf<String>() }`.
- Use `LocalContext.current.applicationContext` for `ShortcutRepository`.

### 14. `onboarding` — `ui/onboarding/OnboardingScreen.kt`
```kotlin
package com.zupp.gestures.ui.onboarding
@Composable
fun OnboardingScreen(
    isDefaultLauncher: Boolean,
    isAccessibilityEnabled: Boolean,
    onRequestDefaultLauncher: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onOpenPractice: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
)
```
Full screen, `HorizontalPager` with 4 pages (indicator dots at the bottom, animated):
1. **Welcome** — big wordmark "Zupp", tagline "Your home screen, all gestures.",
   short paragraph, illustration built from pure Compose (e.g. concentric swipe arcs using
   `Canvas` and accent strokes). Button "Get started".
2. **Default launcher** — explain why Zupp needs to be the home app ("Zupp is a home screen.
   It only gets your gestures when it's the default launcher."), `StatusPill` live state
   (`Ready` / `Needed`), button "Set Zupp as default launcher" → `onRequestDefaultLauncher`
   (hide/soften when already ready), "Skip for now" text button.
3. **Accessibility actions** — explain what the service is used for (notifications, Quick
   Settings, recents, lock screen; never reads screen content), `StatusPill`, button "Enable
   accessibility actions" → `onRequestAccessibility`, "Skip for now" (hide when ready).
4. **Ready** — summary checklist (Default launcher ✓ / Accessibility ✓ or soft), button
   "Try the gesture pad" → `onOpenPractice`, primary button "Start using Zupp" → `onDone`.
Page state survives recomposition (`rememberPagerState`). Flags update live because AppRoot
re-reads them on resume. Use `ZuppBackground`, `PrimaryButton`, `GhostButton`, `StatusPill`.
No page requires access to be granted to continue. Keep all copy plain and honest.

### 15. `practice-pad` — `ui/testpad/GesturePracticeScreen.kt`
```kotlin
package com.zupp.gestures.ui.testpad
@Composable
fun GesturePracticeScreen(
    bindings: Map<GestureId, ActionSpec>,
    hapticsEnabled: Boolean,
    onTrigger: (GestureId) -> Unit,     // run the bound action for a gesture now
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
)
```
Full screen. `ZuppTopBar("Gesture practice", subtitle = "Draw a gesture below", onBack = onBack)`.
Upper half: a live pad — `GlassCard` (or bordered rounded box, height ~300.dp) containing an
`AndroidView(GestureView)` filling it; through `onGesture` record `lastGesture`, push into
`history` (last ~6, newest first) and show: big gesture title in `headlineMedium`, hint, and
the bound action (`spec?.displayTitle() ?: "Not set"`); when a bound action exists, a
"Run action" `PrimaryButton` → `onTrigger(lastGesture)`. Empty pad state: muted
"Try a swipe" centered with animated accent pulse ring. Update `hapticsEnabled` on the view.
Lower half: `LazyColumn`: `SectionLabel("All 13 home gestures")` then a 2-column/wrap grid of
all `GestureId.homeScreen` chips: each shows `gestureIcon`, title, and a small check
(`Icons.Rounded.Check`) when it has been detected this session, accent border when it is
`lastGesture`; tapping a chip is not required. `SectionLabel("Recent")` with history rows
(title + bound action + relative "now" not needed). `LaunchedEffect` not needed for layout.
No timers other than feedback animation. Back handled by AppRoot; do not add `BackHandler`.

### 16. `tests-engine` — `app/src/test/kotlin/com/zupp/gestures/GestureEngineTest.kt`
JUnit 4 unit tests (pure JVM, no Robolectric). Build `TouchSample` streams with helper
functions (`down(t, pts)`, `move(t, pts)`, `up(t, pts)`, `cancel(t)`), density `2.5f`
(default thresholds → dp in px = dp*2.5). Cover at least:
- swipe up / down / left / right (single pointer, distance > 56dp) → correct `GestureId`;
- short move < 56dp emits nothing and returns null;
- tap (down+up quickly, no movement) → null; second tap within 320 ms within slop → `DOUBLE_TAP`;
- two taps 400 ms apart → null (no double tap); taps 50dp apart → null;
- tap then swipe up (second down within timeout) → `DOUBLE_TAP_SWIPE_UP`; same down → `DOUBLE_TAP_SWIPE_DOWN`;
- tap then horizontal swipe → `SWIPE_LEFT` / `SWIPE_RIGHT`;
- double tap followed by a normal swipe after timeout → normal swipe;
- two-finger down + move up 60dp → `TWO_FINGER_SWIPE_UP`; down 60dp → `TWO_FINGER_SWIPE_DOWN`;
- two-finger move 30dp only → null;
- pinch in (distance 200px → 120px) → `PINCH_IN`; pinch out (200 → 300) → `PINCH_OUT`;
- rotation: rotate pointer pair +30° → `ROTATE_CLOCKWISE`; −30° → `ROTATE_COUNTERCLOCKWISE`;
  small 10° rotation → null;
- cancel resolves nothing; after `reset()` no stale state leaks (e.g. pending tap cleared);
- two-finger gesture followed by one finger lifting and the other moving 100px → no single swipe.
Use `assertEquals`/`assertNull`. Each test ≤ 15 lines using the helpers.

### 17. `tests-mapping` — `app/src/test/kotlin/com/zupp/gestures/ActionCodecTest.kt`, `DefaultBindingsTest.kt`, `ModelContractTest.kt`
- `ActionCodecTest`: round-trip for item-type? no — `LAUNCH_APP` (with/without className/label),
  `LAUNCH_SHORTCUT`, every builtin type, labels with spaces/special chars (`&`, `|`, unicode);
  `decode(null)`, `decode("")`, `decode("garbage")`, `decode("app|onlytwo")`,
  `decode("builtin|OPEN_APP_DRAWER")` valid, `decode("builtin|LAUNCH_APP")` null,
  `decode("shortcut|pkg||")` null; `decode(encode(x)) == x`.
- `DefaultBindingsTest`: `SettingsRepository.defaultBindings` has exactly the 8 documented
  entries with the documented `ActionType`s; no LAUNCH_APP/SHORTCUT default; every key is a
  `GestureId` (no Android dependency).
- `ModelContractTest`: `GestureId.homeScreen.size == 13`; the 13 names in canonical order
  (SWIPE_UP … ROTATE_COUNTERCLOCKWISE, including SWIPE_LEFT/RIGHT); `extraInputs` = the 4
  named; `ActionType.entries.size == 11`; `ActionType.pickerOrder` contains each exactly
  once; `LAUNCH_APP`/`LAUNCH_SHORTCUT` are the only configurable types; every accessibility-
  requiring type has `requirement == ACCESSIBILITY` (EXPAND_NOTIFICATIONS,
  EXPAND_QUICK_SETTINGS, LOCK_SCREEN, OPEN_RECENTS); titles non-blank.
Do not test Android-dependent classes (SettingsRepository instance, PermissionChecker).

### 18. `readme-docs` — `README.md` only
Rewrite `README.md` for Zupp: one-paragraph pitch, feature list (13 gestures + 4 inputs,
11 actions, gesture practice pad, minimal launcher), the gesture table (same 13 + 4 with
assignable action column), the action list, architecture summary (GestureView → GestureEngine
→ ActionExecutor → AccessibilityService), project layout, build instructions (JDK 21
`export JAVA_HOME=/opt/homebrew/opt/openjdk@21`, `ANDROID_HOME=$HOME/Library/Android/sdk`,
gradle command), install & device setup commands (adb install; default launcher via
`adb shell cmd role add-role-holder android.app.role.HOME com.zupp.gestures`; accessibility via
adb `settings put secure enabled_accessibility_services com.zupp.gestures/com.zupp.gestures.service.ZuppAccessibilityService`
and `accessibility_enabled 1`), notes (gestures only fire on the home screen; icon/folder
swipes; Home-press detected via `onNewIntent`; accessibility optional for system actions),
and a "Known limits" section (default-launcher required for gestures; shortcut picker needs
launcher role; no horizontal workspace pages). Do not touch `docs/experiments/`. Keep it
crisp and accurate to the contract, no marketing fluff.

---

## Lead integration (for reference)

`MainActivity` hosts `AppRoot`: screen state machine `Home / Settings / Detail(gesture) /
Onboarding / Practice`, overlays `Drawer / Search`, implements `ActionCallbacks`, executes
bindings for every gesture (home gestures, icon swipes, folder swipe, Home press via
`onNewIntent`), polls `PermissionChecker` on resume, and supplies `AppInfo` lists from
`AppRepository`. All screens are wired through the signatures above.
