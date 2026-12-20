# 20b — UI/UX & Compose runtime audit (`ui/**`)

Scope: `app/src/main/kotlin/com/zupp/gestures/ui/**` (home, drawer, search, settings, pickers,
onboarding, testpad, components, theme, common, app/AppRoot). Read-only audit; no code changed.
Line numbers are from the tree at audit time.

---

## Findings

### HIGH

**H1. Shortcut picker does PackageManager/LauncherApps/icon work synchronously on the main thread**
- `ui/settings/pickers/ShortcutPicker.kt:59` (`val appsWithShortcuts = remember(repository) { repository.appsWithShortcuts() }`).
- `ShortcutRepository.appsWithShortcuts()` calls `AppRepository(context).loadApps()` (queries all
  launcher activities **and decodes a 96×96 bitmap icon for every app**) and then
  `LauncherApps.getShortcuts()` per package. All of this runs inside composition on the main
  thread, and it ignores the `apps` list AppRoot already loaded, so it repeats the icon work.
  On a device with 100–300 apps this is a multi-second freeze / ANR risk on Settings → gesture →
  "Launch shortcut". Also keys nothing: the recomposition is not async.
- Fix: filter the passed `apps` list against shortcut availability computed off the main thread.
  e.g. `var withShortcuts by remember { mutableStateOf<List<AppInfo>?>(null) }` +
  `LaunchedEffect(apps) { withShortcuts = withContext(Dispatchers.IO) { apps.filter { repository.loadShortcuts(it.packageName).isNotEmpty() }.distinctBy { it.packageName } } }`,
  show the existing `CircularProgressIndicator` while `null`, and drop the duplicate
  `AppRepository.loadApps()`/icon decode. (The contract's `remember { ... }` note is the cause
  of this; producing the same data asynchronously keeps the contract's UI behavior.)

### MEDIUM

**M1. System Home button does nothing while Settings / Practice / Onboarding / drawer / search is open**
- `ui/app/AppRoot.kt:155-165` (`onHomePress` only acts when `screen == HOME && overlay == NONE && detailGestureName == null`).
- `MainActivity` is `singleTask` and delivers HOME via `onNewIntent`; when the user is in Zupp
  Settings and presses the system Home button, Zupp is already the home app and resumed, so the
  callback fires but every condition fails: screen stays on Settings (same for Practice,
  Onboarding, and with AppDrawer/ZuppSearch open). User cannot get to the home screen with Home.
- Fix in `onHomePress`:
  1. if `overlay != Overlay.NONE` → `overlay = Overlay.NONE` (and clear any detail state);
  2. else if `screen != Screen.HOME` → `screen = Screen.HOME`, `detailGestureName = null`;
  3. else if binding for `HOME_PRESS` exists → haptic + `executeGesture(HOME_PRESS)`.

**M2. Back destinations are hard-coded to HOME, losing origin and onboarding state**
- `ui/app/AppRoot.kt:176-186` (BackHandler always `screen = Screen.HOME`),
  `:195` (Onboarding → Practice), `:209` (`GesturePracticeScreen(onBack = { screen = Screen.HOME })`),
  `:240-245` (Settings → Onboarding, `onboardingFromSettings = true`), `:198-199`.
- Effects:
  * Onboarding page 4 "Try the gesture pad" → Practice → back (system or top bar) goes to HOME
    **without `setOnboardingComplete(true)`**; on relaunch onboarding shows again.
  * Settings → Gesture practice → back goes to HOME instead of Settings.
  * Settings → "Finish setup" onboarding, then system Back → HOME, leaving
    `onboardingFromSettings == true` stale (if onboarding is later completed from a cold start,
    `onDone` jumps to Settings instead of Home).
- Fix: keep a return destination, e.g. `var returnTo by rememberSaveable { mutableStateOf<Screen?>(null) }`
  set before switching to PRACTICE/ONBOARDING; on back restore it (and clear
  `onboardingFromSettings` when leaving onboarding via back). Alternatively only allow the
  Practice detour to return to ONBOARDING when `screen == ONBOARDING` and make the BackHandler
  case-aware instead of unconditionally `screen = HOME`.

**M3. App drawer icon swipe conflicts with `LazyVerticalGrid` scrolling and never consumes touches**
- `ui/drawer/AppDrawer.kt:407-459` (`drawerAppTarget`): `awaitFirstDown(requireUnconsumed = false)`
  does not consume, and neither down nor moves are consumed before/after firing `swipe(...)`.
- Because the grid is vertically scrollable, dragging vertically on any app cell both scrolls
  the grid (scrollable starts after ~8 dp slop) **and** fires `ICON_SWIPE_UP/DOWN` at 24 dp. The
  bound action runs while the grid visibly scrolls, and after the action fires the remaining
  drag still scrolls. Contrast with `home/IconGesture.kt:96`, which consumes down and every
  change specifically so the tile owns the gesture.
- Fix: disambiguate and own the stream. At minimum call `down.consume()` and
  `event.changes.forEach { it.consume() }` (like `iconSwipeTarget`), and consume changes once
  `handled = true`. Note the trade-off: owning all vertical drags starting on a cell stops grid
  scrolling from cells; to keep scrolling usable, either only attach `drawerAppTarget` to the
  icon+label bounds that are smaller than the cell, or only claim the gesture when the cell's
  swipe binding is set (pass a `swipeEnabled: Boolean` from AppRoot), so unbound icon swipes
  fall through to grid scrolling.

**M4. `remember(apps, ...)` keyed on the mutable `SnapshotStateList` from AppRoot never invalidates on in-place list updates**
- AppRoot owns `val apps = remember { mutableStateListOf<AppInfo>() }` and mutates it in place
  (`apps.clear(); apps.addAll(loaded)` at `AppRoot.kt:137-141`). It passes the same instance to
  children. `remember(apps, ...)` stores that instance as a key; on recomposition the stored key
  and new key are the same object (`==` true), so the calculation is not re-run even though the
  snapshot list invalidated composition.
- Affected:
  * `ui/search/ZuppSearch.kt:71` `remember(apps, query) { rankedApps(apps, query) }` — if search is
    opened before apps finish loading, results stay empty ("No apps available") until the user
    changes the query.
  * `ui/settings/pickers/AppPicker.kt:67-75` — same stale filter when non-empty query is typed
    before apps load (empty query returns the live `apps` list, which masks it).
  * `ui/settings/pickers/DockEditorSheet.kt:66` `remember(apps) { apps.distinctBy { ... } }` —
    stays empty/stale if apps arrive while the sheet is open.
  * `ui/settings/pickers/ShortcutPicker.kt:81` `remember(apps, pkg) { apps.firstOrNull... }` —
    subtitle stays as raw package name if apps load after the shortcut list opens.
- Fix: snapshot to an immutable list in composition before keying
  (`val snapshot = apps.toList(); val results = remember(snapshot, query) { rankedApps(snapshot, query) }`),
  as `AppDrawer.kt:125-126` already does, or make AppRoot expose an immutable list state via
  `derivedStateOf`/`snapshotFlow`.

**M5. Settings toggle rows expose two switch nodes and no checked state on the row**
- `ui/settings/SettingsScreen.kt:423-455`: Row is `.clickable(role = Role.Switch)` (no
  `toggleableState`) and contains Material3 `Switch(onCheckedChange = onCheckedChange)`.
- TalkBack sees two separate controls for one setting: the clickable row announces a "Switch"
  with no checked/unchecked state, and the inner Switch is a second toggle. Same pattern is
  used for both "Show dock" and "Haptic feedback".
- Fix: Row: `.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)`
  and `Switch(checked = checked, onCheckedChange = null, ...)`. Single semantics node with state.

### LOW

**L1. Dock editor selection state invisible to TalkBack**
- `ui/settings/pickers/DockEditorSheet.kt:161-197`: `Checkbox(checked = isSelected, onCheckedChange = null)`
  has no toggleable semantics (callback is null), and the clickable `PickerRowCard` only merges
  its text/number, not the checked state. A screen-reader user cannot tell which apps are pinned.
- Fix: add `.semantics { selected = isSelected }` (or `Modifier.toggleable`/`selectable(role = Role.Checkbox)`)
  on the row, or expose `stateDescription`/`toggleableState` on the checkbox in the row's merged
  semantics. Also mark the row with `disabled()` when `!canToggle`.

**L2. "Not set" subtitle contrast fails WCAG AA**
- `ui/settings/SettingsScreen.kt:411`: `ZuppColors.Muted.copy(alpha = 0.6f)` over `Panel` (#12141A)
  blends to ≈ #5F636E, contrast ≈ 3.4:1 for 12 sp text (needs 4.5:1).
- Fix: use `ZuppColors.Muted` at full opacity (≈ 7:1) and differentiate unset rows with the
  muted icon-badge/absence of action glyph instead of lowering text alpha.

**L3. Alphabet rail letters have ~18 dp × 12–18 dp touch targets**
- `ui/drawer/AppDrawer.kt:469-499`: `labelSmall` (10 sp/14 sp line) + `padding(horizontal = 4.dp, vertical = 2.dp)`
  gives ~14×18 dp targets, far below 48 dp, and letters are stacked 2 dp apart, so taps easily
  jump to the wrong letter.
- Fix: layer a minimum 24–32 dp hit area per letter (e.g. `Modifier.widthIn(min = 28.dp).heightIn(min = 24.dp)`
  or `minimumInteractiveComponentSize()` around the clickable) and rely on the existing
  `verticalScroll` for long alphabets. (Full 48 dp per letter is impossible for 26 letters; a
  32 dp rail with `padding(vertical = 4.dp)` is a reasonable compromise.)

**L4. Onboarding page content is top-aligned, not vertically centered**
- `ui/onboarding/OnboardingScreen.kt:150-160`: `Column(Modifier.weight(1f)...verticalScroll(...), verticalArrangement = Arrangement.Center)`.
  `verticalScroll` measures its child with unbounded max height, so the Column wraps its content
  and `Arrangement.Center` has zero free space to distribute; the hero content sits at the top
  (plus 24 dp padding) instead of the intended centered layout.
- Fix: give the scrollable Column a viewport-height minimum, e.g. wrap in `BoxWithConstraints`
  and use `Modifier.verticalScroll(state).heightIn(min = maxHeight)` (or `.fillMaxHeight()` on a
  non-scrolling outer Column with `weight(1f)` and center the inner content via `Arrangement.Center`
  only when it doesn't overflow).

**L5. Practice pad's `GestureView` sits above the result content and is an opaque accessibility node**
- `ui/testpad/GesturePracticeScreen.kt:110-175`: the `AndroidView(GestureView)` is the last/last-drawn
  child of the `Box` covering the liveRegion result Column; `GestureView` is a plain `View` with
  `onTouchEvent` (lint suppressed) and no accessibility actions/description. In TalkBack, the pad
  can take touch-exploration focus over the result text, and the gesture pad itself has no
  accessible way to trigger a gesture.
- Fix: set `importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO` on the pad's
  GestureView (in `factory`/`update`) so the underlying results/liveRegion remain reachable, or
  expose custom accessibility actions for the 13 gestures on the pad. (HomeScreen's full-screen
  GestureView is the same raw View; setting it NO would let TalkBack reach the clock/settings
  without an empty focus stop, which is also preferable.)

**L6. `GestureDetailScreen` action rows announce "selected" but not as a single-choice control**
- `ui/settings/GestureDetailScreen.kt:120-150`: `Modifier.semantics { selected = active }.clickable(onClick = onClick)`.
  TalkBack gets no radio/selected-item role and no single-choice semantics.
- Fix: `.selectable(selected = active, role = Role.RadioButton, onClick = onClick)` on the row.

**L7. Unbound home gestures still give haptic feedback**
- `ui/home/HomeScreen.kt:66-73` creates `GestureView` with `hapticsEnabled = state.hapticsEnabled`;
  `GestureView` fires `CONTEXT_CLICK` for every recognized gesture, while AppRoot's
  `onHomeGesture` (`AppRoot.kt:300`) simply executes `bindings[gesture]` (which may be null), so
  an unassigned gesture buzzes but does nothing. Icon/folder/home-press paths gate the haptic on
  having a binding (`AppRoot.kt:290-302`).
- Fix: either pass a `hasBinding: (GestureId) -> Boolean` / gate haptics by moving the haptic
  into AppRoot's `onHomeGesture` (set `GestureView.hapticsEnabled = false`), or have HomeScreen
  wrap `onHomeGesture` to only call when bound and let AppRoot haptic. (Contract says GestureView
  handles haptics, so gating at AppRoot/onGesture is the smaller change.)

---

## Checked and found OK (no action)

- **Home-screen empty-area touches reach `GestureView`.** Compose hit-testing only routes touches
  to the topmost pointer-input node; `HomeScreen`'s Column and its clock/dock `Box` have no
  `pointerInput`/`clickable`, so empty areas fall through to the `AndroidView(GestureView)`
  sibling underneath (`ui/home/HomeScreen.kt:66-80`). Only the settings `IconButton` and dock
  tiles (via `iconSwipeTarget`) intercept, and `iconSwipeTarget` consumes down + every change
  (`ui/home/IconGesture.kt:91-142`) so tile swipes never leak to home gestures. `onGesture` is
  wired through `rememberUpdatedState` (`HomeScreen.kt:60,68`) and `reset()` runs in `onRelease`.
- **No `LazyVerticalGrid` inside an unbounded scroll column.** The only grid is
  `ui/drawer/AppDrawer.kt:177-222`, inside `Box(fillMaxSize)` under
  `Column(fillMaxSize().safeDrawingPadding())` — bounded height. Alphabet rail's
  `verticalScroll` is bounded by `fillMaxHeight()`.
- **`ModalBottomSheet` usage is valid** (`ui/settings/pickers/DockEditorSheet.kt:79-107`):
  `@OptIn(ExperimentalMaterial3Api::class)` present, `rememberModalBottomSheetState`, content
  `LazyColumn` bounded by `.heightIn(max = 440.dp)` + `weight(1f, fill = false)` inside the
  sheet's bounded Column, `imePadding()` + `navigationBarsPadding()`. No nested-scroll crash.
- **BackHandler duplicates are safe.** `AppRoot.kt:176` is composed before `ZuppSearch.kt:75`
  and `GestureDetailScreen.kt:52`; BackHandlers dispatch LIFO on the same dispatcher, so the
  innermost enabled handler wins and only one callback runs. `AppDrawer`/`GesturePracticeScreen`
  correctly add none. `GestureDetailScreen` pops its internal step before `onBack`. (The *target*
  bug is M2, not duplicate invocation.)
- **`remember` / `LaunchedEffect` keys other than M4.** `LaunchedEffect(query)` in
  `ZuppSearch.kt:85` runs `listState.scrollToItem(0)`; the list always has at least the
  `EmptyState` item, so index 0 is valid. `ShortcutPicker` `LaunchedEffect(repository, pkg)` is
  correctly keyed and `ShortcutRepository` catches exceptions. `AppRoot` `DisposableEffect`
  keys are stable; `dockApps` is keyed by `apps.size`/`appsLoaded` (load happens once).
- **`FocusRequester` timing / `LocalSoftwareKeyboardController` nullability.**
  `ui/search/ZuppSearch.kt:75-82` uses the standard `LaunchedEffect(Unit) { focusRequester.requestFocus() }`
  pattern in a directly composed overlay (not a dialog); the modifier node is attached during
  apply before effects launch, so it does not throw "FocusRequester is not initialized" here.
  `LocalSoftwareKeyboardController.current` is nullable and every use is null-safe
  (`keyboard?.show()`/`keyboard?.hide()`), both wrapped in `runCatching`. If this overlay is ever
  moved into a dialog/sheet, add `withFrameNanos {}` or `runCatching` around `requestFocus()`.
- **safeDrawingPadding / system bars / IME.** Every full screen pads content:
  HomeScreen Column, AppDrawer Column, ZuppSearch Column, SettingsScreen Column,
  GestureDetailScreen Column / AppPicker / ShortcutPicker / DockEditorSheet, OnboardingScreen,
  GesturePracticeScreen. `HomeScreen`'s GestureView is intentionally edge-to-edge behind
  `safeDrawingPadding` chrome. Text fields live in `safeDrawingPadding` columns (which include
  IME insets) or the sheet's `imePadding()`.
- **Icon-only button descriptions.** All icon-only controls have `contentDescription`: settings
  gear, TopBar back, search close, picker clear-search, drawer drag handle, alphabet rail
  letters; tiles expose merged label text + custom accessibility actions for swipes
  (`IconGesture.kt:78-84`, `AppDrawer.kt:414-427`). Decorative chevrons/search glyphs are null
  inside labeled rows, which is correct.
- **Theme tokens/contrast** are fine for normal text (`Muted` on `Ink/Panel/PanelHi` ≥ 5:1,
  `OnAccent` on `Accent`, `Accent` on 12% accent tint); only L2 fails.
