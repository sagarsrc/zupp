package com.zupp.gestures.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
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
            pauseForBankingApp()
        }
    }

    private fun pauseForBankingApp() {
        if (!PermissionChecker.isAccessibilityEnabled(this)) return
        try {
            val cr = contentResolver
            val component = ComponentName(this, ZuppAccessibilityService::class.java)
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
            if (instance === this) instance = null
            disableSelf()
        } catch (_: Exception) {
            // If the pause fails, keep the service running rather than leaving it half-off.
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
