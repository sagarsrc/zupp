---
title: "Isolate overlay backdrops"
experiment: 001-zupp-gesture-launcher
created: "2026-12-27 21:01 UTC"
---

```mermaid
graph TD
    A[Overlay opened over live Home] --> B[Separate backdrop from Home UI]
    B --> C[Unit tests and lint passed]
    C --> D[Verify both overlays on Pixel 10]
```

## What
Spotlight and the App Drawer now render over a blank backdrop without workspace UI.

## Key Takeaways
Opacity was not the bug; the overlay was composited over live Home controls.

## Current State
Experiment 001. Changes in `ui/app/AppRoot.kt` and `ui/home/HomeScreen.kt` under the app's Kotlin source tree. Finding: `findings/10-overlay-backdrop-isolation.md`. Release v1.0.34 (version code 35): `:app:assembleRelease :app:testDebugUnitTest :app:lintDebug` passed (170 tests). The release APK was installed on Pixel 10; its exported preferences are in `configs/latest.json` and `configs/archive/zupp-1.0.34.json`.

## Issues
The Mac could discover Wireless debugging locally but could not reach the LAN endpoint. The advertised adb port was reachable via the Pixel 10's Tailscale address; `adb install -r` succeeded. Screenshots confirmed clean Spotlight and drawer backdrops and Home restoration.

## Decisions
Preserve wallpaper, wallpaper dimming, and overlay opacity. Remove the workspace from composition rather than masking it with a heavier scrim. Restore Home after the drawer finishes exiting.

## Inferred Priority
Verify that no Home UI flashes behind either overlay.

## Next
If broader QA is needed, rerun `~/Library/Android/sdk/platform-tools/adb devices`, then check minimum opacity, wallpaper disabled, and interrupted drawer animations. The quick check used the user's existing wallpaper and opacity settings.
