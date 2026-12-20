# 21 — Final verification

## Build (Gradle 9.9.4, JDK 21)
Command: `$GRADLE :app:clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain`
- Result: **BUILD SUCCESSFUL** (exit 0)
- Unit tests: **50 tests, 0 failures, 0 errors, 0 skipped**
  - GestureEngineTest 36, ActionCodecTest 6, ModelContractTest 6, DefaultBindingsTest 2
  - Rerun without build cache: UP-TO-DATE (inputs identical to successful run)
- Lint: **0 errors, 1 warning, 1 hint**
  - Warning: newer kotlinx-coroutines-android 1.11.0 available (1.9.0 used) — gradle/libs.versions.toml:8
  - Hint: `mutableStateOf(0)` → `mutableIntStateOf` — AppRoot.kt:89
- APK: `app/build/outputs/apk/debug/app-debug.apk`, 66,105,608 bytes (~63 MiB)

## Fix review

### Confirmed coherent
- PermissionChecker: `homeRoleRequestIntent` + `startActivityForResult` on Activity via `findActivity()`; settings fallback. Good.
- Manifest `<queries>` MAIN/HOME with DEFAULT: present.
- AppRepository: own package filtered from `loadApps()`; `loadApp()` does not filter own package (minor inconsistency only).
- GestureEngine: TwoFinger tracks `firstId`/`secondId`, ignores untracked pointers, resolves on tracked-finger lift, `AwaitingFinalLift` swallows rest of session until final empty UP. New tests `thirdPointerDoesNotAffectPairOrResolveOnItsLift` and `liftingFirstPointerOfThreeFingerTouchDoesNotSwapPair` genuinely exercise pointer-id tracking and would fail under index-based logic.
- AppRoot: immutable apps snapshot, resume reload retry, Home press handling, practiceFrom origin, onboarding not skipped.
- ShortcutPicker: `appsWithShortcuts()`/`loadShortcuts()` on Dispatchers.IO.
- AppDrawer: tap-only cells; grid scroll no longer fights swipe. `onIconSwipe` param is now dead (AppDrawer.kt:126, call site AppRoot.kt:299) — cleanup only; no unused imports.
- SettingsScreen: ToggleRow uses `toggleable(role = Role.Switch)` + stateless `Switch(onCheckedChange = null)`.
- HomeScreen: hidden-dock hint clickable opens drawer.

### Bug found (real)
**`MainActivity.kt:41-52` — `comingFromBackground` flag is set too late.**
Per Android docs (`Activity#onNewIntent`), an activity that is *not* resumed receives `onNewIntent()` immediately, before `onRestart()/onStart()/onResume()`. Return-from-another-app order is `onNewIntent → onRestart → onStart → onResume`, so at `onNewIntent` time `comingFromBackground` is still `false` (it is only set in `onStart()`), and `onHomePress` fires as if Home were pressed while already home. The comment claiming HOME is delivered between `onStart` and `onResume` is incorrect.
**Fix:** set `comingFromBackground = true` in `onStop()` (instead of `onStart()`), clear in `onResume()`, and optionally reset after consuming in `onNewIntent`. Already-home press path: `onPause → onNewIntent` (flag still false) → correct; background return: `onStop` set flag → `onNewIntent` sees true → skipped → `onStart → onResume` clears.

### Minor / non-blocking
- `AppRoot.kt` `practiceFrom`: Home press from PRACTICE opened via onboarding resets to HOME and bypasses onboarding; low impact.
- `AppRoot.kt:89` autoboxing hint; `gradle/libs.versions.toml:8` update available.


## Lead resolution (post-verification)
- MainActivity now sets `wasStopped` in `onStop()` and clears it in `onResume()`; `onNewIntent` fires
  `HOME_PRESS` only when `!wasStopped`. This is ordering-agnostic (works whether the platform delivers
  `onNewIntent` before or after `onStart`). Live-verified on Pixel 10 Android 17: pristine-home press
  fires the bound action; return-from-app does not; Home in drawer returns home.
- AppDrawer's dead `onIconSwipe` parameter removed from signature and AppRoot call site.
- Home press from Practice launched by onboarding now returns to onboarding instead of home.
- Final: 50/50 tests, lint 0 errors / 0 warnings / 1 hint, APK 66,105,608 bytes, installed on device.
