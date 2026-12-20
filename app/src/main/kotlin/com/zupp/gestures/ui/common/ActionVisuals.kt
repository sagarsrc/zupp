package com.zupp.gestures.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pinch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SwipeDown
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.ActionType
import com.zupp.gestures.core.model.GestureId

/** Icon for an action type, used across settings, pickers and home hints. */
fun actionIcon(type: ActionType): ImageVector = when (type) {
    ActionType.LAUNCH_APP -> Icons.Rounded.TouchApp
    ActionType.LAUNCH_SHORTCUT -> Icons.Rounded.Bolt
    ActionType.OPEN_APP_DRAWER -> Icons.Rounded.GridView
    ActionType.EXPAND_NOTIFICATIONS -> Icons.Rounded.Notifications
    ActionType.EXPAND_QUICK_SETTINGS -> Icons.Rounded.Tune
    ActionType.LOCK_SCREEN -> Icons.Rounded.Lock
    ActionType.OPEN_RECENTS -> Icons.Rounded.History
    ActionType.OPEN_ZUPP_SETTINGS -> Icons.Rounded.Settings
    ActionType.OPEN_ZUPP_SEARCH -> Icons.Rounded.Search
    ActionType.TOGGLE_DOCK -> Icons.Rounded.Dock
    ActionType.OPEN_ASSISTANT -> Icons.Rounded.AutoAwesome
}

/** Icon for a gesture id, used in the settings list and detail screen. */
fun gestureIcon(gesture: GestureId): ImageVector = when (gesture) {
    GestureId.SWIPE_UP -> Icons.Rounded.SwipeUp
    GestureId.SWIPE_DOWN -> Icons.Rounded.SwipeDown
    GestureId.SWIPE_LEFT -> Icons.Rounded.SwipeLeft
    GestureId.SWIPE_RIGHT -> Icons.Rounded.SwipeRight
    GestureId.DOUBLE_TAP -> Icons.Rounded.TouchApp
    GestureId.DOUBLE_TAP_SWIPE_UP -> Icons.Rounded.DoubleArrow
    GestureId.DOUBLE_TAP_SWIPE_DOWN -> Icons.Rounded.DoubleArrow
    GestureId.TWO_FINGER_SWIPE_UP -> Icons.Rounded.SwipeVertical
    GestureId.TWO_FINGER_SWIPE_DOWN -> Icons.Rounded.SwipeVertical
    GestureId.PINCH_IN -> Icons.Rounded.Pinch
    GestureId.PINCH_OUT -> Icons.Rounded.Pinch
    GestureId.ROTATE_CLOCKWISE -> Icons.AutoMirrored.Rounded.RotateRight
    GestureId.ROTATE_COUNTERCLOCKWISE -> Icons.AutoMirrored.Rounded.RotateLeft
    GestureId.ICON_SWIPE_UP -> Icons.Rounded.ArrowUpward
    GestureId.ICON_SWIPE_DOWN -> Icons.Rounded.ArrowDownward
    GestureId.FOLDER_SWIPE -> Icons.Rounded.Folder
    GestureId.HOME_PRESS -> Icons.Rounded.Home
}

/** Human-readable label for a bound action, e.g. "Chrome" or "Open app drawer". */
fun ActionSpec.displayTitle(): String = when (type) {
    ActionType.LAUNCH_APP -> label?.takeIf { it.isNotBlank() } ?: packageName ?: type.title
    ActionType.LAUNCH_SHORTCUT -> label?.takeIf { it.isNotBlank() } ?: shortcutId ?: type.title
    else -> type.title
}

// Keep imports referenced for previews/tools.
@Suppress("unused")
private val reservedIcons = listOf(
    Icons.Rounded.Apps, Icons.Rounded.Gesture, Icons.Rounded.Swipe, Icons.Rounded.Dock,
    Icons.AutoMirrored.Rounded.ArrowBack, Icons.AutoMirrored.Rounded.ArrowForward,
)
