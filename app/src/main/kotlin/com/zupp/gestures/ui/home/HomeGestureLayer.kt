package com.zupp.gestures.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.zupp.gestures.core.gesture.GestureEngine
import com.zupp.gestures.core.gesture.PointerSample
import com.zupp.gestures.core.gesture.SampleAction
import com.zupp.gestures.core.gesture.TouchSample
import com.zupp.gestures.core.model.GestureId
import kotlin.math.abs

/**
 * Launcher-wide gesture layer on the HomeScreen root.
 *
 * Owns:
 *  - all multi-touch home gestures (two-finger swipe up/down, pinch, rotation) on every pane,
 *    including touches that start over cards, icons or scrollable lists, using the same
 *    [GestureEngine] thresholds as the practice screen;
 *  - single-finger swipe up on any pane except the App Drawer (dispatches SWIPE_UP);
 *  - single-finger swipe down on the Groups pane (opens the group search).
 *
 * Touches are only consumed once the gesture is committed, so taps, long-presses, drags and
 * scrolling keep working. Long-press drags (movement after the long-press delay) are ignored.
 */
@Composable
internal fun Modifier.homeGestureLayer(
    pane: Int,
    drawerPane: Int,
    allowGroupSwipeDown: Boolean,
    allowSwipeUp: Boolean,
    hapticsEnabled: Boolean,
    onGesture: (GestureId) -> Unit,
    onGroupsSwipeDown: () -> Unit,
): Modifier {
    val currentOnGesture = rememberUpdatedState(onGesture)
    val currentOnGroupsSwipeDown = rememberUpdatedState(onGroupsSwipeDown)
    val currentPane = rememberUpdatedState(pane)
    val currentDrawerPane = rememberUpdatedState(drawerPane)
    val currentAllowGroupSwipeDown = rememberUpdatedState(allowGroupSwipeDown)
    val currentAllowSwipeUp = rememberUpdatedState(allowSwipeUp)
    val currentHaptics = rememberUpdatedState(hapticsEnabled)
    val view = LocalView.current
    val density = LocalDensity.current.density

    return this.pointerInput(Unit) {
        val engine = GestureEngine(density)
        val swipeMinPx = 56f * density
        val commitPx = 20f * density
        // Movement after the long-press delay belongs to an icon/card drag, not a swipe.
        val longPressGuardMs = 450L

        fun haptic() {
            if (!currentHaptics.value) return
            try {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            } catch (_: RuntimeException) {
                // Feedback is optional.
            }
        }

        awaitPointerEventScope {
            var multiActive = false
            var waitingAllUp = false
            var trackedId: PointerId? = null
            var start = Offset.Zero
            var downAt = 0L
            var committed: GestureId? = null
            var groupSwipe = false

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pressed = event.changes.filter { it.pressed }
                val count = pressed.size
                val timeMs = event.changes.firstOrNull()?.uptimeMillis ?: 0L

                if (waitingAllUp) {
                    event.changes.forEach { it.consume() }
                    if (count == 0) waitingAllUp = false
                    continue
                }

                // Multi-touch: own the gesture from the second pointer down. Consume so grids,
                // icons and the legacy gesture view never scroll or double-dispatch.
                if (multiActive || (count >= 2 && committed == null)) {
                    event.changes.forEach { it.consume() }
                    if (!multiActive) {
                        multiActive = true
                        trackedId = null
                        committed = null
                        groupSwipe = false
                        engine.reset()
                        val samples = pressed.map {
                            PointerSample(it.id.value.toInt(), it.position.x, it.position.y)
                        }
                        engine.onSample(TouchSample(timeMs, SampleAction.DOWN, samples))
                    } else {
                        val samples = pressed.map {
                            PointerSample(it.id.value.toInt(), it.position.x, it.position.y)
                        }
                        val lifted = event.changes.any { !it.pressed }
                        val action = if (lifted || samples.isEmpty()) {
                            SampleAction.UP
                        } else {
                            SampleAction.MOVE
                        }
                        engine.onSample(TouchSample(timeMs, action, samples))?.let { id ->
                            haptic()
                            currentOnGesture.value(id)
                        }
                    }
                    if (count < 2) {
                        multiActive = false
                        if (count > 0) waitingAllUp = true
                    }
                    continue
                }

                if (count == 1) {
                    val change = pressed[0]
                    if (trackedId == null) {
                        trackedId = change.id
                        start = change.position
                        downAt = change.uptimeMillis
                        committed = null
                        groupSwipe = false
                    }
                    if (change.id == trackedId) {
                        val dx = change.position.x - start.x
                        val dy = change.position.y - start.y
                        val elapsed = change.uptimeMillis - downAt
                        if (committed == null) {
                            val vertical = abs(dy) >= commitPx && abs(dy) > abs(dx) * 1.2f
                            if (vertical && elapsed <= longPressGuardMs) {
                                val onDrawer = currentPane.value == currentDrawerPane.value
                                val onGroups = currentPane.value == 0
                                if (dy < 0f && !onDrawer && currentAllowSwipeUp.value) {
                                    committed = GestureId.SWIPE_UP
                                } else if (dy > 0f && onGroups && currentAllowGroupSwipeDown.value) {
                                    committed = GestureId.SWIPE_DOWN
                                    groupSwipe = true
                                }
                            }
                        }
                        if (committed != null) {
                            change.consume()
                        }
                    }
                } else if (count == 0) {
                    val tracked = trackedId
                    val commit = committed
                    if (tracked != null && commit != null) {
                        val upChange = event.changes.firstOrNull { it.id == tracked }
                        if (upChange != null) {
                            val dy = upChange.position.y - start.y
                            val dx = upChange.position.x - start.x
                            event.changes.forEach { it.consume() }
                            if (abs(dy) >= swipeMinPx && abs(dy) > abs(dx) * 1.2f) {
                                haptic()
                                if (groupSwipe) {
                                    currentOnGroupsSwipeDown.value()
                                } else {
                                    currentOnGesture.value(commit)
                                }
                            }
                        }
                    }
                    trackedId = null
                    committed = null
                    groupSwipe = false
                }
            }
        }
    }
}
