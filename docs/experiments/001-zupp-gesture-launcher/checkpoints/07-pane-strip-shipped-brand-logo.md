---
title: "pane strip shipped brand logo"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

```mermaid
graph TD
    A[User: residuals, wallpaper flashes, slow swipes, extreme-pane return hard] --> B[Contract 23-pane-strip]
    B --> C[4 DeepSeek subagents: inspector + HomeScreen + Workspace/Groups + Drawer]
    C --> D[Lead: GestureView paging callbacks + AppRoot drawerContent slot]
    D --> E[Build trap: requiredWidth centres overflow -> wrapContentWidth unbounded fix]
    E --> F[Velocity noise at lift -> smoothed + average velocity with direction guard]
    F --> G[pane remember not saveable -> cold start always Home]
    G --> H[Live verify: drawer<->home, home<->groups, card/grid-cell drags work]
    H --> I[Installed Kotlin + Android skills locally]
    I --> J[Brand logo SVG -> vector drawables, adaptive icon, home/settings/onboarding]
    J --> K[Build green 50/50 tests lint 0 errors; commit & push]
```

## What
- Replaced slide/AnimatedContent pane transitions with a single 1:1 horizontal strip:
  Groups · Home · extra panes · App Drawer (embedded slot in HomeScreen). No gaps → no wallpaper
  flash; no overlapping panes → no residuals; flick snapping (smoothed+average velocity) + 180ms
  settle → responsive swipe; drag back-to-home works starting on cards, grid cells, tiles or empty space.
- Installed skills into `~/.agents/skills/`: `kotlin-tooling-agp9-migration` (Kotlin AI skills) +
  Android skills `adaptive`, `jetpack-compose-performance`, `edge-to-edge`, `r8-analyzer`,
  `anr-audit-and-fix`, `testing-setup`.
- Brand logo from `~/Downloads/zupp-logo-final.svg` applied everywhere: launcher adaptive icon
  (background #9DC59C, blobs foreground, monochrome layer), Home top-left mark (32dp, opens
  Settings), Settings hero (48dp), Onboarding welcome (140dp).
- Pane state is non-saveable so Zupp always opens on Home.

## Key Takeaways
- `Modifier.requiredWidth` centers overflow → never use it to build a wider-than-screen Row
  without an `wrapContentWidth(unbounded = true, align = Alignment.Start)` wrapper.
- Compose drag callbacks must report total dx from DOWN (not deltas); velocity should be smoothed
  and direction-checked in the host, never trusted from the last frame.
- Stale APK/process after `install -r`: force-stop before AND after install, then `am start`.
- All panes live in the accessibility tree (offscreen included) once they are strip siblings —
  verify visible state with screenshots, not uiautomator text.

## Current State
- Repo `/Users/sagar/work/zupp`, `main`, remote `git@github.com:sagarsrc/zupp.git` (SSH = sagarsrc).
  Round's changes pending commit/push.
- Build green: `assembleDebug`, `testDebugUnitTest` 50/50, `lintDebug` 0 errors / 12 warnings / 9 hints.
- Device 66231VDCR000E3 runs new build; Zupp is default HOME; workspace 1 empty home pane, stock
  dock, section Favourites holds ChatGPT; bindings reset to defaults.
- Docs: finding 08, this checkpoint; contract 23 + inspection report.

## Issues
- Settings showed "Accessibility actions: Needs setup" after reinstall — re-grant accessibility
  (`abd settings put secure enabled_accessibility_services ...`) if system actions are needed.
- Done after this checkpoint: graphicsLayer strip translation (0% janky pane swipes on release),
  2.9 MB R8 release APK installed (signed with debug key), UI simplified (gear icon only, drawer
  pane simplified, Groups header trimmed), logo only in icon/brand slots.
- Widgets remain the main missing CDD baseline feature.

## Next
1. `git add -A && git commit && git push` (SSH origin).
2. Next feature round: widgets (AppWidgetHost + picker + bind + resize + remove + pin).
