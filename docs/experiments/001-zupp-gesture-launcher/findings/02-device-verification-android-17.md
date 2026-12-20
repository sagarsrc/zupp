---
title: "Device verification Android 17"
experiment: 001-zupp-gesture-launcher
---

# Device verification — Pixel 10, Android 17 (API 37)

Device: `66231VDCR000E3` (Pixel 10, Google, Android 17 / SDK 37, 1080×2424 @ 420dpi).
Installed: `app/build/outputs/apk/debug/app-debug.apk` (66,279,956 bytes) via `adb install -r`.

## Verified live (adb input + uiautomator dumps + screenshots)

| Flow | Result |
|---|---|
| First-run onboarding: Welcome → Default launcher → Accessibility → Ready | ✅ all 4 pages render, skip paths work |
| "Set Zupp as default launcher" → system role prompt → Zupp selected | ✅ role prompt shown, `cmd role get-role-holders android.app.role.HOME` = `com.zupp.gestures` |
| Accessibility service bound (`enabled_accessibility_services` set via adb) | ✅ `dumpsys accessibility` shows "Bound services: Zupp gesture actions" |
| Swipe up on home → default `OPEN_APP_DRAWER` | ✅ 124 apps, icons, A–Z sections, letter rail |
| Swipe down on home → default `EXPAND_NOTIFICATIONS` | ✅ accessibility global action → `NotificationShade` focused |
| Swipe left on home after binding to `OPEN_ZUPP_SEARCH` | ✅ search overlay opens with autofocus, keyboard, Quick launch |
| Search query "chr" | ✅ Chrome + Home results with accent match highlight |
| Settings screen | ✅ 17 rows grouped, setup status pills, bound action labels |
| Gesture detail → choose "Open Zupp Search" → back | ✅ binding persisted (`SWIPE_LEFT` in prefs) |
| Home press on pristine home after binding `HOME_PRESS → OPEN_ZUPP_SEARCH` | ✅ search opens |
| Home press from drawer | ✅ returns home (closes overlay) |
| Home press from Zupp Settings | ✅ returns home |
| Return from another app via Home | ✅ does NOT fire HOME_PRESS (no false trigger) |
| Dock editor: Edit → select Airbnb + Airtel → Done | ✅ `2 / 4`, dock renders Apps folder + 2 apps + 2 dashed slots |
| Bind `ICON_SWIPE_UP → OPEN_ZUPP_SEARCH`, swipe up on Airbnb icon | ✅ search opens |
| Gesture practice pad: swipe up | ✅ "Swipe up · Open app drawer" + Run action, recent log |
| Back on home root | ✅ consumed, no finish/flash |

## Key technical findings

- **Android 17 Home-press delivery**: pressing Home while Zupp is already the foreground
  home delivers `onNewIntent(ACTION_MAIN + CATEGORY_HOME)` while resumed (intent flags
  `0x10800100`); returning from another app stops Zupp first (flags include
  `FLAG_ACTIVITY_BROUGHT_TO_FRONT`, `0x10C00100`). `MainActivity` tracks `wasStopped`
  (set in `onStop`, cleared in `onResume`) and only fires `HOME_PRESS` when false — robust
  regardless of whether the system delivers `onNewIntent` before or after `onStart`.
  Verified live: press Home on pristine home → bound search opens; return from Settings →
  no false trigger; press Home in drawer → returns home.
- **RoleManager HOME prompt**: requires `startActivityForResult` from an Activity with no
  `NEW_TASK` flag. `PermissionChecker.requestDefaultLauncher` unwraps the Activity and uses
  `startActivityForResult`; falls back to `ACTION_HOME_SETTINGS` only when no Activity.
- **Search Back**: with the IME open, first Back closes the keyboard (system default), second
  Back dismisses the overlay via `BackHandler`.
- **Dock editor** app list loads asynchronously and updates (immutable apps snapshot fix).

## Not verified on device (needs human fingers or risky on a personal phone)
- Multi-touch gestures (pinch in/out, rotations, two-finger swipes) and double-tap/double-tap+swipe:
  covered by 36 JVM tests in `GestureEngineTest`; `adb shell input` cannot synthesize multi-touch
  or sub-300 ms double taps reliably.
- Lock screen action (would lock the device).
- Launch app shortcut action (needs an app exposing shortcuts + launcher role — role was set).

## Final state
- Tests: 50/50 pass (GestureEngineTest 36, ActionCodecTest 6, DefaultBindingsTest 2, ModelContractTest 6).
- Lint: 0 errors, 1 warning (pinned newer-version notice), 1 hint.
- Zupp is currently the default launcher on the test device; accessibility service is enabled by adb.
