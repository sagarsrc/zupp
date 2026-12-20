# 22-ux-verify — verification of UX recovery fix package

## 1. Gradle (from repo root, JAVA_HOME=openjdk@21, ANDROID_HOME=~/Library/Android/sdk)
Command: `$GRADLE :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain`
- Result: **BUILD SUCCESSFUL** (52 tasks; mostly up-to-date).
- Unit tests: **50 passed, 0 failed** (ActionCodec 6, DefaultBindings 2, GestureEngine 36, ModelContract 6).
- Lint: **0 errors, 0 warnings, 1 hint** (`AutoboxingStateCreation` AppRoot.kt:125 `appsReloadKey` → use `mutableIntStateOf`).
- APK: `app/build/outputs/apk/debug/app-debug.apk`, **66,607,260 bytes (~65 MB)**.

## 2. Code review findings (real bugs / residual issues)
1. **Snackbar fires on every successful gesture, including SWIPE_UP → open drawer.** `AppRoot.executeGesture` calls `executor.execute(action)` (whose callback sets `overlay=DRAWER`) then `notify("Swipe up → Open app drawer")`. The snackbar is drawn at BottomCenter on top of the drawer/dock for ~4 s, covering bottom grid/dock rows. Should suppress success snackbar for UI-navigation actions or offset above dock.
2. **Onboarding pager page is still lost after Practice.** Returning from Practice re-enters `OnboardingScreen` fresh (`rememberPagerState` not hoisted/saved across the `when` screen swap); lands on page 0 instead of Ready (P1 remains).
3. **Settings LazyColumn scroll also resets** after visiting a gesture detail (same `when` disposal); minor.
4. **Home gesture custom actions may be unreachable by TalkBack.** `customActions` is attached to a non-focusable `Column` with no text/mergeDescendants; TalkBack generally only surfaces custom actions on focusable nodes. Needs `mergeDescendants`/focusable or a dedicated focus node.
5. **Settings "Accessibility actions" row opens Onboarding at page 0**, not the accessibility page; `onOpenOnboarding` always lands on Get started.
6. **Onboarding "Start using Zupp" remains enabled with HOME role off** (warning text added, but P1 complaint stands).
7. Clock `DateFormat.is24HourFormat` is inside `remember(locale)`, so toggling 24-h format while running won't recompose until locale change.
8. Position/focus: `ZuppSearch` and `AppRoot` both register `BackHandler`; inner search handler wins and mirrors host logic, so no double-fire. Drawer-behind-search composition is correct (`showDrawer` true for search-from-drawer), scroll preserved. Bind/Undo and notification states are consistent. No signature mismatches.
9. Picker keyboard padding: `imePadding` present in DockEditorSheet, still absent in AppPicker/ShortcutPicker (P2).
10. Manifest still fuses LAUNCHER into HOME intent-filter and keeps `excludeFromRecents="true"`; `queryIntentActivities(MAIN/LAUNCHER)` does match Zupp, so it now appears in drawer/search despite no separate launcher entry.

## 3. P0/P1 status vs `docs/ux-audit/00-master-synthesis.md`
- **P0-1 addressed**: self-filter removed, Zupp visible in drawer/search, labeled Settings pill + clickable wordmark, drawer quick chips.
- **P0-2 addressed**: openHomeSettings/openSystemSettings/openAppInfo + "System & recovery" section, drawer/search entries, onboarding disclosure + "Use another launcher".
- **P0-3 addressed**: setup banner on home, actionable setup card, Ready-page warning (but Start still enabled when not default).
- **P0-4 addressed**: every gesture gives snackbar (executed / not set + Assign / needs Accessibility + Enable / failed); bind shows Undo.
- **P0-5 addressed**: real accessibility pill in detail and setup rows; permissions refreshed on resume and entering Settings/Onboarding.
- **P0-6 partially addressed**: custom actions added but focusability doubtful (finding 4); live-region snackbar added; reduced motion not audited.
- **P0-7 open**: default bindings unchanged (5 home gestures unbound / accessibility defaults still active when off).
- **P1 addressed**: derived hint, Pin apps/Add tile, localized clock, onboarding revert + warnings, bind undo/confirmation, drawer close X + quick chips, drag-scrub alphabet rail (40 dp), search preserves drawer/scroll, DockEditor "In dock · position N" + selected semantics, Clear action, hero dedup, "13 home gestures + 4 extra inputs".
- **P1 still open**: onboarding pager lost after Practice; Start enabled with permissions off; Settings accessibility row wrong page; TalkBack custom actions uncertain; pickers without imePadding; no drawer motion/transitions; no per-gesture reset/confirm on reset-all; Home-role result still ignored; excludeFromRecents retained; app-picker recents/A-Z.
- **P2/P3 open**: 4 fixed drawer columns, 2-line drawer labels (`minLines=2`), search blank-query shows first 6 alphabetical apps (not recents), no app long-press actions, no backup/export/import, contrast/large-font/RTL not re-verified.

## Lead resolution (post-verification)
All six findings fixed and live-verified:
1. Success snackbar suppressed (only unbound / needs-accessibility / failed / bind-undo show snackbars). Drawer now opens without a snackbar covering it.
2. Onboarding pager page hoisted to AppRoot (`initialPage`/`onPageChanged`), so Practice → Back returns to the same page.
3. Home gesture-surface semantics node is now `focusable()` with `contentDescription = "Home screen"` + bound-gesture custom actions.
4. Settings "Accessibility actions" opens Onboarding at the Accessibility page (`onOpenAccessibilitySetup`, page 2); Settings LazyColumn state hoisted to AppRoot → scroll preserved across gesture detail.
5. "Start using Zupp" is disabled until Zupp is the default home app (Try practice / Use another launcher remain available).
6. `imePadding()` added to AppPicker and ShortcutPicker.
Final: build green, 50/50 tests, lint 0 errors / 0 warnings / 2 hints, APK installed on Pixel 10.
