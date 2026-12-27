package com.zupp.gestures

import com.zupp.gestures.data.SpotlightSettingsCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightSettingsCatalogTest {

    @Test
    fun catalogHasExpectedEntries() {
        assertTrue(SpotlightSettingsCatalog.all.size >= 14)
        val actions = SpotlightSettingsCatalog.all.map { it.action }.toSet()
        assertTrue("android.settings.WIFI_SETTINGS" in actions)
        assertTrue("android.settings.BLUETOOTH_SETTINGS" in actions)
        assertTrue("android.settings.MANAGE_DEFAULT_APPS_SETTINGS" in actions)
        assertTrue("android.settings.DEVICE_INFO_SETTINGS" in actions)
    }

    @Test
    fun wifiKeywordFindsWifi() {
        val results = SpotlightSettingsCatalog.search("wifi")
        assertEquals("Wi-Fi", results.first().title)
        assertEquals("android.settings.WIFI_SETTINGS", results.first().action)
    }

    @Test
    fun btKeywordFindsBluetooth() {
        val results = SpotlightSettingsCatalog.search("bt")
        assertEquals("Bluetooth", results.first().title)
    }

    @Test
    fun exactKeywordBeatsContains() {
        // "vpn" is an exact keyword (score 1); nothing else should outrank it.
        val results = SpotlightSettingsCatalog.search("vpn")
        assertEquals("VPN", results.first().title)
    }

    @Test
    fun availableActionsFilterExcludesUnavailable() {
        val results = SpotlightSettingsCatalog.search(
            "wifi",
            availableActions = setOf("android.settings.BLUETOOTH_SETTINGS"),
        )
        assertTrue(results.none { it.action == "android.settings.WIFI_SETTINGS" })
    }

    @Test
    fun nullAvailableActionsMeansNoFiltering() {
        val results = SpotlightSettingsCatalog.search("wifi", availableActions = null)
        assertTrue(results.any { it.action == "android.settings.WIFI_SETTINGS" })
    }

    @Test
    fun singleCharacterQueryReturnsEmpty() {
        assertTrue(SpotlightSettingsCatalog.search("w").isEmpty())
        assertTrue(SpotlightSettingsCatalog.search(" ").isEmpty())
        assertTrue(SpotlightSettingsCatalog.search("").isEmpty())
    }

    @Test
    fun limitIsRespected() {
        val results = SpotlightSettingsCatalog.search("s", limit = 2)
        assertTrue(results.isEmpty()) // length < 2

        val many = SpotlightSettingsCatalog.search("se", limit = 2)
        assertTrue(many.size <= 2)

        assertTrue(SpotlightSettingsCatalog.search("wifi", limit = 0).isEmpty())
    }

    @Test
    fun unknownQueryReturnsEmpty() {
        assertTrue(SpotlightSettingsCatalog.search("zzzznotathing").isEmpty())
    }
}
