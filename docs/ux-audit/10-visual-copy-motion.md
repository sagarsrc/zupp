# UX Audit — Visual Design, Motion, Copy & Trust

### [P0] Setup card says "Needs setup" on a fully set-up device
Settings shows **Default launcher — Needs setup**, **Accessibility actions — Needs setup** and a lime **Finish setup** on a Pixel 10 where Zupp already holds both roles (`/tmp/z12.png`). First thing seen in Settings, and it refutes reality — makes the app look broken.
**Evidence:** `SettingsScreen.kt:117-159`; `AppRoot.kt:52-55, 146-157` (refreshed only on ON_RESUME).
**Recommendation:** Re-check on every Settings entry, show "Checking…" until resolved, never "Needs setup" unless verified false.

### [P1] Copy oversells and contradicts its own screen
"13 gestures. Every one yours." (`SettingsScreen.kt:118`) sits above five gestures marked "Not set". "Ready to try Zupp" shows **Off / Off** (`OnboardingScreen.kt:139-146`, `/tmp/z5.png`). "It only gets your gestures when it's the default launcher" (`OnboardingScreen.kt:103`) is circular; Zupp *is* a home screen.
**Recommendation:** Say "5 of 13 gestures set", "Practice now, finish setup later." On p2: "Android will ask which home screen to use."

### [P1] No motion between screens; no save confirmation
Only animations are card press-scale, onboarding dots, and the practice ring. Home→drawer, search, settings drills, and pickers all hard-cut; saving a binding returns silently.
**Evidence:** `AppRoot.kt:225-335` conditional rendering; `AppRoot.kt:290-294`; grep for `AnimatedContent|Crossfade|animate` limited to `ZuppComponents.kt`, `OnboardingScreen.kt`, `GesturePracticeScreen.kt`.
**Recommendation:** Drawer slide + scrim fade, search fade/scale, shared-axis settings push, and a "Saved: Swipe left → Open app drawer" confirmation after bind.

### [P1] Onboarding is empty canvas and explains little
Pages 1–3 pin icon + title + two lines at mid-screen, leaving ~40% dead space (`/tmp/z3.png`, `/tmp/z5.png`). The welcome arc (`OnboardingScreen.kt:255-277`) is a generic swoosh, not a gesture. The accessibility page opens the system list with no "find Zupp, allow it" path and no Android confirmation warning — the scariest step gets the least copy.
**Recommendation:** Left-align with one 20dp gutter, move CTA into reading position, make welcome art an animated swipe-up, add a two-line path with numbered steps for accessibility.

### [P1] Empty dock looks like a failed render
Four dashed outlines with no label (`HomeScreen.kt:191-207`, `/tmp/z6.png`) read as loading/error skeleton. Settings is reachable only by a 24dp muted gear (`HomeScreen.kt:94-100`); the 10sp "ZUPP" wordmark is near-invisible; "Swipe · double tap · pinch" (`HomeScreen.kt:148`) names gestures but not outcomes.
**Recommendation:** Replace empty slots with one "Add apps" chip (opens dock editor); make the wordmark a labeled "Zupp settings" pill; change hint to "Swipe up for apps · Double tap to lock" or link to the practice pad.

### [P1] Gesture detail repeats its own header
Top bar says "Swipe left / One finger, left"; the card repeats title + hint + "Currently: Not set" (`GestureDetailScreen.kt:78-94`, `/tmp/z13.png`) — a third of the screen wasted. Opposite gestures share glyphs: both double-tap-swipe use `DoubleArrow`, both two-finger swipes `SwipeVertical`, pinch in/out one `Pinch` (`ActionVisuals.kt:54-68`); "Launch app shortcut" uses a lightning bolt; "Open app drawer" reuses the home folder four-square.
**Recommendation:** Drop the duplicate card, keep one "Currently" row. Give every gesture a unique directional icon and separate action icons from tile icons.

### [P1] Search shows package names and breaks the dark system
Every result has `com.android.chrome` under it (`ZuppSearch.kt:236`, `/tmp/z10.png`) — developer leakage. Bare cursor input with no container, unlike the drawer's pill; light keyboard clashes with graphite; no empty-query suggestions.
**Recommendation:** Remove package subtitles, reuse the drawer's search field and row layout, add `imePadding`, and add suggested apps on empty query.

### [P2] Three different spacing grids and a tiny label scale
Gutters: 28dp home, 24dp onboarding, 16dp settings/drawer. Section labels are 10sp at 1.4sp tracking (`Theme.kt:labelSmall`) — smallest text on 1080×2424 — while the 76sp clock floats in a `BiasAlignment(0, -0.65)` box leaving a 900px void (`/tmp/z21.png`).
**Recommendation:** Use 20dp gutters everywhere, 11sp/1.0sp section labels with 16dp top margin, and a fixed top-third clock anchor.

### [P2] Empty states and practice give no next step
"No gestures yet" (`GesturePracticeScreen.kt:219`), "No matching apps" (`ZuppSearch.kt:151`) are bare one-liners. Practice requires swipe then tap **Run action** (`GesturePracticeScreen.kt:188`, `/tmp/z23.png`) — an unexplained extra step.
**Recommendation:** Add muted icon + actionable line to empty states; confirm recognized gestures inline and auto-run with an undo/haptics cue.

## Top 3 fixes
1. **Fix the false "Needs setup" status** (P0) — re-check on entry; this single lie destroys trust.
2. **Make copy truthful and gesture icons unique** — remove "Every one yours", "Ready" with Off/Off, and shared glyphs for opposite gestures; rewrite onboarding p2/p3.
3. **Add motion and save confirmation; fix empty dock and duplicate detail header** — drawer slide, shared-axis settings, post-bind toast, "Add apps" chip.
