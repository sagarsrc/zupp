package com.zupp.gestures.core.gesture

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.graphics.withTranslation
import com.zupp.gestures.core.model.GestureCategory
import com.zupp.gestures.core.model.GestureId

/** Forwards view-local pointer frames to a single gesture recognizer. */
class GestureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    var onGesture: ((GestureId) -> Unit)? = null

    /** Fired (on finger release) after a long stationary press on the gesture surface. */
    var onLongPress: (() -> Unit)? = null

    /** When true, horizontal single-finger drags drive the pane strip instead of SWIPE_LEFT/RIGHT. */
    var pagingEnabled: Boolean = false

    /** When false, multi-touch results (pinch, rotation, two-finger swipes) are not dispatched. */
    var dispatchMultiTouch: Boolean = true

    /** When false, SWIPE_UP is not dispatched (the pane-wide gesture layer owns it). */
    var dispatchSwipeUp: Boolean = true

    /** Live horizontal drag: total dx in px since DOWN (only while paging drag is active). */
    var onPaneDrag: ((Float) -> Unit)? = null

    /** Horizontal drag released: total dx in px and velocity in px/s (+ = rightwards). */
    var onPaneDragEnd: ((Float, Float) -> Unit)? = null

    var hapticsEnabled: Boolean = true
    var showTrail: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            setWillNotDraw(!value)
            clearTrail()
        }

    private val density = resources.displayMetrics.density
    private val touchSlop = 12f * density
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var pagingActive = false
    private var pagingAnchorX = 0f
    private var pagingPointerId = -1
    private var lastPaneDx = 0f
    private var longPressArmed = false
    private var longPressFired = false
    private val longPressRunnable = Runnable {
        longPressArmed = true
        if (hapticsEnabled) {
            try {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            } catch (_: RuntimeException) {
                // Feedback is optional.
            }
        }
    }
    private val engine = GestureEngine(density)
    private val trail = ArrayDeque<TouchSample>()
    private val radius = 22f * density
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            0f, 0f, radius, 0xFFC9F73A.toInt(), 0x00C9F73A, Shader.TileMode.CLAMP,
        )
    }

    // A single tap on the gesture surface has no click action.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        var swallowPagingResult = false
        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downX = event.x
                downY = event.y
                downTime = event.eventTime
                pagingActive = false
                pagingAnchorX = 0f
                pagingPointerId = event.getPointerId(0)
                lastPaneDx = 0f
                longPressArmed = false
                longPressFired = false
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, LONG_PRESS_MS)
                SampleAction.DOWN
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // A second finger while paging: keep tracking the original pointer instead of
                // aborting the drag mid-gesture.
                if (!pagingActive) {
                    finishPaging(event, cancelled = true)
                    cancelLongPressTracking()
                }
                SampleAction.DOWN
            }
            MotionEvent.ACTION_MOVE -> {
                val pointerIndex = event.findPointerIndex(pagingPointerId).let { if (it < 0) 0 else it }
                val px = event.getX(pointerIndex)
                val py = event.getY(pointerIndex)
                val dx = px - downX
                val dy = py - downY
                if (!longPressFired && dx * dx + dy * dy > touchSlop * touchSlop) {
                    cancelLongPressTracking()
                }
                if (pagingEnabled) {
                    if (!pagingActive && event.pointerCount == 1 &&
                        kotlin.math.abs(dx) > touchSlop &&
                        kotlin.math.abs(dx) > kotlin.math.abs(dy) * 1.2f
                    ) {
                        pagingActive = true
                        // Anchor at the slop-crossing point so the strip starts moving exactly
                        // with the finger from zero (no jump of the pre-slop displacement).
                        pagingAnchorX = px
                        cancelLongPressTracking()
                    }
                    if (pagingActive) {
                        val rel = px - pagingAnchorX
                        lastPaneDx = rel
                        onPaneDrag?.invoke(rel)
                    }
                }
                SampleAction.MOVE
            }
            MotionEvent.ACTION_POINTER_UP -> SampleAction.UP
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                if (pagingActive) {
                    finishPaging(event, cancelled = false)
                    swallowPagingResult = true
                } else if (longPressArmed && !longPressFired) {
                    longPressFired = true
                    onLongPress?.invoke()
                }
                SampleAction.UP
            }
            MotionEvent.ACTION_CANCEL -> {
                finishPaging(event, cancelled = true)
                cancelLongPressTracking()
                SampleAction.CANCEL
            }
            else -> return true
        }

        val pointers = when (event.actionMasked) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> emptyList()
            MotionEvent.ACTION_POINTER_UP -> event.activePointers(exclude = event.actionIndex)
            else -> event.activePointers()
        }
        val sample = TouchSample(event.eventTime, action, pointers)
        if (showTrail) updateTrail(sample)

        engine.onSample(sample)?.let { id ->
            // A pane drag is not a SWIPE_LEFT/SWIPE_RIGHT action.
            if (swallowPagingResult && (id == GestureId.SWIPE_LEFT || id == GestureId.SWIPE_RIGHT)) {
                return@let
            }
            // HomeScreen's gesture layer owns multi-touch on every pane; avoid double dispatch.
            if (!dispatchMultiTouch && id.category == GestureCategory.TWO_FINGER) {
                return@let
            }
            if (!dispatchSwipeUp && id == GestureId.SWIPE_UP) return@let
            if (hapticsEnabled) {
                try {
                    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                } catch (_: RuntimeException) {
                    // Feedback is optional and must never prevent dispatch.
                }
            }
            onGesture?.invoke(id)
        }
        return true
    }

    /** Ends an active paging drag, reporting the final dx (and velocity when not cancelled). */
    private fun finishPaging(event: MotionEvent, cancelled: Boolean) {
        if (!pagingActive) return
        pagingActive = false
        val index = event.findPointerIndex(pagingPointerId).let { if (it < 0) 0 else it }
        val dx = if (cancelled) lastPaneDx else event.getX(index) - pagingAnchorX
        val elapsed = (event.eventTime - downTime).coerceAtLeast(1L)
        val velocity = if (cancelled) 0f else dx / elapsed * 1000f
        onPaneDragEnd?.invoke(dx, velocity)
        lastPaneDx = 0f
        pagingAnchorX = 0f
    }

    private fun cancelLongPressTracking() {
        removeCallbacks(longPressRunnable)
        longPressArmed = false
    }

    private fun MotionEvent.activePointers(exclude: Int = -1): List<PointerSample> =
        buildList(pointerCount) {
            for (i in 0 until pointerCount) {
                if (i != exclude) add(PointerSample(getPointerId(i), getX(i), getY(i)))
            }
        }

    private fun updateTrail(sample: TouchSample) {
        if (sample.action == SampleAction.CANCEL) {
            clearTrail()
            return
        }
        if (sample.pointers.isEmpty()) return

        // Limit visual sampling independently of the recognizer on high-rate displays.
        val last = trail.lastOrNull()
        if (sample.action == SampleAction.MOVE && last != null && sample.timeMs - last.timeMs < 12L) {
            return
        }
        if (trail.size == MAX_FRAMES) trail.removeFirst()
        trail.addLast(sample)
        if (trail.size == 1) postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!showTrail || trail.isEmpty()) return

        val now = SystemClock.uptimeMillis()
        while (trail.isNotEmpty() && now - trail.first().timeMs >= TRAIL_MS) {
            trail.removeFirst()
        }
        for (frame in trail) {
            val age = (now - frame.timeMs).coerceAtLeast(0L) / TRAIL_MS.toFloat()
            val scale = 1f + age * 0.6f
            trailPaint.alpha = ((if (frame.action == SampleAction.DOWN) 60 else 20) * (1f - age))
                .toInt().coerceIn(0, 255)
            for (pointer in frame.pointers) {
                canvas.withTranslation(pointer.x, pointer.y) {
                    scale(scale, scale)
                    drawCircle(0f, 0f, radius, trailPaint)
                }
            }
        }
        if (trail.isNotEmpty()) postInvalidateOnAnimation()
    }

    private fun clearTrail() {
        trail.clear()
        invalidate()
    }

    fun reset() {
        engine.reset()
        clearTrail()
    }

    override fun onDetachedFromWindow() {
        cancelLongPressTracking()
        reset()
        super.onDetachedFromWindow()
    }

    private companion object {
        const val TRAIL_MS = 350L
        const val MAX_FRAMES = 32
        const val LONG_PRESS_MS = 500L
    }
}
