# Navigation, Overlays, Back & Keyboard

### [P0] Zupp removes itself from the only place users look for it
**Impact:** The user report is by design: Zupp has no entry in drawer, search, or pickers; settings exist only behind the Home gear. New users have no drawer route back to Zupp.
**Evidence:** `AppRepository.kt:24-27` filters `it.packageName != ownPackage`; `AndroidManifest.xml:46` declares `CATEGORY_LAUNCHER` for Zupp yet it is dropped. `/tmp/z7.png` shows "124 apps" with no Zupp.
**Recommendation:** Expose a "Zupp Settings" entry (bypass self-filter via dedicated settings activity) or add a persistent Settings affordance in drawer/search.

### [P1] Search dismisses to Home, destroying the drawer context
**Impact:** Drawer → Search → Back lands on Home, not the drawer; grid position is lost because `rememberLazyGridState` (`AppDrawer.kt:116`) dies with the overlay.
**Evidence:** `AppRoot.kt:320-322` (`onDismiss` sets `Overlay.NONE`); `AppRoot.kt:309-311`.
**Recommendation:** Track overlay stack; Back from search restores drawer and grid scroll.

### [P1] Drawer dismissal is a 40dp secret
**Impact:** No scrim, tap-outside, or swipe-down on the grid — only the tiny top handle. Tapping empty space does nothing.
**Evidence:** `AppDrawer.kt:128-135` (shield consumes non-handle touches), `AppDrawer.kt:211-256`.
**Recommendation:** Add tap-outside and drag-down dismissal over the full drawer, plus a scrim.

### [P1] Drawer scroll position resets on every open
**Impact:** Every open or return restarts at "A"; deep apps require re-scrolling each time.
**Evidence:** `AppDrawer.kt:116`, `AppDrawer.kt:396` state is local to overlay composition.
**Recommendation:** Hoist/save the grid state at AppRoot; preserve across drawer↔search.

### [P1] Home button is dead in onboarding even when opened from Settings
**Impact:** Home is swallowed in onboarding even when opened from Settings; onboarding→practice→Back restarts the pager at page 0.
**Evidence:** `AppRoot.kt:167-171` ignores `onboardingFromSettings`; `OnboardingScreen.kt:65` pager state is not hoisted.
**Recommendation:** Home returns to origin when `onboardingFromSettings`; hoist pager page.

### [P2] Back in search is consumed by the IME, then exits to Home
**Impact:** First Back hides the keyboard invisibly; second closes search entirely.
**Evidence:** `/tmp/z10.png`; `ZuppSearch.kt:87` single `BackHandler(onBack = onDismiss)`.
**Recommendation:** Back hides keyboard first, then dismisses search.

### [P2] No transitions, and keyboard request races composition
**Impact:** Raw `when` swaps pop instantly with no spatial continuity; immediate focus + `keyboard.show()` races composition, causing jank.
**Evidence:** `AppRoot.kt:199-330` (no transition); `ZuppSearch.kt:93-99`.
**Recommendation:** Add short fade/slide transitions; defer keyboard show until focus settles.

### [P2] Gesture callbacks silently reset navigation context
**Impact:** Gesture callbacks force-jump to Home from Settings/Practice, clearing detail/dock-editor state with no warning.
**Evidence:** `AppRoot.kt:109-128`.
**Recommendation:** Disable context-resetting gestures outside Home.

### [P2] Picker keyboard handling is inconsistent
**Impact:** `AppPicker` lacks `imePadding` and autofocus, unlike `DockEditorSheet`/search; list can sit under the keyboard.
**Evidence:** `AppPicker.kt:72-99`; `DockEditorSheet.kt:104-108`.
**Recommendation:** Use one shared search-picker scaffold.

## Top 3 fixes
1. **Surface Zupp itself** (P0): app-drawer/search "Zupp Settings" entry — stop filtering the package or add a dedicated settings launcher entry.
2. **Preserve overlay stack and scroll** (P1): search Back → drawer with retained grid position; add tap-outside/swipe-down dismissal.
3. **Fix Home/Back semantics** (P1): Home in Settings-origin onboarding returns to Settings; onboarding pager state survives practice; search Back order handles keyboard explicitly.
