---
title: "Stock grouping dock and slide pages"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# Stock grouping, stock dock, and Today / home slides / App Library

## User requests
1. "check stock launcher see how the apps are grouped there — I need that grouping in here as well; see the lower quick launch bar — I need the same apps there."
2. "swipe right please on home screen and see" → Pixel Launcher's swipe-right is Google Discover.
3. "I can have groups of apps on the swipe left and on swipe right I can have something like apple … we should support multiple slides, homepage remains decluttered af."
4. "I don't want google news on my launcher, that sucks."

## What the stock (Pixel) launcher actually does on this device (inspected live)
- Home page: Spotify; folder **Agents** (Termius, Tailscale, Paseo, ChatGPT, Kimi); WhatsApp, WA Business;
  Slack, Files, Health; Gmail, Gallery, Play Store — 4-column grid, single page.
- Quick-launch bar (dock): **Phone, Messages, Chrome, Camera**; Google search bar beneath.
- App drawer: top **4-app Suggested row** (Snapchat, Instagram, Play Store, X) above a divider, then A–Z.
- Swipe right from home: Google Discover (`MinusOneActivity`); swipe left: no second page.

## What Zupp now does
- **Dock seeded to stock quick-launch bar**: Phone (com.google.android.dialer), Messages
  (com.google.android.apps.messaging), Chrome (com.android.chrome), Camera
  (com.google.android.GoogleCamera) — `StockLayouts.dockPackages`, applied once via
  `dock_stock_seeded_v1` marker (still editable via Settings → Dock apps / Add tile).
- **Home page 1 mirrors stock grouping** (5-row grid): Spotify (r0c0), **Agents folder**
  (r1c0; Termius, Tailscale, Paseo, ChatGPT, Kimi), WhatsApp + WA Business (r2), Slack +
  Files + Health (r3), Gmail + Gallery + Play Store (r4) — `StockLayouts.stockHomePages`,
  applied once via `workspace_stock_layout_v1`. `WORKSPACE_ROWS` raised 4 → 5 (20 cells).
- **Drawer Suggested row**: stock-style 4-column row of suggested/recent apps (recents repo,
  up to 4, weighted equally) above a divider, then A–Z (replaces the labelled horizontal Recent row).
- **Slide axis** (no Google News/Discover anywhere):
  `Today (-1) ← home slides (0..n-1) → App Library (n)`
  - Unbound `SWIPE_LEFT` / `SWIPE_RIGHT` move between slides (bind them to keep actions; dots/Edit are
    still on home pages). Home pages are multi-slide via Edit → Add page; each new page can hold
    app groups/folders.
  - **Swipe left past the last home slide → App Library** (`ui/home/AppLibraryPage.kt`):
    auto-grouped categories (AI & Agents, Social, Media, Productivity, Games, Shopping,
    Food & Travel, Finance, Health, Utilities; overflow merged into "More"); 8 group cards max
    in a non-scrollable 2×4 grid (empty gaps keep passing touches to gestures); tap a group →
    bottom-sheet grid (tap opens, long-press context menu); Home chip returns to home.
  - **Swipe right before the first slide → Today** (`ui/home/TodayPage.kt`): Apple Today-View-style
    glance page — weekday/day/month + live clock, Battery %, Next alarm (AlarmManager), Quick
    settings chips (Wi-Fi/Bluetooth/Display/Sound → system settings), Suggested apps (recents), Home chip.
  - Home clock+hint block is only shown on home slides; Today/App Library use full height.
- **Agents folder** opens via FolderSheet with the 5 stock apps (verified live).

## Category heuristics
`StockLayouts.appLibraryGroups` matches lowercase(label + packageName) against keyword lists per
category, first match wins, remainder → "Other"; ordered by fixed category order, sorted A–Z inside.

## Verified live on Pixel 10 (Android 17)
- Home mirrors stock: Spotify, Agents folder (preview = Termius/Tailscale/Paseo/ChatGPT), WhatsApp,
  WhatsApp Business, Slack, Files by Google, Health, Gmail, Gallery, Google Play Store; dock Apps +
  Phone + Messages + Chrome + Camera.
- Tap Agents → Termius, Tailscale, Paseo, ChatGPT, Kimi.
- Swipe left → App Library: "124 apps in 8 groups · swipe right for Home": AI & Agents 7, Social 9,
  Media 8, Productivity 13, Games 1, Shopping 5, Food & Travel 11, More 70; tapping Productivity
  opened its 13-app sheet (Calendar, Docs, Drive, Files, GitHub, Gmail, Keep Notes, Meet, Outlook,
  Passwords, Sheets, Slack…).
- Home chip on Library → home; swipe right from Library → home; swipe right → Today page (Today /
  SUNDAY 20 December 2026 / 12:27, Battery 80% On battery, Next alarm "No alarm", Quick settings
  Wi-Fi·Bluetooth·Display·Sound, Suggested apps Amazon, swipe hint); swipe left from Today → home.
- Drawer: suggested row (Amazon currently the only recent) + divider + A–Z, quick chips, rail, dot on ChatGPT.
- Note: navigation swipes must start on non-interactive areas (clock/hint on home, gaps/text on
  Today/Library); tiles and cards intercept touches by design.
- Build green, 50/50 tests, lint 0 errors / 8 warnings / 3 hints.

## Device state changes
- Reset old test gesture bindings via Settings → Reset gestures to defaults (SWIPE_LEFT, HOME_PRESS,
  ICON_SWIPE_UP back to unbound) so SWIPE_LEFT/RIGHT drive slide navigation.
- One-time migrations applied on device: stock dock seeded, stock home layout applied.

## Still open
Widgets (CDD-required), icon packs, work profile, backup/restore UI, transitions/motion, settings
search, app-picker polish, dock drag-reorder, grid-size setting, reachable Today/Library entry
when SWIPE_LEFT/RIGHT are bound (Home chip exists on those pages; no top-level shortcut yet).
