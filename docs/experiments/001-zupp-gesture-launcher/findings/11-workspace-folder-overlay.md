---
title: "Workspace folder overlay"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28 04:18 UTC"
---

Workspace folders now use a compact, opaque Compose dialog over a dark scrim and the unchanged Home panel. Existing folder actions, Android Back, and close-on-launch remain. Groups and normal paging did not change.

- Test-first implementation: the original full-screen presentation failed the modal regression tests. Pixel QA then found a separate bug: a horizontal scrim swipe dismissed the new dialog. A focused Compose/Robolectric test reproduced it (red); requiring one touch to stay within touch slop fixed it (green).
- Final build: `:app:testDebugUnitTest :app:lintDebug :app:assembleRelease` passed, 175 unit tests including five workspace-folder regressions.
- Pixel 10: isolated debug package with seeded folder verified compact render, Back, outside tap, horizontal/vertical scrim swipes, nested Add apps and long-press actions, and app launch/return via Android Back. Both scrim swipes left the folder open in the final build; nested flows and app return were exercised in the preceding build and the swipe fix did not modify them. No physical multitouch, TalkBack, or alternate font-scale verification.
- The QA package was removed. At the end of that run the regular install still had its original APK and Home role. No personal screenshot or device identifier was added to the repo.

## Local Pixel update: v1.0.35 (36)

Added an explicit **Remove from folder** long-press action for workspace folder apps. It updates only the open folder's membership instead of calling the global **Remove from Home screen** action. Renamed the membership picker and controls to **Manage apps**. The label regression failed before the rename and passed after it; all 176 tests, lint, and release assembly passed. Installed v1.0.35 over the existing production package on Pixel 10 without clearing data; Android reported the new version and launched MainActivity successfully. The new removal action was not exercised on the user's real layout. No commit, tag, or public release was made.
