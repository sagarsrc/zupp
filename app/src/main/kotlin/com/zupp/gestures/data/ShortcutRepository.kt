package com.zupp.gestures.data

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherApps.ShortcutQuery
import android.os.Process
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

class ShortcutRepository(context: Context) {
    private val appContext = context.applicationContext

    fun loadShortcuts(packageName: String): List<ShortcutInfo> {
        if (packageName.isBlank()) return emptyList()
        return try {
            val launcherApps = appContext.getSystemService(LauncherApps::class.java)
                ?: return emptyList()
            val query = ShortcutQuery().setPackage(packageName).setQueryFlags(
                // No FLAG_MATCH_PINNED: pinned shortcuts can belong to another launcher and
                // fail to launch with SecurityException.
                ShortcutQuery.FLAG_MATCH_DYNAMIC or ShortcutQuery.FLAG_MATCH_MANIFEST,
            )
            val shortcuts = launcherApps.getShortcuts(query, Process.myUserHandle()).orEmpty()
            if (shortcuts.isEmpty()) return emptyList()

            val appLabel = applicationLabel(packageName)
            val density = appContext.resources.displayMetrics.densityDpi
            shortcuts.map { shortcut ->
                val label = shortcut.shortLabel?.takeIf { it.isNotBlank() }
                    ?: shortcut.longLabel?.takeIf { it.isNotBlank() }
                    ?: shortcut.id
                val icon = try {
                    launcherApps.getShortcutBadgedIconDrawable(shortcut, density)
                        ?.toBitmap(96, 96)?.asImageBitmap()
                } catch (_: Exception) {
                    null
                }
                ShortcutInfo(packageName, shortcut.id, label.toString(), appLabel, icon)
            }
        } catch (_: Exception) {
            // Shortcut access can disappear when the default home app changes.
            emptyList()
        }
    }

    fun findShortcut(packageName: String, shortcutId: String): ShortcutInfo? =
        loadShortcuts(packageName).firstOrNull { it.shortcutId == shortcutId }

    fun appsWithShortcuts(): List<AppInfo> {
        // Multiple launcher activities can share the same package's shortcuts.
        val availability = mutableMapOf<String, Boolean>()
        return AppRepository(appContext).loadApps().filter { app ->
            availability.getOrPut(app.packageName) { loadShortcuts(app.packageName).isNotEmpty() }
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
}
