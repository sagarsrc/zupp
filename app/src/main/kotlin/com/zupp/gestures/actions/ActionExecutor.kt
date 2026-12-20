package com.zupp.gestures.actions

import android.content.Context
import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.ActionType

class ActionExecutor(
    private val context: Context,
    private val callbacks: ActionCallbacks,
) {
    private val apps = AppActions(context)
    private val system = SystemActions(context)
    private val zupp = ZuppActions(callbacks)

    /** Returns false for an unbound gesture, an incomplete target, or a failed dispatch. */
    fun execute(action: ActionSpec?): Boolean {
        if (action == null) return false
        return try {
            when (action.type) {
                ActionType.LAUNCH_APP -> apps.launchApp(
                    action.packageName ?: return false,
                    action.className,
                )
                ActionType.LAUNCH_SHORTCUT -> apps.launchShortcut(
                    action.packageName ?: return false,
                    action.shortcutId ?: return false,
                )
                ActionType.OPEN_APP_DRAWER -> dispatch { zupp.openAppDrawer() }
                ActionType.OPEN_ZUPP_SETTINGS -> dispatch { zupp.openZuppSettings() }
                ActionType.OPEN_ZUPP_SEARCH -> dispatch { zupp.openZuppSearch() }
                ActionType.TOGGLE_DOCK -> dispatch { zupp.toggleDock() }
                ActionType.EXPAND_NOTIFICATIONS -> system.expandNotifications()
                ActionType.EXPAND_QUICK_SETTINGS -> system.expandQuickSettings()
                ActionType.LOCK_SCREEN -> system.lockScreen()
                ActionType.OPEN_RECENTS -> system.openRecents()
                ActionType.OPEN_ASSISTANT -> system.openAssistant()
            }
        } catch (_: Throwable) {
            false
        }
    }

    private inline fun dispatch(callback: () -> Unit): Boolean {
        callback()
        return true
    }
}
