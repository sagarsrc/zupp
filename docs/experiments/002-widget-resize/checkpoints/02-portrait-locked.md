---
description: "portrait locked"
experiment: 002-widget-resize
created: "2026-12-29 12:00 UTC"
---

```mermaid
graph TD
    A[Landscape layout broken] --> B[MainActivity screenOrientation=portrait]
    B --> C[assembleRelease + lintDebug pass]
    C --> D[Device rotation lock verified]
```

## What
- Locked `MainActivity` to portrait via `android:screenOrientation="portrait"` in `AndroidManifest.xml`.

## Key Takeaways
- Verified on Pixel 10: forcing system rotation to landscape (`user_rotation=1`) keeps Zupp in
  portrait (`mLastOrientation=1`, portrait screenshot); rotation settings restored afterwards.

## Current State
- `gradle :app:assembleRelease :app:lintDebug` passes. Latest APK installed on device.
- Device is back on Home pane 1 in normal mode; Calendar month widget remains on pane 2.

## Next
- Commit when requested.
