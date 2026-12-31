---
description: "widget sizing and resize implemented"
experiment: 002-widget-resize
created: "2026-12-29 10:08 UTC"
---

```mermaid
graph TD
    A[Widgets hard-coded 2x2, no resize] --> B[Launcher3 sizing research]
    B --> C[WidgetSizing span math + options bundle]
    C --> D[Default-size placement + edit-mode move/resize]
    D --> E[Tests, release build, lint pass]
    E --> F[On-device Calendar month verification]
```

## What
- Added `WidgetSizing.kt` mirroring Launcher3 `LauncherAppWidgetProviderInfo` span math and
  `WidgetSizes` options semantics.
- `WidgetHostRepository` now caches measured cell metrics, computes default spans, and pushes
  `OPTION_APPWIDGET_MIN/MAX_*`, `OPTION_APPWIDGET_SIZES` (`SizeF`, Android 12+), and
  `OPTION_APPWIDGET_HOST_CATEGORY` (deduped per widget).
- Placement now uses provider default spans (`targetCellWidth/Height` or `minWidth/minHeight`
  formula) and falls back to another page/new page via `WorkspaceRepository.placeWidget`.
- Workspace renders widgets in a keyed layer, registers cell metrics, removes the always-on
  double card frame, and adds edit-mode widget move (multi-cell aware) plus corner/edge resize
  handles with snapped live preview, min/max clamping, collision checks, and persisted spans.
- Edit-mode hint and widget picker copy updated. Added `WidgetSizingTest` and
  `WidgetWorkspaceTest` (14 new tests); full unit suite, `assembleRelease`, `lintDebug` pass.

## Key Takeaways
- Calendar month (and other responsive widgets) need `OPTION_APPWIDGET_SIZES` with a `SizeF`
  list in addition to min/max dp ints; old code sent equal min/max and no sizes list.
- Launcher3 span inverse: `ceil((widgetSizePx + paddingPx + gapPx) / (cellPx + gapPx))`;
  `targetCell*` only wins when within `[minSpan, maxSpan]`; `minSpan = min(defaultSpan,
  span(minResize*))`; `maxResize*` ignored when smaller than `minWidth/minHeight`.
- Resize handles must use root coordinates and `rememberUpdatedState` callbacks: node-local
  coordinates change as the widget box resizes.
- Widget host view must stay alive across resizes → keyed separate widget layer.

## Current State
- Branch `main`, uncommitted changes in 7 modified files + 2 new source files + 2 new tests +
  `docs/experiments/002-widget-resize/`.
- `gradle :app:assembleRelease :app:testDebugUnitTest :app:lintDebug` succeeded.
- APK at `app/build/outputs/apk/release/app-release.apk` (v1.0.38, versionCode 39, not bumped).
- No adb device connected (Wireless debugging off; phone `pixel-10` reachable on Tailscale only).
  Test APK temporarily served at `http://<mac-tailscale-ip>:8123/zupp-widget-resize-test.apk`
  (server PID in `/tmp/zupp_http_8123.pid`; kill after install confirmation).

## Issues
- Fixed during device QA: dragging the right-edge resize handle of a full-width widget was
  intercepted by the Android predictive-back edge gesture (exited edit mode). Added
  `Modifier.systemGestureExclusion()` to the handle hit targets and re-verified on device.
- Existing installed widgets stay at their stored 2×2 spans until resized manually.
- A Calendar month widget (3×3) was left on the device Home for user inspection; no release
  commit/config snapshot was made.
- Wallpaper briefly renders black after `am force-stop` + relaunch until HOME is pressed
  (pre-existing/transient, not caused by widget code).

## Decisions
- Sent a single current `SizeF` in `OPTION_APPWIDGET_SIZES` rather than guessing portrait+
  landscape profiles; orientation changes re-measure and push updated options.
- Kept widget removal as edit-mode × (direct delete) and drag-to-Remove pill; no extra dialog.
- Did not bump version or commit/tag (not requested).

## Inferred Priority
- Install/test build on Pixel 10 with Calendar month widget, fix any device UX issues, then
  commit and bump version if the user wants a release.

## Next
1. Verified on Pixel 10 over Tailscale wireless debugging: Calendar month view default 4×4,
   bottom-right shrink, body move, bottom-left expand, right-edge resize after
   systemGestureExclusion fix. See `findings/01-widget-resize-device-verification.md`.
2. Added cross-pane widget drag (edge-hover pane switch, shared drag state, HomeScreen drop grid)
   and native widget previews (Android 15 generated preview → previewLayout via AppWidgetHostView
   → previewImage fallback) in 2-column picker. See `findings/02-cross-pane-drag-and-native-previews.md`.
3. Device QA after these changes: placed Calendar widget moved from pane 1 to pane 2 successfully;
   native preview grid verified including Calendar month view card. Temporary HTTP server stopped;
   temp device config export removed; extra page created during QA removed.
4. Optional commit: `git add -A && git commit` (SSH-signed as sagarsrc), bump version only if
   releasing per `AGENTS.md`.
