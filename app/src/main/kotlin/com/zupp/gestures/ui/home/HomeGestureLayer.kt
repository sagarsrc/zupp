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
 *  - single-finger swipe up on Home panes (not Groups) opens App Drawer via binding
 *    (dispatches SWIPE_UP);
 *  - single-finger swipe down on Groups (opens group search) and Home (dispatches SWIPE_DOWN);
 *  - double tap + swipe up/down (dispatches DOUBLE_TAP_SWIPE_UP / DOUBLE_TAP_SWIPE_DOWN).
 *
 * Touches are only consumed once the gesture is committed, so taps, long-presses, drags and
 * scrolling keep working. Long-press drags (movement after the long-press delay) are ignored.
 *
 * Double-tap-swipe is resolved here (not left to [com.zupp.gestures.core.gesture.GestureView]):
 * consuming the second touch once it commits as a swipe would cancel the legacy view before it
 * reaches the 56 dp swipe threshold, so the double-tap-swipe gesture never fired on Home.
 */
@Composable
internal fun Modifier.homeGestureLayer(
    pane: Int,
    allowGroupSwipeDown: Boolean,
    allowHomeSwipeDown: Boolean,
    allowSwipeUp: Boolean,
    allowDoubleTapSwipe: Boolean,
    hapticsEnabled: Boolean,
    onGesture: (GestureId) -> Unit,
    onGroupsSwipeDown: () -> Unit,
): Modifier {
    val currentOnGesture = rememberUpdatedState(onGesture)
    val currentOnGroupsSwipeDown = rememberUpdatedState(onGroupsSwipeDown)
    val currentPane = rememberUpdatedState(pane)
    val currentAllowGroupSwipeDown = rememberUpdatedState(allowGroupSwipeDown)
    val currentAllowHomeSwipeDown = rememberUpdatedState(allowHomeSwipeDown)
    val currentAllowSwipeUp = rememberUpdatedState(allowSwipeUp)
    val currentAllowDoubleTapSwipe = rememberUpdatedState(allowDoubleTapSwipe)
    val currentHaptics = rememberUpdatedState(hapticsEnabled)
    val view = LocalView.current
    val density = LocalDensity.current.density

    return this.pointerInput(Unit) {
        val engine = GestureEngine(density)
        val swipeMinPx = 56f * density
        val commitPx = 20f * density
        val tapSlopPx = 16f * density
        val doubleTapSlopPx = 40f * density
        val tapMaxDurationMs = 260L
        val doubleTapTimeoutMs = 320L
        // Movement after the long-press delay belongs to an icon/card drag, not a swipe.
        // Keep this below the icon long-press threshold (340 ms dock, 400 ms workspace) so a
        // vertical drag that starts right after haptic feedback is never stolen as a swipe.
        val longPressGuardMs = 300L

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
            // First-tap state for DOUBLE_TAP_SWIPE_*; mirrors GestureThresholds defaults.
            var hasPendingTap = false
            var pendingTapAt = 0L
            var pendingTapPoint = Offset.Zero
            var doubleTapArmed = false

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
                        hasPendingTap = false
                        doubleTapArmed = false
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
                        val armed = hasPendingTap &&
                            change.uptimeMillis - pendingTapAt <= doubleTapTimeoutMs &&
                            (change.position - pendingTapPoint).getDistance() <= doubleTapSlopPx
                        doubleTapArmed = armed
                        // Any new touch replaces stale pending-tap state.
                        hasPendingTap = false
                    }
                    if (change.id == trackedId) {
                        val dx = change.position.x - start.x
                        val dy = change.position.y - start.y
                        val elapsed = change.uptimeMillis - downAt
                        if (committed == null) {
                            val vertical = abs(dy) >= commitPx && abs(dy) > abs(dx) * 1.2f
                            if (vertical && elapsed <= longPressGuardMs) {
                                if (doubleTapArmed && currentAllowDoubleTapSwipe.value) {
                                    committed = if (dy < 0f) {
                                        GestureId.DOUBLE_TAP_SWIPE_UP
                                    } else {
                                        GestureId.DOUBLE_TAP_SWIPE_DOWN
                                    }
                                } else {
                                    val onGroups = currentPane.value == 0
                                    if (dy < 0f && !onGroups && currentAllowSwipeUp.value) {
                                        committed = GestureId.SWIPE_UP
                                    } else if (dy > 0f && onGroups && currentAllowGroupSwipeDown.value) {
                                        committed = GestureId.SWIPE_DOWN
                                        groupSwipe = true
                                    } else if (dy > 0f && !onGroups && currentAllowHomeSwipeDown.value) {
                                        committed = GestureId.SWIPE_DOWN
                                        groupSwipe = false
                                    }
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
                    if (tracked != null) {
                        val upChange = event.changes.firstOrNull { it.id == tracked }
                        if (upChange != null) {
                            val dy = upChange.position.y - start.y
                            val dx = upChange.position.x - start.x
                            val elapsed = upChange.uptimeMillis - downAt
                            if (commit != null) {
                                event.changes.forEach { it.consume() }
                                if (abs(dy) >= swipeMinPx && abs(dy) > abs(dx) * 1.2f) {
                                    haptic()
                                    if (groupSwipe) {
                                        currentOnGroupsSwipeDown.value()
                                    } else {
                                        currentOnGesture.value(commit)
                                    }
                                }
                            } else if (!doubleTapArmed &&
                                elapsed <= tapMaxDurationMs &&
                                (upChange.position - start).getDistance() <= tapSlopPx
                            ) {
                                // Remember a clean tap so the next touch can resolve double-tap-swipe.
                                hasPendingTap = true
                                pendingTapAt = upChange.uptimeMillis
                                pendingTapPoint = upChange.position
                            }
                        }
                    }
                    trackedId = null
                    committed = null
                    groupSwipe = false
                    doubleTapArmed = false
                }
            }
        }
    }
}
