package com.zupp.gestures.actions

class ZuppActions(private val callbacks: ActionCallbacks) {
    fun openAppDrawer() = callbacks.openAppDrawer()

    fun openZuppSettings() = callbacks.openZuppSettings()

    fun openZuppSearch() = callbacks.openZuppSearch()

    fun toggleDock() = callbacks.toggleDock()
}
