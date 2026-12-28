---
title: "Folder overlay verified"
experiment: 001-zupp-gesture-launcher
created: "2026-12-28 04:18 UTC"
---

```mermaid
graph TD
    A[Full-screen workspace folder] --> B[Compact modal and regression tests]
    B --> C[Pixel revealed scrim swipe bug]
    C --> D[Red then green swipe guard]
    D --> E[Pixel rerun passed]
```

## What
- Implemented and tested the first UX slice with four sequential or independent DeepSeek 1214 High collaborators; see [finding](../findings/11-workspace-folder-overlay.md).

## Key Takeaways
- A transparent modal scrim can still misread a drag as a tap. The fix keeps actual tap dismissal and rejects movements beyond touch slop or more than one pointer.

## Current State
- Implementation is uncommitted in Paseo worktree `~/.paseo/worktrees/391w8dm6/workspace-folder-tdd`, branch `ux/workspace-folder-tdd`, based on `fd65dee`. Main application code is unchanged. Final local Gradle gate passed (175 tests, lint, release assembly). No release or version bump.

## Issues
- Physical multitouch, TalkBack and font-scale coverage remain open. The final Pixel run used an isolated test package and then removed it; the production package is not running this build.

## Decisions
- Do not change Groups, Dock, Drawer, pager, widgets, or Home role for this slice. Keep Home visible rather than mimicking iOS blur.

## Inferred Priority
- Coordinate integration of this verified slice before undertaking Home paging or Dock changes.

## Next
- Run `git -C "$HOME/.paseo/worktrees/391w8dm6/workspace-folder-tdd" status --short` and compare the folder/build files against current main before integrating; preserve parallel work. For a release, follow `AGENTS.md`, including version bump, Pixel verification, config snapshot and signed release rules.
