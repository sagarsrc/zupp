---
title: "iPhone Spotlight and Zupp navigation"
experiment: 001-zupp-gesture-launcher
created: "2026-12-27"
---

# iPhone Spotlight and Zupp navigation

## Scope
- Reference: Spotlight on iOS 17/18/26 and the in-progress Zupp navigation/search contract.
- Zupp target: Android 17 (API 37), pitch-black UI, minimal Home, no rightmost drawer pane.

## 1. iPhone Spotlight behavior
### Entry, results, and keyboard
- Pull down from the middle of Home (or tap its Search button) to enter Spotlight. The field is
  focused immediately, the keyboard opens, and the search field sits directly above the keyboard.
- An empty query shows **Siri Suggestions** (recent/likely apps and actions), not a blank screen.
- **Top Hit** promotes the primary result: a highlighted/large app icon and name, with likely app
  shortcuts beside it. Examples include **Create Shopping List**, **Open Restaurant**, and
  **Reserve a Table**, commonly shown as compact actions in circular gray bubbles.
- **Suggestions** contains web/search suggestions. An up-right arrow affords opening the suggestion;
  inline completion suggestions can extend the current query instead of immediately leaving Search.
- **Apps** follows with large icon + app-name rows. Results update as the query changes.
- The IME **Go** / arrow action opens the Top Hit directly, avoiding a separate result tap.
- The field's **×** clears only the query and results; it does not dismiss Spotlight or the keyboard.
- Tapping an empty/blurred area dismisses the keyboard while retaining the search surface. Leaving
  through Home (or the platform's back/navigation affordance where available) exits Spotlight.

### Version read-through
- iOS 17 introduced App Shortcuts in the Top Hit and direct actions in results; iOS 18 retains that
  interaction model. iOS 26 retains pull-down Search and Top Hit shortcuts while restyling surfaces
  with Liquid Glass. Zupp should copy the hierarchy and interactions, not the translucent material.
- Exact suggestions vary by app indexing, language, region, Siri settings, and usage history.

## 2. Concrete Zupp mapping (work in progress)
| Input | Zupp surface | Required behavior |
| --- | --- | --- |
| Swipe down on Home | `ZuppSearch` Spotlight overlay | Auto-focus + IME; Top Hit, shortcuts, fuzzy apps, web fallback; bottom search pill. |
| Swipe up on Home | App Drawer bottom sheet | Slide up from the bottom and down on dismiss; not a horizontal-strip destination. |
| Pull down on Groups | Existing Groups inline search | Keep local fuzzy search over folder names/apps; do not open global Spotlight. |

- The strip is only `[Groups] [Home] [extra Home panes…]`. Remove/avoid the old right-extreme App
  Drawer pane; `drawerOpen` owns the bottom-up `AnimatedVisibility` sheet instead.
- **Top Hit card:** best fuzzy app match, highlighted icon/name, and dynamic shortcuts loaded through
  `LauncherApps` (`FLAG_MATCH_DYNAMIC`, `FLAG_MATCH_MANIFEST`, `FLAG_MATCH_PINNED`). Shortcut taps
  deep-link into the app; remaining matches use large icon + name rows, with web search as fallback.
- **Bottom pill:** stays above the IME and contains the query, **×** clear, and **Open** chip;
  `ImeAction.Go` and Open launch the Top Hit. Clear resets results without closing the overlay.
- Empty query uses recents/quick-launch apps as Zupp's local equivalent of Siri Suggestions. Empty-
  area tap hides the IME; Back/Home close the overlay according to the IME-first policy below.
- Main touchpoints: `ui/search/ZuppSearch.kt`, `ui/app/AppRoot.kt`, `data/ShortcutRepository.kt`,
  `ui/home/HomeGestureLayer.kt`, `ui/home/AppLibraryPage.kt`, and `data/SettingsRepository.kt`.

### Security consistency finding
- `AppActions.launchApp()` checks `BankingApps.isProtectedPackage()` and calls
  `PermissionChecker.pauseAccessibility()` **before** launch. `AppActions.launchShortcut()` currently
  omits that guard before both `startShortcut()` and the `getShortcutIntent()` fallback.
- `AppRoot.launchShortcut()` duplicates the guard for UI-originated shortcut launches, but
  `ActionExecutor` sends gesture-bound `LAUNCH_SHORTCUT` actions directly to `AppActions`; protection
  is therefore not consistent across entry points. Centralize the banking guard inside
  `AppActions.launchShortcut()` rather than relying on each caller.

## 3. Android edge cases and mitigations
| Risk | Practical mitigation |
| --- | --- |
| IME consumes first Back | Expect first Back to hide the keyboard without reaching Compose `BackHandler`; second Back closes Search. Do not also close the overlay in an IME-only callback. Verify predictive Back and physical Home separately. |
| Pill hidden by keyboard | Keep `android:windowSoftInputMode="adjustResize"`; put the pill inside the root `safeDrawingPadding().imePadding()` layout. Avoid parent/child inset double-counting; test gesture and 3-button navigation. |
| Shortcut IPC jank | Run `LauncherApps.getShortcuts()` and badged-icon decoding on `Dispatchers.IO`, then publish atomically. Cancel/ignore stale query results; query only the Top Hit package, not every app per keystroke. Shortcut-host access can disappear when default Home changes, so fail empty. |
| LazyGrid / icon gesture conflicts | Observe in the Initial pass and consume only after a committed vertical gesture. Preserve vertical list scrolling and long-press icon/folder drags; use directional dominance, movement/time guards, and release thresholds rather than intercepting every down/move. |
| Pointer-dispatcher ANR | Never early-return from `awaitEachGesture` while a pointer is active. Keep awaiting until all pointers lift; disable tracking with state instead. Do not use `withTimeoutOrNull` inside `awaitPointerEventScope`. |
| Overlay/navigation races | Opening Search closes the drawer/folder; opening the drawer closes Search. Reset transient overlays on app launch/`ON_STOP` so returning Home cannot restore stale UI. |
| Default-binding migrations | Use one-shot versioned flags (existing examples: `rotation_seeded_v1`, `swipe_up_cleared_v1`). Replace a binding only when it exactly equals the known old default; preserve custom actions and deliberate unbindings—never rerun blanket `writeDefaults()` for an upgrade. |

## Device acceptance checklist
- Home down opens Search with IME and visible bottom pill; Go/Open launches Top Hit; × only clears.
- Top Hit shortcuts open correctly, including a banking-app shortcut with Accessibility paused first.
- Home up animates the drawer from bottom; horizontal swipes never navigate to a drawer pane.
- Groups down still opens inline Groups search; drawer/grid flings and workspace icon drags do not
  accidentally trigger Home gestures.
- First Back hides IME, next Back exits; empty-area tap only hides IME; no ANR during gesture spam.

## Sources
- Apple, [Search with Spotlight on iPhone](https://support.apple.com/guide/iphone/iph3c511548/ios).
- Apple WWDC23, [Design Shortcuts for Spotlight](https://developer.apple.com/videos/play/wwdc2023/10193/).
- Apple, [iOS 26 feature list](https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf).
- Android, [`LauncherApps`](https://developer.android.com/reference/android/content/pm/LauncherApps) and
  [Compose `imePadding`](https://developer.android.com/reference/kotlin/androidx/compose/foundation/layout/package-summary#imePadding).
