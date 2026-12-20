package com.zupp.gestures.ui.home

import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Widgets

/** Bottom sheet listing installed widget providers; picking one starts the bind flow. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(
    providers: List<AppWidgetProviderInfo>,
    onPick: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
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
                text = "Widgets take a 2×2 block on the current pane",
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
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    contentPadding = PaddingValues(bottom = 28.dp),
                ) {
                    items(providers) { info ->
                        val label = remember(info.provider) {
                            runCatching { info.loadLabel(context.packageManager).toString() }
                                .getOrNull()
                                ?.takeIf { it.isNotBlank() }
                                ?: info.provider.packageName
                        }
                        val icon: ImageBitmap? = remember(info.provider, info.previewImage) {
                            runCatching {
                                context.packageManager.getApplicationIcon(info.provider.packageName).toBitmap(96, 96).asImageBitmap()
                            }.getOrNull()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onPick(info) }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            } else {
                                IconBadge(
                                    icon = Icons.Rounded.Widgets,
                                    size = 40.dp,
                                    iconSize = 20.dp,
                                    tint = ZuppColors.Text,
                                    background = ZuppColors.PanelHi,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZuppColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = info.provider.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuppColors.Muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
