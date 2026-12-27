package com.zupp.gestures.data

import android.content.Context
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Deterministic, dependency-free codec for the Spotlight "query → chosen app" memory.
 *
 * Format: one entry per line, `urlEncodedQuery<TAB>urlEncodedAppKey`. Encoding sorts keys so the
 * output is stable; decoding skips malformed lines and never throws. Pure JDK (java.net) so it
 * runs in plain local JUnit4 tests without Robolectric or Android stubs.
 */
object QueryChoiceMemoryCodec {

    fun decode(json: String?): MutableMap<String, String> {
        val result = LinkedHashMap<String, String>()
        if (json.isNullOrBlank()) return result
        for (line in json.split('\n')) {
            if (line.isEmpty()) continue
            runCatching {
                val tab = line.indexOf('\t')
                if (tab <= 0) return@runCatching
                val key = URLDecoder.decode(line.substring(0, tab), StandardCharsets.UTF_8.name())
                val value = URLDecoder.decode(line.substring(tab + 1), StandardCharsets.UTF_8.name())
                if (key.isNotEmpty() && value.isNotEmpty()) result[key] = value
            }
        }
        return result
    }

    fun encode(map: Map<String, String>): String = map.entries
        .sortedBy { it.key }
        .joinToString("\n") { (key, value) ->
            val encodedKey = URLEncoder.encode(key, StandardCharsets.UTF_8.name())
            val encodedValue = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
            "$encodedKey\t$encodedValue"
        }
}

/**
 * Boosts the remembered app for a query to the front of a Spotlight match list.
 *
 * The remembered app becomes the Top Hit even when its label did NOT text-match the query
 * (that's how Spotlight learns cross-name associations like "food" → Swiggy). Only apps that
 * are still known (in [matches] or [appsByKey]) are boosted; stale keys are ignored.
 */
object QueryChoiceBoost {

    fun apply(
        matches: List<AppInfo>,
        appsByKey: Map<String, AppInfo>,
        query: String,
        rememberedKey: String?,
    ): List<AppInfo> {
        if (query.isBlank() || rememberedKey.isNullOrBlank()) return matches
        val app = matches.firstOrNull { it.key == rememberedKey }
            ?: appsByKey[rememberedKey]
            ?: return matches
        if (matches.firstOrNull()?.key == rememberedKey) return matches
        return listOf(app) + matches.filter { it.key != app.key }
    }
}

/**
 * Spotlight "query → chosen app" memory backed by `zupp_prefs` SharedPreferences.
 *
 * Stores a bounded (200 entries, LRU-evicted) map of normalized queries to the [AppInfo.key]
 * the user picked for that query. Reads are served from an in-memory cache loaded lazily once,
 * so [bestAppKey] is O(1) and never touches disk during typing.
 */
class QueryChoiceMemory(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()
    /** Access-order map (query → appKey); lazily loaded, guarded by [lock]. */
    private var cache: LinkedHashMap<String, String>? = null

    fun bestAppKey(query: String): String? {
        val normalized = normalizeQuery(query) ?: return null
        return synchronized(lock) { loadLocked()[normalized] }
    }

    fun record(query: String, appKey: String) {
        val normalized = normalizeQuery(query) ?: return
        if (appKey.isBlank()) return
        synchronized(lock) {
            val map = loadLocked()
            map.remove(normalized)
            map[normalized] = appKey
            while (map.size > MAX_ENTRIES) {
                // Access-order iteration starts at the least-recently-used entry.
                map.remove(map.entries.first().key)
            }
            prefs.edit().putString(KEY, QueryChoiceMemoryCodec.encode(map)).apply()
        }
    }

    fun clear() {
        synchronized(lock) {
            cache = LinkedHashMap(16, 0.75f, true)
            prefs.edit().remove(KEY).apply()
        }
    }

    private fun loadLocked(): LinkedHashMap<String, String> {
        cache?.let { return it }
        // Access-order LinkedHashMap so eviction drops the least-recently-used query.
        val map = LinkedHashMap<String, String>(16, 0.75f, true)
        map.putAll(QueryChoiceMemoryCodec.decode(prefs.getString(KEY, null)))
        cache = map
        return map
    }

    companion object {
        const val PREFS_NAME = "zupp_prefs"
        const val KEY = "query_choice_memory_v1"
        const val MAX_ENTRIES = 200

        /** Normalizes a raw query for memory lookup; null when blank. */
        fun normalizeQuery(query: String): String? {
            val normalized = query.trim().lowercase(Locale.US)
            return normalized.ifBlank { null }
        }
    }
}
