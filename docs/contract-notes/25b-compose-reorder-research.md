# 25b — Compose/Android research: iOS-style edit mode (reorder, jiggle, remove)

Scope: AppLibraryPage groups grid + folder modal grid. Read-only findings + recommended plan.

## 1. Drag-to-reorder grid (no libraries)

**Detector.** `detectDragGesturesAfterLongPress` is simpler but gives no way to cancel on a competing pointer, exposes only local offsets, and its long-press timeout isn't tunable. Use `.pointerInput(key) { awaitEachGesture { val down = awaitFirstDown(requireUnconsumed = true); val lp = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }; if (lp == null) { /* long-press won: consume, drag loop with awaitPointerEvent */ } else { /* tap */ } } }`. On long-press consume the down/change so root horizontal pane drag (Initial pass in AppLibraryPage line ~134) never sees a pending drag. Note: the pane handler runs on `PointerEventPass.Initial` at the *root*; a child handler consumes in `Main`, too late. Put the card's drag detector also on **Initial** (or make root skip when an edit-mode/drag-active state flag is set via shared state, checked before it starts a pane drag). Simplest robust rule: root pane drag only starts if `!editMode && !dragActive` (snapshot state read at gesture start); card's long-press sets `dragActive=true` and consumes.

**Coordinates.** Never read `change.position` inside the translated item. Track drag in root space: on each change, `val p = layoutCoordinates.localToRoot(change.position)` and accumulate `dragDelta += change.positionChange()` on the un-transformed outer wrapper, or store root-space target and convert. Apply visual lift only to `graphicsLayer { translationX/Y; scaleX/Y = 1.05f; shadowElevation = 8.dp.toPx() }` on the dragged node. Set `zIndex(1f)` on the dragged item (needed for overlap + hit order). Keep the dragged node's slot in the grid fixed while dragging (no relayout of itself); reorder the *data list* when hover target changes (insert/shift), so siblings animate to their new slots.

**Recomposition cost.** All per-frame drag values (`dragX`, `dragY`, scale) must be read inside `graphicsLayer { }` lambda from `mutableFloatStateOf`/`Animatable` — this is draw/layer phase, no recomposition. Do not hoist drag offset into `remember { mutableStateOf }` passed as a parameter to the grid. `zIndex` and `scale` changes only on drag start/end.

**Hit-testing.** Prefer the existing `boundsInRoot` map (line ~635): it reflects post-layout bounds and is correct during reflow; on each drag change find the first item whose rect contains the dragged item's *center* (root coords), excluding self. Computing from grid geometry (col = floor(x/colW)) is cheaper but breaks with varying card sizes/padding; only use if the grid is strictly uniform. Throttle: only call `move(from,to)` when target index changes.

**Semantics: insert/shift, not swap.** iOS shifts items; do `list.add(to, list.removeAt(from))` and update an in-memory preview list, persisting once on drop (not per hover). Swap is jarring and breaks multi-item displacement.

**Reflow animation.** `animateItemPlacement()` is for Lazy grids only; this is a non-lazy Column grid. Use `Modifier.animateContentSize()` for container height changes and per-item `animateFloatAsState` of slot offsets (or `LookaheadScope` + `Modifier.animateBounds` / `Placement` via `graphicsLayer`). Lowest-risk for 3-col fixed grid: give each cell a stable `key` and animate `translationX/Y` toward `targetOffset - currentOffset` whenever order changes (Compose's `LookaheadScope` approach). Skip animation on the dragged node.

**Auto-scroll.** Wrap the grid in `verticalScroll`; during drag, when dragged top/bottom root Y is within ~64dp of the scroll viewport edge, run a `LaunchedEffect` loop calling `scrollState.scrollBy(±speed)` and adjust drag by scroll delta (`scrollDelta += consumed`) so the item stays under the finger. Do not use `nestedScroll` for the drag itself.

## 2. Jiggle

Only enter edit mode with ≥1 item present. Per-item `rememberInfiniteTransition`: `rotationZ` between `-1.5f..1.5f` (or ±2 for folders), duration ~140ms, `RepeatMode.Reverse`, `LinearEasing`; offset phase with `StartOffset((index % 3) * 70)` or `initialStartOffset`. Apply via `graphicsLayer { rotationZ = if (editMode) a.value else 0f }` — draw phase, no recomposition, does not alter layout bounds or hit-testing. It can cause sub-pixel jitter at edges; accept, or snap by only rotating while `editMode`. Don't run for off-screen items; stop transitions when `!editMode`. Cost is a continuous animation tick during edit mode only — acceptable for ~9 cards; disable entirely if `Settings.Global.ANIMATOR_DURATION_SCALE == 0` (read once via `LocalContext`) → shows a *scaled* static edit state (no rotation).

## 3. Removing items

- Badge: `Box(Modifier.align(Alignment.TopStart).offset(-4.dp,-4.dp))` with `IconButton`-like clickable area **≥28dp** (Apple uses 24pt visual, 44pt target; use 28–32dp target, 20dp circle). Place badge above card via `zIndex(2f)`, outside card's clickable to avoid nested click conflicts.
- Confirm vs instant: **instant + Undo snackbar** (SnackbarHost, ~4s, "Undo"). For destructive custom-folders? Still undoable since only the section record is removed; contents are just hidden from the folder, not deleted app data.
- Hiding a built-in (stock) folder: write to `hiddenSections` set in `AppSectionRepository`; card animates out. Deleting a custom folder: remove from `customSections`; apps keep overrides.
- Persistence: explicit ordered list `sectionOrder: [id]`, `hiddenSections: Set<String>`, `overrides: Map<appKey, sectionId>` (already present), `customSections`. Reset folders = clear both sets and order, restore `StockLayouts` default order; keep overrides? Recommend clearing only hidden/order/custom, keep overrides only if "Reset folders" is scoped to layout — spec: clear hidden + order + custom, leave overrides, offer separate "Reset all" in the same dialog for overrides.
- `StockLayouts` must consume `sectionOrder` filtered by existing+visible sections, then append unknown ids defensively.

## 4. Folder modal edit mode

Dialog + custom grid already handles reorder; add edit toggle. Scrim: `Dialog` window is not blur-able cross-API; use a full-screen overlay inside the dialog content or a `Popup` scrim with `Modifier.blur(20.dp)` on the underlying content (API 31+; fall back to `Color.Black.copy(0.35f)`), or use a `Box` in the page rather than Dialog for edit blur. Simpler: since the modal is already a Dialog, blur the *page behind* isn't possible without drawing it; use a darker translucent scrim + `blur` on the folder sheet's own background only.

- In edit mode, cell click does nothing except badge; long-press drag reorder stays (and can start drag without waiting if already edit mode? keep long-press for consistency).
- Moving an app out of a folder: set `override = "other"` (explicit, survives stock recategorization); never delete an app. Clearing an override reverts to StockLayouts auto category.
- Apps in Other: still render in Other; "Remove from folder" on an Other app should be disabled (it's already the fallback). Undo restores previous override entry (or absence).

## 5. Accessibility & haptics

- `Modifier.semantics { customActions = listOf(CustomAccessibilityAction("Move up"){...}, "Move down", "Remove") }` on each card and app cell; also `contentDescription` including position ("X, item 2 of 9").
- `LocalHapticFeedback.current.performHapticFeedback(HapticFeedbackType.LongPress)` on entering edit mode / starting drag; `HapticFeedbackType.TextHandleMove` (closest to CONTEXT_CLICK; `ContextClick` exists via `View.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)` on API 23+) on drop. Wrap in try/catch.
- State descriptions: set `stateDescription = if (editMode) "Edit mode" else ""` on container.

## Recommended state machine

```
enum Mode { Browse, Edit, Dragging(from, to) }
```
- Browse + long-press card → Edit (root pane swipe already won for horizontal movement; only enters if finger didn't move > touchSlop horizontally).
- Pane drag starts only if Mode==Browse and gesture doesn't begin on a card in Edit.
- Edit + drag card → Dragging; consume all pointer events in Initial pass; disable vertical scroll while dragging; auto-scroll near edges; on drop persist order once, Mode=Edit, haptic.
- Edit + badge tap → remove + snackbar; tap card = no-op; tap background → Browse.
- Drag within modal folder: same handler; badge/semantics feed the same reorder functions.

Pitfalls recap: local coords in translated layers → feedback loops; recomposing grid per frame; `.clickable` on parent swallowing badge; `animateItemPlacement` not available on non-lazy grid; pane swipe on Initial pass racing with child drag; `pointerInput` key must include item key/order index stability; cancel drag when item list mutates (reset transient state via `key`).
