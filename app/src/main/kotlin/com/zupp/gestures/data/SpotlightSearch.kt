package com.zupp.gestures.data

/** Pure app ranking and empty-query suggestions for Spotlight-style search. */
object SpotlightSearch {
    private data class RankedApp(
        val app: AppInfo,
        val matchScore: Int,
        val usageScore: Double,
    )

    fun rankMatches(
        apps: List<AppInfo>,
        query: String,
        usage: Map<String, AppUsage> = emptyMap(),
        nowMs: Long = System.currentTimeMillis(),
    ): List<AppInfo> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()

        return apps.mapNotNull { app ->
            val matchScore = fuzzyMatchScore(q, app.label)
                ?: fuzzyMatchScore(q, app.packageName)?.let { it + 25 }
                ?: return@mapNotNull null
            val usageScore = usage[app.key]?.let { AppRanking.score(it, nowMs) } ?: 0.0
            RankedApp(app, matchScore, usageScore)
        }
            .distinctBy { it.app.key }
            .sortedWith(
                compareBy<RankedApp> { it.matchScore }
                    .thenByDescending { it.usageScore }
                    .thenBy { it.app.label.lowercase() }
                    .thenBy { it.app.key }
            )
            .map { it.app }
    }

    fun topHit(
        matches: List<AppInfo>,
        recents: List<AppInfo>,
        apps: List<AppInfo>,
        usage: Map<String, AppUsage>,
        query: String,
        nowMs: Long = System.currentTimeMillis(),
    ): AppInfo? {
        if (query.isNotBlank()) return matches.firstOrNull()
        recents.firstOrNull()?.let { return it }

        val appsByKey = apps.associateBy { it.key }
        val usageHit = AppRanking.rank(
            keys = apps.map { it.key },
            usage = usage,
            nowMs = nowMs,
            limit = apps.size,
        ).firstOrNull()?.let(appsByKey::get)
        return usageHit ?: apps.firstOrNull()
    }

    fun suggestedApps(
        apps: List<AppInfo>,
        recents: List<AppInfo>,
        usage: Map<String, AppUsage>,
        limit: Int = 8,
        nowMs: Long = System.currentTimeMillis(),
    ): List<AppInfo> {
        if (limit <= 0) return emptyList()

        val result = ArrayList<AppInfo>(limit)
        val seen = HashSet<String>()
        fun add(app: AppInfo) {
            if (result.size < limit && seen.add(app.key)) result += app
        }

        recents.forEach(::add)
        val appsByKey = apps.associateBy { it.key }
        AppRanking.rank(
            keys = apps.map { it.key },
            usage = usage,
            nowMs = nowMs,
            limit = apps.size,
        ).forEach { key -> appsByKey[key]?.let(::add) }
        apps.sortedWith(
            compareBy<AppInfo> { it.label.lowercase() }.thenBy { it.key }
        ).forEach(::add)
        return result
    }
}
