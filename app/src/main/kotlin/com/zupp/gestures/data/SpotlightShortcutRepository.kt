package com.zupp.gestures.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Bulk loader + cache for cross-app shortcuts shown in the Spotlight search sheet.
 *
 * Zupp is the default HOME app, so a single [LauncherApps.getShortcuts] call with no package
 * filter returns shortcuts for every package in one binder round trip. Icons are loaded lazily
 * per visible item and cached per package.
 */
class SpotlightShortcutRepository(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var cachedShortcuts: List<ShortcutCandidate>? = null

    private val mutex = Mutex()
    private val shortcutInfoByPackage = LinkedHashMap<String, List<ShortcutInfo>>()

    /** Immediate in-memory snapshot; empty until the first [refresh]/[loadCached]. */
    fun getCached(): List<ShortcutCandidate> = cachedShortcuts.orEmpty()

    /** Returns the cache if populated, otherwise performs a full [refresh]. */
    suspend fun loadCached(): List<ShortcutCandidate> =
        cachedShortcuts ?: refresh()

    /**
     * Always re-queries LauncherApps on [Dispatchers.IO] and updates the cache. Never throws —
     * a revoked launcher role or any binder failure yields an empty list.
     */
    suspend fun refresh(): List<ShortcutCandidate> = withContext(Dispatchers.IO) {
        val loaded = loadAllShortcuts()
        cachedShortcuts = loaded
        loaded
    }

    /**
     * Resolves the icon for a shortcut. Loads the package's [ShortcutInfo] list once per
     * session via [ShortcutRepository] and caches it. Returns null when unavailable.
     */
    suspend fun loadIcon(packageName: String, shortcutId: String): ImageBitmap? =
        withContext(Dispatchers.IO) {
            if (packageName.isBlank() || shortcutId.isBlank()) return@withContext null
            val infos = mutex.withLock {
                shortcutInfoByPackage[packageName] ?: run {
                    // Only cache non-empty loads: an empty list may be a transient binder
                    // failure and must be retried on the next lookup.
                    val loaded = ShortcutRepository(appContext).loadShortcuts(packageName)
                    if (loaded.isNotEmpty()) {
                        if (shortcutInfoByPackage.size >= MAX_CACHED_PACKAGES) {
                            shortcutInfoByPackage.remove(shortcutInfoByPackage.keys.first())
                        }
                        shortcutInfoByPackage[packageName] = loaded
                    }
                    loaded
                }
            }
            infos.firstOrNull { it.shortcutId == shortcutId }?.icon
        }

    private fun loadAllShortcuts(): List<ShortcutCandidate> {
        return try {
            val launcherApps = appContext.getSystemService(LauncherApps::class.java)
                ?: return emptyList()
            val query = ShortcutQuery().setQueryFlags(
                // No FLAG_MATCH_PINNED: pinned shortcuts can belong to another launcher and
                // fail to launch with SecurityException / yield null icons.
                ShortcutQuery.FLAG_MATCH_DYNAMIC or ShortcutQuery.FLAG_MATCH_MANIFEST,
            )
            val shortcuts = launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
            if (shortcuts.isEmpty()) return emptyList()

            val appLabels = HashMap<String, String>()
            shortcuts
                .asSequence()
                .filter { it.`package`?.isNotBlank() == true }
                .map { shortcut ->
                    val label = shortcut.shortLabel?.takeIf { it.isNotBlank() }
                        ?: shortcut.longLabel?.takeIf { it.isNotBlank() }
                        ?: shortcut.id
                    val appLabel = appLabels.getOrPut(shortcut.`package`) {
                        applicationLabel(shortcut.`package`)
                    }
                    ShortcutCandidate(
                        packageName = shortcut.`package`,
                        shortcutId = shortcut.id,
                        label = label.toString().sanitizeLabel(),
                        appLabel = appLabel.sanitizeLabel(),
                    )
                }
                .filter { it.label.isNotBlank() }
                .distinctBy { "${it.packageName}:${it.shortcutId}" }
                .sortedWith(
                    compareBy<ShortcutCandidate> { it.appLabel.lowercase() }
                        .thenBy { it.label.lowercase() },
                )
                .toList()
        } catch (_: Throwable) {
            // SecurityException if the HOME role is lost, plus any binder failure —
            // search must never crash.
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    private fun applicationLabel(packageName: String): String = try {
        val pm = appContext.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0))
            .toString().ifBlank { packageName }
    } catch (_: Exception) {
        packageName
    }

    private companion object {
        const val MAX_CACHED_PACKAGES = 32
        val CONTROL_CHARS = Regex("[\\p{Cntrl}]")

        /** Strips control/newline characters so row labels never go multi-line. */
        fun String.sanitizeLabel(): String = replace(CONTROL_CHARS, " ").trim()
    }
}
