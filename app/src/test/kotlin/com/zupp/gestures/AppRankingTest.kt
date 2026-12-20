package com.zupp.gestures

import com.zupp.gestures.data.AppRanking
import com.zupp.gestures.data.AppUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRankingTest {
    private val day = 24L * 60L * 60L * 1000L
    private val now = 1_800_000_000_000L

    @Test
    fun freshlyUsedBeatsOlderOneOff() {
        val usage = mapOf(
            "old" to AppUsage(count = 1, lastUsedMs = now - 3 * day),
            "fresh" to AppUsage(count = 1, lastUsedMs = now - 60_000L),
        )
        assertEquals(
            listOf("fresh", "old"),
            AppRanking.rank(listOf("old", "fresh"), usage, now, limit = 8),
        )
    }

    @Test
    fun frequentBeatsSingleFreshLaunch() {
        val usage = mapOf(
            "daily" to AppUsage(count = 20, lastUsedMs = now - day),
            "once" to AppUsage(count = 1, lastUsedMs = now),
        )
        assertEquals(
            listOf("daily", "once"),
            AppRanking.rank(listOf("once", "daily"), usage, now, limit = 8),
        )
    }

    @Test
    fun latestLaunchJumpsToTopAmongEqualCounts() {
        val usage = mapOf(
            "a" to AppUsage(count = 5, lastUsedMs = now - 2 * day),
            "b" to AppUsage(count = 5, lastUsedMs = now - 3 * day),
            "c" to AppUsage(count = 5, lastUsedMs = now),
        )
        assertEquals(
            listOf("c", "a", "b"),
            AppRanking.rank(listOf("a", "b", "c"), usage, now, limit = 3),
        )
    }

    @Test
    fun staleAppsDecayOutOfTopList() {
        val usage = mapOf(
            "ancient" to AppUsage(count = 1, lastUsedMs = now - 365 * day),
            "fresh" to AppUsage(count = 1, lastUsedMs = now),
        )
        assertEquals(
            listOf("fresh"),
            AppRanking.rank(listOf("ancient", "fresh"), usage, now, limit = 8),
        )
    }

    @Test
    fun uninstalledOrUnknownKeysAreIgnored() {
        val usage = mapOf("installed" to AppUsage(count = 3, lastUsedMs = now))
        assertEquals(
            listOf("installed"),
            AppRanking.rank(listOf("installed"), usage, now, limit = 8),
        )
    }

    @Test
    fun limitIsRespectedAndScoresArePositive() {
        val usage = (1..10).associate { "k$it" to AppUsage(count = it, lastUsedMs = now - it * 1000L) }
        val ranked = AppRanking.rank(usage.keys.toList(), usage, now, limit = 4)
        assertEquals(4, ranked.size)
        assertTrue(ranked.all { it in usage })
    }
}
