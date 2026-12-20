package com.zupp.gestures

import com.zupp.gestures.core.gesture.GestureEngine
import com.zupp.gestures.core.gesture.PointerSample
import com.zupp.gestures.core.gesture.SampleAction
import com.zupp.gestures.core.gesture.TouchSample
import com.zupp.gestures.core.model.GestureId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class GestureEngineTest {
    private val engine = GestureEngine(density = 2.5f)
    private val first = PointerSample(0, 300f, 400f)
    private val second = PointerSample(1, 500f, 400f)

    private fun down(t: Long, vararg points: PointerSample) {
        assertNull("DOWN at $t", engine.onSample(TouchSample(t, SampleAction.DOWN, points.toList())))
    }

    private fun move(t: Long, vararg points: PointerSample) {
        assertNull("MOVE at $t", engine.onSample(TouchSample(t, SampleAction.MOVE, points.toList())))
    }

    private fun up(t: Long, vararg remaining: PointerSample): GestureId? =
        engine.onSample(TouchSample(t, SampleAction.UP, remaining.toList()))

    private fun cancel(t: Long) {
        assertNull(engine.onSample(TouchSample(t, SampleAction.CANCEL, emptyList())))
    }

    private fun tap(t: Long, point: PointerSample = first): GestureId? {
        down(t, point)
        return up(t + 40)
    }

    private fun stroke(dx: Float = 0f, dy: Float = 0f, t: Long = 0): GestureId? {
        down(t, first)
        move(t + 60, first.copy(x = first.x + dx, y = first.y + dy))
        return up(t + 80)
    }

    private fun startPair(t: Long = 0, other: PointerSample = second) {
        down(t, first)
        down(t + 10, first, other)
    }

    private fun pairStroke(a: PointerSample, b: PointerSample): GestureId? {
        startPair()
        move(60, a, b)
        val result = up(80, a)
        assertNull(up(90))
        return result
    }

    private fun translatePair(dy: Float, dx: Float = 0f) = pairStroke(
        first.copy(x = first.x + dx, y = first.y + dy),
        second.copy(x = second.x + dx, y = second.y + dy),
    )

    private fun rotatedPoint(degrees: Double): PointerSample {
        val radians = Math.toRadians(degrees)
        return second.copy(
            x = first.x + 200f * cos(radians).toFloat(),
            y = first.y + 200f * sin(radians).toFloat(),
        )
    }

    @Test
    fun swipeUp() {
        assertEquals(GestureId.SWIPE_UP, stroke(dy = -150f))
    }

    @Test
    fun swipeDown() {
        assertEquals(GestureId.SWIPE_DOWN, stroke(dy = 150f))
    }

    @Test
    fun swipeLeft() {
        assertEquals(GestureId.SWIPE_LEFT, stroke(dx = -150f))
    }

    @Test
    fun swipeRight() {
        assertEquals(GestureId.SWIPE_RIGHT, stroke(dx = 150f))
    }

    @Test
    fun justBelowSwipeDistanceIsNeitherSwipeNorTap() {
        assertNull(stroke(dy = 139f))
        assertNull(tap(120, first.copy(y = 539f)))
    }

    @Test
    fun slowSwipeAtMinimumDistanceStillCounts() {
        down(0, first)
        move(900, first.copy(y = 260f))
        assertEquals(GestureId.SWIPE_UP, up(1000))
    }

    @Test
    fun diagonalUsesTotalDistanceAndVerticalWinsTie() {
        assertEquals(GestureId.SWIPE_DOWN, stroke(dx = -100f, dy = 100f))
    }

    @Test
    fun nearbyQuickTapsEmitOnceOnSecondLift() {
        assertNull(tap(0))
        assertEquals(GestureId.DOUBLE_TAP, tap(100, first.copy(x = 320f)))
        assertNull(tap(200))
    }

    @Test
    fun fourHundredMillisecondGapExpiresTap() {
        assertNull(tap(0))
        assertNull(tap(440))
        assertEquals(GestureId.DOUBLE_TAP, tap(520))
    }

    @Test
    fun tapsFiftyDpApartDoNotCombine() {
        assertNull(tap(0))
        assertNull(tap(100, first.copy(x = 425f)))
    }

    @Test
    fun tapLimitsAreInclusiveAndMeasuredFromLastPositionAndLift() {
        down(0, first)
        move(240, first.copy(x = 340f))
        assertNull(up(260))
        assertEquals(GestureId.DOUBLE_TAP, tap(580, first.copy(x = 440f)))
    }

    @Test
    fun longPressDoesNotArmDoubleTap() {
        down(0, first)
        assertNull(up(261))
        assertNull(tap(300))
    }

    @Test
    fun tapThenSwipeUp() {
        assertNull(tap(0))
        assertEquals(GestureId.DOUBLE_TAP_SWIPE_UP, stroke(dy = -150f, t = 100))
    }

    @Test
    fun tapThenSwipeDown() {
        assertNull(tap(0))
        assertEquals(GestureId.DOUBLE_TAP_SWIPE_DOWN, stroke(dy = 150f, t = 100))
    }

    @Test
    fun tapThenSwipeLeftRemainsHorizontal() {
        assertNull(tap(0))
        assertEquals(GestureId.SWIPE_LEFT, stroke(dx = -150f, t = 100))
    }

    @Test
    fun tapThenSwipeRightRemainsHorizontal() {
        assertNull(tap(0))
        assertEquals(GestureId.SWIPE_RIGHT, stroke(dx = 150f, t = 100))
    }

    @Test
    fun swipeAfterDoubleTapAndTimeoutIsOrdinary() {
        assertNull(tap(0))
        assertEquals(GestureId.DOUBLE_TAP, tap(100))
        assertEquals(GestureId.SWIPE_UP, stroke(dy = -150f, t = 600))
    }

    @Test
    fun secondPointerDisarmsDoubleTap() {
        assertNull(tap(0))
        startPair(100)
        assertNull(up(140, first))
        assertNull(up(160))
        assertNull(tap(200))
    }

    @Test
    fun twoFingersSwipeUpSixtyDp() {
        assertEquals(GestureId.TWO_FINGER_SWIPE_UP, translatePair(-150f))
    }

    @Test
    fun twoFingersSwipeDownSixtyDp() {
        assertEquals(GestureId.TWO_FINGER_SWIPE_DOWN, translatePair(150f))
    }

    @Test
    fun twoFingersMovingThirtyDpDoNotSwipe() {
        assertNull(translatePair(75f))
    }

    @Test
    fun predominantlyHorizontalPairDoesNotSwipe() {
        assertNull(translatePair(dy = 150f, dx = 160f))
    }

    @Test
    fun pinchInFromTwoHundredToOneHundredTwentyPixels() {
        assertEquals(GestureId.PINCH_IN, pairStroke(first, second.copy(x = 420f)))
    }

    @Test
    fun pinchOutFromTwoHundredToThreeHundredPixels() {
        assertEquals(GestureId.PINCH_OUT, pairStroke(first, second.copy(x = 600f)))
    }

    @Test
    fun positiveScreenAngleIsClockwise() {
        assertEquals(GestureId.ROTATE_CLOCKWISE, pairStroke(first, rotatedPoint(30.0)))
    }

    @Test
    fun negativeScreenAngleIsCounterclockwise() {
        assertEquals(GestureId.ROTATE_COUNTERCLOCKWISE, pairStroke(first, rotatedPoint(-30.0)))
    }

    @Test
    fun tenDegreesIsTooSmall() {
        assertNull(pairStroke(first, rotatedPoint(10.0)))
    }

    @Test
    fun rotationAcrossAngleBoundaryUsesShortestArc() {
        startPair(other = rotatedPoint(165.0))
        move(60, first, rotatedPoint(-165.0))
        assertEquals(GestureId.ROTATE_CLOCKWISE, up(80, first))
        assertNull(up(90))
    }

    @Test
    fun rotationTakesPriorityOverPinchAndVerticalTravel() {
        // The pair closes from 200px to ~120px while rotating ~25 degrees: rotation must win.
        val a = first.copy(y = 550f)
        val b = second.copy(x = 300f, y = 670f)
        assertEquals(GestureId.ROTATE_CLOCKWISE, pairStroke(a, b))
    }

    @Test
    fun rotationTakesPriorityOverVerticalTravel() {
        val a = first.copy(y = 550f)
        val b = second.copy(x = 300f, y = 750f)
        assertEquals(GestureId.ROTATE_CLOCKWISE, pairStroke(a, b))
    }

    @Test
    fun thirdPointerDoesNotAffectPairOrResolveOnItsLift() {
        startPair()
        down(20, first, second, PointerSample(2, 400f, 100f))
        val a = first.copy(y = 250f)
        val b = second.copy(y = 250f)
        move(60, a, b, PointerSample(2, 400f, 900f))
        assertNull(up(70, a, b))
        assertEquals(GestureId.TWO_FINGER_SWIPE_UP, up(80, a))
        assertNull(up(90))
    }

    @Test
    fun remainingFingerCannotEmitAnotherSwipe() {
        startPair()
        val a = first.copy(y = 250f)
        move(60, a, second.copy(y = 250f))
        assertEquals(GestureId.TWO_FINGER_SWIPE_UP, up(80, a))
        move(100, a.copy(y = 150f))
        move(120, a.copy(y = 50f))
        assertNull(up(140))
        assertEquals(GestureId.SWIPE_DOWN, stroke(dy = 150f, t = 200))
    }

    @Test
    fun cancelDiscardsRecognizablePinchAndAllowsFreshSession() {
        startPair()
        move(60, first, second.copy(x = 420f))
        cancel(80)
        assertEquals(GestureId.SWIPE_UP, stroke(dy = -150f, t = 100))
    }

    @Test
    fun cancelDiscardsArmedDoubleTapSwipe() {
        assertNull(tap(0))
        down(100, first)
        move(150, first.copy(y = 200f))
        cancel(160)
        assertNull(tap(200))
    }

    @Test
    fun liftingFirstPointerOfThreeFingerTouchDoesNotSwapPair() {
        val third = PointerSample(2, 300f, 600f)
        startPair()
        down(20, first, second, third)
        // Lifting pointer index 0 must not swap the remaining (second, third) pair in as a
        // phantom pinch/rotation; the tracked pair is broken and resolves to nothing.
        assertNull(up(60, second, third))
        move(70, second, third)
        assertNull(up(80, third))
        assertNull(up(90))
        assertEquals(GestureId.SWIPE_UP, stroke(dy = -150f, t = 200))
    }

    @Test
    fun resetClearsPendingTap() {
        assertNull(tap(0))
        engine.reset()
        assertNull(tap(100))
        assertEquals(GestureId.DOUBLE_TAP, tap(200))
    }
}
