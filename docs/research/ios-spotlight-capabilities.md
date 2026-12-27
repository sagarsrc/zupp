# iOS Spotlight Search — Capabilities Research (for Zupp)

Scope: iOS 16–17–18 and the iOS 26 / Liquid Glass era (sources current through late 2026).
Goal: give the Zupp owner a decision-ready picture of what Spotlight does, so Zupp's
swipe-down home search can adopt the highest-value behaviors.

---

## Section A — What iOS Spotlight actually does today

### A1. Invocation & dismissal UX

| Behavior | Detail | Since |
|---|---|---|
| Swipe down from middle of Home screen | Primary invocation; keyboard opens automatically, cursor in field, no second tap | iOS 7; still current in iOS 27 |
| Swipe down on Lock Screen | Same Spotlight UI | Current iPhone User Guide |
| Tap "Search" button on Home screen | Since iOS 16 the page-dot row collapses into a Search pill above the dock; tapping it opens Spotlight (can be reverted to dots in Settings) | iOS 16 |
| Search bar position | Since iOS 16 the search field sits just above the keyboard (bottom), not at top — reachable one-handed; results scroll above it | iOS 16 |
| Results update live as you type | No need to press Go; pressing the keyboard Search/Go key "finalizes" and yields the fullest result set | all versions |
| Dismiss | Swipe down on the results/keyboard area to collapse; press Home / swipe-up Home gesture to exit entirely | — |
| Clipboard awareness | If the pasteboard is non-empty, iOS surfaces the copied text as a suggestion (single most-recent item — iOS pasteboard holds one item). On macOS 26 Spotlight became a full clipboard-history manager, but on iPhone it remains single-item | — |

### A2. Empty-query state (before typing)

- **Siri Suggestions row**: suggested apps based on time of day, location, routines
  (apps launched at certain times, upcoming calendar/flight context, birthdays). Toggleable
  via Settings → Siri → "Suggest Apps Before Searching".
- **Recent searches**: last few queries listed below suggestions (since iOS 16);
  long-press → "Clear Recent Results" (bulk clear added iOS 16.1.1);
  Settings → Search → "Show Recent Searches" toggle.
- App shortcuts may be pre-suggested next to a suggested app if that app is predicted.

### A3. Result categories & exact presentation

| Category | Presentation / behavior | Source |
|---|---|---|
| **Top Hit** | Single most-relevant result pre-selected as a large card. For an app, since iOS 17 the Top Hit embeds the app's **App Shortcuts** (e.g. Photos → Favorites album). Ranked by an on-device ML ranker using view frequency (NSUserActivity), engagement ratio (taps / impressions), recency/freshness, time-of-day & location context, and personal launch habits | Apple App Search guide; WWDC16/WWDC17 Core Spotlight sessions; Apple patent 2016/0357824; eclecticlight 2026 ranking analysis |
| **App Shortcuts** | Since iOS 17, App Intents-based shortcuts appear automatically at install (zero user setup): inside the Top Hit when searching the app name, AND as standalone colorful results when searching the shortcut title itself ("incognito" → Chrome New Incognito Tab style). Flexible/semantic matching lets near-variants match. iPad wide Top Hit shows up to 5 shortcuts | WWDC23 10102/10193 |
| **Web/search suggestions** | Query completions with an arrow icon — tapping the arrow fills the field and re-searches; tapping the text runs that search. They appear below/beside Top Hits; tapping a suggestion row runs the query | Apple support 118232 |
| **Dictionary** | Type a word → definition card; tap for full entry. "define X" biases it | idropnews, cultofmac |
| **Calculator** | Type `42*18`, `sqrt(36)`, `sin(0.5*pi)`, `20% of 85` → live result card as you type; tap card to hand the expression to Calculator app (tap-through added iOS 18) | gadgethacks; iphonefilez |
| **Unit & currency conversion** | Type `100cm in ft`, `$100 to AUD`, `€100` → instant conversion card using region default or explicit target; currency uses live rates (network required) | idownloadblog |
| **World clock / time zones** | "time in Tokyo" style queries → clock card | macmost |
| **Weather** | "weather", "weather NYC", "weather Saturday" → forecast card inline without opening Weather | idownloadblog; pocket-lint |
| **Sports** | Team name → live score + fixtures/tables/news card | groovypost; pocket-lint |
| **Stocks** | Ticker symbol → price card | macmost |
| **Flights** | Flight number (e.g. "AA4714") → status card with terminals/gates | 9to5mac |
| **Contacts & actions** | Name → contact Top Hit with inline **Call / Message / FaceTime / email** buttons; tapping the card opens full details in-place; typing a raw number offers "Add Number"; since iOS 17 call/message/FaceTime run directly from results | support.apple 118232; allthings.how |
| **Contact-scoped sub-search** | Tap a contact suggestion → it becomes a token in the field; results below show that person's messages, mail, photos, events, with further narrowing | cultofmac |
| **App content** | Messages, Mail, Files, Photos (incl. Live Text text-in-photos, people/places/objects), Music, Notes etc. via Core Spotlight (CSSearchableItem), NSUserActivity, and App Intents entities (IndexedEntity in iOS 26). Third-party content only appears if the app opted into indexing | support.apple; developer.apple.com |
| **"Search in App" deep links** | Result rows grouped by app offer "Search in App" → opens that app with the same query pre-filled in its own search view; "Show More" expands a section | support.apple 118232 |
| **Settings search** | Type "airplane mode" → direct link to that Settings pane; some toggles can be flipped inline | support.apple 118232 |
| **Quick actions (iOS 17+)** | Start a timer, toggle a Focus, Shazam a song, run any Shortcut, create a note — from results without opening the app | iPhone User Guide |
| **iOS 26 era** | Spotlight becomes an action surface via App Intents (WWDC25): run hundreds of app actions, **quick keys** (short mnemonics like "sm" = send message, "ar" = add reminder — user-assignable), parameter fields filled inside Spotlight (email recipient/subject/body), clipboard-history browse, intelligent ranking merged into one filtered list, context awareness of what you're working on. The full action/quick-key/clipboard revamp shipped primarily on **macOS 26 Tahoe**; on iPhone, iOS 26 brought Liquid Glass, bottom search access, image search (visual-intelligence) contributions, and App Intents entities, with Apple stating the new Spotlight spans iPhone/iPad/Mac | TidBITS; TechCrunch; 9to5mac; WWDC25 260/275 |

### A4. Ranking, learning, privacy

- **On-device ML ranker**, personalized and adaptive; never leaves the device (WWDC17:
  "Machine-learning-based ranker — personalized, adaptive, runs on device, private").
- **Two indexes**: private on-device index (per device, never synced/shared) and Apple's
  server-side index (public web data only).
- **Signals**: view frequency (NSUserActivity), engagement ratio (taps ÷ impressions),
  freshness/recency score, historical app performance, time-of-day/location context,
  prior query-result selections (patent 2016/0357824). Launching a result boosts it;
  ignored results decay.
- **Per-app settings** (Settings → Search → app; pre-iOS 18: Settings → Siri & Search):
  Show App in Search, Show Content in Search, Show on Home Screen, Suggest App,
  Suggest Notifications; plus Siri-side "Learn from this App" (Settings → Siri → App Access).
- **Global toggles**: Show Related Content (web results), Show Recent Searches,
  Help Apple Improve Search.

### A5. Input behaviors

- **No inline field autocomplete on iOS**: completions appear as suggestion rows with an
  arrow; tapping the arrow copies the completion into the field, tapping the row runs it.
  (macOS 26 did add inline ghost-text autocomplete from the Top Hit.)
- **Go/Search key**: finalizes the literal query and shows the fullest result set; when a
  phone-number result is shown, Go places the call. It does *not* auto-launch the Top Hit
  the way macOS Return does — on iOS you tap the result. (macOS: Return opens Top Hit.)
- **Clear text**: ✕ in the field resets to the empty-query state (suggestions + recents).
- **Dictation**: mic on the keyboard transcribes into the field.
- **Tap targets**: Top Hit card opens it; suggestion row runs the query; completion arrow
  edits the field; result row opens content; "Search in App" continues scoped in-app.

---

## Section B — Top 10 Spotlight behaviors for Zupp (ranked, opinionated)

Daily impact × feasibility on an Android gesture launcher:

| # | Behavior | Why / effort |
|---|---|---|
| 1 | **Swipe-down → keyboard auto-open, search field at bottom above keyboard, live results** | The core loop; Zupp already has the gesture. Match: bottom field, instant focus, live filtering. Low effort, highest daily use. |
| 2 | **Predictive Top Hit with one-tap launch** | Extend Zupp's existing AppRanking (LRU+frequency) to pick a Top Hit card for any query prefix; time-of-day weighting later. Huge time saver. |
| 3 | **App Shortcuts in results (Android App Shortcuts / deep links)** | Android equivalent exists: static+dynamic launcher shortcuts + `ACTION_VIEW` deep links. Surface them under the app result ("incognito" → Chrome incognito tab). Medium effort, very high delight; matches iOS 17's headline feature. |
| 4 | **Inline calculator + unit conversion card** | Self-contained parser (math eval + unit table), no network needed except currency. Proven daily-driver Spotlight feature; small isolated module + unit tests. |
| 5 | **Contacts results with inline actions** | Type name → Call / WhatsApp / SMS buttons from the result row. Android ContactsContract makes this feasible; high frequency real-world use. |
| 6 | **Empty-query suggestions: time/context-aware Top apps + recent searches** | Zupp already has Top apps row logic; add recent-searches list with clear-all. Low effort. |
| 7 | **Web fallback with completion rows** | Arrow-icon suggestion rows (via Google suggest endpoint or local history) + "Search web" row that fires the default browser/search app. Cheap, expected. |
| 8 | **Settings deep links** | Query "wifi", "bluetooth", "display" → direct `android.settings.*` intents to the right pane. Trivial intents, high utility on a launcher. |
| 9 | **"Search in App" deep links** | For apps exposing searchable intents (`com.google.android.gms.actions.SEARCH_ACTION`, YouTube/Maps/Spotify query URIs), offer scoped continuation rows. Medium effort; killer for power users. |
| 10 | **Quick actions / quick keys (iOS 26 style)** | User-assignable 2-letter mnemonics → Zupp actions/apps (fits Zupp's gesture-binding ethos). Later phase; differentiator vs other Android launchers. |

Skip for now: sports/flight/stock knowledge cards (server dependency), full clipboard
history (privacy-sensitive, low ratio), Siri-AI-style personal context.

---

## Section C — Sources (public URLs)

- https://support.apple.com/en-us/118232 — Use Spotlight Search on your iPhone, iPad, or iPod touch (updated 2026-09)
- https://support.apple.com/guide/iphone/search-on-iphone-iph3c511548/ios — iPhone User Guide: Search with Spotlight
- https://developer.apple.com/library/archive/documentation/General/Conceptual/AppSearch/ — App Search Programming Guide (ranking signals, indexes, privacy)
- https://developer.apple.com/library/archive/documentation/General/Conceptual/AppSearch/Activities.html — NSUserActivity / frequency signal
- https://developer.apple.com/videos/play/wwdc2023/10102/ — WWDC23: Spotlight your app with App Shortcuts
- https://developer.apple.com/videos/play/wwdc2023/10193/ — WWDC23: Design Shortcuts for Spotlight
- https://developer.apple.com/videos/play/wwdc2025/260/ — WWDC25: Develop for Shortcuts and Spotlight with App Intents
- https://developer.apple.com/videos/play/wwdc2025/275/ — WWDC25: Explore new advances in App Intents
- https://devstreaming-cdn.apple.com/videos/wwdc/2017/231wmbuvx0t3sci6ua/231/231_whats_new_in_core_spotlight_for_ios_and_macos.pdf — WWDC17 Core Spotlight (on-device ML ranker)
- https://eclecticlight.co/2026/07/13/how-does-spotlight-rank-search-results/ — 2026 ranking internals (freshness, engagement DB)
- https://www.freepatentsonline.com/y2016/0357824.html — Apple patent: context-aware search ranking
- https://www.macrumors.com/guide/ios-16-spotlight/ — iOS 16 Spotlight changes (Search button, bottom bar, recents)
- https://appleinsider.com/articles/22/08/27/how-to-use-spotlight-in-ios-16 — iOS 16 search bar position
- https://ios.gadgethacks.com/how-to/spotlight-search-just-got-even-more-amazing-your-iphone-with-these-new-updates-0385199/ — iOS 16 recents & suggestions
- https://www.idownloadblog.com/2015/10/01/spotlight-currency-unit-conversion/ — unit/currency conversion
- https://ios.gadgethacks.com/how-to/14-best-spotlight-search-features-for-iphone-you-didnt-know-about-0385537/ — calculator & misc
- https://iphonefilez.com/spotlight-math-iphone.html — math card behavior across iOS versions (2026)
- https://www.idownloadblog.com/2020/08/07/enhanced-search-in-apps-iphone-ipad/ — Search in App deep links, Go-key behavior
- https://www.cultofmac.com/how-to/ios-spotlight-contact-search-everything-about-person — contact-scoped sub-search
- https://allthings.how/how-to-use-spotlight-search-on-iphone-like-a-pro/ — iOS 17 contact/number/email actions
- https://www.groovypost.com/howto/spotlight-search-iphone/ — sports results
- https://9to5mac.com/2018/03/05/how-to-check-track-flight-status-iphone-ipad/ — flight tracking
- https://www.idownloadblog.com/2016/01/05/how-to-disable-siri-suggestions-spotlight-ios-9/ — suggestion/recents toggles
- https://allthings.how/how-to-clear-all-recent-searches-at-once-on-iphone/ — clear recent searches (iOS 16.1.1)
- https://iphonefilez.com/spotlight-search-settings-iphone.html — per-app search settings & iOS 18/26/27 settings layout
- https://tidbits.com/2025/06/09/major-changes-coming-in-%EF%A3%BFos-26/ — iOS 26 Spotlight: actions, quick keys, clipboard
- https://techcrunch.com/2025/06/09/apple-updates-spotlight-to-take-actions-on-your-mac/ — WWDC25 Spotlight actions
- https://9to5mac.com/2025/06/10/macos-26-spotlight-gets-actions-clipboard-manager-custom-shortcuts/ — macOS 26 Spotlight scope
- https://www.apple.com/os/pdf/All_New_Features_iOS_26_Sept_2025.pdf — iOS 26 feature list (Liquid Glass, bottom search)
- https://www.macrumors.com/2025/06/09/wwdc-2025-live-coverage/ — WWDC25 keynote notes (quick keys, clipboard history)
- https://clipboardai.app/blog/articles/iphone-17-hidden-features — clipboard suggestion in iOS Spotlight
