# UX Audit — Settings IA & Gesture→Action Binding

### [P0] No "Switch launcher" exit; Zupp hidden from its own pickers
**Impact:** User can't return to Pixel Launcher; Settings itself is only reachable via the home gear (AppRoot.kt:298).
**Evidence:** `SettingsScreen.kt:129-165` — Setup card routes only to onboarding; `OnboardingScreen.kt:99-104` CTA is "Set Zupp as default launcher", no switch-back. `AppRepository.kt:15` filters `ownPackage`, hiding Zupp from drawer/pickers. `PermissionChecker.requestDefaultLauncher` is never offered as a switch.
**Recommendation:** Row action "Change home app" → Android role picker; explain Zupp is hidden from app lists; add "Reset to stock launcher".

### [P1] Binding commits on first tap — no confirmation, preview, or undo
**Impact:** Mis-taps silently overwrite; detail screen vanishes (AppRoot.kt:241-244). "Not set" is 12th, below the fold (GestureDetailScreen.kt:125).
**Evidence:** `GestureDetailScreen.kt:110-127`; no Snackbar in `AppRoot.kt`. `/tmp/z13.png`.
**Recommendation:** Confirmation/Snackbar ("Swipe left → Chrome · Undo"), header "Clear" action, highlight updated row.

### [P1] Accessibility pill always grey; accessibility actions ungated
**Impact:** Even with accessibility enabled users see a warning badge; binding actions that silently fail is allowed; Settings "Needs setup" has no per-action enable link.
**Evidence:** `GestureDetailScreen.kt:143` hardcodes `active = false`; no `isAccessibilityEnabled` check.
**Recommendation:** Pass status in; show "Enable accessibility" button on required actions; flag unmet bindings.

### [P1] Gesture rows lack context and accessibility semantics
**Impact:** 17 near-identical rows don't say where a gesture works or how to perform it; screen readers hear only title, not binding.
**Evidence:** `SettingsScreen.kt:337-382` no `stateDescription`; hints only in `Gesture.kt:25-43`, shown only on detail. `/tmp/z12.png`.
**Recommendation:** Inline hints, per-gesture "Try it" jump to practice, semantics "Swipe left, Not set".

### [P1] Extra inputs buried and mis-titled
**Impact:** Icon swipe, folder swipe, Home button sit below 13 rows under abstract labels.
**Evidence:** `Gesture.kt:55-68`; `/tmp/z12.png`.
**Recommendation:** "Extras" explainer, collapsible section near top, settings search.

### [P1] App picker: raw 124-row package list, no recents/current marker
**Impact:** No recents, subtitles are package names, current binding unmarked, Zupp missing.
**Evidence:** `AppPicker.kt:85-166`; `PickerRowCard` subtitle = `packageName`.
**Recommendation:** Recents at top, label-first rows, A–Z headers, mark current binding, "Clear binding".

### [P2] Shortcut picker two-step dead ends
**Impact:** Apps with no shortcuts dead-end; shortcut list has no search; step loses gesture name.
**Evidence:** `ShortcutPicker.kt:40-170`; subtitle "from <package>".
**Recommendation:** Search across app+shortcut, shortcut counts, keep gesture title.

### [P2] Dock/practice/reset buried; only reset-all; no backup
**Impact:** Controls below all 17 rows; reset scope unclear; no per-gesture reset/export.
**Evidence:** `SettingsScreen.kt:179-290`; `SettingsRepository.kt:80-84`.
**Recommendation:** Pinned top section, per-gesture reset, precise reset copy, Export/Import.

### [P2] Dock editor hidden behind Settings→Dock→Edit
**Impact:** No affordance on home dock/folder; sheet uses package names, no drag reorder.
**Evidence:** `SettingsScreen.kt:197-224`; `DockEditorSheet.kt:72-250`; `FolderTile.kt`.
**Recommendation:** Long-press dock on home; labels; drag reorder.

### [P3] Setup card conflates status with onboarding; "All set" still navigates
**Impact:** Completed users re-enter first-run flow offering "Set Zupp as default launcher" again.
**Evidence:** `SettingsScreen.kt:138-162`; `OnboardingScreen.kt:99-104`.
**Recommendation:** Per-row actions; non-navigating summary when complete.

### [P3] Copy/behavior inconsistencies
**Impact:** "13 gestures" vs 17 rows (SettingsScreen.kt:101); "Home button" ambiguous; practice log taps execute real actions (GesturePracticeScreen.kt:78-90, AppRoot.kt:216-218), risking launches/lock-screen.
**Recommendation:** Fix counts/hints; gate execution behind explicit "Run action".

## Top 3 fixes
1. **Add "Change home app / switch back to stock launcher" in Settings** and note why Zupp is hidden from pickers.
2. **Confirm + Undo on bind, visible Clear action, accessibility-status-aware rows.**
3. **App picker recents/label-first/current marker; pinned Dock/Practice/Reset + settings search.**
