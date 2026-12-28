---
title: "Drawer hold-and-drag to Home, plus a button diet"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28 08:10 UTC"
---

Reported bug: holding an app and bringing it to Home did nothing. Root cause was two-fold: the
drawer cell used `combinedClickable` (long-press only opened the context sheet, no drag), and the
drawer-level background long-press stole holds into an edit mode. Fixes:

- **Hold + drag from App Drawer to Home**: cells now use a custom gesture (tap opens, stationary
  hold opens the app options sheet, hold + move starts a drag). The drawer sheet fades out while
  Home is revealed underneath; a floating app preview follows the finger and the target Home cell
  is highlighted. Releasing calls `WorkspaceRepository.addAppToHomeCell`, which lands the app in
  the exact dropped cell (or nearest free cell on that page, then any free cell/new page). The
  launcher switches to the page it landed on and confirms via snackbar.
- **Simpler chrome (mobile-ux / mobile-ui review)**: removed the persistent Home `Edit` chip and
  the `Hide labels` chip from the edit bar; single-page Home shows no pane indicator, and
  multi-page dots lose the capsule unless a wallpaper is behind them. Removed the Groups `Edit`
  chip (long-press background/card enters edit mode as before; edit chips only appear *in* edit
  mode). Removed the drawer settings gear (settings stays on Home/Groups) and removed the drawer
  edit mode entirely (uninstall already lives in the long-press app sheet).
- Installed `mobile-ux`, `mobile-ui` (emland89/mobile-design-skills) and the
  `android-ui-*` design bundle (Sergio-CVM00/android-design-skills) and applied their guidance:
  fewer persistent controls, standard long-press/drag conventions, 48dp targets, quiet chrome.
- Tests: added repository placement tests for exact cell, occupied-cell nearest-free fallback and
  duplicate rejection. Verified release build on Pixel 10: dragging Audible from the drawer to Home
  placed it on the Home pane and confirmed with `Audible added to Home`; Home was restored to the
  original 6-app layout afterwards.

Follow-up from device feedback: removed success snackbars for Home edits ("X removed from Home screen",
"X added to Home", "X moved to Home") and folder-add success — the visible layout change is the
confirmation. Error/no-op feedback (e.g. "already in folder", missing permissions) stays.
