---
title: "widget placement and resize"
experiment: 002-widget-resize
created: "2026-12-29 10:03 UTC"
---

## Goal

Make widget placement and resizing match stock launcher behavior so responsive widgets (Google
Calendar month view, etc.) get the right default size, switch layouts as they resize, and can be
moved/resized in Home edit mode.

## Plan

1. **Pure sizing helpers** (`widget/WidgetSizing.kt`): Launcher3 `getSpan` formula, default
   span (`targetCellWidth/Height` when valid, else `minWidth/minHeight`), per-axis
   min/max spans from `minResizeWidth/Height` + `maxResizeWidth/Height`, resize handle
   enablement from `resizeMode`, resize preview validation against grid + collisions.
2. **Repository** (`widget/WidgetHostRepository.kt`): cache measured cell size from Workspace;
   build options bundle with `MIN/MAX_*`, `OPTION_APPWIDGET_SIZES` (`SizeF` list), host category;
   dedupe repeated updates; expose default spans for a provider; options validated for API 31+.
3. **Workspace model/repository**: addWidget uses computed spans and tries the preferred page,
   other pages, then appends a new page; helper for checking free multi-cell areas; update spans
   for resized/moved widget.
4. **Workspace UI**:
   - Register measured cell size with host repository.
   - Widget cells no longer get an always-on double card frame (keep rounded clip; edit outline).
   - Edit mode: overlay intercepts widget touch; drag body to move widget (multi-cell aware),
     corner handles to resize with snapped live preview and min/max clamping; commit on release.
   - Widget host view kept stable across resizes; size options pushed immediately and on every
     measured size change.
5. **AppRoot / picker**: place at computed default size, switch to the pane where it landed,
   update picker copy and edit hint.
6. **Tests**: `WidgetSizingTest` (span math, target cells, min/max, resizeMode), repository tests
   for multi-page placement and persisted resize/move.
7. Build (`assembleRelease`, `testDebugUnitTest`, `lintDebug`) and verify on Pixel 10 with Calendar
   month widget resize.
