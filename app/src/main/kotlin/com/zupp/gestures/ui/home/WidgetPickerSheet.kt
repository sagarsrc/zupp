package com.zupp.gestures.ui.home

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.IconBadge
import com.zupp.gestures.ui.theme.ZuppColors
import com.zupp.gestures.widget.WidgetHostRepository

/** Bottom sheet listing installed widget providers with their native previews. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(
    providers: List<AppWidgetProviderInfo>,
    gridCols: Int,
    gridRows: Int,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val widgetHost = remember(context) { WidgetHostRepository.get(context.applicationContext) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZuppColors.Panel,
        contentColor = ZuppColors.Text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ZuppColors.StrokeStrong) },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Add widget",
                style = MaterialTheme.typography.titleLarge,
                color = ZuppColors.Text,
                modifier = Modifier.padding(start = 24.dp, bottom = 4.dp),
            )
            Text(
                text = "Placed at the widget's default size · resize in Home edit mode",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )
            if (providers.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        title = "No widgets available",
                        body = "No installed app offers a home-screen widget.",
                        icon = Icons.Rounded.Widgets,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(
                        items = providers,
                        key = { index, info ->
                            "${info.provider.flattenToShortString()}#$index"
                        },
                    ) { _, info ->
                        WidgetProviderCard(
                            info = info,
                            gridCols = gridCols,
                            gridRows = gridRows,
                            widgetHost = widgetHost,
                            onPick = onPick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetProviderCard(
    info: AppWidgetProviderInfo,
    gridCols: Int,
    gridRows: Int,
    widgetHost: WidgetHostRepository,
    onPick: (AppWidgetProviderInfo) -> Unit,
) {
    val context = LocalContext.current
    val label = remember(info.provider) {
        runCatching { info.loadLabel(context.packageManager).toString() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: info.provider.packageName
    }
    val spans = remember(
        info.provider,
        info.minWidth,
        info.minHeight,
        info.targetCellWidth,
        info.targetCellHeight,
        info.minResizeWidth,
        info.minResizeHeight,
        info.maxResizeWidth,
        info.maxResizeHeight,
        gridCols,
        gridRows,
    ) {
        widgetHost.defaultSpans(info, gridCols, gridRows)
    }
    val previewSize = remember(spans, gridCols, gridRows) {
        widgetHost.defaultSizeDp(info, gridCols, gridRows)
    }
    val icon: ImageBitmap? = remember(info.provider) {
        runCatching {
            context.packageManager
                .getApplicationIcon(info.provider.packageName)
                .toBitmap(96, 96)
                .asImageBitmap()
        }.getOrNull()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(ZuppColors.Panel)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button) { onPick(info) }
            .padding(8.dp),
    ) {
        WidgetPreviewBox(
            info = info,
            defaultSizeDp = previewSize,
            modifier = Modifier.fillMaxWidth().height(110.dp),
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                IconBadge(
                    icon = Icons.Rounded.Widgets,
                    size = 44.dp,
                    iconSize = 22.dp,
                    tint = ZuppColors.Text,
                    background = ZuppColors.PanelHi,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = ZuppColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Text(
            text = "${spans.first}×${spans.second} · ${info.provider.packageName}",
            style = MaterialTheme.typography.bodySmall,
            color = ZuppColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}
