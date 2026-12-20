---
title: "Research and architecture"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20 05:07 UTC"
---

# Zupp — Android 17 Gesture Launcher

## Goal
An Android app whose only job is home-screen gestures, matching Nova Launcher Prime's
gesture surface (13 home-screen gestures + icon/folder/home-button inputs) with
assignable actions. Targets Android 17 (API 37).

## Architecture decision
Zupp registers as a HOME launcher so it receives raw touch input on the home screen
(no root, no overlay permission needed for the 13 home gestures). A pure-Kotlin
`GestureEngine` consumes timestamped pointer samples and emits `GestureId`s. A
`GestureView` translates `MotionEvent`s into samples. The resolved `ActionSpec` is
executed by `ActionExecutor`: direct intents for app/shortcut/Zupp actions, and an
`AccessibilityService` (`performGlobalAction`) for notifications, quick settings,
recents, assistant and lock screen.

```
MotionEvent -> GestureView -> GestureEngine (pure) -> HomeViewModel/Bindings
   -> ActionExecutor -> AppActions | SystemActions | ZuppActions
                               \-> ZuppAccessibilityService (global actions)
```

## Modules (single :app Gradle module, packages)
- `core.gesture` — GestureId, sample model, GestureEngine, GestureView
- `core.model` — ActionType, ActionSpec, GestureBinding, defaults
- `data` — SettingsRepository, AppRepository, ShortcutRepository
- `actions` — ActionExecutor, AppActions, SystemActions, ZuppActions, PermissionChecker
- `service` — ZuppAccessibilityService
- `ui.home` — home screen, dock, icon/folder swipe gestures
- `ui.drawer`, `ui.search` — app drawer, Zupp Search
- `ui.settings` — settings screen, gesture detail, app/shortcut pickers
- `ui.onboarding`, `ui.theme`, `ui.testpad` — role/permissions, design system, gesture practice pad
- `app/src/test` — JVM unit tests for engine and action mapping

## Gesture catalogue (13)
Single-finger: swipe up, swipe down, swipe left, swipe right, double tap,
double tap + swipe up, double tap + swipe down.
Two-finger: two-finger swipe up, two-finger swipe down, pinch in, pinch out,
clockwise rotation, counterclockwise rotation.

Extra inputs: swipe up/down on icon, swipe on folder icon, home button press while home.

## Actions
Launch app, launch app shortcut, open app drawer, expand notifications, expand quick
settings, lock screen, open recents, open Zupp settings, open Zupp Search, toggle dock,
open assistant.

## Swarm execution
Lead scaffolds build + contracts and validates a green `assembleDebug`. Then 20 Paseo
subagents each own distinct files across engine, actions, data, service, and UI layers.
Lead integrates, builds, fixes, installs on the connected phone, and verifies.

## Build
- JDK 21 (`/opt/homebrew/opt/openjdk@21`)
- Android SDK at `~/Library/Android/sdk`, platform android-37.0, build-tools 37.0.0
- Gradle 9.9.4, AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00, Material3 1.5.0
