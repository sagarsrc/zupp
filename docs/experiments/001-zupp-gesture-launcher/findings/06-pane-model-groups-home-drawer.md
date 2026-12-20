---
title: "Pane model groups home drawer"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# Pane model: Groups ← Home → extra panes → App Drawer, plus padding/margin polish

## User requirements (verbatim intent)
- One **central pane** = home, always completely decluttered.
- **Left pane** = app groups that are frequently accessed, with sections like Communication,
  Payments etc.; default folders/sections based on the stock launcher; user can choose which
  app falls in which section.
- **Extreme right pane** = app drawer.
- More panes can be added in between (between Home and the drawer).
- A **thin indicator** showing which pane you're on; extremes are obvious from their UI.
- No widgets yet; keep home clean.
- Remove the dedicated **Apps logo** folder tile from the lower quick-launch dock; swipe up on
  home opens the app drawer.
- UI polish: fix padding and margins.

## What was built
### Pane axis (left → right)
`Groups (pane 0) · Home + optional extra panes (1..n) · App Drawer (n+1)`
- Unbound `SWIPE_LEFT` increases pane, unbound `SWIPE_RIGHT` decreases pane (bound gestures still
  run their action). `Home` chip on Groups; `X`/Back from the Drawer pane → Home;
  `Back` from any non-home pane → Home; physical Home → Home pane first, `HOME_PRESS` only when
  already on the Home pane.
- Extra panes: **Edit** (trailing edge of the indicator) → `＋ Pane` / `Remove`; long-press empty
  Home → "Add a pane". New panes are empty 4×5 workspaces (drag/drop, folders, Add to Home screen
  still work there).
- App Drawer is now the rightmost pane (rendered when `pane == pages.size + 1`); swipe-up on Home
  still opens it (`SWIPE_UP → Open app drawer`); close X returns to Home.

### Left pane — Groups (`ui/home/AppLibraryPage.kt`)
- 12 default sections from `StockLayouts`: AI & Agents, Communication, Social, Media,
  Productivity, Shopping, Payments, Food & Travel, Health, Games, Utilities, Other.
  Stock launcher's "Agents" folder apps (Termius, Tailscale, Paseo, ChatGPT, Kimi) land in AI & Agents.
- **Edit sections** chip → `＋ Section` (creates a custom, initially empty section).
  Custom sections are always kept inside the 12-card grid (built-in overflow merges into Other).
  Custom sections get a red × remove button (apps fall back to automatic grouping).
- Open a section → bottom sheet of its apps; **long-press an app → "Move <app> to…"** dialog with
  Automatic + every section (scrollable); choice stored as a per-package override
  (`AppSectionRepository`, prefs `app_section_overrides_v1`, `app_custom_sections_v1`).

### Centre pane — Home (`HomeScreen` + `Workspace`)
- `WorkspaceRepository.applyCleanHome()` migration (`workspace_home_clean_v1`) clears page 0 →
  decluttered Home: clock, date, hint, pane indicator, dock. No app grid, no empty-state text.
- Stock dock kept: Phone, Messages, Chrome, Camera (evenly spread, single-line labels) — **no Apps
  folder tile** in the dock. `FOLDER_SWIPE` now triggers on folder tiles inside panes
  (Workspace folder tiles emit FOLDER_SWIPE; dock has no folder tile).
- Thin pane indicator (`PaneIndicator`): centered dots (active = 18×5dp accent pill, inactive
  6×5dp), `Edit` text button at trailing 20dp gutter; in edit mode `＋ Pane` / `Remove` chips on the
  leading edge. Hidden on the Groups (left) and Drawer (right) panes (their UI is self-evident);
  Groups has a `Home` chip, Drawer has `X`.
- Today page removed entirely (deleted `TodayPage.kt`); no Google Discover/News integration.

### Padding / margin polish
- Single 20dp horizontal gutter: top bar (wordmark + Settings pill), clock/hint block, Groups
  header, section chips, pane indicator; Workspace grid uses 16dp; cards use 12dp inner padding.
- Vertical rhythm: top bar 8dp + row; clock block top 16dp; date→hint 8dp; hint→content 12dp;
  indicator row 40dp centred above a 4dp gap to the dock; bottom padding 12dp.
- Groups cards compacted to fixed 124dp height (was stretched to fill), 3 columns, 10dp gaps,
  icons 30dp, 10dp icon→title, 2dp title→count; section names shortened (Media, Health) and allowed
  2 lines so "Communication" isn't clipped.
- Dock: tiles distributed with equal weight across the width (like stock), labels single-line
  (removed the forced 2-line min), tile size capped at 56dp.

## Verified live on Pixel 10 (Android 17)
- Home pane: clock + hint, single centred indicator pill, Edit on the right, dock Phone/Messages/
  Chrome/Camera evenly spaced, no Apps tile.
- Swipe right from Home → Groups ("124 apps · 12 sections"): 3×4 compact cards, AI & Agents 6
  (after moving ChatGPT), Favourites 1, Other 57.
- Edit sections → ＋ Section → "Favourites" created → present despite 12-card cap.
- Open AI & Agents → long-press ChatGPT → "Move ChatGPT to…" (scrollable list) → Favourites:
  AI & Agents drops to 6, Favourites shows 1; persisted `com.openai.chatgpt=Favourites`.
- Swipe left from Home → App Drawer pane (search, 124 apps, chips, suggested row, A–Z).
  X from drawer → Home pane.
- Add a pane via long-press Home → Add a pane → new empty pane (2 dots, active second) →
  swipe left → Drawer; Edit → Remove → back to single Home pane (single indicator pill).
- Build green, 50/50 tests, lint 0 errors / 12 warnings / 3 hints.

## Device state
- Zupp default HOME, accessibility + notification listener granted.
- Bindings: defaults only (SWIPE_LEFT/RIGHT unbound → pane navigation).
- Workspace: 1 empty page (clean home), dock stock 4 apps, section "Favourites" with ChatGPT moved.
