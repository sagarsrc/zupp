package com.zupp.gestures.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup
import kotlin.math.roundToInt

/**
 * Owns the launcher's [AppWidgetHost]: allocates/binds widget ids, creates host views and
 * pushes size options (including Android 12+ `OPTION_APPWIDGET_SIZES`) so responsive widgets
 * such as Calendar's month view lay out for the cells they actually occupy.
 */
class WidgetHostRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    val manager: AppWidgetManager = AppWidgetManager.getInstance(appContext)
    val host: AppWidgetHost = AppWidgetHost(appContext, HOST_ID).also { host ->
        try {
            host.startListening()
        } catch (_: RuntimeException) {
            // Widget updates will still be requested on placement.
        }
    }

    /** Last grid cell measurements (px) reported by the Home workspace. */
    @Volatile
    private var cellWidthPx: Float = 0f
    @Volatile
    private var cellHeightPx: Float = 0f
    @Volatile
    private var gapPx: Float = 0f

    private val lastSizeByWidget = HashMap<Int, Pair<Int, Int>>()

    fun updateCellMetrics(widthPx: Float, heightPx: Float, gap: Float) {
        if (widthPx <= 1f || heightPx <= 1f) return
        cellWidthPx = widthPx
        cellHeightPx = heightPx
        gapPx = gap.coerceAtLeast(0f)
    }

    /** Cell size used for span math; falls back to screen estimates before first layout. */
    private fun metricsFor(cols: Int, rows: Int): Triple<Float, Float, Float> {
        val safeCols = cols.coerceAtLeast(1)
        val safeRows = rows.coerceAtLeast(1)
        if (cellWidthPx > 1f && cellHeightPx > 1f) {
            return Triple(cellWidthPx, cellHeightPx, gapPx)
        }
        val dm = appContext.resources.displayMetrics
        val gap = WIDGET_GAP_DP * dm.density
        val width = ((dm.widthPixels - 32f * dm.density - gap * (safeCols - 1)) / safeCols)
            .coerceAtLeast(1f)
        // Workspace sits below system bars + top inset and above the pane indicator + dock.
        val chromePx = (24f + 62f + 120f + 12f) * dm.density
        val height = ((dm.heightPixels - chromePx - gap * (safeRows - 1)) / safeRows)
            .coerceAtLeast(1f)
        return Triple(width, height, gap)
    }

    fun limitsFor(
        info: AppWidgetProviderInfo,
        cols: Int,
        rows: Int,
    ): WidgetSpanLimits {
        val (cw, ch, gap) = metricsFor(cols, rows)
        return WidgetSizing.limits(info, cols, rows, cw, ch, gap)
    }

    fun defaultSpans(info: AppWidgetProviderInfo, cols: Int, rows: Int): Pair<Int, Int> {
        val limits = limitsFor(info, cols, rows)
        return limits.defaultSpanX to limits.defaultSpanY
    }

    /** Default widget box size in dp for the current grid metrics, used for picker previews. */
    fun defaultSizeDp(info: AppWidgetProviderInfo, cols: Int, rows: Int): Pair<Float, Float> {
        val (spanX, spanY) = defaultSpans(info, cols, rows)
        val (cw, ch, gap) = metricsFor(cols, rows)
        val density = appContext.resources.displayMetrics.density.coerceAtLeast(0.1f)
        val widthPx = cw * spanX + gap * (spanX - 1).coerceAtLeast(0)
        val heightPx = ch * spanY + gap * (spanY - 1).coerceAtLeast(0)
        return (widthPx / density) to (heightPx / density)
    }

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(appWidgetId: Int) {
        synchronized(lastSizeByWidget) { lastSizeByWidget.remove(appWidgetId) }
        try {
            host.deleteAppWidgetId(appWidgetId)
        } catch (_: RuntimeException) {
            // Already released.
        }
    }

    fun providerInfo(appWidgetId: Int): AppWidgetProviderInfo? = try {
        manager.getAppWidgetInfo(appWidgetId)
    } catch (_: RuntimeException) {
        null
    }

    /** Tries to bind directly (default launcher); returns false when the user must confirm. */
    fun tryBind(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean = try {
        manager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider)
    } catch (_: RuntimeException) {
        false
    }

    fun bindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
        }

    fun configureIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent? {
        val configure = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configure
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
    }

    fun createView(appWidgetId: Int, info: AppWidgetProviderInfo): AppWidgetHostView {
        val view = host.createView(appContext, appWidgetId, info)
        view.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        return view
    }

    /** Providers the user can add; sorted by label. */
    fun installedProviders(): List<AppWidgetProviderInfo> = try {
        manager.installedProviders
            .filter { it.provider.packageName != appContext.packageName }
            .sortedBy { it.loadLabel(appContext.packageManager).toString().lowercase() }
    } catch (_: RuntimeException) {
        emptyList()
    }

    /** Pushes the size options for a widget that will occupy [spanX]×[spanY] cells. */
    fun updateSizeForSpans(
        appWidgetId: Int,
        spanX: Int,
        spanY: Int,
        gridCols: Int,
        gridRows: Int,
    ): Boolean {
        val (cw, ch, gap) = metricsFor(gridCols, gridRows)
        val density = appContext.resources.displayMetrics.density.coerceAtLeast(0.1f)
        val widthPx = cw * spanX + gap * (spanX - 1).coerceAtLeast(0)
        val heightPx = ch * spanY + gap * (spanY - 1).coerceAtLeast(0)
        return updateSize(appWidgetId, widthPx / density, heightPx / density)
    }

    /**
     * Tells the provider how much space it got. Mirrors Launcher3's
     * `WidgetSizes.getWidgetSizeOptions`: min/max bounds in dp plus the Android 12+
     * `OPTION_APPWIDGET_SIZES` list used by responsive/exact-layout widgets.
     */
    fun updateSize(appWidgetId: Int, widthDp: Float, heightDp: Float): Boolean {
        val wInt = widthDp.roundToInt()
        val hInt = heightDp.roundToInt()
        if (wInt <= 0 || hInt <= 0) return false
        synchronized(lastSizeByWidget) {
            if (lastSizeByWidget[appWidgetId] == (wInt to hInt)) return false
            lastSizeByWidget[appWidgetId] = wInt to hInt
        }
        val w = wInt.coerceAtLeast(1)
        val h = hInt.coerceAtLeast(1)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
            putInt(
                AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY,
                AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
            )
            putParcelableArrayList(
                AppWidgetManager.OPTION_APPWIDGET_SIZES,
                arrayListOf(SizeF(widthDp.coerceAtLeast(1f), heightDp.coerceAtLeast(1f))),
            )
        }
        return try {
            manager.updateAppWidgetOptions(appWidgetId, options)
            true
        } catch (_: RuntimeException) {
            // Provider gone.
            false
        }
    }

    companion object {
        private const val HOST_ID = 0x5A55 // "ZU"
        private const val WIDGET_GAP_DP = 4f

        @Volatile
        private var instance: WidgetHostRepository? = null

        fun get(context: Context): WidgetHostRepository = instance ?: synchronized(this) {
            instance ?: WidgetHostRepository(context.applicationContext).also { instance = it }
        }
    }
}
