# Feedback, Errors, Empty States & Permission Gating

### [P0] Gesture execution failures are discarded; accessibility-off is a silent no-op
Impact: A user binds "Lock screen" or "Expand notifications", swipes, nothing happens, and nothing explains why. In a launcher with no status bar affordance of its own, the gesture simply feels broken. Wrongly suggests the gesture engine is unreliable.
Evidence: `actions/ActionExecutor.kt:18-45` returns `false` for incomplete/underspatching actions; `service/ZuppAccessibilityService.kt:34` returns `false` when `instance == null`; `ui/app/AppRoot.kt:132-134` `executeGesture()` calls `executor.execute(...)` and drops the result, and the gesture paths at `AppRoot.kt:290-300`, `236`, `175` never inspect it. No `Toast`/`Snackbar`/banner exists anywhere in `ui/` (grep). Screenshot `/tmp/z22.png` shows no result state on the practice pad after a trigger.
Recommendation: Have `executeGesture` surface a one-line snackbar on `false` ("Accessibility is off — enable it for this action", with an "Enable" action opening `ACTION_ACCESSIBILITY_SETTINGS`). On binding an `ActionRequirement.ACCESSIBILITY` action while the service is off, intercept in `GestureDetailScreen` with a prompt instead of writing a dead binding.

### [P0] Gesture detail's accessibility pill is permanently "off"
Impact: The one in-context hint that an action needs accessibility always renders grey/inactive, even when the service is enabled (`/tmp/z13.png`, "Expand notifications" pill). Users who did enable it are told it is not active; users who didn't get no call to action.
Evidence: `ui/settings/GestureDetailScreen.kt:145-146` passes `active = false` unconditionally; `isAccessibilityEnabled` is not a parameter of `GestureDetailScreen` (`AppRoot.kt:250-259`).
Recommendation: Thread `isAccessibilityEnabled` into `GestureDetailScreen`; render Active/Needed and make the pill tappable to open accessibility settings.

### [P1] Setup/permission status lives only in Settings and onboarding; home has no signal
Impact: Home shows no badge on the gear and no indication that accessibility is off or Zupp is not default. The user in the report never discovered settings at all. Once onboarding is dismissed ("Skip for now"), the off state is invisible forever unless the user guesses the gear.
Evidence: `ui/home/HomeScreen.kt` has no permission inputs; `PermissionChecker` is sampled only in `AppRoot.kt:86-87` and consumed by `SettingsScreen`/`OnboardingScreen`. Screenshot `/tmp/z6.png` gear is unadorned; `/tmp/z12.png` setup card is one tap deep.
Recommendation: Show a dismissible home banner or gear dot when either permission is missing, and re-surface it on `ON_RESUME` until both are granted.

### [P1] No confirmation or undo after any mutating action
Impact: Reset gestures, bind action, save dock, toggle haptics all resolve instantly with no feedback; reset is destructive with no confirm/undo, so a mis-tap is unrecoverable and indistinguishable from "nothing happened".
Evidence: `ui/settings/SettingsScreen.kt` `onReset = { settings.resetBindings() }` (`AppRoot.kt:273`), `onHapticsChange`, `onBind` at `AppRoot.kt:252-256`, dock `onSave` at `AppRoot.kt:326-329`; no Snackbar host in `AppRoot.kt`.
Recommendation: Add a Compose `SnackbarHost` in `AppRoot`; confirm or offer Undo for reset; show "Saved" for dock edits.

### [P1] Missing apps and shortcuts fail silently or dead-end
Impact: An uninstalled app in the dock vanishes with no placeholder; a bound gesture still shows its stale label and does nothing on use. In the shortcut picker, choosing an app with no shortcuts lands on "No shortcuts" with no "Choose another app" escape (button only renders when `packageName == null`).
Evidence: `AppRoot.kt:186-190` `dockApps` uses `mapNotNull` and drops missing packages; `AppRepository.loadApp` returns `null` for uninstalled packages; `ui/settings/pickers/ShortcutPicker.kt:125-145` `GhostButton` gated on `packageName == null`. Screenshot `/tmp/z22.png` shows empty "RECENT" with no guidance.
Recommendation: Mark missing dock/gesture targets ("App no longer installed") in dock editor and gesture detail; always offer "Choose another app" in the shortcut empty state.

### [P1] App-load failure is indistinguishable from "no apps"
Impact: When `queryIntentActivities` throws, the drawer declares the device has no launchable apps, which is false and alarming. No error, no retry affordance.
Evidence: `data/AppRepository.kt:34-40` swallows exceptions to `emptyList()`; `AppRoot.kt:150-158` `runCatching { loadApps() }.getOrDefault(emptyList())` collapses failure and empty; `AppDrawer.kt:163-172` renders "No launchable apps are available on this device."
Recommendation: Return a result type; show "Couldn't load apps" with a Retry button distinct from the true empty state.

### [P2] Home-role request result is ignored
Impact: When the user declines the system "set as default" dialog, they return to onboarding with the same "Needed" pill and no explanation; `startActivityForResult(REQUEST_HOME_ROLE)` is never handled.
Evidence: `actions/PermissionChecker.kt:57-70` uses `startActivityForResult` with `REQUEST_HOME_ROLE`; no `onActivityResult` in `MainActivity.kt`.
Recommendation: Handle the result or at minimum explain the outcome on resume and keep a persistent "Set as default" CTA.

### [P2] Haptics off = zero feedback on gesture recognition
Impact: With haptics disabled, a successful gesture and a failed one feel identical; the only confirmation channel (vibration) is gone and no visual acknowledgement replaces it.
Evidence: `AppRoot.kt:136-140` `hapticTick()` no-ops; `ui/home/IconGesture.kt:53` returns early; practice pad gives no visual "executed" confirmation (`GesturePracticeScreen.kt:180-190`).
Recommendation: Add a brief visual ripple/flash acknowledgement independent of haptics.

## Top 3 fixes
1. Surface `ActionExecutor` failures with a snackbar + "Enable accessibility" action, and prompt before binding accessibility actions while the service is off.
2. Make accessibility status truthful and visible: pass real state into `GestureDetailScreen` (kill hardcoded `active = false`), add a home-level banner/gear dot when permissions are missing.
3. Add a global Snackbar/undo system and distinct error vs. empty states for app loading, missing apps/shortcuts, and the shortcut dead-end.
