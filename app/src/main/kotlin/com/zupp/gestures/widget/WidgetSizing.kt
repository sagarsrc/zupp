package com.zupp.gestures.widget

import android.appwidget.AppWidgetProviderInfo
import kotlin.math.ceil
import kotlin.math.min

/**
 * Cell span limits for a widget provider, mirroring AOSP Launcher3's
 * `LauncherAppWidgetProviderInfo.initSpans` math:
 *
 * `widgetSizePx = n * cellSizePx + (n - 1) * gapPx`, so
 * `span = max(1, ceil((widgetSizePx + paddingPx + gapPx) / (cellSizePx + gapPx)))`.
 */
data class WidgetSpanLimits(
    val defaultSpanX: Int,
    val defaultSpanY: Int,
    val minSpanX: Int,
    val minSpanY: Int,
    val maxSpanX: Int,
    val maxSpanY: Int,
    val resizeHorizontal: Boolean,
    val resizeVertical: Boolean,
) {
    val resizable: Boolean get() = resizeHorizontal || resizeVertical
}

object WidgetSizing {
    /** Equivalent of Launcher3's `getSpan` solving for n cells. */
    fun spanForSize(sizePx: Int, cellPx: Float, gapPx: Float, paddingPx: Int = 0): Int {
        val step = (cellPx + gapPx).coerceAtLeast(1f)
        val raw = ceil((sizePx + paddingPx + gapPx) / step).toInt()
        return raw.coerceAtLeast(1)
    }

    /**
     * Computes default/min/max spans and resize axes for [info] on a grid of [cols]×[rows].
     * Provider dimensions are in px (as exposed by [AppWidgetProviderInfo]); cell metrics are
     * also px.
     */
    fun limits(
        info: AppWidgetProviderInfo,
        cols: Int,
        rows: Int,
        cellWidthPx: Float,
        cellHeightPx: Float,
        gapPx: Float,
        widgetPaddingPx: Int = 0,
    ): WidgetSpanLimits {
        val safeCols = cols.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)

        val defaultRawX = spanForSize(info.minWidth, cellWidthPx, gapPx, widgetPaddingPx)
        val defaultRawY = spanForSize(info.minHeight, cellHeightPx, gapPx, widgetPaddingPx)

        // minResize* has no effect when larger than minWidth/minHeight.
        val minResizeRawX = spanForSize(info.minResizeWidth, cellWidthPx, gapPx, widgetPaddingPx)
        val minResizeRawY = spanForSize(info.minResizeHeight, cellHeightPx, gapPx, widgetPaddingPx)

        // maxResize* has no effect when smaller than minWidth/minHeight.
        val maxResizeRawX = if (info.maxResizeWidth >= info.minWidth && info.maxResizeWidth > 0) {
            spanForSize(info.maxResizeWidth, cellWidthPx, gapPx, widgetPaddingPx)
        } else {
            null
        }
        val maxResizeRawY = if (info.maxResizeHeight >= info.minHeight && info.maxResizeHeight > 0) {
            spanForSize(info.maxResizeHeight, cellHeightPx, gapPx, widgetPaddingPx)
        } else {
            null
        }

        var maxSpanX = maxResizeRawX?.let { min(safeCols, it) } ?: safeCols
        var maxSpanY = maxResizeRawY?.let { min(safeRows, it) } ?: safeRows
        maxSpanX = maxSpanX.coerceIn(1, safeCols)
        maxSpanY = maxSpanY.coerceIn(1, safeRows)

        var spanX = defaultRawX
        var spanY = defaultRawY
        // Android 12+ targetCell* replace the default span only when inside the resize range.
        val targetX = info.targetCellWidth
        val targetY = info.targetCellHeight
        if (targetX >= minResizeRawX && targetX <= maxSpanX &&
            targetY >= minResizeRawY && targetY <= maxSpanY
        ) {
            spanX = targetX
            spanY = targetY
        }
        spanX = spanX.coerceIn(1, safeCols)
        spanY = spanY.coerceIn(1, safeRows)

        val minSpanX = min(spanX, minResizeRawX).coerceIn(1, safeCols)
        val minSpanY = min(spanY, minResizeRawY).coerceIn(1, safeRows)
        maxSpanX = maxSpanX.coerceIn(minSpanX, safeCols)
        maxSpanY = maxSpanY.coerceIn(minSpanY, safeRows)

        val resizeHorizontal = (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0 &&
            minSpanX < safeCols && maxSpanX > 1 && minSpanX < maxSpanX
        val resizeVertical = (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0 &&
            minSpanY < safeRows && maxSpanY > 1 && minSpanY < maxSpanY

        return WidgetSpanLimits(
            defaultSpanX = spanX,
            defaultSpanY = spanY,
            minSpanX = minSpanX,
            minSpanY = minSpanY,
            maxSpanX = maxSpanX,
            maxSpanY = maxSpanY,
            resizeHorizontal = resizeHorizontal,
            resizeVertical = resizeVertical,
        )
    }

    /**
     * Applies Launcher3's `applyDeltaAndBound` to a single axis.
     *
     * @param startStart inclusive start cell (0-based)
     * @param startSpan span in cells
     * @param deltaCells requested span delta (positive grows)
     * @param affectsStart true when the leading edge is being dragged (anchor moves,
     *   trailing edge fixed); false when the trailing edge is dragged.
     */
    fun resizeAxis(
        startStart: Int,
        startSpan: Int,
        deltaCells: Int,
        minSpan: Int,
        maxSpan: Int,
        gridCells: Int,
        affectsStart: Boolean,
    ): Pair<Int, Int> {
        val end = startStart + startSpan
        if (!affectsStart) {
            val newEnd = (end + deltaCells).coerceIn(
                startStart + minSpan.coerceAtLeast(1),
                min(startStart + maxSpan.coerceAtLeast(1), gridCells),
            )
            return startStart to (newEnd - startStart)
        }
        val newStart = (startStart + deltaCells).coerceIn(
            (end - maxSpan.coerceAtLeast(1)).coerceAtLeast(0),
            (end - minSpan.coerceAtLeast(1)).coerceAtMost(end - 1),
        )
        return newStart to (end - newStart)
    }
}
