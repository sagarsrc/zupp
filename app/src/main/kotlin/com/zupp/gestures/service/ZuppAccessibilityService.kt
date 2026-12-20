package com.zupp.gestures.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.zupp.gestures.actions.PermissionChecker

class ZuppAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onUnbind(intent: Intent): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        // Banking / payment apps refuse to run (or block screens) while an accessibility service
        // is enabled. Pause ourselves while such an app is in front; the launcher restores the
        // service when it comes back to the foreground (requires WRITE_SECURE_SETTINGS so the
        // restore can happen automatically).
        if (BankingApps.isProtectedPackage(pkg) && PermissionChecker.canAutoEnableAccessibility(this)) {
            PermissionChecker.pauseAccessibility(this)
        }
    }

    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        var instance: ZuppAccessibilityService? = null

        fun isRunning(): Boolean = instance != null

        fun perform(action: AccessibilityAction): Boolean {
            val service = instance ?: return false
            val globalAction = when (action) {
                AccessibilityAction.NOTIFICATIONS -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                AccessibilityAction.QUICK_SETTINGS -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
                AccessibilityAction.LOCK_SCREEN -> AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
                AccessibilityAction.RECENTS -> AccessibilityService.GLOBAL_ACTION_RECENTS
                AccessibilityAction.HOME -> AccessibilityService.GLOBAL_ACTION_HOME
                AccessibilityAction.BACK -> AccessibilityService.GLOBAL_ACTION_BACK
            }
            return try {
                service.performGlobalAction(globalAction)
            } catch (_: Exception) {
                false
            }
        }
    }
}
