package com.zupp.gestures.core.model

/** Where a gesture can be performed. */
enum class GestureCategory(val label: String) {
    SINGLE_FINGER("Single-finger"),
    TWO_FINGER("Two-finger"),
    ICON("App icon"),
    FOLDER("Folder"),
    SYSTEM("Home button"),
}

/**
 * The 13 Nova-style home-screen gestures plus the four additional customizable inputs.
 * The first 13 entries are the home-screen gestures; the rest are extra inputs.
 */
enum class GestureId(
    val category: GestureCategory,
    val title: String,
    val hint: String,
) {
    // ---- 13 home-screen gestures ----
    SWIPE_UP(GestureCategory.SINGLE_FINGER, "Swipe up", "One finger, up"),
    SWIPE_DOWN(GestureCategory.SINGLE_FINGER, "Swipe down", "One finger, down"),
    SWIPE_LEFT(GestureCategory.SINGLE_FINGER, "Swipe left", "One finger, left"),
    SWIPE_RIGHT(GestureCategory.SINGLE_FINGER, "Swipe right", "One finger, right"),
    DOUBLE_TAP(GestureCategory.SINGLE_FINGER, "Double tap", "Two quick taps"),
    DOUBLE_TAP_SWIPE_UP(GestureCategory.SINGLE_FINGER, "Double tap + swipe up", "Tap, then swipe up"),
    DOUBLE_TAP_SWIPE_DOWN(GestureCategory.SINGLE_FINGER, "Double tap + swipe down", "Tap, then swipe down"),
    TWO_FINGER_SWIPE_UP(GestureCategory.TWO_FINGER, "Two-finger swipe up", "Two fingers together, up"),
    TWO_FINGER_SWIPE_DOWN(GestureCategory.TWO_FINGER, "Two-finger swipe down", "Two fingers together, down"),
    PINCH_IN(GestureCategory.TWO_FINGER, "Pinch in", "Two fingers close together"),
    PINCH_OUT(GestureCategory.TWO_FINGER, "Pinch out", "Two fingers spread apart"),
    ROTATE_CLOCKWISE(GestureCategory.TWO_FINGER, "Clockwise rotation", "Two fingers rotate right"),
    ROTATE_COUNTERCLOCKWISE(GestureCategory.TWO_FINGER, "Counterclockwise rotation", "Two fingers rotate left"),

    // ---- additional customizable inputs ----
    ICON_SWIPE_UP(GestureCategory.ICON, "Swipe up on icon", "Swipe up on an app icon"),
    ICON_SWIPE_DOWN(GestureCategory.ICON, "Swipe down on icon", "Swipe down on an app icon"),
    FOLDER_SWIPE(GestureCategory.FOLDER, "Swipe on folder", "Swipe on the folder tile"),
    HOME_PRESS(GestureCategory.SYSTEM, "Home button", "Press Home while on home");

    val isHomeScreenGesture: Boolean
        get() = category == GestureCategory.SINGLE_FINGER || category == GestureCategory.TWO_FINGER

    companion object {
        /** The 13 home-screen gestures, in canonical order. */
        val homeScreen: List<GestureId> = entries.filter { it.isHomeScreenGesture }

        /** The 4 additional inputs, in canonical order. */
        val extraInputs: List<GestureId> = entries.filter { !it.isHomeScreenGesture }

        /** Grouped for the settings screen, in display order. */
        val grouped: List<Pair<GestureCategory, List<GestureId>>> = listOf(
            GestureCategory.SINGLE_FINGER to entries.filter { it.category == GestureCategory.SINGLE_FINGER },
            GestureCategory.TWO_FINGER to entries.filter { it.category == GestureCategory.TWO_FINGER },
            GestureCategory.ICON to entries.filter { it.category == GestureCategory.ICON },
            GestureCategory.FOLDER to entries.filter { it.category == GestureCategory.FOLDER },
            GestureCategory.SYSTEM to entries.filter { it.category == GestureCategory.SYSTEM },
        )

        fun fromNameOrNull(name: String?): GestureId? =
            entries.firstOrNull { it.name == name }
    }
}
