# 20d — Integration & State Audit (read-only)

Scope: `MainActivity.kt`, `ui/app/AppRoot.kt`, `data/SettingsRepository.kt`,
`core/model/ActionCodec.kt`, `app/src/test/**`. No code was edited.
Line numbers are for the current snapshot (`AppRoot.kt` had its dead `unusedSpecType`
helper removed by the lead while this audit ran; findings below reflect the current file).

## 1. Gesture reachability (17/17 reach `executor.execute(bindings[gesture])`, with caveats)

| Gesture(s) | Path | Verdict |
|---|---|---|
| 13 home gestures | `HomeScreen` `GestureView` → `onHomeGesture` → `AppRoot.executeGesture` (`AppRoot.kt:270`) | Reachable on `HOME` with no overlay |
| `ICON_SWIPE_UP/DOWN` | Home `AppTile` (`AppRoot.kt:258`) and `AppDrawer` cell (`AppRoot.kt:283`) | Reachable; extra-input haptic double-fires on home tiles |
| `FOLDER_SWIPE` | `FolderTile` → `onFolderSwipe` (`AppRoot.kt:264`) | Reachable only when `dockVisible` |
| `HOME_PRESS` | `MainActivity.onNewIntent` → `activity.onHomePress` → `AppRoot.kt:155-162` | Reachable only when screen=HOME, overlay=NONE, dock editor closed; physical Home is dead on every other state |

### Findings

- **HIGH — Home button does nothing outside the pristine home screen** (`AppRoot.kt:155-162`,
  `MainActivity.kt:45-57`). When `screen != HOME`, `overlay != NONE`, or the dock editor is
  open, a physical Home press arrives through `onNewIntent` while `RESUMED`, but the
  `onHomePress` lambda is gated on `screen == HOME && overlay == NONE && detailGestureName == null`
  and simply returns. Result: Home cannot dismiss the drawer/search, cannot exit Settings,
  Practice or Onboarding, and cannot return from the dock editor unless the user manually
  navigates back. The bound `HOME_PRESS` action also never runs in those states.
  **Fix:** in `onHomePress`, if not already at pristine home, navigate home
  (`screen = HOME; overlay = NONE; detailGestureName = null; showDockEditor = false;
  onboardingFromSettings = false`) and return; only execute `bindings[HOME_PRESS]` when
  already pristine.

- **MEDIUM — Practice / onboarding-from-settings lose their origin on Back**
  (`AppRoot.kt:176-184`, `195`, `204-210`, `239-243`). `onOpenPractice` only sets
  `screen = PRACTICE`, and both the `BackHandler` fallback (`screen != HOME -> screen = HOME`)
  and `GesturePracticeScreen.onBack` hard-code `screen = HOME`. Consequences:
  1. Settings → Practice → Back lands on Home, not Settings.
  2. Onboarding page 4 → "Try the gesture pad" → Back lands on Home while
     `onboardingComplete` is still false; the final "Start using Zupp" page is skipped and
     first-run onboarding reappears on the next cold start.
  3. Onboarding opened from Settings → Back lands on Home instead of Settings and leaves
     `onboardingFromSettings = true` stale.
  **Fix:** carry an origin (`practiceFrom: Screen` / extend `Screen` with a back target, or a
  small back stack) for Practice and Onboarding. In the `BackHandler`, handle `ONBOARDING`
  first: go to `SETTINGS` when `onboardingFromSettings` (and clear it), otherwise either keep
  onboarding or explicitly treat Back as "skip" and call `setOnboardingComplete(true)`.

- **MEDIUM — First-run onboarding is silently bypassed by system Back**
  (`AppRoot.kt:176-184`). On first launch `screen == ONBOARDING` enables the generic
  `BackHandler`, which sets `screen = HOME` without setting `onboardingComplete`; the user lands
  on an incomplete setup flow that repeats on every launch. **Fix:** special-case
  `ONBOARDING` in the Back handler (stay, or treat as skip + mark complete); see previous fix.

- **LOW — Home-press detection relies on a 300 ms heuristic** (`MainActivity.kt:50-56`).
  `resumed && uptime - lastResumeAt > 300L` can false-fire when `onNewIntent` is delivered
  around resume (multi-window / `resumeWhilePausing="true"` / slow lifecycle) and drops genuine
  Home presses within 300 ms of resuming. **Fix:** track a `wasPaused` flag set in `onPause`
  and cleared in `onResume`; treat a HOME `onNewIntent` as a genuine press only when
  `wasPaused == false` and the activity is resumed, independent of wall-clock timing.

- **LOW — App drawer can be unreachable when the dock is hidden and `SWIPE_UP` is rebound**
  (`HomeScreen.kt:118-123`, `HomeScreen.kt:142-159`). With dock hidden the only drawer entry
  points are the FolderTile (gone) and whatever `SWIPE_UP` is bound to; the hint line is not
  interactive and Settings has no "open drawer" action. Recoverable via the settings gear, but
  a launcher trap. **Fix:** make the hidden-dock hint tappable to open the drawer (or add a
  persistent drawer affordance/button).

- **LOW — Double haptic on home icon/folder swipes, none when unbound** (`AppRoot.kt:258-269`
  vs `ui/home/IconGesture.kt:117-118`). `IconGesture` already fires
  `CONTEXT_CLICK` when it emits a swipe, and `AppRoot` fires `hapticTick()` again before
  executing, producing two buzzes when bound; when unbound the tile still buzzes while no
  action runs. Drawer icon swipes (`AppDrawer`) do not haptic themselves, so AppRoot's call
  is needed there. **Fix:** pick one layer — e.g. keep swipes silent in `IconGesture` and
  haptic only in `AppRoot` (add haptic to `drawerAppTarget` swipe), or remove `hapticTick()`
  from the Home callbacks and gate `IconGesture` swipe feedback on a bound flag.

## 2. AppRoot state / Compose findings

- **MEDIUM — `remember(apps)` keys on the same mutable `SnapshotStateList`**
  (`AppRoot.kt:87`; consumed in `DockEditorSheet.kt:67-78`, `AppPicker.kt:66`,
  `ZuppSearch.kt:70`, `ShortcutPicker.kt:90`). `apps` is a `mutableStateListOf` passed by
  reference; when a composable does `remember(apps)`, the stored key and new key are the same
  object. `AbstractList.equals` short-circuits on identity, so mutations (`clear`/`addAll` in
  `AppRoot.kt:149-151`) never invalidate those `remember` blocks. If the drawer/search, app
  picker, shortcut picker, or dock editor is opened before the background load finishes:
  - `ZuppSearch` / `AppPicker` stay empty until the query text changes (which changes the key);
  - `DockEditorSheet.uniqueApps` is stale forever (even changing the search query re-filters
    the stale empty list), showing "No apps yet" while apps exist;
  - `ShortcutPicker` app label can be stale.
  `AppDrawer` avoids this via `val snapshot = apps.toList()`.
  **Fix:** in `AppRoot`, expose an immutable snapshot (e.g.
  `var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }` or a
  `derivedStateOf { apps.toList() }`) and pass that; or change each `remember(apps)` to
  `remember(apps.toList())`. Also avoids subtle stale closure reads.

- **LOW — `dockApps` remember key uses `apps.size` and drops/mis-picks entries**
  (`AppRoot.kt:168-172`). Updates when apps load (both `appsLoaded` and `apps.size` change),
  so the "does dock update when apps load?" question is **yes** for the normal initial load.
  However: (a) keying on `apps.size` would go stale on any same-size reload; (b) a pinned
  package that is uninstalled/non-launchable is silently dropped, while Settings still counts
  it in "X of 4 pinned" (`SettingsScreen.kt:70`); (c) `firstOrNull { packageName == pkg }`
  picks an arbitrary activity when an app has several launcher activities instead of the
  package's default launch intent. **Fix:** key on an immutable app snapshot; resolve dock
  entries via a preferred/default launcher component or keep package launch intent; filter or
  surface stale pinned packages.

- **LOW — One-shot app load with permanent silent failure** (`AppRoot.kt:144-152`).
  `runCatching { loadApps() }.getOrDefault(emptyList())` runs once; any failure leaves the
  drawer, pickers and dock empty for the process lifetime with no retry on resume. **Fix:**
  retry on `ON_RESUME` when `apps` is empty, or expose a reloadable state with a retry.

- **Verified OK — stale lambdas / `remember` callbacks.** The `callbacks` object
  (`AppRoot.kt:94-118`) captures delegated Compose state objects (`screen`, `overlay`,
  `detailGestureName`), not stale values, and `settings` is a process singleton; `executor`
  reuses the same callbacks instance. `onHomePress` uses `rememberUpdatedState` and the
  `DisposableEffect(activity)` lambda reads that state object, so it sees fresh values.
  `HomeScreen` and `PracticePad` also forward `onGesture` via `rememberUpdatedState`/`update`.
  No stale-lambda bug found.

- **Verified OK — `rememberSaveable` for enums/nullable String.** `Screen`, `Overlay`, `Step`
  are `Serializable` enums and `String?` is supported by Compose's Android saveable whitelist,
  so `rememberSaveable { mutableStateOf(...) }` saves/restores them across configuration
  changes. Note `AndroidManifest.xml` sets `android:stateNotNeeded="true"`, so state is not
  restored after process death (a fresh process re-derives `screen` from
  `onboardingComplete`); acceptable for a launcher, but means screen/overlay restoration is
  config-change-only.

- **Verified OK — overlay vs screen transitions.** `openAppDrawer`/`openZuppSettings`/
  `openZuppSearch` (`AppRoot.kt:96-112`) clear/normalize `overlay` and `screen` so Drawer/
  Search cannot remain stacked over Settings/Practice; drawer icon swipe closes the overlay
  only for `LAUNCH_APP`/`LAUNCH_SHORTCUT`, while `OPEN_ZUPP_SETTINGS`/`OPEN_ZUPP_SEARCH`
  callbacks close/replace it themselves (`AppRoot.kt:283-292`). BackHandler ordering clears
  overlay → dock editor → detail → screen. Minor: `showDockEditor` is not cleared when screen
  changes, but it is only opened from Settings and Back dismisses it first.

- **Verified OK — SettingsDetail binding flow.** `GestureDetailScreen` → `onBind` →
  `settings.setBinding(gesture, spec)` then `detailGestureName = null` returns to Settings
  (`AppRoot.kt:213-224`). Argument positions are correct (`ActionSpec(type, packageName,
  className, label=...)` for app, `shortcutId=` named for shortcut). `rememberSaveable(gesture)`
  resets the step per gesture. Nested `BackHandler` works because the detail handler is
  registered after AppRoot's; **minor**: pickers have no own `BackHandler`, so in the
  two-step shortcut flow system Back jumps from shortcuts straight to actions instead of
  returning to the app step (top-bar Back does return to the app step via `goBack`).

- **LOW — Binding-flow main-thread shortcut scan** (`ShortcutPicker.kt:59`).
  `repository.appsWithShortcuts()` runs synchronously inside composition (`remember`) and
  calls `LauncherApps` per installed app on the main thread; can jank/ANR on large app sets.
  **Fix:** load in `LaunchedEffect` with `Dispatchers.IO`, matching `loadShortcuts`.

- **Dead code / unreachable features.** No remaining dead code in the scoped files (the
  `unusedSpecType` helper in `AppRoot.kt` was removed during this audit). The settings action
  list, all 11 actions, and all 17 gesture rows are reachable. Practice pad intentionally
  exposes only the 13 home gestures (per contract). `FOLDER_SWIPE` and home icon swipes are
  unreachable when the dock is hidden (see drawer finding above).

## 3. SettingsRepository

- **Verified OK — thread-safety.** All mutators are `@Synchronized`; `get()` uses double-checked
  locking with a `@Volatile` singleton; `StateFlow` maps/lists are replaced immutably after
  persistence; `normalizeDock` is pure. No lost-update race between concurrent setters.
- **Verified OK — default seeding / marker / reset.** First read writes defaults + marker;
  `setBinding(g, null)` removes the key while keeping `INITIALIZED = true`;
  `resetBindings` rewrites every default and removes unbound keys; `bindings` contains only
  bound gestures. `defaultBindings` initializer uses only frozen model types (JVM-safe).
- **Verified OK — dock cap/dedupe.** `normalizeDock` filters blank/newline-containing entries,
  dedupes preserving first occurrence order, and caps at 4.
- **LOW — `INITIALIZED` type corruption can wipe user bindings** (`SettingsRepository.kt:32`).
  `saved[INITIALIZED] == true` treats a non-Boolean marker (corruption/type change) as
  uninitialized and overwrites all `binding_*` keys with defaults, contradicting the nearby
  comment about one corrupt entry not hiding others. **Fix:** check key presence/boolean
  safely (e.g. if the marker key exists but is not Boolean, preserve decodable existing
  bindings rather than reseeding defaults).
- **LOW — Silent rejection of invalid `setBinding`** (`SettingsRepository.kt:62`).
  An `ActionSpec` that encodes but fails decode (e.g. blank package/className-only edge) is
  dropped silently. **Fix:** validate the spec before calling from UI (or return Boolean/log
  `Log.w`), so callers know it was not saved.
- **LOW — Main-thread synchronous `commit()` on startup and every toggle**
  (`SettingsRepository.kt:40`, `121-130`). Seeding at first composition and every switch/binding
  change performs blocking disk I/O on the main thread; `commit()` failing still updates the
  in-memory flow (UI shows saved, value lost on process death). **Fix:** update flows first and
  use `apply()` (or a background single-thread executor) for persistence; keep the marker
  semantics.

## 4. ActionCodec

- **Verified OK — malformed input.** `null`/blank, unknown tag, wrong arity, invalid `%`
  escapes (`IllegalArgumentException` caught), blank package/shortcut id, unknown builtin, and
  configurable builtins all return `null`. URL encoding round-trips spaces, `|`, `&`, `%`,
  unicode; split `limit = 5` rejects extra separators.
- **LOW — non-canonical empty optional fields / unvalidated package syntax**
  (`ActionCodec.kt:17-37`). `encode` turns `className = ""` / `label = ""` into empty fields
  that `decode` normalizes back to `null`, so `decode(encode(spec)) != spec` for such
  hand-built `ActionSpec`s (contract says round-trip for encoded specs). Package names are
  only checked `isNotBlank()` (e.g. `"not a package"` decodes), then fail at launch time.
  **Fix:** normalize blank optional fields in `ActionSpec`/callers, and optionally validate
  package/shortcut field shape in `decode`.
- **INFO — file/package mismatch.** File lives at `core/model/ActionCodec.kt` but declares
  `package com.zupp.gestures.data` (matches the task assignment and imports); harmless to
  compilation, unusual for tooling.

## 5. Tests under `app/src/test`

- **Verified OK — coverage vs contract.** `ActionCodecTest` covers app/shortcut/builtin
  round-trips, special chars, malformed inputs, invalid escapes, missing targets, configurable
  builtins. `DefaultBindingsTest` asserts exactly the 8 documented defaults and no
  configurable defaults. `ModelContractTest` asserts 13 canonical home names, 4 extra inputs,
  11 actions, picker order completeness, configurable set, accessibility set, non-blank titles.
  `GestureEngineTest` covers swipes, tap/double-tap timing/slop, double-tap swipes, two-finger
  swipes, pinch/rotation/priority, angle wrap, 3rd pointer, tail suppression, cancel/reset.
- **LOW — gaps.** No JVM tests exist for `SettingsRepository` logic (dock cap/dedupe/order,
  `resetBindings`, marker seeding, corrupt-entry handling) or for `ActionCodec` edge cases
  (`decode("app|pkg|cls|lab|extra")`, empty-string optional fields, non-blank invalid package).
  `ModelContractTest` does not assert `GestureId.entries.size == 17` or non-blank hints/
  descriptions. **Fix:** extract pure helpers (e.g. dock normalization, binding-map encode/
  decode from a string map) or make them internal/companion-testable and add unit tests; no
  Android-dependent tests required.

## Suggested priority order

1. Home button navigation (`AppRoot.kt:155-162`, `MainActivity.kt:45-57`).
2. Practice/onboarding Back origin + first-run onboarding Back (`AppRoot.kt:176-184`, `195`,
   `204-210`).
3. Immutable app list snapshot for `remember(apps)` consumers (`AppRoot.kt:87`, pickers/search).
4. Haptic single-owner fix (`AppRoot.kt:258-269` / `IconGesture.kt`).
5. SettingsRepository marker/main-thread persistence and remaining low-severity items.
