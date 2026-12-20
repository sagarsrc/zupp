---
title: "launcher baseline implemented"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

```mermaid
graph TD
    A[UX recovery package shipped] --> B[User asks for launcher baseline research]
    B --> C[5 DeepSeek research agents: requirements, Pixel inventory, API map, AOSP blueprint, gap roadmap]
    C --> D[docs/launcher-baseline/01..05]
    D --> E[Lead: workspace models/repo, badges listener, recents, theme, manifest, AppRoot/HomeScreen]
    E --> F[4 DeepSeek agents: Workspace+FolderSheet, ContextMenu+Drawer, Settings sections, Search+AppRepository]
    F --> G[Compile + lint fixes: NewApi monochrome guard, Modifier receiver, LauncherActivityInfo.getIcon]
    G --> H[Device testing finds long-press fires mid-press + pager/empty-cell blocks GestureView]
    H --> I[Fix: release-time long-press everywhere; GestureView.onLongPress; remove HorizontalPager]
    I --> J[Build green, 50/50 tests, lint 0 errors, installed on Pixel 10, flows verified]
```

## What
- Researched Android 17 default-launcher requirements, Pixel Launcher/Launcher3 behaviour, platform
  API map and a phased roadmap → `docs/launcher-baseline/00…05*.md`.
- Implemented the first baseline round on top of the Zupp gesture launcher: multi-page home
  workspace with folders + drag-and-drop + edit mode; app long-press menu (shortcuts, Add to Home
  screen, App info, Uninstall); home long-press menu (Wallpaper & style, Zupp settings, Change home
  app); drawer Recent row, long-press, themed icons, notification dots; search recents + web-search
  row; LauncherApps-based AppRepository with monochrome extraction; wallpaper behind home +
  Pixel Wallpaper & style deep-link + wallpaper-colour dynamic accent; themed icons toggle;
  NotificationListenerService for badge dots with Settings section.

## Key Takeaways
- Compose hit-testing rule learned the hard way: ANY pointerInput node (incl. scrollable or
  empty-cell long-press) over the AndroidView GestureView starves it. Keep empty home areas free of
  Compose pointer nodes; route empty-space long-press through `GestureView.onLongPress`.
- Long-press sheets must open on finger release, not at timeout, or the trailing UP lands on the
  sheet scrim and dismisses it.
- Android 17 CDD: default launcher MUST support third-party app widgets (3.8.2 H-0-1) and in-app
  widget pinning (3.8.1 H-0-1) — widgets are the next required block.
- `install -r` can leave a stale process/renderer serving old code in tests: `am force-stop`
  + `am start` before verifying new UI; the system may show the Home-app resolver after reinstall.
- `AdaptiveIconDrawable.getMonochrome` needs API 33 guard for minSdk 31; `LauncherApps` has no
  `getActivityIcon` (use `LauncherActivityInfo.getIcon(density)`).
- Wallpaper picker: explicit Pixel component
  `com.google.android.apps.wallpaper/com.android.customization.picker.CustomizationPickerActivity`
  for `ACTION_SET_WALLPAPER` opens "Wallpaper and style" directly; generic action shows a chooser.

## Current State
- Repo `/Users/sagar/work/zupp`; uncommitted. Build green: `assembleDebug`, `testDebugUnitTest`
  (50/50), `lintDebug` (0 errors, 7 warnings, 3 hints).
- Installed on Pixel 10 (`66231VDCR000E3`), default HOME, accessibility enabled, notification
  listener granted via adb (`cmd notification allow_listener`).
- Old onboardingComplete=true; workspace seeded with 8 apps + Calendar added via context menu;
  dock: Airbnb, Airtel; bindings: SWIPE_LEFT/HOME_PRESS/ICON_SWIPE_UP → Open Zupp Search.
- Docs: `docs/launcher-baseline/00..05`, finding 04, this checkpoint.

## Issues / Open
- Widgets not implemented yet (CDD-required). Also open: icon packs, work profile/Private Space,
  shortcut pinning, backup UI, transitions, settings search, app picker recents, dock reorder,
  grid size setting, practice preview.
- 7 lint warnings remain (newer-version notices, deprecated BasicTextField/rememberModalBottomSheetState,
  unused HorizontalPager imports in Workspace.kt, etc.) — non-blocking.
- Grid is fixed 4×4; large-screen/landscape tuning pending.

## Next
1. Implement widgets: `AppWidgetHost` wrapper + provider picker (Compose) + bind flow
   (`bindAppWidgetIdIfAllowed` / `ACTION_APPWIDGET_BIND`) + placement on home page + resize/remove
   + pin handling (`requestPinAppWidget`, `ACTION_CONFIRM_PIN_APPWIDGET`). Map in
   `docs/launcher-baseline/03-platform-api-implementation-map.md`.
2. Then: icon packs (ADW appfilter.xml), work profile section, backup/restore UI, transitions.
3. Build cmd: `cd /Users/sagar/work/zupp && export JAVA_HOME=/opt/homebrew/opt/openjdk@21 ANDROID_HOME=$HOME/Library/Android/sdk && ~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle :app:assembleDebug :app:testDebugUnitTest --console=plain`
