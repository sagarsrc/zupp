# 02 — Gesture Discoverability, Learnability & Feedback

### [P1] Gestures fail silently when unbound, incomplete, or permission-gated
**Impact:** Five of 13 home gestures are unbound by default (Swipe left/right, Pinch out, Clockwise/Counterclockwise rotation). On a default launcher the user has no way to know whether they swiped wrong, hit an unbound gesture, or the action failed. Every default accessibility action (notifications, lock screen, recents, assistant, quick settings) is also bound while Accessibility is off — it does nothing on home.
**Evidence:** `actions/ActionExecutor.kt:16-42` returns `false` for null/incomplete/failed actions; `ui/app/AppRoot.kt:132-134` discards the return value; `data/SettingsRepository.kt:147-156` defaults; `ui/home/HomeScreen.kt:148` only caption. No Toast/Snackbar/inline status anywhere in AppRoot.
**Recommendation:** Route the `Boolean` from `execute()` to a single feedback layer: unbound → brief "Swipe left isn't set — tap to assign"; permission failure → "Needs Accessibility — open setup"; launch failure → "App not found". Consider leaving permission-requiring actions unbound until granted, or badging them on home.

### [P1] Home legend names shapes, not outcomes
**Impact:** "Swipe · double tap · pinch" is the only home-level teaching, and it omits binding targets, two-finger swipes, rotation, and per-icon/folder swipes. New users must gamble on a blank surface or find Settings through the 24dp gear. Default swipe-left/right and rotation silently no-op, reinforcing "this launcher is broken."
**Evidence:** `ui/home/HomeScreen.kt:148`; screenshot `/tmp/z6.png` (blank expanse, tiny muted caption); `ui/home/HomeScreen.kt:101-107` (unlabeled gear); `ui/home/AppTile`/`FolderTile` have no swipe affordance; `AppRoot.kt:290-297` ignores unbound icon/folder swipes.
**Recommendation:** Make the caption interactive: tapping it opens a compact gesture cheat-sheet (gesture → current binding, "Not set" rows tappable). First N launches show a one-time home overlay with arrows for the 4 most useful gestures. Show a subtle hint on dock icons once.

### [P1] Onboarding never teaches gestures and hides the way back
**Impact:** Four pages cover launcher role, accessibility, and "Ready", but never show which gestures exist or what they do. "Start using Zupp" is enabled while both permissions are "Off" (`/tmp/z5.png`). On return via Settings → Finish setup, a ready page shows only "Continue" — no button to open launcher/accessibility settings, so Zupp offers no in-app escape back to Pixel Launcher.
**Evidence:** `ui/onboarding/OnboardingScreen.kt:83-130`, `:183-196`; `/tmp/z5.png`; `PermissionChecker.kt:60-77`.
**Recommendation:** Insert a "Your gestures" page listing defaults before "Ready". On PermissionPage, always show "Managed in system settings" / "Change default launcher" actions even when ready. Gate "Start" or explicitly warn when features will be dead.

### [P2] Practice pad is hidden, risky, and doesn't report failure
**Impact:** It lives only under Settings → Practice (3 taps deep) and is not reachable from home. "Run action" fires the *real* action: a user testing Double tap locks the device; testing Double tap + swipe up jumps to recents, abandoning the pad. Nothing tells them the action failed when Accessibility is off. The chip grid confirms detection but not thresholds or how to fix a misread. History caps at 6 and can't be cleared; unbound gestures show "Not set" with no assign link.
**Evidence:** `ui/testpad/GesturePracticeScreen.kt:75-83` (history), `:191-198` ("Run action" fires `onTrigger`), `:48-52`; `AppRoot.kt:236`; `/tmp/z23.png`.
**Recommendation:** Surface practice from the home cheat-sheet and first-run. Default "Run action" to a safe preview, or confirm before destructive actions (lock screen). Show success/failure inline ("Couldn't run — Accessibility is off"). Make "Not set" rows tappable to the detail screen. Add a clear-history/restart control.

### [P2] Binding changes and reset give no confirmation or undo
**Impact:** Selecting an action in Gesture detail saves and pops the screen with no snackbar ("Swipe left → Chrome"). Reset wipes every custom app/shortcut binding after one dialog with no undo and no per-gesture reset, so an accidental confirm destroys setup.
**Evidence:** `ui/settings/GestureDetailScreen.kt:93`, `:111-120`; `ui/app/AppRoot.kt:244-247`; `ui/settings/SettingsScreen.kt:363-393`.
**Recommendation:** Confirm binds with a snackbar containing an "Undo" and "Practice" action. Keep the last reset snapshot for undo; add "Reset this gesture" in detail.

### [P2] Detail screen's Accessibility pill is hardcoded false and ignores readiness
**Impact:** Every accessibility action row shows inactive "Accessibility" pill regardless of actual permission, so users can't tell why a bound gesture won't fire.
**Evidence:** `ui/settings/GestureDetailScreen.kt:146`.
**Recommendation:** Pass `isAccessibilityEnabled`; show "Accessibility · Ready" or "Enable" with a direct button.

### [P3] Copy and inventory inconsistencies
**Impact:** Settings says "13 gestures" while 17 rows are listed and practice says "All 13 home gestures" (omits icon/folder inputs).
**Evidence:** `ui/settings/SettingsScreen.kt:117`; `ui/testpad/GesturePracticeScreen.kt:209`; `docs/CONTRACT.md:82-91`.
**Recommendation:** Use "13 home + 4 dock gestures" consistently; include icon/folder gestures in practice.

## Top 3 fixes
1. **Feedback on every gesture outcome** — surface `ActionExecutor.execute()` failures and unbound hits via snackbar/toast with a one-tap jump to the binding.
2. **Interactive home gesture sheet + onboarding gesture page** — replace the static caption with tappable "gesture → action" legend reachable from home.
3. **Safe, reachable practice + always-available launcher/accessibility escape** — move practice to home, preview before executing, and show "Change default launcher" on Permission pages even when ready.
