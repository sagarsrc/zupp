package com.zupp.gestures.data

/**
 * Pure ranking of app shortcut candidates (dynamic/manifest/pinned shortcuts from LauncherApps)
 * for the Spotlight search sheet. No Android dependencies so it runs in local JUnit tests.
 */
data class ShortcutCandidate(
    val packageName: String,
    val shortcutId: String,
    val label: String,
    val appLabel: String,
)

object ShortcutSearch {

    /**
     * Ranks [shortcuts] against [query]. Queries shorter than 2 characters return an empty
     * list. Label matches score directly; cross-word matches against "$label $appLabel" get a
     * +20 penalty so direct label hits always win.
     */
    fun rankShortcuts(
        shortcuts: List<ShortcutCandidate>,
        query: String,
        limit: Int = 4,
    ): List<ShortcutCandidate> {
        val q = query.trim().lowercase()
        if (q.length < 2 || limit <= 0) return emptyList()

        return shortcuts
            .asSequence()
            .map { item ->
                val score = fuzzyMatchScore(q, item.label)
                    ?: fuzzyMatchScore(q, "${item.label} ${item.appLabel}")?.plus(20)
                if (score == null) null else item to score
            }
            .filterNotNull()
            .distinctBy { keyOf(it.first) }
            .sortedWith(
                compareBy<Pair<ShortcutCandidate, Int>> { it.second }
                    .thenBy { it.first.label.lowercase() }
                    .thenBy { it.first.appLabel.lowercase() },
            )
            .take(limit)
            .map { it.first }
            .toList()
    }

    /** Unique key for LazyColumn items. */
    fun keyOf(item: ShortcutCandidate): String = "${item.packageName}:${item.shortcutId}"
}
