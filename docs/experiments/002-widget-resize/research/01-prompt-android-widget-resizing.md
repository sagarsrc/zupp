---
topic: "android widget resizing"
experiment: 002-widget-resize
created: "2026-12-29 10:03 UTC"
---

## Question

Zupp places every widget as a hard-coded 2×2 block, pushes only equal min/max width/height into
`updateAppWidgetOptions`, and has no resize gesture. Calendar month view (and other responsive
widgets) render at the wrong size or never switch layouts. How does AOSP Launcher3 place and
resize widgets correctly?

## Sub-questions

1. How are default widget spans derived from `AppWidgetProviderInfo` (`minWidth/minHeight`,
   `targetCellWidth/Height`, `minResizeWidth/Height`, `maxResizeWidth/Height`, `resizeMode`)?
2. What exactly must the launcher pass to `AppWidgetManager.updateAppWidgetOptions`, and how does
   Android 12+ `OPTION_APPWIDGET_SIZES` change widget layout selection (e.g. Calendar month)?
3. How does Launcher3's resize UI work (edge handles, snapped span deltas, min/max clamping,
   live option updates while dragging)?
4. What are the host-view lifecycle / padding / clipping pitfalls?
