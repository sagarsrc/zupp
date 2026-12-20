# UX Audit — Accessibility, Ergonomics & Input Edge Cases

### [P0] Home gesture surface is invisible to TalkBack and switch access
The full-screen `GestureView` (`HomeScreen.kt:68-76`) consumes every touch (`GestureView.kt:44-75`) and exposes no semantics, role, label, or custom actions. With TalkBack on, touch exploration and two-finger passthrough intercept the same gestures, so none of the 13 home gestures — the app's entire interaction model — can be invoked. `iconSwipeTarget` adds `CustomAccessibilityAction`s for dock icons only (`IconGesture.kt:78-87`); the home surface has no equivalent.

**Impact:** Screen-reader and switch-access users cannot open the drawer, search, or settings from home; only the gear remains.  
**Recommendation:** Add `semantics` to the home root exposing every bound gesture as a `CustomAccessibilityAction` ("Swipe up: Open app drawer", "Pinch in: Zupp settings"), plus an accessible "Open apps" button. Mirror this on the practice pad (`GesturePracticeScreen.kt:178`, currently an undescribed `AndroidView` over the content).

### [P1] Alphabet rail targets are roughly 8×18 dp
Each letter is a 10 sp label with `padding(horizontal = 4.dp, vertical = 2.dp)` (`AppDrawer.kt:431-437`), no `minimumInteractiveComponentSize`, and 26 stacked targets inside a scrollable column that also competes with the 4-column grid's right edge (`/tmp/z7.png`). TalkBack focus per letter is tiny and mis-taps are frequent; the rail scroll is only 2 dp from the grid.

**Impact:** Motor-impaired users and thumb users constantly miss letters or hit the "S" below.  
**Recommendation:** Use a 48 dp-wide touch strip that maps Y-position to the nearest letter (drag-to-scrub), give the rail an accessible `contentDescription = "Alphabet index, A to Z"` with per-letter 48 dp semantics bounds, and keep the visible glyph small inside the larger target.

### [P1] DockEditor checkboxes announce no state, order, or limit
Rows are clickable `GlassCard`s with a trailing `Checkbox(onCheckedChange = null)` (`DockEditorSheet.kt:160-195`); the row has no `toggleable`/`checked` semantics, so TalkBack hears "Airbnb, button", never "checked, position 1 of 4". The order number is color-only 12 sp accent (`:183`). At 4 selected, unselected rows silently lose `onClick` and fade to 45% (`AppPicker.kt:207`) without disabled semantics or explanation; the "4 / 4" pill (`:122`) has no live region.

**Impact:** Screen-reader users cannot tell what is pinned, in what order, or why tapping does nothing at the limit.  
**Recommendation:** Replace the card's `clickable` with `toggleable(value = isSelected, role = Role.Checkbox, enabled = canToggle)` and merge the order text into the label ("Airbnb, 1 of 4"). Add `stateDescription`, `disabled()`, a `liveRegion` on the counter, and an explanatory "Dock is full" line.

### [P1] Gesture execution gives haptic-only feedback with no announcement
`GestureView` plays one `CONTEXT_CLICK` and calls `onGesture` (`GestureView.kt:65-73`); `ActionExecutor`/`AppRoot.executeGesture` never announce the gesture or action, and off-screen outcomes (lock, flashlight) leave no trace. If haptics are disabled (`Settings → Haptic feedback`), there is zero confirmation a gesture fired. Practice pad uses a polite live region (`GesturePracticeScreen.kt:166`) — home and icon gestures do not.

**Impact:** Blind, low-vision, and deafblind users cannot verify what ran; sighted users with haptics off silently trigger unintended actions.  
**Recommendation:** Send an accessibility event ("Swipe down — Open notifications") after every gesture execution, and add a brief on-screen action toast/label (`liveRegion`) independent of haptics.

### [P1] Two-finger and double-tap gestures have no one-handed or low-dexterity alternative
Pinch, rotate, two-finger swipes, and double-tap+swipe (`Gesture.kt:25-37`) are bound by default and require two hands or rapid timing (320 ms double-tap window, `GestureContract.kt:45-63`). Settings exposes bindings but no timer/distance adjustment and no single-finger equivalents. Combined with the [P0] semantic gap, all multi-touch bindings are unreachable via accessibility services.

**Impact:** One-handed users, users with tremor, and TalkBack users lose 7 of 13 gestures and may misfire swipes (56 dp threshold) with no undo.  
**Recommendation:** Document/enforce single-finger fallbacks for every two-finger default; expose adjustable double-tap timeout and swipe distance; add an "Undo last gesture" or confirmation for destructive bindings (lock screen).

### [P1] Large font scale and RTL break key surfaces
- Clock uses `displayLarge` 76 sp with `maxLines = 1` (`HomeScreen.kt:137-140`) — clips at 1.5× font scale.
- Dock labels force `minLines = 2, maxLines = 2` inside a fixed `tileSize + 16.dp` width (`AppTile.kt:64-84`) — labels truncate at 1.3×.
- Sheet/rail use fixed heights; 26 rail letters at 2× overflow the column.
- Chevrons use non-mirrored `Icons.Rounded.ChevronRight` (`SettingsScreen.kt:460`, `GestureDetailScreen.kt:149`, `AppPicker.kt:180`) and point the wrong way in RTL; left/right gestures stay physical while locale mirrors.
- Date/time are hardcoded `Locale.ENGLISH` and 24 h (`HomeScreen.kt:52-53`); nearly every string is hardcoded English (`strings.xml` has 3 entries), so TalkBack reads English in any locale.

**Impact:** Large-text, Arabic/Hebrew, and 12/24-h users get clipped text and wrong-direction UI.  
**Recommendation:** Use `AutoMirrored` chevrons and `DateFormatter` with system locale/12-24 h; move strings to resources; let clock/dock labels wrap or auto-size (`autoSize`/`maxLines` relaxed) and cap rail glyph scaling.

### [P1] Only entry to Settings/exit is the top-right gear — poor reach, no accessible escape
The gear is a 48 dp `IconButton` at the top-right with muted tint and no visible label (`HomeScreen.kt:92-96`; `/tmp/z6.png`). With `excludeFromRecents` and self-filtering in `AppRepository.kt:15`, there is no recents/drawer fallback; the "Switch back to the stock launcher" path is Settings → system Default apps, never linked in-app.

**Impact:** One-handed users cannot reach the sole settings entry without regripping; confused users have no in-app exit.  
**Recommendation:** Add a bottom-reachable "Settings" entry (dock tile or long-press/accessibility action on home), surface a visible "Zupp settings" label or persistent Setup chip, and add an explicit "Change default launcher / App info" row in Setup. Keep TalkBack label "Zupp settings", and announce it as a button.

### [P2] Contrast and tiny type fail at component and disabled states
`SectionLabel` and alphabet-rail letters are 10 sp uppercase (`Theme.kt:160-166`, `AppDrawer.kt:437`) with muted `#9298A6`; muted-on-panel passes (~6.3:1), but disabled picker rows at 45% alpha (`AppPicker.kt:207`) and `StrokeStrong` (20% white) borders for unchecked/disabled checkboxes, empty dock slots (`HomeScreen.kt:203`) and drag handle fall below 3:1 non-text contrast. `StrokeStrong` on `InkSoft` is ~1.9:1.

**Impact:** Low-vision users lose boundaries, disabled state, and section structure.  
**Recommendation:** Raise muted small type to ≥12 sp and 4.5:1; use a ≥3:1 border token for interactive/disabled affordances; avoid opacity-only disabled states — pair with icon/text.

### [P2] Onboarding progress and practice motion lack a11y affordances
`PageIndicator` sets `contentDescription = "Page 2 of 4"` without `liveRegion`/`stateDescription` (`OnboardingScreen.kt:256-262`), so TalkBack does not announce page changes. "Skip for now" is a small `TextButton` (`:185-188`). The practice pad runs an infinite 1800 ms pulse (`GesturePracticeScreen.kt:135-147`) and press-scale animations (`ZuppComponents.kt`) with no reduced-motion check.

**Impact:** Screen-reader users miss position in a 4-page gate; motion-sensitive users get an unending pulse.  
**Recommendation:** Make the indicator a `liveRegion` with `stateDescription = "Step 2 of 4"`; respect `Settings.Global.ANIMATOR_DURATION_SCALE`/Compose motion scale to disable the pulse and press scales; ensure "Skip for now" meets 48 dp.

## Top 3 fixes
1. Expose all home/icon/practice gestures as TalkBack `CustomAccessibilityAction`s and announce executed actions with a live region (not haptics alone).
2. Fix touch/semantics targets: 48 dp alphabet scrub strip, `toggleable`/checked/order semantics in DockEditor, 48 dp onboarding actions, and large-font/RTL-safe clock, dock labels, and chevrons.
3. Add a reachable, labeled settings entry plus an in-app "Change default launcher / App info" action, and respect reduced motion.
