package com.zupp.gestures.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.view.ViewGroup

/**
 * Owns the launcher's [AppWidgetHost]: allocates/binds widget ids, creates host views and
 * pushes the measured cell size to providers so widgets lay out at the right size.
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

    fun allocateId(): Int = host.allocateAppWidgetId()

    fun deleteId(appWidgetId: Int) {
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

    /** Tells the provider how much space it got (dp) so it can adapt its layout. */
    fun updateSize(appWidgetId: Int, widthDp: Int, heightDp: Int) {
        val w = widthDp.coerceAtLeast(1)
        val h = heightDp.coerceAtLeast(1)
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
        }
        try {
            manager.updateAppWidgetOptions(appWidgetId, options)
        } catch (_: RuntimeException) {
            // Provider gone.
        }
    }

    companion object {
        private const val HOST_ID = 0x5A55 // "ZU"
        @Volatile
        private var instance: WidgetHostRepository? = null

        fun get(context: Context): WidgetHostRepository = instance ?: synchronized(this) {
            instance ?: WidgetHostRepository(context.applicationContext).also { instance = it }
        }
    }
}
