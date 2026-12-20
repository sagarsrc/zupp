package com.zupp.gestures.actions

import android.app.Activity
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.zupp.gestures.service.ZuppNotificationListener
import android.provider.Settings
import com.zupp.gestures.core.model.ActionRequirement
import com.zupp.gestures.service.ZuppAccessibilityService

object PermissionChecker {
    fun isAccessibilityEnabled(context: Context): Boolean {
        if (ZuppAccessibilityService.isRunning()) return true

        // Android can report the service as enabled before it finishes binding.
        return try {
            val service = ComponentName(context, ZuppAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
            enabled?.splitToSequence(':')?.any {
                ComponentName.unflattenFromString(it) == service
            } == true
        } catch (_: Exception) {
            false
        }
    }

    fun isDefaultLauncher(context: Context): Boolean {
        val held = try {
            homeRoleManager(context)?.isRoleHeld(RoleManager.ROLE_HOME)
        } catch (_: Exception) {
            null
        }
        if (held != null) return held

        return try {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            resolved?.activityInfo?.packageName == context.packageName
        } catch (_: Exception) {
            false
        }
    }

    fun isSatisfied(context: Context, requirement: ActionRequirement): Boolean = when (requirement) {
        ActionRequirement.NONE -> true
        ActionRequirement.ACCESSIBILITY -> isAccessibilityEnabled(context)
    }

    fun openAccessibilitySettings(context: Context) {
        launch(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    /** True when WRITE_SECURE_SETTINGS was granted (adb/root), enabling automatic restore. */
    fun canAutoEnableAccessibility(context: Context): Boolean = try {
        context.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) {
        false
    }

    /**
     * Temporarily turns Zupp's accessibility service off (used before launching banking /
     * payment apps so their security checks don't block the user). Only works when
     * WRITE_SECURE_SETTINGS is granted so the launcher can restore it on return.
     */
    fun pauseAccessibility(context: Context): Boolean {
        if (!canAutoEnableAccessibility(context)) return false
        return try {
            val cr = context.contentResolver
            val component = ComponentName(context, ZuppAccessibilityService::class.java)
            val current = Settings.Secure.getString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val remaining = current.split(':')
                .filter { it.isNotBlank() }
                .filter { ComponentName.unflattenFromString(it) != component }
            Settings.Secure.putString(
                cr,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                remaining.joinToString(":"),
            )
            if (remaining.isEmpty()) {
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 0)
            }
            ZuppAccessibilityService.instance?.let { service ->
                ZuppAccessibilityService.instance = null
                try {
                    service.disableSelf()
                } catch (_: Exception) {
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Restores Zupp's accessibility service in Settings.Secure when WRITE_SECURE_SETTINGS has
     * been granted (e.g. via `adb shell pm grant`). Normal installs fall back to the banner /
     * Settings toggle because Android forbids apps from enabling accessibility themselves.
     */
    fun tryAutoEnableAccessibility(context: Context): Boolean {
        if (isAccessibilityEnabled(context)) return true
        if (!canAutoEnableAccessibility(context)) return false
        return try {
            val component = ComponentName(context, ZuppAccessibilityService::class.java)
            val flatten = component.flattenToString()
            val current = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val parts = current.split(':').filter { it.isNotBlank() }.toMutableList()
            if (parts.none { ComponentName.unflattenFromString(it) == component }) {
                parts.add(flatten)
            }
            Settings.Secure.putString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                parts.joinToString(":"),
            )
            Settings.Secure.putInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                1,
            )
            isAccessibilityEnabled(context)
        } catch (_: Exception) {
            false
        }
    }

    /** System "Home app" chooser (works whether or not Zupp is currently the default). */
    fun openHomeSettings(context: Context) {
        launch(context, Intent(Settings.ACTION_HOME_SETTINGS))
    }

    /** Top-level Android Settings. */
    fun openSystemSettings(context: Context) {
        launch(context, Intent(Settings.ACTION_SETTINGS))
    }

    /** True when the user granted notification access to Zupp's badge listener. */
    fun isNotificationAccessGranted(context: Context): Boolean {
        return try {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return false
            val component = ComponentName(context, ZuppNotificationListener::class.java)
            manager.isNotificationListenerAccessGranted(component)
        } catch (_: Exception) {
            false
        }
    }

    /** Opens the system notification-access list so the user can enable Zupp's dots. */
    fun openNotificationListenerSettings(context: Context) {
        launch(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    /** Opens the system wallpaper picker (Wallpaper & style on Pixel). */
    fun openWallpaperPicker(context: Context) {
        val candidates = listOf(
            // Pixel's "Wallpaper & style" screen directly when available.
            Intent(Intent.ACTION_SET_WALLPAPER).setComponent(
                ComponentName(
                    "com.google.android.apps.wallpaper",
                    "com.android.customization.picker.CustomizationPickerActivity",
                )
            ),
            Intent(Intent.ACTION_SET_WALLPAPER),
            Intent("android.service.wallpaper.LIVE_WALLPAPER_CHOOSER"),
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
        )
        for (intent in candidates) {
            if (launch(context, intent)) return
        }
    }

    /** System app-info screen for Zupp (force stop, permissions, uninstall). */
    fun openAppInfo(context: Context) {
        launch(
            context,
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ),
        )
    }

    /** Intent that must be launched with startActivityForResult (no flags) for the HOME role prompt. */
    fun homeRoleRequestIntent(context: Context): Intent? = try {
        homeRoleManager(context)?.createRequestRoleIntent(RoleManager.ROLE_HOME)
    } catch (_: Exception) {
        null
    }

    fun requestDefaultLauncher(context: Context) {
        val request = homeRoleRequestIntent(context)
        val activity = context.findActivity()
        if (request != null && activity != null) {
            try {
                activity.startActivityForResult(request, REQUEST_HOME_ROLE)
                return
            } catch (_: Exception) {
                // Fall through to the Home settings screen.
            }
        }
        launch(context, Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private const val REQUEST_HOME_ROLE = 4107

    private fun homeRoleManager(context: Context): RoleManager? =
        context.getSystemService(RoleManager::class.java)?.takeIf {
            it.isRoleAvailable(RoleManager.ROLE_HOME)
        }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun launch(context: Context, intent: Intent): Boolean = try {
        if (intent.resolveActivity(context.packageManager) == null) return false
        val activity = context.findActivity()
        if (activity != null) {
            activity.startActivity(intent)
        } else {
            context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        true
    } catch (_: Exception) {
        false
    }
}
