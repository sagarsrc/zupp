package com.zupp.gestures.data

/**
 * Case-insensitive fuzzy match of [query] against [text]. Returns a relevance score where a
 * lower value is a better match, or null when [query] does not match [text].
 *
 * Ranking: prefix < substring < subsequence (characters in order, gaps penalised).
 */
fun fuzzyMatchScore(query: String, text: String): Int? {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return 0
    val t = text.lowercase()
    if (t.isEmpty()) return null

    val index = t.indexOf(q)
    if (index == 0) return 0
    if (index > 0) return 10 + index

    // Subsequence fuzzy pass: every query character must appear in order.
    var qi = 0
    var firstMatch = -1
    var lastMatch = -1
    var gaps = 0
    for (i in t.indices) {
        if (qi < q.length && t[i] == q[qi]) {
            if (firstMatch < 0) firstMatch = i
            if (lastMatch >= 0) gaps += i - lastMatch - 1
            lastMatch = i
            qi++
            if (qi == q.length) break
        }
    }
    if (qi != q.length) return null
    return 100 + firstMatch.coerceAtLeast(0) * 4 + gaps * 2
}
