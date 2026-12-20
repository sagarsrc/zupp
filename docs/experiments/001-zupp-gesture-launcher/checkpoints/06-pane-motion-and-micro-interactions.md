---
title: "pane motion and micro interactions"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

```mermaid
graph TD
    A[Pane model shipped] --> B[User: scrolls not smooth; extreme-pane return feels difficult; add micro-interactions]
    B --> C[Root causes: instant swaps, cards consuming swipe-back, drawer drawn over live home]
    C --> D[Exclusive animated Home/Drawer slot in AppRoot]
    D --> E[HomeScreen AnimatedContent panes + animated dots + clock transition]
    E --> F[Groups swipe-left-anywhere, drawer velocity dismiss, tile pane drag]
    F --> G[Press-scale on tiles, drawer cells, recent tiles, search pill; haptics]
    G --> H[gfxinfo: 3.09% janky frames over drawer flings]
    H --> I[Verified live on Pixel 10]
```

## What
- Animated pane transitions (slide+fade 220ms) in HomeScreen; drawer slides in as an exclusive
  pane via AppRoot `AnimatedContent` (no HomeScreen overdraw while scrolling).
- Swipe back to Home from anywhere: Groups pane root drag (56dp), drawer root drag (64dp or
  velocity ≥700dp/s), and horizontal drag on any Workspace tile (40dp) → pane change.
- Micro-interactions: press-scale springs on Workspace tiles, dock icons, drawer cells, recent
  tiles, search pill; haptic on tile pane swipe; animated indicator dots; clock minute transition.

## Key Takeaways
- Sequential slice edits using stale string indices truncated AppRoot once → restored from HEAD
  and re-applied with index-free extraction. Be careful when mutating strings multiple times.
- Exclusive AnimatedContent rendering of Home vs Drawer keeps LazyVerticalGrid flings light:
  194 frames, 3.09% janky, 90th 15ms, 95th 17ms.
- Parent pointerInput on a Compose container can capture horizontal drags even when children are
  clickable (clickable cancels on drag); vertical drags pass to LazyGrid when the parent bails at
  slop. This is how swipe-back works from cards/cells.
- Folder swipe on pane tiles is vertical-only now; horizontal is reserved for pane navigation.

## Current State
- Repo `/Users/sagar/work/zupp`, branch `main`, remote `git@github.com:sagarsrc/zupp.git` (SSH key
  authenticates as sagarsrc). Last pushed commit was c03fc93; this round's changes pending commit.
- Build green: `assembleDebug`, `testDebugUnitTest` 50/50, `lintDebug` 0 errors / 12 warnings /
  5 hints. Device `66231VDCR000E3` runs the new build; Zupp default HOME.
- Docs: finding 07, this checkpoint.

## Issues / Next
- Minor: only 2 lint hints added (unused parameters e.g. Workspace onPageIndexChange, HomeState.hint).
- Widgets (AppWidgetHost, picker, bind, resize, pin) still the main missing CDD baseline feature.
- Optional polish: drag-follow pane transition while swiping on empty Home (currently the pane
  swaps on gesture completion with a slide animation), per-section icons, drawer pane swipe-back
  also on the alphabet rail strip.

## Next
1. `git add -A && git commit` then `git push` (SSH origin → sagarsrc).
2. Implement widgets per `docs/launcher-baseline/03-platform-api-implementation-map.md`.
