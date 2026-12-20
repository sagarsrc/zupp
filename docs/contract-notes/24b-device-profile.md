# 24b — Empirical device profile (Pixel 10, Android 17, 66231VDCR000E3)

Read-only diagnostics; only swipe/motionevent input sent. Zupp `com.zupp.gestures` v1.0.0
(targetSdk 37, minSdk 31, 1080×2424, 420 dpi / density 2.625) running as default HOME.

> **Caveat:** another process reinstalled the release APK twice during testing
> (`lastUpdateTime` 13:40:15 and 13:41:19), killing/restarting the process mid-run.
> Frame/Perfetto numbers below were captured on the earlier build (pid 27811); vertical-scroll
> and steady-state numbers on the 13:40 build (pid 31881); current build is 13:41:19.

## 1. Refresh rate / frame rate — STUCK AT 60 Hz

- Display supports modes: 1080×2424@60 (mode 1, active) and 1080×2424@120 (mode 2, default/
  preferred) — `mRefreshRateChangeable: false`.
- Active mode is **60 Hz**: `renderFrameRate 60.000004`, `mBaseDisplayInfo.mode 1`,
  `appRequestRenderRefreshRateRange (0.0 60.0)`.
- `settings get system peak_refresh_rate` / `min_refresh_rate` / `screen_refresh_rate` = `null`.
- `dumpsys SurfaceFlinger`: `peak-refresh-rate: 60.00 Hz`, `Physical_Refresh_Rate: 60`.
- `dumpsys SurfaceFlinger --latency` = `16666666` ns (16.67 ms).
- Perfetto atrace: `C|27811|RenderRate|60` (221 events), `C|2727|RenderRate|60`, `C|9678|...|60`;
  zero 120 RenderRate events. App does not request a higher mode (no `preferredDisplayModeId` /
  `setFrameRate`), and system is currently capped at 60.

## 2. Swipe frame stats (home ↔ groups ↔ drawer, 7 swipes)

Post-swipe `gfxinfo` (pid 27811, 7 swipes, 13:34): **216 frames, 2 janky (0.93%)**, 0 missed
vsync, p50 7 ms / p90 10 ms / p95 10 ms / p99 15 ms, GPU p50/p90 2 ms.
Per-frame `framestats` (120-frame ring):
- Frame duration (`FrameCompleted − IntendedVsync`): min 5.12 ms, median **7.68 ms**,
  p90 **10.31 ms**, max **16.84 ms**; only **1 frame > 16.6 ms** (16.84 ms), 0 > 33 ms.
- `IntendedVsync` spacing: median **16.62 ms** (≈60 Hz); swing-to-swing intervals inside swipes
  are 16.6–17.8 ms with only 15.0/15.4 ms occasional. Idle gaps between swipes 365–532 ms.
- Frames per swipe (vsync groups): **23, 31, 23, 34** (+ partial 9) — 160 ms swipe + ~180 ms
  settle ≈ 22–34 rendered frames.
- Perfetto (6 s trace, `sched freq power gfx input`; note `frame_timeline` category was rejected:
  `error: unknown tracing category "frame_timeline"`): 8 swipe windows, each 348–499 ms,
  ~22–31 app frames (~60–63 fps). CPU freq during active swipe windows: overall median
  533 MHz, p90 1785 MHz, max 3782 MHz (CPU7); per-core medians CPU0/1 460, CPU2–4 729,
  CPU5/6 652, CPU7 1152 MHz — no thermal throttling. InputJankEval logged `jank=0/1` for every
  InputConsumer including Zupp (`f07ca64`/pid 27811) and both system gesture monitors.

## 3. Gesture latency / 1:1 strip tracking / dead zone

`GestureView` slop is 12 dp = **31.5 px** (confirmed empirically); direction gate
|dx| > 1.2·|dy|. Compose `AppDrawer` handler empirically also activates between 30 and 45 px
(device touch slop 31.5 px).

Injected `motionevent` tests on the drawer→home boundary (strip offset measured from drawer
background edge in screenshots):
- DOWN x=300 → MOVE x=315 (Δ15 px): offset **0 px** (no movement).
- MOVE x=330 (Δ30 px): offset **0 px** (still below slop).
- MOVE x=345 (Δ45 px): tracking starts, anchor set at crossing; offset **15 px**
  (i.e. 45 px finger travel produced 15 px strip movement — 31.5 px pre-slop consumed, then 1:1).
- MOVE x=400 (Δ100 px): offset **55 px** (100 − 45; strictly 1:1 after anchor).
- UP at Δ100 px: velocity low → strip snapped back to drawer.
- Sparse single MOVE while holding: DOWN 900→MOVE 600 (Δ300) produced **0 px** movement because
  the first MOVE only sets the anchor; second MOVE to Δ600 moved strip exactly 300 px (1:1 after
  first MOVE). With real dense touch this just means the 31.5 px dead zone; with sparse events
  the first event after slop is completely swallowed.
- Screenshots mid-drag confirmed the strip follows the finger pixel-for-pixel after activation,
  no jump, no ghosting/wallpaper gap between adjacent slots (drawer is opaque InkSoft).
- No long-press/latency stall observed: p50 frame 6–7 ms, GPU 2 ms; end-to-end visual update
  ≈1 vsync (16.7 ms) at 60 Hz.

## 4. Logcat during swipes

No `Choreographer: Skipped N frames`, no OpenGL/Vulkan errors, no Zupp GC/ANR/FATAL logs
during swipe batches. The only errors seen were unrelated system noise (a `gle.android.gms`
GC from another process, and package-update kills of Zupp by the concurrent installer).
Zupp uses Skia (Vulkan) via ANGLE/PowerVR, GPU 2 ms.

## 5. Fresh launch vs after use; drawer vertical scroll

- **Vertical drawer scroll** (3 × `input swipe 540 1700 → 540 600`, 300 ms): **165 frames,
  0 janky (0.00%)**, p50 7 ms / p90 10 ms / p95 11 ms / p99 14 ms; framestats 120-frame ring:
  median 7.39 ms, p90 10.70 ms, max 15.64 ms, **0 frames > 16.6 ms**; only three 33.2 ms vsync
  gaps at swipe boundaries. Smooth.
- **Steady-state after use** (pid 31881, current 13:41 build, 348 frames): 2 janky (0.57%),
  1 missed vsync, p50 6 ms / p90 9 ms / p99 15 ms.
- **Fresh/restarted process** (after force-stop + 83 frames): 2 janky (2.41%), 1 missed vsync,
  p50 6 ms / p90 8 ms, **p99 93 ms** (one startup/large frame), slow UI thread 2, slow draw 1.
  Cold process start (`am_proc_start` 13:40:16.064 → resumed 13:40:16.119, `wm_activity_launch_time`
  **200 ms**, `TotalTime` 0 on warm re-delivery). Fresh launch has a higher jank tail than steady
  state, confined to the first ~100 ms; later swipes return to p99 ~15 ms.

## Bottom line for the 120 Hz question

Zupp **is rendering at 60 Hz**, not 120: system active display mode is 60 Hz with
`appRequestRenderRefreshRateRange (0.0 60.0)`, SurfaceFlinger Physical_Refresh_Rate=60,
RenderRate=60, and framestats vsync spacing 16.6 ms. Frame work is cheap (7–10 ms med, GPU 2 ms)
and smooth at 60 Hz (≤1 frame >16.6 ms per 7 swipes; 0/120 in drawer scroll), so the limiter is
display-mode/request policy, not render cost.
