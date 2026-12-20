# UX Audit 04 — App Drawer & App Discovery

### [P0] Zupp is erased from the drawer and search — no route to Settings or launcher settings
**Impact:** The user cannot find Zupp, open Settings, or leave it as default launcher — exactly the report. Only the 44dp gear on home (`HomeScreen.kt:92`) reaches Settings; searching "zupp" yields "No matching apps".
**Evidence:** `data/AppRepository.kt:16` filters `ownPackage`; `AppRoot.kt` passes only `apps` to the drawer/search; `ZuppSearch.kt:170-187`; `AndroidManifest.xml:45-47` declares Zupp HOME+LAUNCHER, so the stock drawer is also gone.
**Recommendation:** Inject synthetic drawer/search entries: `Zupp` → Settings, `Default launcher` → `PermissionChecker.requestDefaultLauncher`/`ACTION_HOME_SETTINGS`, `Zupp app info` → `ACTION_APPLICATION_DETAILS_SETTINGS`; match "zupp", "settings", "launcher", "home".

### [P0] No "return to stock launcher" action in drawer or Settings
**Impact:** The only exit is OS Settings → Apps → Default home app, which a stranded user won't find. Settings only displays setup status (`SettingsScreen.kt:119-148`); the request helper is wired only from onboarding.
**Evidence:** `PermissionChecker.requestDefaultLauncher` has no caller in `AppDrawer.kt` or `SettingsScreen.kt`.
**Recommendation:** Add a top-of-drawer "Launcher…" row and a Settings "Change default launcher" row calling the existing helper.

### [P1] Drawer reachability depends on dock state and the SWIPE_UP binding
**Impact:** With the dock hidden (`HomeScreen.kt:110-117`) the only affordance is a muted "Tap to open the app drawer" pill; with the dock visible users must guess the "Apps" folder tile opens it. If SWIPE_UP is rebound off `OPEN_APP_DRAWER`, nothing indicates how to reach apps, while "Swipe · double tap · pinch" (`HomeScreen.kt:140`) still advertises gestures.
**Evidence:** `HomeScreen.kt:109-117,140`; `SettingsRepository.kt:148`.
**Recommendation:** Always show a labeled tappable "Apps" entry on home regardless of `dockVisible`/bindings; derive the hint from actual bindings or hide it.

### [P1] Close affordance is a 4dp pill; background taps are swallowed
**Impact:** Dismissal needs the thin top handle or system Back. `DrawerTouchShield` consumes all pointers elsewhere (`AppDrawer.kt:168-179`); drag-down is read only on the 40dp handle (`:182-226`). Tapping empty space does nothing, trapping users who don't know Back works.
**Evidence:** `/tmp/z7.png` — only a dim bar at top center, no close icon beside "124 apps".
**Recommendation:** Visible close (X/chevron) by the count; allow drag-down from any non-app area; ≥56dp handle hit area.

### [P1] Search → Back exits to home, not the drawer; scroll resets
**Impact:** Search replaces `Overlay.DRAWER` with `Overlay.SEARCH`; Back goes to `NONE` (home), losing drawer context. Reopening resets to letter A because `rememberLazyGridState()` lives inside the uncomposed `AppDrawer` (`AppDrawer.kt:105`).
**Evidence:** `AppRoot.kt` `onSearch` and `BackHandler` (`overlay != NONE → overlay = NONE`).
**Recommendation:** Return to drawer on search dismiss; hoist grid state to `AppRoot` (saveable).

### [P2] Alphabet rail is not a scrubber and has sub-touch-target hits
**Impact:** Each letter is clickable with 4×2dp padding and ~10sp text (`AppDrawer.kt:356-385`), ~16dp tall vs 48dp minimum. No drag-scrub, no active-letter highlight, and the rail overlaps the grid edge (`/tmp/z7.png`: 24 tightly stacked letters).
**Evidence:** `AppDrawer.kt:281-299,345-386`.
**Recommendation:** One scrub surface mapping drag-Y to letter, active-letter highlight, dedicated gutter off the grid.

### [P2] Fixed 4 columns ignore device geometry
**Impact:** `GridCells.Fixed(4)` with fixed 56dp icons (`AppDrawer.kt:146,325-329`) stays 4-up in landscape/foldables, wasting width. `minLines = 2` reserves two label lines for every app, inflating the 124-app scroll; 96px icons (`AppRepository.kt:38`) are upscaled and soft.
**Evidence:** `AppDrawer.kt:336-343`; `/tmp/z7.png`.
**Recommendation:** `GridCells.Adaptive(76.dp)`; single-line labels (2-line only when needed); load higher-res icons.

### [P2] No long-press actions and no recents
**Impact:** No App info, Uninstall, or shortcuts on long-press — baseline launcher behavior lost after switching from Pixel Launcher. Search's empty state lists the first 6 alphabetical apps, not recents (`ZuppSearch.kt:171` `apps.take(6)`).
**Evidence:** `DrawerAppCell` exposes only click (`AppDrawer.kt:305-313`).
**Recommendation:** `combinedClickable` long-press menu (App info/Uninstall/Open) and a Recents row/section in the drawer.

## Top 3 fixes
1. **Put Zupp, Settings, and "Default launcher…" in the drawer and search** as pinned entries despite the `ownPackage` filter.
2. **Make the drawer easy to leave/re-enter:** visible close + drag-anywhere dismissal; persistent labeled "Apps" entry on home regardless of dock/bindings; search returns to drawer with scroll preserved.
3. **Launcher-grade drawer:** scrubable/highlighted rail with real hit targets, adaptive columns, long-press actions, and Zupp/Settings shortcut beside the app count.
