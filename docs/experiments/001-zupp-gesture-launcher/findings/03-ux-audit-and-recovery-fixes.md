---
title: "UX audit and recovery fixes"
experiment: 001-zupp-gesture-launcher
---

# UX audit (10 DeepSeek subagents) and recovery fixes

## Trigger
User: *"this app is unusable — I don't see Zupp anywhere in the app drawer, how do I change this?"*
After Zupp was set as the default HOME app, the stock drawer was gone and Zupp's own drawer
filtered Zupp out; the only settings entry was a tiny muted gear top-right; there was no
in-app way to switch back to another launcher.

## Audit
10 DeepSeek-1214 subagents, one per lens, wrote `docs/ux-audit/01…10-*.md`; synthesis in
`docs/ux-audit/00-master-synthesis.md`. Rate limits hit when >5 ran at once (relaunched in
waves of 5 with `thinkingOptionId: low`).

P0 findings:
1. Zupp absent from own drawer/search/pickers; settings only via gear.
2. No in-app exit/recovery (change home app, Android settings, app info); onboarding never tells how to revert.
3. "Skip for now" completes onboarding without HOME role → Zupp seemingly vanishes; no home setup banner.
4. Silent gesture failure — `ActionExecutor` result discarded; accessibility-off defaults no-op; unbound gestures silent.
5. Hardcoded-off Accessibility pill in gesture detail; stale/unverified setup status.
6. Home gesture surface invisible to TalkBack (no custom actions); haptic-only feedback.
7. Five of 13 home gestures unbound by default while accessibility defaults active while service off.

P1 highlights: barren home screen + empty-dock dashed skeleton, cryptic static hint, tiny gear,
bind without confirm/undo, app picker raw 124 rows / package subtitles, drawer secret handle +
search→Back losing drawer context/scroll, onboarding enabled with both permissions Off,
practice pad hidden 3 taps deep and firing real actions without confirmation, accessibility
checkboxes without state semantics, no transitions.

## Fixes shipped
- **Zupp reachable**: `AppRepository` no longer filters own package; `AppDrawer` header has a
  visible close X + quick chips (Zupp settings · Home app · Android settings · App info);
  `ZuppSearch` searches apps + synthetic Zupp/system entries by keyword (zupp, settings,
  launcher, home); home has a labeled "Settings" pill and clickable ZUPP wordmark.
- **Recovery**: `PermissionChecker.openHomeSettings/openSystemSettings/openAppInfo`; Settings →
  "System & recovery" card (Change home app / Android settings / Zupp app info) + actionable
  setup rows with truthful Ready/Pill status (refreshed on resume and on entering Settings);
  onboarding page 2 discloses the revert path + "Change home app"; Ready page shows a warning,
  "Set Zupp as default launcher" and "Use another launcher" when not default; home setup banner
  "Zupp isn't your home app yet" with Set default.
- **Feedback**: `AppRoot` snackbar layer — executed ("Swipe up → Open app drawer"), unbound
  ("Swipe right isn't set" + Assign → opens that gesture's detail), accessibility missing
  ("… needs Accessibility" + Enable → accessibility settings), failed launch; bind confirmation
  with Undo; live-region semantics; practice "Run action" goes through the same feedback.
- **Home**: hint derived from real bindings; localized clock (LocalConfiguration locale +
  DateFormat.is24HourFormat); "Pin apps"/"Add" tile replaces dashed empty slots; custom
  accessibility actions for every bound home gesture; launched state unbound gestures give feedback.
- **Gesture detail**: truthful "Accessibility · ready / Needs accessibility" pill, Clear action,
  de-duplicated hero; binding an accessibility action while off also opens accessibility settings.
- **Drawer/search**: search opened from drawer returns to drawer with drawer kept composed
  (scroll preserved); 40 dp drag-scrub alphabet rail with active highlight; no package
  subtitles in search; `imePadding`; picker rows expose `selected` semantics; dock editor shows
  "In dock · position N" instead of package names.
- **Onboarding**: revert disclosure, Change home app action, not-default warning, Home returns to
  origin from Practice-via-onboarding.

## Verified live on Pixel 10 (Android 17)
- Home: "Settings" pill, hint "Swipe up → Open app drawer · Pinch in → Open Zupp settings", dock
  Apps + Airbnb + Airtel + "Add".
- Drawer: close X, 124 apps, chips Zupp settings/Home app/Android settings; snackbar
  "Swipe up → Open app drawer".
- Tap "Zupp settings" chip → Settings with Ready/Ready rows, Setup guide, System & recovery card.
- Unbound swipe right → snackbar "Swipe right isn't set · Assign" → Assign → detail for Swipe
  right → bind "Open app drawer" → snackbar "Swipe right → Open app drawer · Undo" → Undo →
  swipe right again → "Swipe right isn't set".
- Search "zupp" → Zupp settings, Zupp app info, Zupp app entry.
- Search Back → returns to drawer (chips + count present), not home.
- Drawer "Home app" chip → Android "Default home app" screen listing Pixel Launcher and Zupp.
- Build: debug APK OK; 50/50 unit tests; lint 0 errors / 0 warnings / 1 hint; APK installed.

## Verifier follow-ups (DeepSeek 22-ux-verify) — fixed
- Suppressed success snackbars (they covered the drawer/dock); failures/unbound/needs-accessibility and bind-undo still notify.
- Hoisted onboarding page to AppRoot (Practice → Back restores page); Settings list state hoisted (scroll survives opening a gesture detail).
- Settings "Accessibility actions" jumps straight to onboarding page 2 (Accessibility).
- Home gesture-surface semantics node is focusable (TalkBack exposes bound-gesture custom actions).
- "Start using Zupp" disabled until Zupp is the default home app.
- `imePadding()` added to AppPicker and ShortcutPicker.
- Live-verified: drawer without snackbar, close X → home, Settings → Accessibility actions → page 3 Ready, scroll-preserved return from detail.
- Final: 50/50 tests, lint 0 errors / 0 warnings / 2 hints.

## Still open (P1/P2 from the synthesis)
Home grid/favorites/widgets/personalization, theme options, onboarding gesture-teaching page,
safe practice preview, onboarding pager hoisting, app picker recents/current marker/A–Z, settings
search, app-load retry UI, dock drag-reorder, per-gesture reset/backup, motion/transitions,
rail scrub polish, large-font/RTL audit remaining items, practice including the 4 extra inputs.
