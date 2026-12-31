package com.zupp.gestures

import android.appwidget.AppWidgetProviderInfo
import com.zupp.gestures.widget.WidgetSizing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WidgetSizingTest {
    private val cellW = 200f
    private val cellH = 300f
    private val gap = 10f

    private fun info(
        minWidth: Int = 0,
        minHeight: Int = 0,
        minResizeWidth: Int = 0,
        minResizeHeight: Int = 0,
        maxResizeWidth: Int = 0,
        maxResizeHeight: Int = 0,
        targetCellWidth: Int = 0,
        targetCellHeight: Int = 0,
        resizeMode: Int = AppWidgetProviderInfo.RESIZE_BOTH,
    ): AppWidgetProviderInfo = AppWidgetProviderInfo().apply {
        this.minWidth = minWidth
        this.minHeight = minHeight
        this.minResizeWidth = minResizeWidth
        this.minResizeHeight = minResizeHeight
        this.maxResizeWidth = maxResizeWidth
        this.maxResizeHeight = maxResizeHeight
        this.targetCellWidth = targetCellWidth
        this.targetCellHeight = targetCellHeight
        this.resizeMode = resizeMode
    }

    @Test
    fun spanFormulaMatchesLauncher3CellGeometry() {
        // 2 cells = 2*200 + 1*10 = 410px; 3 cells = 630px.
        assertEquals(1, WidgetSizing.spanForSize(200, cellW, gap))
        assertEquals(2, WidgetSizing.spanForSize(410, cellW, gap))
        assertEquals(3, WidgetSizing.spanForSize(411, cellW, gap))
        assertEquals(1, WidgetSizing.spanForSize(0, cellW, gap))
    }

    @Test
    fun calendarStyleTargetCellsWinWhenTheyFitTheGrid() {
        // Calendar month style provider: target 3x4 on a 4x5 grid.
        val limits = WidgetSizing.limits(
            info(minWidth = 400, minHeight = 400, targetCellWidth = 3, targetCellHeight = 4),
            cols = 4,
            rows = 5,
            cellWidthPx = cellW,
            cellHeightPx = cellH,
            gapPx = gap,
        )
        assertEquals(3, limits.defaultSpanX)
        assertEquals(4, limits.defaultSpanY)
        assertEquals(1, limits.minSpanX)
        assertEquals(1, limits.minSpanY)
        assertEquals(4, limits.maxSpanX)
        assertEquals(5, limits.maxSpanY)
        assertTrue(limits.resizeHorizontal)
        assertTrue(limits.resizeVertical)
    }

    @Test
    fun targetCellsLargerThanGridFallBackToMinWidthSpan() {
        val limits = WidgetSizing.limits(
            info(minWidth = 610, minHeight = 300, targetCellWidth = 5, targetCellHeight = 1),
            cols = 4,
            rows = 5,
            cellWidthPx = cellW,
            cellHeightPx = cellH,
            gapPx = gap,
        )
        assertEquals(3, limits.defaultSpanX)
        assertEquals(1, limits.defaultSpanY)
    }

    @Test
    fun minAndMaxResizeConstraintsSetTheResizableRange() {
        val limits = WidgetSizing.limits(
            // minWidth 2 cells, minResize 1 cell, maxResize 3 cells.
            info(
                minWidth = 410,
                minHeight = 600,
                minResizeWidth = 150,
                minResizeHeight = 600,
                maxResizeWidth = 610,
                maxResizeHeight = 600,
            ),
            cols = 4,
            rows = 5,
            cellWidthPx = cellW,
            cellHeightPx = cellH,
            gapPx = gap,
        )
        assertEquals(2, limits.defaultSpanX)
        assertEquals(2, limits.defaultSpanY)
        assertEquals(1, limits.minSpanX)
        assertEquals(2, limits.minSpanY)
        assertEquals(3, limits.maxSpanX)
        assertEquals(2, limits.maxSpanY)
        assertTrue(limits.resizeHorizontal)
        assertFalse(limits.resizeVertical)
    }

    @Test
    fun resizeModeNoneDisablesHandles() {
        val limits = WidgetSizing.limits(
            info(minWidth = 410, minHeight = 310, resizeMode = AppWidgetProviderInfo.RESIZE_NONE),
            cols = 4,
            rows = 5,
            cellWidthPx = cellW,
            cellHeightPx = cellH,
            gapPx = gap,
        )
        assertFalse(limits.resizeHorizontal)
        assertFalse(limits.resizeVertical)
        assertFalse(limits.resizable)
    }

    @Test
    fun maxResizeSmallerThanMinWidthIsIgnored() {
        val limits = WidgetSizing.limits(
            info(minWidth = 410, minHeight = 310, maxResizeWidth = 100, maxResizeHeight = 100),
            cols = 4,
            rows = 5,
            cellWidthPx = cellW,
            cellHeightPx = cellH,
            gapPx = gap,
        )
        assertEquals(4, limits.maxSpanX)
        assertEquals(5, limits.maxSpanY)
    }

    @Test
    fun resizeAxisClampsTrailingEdgeToGridAndLimits() {
        // Start at col 1 spanning 2 within 4 columns; grow right by 2 -> clamps to 3 (cols 1..3).
        val grow = WidgetSizing.resizeAxis(
            startStart = 1,
            startSpan = 2,
            deltaCells = 2,
            minSpan = 1,
            maxSpan = 4,
            gridCells = 4,
            affectsStart = false,
        )
        assertEquals(1 to 3, grow)

        // Shrink below minSpan stays at minSpan.
        val shrink = WidgetSizing.resizeAxis(
            startStart = 1,
            startSpan = 2,
            deltaCells = -5,
            minSpan = 2,
            maxSpan = 4,
            gridCells = 4,
            affectsStart = false,
        )
        assertEquals(1 to 2, shrink)
    }

    @Test
    fun resizeAxisLeadingEdgeMovesAnchorAndClampsToGridStart() {
        // Start col 2 span 2; drag left edge left by 1 -> col 1 span 3.
        val growLeft = WidgetSizing.resizeAxis(
            startStart = 2,
            startSpan = 2,
            deltaCells = -1,
            minSpan = 1,
            maxSpan = 4,
            gridCells = 4,
            affectsStart = true,
        )
        assertEquals(1 to 3, growLeft)

        // Drag left edge far left -> stops at col 0.
        val clampStart = WidgetSizing.resizeAxis(
            startStart = 2,
            startSpan = 2,
            deltaCells = -5,
            minSpan = 1,
            maxSpan = 4,
            gridCells = 4,
            affectsStart = true,
        )
        assertEquals(0 to 4, clampStart)

        // Drag left edge right -> shrinks to minSpan with anchor moved.
        val shrinkLeft = WidgetSizing.resizeAxis(
            startStart = 0,
            startSpan = 3,
            deltaCells = 5,
            minSpan = 2,
            maxSpan = 4,
            gridCells = 4,
            affectsStart = true,
        )
        assertEquals(1 to 2, shrinkLeft)
    }
}
