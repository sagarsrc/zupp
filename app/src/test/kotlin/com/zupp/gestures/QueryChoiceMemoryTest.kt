package com.zupp.gestures

import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.QueryChoiceBoost
import com.zupp.gestures.data.QueryChoiceMemory
import com.zupp.gestures.data.QueryChoiceMemoryCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueryChoiceMemoryTest {

    // --- QueryChoiceMemoryCodec ---

    @Test
    fun codecRoundTripsEntries() {
        val map = mapOf(
            "food" to "in.swiggy.android/.MainActivity",
            "pay" to "net.one97.paytm/.MainActivity",
        )
        val decoded = QueryChoiceMemoryCodec.decode(QueryChoiceMemoryCodec.encode(map))
        assertEquals(map, decoded.toMap())
    }

    @Test
    fun codecRoundTripsUnicodeAndSpecialCharacters() {
        val map = mapOf(
            "swiggy & co" to "in.swiggy.android/.MainActivity",
            "café ☕" to "com.cafe.app/Main",
            "tabs\tand\nnewlines" to "pkg/Act",
        )
        val decoded = QueryChoiceMemoryCodec.decode(QueryChoiceMemoryCodec.encode(map))
        assertEquals(map, decoded.toMap())
    }

    @Test
    fun codecEncodeSortsKeysDeterministically() {
        val first = QueryChoiceMemoryCodec.encode(mapOf("b" to "2", "a" to "1", "c" to "3"))
        val second = QueryChoiceMemoryCodec.encode(mapOf("c" to "3", "a" to "1", "b" to "2"))
        assertEquals(first, second)
    }

    @Test
    fun codecDecodeNeverThrowsOnGarbage() {
        assertTrue(QueryChoiceMemoryCodec.decode(null).isEmpty())
        assertTrue(QueryChoiceMemoryCodec.decode("").isEmpty())
        assertTrue(QueryChoiceMemoryCodec.decode("   ").isEmpty())
        assertTrue(QueryChoiceMemoryCodec.decode("not the format at all").isEmpty())
        assertTrue(QueryChoiceMemoryCodec.decode("\t").isEmpty())
        assertTrue(QueryChoiceMemoryCodec.decode("noseparator").isEmpty())
        // Malformed percent escapes are skipped, not fatal.
        assertTrue(QueryChoiceMemoryCodec.decode("bad%\tkey").isEmpty())
    }

    @Test
    fun codecDecodeSkipsMalformedLinesButKeepsGoodOnes() {
        val good = QueryChoiceMemoryCodec.encode(mapOf("food" to "pkg/Act"))
        val mixed = "garbage line\n$good\n\t\nkeyonly\n"
        val decoded = QueryChoiceMemoryCodec.decode(mixed)
        assertEquals(mapOf("food" to "pkg/Act"), decoded.toMap())
    }

    // --- normalization ---

    @Test
    fun normalizeQueryTrimsAndLowercases() {
        assertEquals("swiggy", QueryChoiceMemory.normalizeQuery("  SWIGGY  "))
        assertEquals("food order", QueryChoiceMemory.normalizeQuery("\tFood Order\n"))
        assertNull(QueryChoiceMemory.normalizeQuery(""))
        assertNull(QueryChoiceMemory.normalizeQuery("   "))
    }

    // --- QueryChoiceBoost ---

    @Test
    fun boostPrependsRememberedAppFromAppsByKeyEvenWhenNotInMatches() {
        // "food" text-matches Zomato and Eats, but the user always picks Swiggy.
        val zomato = app("com.zomato", "Zomato")
        val eats = app("com.ubercab.eats", "Uber Eats")
        val swiggy = app("in.swiggy.android", "Swiggy")
        val matches = listOf(zomato, eats)
        val appsByKey = listOf(zomato, eats, swiggy).associateBy { it.key }

        val boosted = QueryChoiceBoost.apply(matches, appsByKey, "food", swiggy.key)

        assertEquals(listOf(swiggy, zomato, eats), boosted)
    }

    @Test
    fun boostDedupesRememberedAppAlreadyInMatches() {
        val swiggy = app("in.swiggy.android", "Swiggy")
        val other = app("com.other", "Other Food")
        val matches = listOf(other, swiggy)
        val appsByKey = matches.associateBy { it.key }

        val boosted = QueryChoiceBoost.apply(matches, appsByKey, "food", swiggy.key)

        assertEquals(listOf(swiggy, other), boosted)
        assertEquals(2, boosted.size)
    }

    @Test
    fun boostLeavesOrderUnchangedWhenRememberedAppIsAlreadyFirst() {
        val swiggy = app("in.swiggy.android", "Swiggy")
        val other = app("com.other", "Other")
        val matches = listOf(swiggy, other)

        assertEquals(
            matches,
            QueryChoiceBoost.apply(matches, emptyMap(), "swi", swiggy.key),
        )
    }

    @Test
    fun boostLeavesMatchesUnchangedForBlankQueryOrKey() {
        val a = app("com.a", "Alpha")
        val b = app("com.b", "Beta")
        val matches = listOf(a, b)
        val appsByKey = matches.associateBy { it.key }

        assertEquals(matches, QueryChoiceBoost.apply(matches, appsByKey, " ", a.key))
        assertEquals(matches, QueryChoiceBoost.apply(matches, appsByKey, "alp", null))
        assertEquals(matches, QueryChoiceBoost.apply(matches, appsByKey, "alp", "  "))
    }

    @Test
    fun boostIgnoresRememberedKeyForUninstalledApps() {
        val a = app("com.a", "Alpha")
        val matches = listOf(a)

        // Neither in matches nor in appsByKey → stale key, no boost.
        assertEquals(
            matches,
            QueryChoiceBoost.apply(matches, emptyMap(), "alp", "com.gone/.MainActivity"),
        )
    }

    @Test
    fun boostHandlesEmptyMatchesWithInstalledRememberedApp() {
        val swiggy = app("in.swiggy.android", "Swiggy")
        val appsByKey = mapOf(swiggy.key to swiggy)

        val boosted = QueryChoiceBoost.apply(emptyList(), appsByKey, "food", swiggy.key)

        assertEquals(listOf(swiggy), boosted)
    }

    private fun app(packageName: String, label: String) = AppInfo(
        packageName = packageName,
        activityName = ".MainActivity",
        label = label,
    )
}
