package com.zupp.gestures.core.gesture

/**
 * A single pointer position, in pixels relative to the gesture view.
 * [id] is the stable MotionEvent pointer id.
 */
data class PointerSample(
    val id: Int,
    val x: Float,
    val y: Float,
)

enum class SampleAction {
    /** A pointer went down. For ACTION_DOWN `pointers` has 1 entry; for ACTION_POINTER_DOWN it has every pointer currently down. */
    DOWN,

    /** Movement. `pointers` has every pointer currently down. */
    MOVE,

    /**
     * A pointer went up. `pointers` contains only the pointers STILL down after the lift
     * (empty when the final pointer lifts). An engine must treat `UP` with
     * `pointers.size < 2` while in multi-touch mode as the end of the two-finger gesture.
     */
    UP,

    /** The gesture was cancelled; `pointers` is empty. */
    CANCEL,
}

/**
 * One frame of touch input fed to the gesture engine. All coordinates are in pixels;
 * [GestureEngine] converts dp thresholds using the supplied density.
 */
data class TouchSample(
    val timeMs: Long,
    val action: SampleAction,
    val pointers: List<PointerSample>,
)

/**
 * Tuning for [GestureEngine]. All dp values are density-independent pixels;
 * all ms values are milliseconds; angles are degrees.
 */
data class GestureThresholds(
    /** Minimum travel for a single-finger swipe. */
    val swipeMinDistanceDp: Float = 56f,
    /** A press longer than this at the start position is not a tap. */
    val tapMaxDurationMs: Long = 260L,
    /** Maximum movement for a press to still count as a tap. */
    val tapSlopDp: Float = 16f,
    /** Maximum gap between first tap UP and second tap DOWN. */
    val doubleTapTimeoutMs: Long = 320L,
    /** The second tap must land within this distance of the first tap. */
    val doubleTapSlopDp: Float = 40f,
    /** Minimum centroid travel for a two-finger swipe (vertical). */
    val twoFingerSwipeMinDistanceDp: Float = 48f,
    /** Distance ratio (current / initial) at or below which a pinch-in fires. */
    val pinchMinScale: Float = 0.80f,
    /** Distance ratio (current / initial) at or above which a pinch-out fires. */
    val pinchMaxScale: Float = 1.25f,
    /** Rotation delta in degrees at or above which a rotation fires. */
    val rotationMinDegrees: Float = 20f,
)
