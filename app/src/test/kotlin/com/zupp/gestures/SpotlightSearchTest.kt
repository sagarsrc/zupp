package com.zupp.gestures

import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppUsage
import com.zupp.gestures.data.SpotlightSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotlightSearchTest {
    private val nowMs = 10_000_000L

    @Test
    fun prefixRanksBeforeSubstringAndSubsequence() {
        val prefix = app("prefix", "Abcdef")
        val substring = app("substring", "xxAbc")
        val subsequence = app("subsequence", "a-b-c")

        val ranked = SpotlightSearch.rankMatches(
            apps = listOf(subsequence, substring, prefix),
            query = "abc",
            nowMs = nowMs,
        )

        assertEquals(listOf(prefix, substring, subsequence), ranked)
    }

    @Test
    fun matchingIsCaseInsensitive() {
        val swiggy = app("swiggy", "Swiggy")
        val other = app("other", "Other")

        val ranked = SpotlightSearch.rankMatches(
            apps = listOf(other, swiggy),
            query = "sWi",
            nowMs = nowMs,
        )

        assertEquals(listOf(swiggy), ranked)
    }

    @Test
    fun blankQueryReturnsNoMatches() {
        val apps = listOf(app("one", "One"), app("two", "Two"))

        assertTrue(SpotlightSearch.rankMatches(apps, "  \t ", nowMs = nowMs).isEmpty())
    }

    @Test
    fun packageNameFallbackRanksBelowLabelMatch() {
        val labelMatch = app("in.swiggy.android", "Swiggy")
        val packageMatch = app("com.swi.tools", "Utilities")

        val ranked = SpotlightSearch.rankMatches(
            apps = listOf(packageMatch, labelMatch),
            query = "swi",
            nowMs = nowMs,
        )

        assertEquals(listOf(labelMatch, packageMatch), ranked)
    }

    @Test
    fun usageBreaksTiesBetweenEqualMatches() {
        val lessUsed = app("less", "Same")
        val moreUsed = app("more", "Same")
        val usage = mapOf(
            lessUsed.key to AppUsage(count = 1, lastUsedMs = nowMs),
            moreUsed.key to AppUsage(count = 20, lastUsedMs = nowMs),
        )

        val ranked = SpotlightSearch.rankMatches(
            apps = listOf(lessUsed, moreUsed),
            query = "same",
            usage = usage,
            nowMs = nowMs,
        )

        assertEquals(listOf(moreUsed, lessUsed), ranked)
    }

    @Test
    fun topHitForNonEmptyQueryIsFirstMatch() {
        val first = app("first", "Swiggy")
        val second = app("second", "Swiggy Clone")
        val recent = app("recent", "Recent")

        assertEquals(
            first,
            SpotlightSearch.topHit(
                matches = listOf(first, second),
                recents = listOf(recent),
                apps = listOf(second, recent),
                usage = emptyMap(),
                query = "swi",
                nowMs = nowMs,
            )
        )
    }

    @Test
    fun topHitForEmptyQueryPrefersRecents() {
        val recent = app("recent", "Recent")
        val used = app("used", "Used")

        assertEquals(
            recent,
            SpotlightSearch.topHit(
                matches = emptyList(),
                recents = listOf(recent),
                apps = listOf(used, recent),
                usage = mapOf(used.key to AppUsage(count = 50, lastUsedMs = nowMs)),
                query = " ",
                nowMs = nowMs,
            )
        )
    }

    @Test
    fun topHitWithoutRecentsUsesUsageThenFirstApp() {
        val first = app("first", "First")
        val used = app("used", "Used")
        val usage = mapOf(used.key to AppUsage(count = 3, lastUsedMs = nowMs))

        assertEquals(
            used,
            SpotlightSearch.topHit(emptyList(), emptyList(), listOf(first, used), usage, "", nowMs)
        )
        assertEquals(
            first,
            SpotlightSearch.topHit(
                emptyList(), emptyList(), listOf(first, used), emptyMap(), "", nowMs
            )
        )
        assertNull(SpotlightSearch.topHit(emptyList(), emptyList(), emptyList(), emptyMap(), ""))
    }

    @Test
    fun suggestedAppsDedupesAndRespectsLimit() {
        val recentA = app("recent-a", "Recent A")
        val recentB = app("recent-b", "Recent B")
        val used = app("used", "Used")
        val fallback = app("fallback", "Fallback")
        val apps = listOf(fallback, used, recentA, recentB)
        val usage = mapOf(
            used.key to AppUsage(count = 10, lastUsedMs = nowMs),
            fallback.key to AppUsage(count = 1, lastUsedMs = nowMs),
        )

        val suggested = SpotlightSearch.suggestedApps(
            apps = apps,
            recents = listOf(recentB, recentB, recentA),
            usage = usage,
            limit = 3,
            nowMs = nowMs,
        )

        assertEquals(listOf(recentB, recentA, used), suggested)
        assertEquals(3, suggested.size)
        assertEquals(suggested.map { it.key }.distinct().size, suggested.size)
    }

    @Test
    fun suggestedAppsFillsRemainingSlotsInLabelOrder() {
        val zebra = app("zebra", "Zebra")
        val alpha = app("alpha", "Alpha")
        val recent = app("recent", "Recent")

        val suggested = SpotlightSearch.suggestedApps(
            apps = listOf(zebra, alpha, recent),
            recents = listOf(recent),
            usage = emptyMap(),
            limit = 8,
            nowMs = nowMs,
        )

        assertEquals(listOf(recent, alpha, zebra), suggested)
    }

    private fun app(packageName: String, label: String) = AppInfo(
        packageName = packageName,
        activityName = ".MainActivity",
        label = label,
    )
}
