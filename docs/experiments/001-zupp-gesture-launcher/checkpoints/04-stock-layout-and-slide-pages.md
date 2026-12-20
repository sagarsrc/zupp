---
title: "stock layout and slide pages"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

```mermaid
graph TD
    A[Launcher baseline shipped] --> B[Inspect stock Pixel Launcher live: home, Agents folder, dock, drawer, Discover]
    B --> C[Restore Zupp as default launcher]
    C --> D[StockLayouts: stock dock + stock home layout + App Library categories]
    D --> E[Workspace 4x4 -> 4x5; stock layout & dock one-time migrations]
    E --> F[Slide axis: Today -1 | home slides | App Library n; SWIPE_LEFT/RIGHT when unbound]
    F --> G[TodayPage + AppLibraryPage + drawer suggested row]
    G --> H[Device testing: hide clock block on Today/Library; reset stale test bindings]
    H --> I[Verified live: stock home + dock, Agents folder, Library groups+sheet, Today, drawer row]
```

## What
- Inspected the stock Pixel Launcher on-device: home grouping (Spotify / Agents folder [Termius,
  Tailscale, Paseo, ChatGPT, Kimi] / WhatsApp / WA Business / Slack / Files / Health / Gmail /
  Gallery / Play Store), dock (Phone, Messages, Chrome, Camera), drawer (4-app Suggested row above
  divider, then A–Z), swipe-right = Google Discover.
- Implemented in Zupp: stock dock seeding, stock home layout (5-row grid), stock-style drawer
  Suggested row, multi-slide axis `Today (-1) ← home pages → App Library (n)` with swipe
  navigation when SWIPE_LEFT/RIGHT are unbound, Apple-style Today page, App Library category
  groups with group sheets. No Google News/Discover.

## Key Takeaways
- Stock layout resolved by package names + label fallbacks in `data/StockLayouts.kt`; missing apps
  are skipped silently.
- `WORKSPACE_ROWS` is now 5 (20 cells); old 16-cell saved pages normalise by padding.
- Compose hit-testing: slides can only be swiped from non-interactive areas (text/gaps); tiles/cards
  consume touches. Home chip on Today/Library always returns to page 0.
- Force-stopping the default HOME app makes Android relaunch it automatically — edit its prefs
  as part of a UI reset instead (we used Settings → Reset gestures to defaults).
- Today/Library pages must hide the shared clock block or the Today content clips.

## Current State
- Repo `/Users/sagar/work/zupp`, uncommitted. Build green: `assembleDebug`, `testDebugUnitTest`
  (50/50), `lintDebug` (0 errors, 8 warnings, 3 hints). APK installed on Pixel 10
  (`66231VDCR000E3`), Zupp is default HOME, accessibility + notification listener granted.
- Device bindings: defaults only (SWIPE_LEFT/RIGHT unbound → slide navigation).
- Workspace: stock layout applied (workspace_stock_layout_v1), dock stock seeded
  (dock_stock_seeded_v1): Phone, Messages, Chrome, Camera.
- Docs: finding 05, this checkpoint; baseline files `docs/launcher-baseline/00…05`.

## Issues
- When SWIPE_LEFT/RIGHT are bound to actions, Today/App Library have no top-level shortcut
  (reachable only from their own Home chip once there). Consider a Settings entry or dots.
- Suggested row only has 1 app so far (Amazon) because recents repo is young.
- App Library classification is keyword heuristics ("More" holds 70 apps).

## Inferred Priority
Widgets remain the biggest missing baseline feature (Android 17 CDD H-0-1 / 3.8.2).

## Next
- Build widgets (`AppWidgetHost` + picker + bind + resize/remove + pin) per
  `docs/launcher-baseline/03-platform-api-implementation-map.md`.
- Optionally: Today card for weather/calendar, App Library category tuning, Today/Library entry
  affordances when swipe gestures are bound.
