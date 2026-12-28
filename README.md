# Zupp

Zupp is a gesture launcher for Android 17 (API 37), minSdk 31. Swipe up to browse apps, pinch in to change settings, or bind a gesture to an app or shortcut you use every day. The home screen leaves room for gestures with a clock, date, settings button and optional dock.

## Features

**Gesture layer (Zupp's moat)**
- Assign any of 11 actions to 13 home-screen gestures and four extra inputs (icon swipe up/down, folder swipe, Home press).
- Try the 13 gesture types in **Settings → Gesture practice**; every gesture gives feedback (snackbar + optional haptics), unbound ones offer **Assign**, accessibility actions offer **Enable**.
- Toggle haptic feedback, hide the dock or reset gesture bindings to their defaults.

**Launcher baseline (pane model)**
- Panes, left → right: **Groups** · **Home** (always decluttered) · optional extra panes. There is **no extreme-right App Drawer pane** — unbound SWIPE_LEFT/SWIPE_RIGHT move between Groups and Home/extra panes only.
- **Groups pane**: 12 default sections (AI & Agents, Communication, Social, Media, Productivity, Shopping, Payments, Food & Travel, Health, Games, Utilities, Other) built from app categories; **Edit sections → ＋ Section** to add your own; open a section and **long-press an app → Move to…** to choose its section (persisted overrides). Pull down inside Groups opens Groups search.
- **Home pane**: decluttered workspace + settings gear + stock quick-launch dock. **Swipe up** slides the **App Drawer** up from the bottom (slide-down/Back/Home or close button dismisses). **Swipe down** opens **iPhone-style Spotlight search** (Zupp Search). Long-press empty home: Add a pane, Wallpaper & style, Wallpaper backdrop, Zupp settings, Change home app.
- **Spotlight search (`ZuppSearch`)**: dark dimmed overlay, keyboard auto-open, **Top Hit** card (top match + app shortcuts or next matches), cross-app **Shortcuts** section (search inside all apps' shortcuts), **Suggestions** (web search with ↗ + inline query completion), **Apps** list, **Settings** deep links, inline **calculator + unit conversion** card (tap to copy), and **query → app memory** that learns your chosen app per query. Floating bottom search pill sits above the keyboard (magnifier, `Open` hint chip, `×` clear button, IME Go arrow launches Top Hit). Pull down with empty query shows suggested apps. Home behind search never squeezes on keyboard open.
- **App Drawer (bottom-up sheet)**: stock-style 4-app Suggested row above a divider, A–Z grid, drag-scrub rail, search pill, close button, long-press menu, notification dots. **Hold an app for a moment and drag it out** to drop it onto a Home pane cell (Home reveals under the drag with a drop-cell highlight); release to place it.
- **App long-press menu** (anywhere): app shortcuts, **Add to Home screen**, **App info**, **Uninstall**.
- **Personalization**: **Adaptive appearance** — tri-state **Theme** (`System` / `Dark` / `Light`), **Accent colour** (`System` Material You / `Wallpaper` / `Zupp` classic lime), **Themed icons** (`System` / `On` / `Off`), and **Spotlight background opacity** / **App drawer background opacity** sliders with an **Auto** chip that resets to system+wallpaper adaptive opacity. **Wallpaper backdrop** (opt-in toggle to show the Android wallpaper behind Home + dimness and label-shadow sliders), **Wallpaper & style** deep-link (Pixel picker direct), **Logo-only Home icons** (opt-in toggle — no text below Home icons/folders or dock icons; also toggleable from the Home edit bar `Hide labels`/`Show labels`). **Backup & restore** saves/restores every appearance setting including theme/accent/opacity, wallpaper, label shadow and logo-only Home (`zupp_prefs` typed JSON).
- **Notifications**: optional **Notification dots** via a `NotificationListenerService` that only counts notifications per package.
- **System**: LauncherApps-based app list, monochrome icon extraction, recovery rows (Change home app, Android settings, App info), setup banner when Zupp isn't the default home app.

## Gestures and defaults

Tap the gear on Home, select an input and choose an action. Choose **Not set** to clear it. For a double tap + swipe, tap once and start the swipe on the second touch.

| Input | Default action | Assignable action |
| --- | --- | --- |
| Swipe up | Open app drawer | Any of 11 |
| Swipe down | Open Zupp Search | Any of 11 |
| Swipe left | Not set | Any of 11 |
| Swipe right | Not set | Any of 11 |
| Double tap | Lock screen | Any of 11 |
| Double tap + swipe up | Open recent apps | Any of 11 |
| Double tap + swipe down | Open assistant | Any of 11 |
| Two-finger swipe up | Open Zupp Search | Any of 11 |
| Two-finger swipe down | Expand Quick Settings | Any of 11 |
| Pinch in | Open Zupp settings | Any of 11 |
| Pinch out | Not set | Any of 11 |
| Clockwise rotation | Not set | Any of 11 |
| Counterclockwise rotation | Not set | Any of 11 |
| Swipe up on icon | Not set | Any of 11 |
| Swipe down on icon | Not set | Any of 11 |
| Swipe on folder | Not set | Any of 11 |
| Home button | Not set | Any of 11 |

Start the first 13 gestures on empty home-screen space. App icons in the dock have separate up and down bindings shared across apps; the app drawer scrolls normally and opens apps on tap. Swiping on the **Apps** folder (in any direction past 16 dp) uses the single folder binding; tapping the folder opens the drawer. The Home press is detected via `MainActivity.onNewIntent` only while Zupp is already foreground on Home; pressing Home from another app simply returns to Zupp.

## Actions

All 11 actions are listed in the picker:

- **Apps** — Launch app, Launch app shortcut. Choose the target when assigning the action.
- **Zupp** — Open app drawer, Open Zupp Search, Open Zupp settings, Toggle the dock.
- **Accessibility required** — Expand notifications, Expand Quick Settings, Open recent apps, Lock screen. These use `ZuppAccessibilityService`; the remaining actions never touch the service.
- **Assistant** — Open assistant uses Android's assist intent and needs an available assistant.

## Build

Requirements: JDK 21, Android SDK Platform 37.2 (android-37.2), Android SDK Platform-Tools, and Gradle 9.9.4. The repository does not commit a Gradle wrapper, so use a local Gradle 9.9.4 install or the cached distribution path below. From the repository root on macOS with Homebrew:

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_HOME=$HOME/Library/Android/sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"

GRADLE=~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle
"$GRADLE" :app:assembleDebug :app:testDebugUnitTest --console=plain
```

If Gradle 9.9.4 is installed on your `PATH`, `gradle :app:assembleDebug :app:testDebugUnitTest --console=plain` is equivalent.

## Verification

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_HOME=$HOME/Library/Android/sdk
GRADLE=~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle
"$GRADLE" :app:assembleDebug :app:testDebugUnitTest --console=plain
```

Current results:

- `:app:testDebugUnitTest` — **49 unit tests across 4 classes, all passing**: `GestureEngineTest` (35), `ActionCodecTest` (6), `DefaultBindingsTest` (2), `ModelContractTest` (6).
- `:app:assembleDebug` — builds successfully; debug APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Install and set up

Connect an authorized device or start an emulator running Android 12 (API 31) or later.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Open Zupp and choose **Set Zupp as default launcher** during setup. To assign the Home role from ADB instead, run:

```sh
adb shell cmd role add-role-holder android.app.role.HOME com.zupp.gestures
```

Accessibility is optional. Choose **Enable accessibility actions** during setup for the four system actions listed above. The service performs Android global actions without reading screen content.

Warning: the ADB commands below are intended for a clean test device only. **The first command replaces the entire `enabled_accessibility_services` list**, which disables any other accessibility service already enabled on the device. On a real device, prefer **Settings → Accessibility → Zupp** or append the component to the existing value instead of overwriting it.

```sh
adb shell settings put secure enabled_accessibility_services com.zupp.gestures/com.zupp.gestures.service.ZuppAccessibilityService
adb shell settings put secure accessibility_enabled 1
```

Press Home and swipe up to open the drawer. Pinch in to check setup status or change a binding.

## Architecture

`GestureView` → `GestureEngine` → binding lookup → `ActionExecutor` → `ZuppAccessibilityService` (only for the four accessibility actions).

`GestureView` converts Android touch events into `TouchSample` frames. The pure Kotlin `GestureEngine` (no `android.*`, no clocks or timers) returns a `GestureId`. The launcher looks up its `ActionSpec` in `SettingsRepository` and dispatches it through `ActionExecutor`. App launches, shortcuts, launcher callbacks and the assistant bypass the service.

Icon and folder swipes come from Compose touch handlers (`iconSwipeTarget`). Pressing Home while already on Home delivers a new Home intent to `MainActivity.onNewIntent`. These four extra inputs use the same binding lookup and dispatcher.

### Project layout

Under [app/src/main/kotlin/com/zupp/gestures](app/src/main/kotlin/com/zupp/gestures):

| Path | Responsibility |
| --- | --- |
| `MainActivity.kt`, `ZuppApp.kt` | Android entry point, HOME intent handling and app-level setup |
| `ui/app/AppRoot.kt` | Navigation, overlays, permission polling and gesture routing |
| `core/model/` | `GestureId`, `ActionType`, `ActionSpec` and `ActionCodec` |
| `core/gesture/` | Touch sample contract, `GestureEngine`, `GestureView` |
| `data/` | `SettingsRepository`, `WorkspaceRepository` (pages/folders), `AppRepository` (LauncherApps + monochrome icons), `ShortcutRepository`, `RecentAppsRepository`, `NotificationBadges` |
| `actions/` | `ActionExecutor`, `AppActions`, `ZuppActions`, `SystemActions`, `PermissionChecker` |
| `service/` | `ZuppAccessibilityService` (global actions), `ZuppNotificationListener` (badge counts only) |
| `ui/` | `home` (Workspace, FolderSheet, HomeScreen, AppContextMenu, HomeMenuSheet, AppTile/FolderTile), `drawer`, `search`, `settings` (+ pickers), `onboarding`, `testpad`, `theme`, `components` |

[JVM tests](app/src/test/kotlin/com/zupp/gestures) cover gesture recognition, action encoding, default bindings and model contracts: `GestureEngineTest`, `ActionCodecTest`, `DefaultBindingsTest`, `ModelContractTest`.

## Launcher baseline research

`docs/launcher-baseline/` contains the default-launcher baseline: Android 17 requirements
(`01`), Pixel Launcher / Launcher3 feature inventory (`02`), platform API map (`03`), AOSP
Launcher3 blueprint (`04`), gap analysis + roadmap (`05`), and this round's implementation
status (`00`). The UX audit that preceded it lives in `docs/ux-audit/`.

## Known limits

- Set Zupp as the default launcher for normal gesture use. Home-screen gestures only fire on Zupp's home screen and cannot control other apps globally.
- The shortcut picker needs the Home role (`LauncherApps`) and can only show shortcuts that apps expose.
- Slides are switched by swiping left/right while SWIPE_LEFT/SWIPE_RIGHT are unbound (navigation swipes must start on non-interactive areas: clock/hint, text or gaps). When those gestures are bound to actions, use page dots/Edit and the Home chip on Today/App Library instead.
- Widgets, icon packs, work-profile sections, backup/restore UI and screen transitions are not implemented yet (see `docs/launcher-baseline/00-implementation-status.md`).
- The Home button input only fires when Home is pressed while Zupp is already foreground on Home; it is not a global hardware-key hook.
- System actions (notifications, Quick Settings, recents, lock screen) require the accessibility service to be enabled; without it those bindings do nothing.
