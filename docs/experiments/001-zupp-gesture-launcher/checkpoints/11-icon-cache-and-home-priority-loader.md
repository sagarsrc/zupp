---
title: "L1+L2 icon caching, Home-priority loading & non-cancelling reloads (v1.0.31)"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28"
---

# Checkpoint 11 — Home logo icon cache & non-cancelling loader (v1.0.31, versionCode 32)

## Baseline vs fixed (Pixel 10 screenrecord PTS frame analysis)
- Baseline (v1.0.30): cold-start Home UI first frame → all 10 Home/dock logos mean **188 ms** (max 215 ms),
  grey `LetterFallback` phase mean **171 ms** (max 198 ms); non-canonical double-load run hit **1,331 ms**
  because `ON_RESUME` restarted `LaunchedEffect(appsReloadKey)` mid-decode. Dock showed "Pin apps" until loaded.
- Fixed (v1.0.31, 11 cold runs, warm L2 disk cache): **mean 0 ms, max 0 ms** Home→logo lag and **0 ms**
  `LetterFallback` — real logos render on the very first dimmed Home frame. No double-load cancellation run.
- Same-process memory across 3× Themed-icons ON/OFF mono cycles: stable (154.6 / 154.7 MB after initial
  one-time mono fill to ~155 MB — flat, no linear growth; L1 cap 400 entries, disk cap 600 files).

## Implementation
- **L1 shared cache** (`AppRepository` companion synchronized LRU, cap 400): `appKey -> CachedIcon(stamp, densityDpi, iconPx, label, AppInfo, monoChecked, hasMono)` — cache hits return identical `AppInfo`/`ImageBitmap` instances (`@Immutable` `AppInfo`), avoiding recomposition and GPU texture re-upload. Freshness stamp = `PackageInfo.lastUpdateTime` (one bulk `getInstalledPackages(0)` call) + `densityDpi` + `iconPx` (~147px @ 420dpi, was 96px).
- **L2 disk cache** (`cacheDir/app_icon_cache/`): WebP lossless `<sha256>_icon.webp` + optional `_mono.webp` + URL-encoded `index.txt` (`IconCacheIndex` pure-JVM codec/filter, corrupt-line tolerant). Validated against `lastUpdateTime`+density+iconPx before decode. Atomic temp+rename; async FIFO single-consumer persist queue on `Dispatchers.IO` (fixes replaceAll/single-pkg persist ordering race); orphan/mono cleanup.
- **Load flow**: cold start reads `loadCachedApps()` first (cached icons on screen immediately), then `loadApps(priorityPackages, includeMonochrome, onPriorityBatch)` decodes missing drawables on a 4-thread pool, priority Home/dock/folder packages first with `onPriorityBatch` emitted before the rest. Monochrome layer extracted only when `themedIcons` is on (preserving previously cached `hasMono` on themed-off runs).
- **Non-cancelling queue & incremental updates**: AppRoot consumes a single `Channel<ReloadRequest>(Channel.UNLIMITED)` via non-blocking `trySend` (safe from `BroadcastReceiver.onReceive`, FIFO order, no dropped package events) in one sequential collector. `ON_RESUME` reload check gated by `initialFullLoadDone`. Single-package REMOVED filters instantly; ADDED/REPLACED/CHANGED reloads only that package (`loadAppsForPackage` + `invalidatePackage`); unrelated `AppInfo` refs untouched. `dockApps` maps directly from current `apps` (no `appsLoaded` gate on display); `appsLoaded` still marks full pass for stock-dock seeding.
- Tests: **153/153** unit tests pass (`IconCacheIndexTest` 19 tests), `assembleRelease` + `lintDebug` clean.
