# UX Audit — First-run, Zero State & Discoverability

### [P0] Zupp is absent from its own drawer and has no self-entry
Default launcher replaces Pixel Launcher's drawer, then Zupp filters itself out of the only app list the user can reach. `AppRepository.loadApps()` drops `ownPackage` (`data/AppRepository.kt:15`), `MainActivity` is `excludeFromRecents` (`AndroidManifest.xml:36`), and `LAUNCHER` is fused into the same HOME filter (`AndroidManifest.xml:47`) — so there is no launcher icon, no recents card, no drawer row. After onboarding the only Zupp surface is the 24dp gear.
**Recommendation:** inject a synthetic pinned "Zupp" tile/app row (settings + app info) that is always present in the drawer, or add a dock/hint entry. Do not rely on the system app list.

### [P0] No visible route to switch back to the stock launcher
Settings "Setup" card is one `GlassCard` whose only action is `onOpenOnboarding` (`SettingsScreen.kt:124`); the two `SetupStatusRow`s are not individually actionable. There is no "Change default launcher / Switch back to Pixel Launcher" row, no `ACTION_HOME_SETTINGS` shortcut, and no "App info" link. A user trying to escape must guess Android Settings → Apps → Default apps, outside Zupp entirely.
**Recommendation:** make each setup row tap-and-act (`requestDefaultLauncher`, accessibility settings), add an explicit "Switch default launcher" and "App info" row in Setup, and surface it while `setupComplete == false`.

### [P0] "Skip for now" drops the user into a dead launcher
`PermissionPage` shows "Skip for now" (`OnboardingScreen.kt:187`) with no record of the skip, and page 4's "Start using Zupp" always calls `onDone` (`:122`). Skipping the default-launcher request lands on Zupp Home while Pixel Launcher still owns Home; pressing Home returns to Pixel Launcher and Zupp appears to have vanished. Skipping accessibility silently disables notifications/recents/lock defaults, and page 4 copy says "finish setup later in Zupp settings" (`:129`) without naming the gear, whose position is never taught.
**Recommendation:** block or strongly warn on completion if the Home role isn't held ("Zupp won't be your home screen until it's default"), and if skipped, show a persistent home banner with a one-tap "Set as launcher" action.

### [P1] First home screen gives no task cue
After onboarding, home shows ZUPP wordmark, clock, date, and the cryptic "Swipe · double tap · pinch" (`HomeScreen.kt:148`). It never says swipe up = apps. The gear is `IconButton` using `ZuppColors.Muted` tint (`:92-96`) — low contrast, unlabeled visually, top-right, identical weight to decoration. Nothing points to settings or pinning apps.
**Recommendation:** change the hint to "Swipe up for apps · Pinch for settings", give the gear a filled/labeled affordance, and show a one-time dismissible coach-mark overlay on first Home (tap Apps, swipe up, gear).

### [P1] Dock zero state looks broken
Default `dockVisible = true` with empty `dockPackages` renders "Apps" plus four dashed empty squares (`HomeScreen.kt:181,197`) with no label, no tap target, and no explanation (`/tmp/z6.png`). New users read four dashed boxes as missing/failed icons; the only way to fill them is Settings → Dock apps, unmentioned.
**Recommendation:** make empty slots tappable to open the Dock editor, label them ("Pin apps") or show a single "Pin up to 4 apps" call to action, and auto-seed a sensible default dock.

### [P2] Drawer empty/error state has no recovery
If app loading fails or returns empty, the drawer shows "No apps found / No launchable apps are available" (`AppDrawer.kt:168`) with no retry and no settings entry, leaving the user stranded on home with no apps.
**Recommendation:** add "Retry" and "Open Zupp settings" actions to the empty state.

### [P2] Onboarding resets with no back/skip escalation
Back is swallowed during first-run onboarding (`AppRoot.kt` BackHandler), and Set-as-default uses `startActivityForResult` without observing the result — the Ready page can show stale "Off" until a resume refresh. Returning from the role prompt is fine, but skipping ahead leaves no persistent "setup incomplete" signal on Home.
**Recommendation:** reflect role result immediately, and show a compact "Finish setup" pill on Home while either role/permission is missing.

## Top 3 fixes
1. Surface Zupp inside its own drawer and Settings (App info + switch-default-launcher) so the app is always findable and exitable.
2. Stop letting "Skip for now" complete onboarding into a non-default launcher; add a persistent Home banner with one-tap Set-as-launcher.
3. Replace the vague home hint and dashed dock with a first-run coach-mark, actionable settings gear, and tappable "Pin apps" empty slots.
