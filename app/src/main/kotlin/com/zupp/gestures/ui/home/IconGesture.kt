package com.zupp.gestures.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zupp.gestures.core.model.GestureId
import kotlin.math.abs

private const val LongPressMillis = 500L

@Composable
fun Modifier.iconSwipeTarget(
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    onLongPress: (() -> Unit)? = null,
    hapticsEnabled: Boolean = true,
    enabled: Boolean = true,
): Modifier = iconSwipeTarget(onTap, onSwipe, onLongPress, hapticsEnabled, enabled, folder = false)

@Composable
internal fun Modifier.iconSwipeTarget(
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    onLongPress: (() -> Unit)? = null,
    hapticsEnabled: Boolean = true,
    enabled: Boolean = true,
    folder: Boolean,
): Modifier {
    if (!enabled) return semantics { disabled() }

    val view = LocalView.current
    val tap by rememberUpdatedState(onTap)
    val swipe by rememberUpdatedState(onSwipe)
    val longPress by rememberUpdatedState(onLongPress)
    val haptics by rememberUpdatedState(hapticsEnabled)

    fun feedback(type: Int) {
        if (!haptics) return
        try {
            view.performHapticFeedback(type)
        } catch (_: RuntimeException) {
            // Feedback is optional and must never block the gesture.
        }
    }

    fun dispatchLongPress() {
        longPress?.let {
            feedback(HapticFeedbackConstants.LONG_PRESS)
            it()
        }
    }

    val pressed = remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed.value) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 800f),
        label = "iconPress",
    )

    val gestures = if (folder) {
        listOf(GestureId.FOLDER_SWIPE)
    } else {
        listOf(GestureId.ICON_SWIPE_UP, GestureId.ICON_SWIPE_DOWN)
    }
    return graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
    }.semantics(mergeDescendants = true) {
        role = Role.Button
        onClick {
            tap()
            true
        }
        onLongPress?.let { action ->
            onLongClick {
                action()
                true
            }
        }
        customActions = gestures.map { gesture ->
            CustomAccessibilityAction(gesture.title) {
                swipe(gesture)
                true
            }
        }
    }.pointerInput(view, folder) {
        val threshold = (if (folder) 16.dp else 24.dp).toPx()
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            pressed.value = true
            try {
            // Without a long-press handler, don't arm the 500 ms timer: a slow drag
            // should still be free to become a swipe.
            val longPressEnabled = longPress != null
            var withinSlop = true
            var remaining = LongPressMillis
            var finished = false

            // Keep ownership after dispatch, including any additional fingers, until all lift.
            while (true) {
                val event = if (!finished && withinSlop && longPressEnabled) {
                    withTimeoutOrNull(remaining) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (event == null) {
                    finished = true
                    dispatchLongPress()
                    continue
                }

                val change = event.changes.singleOrNull()
                if (change == null || change.id != down.id || change.isConsumed) finished = true
                event.changes.forEach { it.consume() }
                if (!finished && change != null) {
                    val delta = change.position - down.position
                    val distance = delta.getDistance()
                    val elapsed = change.uptimeMillis - down.uptimeMillis
                    remaining = LongPressMillis - elapsed
                    if (distance >= slop) withinSlop = false
                    val isSwipe = if (folder) {
                        distance >= threshold
                    } else {
                        abs(delta.y) >= threshold && abs(delta.y) > abs(delta.x)
                    }
                    when {
                        isSwipe -> {
                            finished = true
                            feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            swipe(
                                when {
                                    folder -> GestureId.FOLDER_SWIPE
                                    delta.y < 0f -> GestureId.ICON_SWIPE_UP
                                    else -> GestureId.ICON_SWIPE_DOWN
                                }
                            )
                        }
                        longPressEnabled && withinSlop && remaining <= 0L -> {
                            finished = true
                            dispatchLongPress()
                        }
                        !change.pressed && withinSlop && elapsed < LongPressMillis -> {
                            feedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            tap()
                        }
                    }
                }
                if (event.changes.none { it.pressed }) break
            }
            } finally {
                pressed.value = false
            }
        }
    }
}
