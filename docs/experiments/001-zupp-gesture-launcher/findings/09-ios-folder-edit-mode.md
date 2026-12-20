---
title: "iOS-style Groups / folder edit mode"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# iOS-style Groups / folder edit mode

## User request
- "iOS-style folder edit experience on the Groups pane" — long-press to enter edit mode, reorder
  folders, remove/hide folders, remove apps from folders, jiggle, reset.
- Follow-up: "inside folder as well i should be able to see remove apps from folder logo when touch held there".
- Follow-up: "i dont want red and - symbol it means uninstall; x and circle around it means remove in ios —
  lets keep that for folders and apps as well".

## Research inputs
- `docs/contract-notes/25a-ios-folder-edit-research.md` — 10 iOS findings + 10-point Zupp spec.
- `docs/contract-notes/25b-compose-reorder-research.md` — Compose drag-reorder recommendations.
- `docs/contract-notes/25c-groups-ux-audit.md` — current Groups UX audit.

## What shipped
**Data (`AppSectionRepository.kt`)**
- `groupOrder: StateFlow<List<String>>` (`app_group_order_v1`) — explicit folder order.
- `hiddenSections: StateFlow<Set<String>>` (`app_group_hidden_v1`) — hidden built-in folders.
- `setGroupOrder`, `hideSection` (never hides `Other`), `unhideSection`, `resetGroups` (clears
  overrides, custom sections, section order, group order, hidden set).
- Custom-folder removal also prunes the name from order/hidden sets.

**Groups pane (`AppLibraryPage.kt`)**
- Browse: `Edit` chip; hold a folder card or the pane background → edit mode (haptics).
- Edit mode: pane swipe locked; cards jiggle ±2° (per-card phase offset, `rememberInfiniteTransition`
  read only inside `graphicsLayer`); `Done`, `＋ Section`, `Reset folders` chips; hint line.
- iOS-style remove control: gray circle (`#8E8E93`) with white `×` (top-left, 30dp) — replaces the
  red `−`. Built-in folder × hides it; custom folder × asks to delete.
- Drag-and-drop folder reorder (drag card → nearest non-`Other` card becomes drop target, ring
  highlight, persisted via `onReorderGroups`; `Other` always stays last).
- Hidden folders' apps merge into `Other` so nothing disappears; 12-folder cap prioritizes custom
  folders and folds overflow built-ins into `Other`.
- `Reset folders` confirm dialog → `resetGroups`.

**Folder modal**
- Browse: tap opens app; long-press an app enters in-folder edit mode (badges + jiggle) — gesture
  release is suppressed so it doesn't also fire a tap.
- In-folder edit: every app shows the same gray × circle (`#8E8E93`, 28dp); × moves app to
  `Other` (override + section order update); tap app opens "Move … to…" dialog; hold-drag reorders
  apps (persisted `app_section_order_v1`); `Done`/`Edit` chip, `×` close.

## Bugs found & fixed during device verification
1. **ANR on entering edit mode** — R8 mapping of the ANR trace showed the pane-drag
   `awaitEachGesture` block early-returning (`if (editMode) return@awaitEachGesture`) without
   suspending, spinning the pointer dispatcher at 100% main-thread CPU (and leaving a zombie ANR
   dialog that reappeared across relaunches until "Close app").
   Fix: never return early from `awaitEachGesture`; keep awaiting events and just disable drag
   tracking while `editMode` is true.
2. **`withTimeoutOrNull` in long-press detector / section cells** — used for long-press timeout;
   replaced with `detectTapGestures(onLongPress=…)` on the pane root and
   `detectDragGesturesAfterLongPress` + `detectTapGestures` in section cells.
3. **Long-press on card also opened the folder** — card `clickable` fired on release; moved
   tap/long-press handling into the card's own pointerInput (tap+long-press in browse, drag/tap in
   edit) and made the root background detector non-interfering.
4. **Jiggle read during composition** — animated angle was returned as plain Float, recomposing 12
   cards at 60fps; now returned as `State<Float>` and read inside `graphicsLayer` (layer-only
   invalidation).
5. **Long-press release inside folder fired tap** — swallowed with a `longPressed` flag reset on
   next `onPress`.

## Verified on Pixel 10 (Android 17)
- Long-press card → edit mode, no ANR (main thread ~3% CPU), jiggle visible, × badges.
- Drag Communication/Social/Agents reorder persisted across reinstall.
- Hide Health: 11 sections, Other 38 → 40; Reset folders restores 12 sections/8-agent Agents.
- In-folder long-press shows × badges with no Move dialog; × removes Kimi from Agents (7 apps,
  Other 41); reset restores.
- ＋ Section creates "Work"; × on custom → Delete dialog; Reset cleans up.

## Follow-up round (same day)
- **No `Other` folder** ("other folder get rid of it no others needed"): `StockLayouts.appLibraryGroups`
  no longer creates an `Other` bucket; unclassified apps, hidden-folder apps and apps removed from a
  folder (override `__none__` = `StockLayouts.SECTION_NONE`) stay only in the App Drawer. The 12-folder
  cap drops overflow folders without merging. Every remaining folder is hideable/deletable (×).
- **Exiting edit mode** ("no way to get out of edit mode in folders"): prominent accent **Done** chip
  in both Groups and folder modal; tapping empty Groups background exits; system Back exits folder
  edit first, then closes the folder, then exits Groups edit. Root detector keyed on `editMode` so the
  handler restarts with the tap-to-done gesture.
