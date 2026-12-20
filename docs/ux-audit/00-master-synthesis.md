# Zupp — UX Master Synthesis (from 10 deep audits)

Sources: `docs/ux-audit/01…10-*.md` (DeepSeek 1214 subagents, code + Pixel 10 screenshots).
Trigger: *"this app is unusable — I don't see Zupp anywhere in the app drawer."* That report is
structural, not a user mistake — the audits explain why, plus every adjacent UX failure.

## Root cause of the reported bug
1. Zupp becomes the **default HOME app**, so the stock launcher's drawer is gone.
2. Zupp's own drawer list **filters out Zupp** (`data/AppRepository.kt` `ownPackage` filter), and
   Zupp's `LAUNCHER` category is fused into the HOME intent filter (`AndroidManifest.xml`).
3. The **only** entry to Zupp Settings is a 24 dp, muted, unlabeled gear in the top-right corner of
   the home screen (`ui/home/HomeScreen.kt`). No drawer entry, no search result, no app icon, no
   recents card (`excludeFromRecents="true"`), no "change launcher" action anywhere in the UI.
4. Onboarding's **"Skip for now"** still lets setup "complete" while Zupp is not the default home
   app → pressing Home returns to Pixel Launcher and Zupp appears to have vanished. No persistent
   setup warning on the home screen.

## P0 — Blocking (fix first)
| # | Issue | Sources |
|---|---|---|
| P0-1 | Zupp erased from its own drawer/search/pickers; Settings reachable only via tiny gear; no "Zupp Settings" / "Open apps" / system entry in drawer or search | 01, 04, 05, 06, 07, 08, 09, 10 |
| P0-2 | No in-app exit/recovery: no "Change home app", "Android settings" or "App info" anywhere; onboarding never tells the user how to revert; role request is one-way | 01, 03, 04, 05, 07, 09 |
| P0-3 | "Skip for now" finishes onboarding without the HOME role; no persistent home banner/CTA when Zupp isn't default or accessibility is off | 01, 02, 09 |
| P0-4 | Silent gesture failure: `ActionExecutor.execute()` Boolean is discarded; accessibility-off defaults (notifications, lock, recents, assistant, quick settings) do nothing with zero feedback; unbound gestures silently no-op | 02, 06 |
| P0-5 | Gesture detail's "Accessibility" pill is hardcoded `active = false`; setup status is stale/unverified (screenshot showed "Needs setup" on a configured device) | 02, 05, 06, 10 |
| P0-6 | Home gesture surface invisible to TalkBack / switch access (no semantics or custom actions); gesture results are haptic-only | 09 |
| P0-7 | 5 of 13 home gestures unbound by default + all accessibility defaults active while off → users perceive the launcher as broken | 02, 06 |

## P1 — Major (do right after P0)
- **Home canvas barren**: no grid/favorites/widgets/weather; only 4 dock apps; clock parked top-left
  with a huge void; empty dock shows four dashed "skeleton" squares that read as a broken render;
  wordmark "ZUPP" duplicates the status-bar clock; fixed 24 h English clock/date; dark-only theme.
  (01, 03, 09, 10)
- **Guidance**: static cryptic hint "Swipe · double tap · pinch" never names outcomes or bindings;
  onboarding never teaches gestures; no gesture cheat-sheet; icon/folder/Home-button inputs buried
  under abstract labels; settings says "13 gestures" over 17 rows; practice says "All 13" omitting
  the 4 extra inputs. (02, 03, 05, 10)
- **Gear**: sole settings/exit affordance is 24 dp, muted, top-right (bad reach), unlabeled,
  visually identical to decoration. (01, 03, 07, 09)
- **Binding flow**: commits on first tap with no confirmation, preview, or undo; "Not set" is the
  12th row below the fold; no per-gesture reset; reset-all wipes custom bindings with one dialog
  and no undo; detail header duplicates itself. (02, 05, 06, 10)
- **App picker / shortcut picker**: 124 raw rows with package names, no recents/current marker/A–Z;
  shortcut picker two-step dead-ends, no search, loses gesture name. (05, 10)
- **Drawer mechanics**: dismissal is a 40 dp secret handle (shield swallows background taps, no
  scrim/tap-outside/drag-down); search Back destroys drawer context and resets scroll; every open
  restarts at "A"; alphabet rail targets ~8×18 dp and is not a scrubber; fixed 4 columns; no
  long-press actions (app info/uninstall) or recents; drawer unreachable if dock hidden AND
  SWIPE_UP rebound (home hint copy still advertises gestures). (04, 08, 09)
- **Onboarding**: no disclosure of how to revert; "Start using Zupp" enabled with both permissions
  Off; Back swallowed on first run; Home is swallowed in onboarding even from Settings; pager page
  lost after Practice. (01, 02, 07, 08)
- **Practice pad**: 3 taps deep in Settings, not on home; "Run action" fires the *real* action (lock
  screen, recents) with no confirmation and no inline failure reason; history can't be cleared.
  (02, 09)
- **No motion or confirmation**: screens swap instantly; no "Saved: Swipe left → …" feedback; no
  drawer/search transitions. (10)
- **Auth/a11y**: large font & RTL clipping; hardcoded English strings; onboarding dots not a live
  region; infinite practice pulse ignores reduced motion; muted small text contrast; DockEditor
  checkboxes announce no state/order/limit. (09)

## P2 / P3 — Polish
- Drawer: alphabet scrubber with active highlight; adaptive columns; 1-line labels; higher-res
  icons; recents row; app-load failure has no retry; search empty state shows first 6 alphabetical
  apps, not recents. (04, 06)
- Dock editor discoverability (long-press dock / empty-slot CTA), drag reorder, labels not package
  names. (05)
- Reset copy + backup/export/import; per-gesture reset. (05)
- Home-role request result ignored; `excludeFromRecents` hides Zupp as an app when not default. (06, 07)
- Haptics off = zero feedback; no snackbar/undo system. (06)
- 10 sp labels, sub-3:1 border/disabled contrast; onboarding indicator live region. (09)
- Search rows show package names; picker keyboard (`imePadding`) inconsistencies; three spacing
  grids; shared glyphs for opposite gestures (some icons fixed). (10)
- Settings "All set" still navigates into first-run onboarding; Setup card conflates status and
  onboarding flow. (05, 10)

## Fix plan (recovery & discoverability package)
1. **Zupp reachable everywhere**: stop self-filtering the drawer; add pinned drawer rows + search
   entries (`Zupp settings`, `Change home app`, `Android settings`, `Zupp app info`); add a labeled
   Settings affordance in drawer/search and a larger, accent Settings chip on home.
2. **Escape hatches**: Settings → "System & recovery" section (`Change home app` → Home-app role
   chooser or `ACTION_HOME_SETTINGS`, `Android settings`, `App info`, `Accessibility actions`);
   onboarding copy naming Android's revert path + "Use another launcher" on Ready; home banner
   while not default.
3. **Truthful state**: refresh permissions when entering Settings; real accessibility pill in
   gesture detail; Setup card rows actionable.
4. **Feedback layer**: snackbar/toast for every gesture (executed / not set / needs accessibility
   with action button / app missing), bind confirmation with Undo, live-region announcement.
5. **Home zero state**: tappable "Pin apps" chip replaces dashed slots; hint derived from actual
   bindings; localized clock; label wordmark as settings entry.
6. **Drawer/search navigation**: visible close button, search returns to drawer with preserved
   scroll, 48 dp alphabet scrub strip, empty/loading retry, self visible.
7. **Onboarding**: revert disclosure, warning when not default, Home returns to origin; no silent
   dead ends.
8. **Accessibility**: TalkBack custom actions on home gesture surface (+ "Open apps"), DockEditor
   toggleable semantics, live-region feedback, reduced-motion respect.
