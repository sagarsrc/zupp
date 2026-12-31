---
title: "widget resize device verification"
experiment: 002-widget-resize
created: "2026-12-29 10:47 UTC"
---

## Verified on Pixel 10 (Android 17 / SDK 37)

Connected over Tailscale adb (`adb connect <phone-tailscale-ip>:<port>`, port resolved from
`dns-sd -B _adb-tls-connect._tcp local`). Installed release v1.0.38 (versionCode 39) over the
existing build.

1. **Default placement**: added Google Calendar → "Calendar month view" from Home edit → Add →
   Add widget. Placed at computed default **4×4** (rows 1–4 beside the top app row), full month
   grid rendered with events. Previously every widget was forced to 2×2.
2. **Corner resize (bottom-right)**: dragged 4×4 → 3×3; live snap + persisted span; Calendar
   switched to its narrower responsive layout (title truncated, events abbreviated).
3. **Move**: dragged widget body right one column in edit mode; anchor moved cols 0–2 → 1–3
   without overlapping other apps (collision check works).
4. **Leading-edge resize**: dragged bottom-left corner left one column 3×3 → 4×3; anchor moved
   cols 1–3 → 0–3, full-width layout re-rendered.
5. **Right-edge resize vs system back gesture**: first attempt at dragging the right-edge handle
   of a full-width widget invoked Android predictive back (large chevron overlay) and exited edit
   mode, because the handle is ~24dp from the screen edge. Fixed by adding
   `Modifier.systemGestureExclusion()` to the resize handle hit targets; re-test on the right
   edge shrank 4×3 → 3×3 while staying in edit mode.
6. **Home edit hint / picker copy** show the new resize instructions; edit handles render accent
   corner brackets with × badge top-center for two-axis widgets and border outline.

## Notes
- Test widget left on device Home at 3×3 (Calendar month view) for user inspection; device
  config differs from `configs/latest.json` (no release/config snapshot saved).
- Temporary config export file removed from device; temporary HTTP server on port 8123 stopped.
- Wallpaper briefly appeared black right after `am force-stop` + relaunch until HOME was pressed;
  unrelated to widget changes (system wallpaper takes a moment to redraw after launcher restart).
