package com.zupp.gestures.data

/**
 * Pure Kotlin policy helpers for the Home wallpaper backdrop: dimming bounds and
 * icon-label shadow strength. Kept free of Android imports so unit tests run on the JVM.
 */
object WallpaperBackdrop {
    const val MAX_DIM: Float = 0.90f
    private const val DEFAULT_DIM: Float = 0.4f
    private const val DEFAULT_SHADOW: Float = 0.8f

    /** Clamps a dimness value into 0f..MAX_DIM; NaN falls back to the 0.4f default. */
    fun coerceDim(value: Float): Float {
        if (value.isNaN()) return DEFAULT_DIM
        return value.coerceIn(0f, MAX_DIM)
    }

    /** Clamps a label-shadow strength into 0f..1f; NaN falls back to the 0.8f default. */
    fun shadowAlpha(strength: Float): Float {
        if (strength.isNaN()) return DEFAULT_SHADOW
        return strength.coerceIn(0f, 1f)
    }
}
