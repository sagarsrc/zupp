package com.zupp.gestures.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks recently opened apps (newest first, max 8) keyed by [AppInfo.key].
 * Persisted in SharedPreferences("zupp_prefs") under "recent_app_keys".
 */
class RecentAppsRepository private constructor(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _recentKeys = MutableStateFlow(readKeys())
    val recentKeys: StateFlow<List<String>> = _recentKeys.asStateFlow()

    @Synchronized
    fun record(app: AppInfo) {
        val key = app.key
        val updated = (listOf(key) + _recentKeys.value.filter { it != key }).take(MAX_RECENTS)
        if (updated == _recentKeys.value) return
        _recentKeys.value = updated
        try {
            prefs.edit().putString(KEY_RECENTS, updated.joinToString("\n")).apply()
        } catch (_: Exception) {
            // Persistence is best-effort; in-memory recents remain valid.
        }
    }

    private fun readKeys(): List<String> = try {
        prefs.getString(KEY_RECENTS, null)
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(MAX_RECENTS)
            ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    companion object {
        private const val PREFS_NAME = "zupp_prefs"
        private const val KEY_RECENTS = "recent_app_keys"
        private const val MAX_RECENTS = 8

        @Volatile
        private var instance: RecentAppsRepository? = null

        fun get(context: Context): RecentAppsRepository =
            instance ?: synchronized(this) {
                instance ?: RecentAppsRepository(context.applicationContext).also { instance = it }
            }
    }
}
