---
title: "Adaptive folder previews by app count"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28 09:25 UTC"
---

Home folder tiles always rendered a 3-column 10dp mini grid, so folders with 1–2 apps looked like
tiny specks in a mostly empty tile. `FolderPreview` now adapts its preview grid to the contents:

- 1 app → one large icon (fills ~88% of the inner tile).
- 2 apps → two half-width icons side by side (~19dp each in a 52dp folder).
- 3–4 apps → 2×2 grid with the same large cells (3 apps center the last row).
- 5–6 apps → 2×3 grid so icons stay large instead of shrinking to 3 columns.
- 7–9 apps → compact 3×3 grid; fallback letter sizes scale with the cell.

Groups folder cards likewise enlarge previews for 1 app (34dp) and 2 apps (31dp) vs 28dp for 3.
Verified on Pixel 10 by creating a 2-app Home folder (Clock + Maps): the preview showed both icons
side by side at readable size. Restored the original Home layout from the v1.0.37 backup snapshot
before archiving the v1.0.38 config.

Also in v1.0.38: replaced `scripts/save-config.sh`'s UI automation with a shell-only app API.
`ConfigExportReceiver` (manifest permission `android.permission.DUMP`, held by adb shell) responds
to `com.zupp.gestures.action.EXPORT_CONFIG`, calls `ConfigBackup.encode` and writes the JSON to the
app's external files dir; the script broadcasts, `adb pull`s, validates and deletes it. No root,
debuggable build, or Settings taps needed. Verified on Pixel 10 (36 preferences exported).

Also in v1.0.38: wallpaper wash is now fully user-configurable. The forced light-theme floor and
fixed veils are gone; the Wallpaper backdrop sheet's slider is now "Wallpaper wash" (0% = full
untouched wallpaper, 90% nearly hidden) with a Clear quick-chip, plus a Wash colour selector
(Auto/Cream/Dark) stored as `wallpaper_wash_tone`.
