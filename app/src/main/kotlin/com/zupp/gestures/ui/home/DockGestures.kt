package com.zupp.gestures.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zupp.gestures.core.model.GestureId
import kotlin.math.abs

private const val DockLongPressMillis = 340L

/**
 * Gesture layer for a dock icon: tap opens the app, vertical swipe runs the bound icon
 * gesture, a stationary long-press enters Home edit mode, and holding then dragging lifts
 * the icon for dock reordering / removal.
 */
@Composable
internal fun Modifier.dockTileGestures(
    key: Any,
    label: String,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    onLongPress: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    val view = LocalView.current
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val tapState = rememberUpdatedState(onTap)
    val swipeState = rememberUpdatedState(onSwipe)
    val longPressState = rememberUpdatedState(onLongPress)
    val dragStartState = rememberUpdatedState(onDragStart)
    val dragMoveState = rememberUpdatedState(onDragMove)
    val dragEndState = rememberUpdatedState(onDragEnd)
    val dragCancelState = rememberUpdatedState(onDragCancel)
    val hapticsState = rememberUpdatedState(hapticsEnabled)
    val pressed = remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed.value) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 800f),
        label = "dockTilePress",
    )

    fun feedback(type: Int) {
        if (!hapticsState.value) return
        try {
            view.performHapticFeedback(type)
        } catch (_: RuntimeException) {
            // Feedback is optional and must never block the gesture.
        }
    }

    return this
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .onGloballyPositioned { coordsRef[0] = it }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            contentDescription = label
            onClick {
                tapState.value()
                true
            }
            onLongClick {
                longPressState.value()
                true
            }
            customActions = listOf(
                CustomAccessibilityAction(GestureId.ICON_SWIPE_UP.title) {
                    swipeState.value(GestureId.ICON_SWIPE_UP)
                    true
                },
                CustomAccessibilityAction(GestureId.ICON_SWIPE_DOWN.title) {
                    swipeState.value(GestureId.ICON_SWIPE_DOWN)
                    true
                },
            )
        }
        .pointerInput(key, view) {
            val slop = viewConfiguration.touchSlop
            val swipePx = 24.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown()
                down.consume()
                pressed.value = true
                var longPressed = false
                var finished = false
                var dragActive = false
                var dragEnded = false
                var remaining = DockLongPressMillis
                try {
                    while (true) {
                        val event = if (!longPressed && !finished) {
                            withTimeoutOrNull(remaining) { awaitPointerEvent() }
                        } else {
                            awaitPointerEvent()
                        }
                        if (event == null) {
                            longPressed = true
                            feedback(HapticFeedbackConstants.LONG_PRESS)
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (change == null) break
                        if (change.isConsumed) break
                        event.changes.forEach { it.consume() }
                        val delta = change.position - down.position
                        val root = coordsRef[0]?.localToRoot(change.position) ?: change.position
                        when {
                            longPressed -> {
                                if (!dragActive && delta.getDistance() >= slop) {
                                    dragActive = true
                                    dragStartState.value(root)
                                }
                                if (dragActive && change.pressed) dragMoveState.value(root)
                                if (!change.pressed) {
                                    if (dragActive) {
                                        dragActive = false
                                        dragEnded = true
                                        dragEndState.value(root)
                                    } else {
                                        longPressState.value()
                                    }
                                    break
                                }
                            }
                            finished -> if (!change.pressed) break
                            else -> {
                                val elapsed = change.uptimeMillis - down.uptimeMillis
                                remaining = (DockLongPressMillis - elapsed).coerceAtLeast(0L)
                                val verticalSwipe = abs(delta.y) >= swipePx &&
                                    abs(delta.y) > abs(delta.x)
                                if (verticalSwipe) {
                                    finished = true
                                    feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    swipeState.value(
                                        if (delta.y < 0f) GestureId.ICON_SWIPE_UP
                                        else GestureId.ICON_SWIPE_DOWN,
                                    )
                                    if (!change.pressed) break
                                } else if (!change.pressed) {
                                    if (delta.getDistance() < slop && elapsed < DockLongPressMillis) {
                                        feedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        tapState.value()
                                    }
                                    break
                                }
                            }
                        }
                    }
                } finally {
                    pressed.value = false
                    if (dragActive && !dragEnded) dragCancelState.value()
                }
            }
        }
}
