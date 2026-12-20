package com.zupp.gestures.actions

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process

class AppActions(private val context: Context) {
    fun launchApp(packageName: String, className: String? = null): Boolean {
        if (packageName.isBlank()) return false
        return try {
            val intent = if (className != null) {
                if (className.isBlank()) return false
                Intent.makeMainActivity(ComponentName(packageName, className))
            } else {
                context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            }
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun launchShortcut(packageName: String, shortcutId: String): Boolean {
        if (packageName.isBlank() || shortcutId.isBlank()) return false
        return try {
            val launcher = context.getSystemService(LauncherApps::class.java) ?: return false
            val user = Process.myUserHandle()
            try {
                launcher.startShortcut(packageName, shortcutId, null, null, user)
            } catch (_: Throwable) {
                val pendingIntent = launcher.getShortcutIntent(packageName, shortcutId, null, user)
                    ?: return false
                pendingIntent.send()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }
}
