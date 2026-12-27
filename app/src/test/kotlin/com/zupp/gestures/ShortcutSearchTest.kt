package com.zupp.gestures

import com.zupp.gestures.data.ShortcutCandidate
import com.zupp.gestures.data.ShortcutSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutSearchTest {

    private fun shortcut(
        packageName: String,
        id: String,
        label: String,
        appLabel: String = "App $packageName",
    ) = ShortcutCandidate(packageName, id, label, appLabel)

    @Test
    fun queryShorterThanTwoReturnsEmpty() {
        val items = listOf(shortcut("a", "1", "Incognito tab"))
        assertTrue(ShortcutSearch.rankShortcuts(items, "").isEmpty())
        assertTrue(ShortcutSearch.rankShortcuts(items, " ").isEmpty())
        assertTrue(ShortcutSearch.rankShortcuts(items, "i").isEmpty())
    }

    @Test
    fun zeroOrNegativeLimitReturnsEmpty() {
        val items = listOf(shortcut("a", "1", "Incognito tab"))
        assertTrue(ShortcutSearch.rankShortcuts(items, "inc", limit = 0).isEmpty())
        assertTrue(ShortcutSearch.rankShortcuts(items, "inc", limit = -1).isEmpty())
    }

    @Test
    fun labelPrefixBeatsCrossWordMatch() {
        // "incognito" matches the label directly (score 0 via prefix).
        val direct = shortcut("com.chrome", "incognito", "Incognito tab", "Chrome")
        // "chrome incognito" style query "incognito chr..." — test with a query that only
        // matches cross-word: "new tab chrome" vs direct label.
        val crossWord = shortcut("com.other", "nt", "New tab", "Chrome Incognito Browser")

        val ranked = ShortcutSearch.rankShortcuts(listOf(crossWord, direct), "incognito")
        assertEquals(direct, ranked.first())
    }

    @Test
    fun crossWordMatchWithPlusTwentyPenaltyRanksBelowDirectLabelHit() {
        val direct = shortcut("com.chrome", "inc", "Incognito tab", "Chrome")
        val crossOnly = shortcut("com.x", "y", "Zeta shortcut", "Incognito Corp")

        val ranked = ShortcutSearch.rankShortcuts(listOf(crossOnly, direct), "incognito")
        assertEquals(listOf(direct, crossOnly), ranked)
    }

    @Test
    fun dedupeByKeyAndRespectLimit() {
        val dup1 = shortcut("com.a", "s1", "Search")
        val dup2 = shortcut("com.a", "s1", "Search") // same package:id key
        val other1 = shortcut("com.b", "s2", "Settings")
        val other2 = shortcut("com.c", "s3", "Send")
        val other3 = shortcut("com.d", "s4", "Secure")

        val ranked = ShortcutSearch.rankShortcuts(
            listOf(dup1, dup2, other1, other2, other3),
            "se",
            limit = 3,
        )
        assertEquals(3, ranked.size)
        assertEquals(1, ranked.count { ShortcutSearch.keyOf(it) == "com.a:s1" })
    }

    @Test
    fun keyOfIsUniquePerPackageAndId() {
        val a = shortcut("com.a", "1", "One")
        val b = shortcut("com.a", "2", "Two")
        val c = shortcut("com.b", "1", "One")
        assertEquals("com.a:1", ShortcutSearch.keyOf(a))
        val keys = setOf(ShortcutSearch.keyOf(a), ShortcutSearch.keyOf(b), ShortcutSearch.keyOf(c))
        assertEquals(3, keys.size)
    }

    @Test
    fun tiesBreakByLabelThenAppLabel() {
        val bLabel = shortcut("com.b", "1", "Bxc", "Alpha")
        val aLabel = shortcut("com.a", "2", "Axc", "Zeta")
        val ranked = ShortcutSearch.rankShortcuts(listOf(bLabel, aLabel), "xc")
        // Both are substring matches at the same index -> label lowercase asc.
        assertEquals("Axc", ranked.first().label)
    }
}
