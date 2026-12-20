package com.zupp.gestures.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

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

    override fun onAccessibilityEvent(event: AccessibilityEvent) = Unit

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
