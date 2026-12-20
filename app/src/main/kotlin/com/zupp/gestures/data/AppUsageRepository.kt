package com.zupp.gestures.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ln
import kotlin.math.pow

/** Launch count and last-used timestamp for one app key. */
data class AppUsage(
    val count: Int,
    val lastUsedMs: Long,
)

/**
 * Mixed recency (LRU) + frequency ranking used for the App Drawer "Top apps" section.
 *
 * - Recency: exponential decay with a short half-life (2 days) so the freshest launch always
 *   gets a strong boost (LRU behaviour).
 * - Frequency: log-dampened launch count with a long half-life (14 days) so repeatedly used apps
 *   stay near the top even if they were not opened today (most-used behaviour).
 * - Score = recency + 0.65 * frequency. Both terms decay over time, so the list is dynamic:
 *   an app drops out on its own if it stops being used.
 */
object AppRanking {
    private const val DAY_MS = 24.0 * 60.0 * 60.0 * 1000.0
    private const val RECENCY_HALF_LIFE_DAYS = 2.0
    private const val FREQUENCY_HALF_LIFE_DAYS = 14.0
    private const val FREQUENCY_WEIGHT = 0.65
    private const val MIN_SCORE = 0.05

    fun score(usage: AppUsage, nowMs: Long): Double {
        val ageDays = (nowMs - usage.lastUsedMs).coerceAtLeast(0L) / DAY_MS
        val recency = 0.5.pow(ageDays / RECENCY_HALF_LIFE_DAYS)
        val frequency = ln(1.0 + usage.count.coerceAtLeast(0)) *
            0.5.pow(ageDays / FREQUENCY_HALF_LIFE_DAYS)
        return recency + FREQUENCY_WEIGHT * frequency
    }

    /**
     * Returns up to [limit] app keys from [keys] ordered by mixed score, newest/frequent first.
     * Keys without recorded usage are omitted.
     */
    fun rank(
        keys: List<String>,
        usage: Map<String, AppUsage>,
        nowMs: Long,
        limit: Int,
    ): List<String> {
        if (limit <= 0) return emptyList()
        return keys.mapNotNull { key ->
            usage[key]?.let { entry ->
                val s = score(entry, nowMs)
                if (s >= MIN_SCORE) key to s else null
            }
        }.sortedWith(
            compareByDescending<Pair<String, Double>> { it.second }.thenBy { it.first }
        ).take(limit).map { it.first }
    }
}

/**
 * Tracks per-app launch counts and last-used timestamps, persisted in
 * SharedPreferences("zupp_prefs") under "app_usage_v1".
 */
class AppUsageRepository private constructor(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _usage = MutableStateFlow(readAll())
    val usage: StateFlow<Map<String, AppUsage>> = _usage.asStateFlow()

    @Synchronized
    fun record(app: AppInfo, nowMs: Long = System.currentTimeMillis()) {
        val key = app.key
        val current = _usage.value
        val previous = current[key]
        val next = current.toMutableMap()
        next[key] = AppUsage(
            count = ((previous?.count ?: 0) + 1).coerceAtMost(MAX_COUNT),
            lastUsedMs = nowMs,
        )
        val pruned = if (next.size > MAX_ENTRIES) {
            next.entries.sortedByDescending { it.value.lastUsedMs }
                .take(MAX_ENTRIES)
                .associate { it.key to it.value }
        } else {
            next.filterValues { it.lastUsedMs != Long.MIN_VALUE }
        }
        _usage.value = pruned
        try {
            val encoded = pruned.entries.joinToString("\n") { (k, v) ->
                "$k\t${v.count}\t${v.lastUsedMs}"
            }
            prefs.edit().putString(KEY_USAGE, encoded).apply()
        } catch (_: Exception) {
            // Persistence is best-effort; in-memory usage remains valid.
        }
    }

    private fun readAll(): Map<String, AppUsage> = try {
        val raw = prefs.getString(KEY_USAGE, null) ?: return emptyMap()
        buildMap {
            for (line in raw.lineSequence()) {
                val parts = line.split('\t')
                if (parts.size != 3) continue
                val key = parts[0].trim()
                val count = parts[1].toIntOrNull() ?: continue
                val last = parts[2].toLongOrNull() ?: continue
                if (key.isNotEmpty() && count > 0) put(key, AppUsage(count, last))
            }
        }
    } catch (_: Exception) {
        emptyMap()
    }

    companion object {
        private const val PREFS_NAME = "zupp_prefs"
        private const val KEY_USAGE = "app_usage_v1"
        private const val MAX_ENTRIES = 300
        private const val MAX_COUNT = 100_000

        @Volatile
        private var instance: AppUsageRepository? = null

        fun get(context: Context): AppUsageRepository =
            instance ?: synchronized(this) {
                instance ?: AppUsageRepository(context.applicationContext).also { instance = it }
            }
    }
}
