---
title: "Pane motion and micro interactions"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# Pane motion, reachable swipe-back, smoother drawer scrolling, micro-interactions

## User feedback
- "scrolls do not feel smooth at all"
- "returning from extreme panes to central pane feels difficult"
- "think hard on micro interactions and add them where you absolutely can add a lot of value"

## Root causes found
1. Pane changes were instant swaps with no drag or slide feedback (wonky feel).
2. Groups pane: cards cover almost the whole screen and consume touches → swipe-left back to
   Home only worked from the header text. Drawer pane: swipe-right needed a long deliberate drag
   with no visual feedback.
3. App drawer was drawn as an overlay *above* the live HomeScreen (AndroidView GestureView
   underneath) → extra overdraw and interop during LazyVerticalGrid flings.

## What changed
### Motion & pane transitions
- `HomeScreen`: pane area wrapped in `AnimatedContent(targetState = pane)` — direction-aware
  horizontal slide (¼ width) + fade, 220ms tween. Clock time uses a subtle slide-up + fade
  `AnimatedContent` on minute change. Pane indicator dots animate width (spring) and colour.
- `AppRoot`: Home ↔ Drawer share one `AnimatedContent` slot; the drawer now slides in from the
  right as its **own pane** and the HomeScreen is no longer composed underneath it while the
  drawer is open (removes overdraw during drawer scrolling).

### Swipe-back from extreme panes (anywhere)
- **Groups pane**: root horizontal drag handler — swipe left starting on *any* card slides the
  pane with live offset (35% parallax) and returns to Home after 56dp; vertical drags still go to
  content.
- **App drawer**: root horizontal drag handler upgraded — live offset, dismiss at 64dp **or**
  fast fling (≥24dp and ≥700dp/s), translation 35% for visible feedback.
- **Home panes**: horizontal drags that start on any app/folder tile now also switch panes
  (`workspaceTileGestures` → `onPaneSwipe`, 40dp threshold, haptic); empty areas keep using the
  GestureView SWIPE_LEFT/RIGHT path. Vertical icon/folder swipes unchanged (folder swipe is now
  vertical-only so horizontal stays pane navigation).

### Micro-interactions added
- Press-scale (spring 0.90) on Workspace app/folder tiles, dock tiles (`iconSwipeTarget`), drawer
  app cells, drawer recent tiles, search pill (0.97, matching GlassCard cards).
- Haptic tick on tile-driven pane changes (empty-space gesture swipes already haptic via GestureView).
- Animated pane indicator dots + clock minute transition (see above).

### Scroll smoothness measurement
After making the drawer an exclusive pane: `dumpsys gfxinfo` over 3 drawer flings →
194 frames rendered, 6 janky (3.09%), 50th pct 8ms, 90th 15ms, 95th 17ms.

## Verified live (Pixel 10, Android 17)
- Home → swipe right → Groups (animated). Groups → **swipe left starting on a card** → Home.
- Home → swipe left → drawer (slides in from right); 3 scroll flings → 3.09% janky frames.
- Drawer → short fast fling right (400px / 70ms) → Home via velocity dismiss.
- Swipe up on home → drawer pane; Back → Home; long-press empty home → Home screen sheet
  (Add a pane / Wallpaper & style / Zupp settings / Change home app).
- Build green, 50/50 tests, lint 0 errors / 12 warnings / 5 hints; installed on device.

## Follow-up: single-slide fix (user: "extreme panes to central pane double slides")
- Transitions changed from two-layer cross-slide (incoming + outgoing moving opposite + fades) to a
  **single incoming pane sliding full-width over the stationary previous pane**
  (`slideInHorizontally` + `ExitTransition.KeepUntilTransitionsFinished`) in both HomeScreen's
  pane `AnimatedContent` and AppRoot's Home/Drawer `AnimatedContent`.
- Extreme-pane dismissal (Groups swipe-left, Drawer swipe-right) now fires **on finger release**
  after a 24dp horizontal threshold (no mid-gesture trigger, no live translation that revealed an
  empty background, no snap-back).
- Verified live: Groups→Home (swipe-left on a card) and Drawer→Home (swipe-right) each play one
  clean slide; small 30px drag does not dismiss; drawer vertical scroll still works.

## Files touched
`ui/home/HomeScreen.kt` (AnimatedContent panes, animated dots, clock transition),
`ui/home/Workspace.kt` (onPaneSwipe, press-scale, folder-swipe vertical-only),
`ui/home/IconGesture.kt` (press-scale + `remember` import), `ui/home/AppLibraryPage.kt`
(swipe-left-to-home with live offset), `ui/drawer/AppDrawer.kt` (velocity dismiss, press scales,
0.35 translate), `ui/app/AppRoot.kt` (Home/Drawer AnimatedContent slot, exclusive drawer pane,
onPaneSwipe wiring), docs (`README` unchanged).
