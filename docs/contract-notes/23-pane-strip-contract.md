# Zupp — Unified Pane Strip Contract (fix wallpapers/residuals/slow swipes for good)

Problem being replaced: panes changed via `AnimatedContent` slides + discrete gesture triggers.
That caused (a) previous pane ghosting ("residuals"), (b) window wallpaper flashing where the
outgoing pane was removed, (c) slow/laggy swipe feel (long drag + wait for release + 220-240 ms
animation). The fix is a real pager: **all panes laid out side-by-side in one horizontal strip**
inside `HomeScreen`, translated 1:1 with the finger, snapping with velocity; no gaps between
panes so no background/wallpaper ever shows mid-slide; the App Drawer is the last slot of the
same strip.

## Pane axis (unchanged)
`pane` index in AppRoot: `0 = Groups` · `1..pages.size = home panes (1 = Home)` ·
`pages.size + 1 = App Drawer`. Old `AnimatedContent` (both in HomeScreen and AppRoot) is REMOVED.
AppRoot no longer renders AppDrawer itself; it passes it as the strip's last slot via
`drawerContent`.

## GestureView (owned by lead — do not edit)
New members (home screen wires them):
```kotlin
var pagingEnabled: Boolean          // true when SWIPE_LEFT & SWIPE_RIGHT are both unbound
var onPaneDrag: ((dxPx: Float) -> Unit)?        // total dx in px since DOWN, only during an active horizontal drag
var onPaneDragEnd: ((dxPx: Float, velocityX: Float) -> Unit)?  // released; velocity in px/s (+ = rightwards)
```
When `pagingEnabled`, a single-pointer drag that becomes horizontal (|dx| > touchSlop and
|dx| > |dy| * 1.2) streams `onPaneDrag(totalDx)` on every MOVE, calls `onPaneDragEnd(totalDx, vx)`
on UP, and swallows the engine's SWIPE_LEFT/SWIPE_RIGHT results (so no double handling). Vertical
swipes/taps/double-tap/pinch/two-finger gestures behave exactly as before (engine unchanged).
When `pagingEnabled == false`, behaviour is identical to today (bound SWIPE_LEFT/RIGHT emit
actions).

## HomeScreen (agent S1) — new public signature
```kotlin
@Composable
fun HomeScreen(
    state: HomeState,
    pages: List<HomePage>,
    apps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    sectionOverrides: Map<String, String>,
    customSections: List<String>,
    pane: Int,                                     // committed pane from AppRoot (0..pages.size+1)
    onPaneChange: (Int) -> Unit,
    onAddPane: () -> Unit,
    onRemovePane: (Int) -> Unit,
    pagingEnabled: Boolean,                        // SWIPE_LEFT/RIGHT both unbound
    onSetSection: (String, String?) -> Unit,
    onAddSection: (String) -> Unit,
    onRemoveSection: (String) -> Unit,
    onWorkspaceChange: (List<HomePage>) -> Unit,
    onOpenFolder: (HomePage, HomeItem.Folder) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onLongPressEmpty: () -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onOpenDrawer: () -> Unit,
    onEditDock: () -> Unit,
    onFixSetup: () -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onFolderSwipe: () -> Unit,
    onHomeGesture: (GestureId) -> Unit,
    onOpenSettings: () -> Unit,
    drawerContent: @Composable (
        onPaneDrag: (Float) -> Unit,
        onPaneDragEnd: (Float, Float) -> Unit,
    ) -> Unit,
    modifier: Modifier = Modifier,
)
```
(Old `onPaneSwipe` param is gone.)

### HomeScreen layout
Keep: `ZuppBackground(wallpaper = true)` root, full-screen `AndroidView(GestureView)`, fixed top
bar (ZUPP wordmark + Settings pill), fixed quick-launch dock at the bottom, `AnimatedContent` for
the **clock minute** is fine to keep, top-level `Column` with safeDrawingPadding.
Replace the old `AnimatedContent(targetState = pane)` block with:

1. A strip area `BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds())`:
   - `widthPx = constraints.maxWidth.toFloat()`, `paneCount = pages.size + 2`,
     `widthDp = with(LocalDensity.current) { widthPx.toDp() }`.
   - `var offsetPx by remember { mutableStateOf(-pane.coerceIn(0, paneCount - 1) * widthPx) }`
     `var dragging by remember { mutableStateOf(false) }`, `var dragStartPx by remember { mutableStateOf(0f) }`.
   - `LaunchedEffect(pane, widthPx)`: if `!dragging`, compute `target = -pane.coerceIn(0, paneCount-1) * widthPx`;
     if `offsetPx != target` animate with `animate(initialValue = offsetPx, targetValue = target, animationSpec = tween(180, easing = FastOutSlowInEasing)) { v, _ -> offsetPx = v }`.
   - Drag controller functions (plain lambdas used by children + GestureView):
     - `onDragStart()` = if !dragging { dragging = true; dragStartPx = offsetPx }
     - `onDrag(dxPx)` = if !dragging { dragging = true; dragStartPx = offsetPx }; let
       `minPx = -(paneCount - 1) * widthPx`, `raw = dragStartPx + dxPx`; apply resistance beyond
       edges: if raw > 0 → raw * 0.25; if raw < minPx → minPx + (raw - minPx) * 0.25; else raw.
     - `onDragEnd(dxPx, vx)` = if !dragging return; else `dragging = false`;
       `pageFloat = -(dragStartPx + dxPx) / widthPx` (unclamped float position in pages);
       decide target: if `vx <= -900f` → `ceil(pageFloat - 0.02f)` (fast flick left: next pane),
       else if `vx >= 900f` → `floor(pageFloat + 0.02f)` (fast flick right: previous pane),
       else `pageFloat.roundToInt()`; clamp to `0..paneCount-1`; `onPaneChange(target)`.
       (The `LaunchedEffect(pane, widthPx)` above then animates from the live `offsetPx` to the
       target; if target == current pane, no key change happens → also launch an animation to
       `-pane * widthPx` explicitly via `rememberCoroutineScope().launch { animate(...) { offsetPx = v } }`.)
   - Wire `GestureView` in `AndroidView(update = { view -> ... })`: `hapticsEnabled = state.hapticsEnabled`,
     `pagingEnabled = pagingEnabled`, `onPaneDrag = { d -> onDragStart(); onDrag(d) }` mapped only
     when pagingEnabled, `onPaneDragEnd = { d, v -> onDragEnd(d, v) }`. Use `rememberUpdatedState`
     for callbacks (factory + update pattern already present).
   - Strip: `Box(Modifier.clipToBounds())` → `Row(Modifier.width(widthDp * paneCount).offset { IntOffset(offsetPx.roundToInt(), 0) })`:
     - slot 0: `Box(Modifier.width(widthDp).fillMaxHeight())` containing `AppLibraryPage(...)` with
       `modifier = Modifier.fillMaxSize().padding(top = 4.dp)` and
       `onPaneDrag = onDrag, onPaneDragEnd = onDragEnd` (agent S2 adds these two params; see below).
       `onGoHome = { onPaneChange(1) }` stays for the Home chip.
     - slots 1..pages.size (slot index `i`, page index `i-1`): `Box(Modifier.width(widthDp).fillMaxHeight())`
       containing `Column(Modifier.fillMaxSize())`:
       `HomeClockBlock(needsSetup, onFixSetup, Modifier.fillMaxWidth().padding(horizontal = 20.dp))`
       then `Box(Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) { Workspace(pages, appsByKey, badges…, pageIndex = i-1, onPageIndexChange = {}, onOpenApp, onLongPressApp, onIconSwipe, onFolderSwipe, onPaneDrag = onDrag, onPaneDragEnd = onDragEnd, onWorkspaceChange, onOpenFolder, modifier = Modifier.fillMaxSize()) }`.
     - last slot: `Box(Modifier.width(widthDp).fillMaxHeight()) { drawerContent(onDrag, onDragEnd) }`.
   - Note: during the whole drag the Row moves as one unit; panes touch each other → there is NEVER
     an empty gap, so the shared `ZuppBackground(wallpaper=true)` behind the strip is never exposed
     between panes and no previous-pane pixels can ghost through. Do NOT put per-pane opaque
     backgrounds; the single HomeScreen background must stay visible through/behind the strip.
2. Pane indicator: move OUT of the strip, rendered below the strip area and above the dock, in a
   fixed-height slot so the dock never jumps: `Box(Modifier.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) { if (pane in 1..pages.size) PaneIndicator(pane, pages.size, onPaneChange, onAddPane, onRemovePane) }`.
   Keep the current PaneIndicator design (centred animated dots, Edit text button trailing, ＋ Pane /
   Remove chips leading while editing). While `dragging` (or offsetPx not on a whole page) hide
   the Edit/＋Panes chips (just don't show chips when `dragging`); dots may stay.
3. Spacer(4.dp) + dock (unchanged) below.

Keep the accessibility `customActions` semantics on the root Column, the `HomeMenuSheet` triggers
(`onLongPressEmpty` via GestureView.onLongPress), and the "Open apps" pill when dock hidden.

## Workspace.kt + AppLibraryPage.kt (agent S2)
### Workspace
- Replace params `onPaneSwipe: (Int) -> Unit` with:
  `onPaneDrag: (Float) -> Unit` and `onPaneDragEnd: (Float, Float) -> Unit` (same on `WorkspaceCell`
  and `workspaceTileGestures`).
- In `workspaceTileGestures`: gesture starts on a tile:
  - Down → `onPressChanged(true)` (keep press-scale).
  - If the pointer moves horizontally first (|dx| ≥ touchSlop and |dx| > |dy| * 1.2) before a
    long-press fires: enter pane-drag mode (`paneDragging = true; swiped = true; finished = true`),
    consume the change, call `onPaneDrag(delta.x)` on every subsequent MOVE; on UP call
    `onPaneDragEnd(delta.x, velocityX = delta.x / elapsedSec)` (compute from last move/event times;
    px/s). Do NOT change panes directly anymore. Vertical icon swipe / folder swipe / long-press /
    tap logic unchanged (vertical icon swipe keeps 24dp threshold; folder swipe vertical only).
  - `onPressChanged(false)` in finally (keep).
- Remove the old `paneSwipePx` immediate-dismiss branch.
### AppLibraryPage
- Replace the root `pointerInput` handler with a live drag-progress handler using new params
  `onPaneDrag: (Float) -> Unit, onPaneDragEnd: (Float, Float) -> Unit`:
  - tracking horizontal drag (any direction, |dx| > touchSlop and |dx| > |dy| * 1.5): consume and
    call `onPaneDrag(delta.x)` on every MOVE; on UP call `onPaneDragEnd(delta.x, vx px/s)`; do NOT
    call `onGoHome` (the Home chip still calls onGoHome; remove the old drag-to-home logic and
    dragX/translation/graphicsLayer from the root Column). Cards keep their GlassCard press-scale
    and click behaviour. Vertical drags bail to content (no scroll needed there).
- Keep everything else (3-column grid, 124dp cards, sections, sheet, move dialog, edit mode).

## AppDrawer.kt (agent D)
Turn AppDrawer into an **embedded strip slot** (no longer a full-screen overlay):
- Remove the `ZuppBackground` wrapper, `safeDrawingPadding`, `DrawerHandle`, the whole-screen
  InkSoft background and the old swipe-right/dismiss pointer logic.
- Signature adds `onPaneDrag: (Float) -> Unit, onPaneDragEnd: (Float, Float) -> Unit` (keep all
  other params). Render a `Box(Modifier.fillMaxSize().background(ZuppColors.InkSoft))` (opaque)
  containing a `Column(Modifier.fillMaxSize().padding(top = 8.dp))`:
  - header Row: SearchPill(weight 1f) + "N apps" + close X (IconButton, contentDescription
    "Close app drawer", 44dp) → `onDismiss()` (AppRoot sets pane = 1; the strip animates).
  - quick chips Row (unchanged: Zupp settings / Home app / Android settings / App info).
  - the rest of the drawer (recents/suggested header, A–Z grid, alphabet rail, empty state) —
    unchanged content, but note the grid area must now fit below; `LazyVerticalGrid` keeps
    vertical scrolling. Bottom padding 12.dp instead of safeDrawing insets (HomeScreen already
    applies safeDrawingPadding around the strip).
- Root pointerInput on the Box: live horizontal drag forwarding — when drag becomes horizontal
  (|dx| > touchSlop and |dx| > |dy| * 1.5): consume moves and call `onPaneDrag(dx)`; on UP call
  `onPaneDragEnd(dx, vx px/s)`. Vertical drags bail immediately so the LazyVerticalGrid scrolls
  normally. Starting on the grid cells: combinedClickable cancels on drag → parent handler sees
  the horizontal drags. Do not dismiss on drag locally; AppRoot/HomeScreen snap the strip.
- Keep press scales, themed icons, badges, recents, rail, empty state, quick chips, long-press.

## GestureView + AppRoot (lead)
- GestureView: paging callbacks as specified at top.
- AppRoot: remove the Home/Drawer `AnimatedContent`; HOME branch renders `HomeScreen(...)` always,
  passing `drawerContent = { drag, dragEnd -> AppDrawer(..., onPaneDrag = drag, onPaneDragEnd = dragEnd) }`
  and `pagingEnabled = bindings[SWIPE_LEFT] == null && bindings[SWIPE_RIGHT] == null`. `pane`
  state (0..pages.size+1) unchanged; `onHomeGesture` still handles bound gestures; `onOpenDrawer`,
  SWIPE_UP→Open app drawer, drawer X/Back → pane = 1, all unchanged. AppDrawer `onDismiss` sets
  pane = 1; `onOpenApp` sets pane = 1 & launches; `onSearch` opens SEARCH overlay.

## Rules for agents
- Edit ONLY your assigned files. Do NOT run Gradle. Read this file fully + existing files before
  editing. Other agents are editing other files in the same directory right now; a missing param
  or signature while you work is expected — code strictly to this contract.
- Keep imports tidy (remove unused ones introduced by your edits). No new dependencies.
- Reply <120 words: files written, signature changes, anything the lead must finish.
