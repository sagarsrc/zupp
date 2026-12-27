package com.zupp.gestures.data

/**
 * Pure catalog of Android Settings deep links surfaced in Spotlight search. Uses literal
 * action strings (no android.provider.Settings import) so the file stays JVM-testable.
 */
data class SettingsShortcut(
    val id: String,
    val title: String,
    val subtitle: String,
    val action: String,
    val keywords: List<String>,
)

object SpotlightSettingsCatalog {

    private const val SYSTEM_SUBTITLE = "System settings"

    val all: List<SettingsShortcut> = listOf(
        SettingsShortcut(
            id = "wifi",
            title = "Wi-Fi",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.WIFI_SETTINGS",
            keywords = listOf("wifi", "wi-fi", "wlan", "wireless", "network", "internet"),
        ),
        SettingsShortcut(
            id = "bluetooth",
            title = "Bluetooth",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.BLUETOOTH_SETTINGS",
            keywords = listOf("bt", "bluetooth", "pair"),
        ),
        SettingsShortcut(
            id = "data_usage",
            title = "Mobile data & data usage",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.DATA_USAGE_SETTINGS",
            keywords = listOf("data", "mobile data", "sim"),
        ),
        SettingsShortcut(
            id = "tether",
            title = "Hotspot & tethering",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.TETHER_SETTINGS",
            keywords = listOf("hotspot", "tether", "hot spot"),
        ),
        SettingsShortcut(
            id = "vpn",
            title = "VPN",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.VPN_SETTINGS",
            keywords = listOf("vpn"),
        ),
        SettingsShortcut(
            id = "notifications",
            title = "Notifications",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.NOTIFICATION_SETTINGS",
            keywords = listOf("notification", "notifications", "alerts", "badges"),
        ),
        SettingsShortcut(
            id = "battery_saver",
            title = "Battery saver",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.BATTERY_SAVER_SETTINGS",
            keywords = listOf("battery", "battery saver", "power saving"),
        ),
        SettingsShortcut(
            id = "display",
            title = "Display",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.DISPLAY_SETTINGS",
            keywords = listOf("display", "brightness", "screen", "font", "dark"),
        ),
        SettingsShortcut(
            id = "wallpaper",
            title = "Wallpaper",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.WALLPAPER_SETTINGS",
            keywords = listOf("wallpaper", "wallpapers"),
        ),
        SettingsShortcut(
            id = "sound",
            title = "Sound & vibration",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.SOUND_SETTINGS",
            keywords = listOf("sound", "volume", "ringtone", "vibrate", "silent"),
        ),
        SettingsShortcut(
            id = "accessibility",
            title = "Accessibility",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.ACCESSIBILITY_SETTINGS",
            keywords = listOf("accessibility", "a11y"),
        ),
        // Note: APPLICATION_DETAILS_SETTINGS is per-package; MANAGE_APPLICATIONS_SETTINGS is
        // the generic "all installed apps" screen.
        SettingsShortcut(
            id = "installed_apps",
            title = "Installed apps",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.MANAGE_APPLICATIONS_SETTINGS",
            keywords = listOf("apps", "applications", "installed apps"),
        ),
        SettingsShortcut(
            id = "default_apps",
            title = "Default apps",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.MANAGE_DEFAULT_APPS_SETTINGS",
            keywords = listOf("default", "default apps", "launcher", "home app", "browser"),
        ),
        SettingsShortcut(
            id = "location",
            title = "Location",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.LOCATION_SOURCE_SETTINGS",
            keywords = listOf("location", "gps"),
        ),
        SettingsShortcut(
            id = "security",
            title = "Security",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.SECURITY_SETTINGS",
            keywords = listOf("security", "lock", "pin", "password"),
        ),
        SettingsShortcut(
            id = "about_phone",
            title = "About phone",
            subtitle = SYSTEM_SUBTITLE,
            action = "android.settings.DEVICE_INFO_SETTINGS",
            keywords = listOf("about", "about phone", "android version", "build"),
        ),
    )

    /**
     * Scores catalog entries against [query]. Best matches: id/title prefix (0) < exact
     * keyword (1) < keyword prefix (2) < title contains (4) < keyword contains (6).
     *
     * [availableActions], when non-null, filters out entries whose action is not present
     * (e.g. resolved against the device's PackageManager beforehand).
     */
    fun search(
        query: String,
        limit: Int = 3,
        availableActions: Set<String>? = null,
    ): List<SettingsShortcut> {
        val q = query.trim().lowercase()
        if (q.length < 2 || limit <= 0) return emptyList()

        return all
            .asSequence()
            .filter { availableActions == null || it.action in availableActions }
            .map { item ->
                val score = when {
                    item.id.lowercase().startsWith(q) || item.title.lowercase().startsWith(q) -> 0
                    item.keywords.any { it.lowercase() == q } -> 1
                    item.keywords.any { it.lowercase().startsWith(q) } -> 2
                    item.title.lowercase().contains(q) -> 4
                    item.keywords.any { it.lowercase().contains(q) } -> 6
                    else -> null
                }
                if (score == null) null else item to score
            }
            .filterNotNull()
            .sortedWith(
                compareBy<Pair<SettingsShortcut, Int>> { it.second }
                    .thenBy { it.first.title.lowercase() },
            )
            .take(limit)
            .map { it.first }
            .toList()
    }
}
