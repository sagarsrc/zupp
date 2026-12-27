# Spotlight → Android capability map for Zupp

Grounded in the current code: `ui/search/ZuppSearch.kt`, `data/SpotlightSearch.kt`,
`data/ShortcutRepository.kt`, `data/AppUsageRepository.kt`, `data/FuzzyMatch.kt`,
`data/AppRepository.kt`, `actions/AppActions.kt`, `actions/PermissionChecker.kt`,
`service/BankingApps.kt`, `ui/app/AppRoot.kt`, `app/build.gradle.kts`, `AndroidManifest.xml`.

Key constraints discovered while reading:

- **No `INTERNET` permission in the manifest.** Anything networked (web suggestions, live FX)
  is a manifest change + privacy stance change, not just code.
- Zupp holds the **HOME role** (`PermissionChecker.isDefaultLauncher`), so cross-package
  `LauncherApps.getShortcuts` is allowed. If the role is lost it throws `SecurityException` —
  `ShortcutRepository` already swallows this to `emptyList()`.
- `AppRoot.launchShortcut` pauses accessibility for banking packages but **does not record
  usage** (only `launchApp` calls `usageRepository.record`). Gap to close.
- `zupp_prefs` is exported wholesale by `ConfigBackupCodec` — any new SharedPreferences keys
  ride the existing backup/restore for free.
- `fuzzyMatchScore` (prefix < substring < subsequence) and `AppRanking.score` are pure and
  already unit-tested patterns — new ranking logic should follow the same shape.

## Top-8 ranking

| # | Feature | Impact | Effort | Permission | Offline? | Verdict |
|---|---------|--------|--------|------------|----------|---------|
| 1 | Cross-app shortcut search ("incognito" → Chrome New Incognito) | High | M | HOME role (held) | Yes | **Do now** |
| 2 | Query → chosen-app memory (Top Hit learning) | High | S | None | Yes | **Do now** |
| 3 | Inline calculator + unit conversion | High | M | None | Yes | **Do now** |
| 4 | System Settings deep links (Wi-Fi, Bluetooth, Battery…) | Med-High | S | None | Yes | **Do now** |
| 5 | Per-app exclusion from search (reuse `BankingApps` + user list) | Med | S | None | Yes | Next |
| 6 | Clipboard paste chip above keyboard | Med | S | None (foreground-only read) | Yes | Next |
| 7 | Web suggestions (Google/DDG autocomplete) | Med | M | **INTERNET (new)** | No | Skip for now |
| 8 | Contacts results (tap-to-call) | Med | M | READ_CONTACTS runtime | Yes | Skip/defer |

Skipped outright (see bottom): file/Downloads search, Jetpack AppSearch indexing, live FX,
generic in-app content search.

---

## Blueprint 1 — Cross-app shortcut search (Do now)

**API:** `LauncherApps.getShortcuts(ShortcutQuery, UserHandle)` with
`FLAG_MATCH_DYNAMIC | FLAG_MATCH_MANIFEST | FLAG_MATCH_PINNED` — API 25+, no runtime
permission, but **cross-package queries require the caller to be the default home app**
(Zupp is; guard with `PermissionChecker.isDefaultLauncher`, degrade silently otherwise).
Fully offline.

**Files / changes:**
- `data/ShortcutRepository.kt`: add `loadAllShortcuts(): List<ShortcutInfo>` that iterates
  distinct package names from `AppRepository.installedKeys()` (cheap, no icon decode) and
  queries per package — the existing per-package `loadShortcuts` logic, minus eager icon
  decode. `appsWithShortcuts()` already proves this full-scan pattern works.
- **Caching / main-thread rule:** ~200 packages × IPC is far too slow per keystroke and must
  never touch the main thread. Load once on `Dispatchers.IO` when search first opens
  (or lazily after first frame), cache the label-only list in memory, refresh if stale
  (>60 s) or after `installedKeys()` changes. Decode 96px icons **lazily per visible row**
  (hundreds of bitmaps eagerly = memory churn on a 1080×2424 device).
- `data/SpotlightSearch.kt`: add `rankShortcuts(shortcuts, query)` reusing
  `fuzzyMatchScore` on `shortcut.label` then `appLabel` (+25 penalty, same as package match).
- `ui/search/ZuppSearch.kt`: new "Shortcuts" section between Top Hit and Apps; if a
  shortcut's match score beats the top app match, show it as the Top Hit card's leading
  slot. Launch path is already correct: `AppRoot.launchShortcut` →
  `AppActions.launchShortcut` (`startShortcut` with `getShortcutIntent` fallback).
- **Banking safety:** `AppRoot.launchShortcut` already calls `PermissionChecker
  .pauseAccessibility` for `BankingApps.isProtectedPackage` — search-surfaced shortcuts get
  the same protection automatically. Optionally exclude banking shortcuts from results (see
  Blueprint-exclusion, item 5).

## Blueprint 2 — Query → chosen-app memory (Do now)

The classic Spotlight trick: when the user types "swi" and taps **Swiggy** (not the first
ranked match), remember `swi → swiggy` and force it as Top Hit next time.

**Files / changes:**
- New `data/QueryChoiceMemory.kt`: pure-Kotlin store over `zupp_prefs` (same tab-separated
  line encoding as `AppUsageRepository`): `query_lowercase \t appKey \t lastUsedMs \t hits`.
  Cap ~200 entries, LRU-prune; exact lowercase query key only (no fuzzy on the memory side).
  Rides `ConfigBackupCodec` export automatically.
- `ui/search/ZuppSearch.kt`: pass the current `query` through `onOpenApp` /
  `onOpenShortcut` callbacks so the selection can be recorded.
- `ui/app/AppRoot.kt`: record the mapping on search-originated launches. Also fix the
  existing gap — call `usageRepository.record` for the shortcut's host app in
  `launchShortcut` (look up via `AppRepository.loadApp(packageName)`), so shortcut launches
  feed `AppRanking` too.
- `data/SpotlightSearch.kt`: in `rankMatches`/`topHit`, an exact memory hit sorts before
  prefix matches (score bucket −1). Let it expire (~90 days unused) so stale habits decay.
- Session/time-of-day boost: cheap version is just the existing recency half-life in
  `AppRanking` (2-day); an explicit "last app this session" bump in `topHit` for empty
  queries is ~10 lines using `recents.firstOrNull()` (already done) — no extra persistence.
- Unit tests: `QueryChoiceMemoryTest` beside `AppRankingTest` — encode/decode round-trip,
  prune, expiry, ranking precedence over prefix match.

## Blueprint 3 — Inline calculator + unit conversion (Do now)

**API:** none. Pure Kotlin, offline, zero permission, fully unit-testable.

**Files / changes:**
- New `core/calc/CalcEngine.kt`: recursive-descent parser (no `eval`, no scripting engine):
  `+ - * / % ^`, parentheses, unary minus; percent phrases ("20% of 85"); offline unit
  tables for length / weight / temperature / data / time ("5 km in miles", "72f to c").
  Returns a sealed `CalcResult` or null on any parse failure — fail silent, never crash the
  search UI.
- `ui/search/ZuppSearch.kt`: when `query` parses as a calculation, render one compact
  result row directly under the search pill area / above the Apps section (keep the
  pitch-black minimal style — one row, no card chrome). Calculator row must not displace
  the app list (append, don't replace).
- **Currency:** offline static rates are wrong data; live FX needs `INTERNET` (not in the
  manifest). Skip currency entirely in v1; note the opt-in path in Settings if ever added.
- Unit tests mirror `GestureEngineTest`: precedence, percent-of, division-by-zero → null,
  unit round-trips, garbage input → null.
- **IME behavior:** works with the existing `BasicTextField` + `ImeAction.Go`; "Go" while a
  calc result is showing should keep the result (copy to clipboard is a nice later touch —
  in-memory only, never persist).

## Blueprint 4 — System Settings deep links (Do now)

**API:** `Settings.ACTION_*` intents — all API 21+, zero runtime permission, offline,
instant. `PermissionChecker` already wraps several
(`openAccessibilitySettings`, `openHomeSettings`, `openWallpaperPicker`,
`openNotificationListenerSettings`).

**Files / changes:**
- New `data/SettingsDeepLinks.kt`: static list of `(label, keywords, Intent)` — Wi-Fi
  (`ACTION_WIFI_SETTINGS`), Bluetooth, Display, Battery, Accessibility, Home default app
  (`ACTION_HOME_SETTINGS`), Notifications, Sound, Storage, Apps
  (`ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS`). Resolve-check each intent once
  (`resolveActivity != null`, the existing `PermissionChecker.launch` pattern) so dead links
  never render.
- Rank with the same `fuzzyMatchScore` on label + keywords; show a "Settings" section after
  Apps (never above Top Hit — settings are a fallback, not the primary verb).
- **Why not generic "Search in app":** Android has no CoreSpotlight/`NSUserActivity`
  equivalent a launcher can query. `Intent.ACTION_SEARCH` only works if each app declares a
  searchable activity + meta-data (almost none do for arbitrary queries). App Actions
  (`actions.xml`) surface only through Assistant, not launcher search. Jetpack AppSearch
  cross-app visibility requires the *platform* AppSearch service and each app opting in to
  publishing — effectively nothing a third-party launcher can rely on today. Realistic
  in-app depth = shortcuts (Blueprint 1), nothing more.

---

## Skip for Zupp (with reasons)

- **File/Downloads search** — Scoped storage blocks broad file search without
  `MANAGE_EXTERNAL_STORAGE` (Play-policy restricted, scary prompt); MediaStore only covers
  media. Heavy permission cost for a feature that fights the decluttered-launcher ethos.
- **Jetpack AppSearch** — In-memory `fuzzyMatchScore` over ~300 apps is already instant;
  AppSearch's on-device index pays off for documents/entities, not app labels. Adds a
  dependency for no measurable win.
- **Web search suggestions** — Requires adding `INTERNET` (new permission surface), sends
  every keystroke to Google/DDG, adds debounce/cancel complexity. The explicit
  `ACTION_WEB_SEARCH` row in `AppRoot.webSearch` (with google.com fallback) already covers
  the intent. Local-only autocomplete stays the default; revisit only behind an opt-in
  toggle.
- **Contacts results** — `READ_CONTACTS` is a heavyweight runtime prompt with
  banking-adjacent privacy optics; low value on a minimal home screen. Defer unless
  explicitly requested.
- **Live currency conversion** — Wrong data offline; networked FX contradicts the
  no-INTERNET, privacy-first posture.
- **Clipboard chip (defer to "Next", not build-now)** — Legal when Zupp's search window is
  foreground/IME-focused (Android 10+ background restriction doesn't apply), but Android
  12+ shows a clipboard-access toast on read, so reading on every swipe-down is noise.
  Design for later: read once on search open, show a generic "Paste from clipboard" chip
  without previewing content, never persist, never read when a banking app was last
  foreground. Deliberate UX needed before shipping.
