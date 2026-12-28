---
title: "Visual UX refresh: glass chrome, readable wallpaper scrims, compact groups"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28 07:22 UTC"
---

Uncommitted visual pass on the launcher surfaces (no gesture/action/state logic changed), verified on Pixel 10 in light and dark system themes.

- **Theme-aware wallpaper scrims**: `ZuppBackground` now washes the real wallpaper with deep black on dark themes and frosted cream on light themes, plus soft top/bottom veils. Previously the flat black scrim produced dark-on-dark unreadable text (Groups header, chips) in light mode. Label drop shadows are now dark-theme only.
- **Shared chrome**: added `GlassIconButton` and `ZuppChip`; `GlassCard` has an opaque subtle gradient (no brown transparency over wallpaper) and a light-theme shadow. Refined palette, radius and type scale tokens; `ZuppTopBar` uses headline sizing.
- **Home**: frosted dock capsule, glass gear, glass page-indicator capsule (no stray dot sliver), `Edit` as a proper chip with pencil icon, styled edit chrome chips.
- **Groups**: larger `Groups` heading, `Edit`/`Done`/section chips, 3-column cards with 28dp icon previews, 13sp single-line folder names (fixes `Communicatio n` wrap), 106dp card height, glass close buttons.
- **Drawer**: top grabber handle, glass search row buttons, wider gutters, clearer letter headers, refined app cell spacing.
- **Spotlight search**: stronger section headers, opaque search pill, tighter top-hit card and suggestion rhythm.
- Verified with `:app:testDebugUnitTest :app:lintDebug :app:assembleRelease` (all pass); release APK installed over v1.0.35 on Pixel 10 without data loss. No version bump or commit made.
- The verified workspace-folder worktree slice (checkpoint 15 / branch `ux/workspace-folder-tdd`) was left untouched and is still pending integration.
