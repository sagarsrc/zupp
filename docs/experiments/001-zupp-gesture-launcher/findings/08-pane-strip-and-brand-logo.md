---
title: "Pane strip and brand logo"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# Unified pane strip (definitive pane fix), installed Kotlin/Android skills, new brand logo

## User feedback that triggered this round
- "seeing residuals of panes while swiping" · "seeing my default wallpaper at times while sliding"
- "too slow a swipe" · "returning from extreme panes to central pane feels difficult"
- "inspect this using subagents and fix it for good"
- "use Kotlin skills … install these skills which matter locally"
- "use this as brand image: ~/Downloads/zupp-logo-final.svg — use this logo everywhere"

## Subagent swarm (DeepSeek-1214, max 5 concurrent)
- `pane-inspector` (read-only): diagnosed residuals (outgoing pane removed + unclipped slide over
  translucent wallpaper scrim), wallpaper flashes (gaps between panes), slow swipes (thresholds:
  swipe 56dp → UP → 220/240ms slide; workspace tile jump at 40dp; Groups/Drawer 24dp on UP only).
  Report: `docs/contract-notes/23-pane-inspect.md`. Also flagged `requiredWidth` clamping risk,
  LaunchedEffect keying, total-vs-delta dx, velocity window.
- `strip-homescreen`: `ui/home/HomeScreen.kt` — BoxWithConstraints strip, drag controller, slots.
- `strip-workspace-groups`: `ui/home/Workspace.kt` + `ui/home/AppLibraryPage.kt` — replace discrete
  pane triggers with live total-dx drag callbacks.
- `strip-drawer`: `ui/drawer/AppDrawer.kt` — converted from full-screen overlay to embedded strip
  slot (opaque InkSoft panel, no ZuppBackground/handle/safe insets/swipe-dismiss; header + chips
  + recents + A–Z grid + rail kept; horizontal drag forwarded as total dx).
- Lead: `GestureView.kt` paging callbacks (`pagingEnabled`, `onPaneDrag`, `onPaneDragEnd`; swallows
  SWIPE_LEFT/RIGHT when paging; synthesizes end on cancel/pointer-down), `AppRoot.kt` wiring
  (`drawerContent` slot lambda, `pagingEnabled`, pane state as `remember` so a cold start always
  opens Home), contract `docs/contract-notes/23-pane-strip-contract.md`.

## Architecture shipped
**One horizontal strip**: `[Groups] [Home] [extra panes…] [App Drawer]` laid out side by side inside
HomeScreen, translated 1:1 with the finger (offsetPx), fixed top bar and dock around it, shared
`ZuppBackground(wallpaper=true)` behind → no gaps → no wallpaper flash, no overlapping panes → no
ghosts/residuals. Drag sources all stream total dx: GestureView (empty home), Workspace tiles,
AppLibraryPage root (cards included), AppDrawer root (grid included). Release decides target:
fast flick (≥900 px/s in drag direction, smoothed + average fallback) moves one pane, else nearest
pane by >50% distance; 180ms FastOutSlowInEasing settle; edge rubber-band 0.25×. PaneIndicator
fixed 40dp row (only interior panes, chips hidden while dragging).

### Real bugs found & fixed during bring-up
1. `Modifier.requiredWidth` **centres** overflow inside the parent → the strip was pre-shifted by
   −1×width, showing the Drawer at Home's offset. Fix: `wrapContentWidth(unbounded = true, align =
   Start)` wrapper + plain `width(strip)` Row.
2. Child velocity from the last frame reverses at finger lift → flick decided wrong direction
   (swipe-back stayed on Drawer). Fix: HomeScreen computes smoothed velocity and average velocity
   over the drag; only trusts velocity agreeing with the total dx; flick thresholds use it.
3. `pane` was `rememberSaveable` → process/task restore reopened on the Drawer pane. Now
   `remember { mutableStateOf(1) }` (launcher always starts Home).
4. Stale-process trap: `am start` can hit an old process after `install -r`; always force-stop
   before & after install when verifying UI.

### Verified live on Pixel 10 (Android 17)
Home (clock/date only, indicator pill, dock) → swipe left → drawer (embedded below top bar, above
dock; indicator hidden) → swipe right **from a grid cell** → Home; Home → swipe right → Groups →
swipe left **on a card** → Home; small slow drag stays; strip container verified via logs
(pane=1 pages=1 paneCount=3 width=1080 offset=-1080).

## Installed skills (locally, `~/.agents/skills/`)
- Kotlin AI skills (github.com/Kotlin/kotlin-agent-skills): `kotlin-tooling-agp9-migration`
- Android skills (github.com/android/skills): `adaptive`, `jetpack-compose-performance`,
  `edge-to-edge`, `r8-analyzer`, `anr-audit-and-fix`, `testing-setup`
(Kotlin docs MCP: https://mcp.kotlinlang.org/mcp — not wired into pi.)

## Brand logo (from `/Users/sagar/Downloads/zupp-logo-final.svg`, "Zupp — Flow")
- `res/drawable/ic_zupp_logo.xml` — full 310-viewport vector (green #9DC59C rounded tile, cream
  #FEF2E2 + teal #0B6B69 flow blobs).
- Launcher icon: `ic_launcher_background` → #9DC59C; `ic_launcher_foreground.xml` = blobs only in a
  group (pivot 156.5,161 · scale 0.60 · translate −1.5,−6) inside the adaptive safe zone;
  `ic_launcher_monochrome.xml` (white blobs) wired in both adaptive-icon XMLs.
- In-app: Home top-left wordmark (replaces "ZUPP" text + accent dot, 32dp, still opens Settings);
  Settings hero (48dp, replaces Gesture icon badge); Onboarding welcome (140dp, replaces the old
  SwipeIllustration + giant "Zupp" text).
- Verified: home screenshot, settings hero screenshot; build green, 50/50 tests, lint 0 errors /
  12 warnings / 9 hints.

## Files touched
`ui/home/HomeScreen.kt`, `ui/home/Workspace.kt`, `ui/home/AppLibraryPage.kt`, `ui/drawer/AppDrawer.kt`,
`ui/app/AppRoot.kt`, `core/gesture/GestureView.kt`, `ui/onboarding/OnboardingScreen.kt`,
`ui/settings/SettingsScreen.kt`, `res/drawable/ic_zupp_logo.xml`, `ic_launcher_foreground.xml`,
`ic_launcher_monochrome.xml`, `res/values/ic_launcher_background.xml`, `res/mipmap-anydpi/*`,
`docs/contract-notes/23-pane-*`, docs.

## Perf + UI simplification follow-ups
- Strip translation moved from layout `offset` (full relayout of 3 panes per drag frame) to
  draw-phase `graphicsLayer { translationX = offsetPx }`.
- Release build configured with debug-keystore signing + R8/minify (2.9 MB APK) — per the
  installed jetpack-compose-performance skill, debug builds must not be used to judge smoothness.
  Measured on release APK: 6 pane swipes → 153 frames, **0 janky (0%)**, p50 7ms / p90 9ms /
  p95 11ms; 3 drawer flings → 140 frames, **1 janky (0.71%)**, p50 7ms / p90 11ms / p95 12ms.
- UI simplified per user: single shared top bar with a **gear icon only** (no "Settings" pill
  text, no in-app logo tile on Home); App Drawer pane reduced to search pill → suggested row →
  A–Z grid + rail (removed quick chips, app count, close X); Groups header lost Home chip and
  swipe hint (rows: title + counts + Edit sections). Brand logo remains as launcher adaptive
  icon (+ monochrome), Settings hero badge (48dp, same slot as before), onboarding welcome
  (84dp, smaller than the illustration + title it replaced).
- Rounded up process: `am force-stop` → `install -r` → `am force-stop` → `am start`.

## Top-bar blank space removed (final pass)
- Deleted the reserved top-bar Row. The gear is now a floating 44dp icon at the top-right over
  the strip (inside safeDrawingPadding), so every pane uses the full height from the top:
  Home shows clock/date from the very top, Groups shows its title at the top, and the Drawer's
  search pill sits on the same row with end padding (72dp) leaving room for the gear.
- Verified on release APK: home screenshot (clock top-left, gear top-right, no empty bar),
  drawer screenshot (search pill + gear on one row, recents + A–Z from top, dock at bottom).
- Brace slip when deleting the bar briefly nested the gear overlay inside the Column (dock moved
  to the top) — fixed by closing the Column before the gear overlay; compile + screenshots pass.

## Still open
Widgets (AppWidgetHost/picker/bind/resize/pin), icon packs, work profile, backup UI, transitions
elsewhere, and re-enabling accessibility service on device after reinstall if needed.
