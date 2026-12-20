# Home Screen — Content, Layout & Personalization Audit

### [P0] Home offers no exit back to the stock launcher or system settings
**Impact:** Zupp is the default HOME app and filters itself out of its own app list, so the reported "I can't see Zupp anywhere" is structural. The sole door to Settings is an unlabeled gray gear; Settings covers gestures/dock only, never "Switch launcher." A user is trapped with no discoverable escape.
**Evidence:** `HomeScreen.kt:86-100` (only wordmark + gear); `AppRepository.kt:15`; no launcher/appearance row in `SettingsScreen.kt`; `/tmp/z6.png`, `/tmp/z12.png`.
**Recommendation:** Add a visible "Change launcher"/"System settings" action on home and in Settings → Setup. Make escape possible without knowing the pinch gesture.

### [P1] The home canvas is a barren gradient — no grid, favorites, widgets, weather, or wallpaper
**Impact:** Most of the screen is dead space (`/tmp/z6.png`, `/tmp/z21.png`). Migrants from Pixel Launcher lose their organized home entirely. Nothing can be placed or customized except pinning up to four dock apps.
**Evidence:** `HomeScreen.kt:78-121` renders only top bar, clock, hint, dock; `ZuppBackground` draws an opaque hardcoded gradient (`ZuppComponents.kt:56-75`); `SettingsScreen.kt:176-213` exposes only dock toggle/apps.
**Recommendation:** Support a wallpaper-aware home with an editable grid + at-a-glance/weather, or commit to the "gesture canvas" and give onboarding/empty state a route to pin favorites. Add a "Home layout" personalization section.

### [P1] Empty dock renders as four dashed "skeleton" placeholders
**Impact:** With no pinned apps, four dashed outlines sit beside "Apps" (`/tmp/z6.png`), reading as a half-loaded broken UI with zero hint to pin apps.
**Evidence:** `HomeScreen.kt:179-184,197-206`; `/tmp/z6.png`.
**Recommendation:** Collapse the dock to the "Apps" tile when empty, or show one tappable "Pin apps" ghost tile opening the Dock editor. Never use loading-style placeholders for a deliberate empty state.

### [P1] Permanent, cryptic hint copy "Swipe · double tap · pinch"
**Impact:** Names gestures but not outcomes; sits permanently under the date in muted 12sp. A user seeking Settings reads "pinch" with no idea it opens them; "double tap" silently locks the screen.
**Evidence:** `HomeScreen.kt:147-152`; `/tmp/z6.png`, `/tmp/z21.png`.
**Recommendation:** Make it concrete and temporary ("Swipe up for apps · pinch for settings"), shown for first runs or until each gesture is used, then fade out. Replace with a persistent Settings affordance.

### [P2] Settings gear is tiny, low-contrast, unlabeled, and top-right (out of reach)
**Impact:** The single Settings entry is a 24dp gray icon at the extreme top-right, far from thumb reach; its `Muted` tint is low-emphasis for the only control on screen. Users report missing it.
**Evidence:** `HomeScreen.kt:92-99`; `Theme.kt` `Muted`; `/tmp/z6.png`.
**Recommendation:** Increase size/contrast, add a visible label, and provide a bottom-reachable entry (drawer header, search, or swipe-down). Don't rely on one unlabeled icon for setup and escape.

### [P2] Fixed English 24-hour clock/date ignores locale and preference
**Impact:** `HH:mm` forces 24-hour time and `EEEE, d MMMM` forces day-month order with `Locale.ENGLISH` regardless of device locale/12h setting; users cannot configure it.
**Evidence:** `HomeScreen.kt:52-53,136-145`.
**Recommendation:** Use localized formatters respecting `DateFormat.is24HourFormat(context)`; optionally offer a clock style choice.

### [P2] Clock-to-dock void breaks hierarchy; dock-hidden state regresses
**Impact:** `BiasAlignment(-1f,-0.65f)` pushes the clock to the upper-left third, leaving ~900–1000px of empty space before the dock (`/tmp/z21.png`). Hiding the dock leaves only a muted "Tap to open the app drawer" text at the bottom (`/tmp/z6.png`), weaker than the "Apps" tile and with no swipe hint or way to restore the dock without finding Settings.
**Evidence:** `HomeScreen.kt:102-118`; `/tmp/z21.png`.
**Recommendation:** Anchor the clock/date intentionally relative to the dock; when hidden, show a clear bottom "Apps" handle/pill and a tip to restore the dock in Settings.

### [P3] Dark-only, no personalization; wordmark collides with status-bar clock
**Impact:** `ZuppTheme` ignores the system dark/light flag (`darkTheme` unused); no light theme, accent, clock style, or wallpaper. The 10sp "ZUPP" + 6dp dot sits under the status-bar clock, stacking two clocks top-left against the 76sp body clock (`/tmp/z6.png`).
**Evidence:** `Theme.kt:175-183`; `HomeScreen.kt:88-90,132-139`.
**Recommendation:** Honor system theme or add an appearance setting; de-emphasize/move the wordmark to stop the duplicate-clock collision.

## Top 3 fixes
1. Add a visible "Change launcher"/system-settings escape on home and in Settings, and surface Zupp in its own drawer/search.
2. Replace four empty dock slots with a tappable "Pin apps" tile (or collapse the dock) and resolve the dead-space/home-layout gap.
3. Redesign guidance + Settings affordance: concrete, dismissible hint copy and a reachable, high-contrast labeled Settings entry; localize the clock.
