---
title: "iOS-style Groups / folder edit mode shipped"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# Checkpoint 08 — iOS-style Groups / folder edit mode

## State
- Groups pane supports iOS-style edit mode: long-press card/background or `Edit` chip → jiggle,
  gray ×-circle remove controls, drag-reorder folders (persisted `app_group_order_v1`),
  hide built-in (`app_group_hidden_v1`, apps → `Other`), delete custom, `Reset folders`, `＋ Section`.
- Folder modal supports edit mode: long-press inside folder (or `Edit` chip) → jiggle + gray
  ×-circle remove per app (moves to `Other`), tap app → Move dialog, hold-drag reorders apps.
- Remove controls are iOS neutral gray circle with white × everywhere (no red, no minus).

## Files
- `app/src/main/kotlin/com/zupp/gestures/data/AppSectionRepository.kt`
- `app/src/main/kotlin/com/zupp/gestures/ui/home/AppLibraryPage.kt`
- `app/src/main/kotlin/com/zupp/gestures/ui/home/HomeScreen.kt`
- `app/src/main/kotlin/com/zupp/gestures/ui/app/AppRoot.kt`
- Findings: `findings/09-ios-folder-edit-mode.md`
- Research: `docs/contract-notes/25a`, `25b`, `25c`

## Verification
- `:app:assembleRelease :app:testDebugUnitTest :app:lintDebug` → BUILD SUCCESSFUL; lint 0 errors,
  17 warnings; unit tests green.
- Device (Pixel 10, Android 17): all flows exercised via adb — edit entry, jiggle, folder reorder,
  hide, reset, add/delete custom, in-folder long-press, app remove, persistence.

## Follow-ups / known limits
- 12-card cap: adding a custom folder can displace the last built-in folder (its apps fold into
  `Other` until Reset); intentional to keep the fixed 4×3 grid.
- No undo snackbar yet for hide/remove; Reset + reopen folder cover recovery.

## Follow-up
- `Other` folder removed (apps unclassified / hidden / removed from folders live only in the App Drawer).
- Edit-mode exits: prominent Done chips, Tap empty Groups background, Back (folder edit → folder close → Groups edit).
