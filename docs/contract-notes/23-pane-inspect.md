# 23 — Pane strip: read-only diagnosis + contract verification

Read-only inspection. No app files edited except this report. Device 66231VDCR000E3 reachable
via adb: `wm density` = 420 dpi (density 2.625), top activity `com.zupp.gestures/.MainActivity`.
No input gestures sent. Note: S1/S2/D implementers were writing assigned files concurrently while
this inspection ran; findings below refer to the pre-strip baseline (AnimatedContent) that the
contract replaces, plus contract-level risks.

## (a) Residual pane pixels

1. **`HomeScreen.kt` `AnimatedContent(targetState = pane)` (~lines 195–224)**
   - `transitionSpec`: `slideInHorizontally(tween(220)) { width -> if (forward) width else -width }`
     `togetherWith ExitTransition.None`.
   - Outgoing pane is removed immediately (`ExitTransition.None`), incoming pane translates across
     the full width in 220 ms. There is **no `clipToBounds()`** on the AnimatedContent or its
     parent; `slideInHorizontally` lays the pane out full-width then translates it outside its
     slot bounds, so it draws over the top bar / dock region during the slide and frame mixes
     with the previous composition's pixels produce the "residual/ghost" impression.
   - `Wallpaper = true` root (`ZuppBackground`) is a *translucent* scrim: gradient alphas
     `0xC2080A10` (76 %), `0xD907080B` (85 %), `0xF206070A` (95 %). While the incoming pane only
     covers part of the width (and the outgoing pane is already gone), the uncovered band shows
     the raw system wallpaper through the scrim — this is the "seeing default wallpaper at
     times while sliding". At rest the pane's tiles/cards occupy the area; mid-slide the same
     scrim is exposed as a full-height empty band and reads as the default wallpaper flashing.
2. **`Workspace.kt` `workspaceTileGestures`** — horizontal drag triggers a discrete jump:
   `val paneSwipePx = 40.dp.toPx()`; `horizontalPaneDrag = abs(delta.x) >= paneSwipePx &&
   abs(delta.x) > abs(delta.y) * 1.5f` → `paneSwipeState.value(if (delta.x < 0f) 1 else -1)`.
   It consumes every event (`event.changes.forEach { it.consume() }`) and sets `swiped = true`,
   so there is no 1:1 finger tracking and the pane swap begins at a 40 dp threshold while the
   finger is still moving — combined with the 220 ms slide over a removed outgoing pane this
   looks like the old pane snaps/ghosts out from under the finger.
3. **`AppRoot.kt` `AnimatedContent(targetState = pane >= drawerPane)`** — `tween(240)` slide,
   `ExitTransition.None`. While the drawer slides in, Home is removed at t=0; the uncovered
   left region is the drawer's own `ZuppBackground` (`wallpaper=false`, opaque Ink) plus
   `background(ZuppColors.InkSoft.copy(alpha = 0.92f))` — 8 % translucency over the static
   gradient, and the outer AnimatedContent is again unclipped. Opening/closing the drawer
   therefore swaps whole-screen layers (a second source of full-screen flash/ghost).

## (b) Wallpaper flashes

- `HomeScreen`/`AppRoot` AnimatedContent removes the outgoing pane at t=0
  (`ExitTransition.None`) and never lays panes side by side → a full-height strip of
  `ZuppBackground(wallpaper = true)` scrim-over-system-wallpaper is exposed for the entire
  220/240 ms transition (and while the finger drags before commit).
- `AppRoot` drawer transition replaces Home with the drawer *before* it covers the screen
  (same `ExitTransition.None`), so a full-screen wall is exposed on every open/close.
- `AppLibraryPage.kt` root drag handler (`trigger = 24.dp.toPx()` on release → `onGoHome()`) and
  `AppDrawer.kt` (`trigger = 24.dp.toPx()` on release → `dismissLatest()`) both wait for UP
  before starting the slide; nothing moves during the drag, so the finger is over a static pane
  until commit, then the 220/240 ms slide exposes the background.

## (c) Slow / unresponsive swipe thresholds & timings (numbers)

- `GestureView.kt`: manual `touchSlop = 12f * density` (31.5 px; system is 8 dp), long press
  `LONG_PRESS_MS = 500L`.
- `GestureContract.kt` `GestureThresholds`: `swipeMinDistanceDp = 56f` (147 px at 420 dpi),
  `tapMaxDurationMs = 260L`, `tapSlopDp = 16f`, `doubleTapTimeoutMs = 320L`.
  `GestureEngine.resolveSingle` only resolves SWIPE_LEFT/RIGHT **on lift** (`travel >=
  swipeMinPx`) — user must drag ≥ 56 dp, release, then wait for 220 ms (HomeScreen) or 240 ms
  (AppRoot) slide. One pane per gesture; no distance or velocity tracking.
- `Workspace.kt`: `LongPressMillis = 400L`; vertical icon swipe `24.dp`; folder swipe `16.dp`;
  horizontal pane jump `40.dp` on MOVE (immediate, but no tracking).
- `AppLibraryPage.kt`: `trigger = 24.dp.toPx()`, horizontal detection `dx < -slop && abs(dx) >
  abs(dy) * 1.5f`, fires on UP only.
- `AppDrawer.kt`: `trigger = 24.dp.toPx()`, horizontal `abs(dx) > slop && abs(dx) > abs(dy) * 1.5
  && dx > 0`, fires on UP only; `DrawerHandle` dismiss threshold `48.dp`.

## Contract verification (23-pane-strip-contract.md)

The strip design closes each cause:
- **Residual pixels**: all slots are siblings in one `Row` moved by a single offset; no
  composition swap, no AnimatedContent, no outgoing-pane removal, no cross-fade overlap.
  `clipToBounds` on the strip area is specified. ✅ (subject to gaps below)
- **Wallpaper flashes**: slots are exactly `widthDp` each and touch with no gaps, so the strip
  area is always covered by two pane slots during drag; the shared `ZuppBackground` stays
  behind untouched; drawer is opaque `InkSoft`. No window removal of Home on drawer open. ✅
- **Slow swipe**: `pagingEnabled` streams total dx on every MOVE (1:1 finger tracking, no wait
  for 56 dp + UP), velocity snap at 900 px/s, 180 ms `tween` only for settle/tap transitions.
  Old discrete triggers removed from all three child surfaces. ✅ (subject to gaps below)

## Gaps / risks the implementers and lead must watch

1. **CRITICAL — `Row(Modifier.width(widthDp * paneCount))` will be clamped by its parent.**
   The strip `Box`/`BoxWithConstraints` has `maxWidth = screen width`; `Modifier.width(x)`
   coerces to incoming constraints. Compose `Row` measures non-weighted children with
   `maxWidth = parentMax - alreadyUsed`; after slot 0 uses `widthDp`, slot 1 receives
   `maxWidth ≈ 0` → `Modifier.width(widthDp)` children collapse to 0 width. Use
   `Modifier.requiredWidth(widthDp * paneCount)` on the Row (or an unbounded-measure wrapper /
   `horizontalScroll(enabled = false)`), not plain `width`. Without this the strip renders only
   one column.
2. **CRITICAL — `LaunchedEffect(pane, widthPx)` races with an in-flight settle animation.**
   The effect only checks `if (!dragging)` once at launch. If the user grabs the strip during
   the 180 ms `animate(...)` (or during the explicit snap-back `scope.launch { animate(...) }`),
   that coroutine keeps writing `offsetPx` every frame while `onDrag` also writes it → jitter
   / drag fighting the snap. Key the effect on `dragging` as well (`LaunchedEffect(pane, widthPx,
   dragging) { if (!dragging) animate(...) }`) so starting a drag cancels the animation, and
   track the snap-back job (or use `Animatable`) so a new drag cancels it too. Guard
   `widthPx > 0` before dividing in `onDragEnd` (initial constraints can be 0 → NaN).
3. **Velocity math in S2/D is average, not instantaneous — contract risk.** "`vx = dx /
   elapsedSec` from last move/event times" (or total dx / total elapsed) is *average velocity
   since DOWN*: a fast drag held stationary before release still reports high velocity (wrong
   page flip), and a slow drag ending in a fast flick is diluted (no flip). Use a short window
   (~last 100 ms, e.g. two last samples or `VelocityTracker`) and clamp/guard `elapsed ~ 0`.
   Also `vx <= -900f` is 343 dp/s at 420 dpi — fairly sensitive; verify feel, consider ~dp-based
   threshold.
4. **`onPaneDrag` argument ambiguity: total dx vs per-event delta.** Contract's HomeScreen
   `onDrag(dxPx)` computes `dragStartPx + dxPx`, so children MUST pass **total dx from DOWN**
   (the existing `change.position - down.position`). Workspace/AppLibrary/Drawer wording says
   "`delta.x` on every MOVE" which reads like incremental deltas; incremental values added to
   `dragStartPx` would move the strip by only a few px. Make all three pass total dx (or change
   HomeScreen to accumulate — pick one and align).
5. **No drag-cancel callback for GestureView.** If a second finger lands (`ACTION_POINTER_DOWN`)
   or `ACTION_CANCEL` during an active pane drag, GestureView must synthesize
   `onPaneDragEnd(dx, 0f)` (or an explicit cancel). Otherwise `HomeScreen.dragging` stays
   `true`, `LaunchedEffect` never snaps back, and the strip freezes half-way off-page.
6. **Workspace tile drag vs pane drag.** `workspaceTileGestures`'s `event.changes.forEach {
   it.consume() }` runs before any decision; keep that, but ensure horizontal pane-drag is
   decided BEFORE long-press timer expiry and before vertical icon-swipe; the old handler
   consumes all changes so GestureView never sees the tile touch — Workspace must forward every
   MOVE itself (no cancellation on touchSlop race with long-press timer at 400 ms). Also
   long-press has already fired if user holds then drags horizontally: contract's branch order
   must make `longPressed` state not swallow the horizontal drag (allow pane drag while
   `longPressed` before `dragActive` starts, or cancel long-press on horizontal movement).
7. **AppDrawer `LazyVerticalGrid` fling / hit-testing.** Parent Box `pointerInput` sees Main pass
   *after* the grid child. `LazyVerticalGrid` only consumes vertical drags, so horizontal moves
   reach the parent — but the parent must not require unconsumed down and must not consume
   vertical moves. Use `awaitEachGesture` + `awaitFirstDown(requireUnconsumed = false)`, decide
   axis with the same `touchSlop` and `1.5` ratio, consume only once horizontal. Note
   `DrawerTouchShield` (old `matchParentSize` pointerInput consuming everything) must be removed,
   otherwise it swallows the grid's vertical scroll and the new drag handler.
8. **`AppLibraryPage` root padding.** Old `pointerInput` is applied after
   `.padding(horizontal = 20.dp)` on the Column, so the 20 dp side gutters don't forward drags;
   put the new handler on the outer slot/Box before padding. Same for cards: `GlassCard` /
   `combinedClickable` children cancel on drag and must not consume horizontal moves before the
   parent sees them (pointerInput on ancestor in Main pass sees consumed=false only if child
   didn't consume; `combinedClickable` cancels on slop so okay, verify).
9. **Clipping / overdraw.** `clipToBounds()` must be on the strip area AND not defeated by
   `IntOffset` rounding: `Modifier.offset { IntOffset(offsetPx.roundToInt(), 0) }` quantizes to
   whole pixels (jitter on 420 dpi, and layout-replaces every frame). Prefer
   `Modifier.graphicsLayer { translationX = offsetPx }` on the Row for subpixel-smooth 1:1
   motion plus hardware-layer translation (also keeps the drawer's opaque background from
   painting over the top bar/dock if `clipToBounds` is missed).
10. **All panes composed at once.** `Row` composes `AppLibraryPage` + every `Workspace` page +
    `AppDrawer` (with `LazyVerticalGrid`) simultaneously on first frame of Home. Expect a cold
    start cost; keep `AppLibraryPage` non-scrolling (already max 12 cards) and avoid heavy work
    in each slot. Ensure AppDrawer slot uses `Modifier.fillMaxSize()` and fits below the top bar.
11. **Hit-test interop with `GestureView`.** Full-screen `AndroidView` is declared *behind* the
    Compose Column; Compose children (tiles/cards/drawer grid) receive touches before it, and
    empty-area touches go to GestureView. Both paths call HomeScreen's `onDrag`/`onDragEnd` —
    fine, but avoid any transparent full-screen Compose `pointerInput` overlay that consumes
    DOWN (it would starve GestureView and break vertical gestures/SWIPE_UP on empty home area).
    In `AndroidView(update)`, explicitly null out `onPaneDrag`/`onPaneDragEnd` when
    `pagingEnabled == false` (use `rememberUpdatedState` for the lambdas; guard inside too).
12. **`pagingEnabled` only when both SWIPE_LEFT and SWIPE_RIGHT unbound** (contract). When one
    is bound, paging is off entirely and child horizontal drags must NOT move the strip
    (Workspace/Drawer/AppLibrary handlers still forward — HomeScreen must ignore `onDrag` if
    `!pagingEnabled`, or don't install the callbacks). Otherwise the strip moves with no
    GestureView gating.
13. **Edge resistance math sign check.** `raw > 0 → raw * 0.25` and `raw < minPx → minPx +
    (raw - minPx) * 0.25` are applied to the *offset*, but `onDragEnd` computes `pageFloat`
    from the unresisted `dragStartPx + dxPx`. At edges the visual position and the snap target
    diverge (e.g. over-drag right by 0.6 page visually shows 0.15 page, pageFloat = -0.6 →
    clamps 0; mostly harmless, but a fast flick past the edge can compute an out-of-range float
    and rely on clamp). Prefer applying resistance to the final clamped target or document.
14. **`PaneIndicator` visibility** (`pane in 1..pages.size`) means during drag from Groups (0)
    to Home (1) the indicator appears only after commit; fine per contract, just noting. Hide
    Edit/＋Pane/Remove chips while `dragging` (contract says don't show chips when dragging) —
    also hide when `offsetPx` is not on a whole page during snap-back if jitter matters.
15. **Animation settle timing 180 ms** with `FastOutSlowInEasing` from arbitrary drag offset:
    if the user releases at 0.5 pages with zero velocity, `roundToInt` picks nearest; a slow
    release gets a full 180 ms 0.5-page slide. Acceptable; `animate` initialValue must be the
    live `offsetPx` (not `-pane * widthPx`) or the strip jumps on release.
16. **`HomePress` / Back during drag.** AppRoot sets `pane = 1`; HomeScreen's `pane` prop
    changes while `dragging == true` → `LaunchedEffect` skips because dragging; once drag ends,
    `onDragEnd` calls `onPaneChange(target)` possibly overwriting the Home press. Low risk but
    cancel/drag-end coordination may be needed if observed.

## Files touched
Only `docs/contract-notes/23-pane-inspect.md`.
