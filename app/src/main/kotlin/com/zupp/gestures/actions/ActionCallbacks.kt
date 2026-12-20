package com.zupp.gestures.actions

/**
 * UI-level hooks the [ActionExecutor] calls for actions that live inside Zupp itself.
 * Implemented by the launcher host (MainActivity / AppRoot).
 */
interface ActionCallbacks {
    fun openAppDrawer()
    fun openZuppSettings()
    fun openZuppSearch()
    fun toggleDock()
}
