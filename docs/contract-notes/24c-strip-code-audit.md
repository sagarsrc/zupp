# 24c — Horizontal strip: feel/latency code audit

Read-only audit of the swipe pipeline. Line refs at HEAD.

## Findings (severity-ranked)

### S1 — Drags start with a visible jump; three different slop/slop-subtraction rules
- `GestureView.kt:47,101-113`: slop is a hard-coded `12dp` (Compose uses 8dp + `ViewConfiguration`), and when `pagingActive` flips the callback receives `dx = event.x - downX` — the whole pre-slop displacement is applied in one frame (~12–24dp teleport).
- `AppLibraryPage.kt:118-129`, `AppDrawer.kt:176-185`, `Workspace.kt:795-806`: Compose branches use `viewConfiguration.touchSlop` and also forward total `dx` from `down`, not `dx - activationDx`. Surfaces also differ in ratio gate (1.2f vs 1.5f) and velocity formula.
- `HomeScreen.kt:238-268`: no subtraction either; `dragStartPx = offsetPx` is captured at drag start, so the slop jump appears in one frame.
- Fix: one shared drag controller; capture `activationPos` when slop is crossed and emit `position - activationPos`.

### S2 — Stuck-strip: Compose drag branches never cancel
- `AppLibraryPage.kt:110-140`, `AppDrawer.kt:165-198`: the `awaitEachGesture` loop `break`s on missing pointer id / cancellation without calling `onPaneDragEnd`. `Workspace.kt:762-829` cancels only `dragActive`, not `paneDragging`.
- If the pointerInput coroutine is cancelled mid-drag (key change, touch cancel, second pointer), `dragging` stays `true` (`HomeScreen.kt:143`) forever: settle never runs and the strip freezes.
- Fix: `try/finally` in every loop ending drag with `cancelled=true`; HomeScreen `onDragEnd` snaps to nearest page with zero velocity on cancel.

### S3 — Velocity estimation is wrong, so flicks behave randomly
- `GestureView.kt:158-168` returns `dx / (eventTime - downTime)`: total dx over total hold time, ignoring flick timing. Press-hold-then-flick reads ~0 px/s.
- `HomeScreen.kt:256-288` **discards** the callback velocity (`_`) and recomputes from `SystemClock.uptimeMillis()` single samples. `onDragStart` sets `lastDragTime = 0L` (`:240`) and `lastDragDx = 0f` (`:239`), so the first `onDrag` sample yields a bogus `dt` and is dropped. Fast flicks deliver 1–2 MOVE events and historical samples are never read (no `event.historySize` loop), so hold-diluted `avgVelocity` wins.
- `HomeScreen.kt:275-283`: `pageFloat` uses the **undamped** `dragStartPx + dxPx`, while `offsetPx` was rubber-banded at the edges (`:263-268`). Drag past an edge, release near boundary → visible position and page decision disagree.
- Fix: use `VelocityTracker`/historical samples over the last ~100ms, pass velocity once from the bottom layer, drop duplicate smoothing, compute `pageFloat` from damped `offsetPx`.

### S4 — Wrong layer claims the gesture / actions fire mid-drag
- `Workspace.kt:795-806`: the horizontal pane branch runs regardless of `pagingEnabled`. When SWIPE_LEFT/RIGHT is bound (`AppRoot.kt:608-609`) `GestureView.pagingEnabled` is false, yet icon-area drags still move the strip.
- `GestureView.kt:120-147`: `engine.onSample` runs on every MOVE while `pagingActive`; a SWIPE_LEFT/RIGHT can fire (with haptic) mid-drag; only the UP result is swallowed (`:127-130`).
- `GestureView.kt:97-101`: `ACTION_POINTER_DOWN` calls `finishPaging(cancelled=true)` while the first finger is still down — drag aborts and snaps back mid-gesture; no pointer-id tracking. `down.consume()` (`Workspace.kt:734`) and consume-all (`:750`) steal events from the drawer grid.
- Fix: suppress engine during paging; ignore additional pointers or track the active pointer id; gate all Compose pane branches on `pagingEnabled`.

### S5 — Drag-frame cost, double writes, recomposition
- `HomeScreen.kt:143`: `dragging` is read in composition (LaunchedEffect key `:220`, PaneIndicator params `:387`, `:513`). It flips twice per drag, but that recomposes HomeScreen and recreates `onDrag`/`onDragEnd` lambdas (`:232-297`) passed to every pane, recomposing all four panes on grab/release.
- `HomeScreen.kt:208-216`: each drag event writes four `mutableStateOf` boxes (`lastDragDx`, `lastDragTime`, `smoothedVelocity`, `offsetPx`) — snapshot churn; velocity states aren't read in composition and should be plain vars in a controller. Use `mutableFloatStateOf` for `offsetPx`.
- `HomeScreen.kt:315`: `graphicsLayer` is on the whole `paneCount * width` Row. Rasterises the whole multi-screen strip every frame; use per-pane layers or `Modifier.offset { IntOffset(...) }` (fixed-width panes, no child relayout).
- `HomeScreen.kt:208-210`: initial `offsetPx` is `remember`ed without keying on `widthPx`/`pane`; rotation or window resize leaves it at the old pixel offset until the settle effect catches up. `paneCount` is not a key of the `LaunchedEffect` either (`:220`), so adding/removing a pane while resting doesn't re-anchor.
- `HomeScreen.kt:245-254`: grabbing mid-settle lets the cancelled animation write `offsetPx` one more frame after `dragStartPx` is read — a one-frame slip. Cancel synchronously before sampling.

### S6 — Nested scroll / pass ordering on Groups and Drawer
- `AppDrawer.kt:163` and `AppLibraryPage.kt:108`: the root `pointerInput` is an ancestor, so in the Main pass `LazyVerticalGrid`/`horizontalScroll` children see and consume moves first. Parent `consume()` (`AppDrawer.kt:184`) lands after the child handled the frame, so diagonal drags both scroll and drag; the `dy > slop` bail (`:180`) races the grid's slop. Use `NestedScrollConnection` / `awaitHorizontalTouchSlopOrCancellation` and check `isConsumed`.

## HorizontalPager comparison & recommendation

`HorizontalPager` already provides shared touch slop, `VelocityTracker` with historical samples, fling physics, edge clamping, correct multi-touch/pointer-id handling, child consumption + nested scroll, snap animation, lazy pages. S1, S2, S3, S6 and most of S5 disappear.

**Recommended plan (hybrid):**
1. Replace the custom strip with `HorizontalPager(state, pageCount = pages.size + 2, beyondViewportPageCount = 1)`, two-way bound to `pane` via `LaunchedEffect(pane) { animateScrollToPage(pane) }` + `snapshotFlow { settledPage }`. Delete `offsetPx`, `dragging`, `dragStartPx`, velocity state, settle `LaunchedEffect`, `PaneDragBridge`, and the three Compose drag `pointerInput` blocks (`Workspace`, `AppLibraryPage`, `AppDrawer`).
2. Keep `GestureView` only for bound swipe gestures on empty area; inert while paging. Drive `PaneIndicator` from `pagerState.currentPage`/`isScrollInProgress` read in lambda/draw scope.
3. Keep long-press icon reorder: pager owns pre-long-press horizontal swipes; once long-press starts, cancel pager drag (`userScrollEnabled`/`NestedScrollConnection` flag).
4. Fallback if pager layering fails: one shared drag controller (single slop, VelocityTracker, try/finally cancel, pointer-id lock), never three copies.
