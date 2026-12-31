package com.zupp.gestures.ui.home

import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Build
import android.os.Parcel
import android.view.View
import android.widget.RemoteViews
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.zupp.gestures.ui.theme.ZuppColors
import kotlin.math.min

private sealed interface WidgetPreviewSource {
    data class HostView(
        val info: AppWidgetProviderInfo,
        val remoteViews: RemoteViews?,
    ) : WidgetPreviewSource

    data class BitmapPreview(val bitmap: ImageBitmap) : WidgetPreviewSource

    data object None : WidgetPreviewSource
}

private fun cloneWithInitialLayout(
    info: AppWidgetProviderInfo,
    layoutId: Int,
): AppWidgetProviderInfo? = try {
    val parcel = Parcel.obtain()
    try {
        info.writeToParcel(parcel, 0)
        parcel.setDataPosition(0)
        AppWidgetProviderInfo.CREATOR.createFromParcel(parcel).also { copy ->
            copy.initialLayout = layoutId
        }
    } finally {
        parcel.recycle()
    }
} catch (_: RuntimeException) {
    null
}

/**
 * Loads the provider's native preview, preferring the modern APIs in the same order as the
 * Android widget picker:
 * 1. generated preview (Android 15+, `AppWidgetManager.getWidgetPreview`)
 * 2. scalable `android:previewLayout` (Android 12+)
 * 3. static `android:previewImage`
 * 4. caller-supplied app icon fallback
 */
private fun loadWidgetPreviewSource(
    context: android.content.Context,
    info: AppWidgetProviderInfo,
): WidgetPreviewSource {
    val appContext = context.applicationContext
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        try {
            if ((info.generatedPreviewCategories and
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0
            ) {
                val remoteViews = AppWidgetManager.getInstance(appContext).getWidgetPreview(
                    info.provider,
                    info.getProfile(),
                    AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
                )
                if (remoteViews != null) {
                    val initialLayout = info.previewLayout.takeIf { it != 0 } ?: info.initialLayout
                    val previewInfo = cloneWithInitialLayout(info, initialLayout) ?: info
                    return WidgetPreviewSource.HostView(previewInfo, remoteViews)
                }
            }
        } catch (_: RuntimeException) {
            // Fall through to previewLayout/previewImage.
        }
    }
    if (info.previewLayout != 0) {
        val previewInfo = cloneWithInitialLayout(info, info.previewLayout)
        if (previewInfo != null) {
            return WidgetPreviewSource.HostView(previewInfo, null)
        }
    }
    if (info.previewImage != 0) {
        val drawable = try {
            info.loadPreviewImage(context, 0)
        } catch (_: RuntimeException) {
            null
        }
        if (drawable != null) {
            try {
                val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: 384
                val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: 256
                val scale = min(1f, 512f / maxOf(w, h).toFloat())
                val bw = (w * scale).toInt().coerceAtLeast(1)
                val bh = (h * scale).toInt().coerceAtLeast(1)
                return WidgetPreviewSource.BitmapPreview(
                    drawable.toBitmap(bw, bh).asImageBitmap(),
                )
            } catch (_: RuntimeException) {
                // Fall through to fallback.
            }
        }
    }
    return WidgetPreviewSource.None
}

/**
 * Renders a provider's native preview scaled into [modifier]'s box. [fallback] is shown when the
 * provider exposes no preview at all.
 */
@Composable
internal fun WidgetPreviewBox(
    info: AppWidgetProviderInfo,
    defaultSizeDp: Pair<Float, Float>,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val generatedPreviewKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
        info.generatedPreviewCategories
    } else {
        0
    }
    val source = remember(
        info.provider,
        info.previewLayout,
        info.previewImage,
        generatedPreviewKey,
    ) {
        loadWidgetPreviewSource(context, info)
    }
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ZuppColors.PanelHi.copy(alpha = 0.45f))
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (source) {
            is WidgetPreviewSource.HostView -> {
                val widgetW = defaultSizeDp.first.coerceAtLeast(1f)
                val widgetH = defaultSizeDp.second.coerceAtLeast(1f)
                val availW = maxWidth.value - 8f
                val availH = maxHeight.value - 8f
                if (availW > 0f && availH > 0f) {
                    val scale = min(
                        min(availW / widgetW, availH / widgetH),
                        1.4f,
                    ).coerceAtLeast(0.05f)
                    Box(
                        modifier = Modifier
                            .layout { measurable, _ ->
                                val wPx = with(density) { widgetW.dp.roundToPx() }
                                val hPx = with(density) { widgetH.dp.roundToPx() }
                                val placeable = measurable.measure(
                                    androidx.compose.ui.unit.Constraints.fixed(wPx, hPx),
                                )
                                layout(
                                    width = (wPx * scale).roundToInt().coerceAtLeast(1),
                                    height = (hPx * scale).roundToInt().coerceAtLeast(1),
                                ) {
                                    placeable.place(0, 0)
                                }
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0f, 0f)
                            },
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                AppWidgetHostView(ctx).apply {
                                    setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
                                    try {
                                        setAppWidget(-1, source.info)
                                        // null remoteViews still triggers initialLayout inflation
                                        // (the provider's previewLayout) via getDefaultView().
                                        updateAppWidget(source.remoteViews)
                                    } catch (_: RuntimeException) {
                                        // Keep the empty view; card background is still shown.
                                    }
                                    setClipToPadding(false)
                                    setClipChildren(false)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            is WidgetPreviewSource.BitmapPreview -> {
                Image(
                    bitmap = source.bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            WidgetPreviewSource.None -> fallback()
        }
    }
}
