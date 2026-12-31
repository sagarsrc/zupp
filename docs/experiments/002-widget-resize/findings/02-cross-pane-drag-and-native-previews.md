---
title: "cross-pane drag and native previews"
experiment: 002-widget-resize
created: "2026-12-29 11:20 UTC"
---

## Cross-pane widget move

- Root cause: drag state lived inside each page's `Workspace` and `applyDrop` only touched the
  source page, so a widget could never leave its pane. Panes are all composed side-by-side in
  the Home strip, so cross-pane drag needs one shared drag state + a screen-space drop target.
- Implemented:
  - `WorkspaceDrag` state hoisted into `HomeScreen`; every `Workspace` gets the shared
    `MutableState<WorkspaceDrag?>` and an `onDropDrag` callback. `HomeScreen.applyWorkspaceDrop()`
    resolves the target page from the current pane and computes the target cell from the grid
    geometry (strip coords + 16dp/68dp padding, current `gridCols`/`gridRows`), including
    multi-cell widget anchor offset (`grabCellX/Y`) and collision checks via
    `HomePage.areaFreeForWidget`.
  - Widgets/apps/folders can now move between home panes; cross-pane app/folder drops land on a
    free cell, widgets can land anywhere their full span fits. Dragging to the Remove pill still
    deletes widgets through `onRemoveWidget` (deletes the AppWidgetHost binding too).
  - Edge hover: dragging within 48dp of the left/right screen edge for 320ms switches to the
    adjacent home pane. Implemented with a `snapshotFlow { edgeDirection }.distinctUntilChanged()`
    effect in `HomeScreen`; without `distinctUntilChanged` the 320ms timer was cancelled by
    continuous pointer moves and never fired (found during device QA). `edgeConsumed` prevents
    auto-advancing through multiple panes while the finger stays at the edge.
  - All home panes keep `editMode = homeEditMode` while editing so the originating page's drag
    pointer input is not cancelled when the strip switches panes.
  - Drag preview, target-cell highlight, and Remove pill moved into a HomeScreen overlay
    (`WorkspaceDragOverlay`) so they stay on-screen while the strip translates.
- Device verified on Pixel 10: moved the 3×4 Calendar month widget from pane 1 to pane 2 by
  dragging to the right edge, waiting for the pane switch, and releasing; the widget persisted on
  pane 2 (`workspace_pages_v1` confirmed index 5 on `page-9ecd85e4`).

## Native widget previews

- Picker rewritten as a 2-column `LazyVerticalGrid` of cards with native previews. Preview
  loading (`WidgetPreview.kt`) mirrors Android/Launcher3 precedence:
  1. Android 15+ generated preview: `AppWidgetManager.getWidgetPreview(provider, profile,
     WIDGET_CATEGORY_HOME_SCREEN)` when `generatedPreviewCategories` includes home.
  2. Android 12+ scalable `previewLayout`: cloned `AppWidgetProviderInfo` with
     `initialLayout = previewLayout`, rendered in `AppWidgetHostView` via `setAppWidget(-1, info)`
     then `updateAppWidget(remoteViews)`.
     - Critical: `updateAppWidget(null)` must still be called even for null RemoteViews; it is
       what triggers `getDefaultView()` inflation of `initialLayout`. Without it the clock and
       At a Glance previews rendered blank.
  3. Static `previewImage` via `loadPreviewImage(context, 0)` → `ImageBitmap`.
  4. App icon fallback.
- Preview host views are laid out at the widget's computed default size (from `WidgetSizing` +
  measured cell metrics) with a custom `Modifier.layout` + `graphicsLayer` scale to fit the card
  (fixes clipping/blank issues vs `requiredSize`).
- Verified on device: Airtel UPI, Amazon Discovery, Audible, ChatGPT, Chrome bookmarks/search,
  At a Glance, Microsoft Calendar, Google Calendar month view/schedule, etc. show real previews;
  Calendar month view card shows the actual month grid.
- Notes: Analog clock preview shows only its transparent hands/large dial (provider previewLayout
  has transparent background), which is expected widget appearance.

## Build / device state

- `gradle :app:assembleRelease :app:testDebugUnitTest :app:lintDebug` passes.
- Device: 2 home pages; Calendar month widget (3×4) now on second pane; added extra page created
  during edge-hover QA was removed via the pane Remove chip; temp config export cleaned up.
- Nothing committed yet.
