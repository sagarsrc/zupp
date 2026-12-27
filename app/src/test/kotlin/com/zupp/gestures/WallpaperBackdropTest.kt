package com.zupp.gestures

import com.zupp.gestures.data.WallpaperBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperBackdropTest {
    @Test
    fun maxDimIsNinetyPercent() {
        assertEquals(0.90f, WallpaperBackdrop.MAX_DIM, 0.0001f)
    }

    @Test
    fun coerceDimClampsBounds() {
        assertEquals(0f, WallpaperBackdrop.coerceDim(-0.5f), 0.0001f)
        assertEquals(0f, WallpaperBackdrop.coerceDim(0f), 0.0001f)
        assertEquals(0.45f, WallpaperBackdrop.coerceDim(0.45f), 0.0001f)
        assertEquals(0.90f, WallpaperBackdrop.coerceDim(0.90f), 0.0001f)
        assertEquals(0.90f, WallpaperBackdrop.coerceDim(1.8f), 0.0001f)
    }

    @Test
    fun coerceDimHandlesNaN() {
        val result = WallpaperBackdrop.coerceDim(Float.NaN)
        assertTrue(result.isFinite())
        assertEquals(0.4f, result, 0.0001f)
        assertTrue(result in 0f..WallpaperBackdrop.MAX_DIM)
    }

    @Test
    fun shadowAlphaClampsBounds() {
        assertEquals(0f, WallpaperBackdrop.shadowAlpha(-1f), 0.0001f)
        assertEquals(0f, WallpaperBackdrop.shadowAlpha(0f), 0.0001f)
        assertEquals(0.6f, WallpaperBackdrop.shadowAlpha(0.6f), 0.0001f)
        assertEquals(1f, WallpaperBackdrop.shadowAlpha(1f), 0.0001f)
        assertEquals(1f, WallpaperBackdrop.shadowAlpha(2f), 0.0001f)
    }

    @Test
    fun shadowAlphaHandlesNaN() {
        val result = WallpaperBackdrop.shadowAlpha(Float.NaN)
        assertTrue(result.isFinite())
        assertEquals(0.8f, result, 0.0001f)
        assertTrue(result in 0f..1f)
    }
}
