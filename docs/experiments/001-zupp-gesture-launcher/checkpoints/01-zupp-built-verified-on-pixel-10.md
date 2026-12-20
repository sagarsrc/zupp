---
title: "zupp built verified on pixel 10"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

```mermaid
graph TD
    A[Empty repo] --> B[Lead scaffold: Android 17 build + contracts + theme]
    B --> C[Paseo swarm: 18 roles launched]
    C --> D[Claude provider OAuth down: 11 roles respawned on Codex]
    D --> E[DeepSeek 1214 takes over remaining UI + all audits per user request]
    E --> F[49 tests pass + APK assembled]
    F --> G[Audits 20a-20d + QA fixer 19]
    G --> H[Lead applies fixes: role prompt, Home press, back stack, engine 3-finger, apps snapshot, pickers, drawer scroll]
    H --> I[50 tests pass, lint 0 errors, installed on Pixel 10 Android 17]
    I --> J[Live adb verification: onboarding, role prompt, accessibility, gestures, icon swipe, practice pad]
    J --> K[21-final-verify deepseek read-only pass running]
```

## What
- Built **Zupp**, an Android 17 (API 37.2) home-screen launcher that is purely about gestures:
  13 Nova-Prime home gestures + 4 extra inputs (icon swipe up/down, folder swipe, Home button),
  bindable to 11 actions. Kotlin + Jetpack Compose (Material3 1.5, BOM 2026.12.00).
- Architecture: `GestureView` (MotionEvent→`TouchSample`) → `GestureEngine` (pure state machine,
  JVM-tested) → `HomeScreen`/`AppRoot` → `ActionExecutor` → `AppActions`/`SystemActions`/`ZuppActions`;
  system actions via `ZuppAccessibilityService.performGlobalAction`.
- Screens: home (clock + dock + GestureView), app drawer, Zupp Search, settings (17 rows),
  gesture detail + action/app/shortcut/dock pickers, 4-page onboarding, gesture practice pad.
- Documentation: `README.md`, `docs/CONTRACT.md`, audit notes in `docs/contract-notes/`,
  experiment docs under `docs/experiments/001-zupp-gesture-launcher/`.

## Key Takeaways
- Android 17 = API 37; Compose 1.13.1 needs `compileSdk = 37` + `compileSdkMinor = 2` (AGP 9.5.3).
- Paseo `claude/*` provider was unusable (expired OAuth). `codex/gpt-6.3-astra` worked but the
  user redirected the swarm to **DeepSeek 1214** (`pi/morph/morph-dsv41flash-1214`); remaining
  UI agents, QA fixer, 4 audits + README sync + final verifier ran on DeepSeek.
- `RoleManager.createRequestRoleIntent(ROLE_HOME)` must be launched with
  `startActivityForResult` from an Activity (no `NEW_TASK`); otherwise the prompt is silently
  dropped on Android 17. Verified the prompt on device.
- Home-press detection: HOME `onNewIntent` arrives while resumed when pressing Home on home, and
  between `onStart` and `onResume` when returning from another app. `MainActivity.wasStopped` (onStop→onResume) disambiguates; verified all three cases live.
- GestureEngine: track two-finger pairs by pointer id, not list index (3-finger lift bug).
- 50 JVM tests pass; lint 0 errors / 0 warnings / 1 hint; debug APK builds and installs; broad live adb
  verification on a Pixel 10 (see finding 02).

## Current State
- Repo `/Users/sagar/work/zupp` (git repo, uncommitted changes on top of `4cb3737 Initial commit`).
- Build: `JAVA_HOME=/opt/homebrew/opt/openjdk@21 ANDROID_HOME=$HOME/Library/Android/sdk`
  + Gradle 9.9.4 at `~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle`.
- APK: `app/build/outputs/apk/debug/app-debug.apk` (~66 MB debug).
- Device `66231VDCR000E3` (Pixel 10, Android 17): Zupp installed, set as default launcher, and
  accessibility service enabled via adb for testing. Bound non-default: `SWIPE_LEFT → OPEN_ZUPP_SEARCH`,
  `HOME_PRESS → OPEN_ZUPP_SEARCH`, `ICON_SWIPE_UP → OPEN_ZUPP_SEARCH`; dock has Airbnb + Airtel.
- Active experiment: 001. Audit notes: `docs/contract-notes/` (03,04,05, 20a,20b,20c,20d, 21 pending).

## Issues
- No Gradle wrapper scripts in repo (`gradlew` missing) — use the absolute Gradle binary above or
  run `gradle wrapper` to add them.
- Multi-touch gestures (pinch/rotate/two-finger) and double-tap timing were not exercised by adb
  input; they rely on the 36 unit tests.
- Remaining audit LOW items intentionally not all addressed: alphabet rail touch-target size,
  DockEditorSheet checkbox semantics, SettingsRepository main-thread `commit()`, ActionCodec blank
  field normalization, HOME+LAUNCHER combined intent-filter (self is filtered from drawer already).

## Decisions
- Single Gradle module `:app`, package `com.zupp.gestures`; no extra libraries (no Hilt/Room/DataStore/Navigation).
- Auth as HOME launcher rather than overlay/accessibility-only: gets raw home-screen touches without
  extra permissions; accessibility is optional and only for system actions.
- App drawer icon swipes removed (tap-only cells) so grid scrolling no longer conflicts; home dock
  icons keep swipe up/down via `Modifier.iconSwipeTarget`.
- Home press inside onboarding page is ignored; from any other Zupp screen/overlay it returns home.

## Inferred Priority
Ship-ready for personal use on the Pixel 10; next is polishing remaining LOW audit items and
adding a Gradle wrapper + git commit.

## Next
1. Check the result of the DeepSeek verifier agent `21-final-verify` (notes at
   `docs/contract-notes/21-final-verify.md`); fix anything it flags.
2. Optional: add Gradle wrapper (`gradle wrapper --gradle-version 9.9.4`), commit changes.
3. Optional device tests: enable "Gesture practice" for pinch/rotate with real fingers; test
   lock screen and app shortcut actions.
4. First command next: `cd /Users/sagar/work/zupp && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 ANDROID_HOME=$HOME/Library/Android/sdk && ~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle :app:assembleDebug :app:testDebugUnitTest --console=plain`
