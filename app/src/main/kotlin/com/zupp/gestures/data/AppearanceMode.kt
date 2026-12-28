package com.zupp.gestures.data

/**
 * Pure-JVM appearance preference model (no Android/Compose imports so unit tests run cleanly).
 *
 * System is always the default; explicit user choices override system. Scrim sliders use a
 * negative sentinel (-1f) for AUTO, meaning "follow system/wallpaper".
 */

enum class SystemThemeMode(val prefValue: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromPref(value: String?): SystemThemeMode =
            entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

enum class AccentPreference(val prefValue: String) {
    SYSTEM("system"),
    WALLPAPER("wallpaper"),
    DEFAULT("default"); // "Zupp" label in UI

    companion object {
        fun fromPref(value: String?): AccentPreference =
            entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

/** Tint colour laid over the real wallpaper behind Home (opacity is the wallpaper wash slider). */
enum class WallpaperWashTone(val prefValue: String) {
    AUTO("auto"), // cream in light theme, deep charcoal in dark theme
    CREAM("cream"),
    CHARCOAL("charcoal");

    companion object {
        fun fromPref(value: String?): WallpaperWashTone =
            entries.firstOrNull { it.prefValue == value } ?: AUTO
    }
}

enum class ThemedIconsPreference(val prefValue: String) {
    SYSTEM("system"),
    ON("on"),
    OFF("off");

    companion object {
        fun fromPref(value: String?): ThemedIconsPreference =
            entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

object AppearanceResolver {
    const val AUTO_SCRIM = -1f
    const val MIN_SCRIM = 0.15f
    const val MAX_SPOTLIGHT_SCRIM = 0.99f
    const val MAX_DRAWER_SCRIM = 1f

    fun resolveDarkMode(mode: SystemThemeMode, systemDark: Boolean): Boolean = when (mode) {
        SystemThemeMode.SYSTEM -> systemDark
        SystemThemeMode.DARK -> true
        SystemThemeMode.LIGHT -> false
    }

    fun resolveThemedIconsEnabled(pref: ThemedIconsPreference, systemEnabled: Boolean): Boolean = when (pref) {
        ThemedIconsPreference.SYSTEM -> systemEnabled
        ThemedIconsPreference.ON -> true
        ThemedIconsPreference.OFF -> false
    }

    /**
     * Scrim Pref < 0f means AUTO (follow system/wallpaper); >= 0f means explicit user opacity
     * override. Spotlight clamps to 0.15..0.99.
     */
    fun resolveSpotlightScrimAlpha(
        pref: Float,
        wallpaperEnabled: Boolean,
        wallpaperDim: Float,
        dark: Boolean,
    ): Float {
        if (pref >= 0f) return pref.coerceIn(MIN_SCRIM, MAX_SPOTLIGHT_SCRIM)
        val auto = if (wallpaperEnabled) {
            if (dark) maxOf(0.70f, wallpaperDim) else maxOf(0.76f, wallpaperDim)
        } else {
            if (dark) 0.93f else 0.95f
        }
        return auto.coerceIn(MIN_SCRIM, MAX_SPOTLIGHT_SCRIM)
    }

    /**
     * Scrim Pref < 0f means AUTO (follow system/wallpaper); >= 0f means explicit user opacity
     * override. Drawer clamps to 0.15..1.0.
     */
    fun resolveDrawerScrimAlpha(
        pref: Float,
        wallpaperEnabled: Boolean,
        wallpaperDim: Float,
        dark: Boolean,
    ): Float {
        if (pref >= 0f) return pref.coerceIn(MIN_SCRIM, MAX_DRAWER_SCRIM)
        val auto = if (wallpaperEnabled) {
            maxOf(0.93f, wallpaperDim)
        } else {
            1f
        }
        return auto.coerceIn(MIN_SCRIM, MAX_DRAWER_SCRIM)
    }
}
