---
topic: "android widget resizing"
experiment: 002-widget-resize
created: "2026-12-29 10:03 UTC"
---

## Findings

### 1. Span computation (Launcher3 `LauncherAppWidgetProviderInfo.initSpans`)

- Provider size fields (`minWidth`, `minHeight`, `minResizeWidth`, `minResizeHeight`,
  `maxResizeWidth`, `maxResizeHeight`) are in **px**; compare them against cell size in px.
- Cell geometry in Zupp already matches Launcher3: widget px for span `n` =
  `n * cell + (n - 1) * gap`. Launcher3 solves the inverse:
  `span = max(1, ceil((widgetSizePx + paddingPx + gapPx) / (cellPx + gapPx)))`.
- Default span starts from the `minWidth`/`minHeight` formula. Then
  `targetCellWidth`/`targetCellHeight` replace it **only if** both are within
  `[minSpan, maxSpan]` (Android 12+ attribute, used by Calendar month etc.).
- `minSpan = min(defaultSpan, span(minResizeWidth))` — matching the documented rule that
  `minResizeWidth` has no effect when larger than `minWidth`; missing/0 `minResizeWidth`
  computes to 1 cell. `maxSpan = grid` unless `maxResizeWidth/Height > 0`, then
  `min(grid, span(maxResize))`, always raised to at least `minSpan`.
- Resize handles are only enabled per axis when
  `(resizeMode & RESIZE_HORIZONTAL) != 0 && minSpanX < cols && maxSpanX > 1 && minSpanX < maxSpanX`
  (same for vertical).

### 2. Size options pushed to providers (`WidgetSizes.getWidgetSizeOptions`)

Launcher3 sends a Bundle with:

- `OPTION_APPWIDGET_MIN_WIDTH / MIN_HEIGHT / MAX_WIDTH / MAX_HEIGHT` = union bounds of all
  supported profile sizes (in **dp**, ints)
- `OPTION_APPWIDGET_SIZES` = `ArrayList<SizeF>` of every supported profile's widget size in dp
  (Android 12+; portrait + landscape on phones).

Providers targeting Android 12+ use `OPTION_APPWIDGET_SIZES` and build one RemoteViews per
`SizeF` (`RemoteViews.onAppWidgetOptionsChanged` / `RemoteViews(Map<SizeF, RemoteViews>)`), then
the host picks the best matching size. **Without this list, responsive/exact-layout widgets such
as Google Calendar's month view fall back to the legacy layout.** Legacy widgets still read
`MIN_*`/`MAX_*`.

Zupp's current code sent `min = max = measured w/h` with no `OPTION_APPWIDGET_SIZES` and only
after the first layout pass, so the first frame was wrong and responsive widgets stayed wrong.

### 3. Resize interaction (`AppWidgetResizeFrame`)

- Snapped increments: `hSpanInc = getSpanIncrement(deltaX / (cellWidth + borderSpace) - running)`
  (rounds to nearest cell, tracks `running` increments).
- Bounded range `[minSpan, maxSpan]` and grid bounds via `applyDeltaAndBound`; supports dragging
  left/top edges (anchor moves) as well as right/bottom edges (anchor fixed).
- During drag the launcher calls `WidgetSizes.updateWidgetSizeRanges(hostView, context, spanX,
  spanY)` **live**, so providers switch layout mid-drag; on release the new span is persisted.
- Area collision is resolved so the widget cannot overlap icons; Zupp can refuse a preview span
  when the target area is occupied.

### 4. Host view pitfalls

- `AppWidgetHostView` must not be re-inflated on every recomposition/span change; keep one view
  per widget id while resizing so live option updates apply.
- Update options when the measured cell size changes (rotation / grid change) and before/when
  the view is first shown to avoid a wrong-size first frame.
- Clip to the rounded host container; stock launchers do not add an extra frame/background around
  widgets themselves (custom launchers should avoid double card chrome around Calendar's card).
- In edit mode an overlay must capture gestures so widget content does not steal drag/resize.

## Decision for Zupp

Implement pure `WidgetSizing` helpers mirroring Launcher3 span math; have `WidgetHostRepository`
push a proper options bundle including `OPTION_APPWIDGET_SIZES`; place widgets at computed default
spans (falling back across pages / new page); add edit-mode widget move + corner resize handles
with snapped live preview, min/max clamping, and persisted spans.

## Sources

- Launcher3 `WidgetSizes.java` — `getWidgetPaddedSizes`, `getWidgetSizeOptions`,
  `updateWidgetSizeRanges`, `getSpan`-based sizing:
  https://android.googlesource.com/platform/packages/apps/Launcher3/+/refs/heads/main/src/com/android/launcher3/widget/util/WidgetSizes.java
- Launcher3 `LauncherAppWidgetProviderInfo.java` — `initSpans`, `getMinSpans`:
  https://android.googlesource.com/platform/packages/apps/Launcher3/+/refs/heads/main/src/com/android/launcher3/widget/LauncherAppWidgetProviderInfo.java
- Launcher3 `AppWidgetResizeFrame.java` — span increments, min/max clamping, live option updates:
  https://android.googlesource.com/platform/packages/apps/Launcher3/+/refs/heads/main/src/com/android/launcher3/AppWidgetResizeFrame.java
- Android Developers — Provide flexible widget layouts (`targetCellWidth`, `maxResizeWidth`,
  `OPTION_APPWIDGET_SIZES`/`SizeF` exact layouts):
  https://developer.android.com/develop/ui/views/appwidgets/layouts
- Android `AppWidgetProviderInfo` reference — resizeMode/min/max resize semantics:
  https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/appwidget/AppWidgetProviderInfo.java
