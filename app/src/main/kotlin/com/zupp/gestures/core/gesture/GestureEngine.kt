package com.zupp.gestures.core.gesture

import com.zupp.gestures.core.model.GestureId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Recognizes home gestures from one ordered stream of touch samples. */
class GestureEngine(
    private val density: Float,
    private val thresholds: GestureThresholds = GestureThresholds(),
) {
    private val swipeMinPx = thresholds.swipeMinDistanceDp * density
    private val twoFingerSwipeMinPx = thresholds.twoFingerSwipeMinDistanceDp * density
    private val tapSlopPx = thresholds.tapSlopDp * density
    private val doubleTapSlopPx = thresholds.doubleTapSlopDp * density

    private sealed interface State
    private object Idle : State
    private class PendingTap(val timeMs: Long, val point: PointerSample) : State
    private class Single(
        val downTimeMs: Long,
        val start: PointerSample,
        val doubleTapArmed: Boolean,
    ) : State {
        var last = start
    }

    private class TwoFinger(
        val firstId: Int,
        val secondId: Int,
        val first: PointerSample,
        val second: PointerSample,
    ) : State {
        var lastFirst = first
        var lastSecond = second
    }

    private object AwaitingFinalLift : State

    private var state: State = Idle

    /** Returns at most one gesture, on the lift that resolves it. */
    fun onSample(sample: TouchSample): GestureId? {
        if (sample.action == SampleAction.CANCEL) {
            reset()
            return null
        }

        val points = sample.pointers
        val current = state
        if (current === AwaitingFinalLift) {
            if (sample.action == SampleAction.UP && points.isEmpty()) reset()
            return null
        }

        if (current is TwoFinger) {
            if (points.size >= 2) {
                // Track the original pair by pointer id, never by list position, so lifting
                // one finger of a 3+ finger touch cannot swap in an unrelated pointer.
                val a = points.firstOrNull { it.id == current.firstId }
                val b = points.firstOrNull { it.id == current.secondId }
                if (a != null && b != null) {
                    current.lastFirst = a
                    current.lastSecond = b
                    return null
                }
                if (sample.action == SampleAction.UP) {
                    // One of the tracked fingers lifted while others remain: the pair is
                    // broken, resolve what was tracked and ignore the rest of the session.
                    state = AwaitingFinalLift
                    return resolvePair(current)
                }
                return null
            } else if (sample.action == SampleAction.UP) {
                state = if (points.isEmpty()) Idle else AwaitingFinalLift
                return resolvePair(current)
            }
            return null
        }

        if (sample.action == SampleAction.DOWN && points.size >= 2) {
            state = TwoFinger(points[0].id, points[1].id, points[0], points[1])
            return null
        }

        if (current is Single) {
            if (sample.action == SampleAction.UP && points.isEmpty()) {
                state = Idle
                return resolveSingle(current, sample.timeMs)
            }
            if (points.size == 1) current.last = points[0]
            return null
        }

        val tap = current as? PendingTap
        if (tap != null && sample.timeMs - tap.timeMs > thresholds.doubleTapTimeoutMs) {
            state = Idle
        }
        if (sample.action == SampleAction.DOWN && points.size == 1) {
            val start = points[0]
            val pending = state as? PendingTap
            val armed = pending != null && distance(pending.point, start) <= doubleTapSlopPx
            state = Single(sample.timeMs, start, armed)
        }
        return null
    }

    /** Discards the active session and any pending tap. */
    fun reset() {
        state = Idle
    }

    private fun resolveSingle(touch: Single, upTimeMs: Long): GestureId? {
        // The lifted pointer is absent from UP, so use its last recorded position.
        val dx = touch.last.x - touch.start.x
        val dy = touch.last.y - touch.start.y
        val travel = hypot(dx, dy)
        if (travel >= swipeMinPx) {
            return when {
                abs(dx) > abs(dy) -> if (dx < 0f) GestureId.SWIPE_LEFT else GestureId.SWIPE_RIGHT
                touch.doubleTapArmed -> if (dy < 0f) {
                    GestureId.DOUBLE_TAP_SWIPE_UP
                } else {
                    GestureId.DOUBLE_TAP_SWIPE_DOWN
                }
                dy < 0f -> GestureId.SWIPE_UP
                else -> GestureId.SWIPE_DOWN
            }
        }
        if (touch.doubleTapArmed) return GestureId.DOUBLE_TAP
        if (travel <= tapSlopPx && upTimeMs - touch.downTimeMs <= thresholds.tapMaxDurationMs) {
            state = PendingTap(upTimeMs, touch.last)
        }
        return null
    }

    private fun resolvePair(touch: TwoFinger): GestureId? {
        // Only the initial and last complete pairs matter. Defer geometry until lift.
        // Rotation wins over pinch and two-finger swipes: rotating a finger pair inevitably
        // changes spacing/travel slightly, so a clear rotation must not be misread as a pinch.
        val delta = angle(touch.lastFirst, touch.lastSecond) - angle(touch.first, touch.second)
        val rotation = when {
            delta <= -180.0 -> delta + 360.0
            delta > 180.0 -> delta - 360.0
            else -> delta
        }
        if (abs(rotation) >= thresholds.rotationMinDegrees) {
            return if (rotation > 0.0) GestureId.ROTATE_CLOCKWISE else GestureId.ROTATE_COUNTERCLOCKWISE
        }

        val initialDistance = distance(touch.first, touch.second).coerceAtLeast(1f)
        val scale = distance(touch.lastFirst, touch.lastSecond) / initialDistance
        if (scale <= thresholds.pinchMinScale) return GestureId.PINCH_IN
        if (scale >= thresholds.pinchMaxScale) return GestureId.PINCH_OUT

        val dx = ((touch.lastFirst.x - touch.first.x) + (touch.lastSecond.x - touch.second.x)) / 2f
        val dy = ((touch.lastFirst.y - touch.first.y) + (touch.lastSecond.y - touch.second.y)) / 2f
        if (abs(dy) < twoFingerSwipeMinPx || abs(dy) < abs(dx)) return null
        return if (dy < 0f) GestureId.TWO_FINGER_SWIPE_UP else GestureId.TWO_FINGER_SWIPE_DOWN
    }

    private fun distance(a: PointerSample, b: PointerSample): Float = hypot(b.x - a.x, b.y - a.y)

    private fun angle(a: PointerSample, b: PointerSample): Double =
        atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble()) * (180.0 / PI)
}
