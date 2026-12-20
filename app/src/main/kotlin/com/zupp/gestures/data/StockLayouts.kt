package com.zupp.gestures.data

/**
 * Stock-launcher-mirroring helpers: the default dock, the default home layout (same grouping
 * as the stock home screen: Spotify / "Agents" folder / WhatsApp, WA Business / Slack, Files,
 * Health / Gmail, Gallery, Play Store), and the App Library categories used by the swipe-left
 * page. Everything resolves by package name first, then by label, and silently skips apps that
 * are not installed.
 */
object StockLayouts {

    /** Stock quick-launch bar: Phone, Messages, Chrome, Camera. */
    val dockPackages: List<String> = listOf(
        "com.google.android.dialer",
        "com.google.android.apps.messaging",
        "com.android.chrome",
        "com.google.android.GoogleCamera",
    )

    fun stockDock(apps: List<AppInfo>): List<AppRef> {
        val result = ArrayList<AppRef>()
        for (pkg in dockPackages) {
            val app = apps.firstOrNull { it.packageName == pkg }
                ?: apps.firstOrNull { it.packageName.startsWith(pkg) }
            if (app != null) result.add(app.ref)
        }
        return result
    }

    private data class Slot(val index: Int, val packages: List<String>, val labels: List<String>)

    // Row-major indices for a 4-column, 5-row grid (WORKSPACE_COLS=4, WORKSPACE_ROWS=5).
    private val homeSlots = listOf(
        Slot(0, listOf("com.spotify.music"), listOf("spotify")),
        Slot(8, listOf("com.whatsapp"), listOf("whatsapp")),
        Slot(9, listOf("com.whatsapp.w4b"), listOf("wa business", "whatsapp business")),
        Slot(12, listOf("com.Slack"), listOf("slack")),
        Slot(13, listOf("com.google.android.apps.nbu.files"), listOf("files")),
        Slot(14, listOf("com.google.android.apps.fitness"), listOf("health")),
        Slot(16, listOf("com.google.android.gm"), listOf("gmail")),
        Slot(17, listOf("com.google.android.apps.photosgo"), listOf("gallery")),
        Slot(18, listOf("com.android.vending"), listOf("play store")),
    )

    private val agentsFolderItems = listOf(
        Slot(0, listOf("com.termius.app", "com.termius"), listOf("termius")),
        Slot(0, listOf("com.tailscale.ipn"), listOf("tailscale")),
        Slot(0, listOf("sh.paseo"), listOf("paseo")),
        Slot(0, listOf("com.openai.chatgpt"), listOf("chatgpt")),
        Slot(0, listOf("com.moonshot.kimichat"), listOf("kimi")),
    )

    private fun findApp(apps: List<AppInfo>, packages: List<String>, labels: List<String>): AppInfo? {
        for (pkg in packages) {
            apps.firstOrNull { it.packageName == pkg }?.let { return it }
        }
        for (pkg in packages) {
            apps.firstOrNull { it.packageName.startsWith(pkg) }?.let { return it }
        }
        for (label in labels) {
            apps.firstOrNull { it.label.trim().equals(label, ignoreCase = true) }?.let { return it }
        }
        for (label in labels) {
            apps.firstOrNull { it.label.contains(label, ignoreCase = true) }?.let { return it }
        }
        return null
    }

    /** First home page laid out like the stock launcher (with the "Agents" folder). */
    fun stockHomePages(apps: List<AppInfo>): List<HomePage> {
        val cells = MutableList<HomeItem?>(WORKSPACE_CELLS) { null }
        for (slot in homeSlots) {
            val app = findApp(apps, slot.packages, slot.labels) ?: continue
            if (slot.index in cells.indices) cells[slot.index] = HomeItem.App(app.ref)
        }
        val agentRefs = agentsFolderItems.mapNotNull { slot ->
            findApp(apps, slot.packages, slot.labels)?.ref
        }.distinctBy { it.key }
        if (agentRefs.isNotEmpty()) {
            cells[4] = HomeItem.Folder("folder-agents", "Agents", agentRefs)
        }
        return listOf(HomePage("page-0", cells))
    }

    // ---- App Library categories (swipe-left page) ----

    private data class Category(val name: String, val keywords: List<String>)

    private val categories = listOf(
        Category(
            "AI & Agents",
            listOf(
                "chatgpt", "openai", "kimi", "moonshot", "claude", "anthropic", "gemini", "paseo",
                "termius", "tailscale", "copilot", "perplexity", "grok", "deepseek",
            ),
        ),
        Category(
            "Communication",
            listOf(
                "whatsapp", "w4b", "messages", "messaging", "dialer", "phone", "telegram",
                "signal", "truecaller", "zoom", "meet", "skype",
            ),
        ),
        Category(
            "Social",
            listOf(
                "instagram", "snapchat", "twitter", "facebook", "linkedin", "reddit",
                "threads", "discord", "x ",
            ),
        ),
        Category(
            "Media",
            listOf(
                "spotify", "youtube", "netflix", "prime video", "hotstar", "gallery", "photos",
                "audible", "podcast", "music", "vlc", "mx player", "soundcloud", "twitch",
                "jiohotstar",
            ),
        ),
        Category(
            "Productivity",
            listOf(
                "slack", "gmail", "files", "docs", "drive", "calendar", "notes", "keep",
                "sheets", "slides", "teams", "notion", "todoist", "github", "jira", "office",
                "word", "excel", "powerpoint", "outlook", "passwords",
            ),
        ),
        Category(
            "Shopping",
            listOf(
                "amazon", "flipkart", "myntra", "ajio", "blinkit", "zepto", "bigbasket",
                "meesho", "nykaa", "tatacliq", "croma", "decathlon", "lenskart", "instamart",
            ),
        ),
        Category(
            "Payments",
            listOf(
                "paytm", "phonepe", "gpay", "google pay", "hdfc", "icici", "sbi", "axis",
                "cred", "upi", "bhim", "bank", "groww", "zerodha", "navi", "slice", "kotak",
                "amex", "paypal", "indmoney", "upstox",
            ),
        ),
        Category(
            "Food & Travel",
            listOf(
                "swiggy", "zomato", "dominos", "uber", "ola", "rapido", "airbnb", "booking",
                "makemytrip", "irctc", "redbus", "indigo", "goibibo", "yatra", "ixigo",
            ),
        ),
        Category(
            "Health",
            listOf("health", "fitbit", "strava", "fitness", "cult", "practo", "1mg", "apollo"),
        ),
        Category(
            "Games",
            listOf(
                "chess", "ludo", "candy", "pubg", "bgmi", "minecraft", "clash", "subway",
                "temple", "solitaire", "carrom", "8 ball", "game", "garena", "free fire",
            ),
        ),
        Category(
            "Utilities",
            listOf(
                "calculator", "clock", "settings", "recorder", "compass", "flashlight",
                "weather", "translate", "scanner", "authenticator", "bitwarden", "aliasvault",
                "authy", "shizuku", "termux", "contacts", "chrome", "camera",
            ),
        ),
    )

    val builtInSectionNames: List<String> = categories.map { it.name }

    data class AppGroup(val id: String, val name: String, val apps: List<AppInfo>)

    private fun categoryFor(app: AppInfo): String {
        val haystack = (app.label + " " + app.packageName).lowercase()
        for (category in categories) {
            if (category.keywords.any { haystack.contains(it) }) return category.name
        }
        return "Other"
    }

    /**
     * Groups all installed apps into App Library sections. [overrides] (packageName -> section)
     * win over the automatic classification; [customSections] are appended as user sections.
     */
    fun appLibraryGroups(
        apps: List<AppInfo>,
        overrides: Map<String, String> = emptyMap(),
        customSections: List<String> = emptyList(),
    ): List<AppGroup> {
        val allSectionNames = linkedSetOf<String>()
        allSectionNames.addAll(builtInSectionNames)
        allSectionNames.addAll(customSections)
        allSectionNames.add("Other")

        val grouped = apps.groupBy { app ->
            val chosen = overrides[app.packageName]
            if (!chosen.isNullOrBlank() && chosen in allSectionNames) chosen else categoryFor(app)
        }
        val ordered = ArrayList<AppGroup>()
        for (name in allSectionNames) {
            if (name == "Other") continue
            val list = grouped[name].orEmpty()
            val isCustom = name in customSections
            if (list.isNotEmpty() || isCustom) {
                ordered.add(
                    AppGroup(
                        id = "cat:$name",
                        name = name,
                        apps = list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }),
                    )
                )
            }
        }
        val other = grouped["Other"]?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        if (!other.isNullOrEmpty()) ordered.add(AppGroup("cat:Other", "Other", other))
        return ordered
    }
}
