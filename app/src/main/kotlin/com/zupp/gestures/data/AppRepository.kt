package com.zupp.gestures.data

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

class AppRepository(context: Context) {
    private val appContext = context.applicationContext
    private val pm: PackageManager = appContext.packageManager

    fun loadApps(): List<AppInfo> {
        val viaLauncher = loadFromLauncherApps()
        val source = viaLauncher.ifEmpty { loadFromPackageManager() }
        return source
            .distinctBy { it.key }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    /**
     * Lightweight snapshot of installed launcher activity keys (`pkg/activity`), used to detect
     * package installs/removals on resume without re-rendering every icon.
     */
    fun installedKeys(): Set<String> {
        val viaLauncher = try {
            val launcherApps = appContext.getSystemService(LauncherApps::class.java)
            if (launcherApps == null) emptySet() else {
                val user = Process.myUserHandle()
                launcherApps.getActivityList(null, user).mapNotNull { info ->
                    val component = info.componentName ?: return@mapNotNull null
                    "${component.packageName}/${component.className}"
                }.toSet()
            }
        } catch (_: Exception) {
            emptySet()
        }
        if (viaLauncher.isNotEmpty()) return viaLauncher
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0).mapNotNull { result ->
                val activity = result.activityInfo ?: return@mapNotNull null
                "${activity.packageName}/${activity.name}"
            }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun loadApp(packageName: String, className: String? = null): AppInfo? {
        if (packageName.isBlank()) return null
        return loadApps().firstOrNull { app ->
            app.packageName == packageName && (className == null || app.activityName == className)
        }
    }

    private fun loadFromLauncherApps(): List<AppInfo> = try {
        val launcherApps = appContext.getSystemService(LauncherApps::class.java) ?: return emptyList()
        val user = Process.myUserHandle()
        val activities = launcherApps.getActivityList(null, user) ?: emptyList()
        activities.mapNotNull { info -> toAppInfo(launcherApps, info, user) }
    } catch (_: SecurityException) {
        emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun toAppInfo(
        launcherApps: LauncherApps,
        info: LauncherActivityInfo,
        user: android.os.UserHandle,
    ): AppInfo? = try {
        @Suppress("UNUSED_VARIABLE") val unusedUser = user
        val component = info.componentName ?: return null
        val packageName = component.packageName ?: return null
        val activityName = component.className ?: return null
        val label = try {
            info.applicationInfo.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: packageName
        } catch (_: Exception) {
            packageName
        }
        val drawable = try {
            info.getIcon(appContext.resources.displayMetrics.densityDpi)
        } catch (_: Exception) {
            try {
                info.getIcon(0)
            } catch (_: Exception) {
                null
            }
        }
        val icon = try {
            drawable?.toBitmap(ICON_SIZE, ICON_SIZE)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
        val monochrome = extractMonochrome(drawable)
        AppInfo(packageName, activityName, label, icon, monochrome)
    } catch (_: Exception) {
        null
    }

    @Suppress("DEPRECATION") // The integer flags overload also supports API 31 and 32.
    private fun loadFromPackageManager(): List<AppInfo> = try {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0).mapNotNull(::fromResolveInfo)
    } catch (_: Exception) {
        emptyList()
    }

    private fun fromResolveInfo(result: ResolveInfo): AppInfo? = try {
        val activity = result.activityInfo ?: return null
        val packageName = activity.packageName ?: return null
        val activityName = activity.name ?: return null
        val label = try {
            activity.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: packageName
        } catch (_: Exception) {
            packageName
        }
        val drawable = try {
            activity.loadIcon(pm)
        } catch (_: Exception) {
            null
        }
        val icon = try {
            drawable?.toBitmap(ICON_SIZE, ICON_SIZE)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
        val monochrome = extractMonochrome(drawable)
        AppInfo(packageName, activityName, label, icon, monochrome)
    } catch (_: Exception) {
        null
    }

    /** Renders the adaptive icon's monochrome layer (if any) to a 96px bitmap. */
    private fun extractMonochrome(drawable: Drawable?): ImageBitmap? = try {
        val adaptive = drawable as? AdaptiveIconDrawable
        val mono = if (android.os.Build.VERSION.SDK_INT >= 33) adaptive?.monochrome else null
        if (mono == null) {
            null
        } else {
            val bitmap = Bitmap.createBitmap(ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            mono.setBounds(0, 0, ICON_SIZE, ICON_SIZE)
            mono.draw(canvas)
            bitmap.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val ICON_SIZE = 96
    }
}
