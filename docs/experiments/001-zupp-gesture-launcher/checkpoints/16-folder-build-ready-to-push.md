---
title: "Folder build ready to push"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28 07:45 UTC"
---

```mermaid
graph TD
    A[Workspace folder UX research] --> B[Compact modal and scoped removal]
    B --> C[Folder drag and drop refinements]
    C --> D[Match installed Pixel APK]
    D --> E[Export device config and stage signed commit]
```

## What
- Integrated the workspace-folder changes that match the installed v1.0.35 (36) Pixel build: compact folder, Manage apps, scoped Remove from folder, and the subsequent workspace drag/drop and presentation refinements.
- Exported a fresh configuration through Zupp's Save configuration flow into `configs/latest.json` and `configs/archive/zupp-1.0.35.json`.

## Key Takeaways
- Pixel QA caught scrim swipes erroneously closing the folder. The red/green regression and isolated Pixel rerun verified the fix. See [finding](../findings/11-workspace-folder-overlay.md).
- The latest worktree APK and installed APK matched byte-for-byte. The latest worktree test results contain 186 passing tests; lint and release assembly succeeded there.

## Current State
- Experiment 001. The scoped workspace-folder patch from `ux/workspace-folder-tdd` was applied to `main` for the requested signed commit and push. Unrelated local theme/component edits were excluded. The device is already running the matching build.

## Issues
- The snapshot script did not complete the Android file picker reliably; the same official export was completed manually via USB/Wi-Fi adb UI controls, then validated for freshness, format, preference count, and prohibited values. Physical multitouch, TalkBack, and font scaling remain unverified.

## Decisions
- Commit the verified folder build and its snapshot, not unrelated working-tree changes. No tag or GitHub release was requested.

## Inferred Priority
- Verify the published branch before starting the separate Dock/paging work.

## Next
- Run `git status --short` and `git log -1 --show-signature` on `main`. Keep any remaining theme/component work separate. For a future tagged release, follow `AGENTS.md`.
