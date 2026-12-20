---
title: "ux recovery package shipped"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

```mermaid
graph TD
    A[User: app unusable, Zupp not in drawer] --> B[Explain root cause + how to revert]
    B --> C[10 DeepSeek UX audit subagents]
    C --> D[Rate limit: relaunch waves of 5, low thinking]
    D --> E[docs/ux-audit/01..10 + 00-master-synthesis]
    E --> F[Lead implements recovery/discoverability package]
    F --> G[Build green, 50 tests, lint 0 errors, installed on Pixel 10]
    G --> H[Live adb verification of every new flow]
    H --> I[DeepSeek 22-ux-verify read-only pass running]
```

## What
- Ran 10 DeepSeek-1214 UX audit subagents (one per lens) → `docs/ux-audit/01…10-*.md` and
  consolidated `00-master-synthesis.md` (P0–P3 issues with evidence + recommendations).
- Implemented the P0 / key-P1 recovery & discoverability package across AppRoot, HomeScreen,
  AppDrawer, ZuppSearch, SettingsScreen, GestureDetailScreen, OnboardingScreen, AppRepository,
  PermissionChecker and pickers.
- Verified the new flows live on the Pixel 10 via adb.

## Key Takeaways
- Root cause of the user's report: Zupp is the default HOME app; its own drawer filtered out
  Zupp (`AppRepository` ownPackage filter); the only Settings entry was a 24 dp muted gear.
- DeepSeek provider limit: 70000 output tokens/min and 400000 uncached input tokens/min → cap
  concurrent deepseek agents at ~3–5, use `thinkingOptionId: "low"`, keep outputs bounded.
- Compose lint `NonObservableLocale`: read locale via `LocalConfiguration.current.locales[0]`
  (no `Locale.getDefault()` fallback inside composable).
- Snackbar + liveRegion gives feedback for gesture results, unbound gestures (Assign),
  missing accessibility (Enable), failed launches, and bind confirmation with Undo.
- Keeping `AppDrawer` composed behind `ZuppSearch` preserves grid scroll; search dismiss returns
  to the drawer.

## Current State
- Repo `/Users/sagar/work/zupp`, uncommitted. Build green: `assembleDebug`, `testDebugUnitTest`
  (50/50), `lintDebug` (0 errors, 0 warnings, 1 hint). APK
  `app/build/outputs/apk/debug/app-debug.apk` installed on `66231VDCR000E3`.
- Device: Zupp = default HOME app, accessibility service enabled via adb; dock has Airbnb +
  Airtel; non-default bindings SWIPE_LEFT, HOME_PRESS, ICON_SWIPE_UP → Open Zupp Search.
- Docs: `docs/ux-audit/` (11 files), finding 03, this checkpoint. DeepSeek verifier agent
  22-ux-verify running (writes `docs/contract-notes/22-ux-verify.md`).

## Issues
- Remaining P1/P2 items listed at the end of finding 03 (home personalization, theme, practice
  preview confirmation, app picker recents, settings search, drag reorder, transitions, a11y
  font/RTL items, extra inputs in practice).
- No Gradle wrapper in repo (use cached 9.9.4 path).

## Decisions
- Lead implemented the interdependent fix package directly instead of delegating across
  subagents (shared signatures between AppRoot and every screen).
- Quick-entry chips in the drawer + synthetic search entries, plus un-filtering own package, so
  Zupp is findable both as an app and as a settings entry.
- When Zupp is already default, "Change home app" opens Android's Home-app settings; when not
  default it launches the RoleManager request.

## Inferred Priority
Continue with the remaining P1 UX items (practice safety, app picker recents, onboarding gesture
page, home personalization) then commit.

## Next
1. Read `docs/contract-notes/22-ux-verify.md` when the verifier finishes; fix anything flagged.
2. Optional: git commit; add Gradle wrapper.
3. Next build: `cd /Users/sagar/work/zupp && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 ANDROID_HOME=$HOME/Library/Android/sdk && ~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle :app:assembleDebug :app:testDebugUnitTest --console=plain`
