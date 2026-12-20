---
title: "pane model and ui polish"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

```mermaid
graph TD
    A[Stock layout + slide pages shipped] --> B[User redefines panes: Groups | Home | extras | Drawer]
    B --> C[AppSectionRepository: overrides + custom sections]
    C --> D[Groups pane: 12 categories, 3x4 compact cards, move-to-section dialog, add/remove sections]
    D --> E[Clean-home migration; dock loses Apps logo; Workspace indicator removed]
    E --> F[AppRoot pane axis 0=Groups, 1..n=pages, n+1=Drawer; SWIPE_LEFT/RIGHT page turn]
    F --> G[Today page deleted; drawer becomes rightmost pane; FOLDER_SWIPE on pane folders]
    G --> H[Device tests + fixes: custom empty section skipped; move dialog scroll; indicator overlap]
    H --> I[Padding/margin pass: 20dp gutters, centered dots + trailing Edit, 124dp cards, 1-line dock labels]
    I --> J[Verified live on Pixel 10; build green 50/50 tests lint 0 errors]
```

## What
- Rebuilt the pane model as requested: **Groups (leftmost) ← Home (center, decluttered) + optional
  extra panes → App Drawer (rightmost)**.
- Groups pane is an editable section library: 12 default sections (AI & Agents, Communication,
  Social, Media, Productivity, Shopping, Payments, Food & Travel, Health, Games, Utilities, Other),
  create custom sections, long-press an app in a section to move it anywhere (persisted overrides).
- Home pane cleared (decluttered); dock keeps stock apps only (Phone, Messages, Chrome, Camera) —
  Apps folder logo removed; swipe up opens the App Drawer pane.
- Thin pane indicator (centred dots + trailing Edit; Edit reveals ＋ Pane / Remove on the left);
  hidden on the extreme panes.
- Today page (Apple-style) removed; no Google News/Discover.
- Padding/margin polish across Home, Groups, indicator and dock.

## Key Takeaways
- Compose hit-test rule still governs navigation: swipes must start on non-interactive areas
  (clock/hint text, headers, card gaps).
- `cappedGroups` must prioritise custom sections inside the 12-card budget; empty custom sections
  need `grouped[name].orEmpty()` in `StockLayouts.appLibraryGroups` (was `?: continue`).
- Move-to-section dialog needs `verticalScroll` (14 options exceed 420dp).
- `AppSectionRepository` stores newline-separated `package=Section` and `app_custom_sections_v1`.

## Current State
- Repo `/Users/sagar/work/zupp`, uncommitted. Build green: `assembleDebug`, `testDebugUnitTest`
  (50/50), `lintDebug` (0 errors, 12 warnings, 3 hints). Installed on Pixel 10
  (`66231VDCR000E3`), Zupp default HOME, accessibility + notification listener granted.
- Device workspace: 1 empty home pane (`page-0e54d59f`), stock dock, section "Favourites" with
  ChatGPT moved there (override `com.openai.chatgpt=Favourites`).
- Docs: finding 06, this checkpoint; earlier findings 01–05 / checkpoints 01–04.

## Issues
- Groups default 12-section cap: adding more than 12 requires deleting custom sections/built-ins
  are merged into Other.
- Category classification is keyword heuristics; Other holds 57 apps.
- `Workspace.kt` still has an unused `FlowRow` import and `onStockLayout` legacy functions
  (`stockHomePages`) — harmless, cleanup later.
- If SWIPE_LEFT/RIGHT are bound to actions, pane navigation relies on the indicator/Home chip only.

## Next
1. Widgets (AppWidgetHost + picker + bind/resize/remove + pin) — the remaining CDD-mandatory
   baseline feature (`docs/launcher-baseline/03-platform-api-implementation-map.md`).
2. Optional: drag-to-reorder sections, section icons, drag apps between sections from the Groups
   pane itself, app drawer pane swipe-back from non-grid areas.
