package com.zupp.gestures

import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.IconCacheEntry
import com.zupp.gestures.data.IconCacheIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class IconCacheIndexTest {

    private fun entry(
        appKey: String,
        stamp: Long = 100L,
        densityDpi: Int = 420,
        iconPx: Int = 147,
        label: String = "App",
        hasMono: Boolean = false,
        monoChecked: Boolean = hasMono,
    ) = IconCacheEntry(
        appKey = appKey,
        stamp = stamp,
        densityDpi = densityDpi,
        iconPx = iconPx,
        label = label,
        hasMono = hasMono,
        monoChecked = monoChecked,
    )

    // --- Codec ---

    @Test
    fun codecRoundTripsEntries() {
        val entries = listOf(
            entry("com.swiggy/.MainActivity", stamp = 111L, label = "Swiggy", hasMono = true),
            entry("com.whatsapp/com.whatsapp.Main", stamp = 222L, label = "WhatsApp", densityDpi = 480),
        )
        val decoded = IconCacheIndex.decode(IconCacheIndex.encode(entries))
        assertEquals(entries.map { it.copy(fileName = IconCacheIndex.fileNameFor(it.appKey)) }, decoded)
    }

    @Test
    fun codecRoundTripsUnicodeAndSpecialLabelCharacters() {
        val label = "Café ☕ & Co\tTab\nNewline"
        val key = "com.example.app/com.example.app.\$InnerActivity"
        val entries = listOf(entry(key, label = label, hasMono = true, monoChecked = true))
        val decoded = IconCacheIndex.decode(IconCacheIndex.encode(entries))
        assertEquals(1, decoded.size)
        assertEquals(key, decoded[0].appKey)
        assertEquals(label, decoded[0].label)
        assertTrue(decoded[0].hasMono)
        assertTrue(decoded[0].monoChecked)
    }

    @Test
    fun codecEncodeIsDeterministicRegardlessOfInputOrder() {
        val a = entry("com.a/.Main", stamp = 1, label = "A")
        val b = entry("com.b/.Main", stamp = 2, label = "B")
        val c = entry("com.c/.Main", stamp = 3, label = "C")
        assertEquals(
            IconCacheIndex.encode(listOf(a, b, c)),
            IconCacheIndex.encode(listOf(c, a, b)),
        )
    }

    @Test
    fun decodeSkipsCorruptLinesAndKeepsValidOnes() {
        val good = IconCacheIndex.encode(listOf(entry("com.a/.Main", label = "A")))
        val corrupt = good +
            "not-enough-fields\t123\n" +
            "com.bad/.Main\tnotANumber\t420\t147\t0\t0\tBad\n" +
            "\t1\t420\t147\t0\t0\tBlankKey\n" +
            "com.missing/.Main\t12\n"
        val decoded = IconCacheIndex.decode(corrupt)
        assertEquals(1, decoded.size)
        assertEquals("com.a/.Main", decoded[0].appKey)
    }

    @Test
    fun decodeToleratesNullBlankAndGarbageInput() {
        assertTrue(IconCacheIndex.decode(null).isEmpty())
        assertTrue(IconCacheIndex.decode("").isEmpty())
        assertTrue(IconCacheIndex.decode("   \n\n").isEmpty())
        assertTrue(IconCacheIndex.decode("\u0000\u0001garbage").isEmpty())
    }

    @Test
    fun decodeDeduplicatesByAppKeyKeepingLastEntry() {
        val old = IconCacheIndex.encode(listOf(entry("com.a/.Main", stamp = 1, label = "Old")))
        val new = IconCacheIndex.encode(listOf(entry("com.a/.Main", stamp = 2, label = "New")))
        val decoded = IconCacheIndex.decode(old + new)
        assertEquals(1, decoded.size)
        assertEquals(2L, decoded[0].stamp)
        assertEquals("New", decoded[0].label)
    }

    // --- Freshness filter ---

    @Test
    fun filterFreshAcceptsMatchingStampAndDensity() {
        val entries = listOf(entry("com.a/.Main", stamp = 500, densityDpi = 420, iconPx = 147))
        val fresh = IconCacheIndex.filterFresh(
            entries = entries,
            lastUpdateTimeByPackage = mapOf("com.a" to 500L),
            currentDensity = 420,
            currentIconPx = 147,
        )
        assertEquals(1, fresh.size)
    }

    @Test
    fun filterFreshRejectsUpdatedPackageStamp() {
        val entries = listOf(entry("com.a/.Main", stamp = 500))
        val fresh = IconCacheIndex.filterFresh(
            entries = entries,
            lastUpdateTimeByPackage = mapOf("com.a" to 501L),
            currentDensity = 420,
            currentIconPx = 147,
        )
        assertTrue(fresh.isEmpty())
    }

    @Test
    fun filterFreshRejectsUninstalledPackage() {
        val entries = listOf(entry("com.gone/.Main", stamp = 500))
        val fresh = IconCacheIndex.filterFresh(
            entries = entries,
            lastUpdateTimeByPackage = mapOf("com.other" to 500L),
            currentDensity = 420,
            currentIconPx = 147,
        )
        assertTrue(fresh.isEmpty())
    }

    @Test
    fun filterFreshRejectsDensityOrPixelSizeMismatch() {
        val entry = entry("com.a/.Main", stamp = 500, densityDpi = 420, iconPx = 147)
        val stamps = mapOf("com.a" to 500L)
        assertTrue(IconCacheIndex.filterFresh(listOf(entry), stamps, currentDensity = 480, currentIconPx = 147).isEmpty())
        assertTrue(IconCacheIndex.filterFresh(listOf(entry), stamps, currentDensity = 420, currentIconPx = 168).isEmpty())
        // Null currentIconPx ignores pixel size (backward-compatible filter).
        assertEquals(1, IconCacheIndex.filterFresh(listOf(entry), stamps, currentDensity = 420).size)
    }

    @Test
    fun filterFreshExtractsPackageFromAppKeySubstringBeforeSlash() {
        val entries = listOf(
            entry("com.a/com.a.FirstActivity", stamp = 10),
            entry("com.b/com.b.SecondActivity", stamp = 20),
        )
        val fresh = IconCacheIndex.filterFresh(
            entries = entries,
            lastUpdateTimeByPackage = mapOf("com.a" to 10L, "com.b" to 99L),
            currentDensity = 420,
            currentIconPx = 147,
        )
        assertEquals(listOf("com.a/com.a.FirstActivity"), fresh.map { it.appKey })
    }

    // --- File names ---

    @Test
    fun fileNameForIsStableDistinctAndFilesystemSafe() {
        val first = IconCacheIndex.fileNameFor("com.whatsapp/com.whatsapp.Main")
        val second = IconCacheIndex.fileNameFor("com.whatsapp/com.whatsapp.Main")
        val other = IconCacheIndex.fileNameFor("com.swiggy/com.swiggy.Main")
        assertEquals(first, second)
        assertNotEquals(first, other)
        assertEquals(32, first.length)
        assertTrue(first.all { it in "0123456789abcdef" })
        assertEquals("${first}_icon.webp", IconCacheIndex.iconFileNameFor("com.whatsapp/com.whatsapp.Main"))
        assertEquals("${first}_mono.webp", IconCacheIndex.monoFileNameFor("com.whatsapp/com.whatsapp.Main"))
    }

    // --- Home-priority ordering ---

    @Test
    fun prioritizePackageNamesKeepsPriorityGroupFirstAndRelativeOrder() {
        val keys = listOf(
            "com.drawer.one/.Main",
            "com.home.safari/.Main",
            "com.drawer.two/.Main",
            "com.home.phone/.Main",
            "com.home.safari/.Settings",
            "com.dock.camera/.Main",
        )
        val priority = setOf("com.home.safari", "com.dock.camera", "com.home.phone")
        val ordered = IconCacheIndex.prioritizePackageNames(keys, priority)
        assertEquals(
            listOf(
                "com.home.safari/.Main",
                "com.home.phone/.Main",
                "com.home.safari/.Settings",
                "com.dock.camera/.Main",
                "com.drawer.one/.Main",
                "com.drawer.two/.Main",
            ),
            ordered,
        )
    }

    @Test
    fun prioritizePackageNamesWithoutMatchesReturnsOriginalOrder() {
        val keys = listOf("a/.Main", "b/.Main")
        assertEquals(keys, IconCacheIndex.prioritizePackageNames(keys, emptySet()))
        assertEquals(keys, IconCacheIndex.prioritizePackageNames(keys, setOf("zzz")))
    }

    // --- Reference-preserving merges ---

    @Test
    fun mergePreservingReusesExistingInstanceWhenLabelAndIconsMatch() {
        val existing = listOf(
            AppInfo("com.b", ".Main", "Beta"),
            AppInfo("com.a", ".Main", "Alpha"),
        )
        val fresh = listOf(
            AppInfo("com.a", ".Main", "Alpha"),
            AppInfo("com.b", ".Main", "Beta"),
        )
        val merged = IconCacheIndex.mergePreserving(existing, fresh)
        assertEquals(listOf("com.a/.Main", "com.b/.Main"), merged.map { it.key })
        assertSame(existing[1], merged[0])
        assertSame(existing[0], merged[1])
    }

    @Test
    fun mergePreservingReplacesWhenLabelOrKeyDiffers() {
        val existing = listOf(
            AppInfo("com.a", ".Main", "Old Name"),
            AppInfo("com.removed", ".Main", "Removed"),
        )
        val fresh = listOf(
            AppInfo("com.a", ".Main", "New Name"),
            AppInfo("com.new", ".Main", "New App"),
        )
        val merged = IconCacheIndex.mergePreserving(existing, fresh)
        assertEquals(2, merged.size)
        assertEquals("New Name", merged[0].label)
        assertNotSame(existing[0], merged[0])
        assertEquals("New App", merged[1].label)
        assertTrue(merged.none { it.packageName == "com.removed" })
    }

    @Test
    fun mergePreservingDeduplicatesFreshByKey() {
        val fresh = listOf(
            AppInfo("com.a", ".Main", "Alpha"),
            AppInfo("com.a", ".Main", "Alpha"),
            AppInfo("com.b", ".Main", "Beta"),
        )
        val merged = IconCacheIndex.mergePreserving(emptyList(), fresh)
        assertEquals(listOf("com.a/.Main", "com.b/.Main"), merged.map { it.key })
    }

    @Test
    fun mergePartialUpdatesMatchingKeysAppendsNewAndSortsByLabel() {
        val existingAlpha = AppInfo("com.a", ".Main", "Alpha")
        val existingBeta = AppInfo("com.b", ".Main", "Beta")
        val updatedBeta = AppInfo("com.b", ".Main", "Beta")
        val freshCedar = AppInfo("com.c", ".Main", "Cedar")
        val merged = IconCacheIndex.mergePartial(
            existing = listOf(existingAlpha, existingBeta),
            partial = listOf(updatedBeta, freshCedar),
        )
        assertEquals(listOf("com.a/.Main", "com.b/.Main", "com.c/.Main"), merged.map { it.key })
        assertSame(existingAlpha, merged[0])
        assertSame(existingBeta, merged[1])
        assertSame(freshCedar, merged[2])
    }

    @Test
    fun mergePartialWithEmptyPartialReturnsExistingUnchanged() {
        val existing = listOf(AppInfo("com.a", ".Main", "Alpha"))
        val merged = IconCacheIndex.mergePartial(existing, emptyList())
        assertSame(existing, merged)
    }
}
