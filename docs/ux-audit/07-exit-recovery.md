# Exit, Recovery & System Integration Audit

Zupp holds the HOME role on Pixel 10/Android 17 with no discoverable way to open it as an app or hand the role back to stock Android.

### [P0] Zupp is missing from its own app drawer; no alternative entry point
**Impact:** Matches the report: as default, Pixel Launcher's drawer is gone and Zupp's own drawer filters out Zupp. `LAUNCHER` is dead in the only state that matters.
**Evidence:** `data/AppRepository.kt:17` (`.filter { it.packageName != ownPackage }`); `AndroidManifest.xml:46-50`; `/tmp/z7.png` (no Zupp tile); `/tmp/z6.png` (sole entry = 20dp gear).
**Recommendation:** Remove the self-filter, or pin synthetic "Zupp Settings"/"Zupp" entries atop drawer/search. Keep LAUNCHER so non-default users can open Zupp as an app.

### [P0] No exit, no "restore previous launcher", role request is one-way
**Impact:** Returning to stock home requires knowing Android's Settings → Apps → Default home app path, which Zupp never states. No `ACTION_HOME_SETTINGS` or `ACTION_APPLICATION_DETAILS_SETTINGS` is reachable from UI.
**Evidence:** `ui/settings/SettingsScreen.kt:85-133`; `ui/onboarding/OnboardingScreen.kt:115-137`; `actions/PermissionChecker.kt:86-96`.
**Recommendation:** Settings → "System": **Change default launcher** (`ACTION_HOME_SETTINGS`), **App info** (`ACTION_APPLICATION_DETAILS_SETTINGS`), **Accessibility settings**. When `isDefaultLauncher == false`, show a home banner: "Not the default home app — Set Zupp as default / Open Android home settings".

### [P1] Onboarding never discloses how to leave
**Impact:** Users replace the system home screen without informed consent; Ready shows only green checks and first-run Back is swallowed.
**Evidence:** `/tmp/z3.png`–`/tmp/z5.png`; `OnboardingScreen.kt:139-163`; `AppRoot.kt:229-243`.
**Recommendation:** Add one line on Default launcher and Ready: "To switch back: Android Settings → Apps → Default apps → Home app." Add "Use another launcher" text button → `ACTION_HOME_SETTINGS` on Ready.

### [P1] No recovery if Zupp strands the user
**Impact:** Reset clears bindings only — not dock or onboarding. If a bound gesture hijacks gear/Back, there is no escape hatch.
**Evidence:** `SettingsScreen.kt:290-347`, `AppRoot.kt:274` (resetBindings only); `MainActivity.kt:48-54` (Back consumed at root); `HomeScreen.kt:95-103` (gear is sole settings surface).
**Recommendation:** Reset options: "Reset all settings (gestures, dock, onboarding)" and "Reset and return to Android launcher". Add hard-coded long-press on ZUPP wordmark → Settings; mention it in onboarding.

### [P1] Setup status card misreports held roles
**Impact:** Screenshot shows both "Needs setup" while Zupp is default with accessibility on — the only system-state display is untrustworthy.
**Evidence:** `/tmp/z12.png`; `SettingsScreen.kt:97-124`; `PermissionChecker.kt:37-55` (returns `false` from `isRoleHeld` without falling back to `resolveActivity`; `AppRoot.kt:167-176` refreshes only on `ON_RESUME`).
**Recommendation:** Fall back to `resolveActivity(MATCH_DEFAULT_ONLY)` whenever `isRoleHeld` is false; refresh on every screen entry; add a "Re-check" tap target.

### [P2] `excludeFromRecents` plus consumed Back hides Zupp as an app
**Impact:** When not default, Zupp opens but never appears in Recents; Back does nothing, so exit needs Home.
**Evidence:** `AndroidManifest.xml:36-50`; `MainActivity.kt:48-54`.
**Recommendation:** Drop `excludeFromRecents` when not holding the role (set dynamically in `MainActivity`), and show the non-default banner.

### [P2] No direct path to Android Settings
**Impact:** Changing Wi-Fi, language, or launcher defaults requires the notification-shade path.
**Evidence:** `/tmp/z7.png`; `AppRepository.kt:29-36` (LAUNCHER apps only).
**Recommendation:** Pin "Android Settings" at the top of the drawer and add a Settings row → `Settings.ACTION_SETTINGS`.

### [P3] Gear affordance is small, muted, unlabeled
**Evidence:** `HomeScreen.kt:95-103`; `/tmp/z6.png` — muted 24dp glyph near status bar, ~48dp target.
**Recommendation:** Raise contrast, add first-run hint, and offer wordmark long-press as redundant entry.

## Top 3 fixes
1. **Restore Zupp in its drawer/search** — drop the self-filter in `AppRepository.loadApps()`.
2. **Add Settings → System recovery buttons + non-default banner** — Change default launcher (`ACTION_HOME_SETTINGS`), App info (`ACTION_APPLICATION_DETAILS_SETTINGS`), Accessibility settings.
3. **Disclose the revert path and harden reset** — onboarding copy naming Android's default-home-app setting, plus "Reset everything / Return to Android launcher".
