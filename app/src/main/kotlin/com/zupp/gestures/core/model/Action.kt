package com.zupp.gestures.core.model

/** What an action needs before it can run. */
enum class ActionRequirement(val title: String, val explanation: String) {
    NONE("", ""),
    ACCESSIBILITY("Accessibility service", "Zupp uses Android's accessibility service to perform system actions like notifications, quick settings, recents and locking the screen."),
}

/**
 * Every action a gesture can be bound to.
 *
 * Title/description are user-facing. [configurable] actions need a target (app or shortcut)
 * stored in [ActionSpec.packageName]/[ActionSpec.className]/[ActionSpec.shortcutId].
 */
enum class ActionType(
    val title: String,
    val description: String,
    val configurable: Boolean = false,
    val requirement: ActionRequirement = ActionRequirement.NONE,
) {
    LAUNCH_APP("Launch app", "Open any installed app", configurable = true),
    LAUNCH_SHORTCUT("Launch app shortcut", "Open a shortcut from an installed app", configurable = true),
    OPEN_APP_DRAWER("Open app drawer", "Show all of your apps"),
    EXPAND_NOTIFICATIONS("Expand notifications", "Pull down the notification shade", requirement = ActionRequirement.ACCESSIBILITY),
    EXPAND_QUICK_SETTINGS("Expand Quick Settings", "Open the Quick Settings tiles", requirement = ActionRequirement.ACCESSIBILITY),
    LOCK_SCREEN("Lock screen", "Turn the display off and lock", requirement = ActionRequirement.ACCESSIBILITY),
    OPEN_RECENTS("Open recent apps", "Switch between recent apps", requirement = ActionRequirement.ACCESSIBILITY),
    OPEN_ZUPP_SETTINGS("Open Zupp settings", "Jump straight to Zupp's settings"),
    OPEN_ZUPP_SEARCH("Open Zupp Search", "Search apps instantly"),
    TOGGLE_DOCK("Toggle the dock", "Show or hide the dock on the home screen"),
    OPEN_ASSISTANT("Open assistant", "Launch the device assistant"),
    ;

    companion object {
        /** Order used in the action picker. */
        val pickerOrder: List<ActionType> = listOf(
            LAUNCH_APP,
            LAUNCH_SHORTCUT,
            OPEN_APP_DRAWER,
            OPEN_ZUPP_SEARCH,
            OPEN_ZUPP_SETTINGS,
            TOGGLE_DOCK,
            EXPAND_NOTIFICATIONS,
            EXPAND_QUICK_SETTINGS,
            OPEN_RECENTS,
            LOCK_SCREEN,
            OPEN_ASSISTANT,
        )
    }
}

/**
 * A concrete action bound to a gesture.
 *
 * Flat + immutable so it can be encoded to a single string and compared cheaply.
 * - LAUNCH_APP: uses [packageName] + optional [className]
 * - LAUNCH_SHORTCUT: uses [packageName] + [shortcutId] (+ [label] for display)
 * - everything else: only [type] matters
 */
data class ActionSpec(
    val type: ActionType,
    val packageName: String? = null,
    val className: String? = null,
    val shortcutId: String? = null,
    val label: String? = null,
) {
    companion object {
        fun builtin(type: ActionType): ActionSpec = ActionSpec(type = type)
    }
}
