package com.zupp.gestures

import com.zupp.gestures.data.AccentPreference
import com.zupp.gestures.data.AppearanceResolver
import com.zupp.gestures.data.SystemThemeMode
import com.zupp.gestures.data.ThemedIconsPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceModeTest {
    @Test
    fun systemThemeModeRoundtripsAllEntries() {
        for (entry in SystemThemeMode.entries) {
            assertEquals(entry, SystemThemeMode.fromPref(entry.prefValue))
        }
    }

    @Test
    fun systemThemeModeUnknownFallsBackToSystem() {
        assertEquals(SystemThemeMode.SYSTEM, SystemThemeMode.fromPref(null))
        assertEquals(SystemThemeMode.SYSTEM, SystemThemeMode.fromPref(""))
        assertEquals(SystemThemeMode.SYSTEM, SystemThemeMode.fromPref("bogus"))
        assertEquals(SystemThemeMode.SYSTEM, SystemThemeMode.fromPref("SYSTEM"))
    }

    @Test
    fun accentPreferenceRoundtripsAllEntries() {
        for (entry in AccentPreference.entries) {
            assertEquals(entry, AccentPreference.fromPref(entry.prefValue))
        }
    }

    @Test
    fun accentPreferenceUnknownFallsBackToSystem() {
        assertEquals(AccentPreference.SYSTEM, AccentPreference.fromPref(null))
        assertEquals(AccentPreference.SYSTEM, AccentPreference.fromPref(""))
        assertEquals(AccentPreference.SYSTEM, AccentPreference.fromPref("dynamic"))
    }

    @Test
    fun themedIconsPreferenceRoundtripsAllEntries() {
        for (entry in ThemedIconsPreference.entries) {
            assertEquals(entry, ThemedIconsPreference.fromPref(entry.prefValue))
        }
    }

    @Test
    fun themedIconsPreferenceUnknownFallsBackToSystem() {
        assertEquals(ThemedIconsPreference.SYSTEM, ThemedIconsPreference.fromPref(null))
        assertEquals(ThemedIconsPreference.SYSTEM, ThemedIconsPreference.fromPref(""))
        assertEquals(ThemedIconsPreference.SYSTEM, ThemedIconsPreference.fromPref("true"))
    }

    @Test
    fun resolveDarkModeFollowsSystemByDefault() {
        assertTrue(AppearanceResolver.resolveDarkMode(SystemThemeMode.SYSTEM, systemDark = true))
        assertFalse(AppearanceResolver.resolveDarkMode(SystemThemeMode.SYSTEM, systemDark = false))
    }

    @Test
    fun resolveDarkModeExplicitOverridesSystem() {
        assertTrue(AppearanceResolver.resolveDarkMode(SystemThemeMode.DARK, systemDark = false))
        assertTrue(AppearanceResolver.resolveDarkMode(SystemThemeMode.DARK, systemDark = true))
        assertFalse(AppearanceResolver.resolveDarkMode(SystemThemeMode.LIGHT, systemDark = true))
        assertFalse(AppearanceResolver.resolveDarkMode(SystemThemeMode.LIGHT, systemDark = false))
    }

    @Test
    fun resolveThemedIconsFollowsSystemByDefault() {
        assertTrue(AppearanceResolver.resolveThemedIconsEnabled(ThemedIconsPreference.SYSTEM, systemEnabled = true))
        assertFalse(AppearanceResolver.resolveThemedIconsEnabled(ThemedIconsPreference.SYSTEM, systemEnabled = false))
    }

    @Test
    fun resolveThemedIconsExplicitOverridesSystem() {
        assertTrue(AppearanceResolver.resolveThemedIconsEnabled(ThemedIconsPreference.ON, systemEnabled = false))
        assertTrue(AppearanceResolver.resolveThemedIconsEnabled(ThemedIconsPreference.ON, systemEnabled = true))
        assertFalse(AppearanceResolver.resolveThemedIconsEnabled(ThemedIconsPreference.OFF, systemEnabled = true))
        assertFalse(AppearanceResolver.resolveThemedIconsEnabled(ThemedIconsPreference.OFF, systemEnabled = false))
    }

    @Test
    fun spotlightScrimExplicitOverrideIgnoresSystemAndWallpaper() {
        for (wallpaper in listOf(false, true)) {
            for (dark in listOf(false, true)) {
                val alpha = AppearanceResolver.resolveSpotlightScrimAlpha(
                    pref = 0.42f,
                    wallpaperEnabled = wallpaper,
                    wallpaperDim = 0.8f,
                    dark = dark,
                )
                assertEquals(0.42f, alpha, 0.0001f)
            }
        }
    }

    @Test
    fun spotlightScrimAutoWithoutWallpaper() {
        assertEquals(
            0.93f,
            AppearanceResolver.resolveSpotlightScrimAlpha(
                pref = -1f,
                wallpaperEnabled = false,
                wallpaperDim = 0.4f,
                dark = true,
            ),
            0.0001f,
        )
        assertEquals(
            0.95f,
            AppearanceResolver.resolveSpotlightScrimAlpha(
                pref = -1f,
                wallpaperEnabled = false,
                wallpaperDim = 0.4f,
                dark = false,
            ),
            0.0001f,
        )
    }

    @Test
    fun spotlightScrimAutoWithWallpaperUsesMaxOfFloorAndDim() {
        assertEquals(
            0.70f,
            AppearanceResolver.resolveSpotlightScrimAlpha(
                pref = -1f,
                wallpaperEnabled = true,
                wallpaperDim = 0.4f,
                dark = true,
            ),
            0.0001f,
        )
        assertEquals(
            0.80f,
            AppearanceResolver.resolveSpotlightScrimAlpha(
                pref = -1f,
                wallpaperEnabled = true,
                wallpaperDim = 0.8f,
                dark = true,
            ),
            0.0001f,
        )
        assertEquals(
            0.76f,
            AppearanceResolver.resolveSpotlightScrimAlpha(
                pref = -1f,
                wallpaperEnabled = true,
                wallpaperDim = 0.4f,
                dark = false,
            ),
            0.0001f,
        )
        assertEquals(
            0.80f,
            AppearanceResolver.resolveSpotlightScrimAlpha(
                pref = -1f,
                wallpaperEnabled = true,
                wallpaperDim = 0.8f,
                dark = false,
            ),
            0.0001f,
        )
    }

    @Test
    fun drawerScrimExplicitOverrideIgnoresSystemAndWallpaper() {
        for (wallpaper in listOf(false, true)) {
            for (dark in listOf(false, true)) {
                val alpha = AppearanceResolver.resolveDrawerScrimAlpha(
                    pref = 0.42f,
                    wallpaperEnabled = wallpaper,
                    wallpaperDim = 0.8f,
                    dark = dark,
                )
                assertEquals(0.42f, alpha, 0.0001f)
            }
        }
    }

    @Test
    fun drawerScrimAutoUsesWallpaperDimOrFullScrim() {
        assertEquals(
            0.93f,
            AppearanceResolver.resolveDrawerScrimAlpha(
                pref = -1f,
                wallpaperEnabled = true,
                wallpaperDim = 0.4f,
                dark = true,
            ),
            0.0001f,
        )
        assertEquals(
            0.93f,
            AppearanceResolver.resolveDrawerScrimAlpha(
                pref = -1f,
                wallpaperEnabled = true,
                wallpaperDim = 0.4f,
                dark = false,
            ),
            0.0001f,
        )
        assertEquals(
            1f,
            AppearanceResolver.resolveDrawerScrimAlpha(
                pref = -1f,
                wallpaperEnabled = false,
                wallpaperDim = 0.4f,
                dark = true,
            ),
            0.0001f,
        )
        assertEquals(
            1f,
            AppearanceResolver.resolveDrawerScrimAlpha(
                pref = -1f,
                wallpaperEnabled = false,
                wallpaperDim = 0.4f,
                dark = false,
            ),
            0.0001f,
        )
    }

    @Test
    fun scrimBoundsClampingWorks() {
        // Spotlight: 0.15..0.99
        assertEquals(
            0.15f,
            AppearanceResolver.resolveSpotlightScrimAlpha(0.01f, wallpaperEnabled = false, wallpaperDim = 0.4f, dark = true),
            0.0001f,
        )
        assertEquals(
            0.99f,
            AppearanceResolver.resolveSpotlightScrimAlpha(1.5f, wallpaperEnabled = false, wallpaperDim = 0.4f, dark = true),
            0.0001f,
        )
        assertEquals(
            0.99f,
            AppearanceResolver.resolveSpotlightScrimAlpha(-1f, wallpaperEnabled = true, wallpaperDim = 1f, dark = true),
            0.0001f,
        )
        // Drawer: 0.15..1.0
        assertEquals(
            0.15f,
            AppearanceResolver.resolveDrawerScrimAlpha(0.01f, wallpaperEnabled = false, wallpaperDim = 0.4f, dark = true),
            0.0001f,
        )
        assertEquals(
            1f,
            AppearanceResolver.resolveDrawerScrimAlpha(2f, wallpaperEnabled = false, wallpaperDim = 0.4f, dark = true),
            0.0001f,
        )
        assertEquals(
            1f,
            AppearanceResolver.resolveDrawerScrimAlpha(-1f, wallpaperEnabled = true, wallpaperDim = 1f, dark = false),
            0.0001f,
        )
    }
}
