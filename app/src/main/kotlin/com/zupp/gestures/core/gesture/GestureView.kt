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
import com.zupp.gestures.core.model.GestureId

/** Forwards view-local pointer frames to a single gesture recognizer. */
class GestureView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    var onGesture: ((GestureId) -> Unit)? = null

    /** Fired (on finger release) after a long stationary press on the gesture surface. */
    var onLongPress: (() -> Unit)? = null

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
        val action = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downX = event.x
                downY = event.y
                longPressArmed = false
                longPressFired = false
                removeCallbacks(longPressRunnable)
                postDelayed(longPressRunnable, LONG_PRESS_MS)
                SampleAction.DOWN
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                cancelLongPressTracking()
                SampleAction.DOWN
            }
            MotionEvent.ACTION_MOVE -> {
                if (!longPressFired && (event.x - downX).let { it * it } + (event.y - downY).let { it * it } >
                    touchSlop * touchSlop
                ) {
                    cancelLongPressTracking()
                }
                SampleAction.MOVE
            }
            MotionEvent.ACTION_POINTER_UP -> SampleAction.UP
            MotionEvent.ACTION_UP -> {
                removeCallbacks(longPressRunnable)
                if (longPressArmed && !longPressFired) {
                    longPressFired = true
                    onLongPress?.invoke()
                }
                SampleAction.UP
            }
            MotionEvent.ACTION_CANCEL -> {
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
