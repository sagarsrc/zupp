package com.zupp.gestures.actions

import android.content.Context
import android.content.Intent
import com.zupp.gestures.service.AccessibilityAction
import com.zupp.gestures.service.ZuppAccessibilityService

class SystemActions(private val context: Context) {
    fun expandNotifications(): Boolean = perform(AccessibilityAction.NOTIFICATIONS)

    fun expandQuickSettings(): Boolean = perform(AccessibilityAction.QUICK_SETTINGS)

    fun lockScreen(): Boolean = perform(AccessibilityAction.LOCK_SCREEN)

    fun openRecents(): Boolean = perform(AccessibilityAction.RECENTS)

    fun openAssistant(): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_ASSIST).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }

    private fun perform(action: AccessibilityAction): Boolean = try {
        ZuppAccessibilityService.perform(action)
    } catch (_: Exception) {
        false
    }
}
