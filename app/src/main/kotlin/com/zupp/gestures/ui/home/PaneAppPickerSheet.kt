package com.zupp.gestures.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.fuzzyMatchScore
import com.zupp.gestures.ui.theme.ZuppColors

/**
 * Add/remove apps in a target (a home pane or a folder): 4-column app grid with fuzzy
 * search. Tapping an app toggles it; selected apps show an accent check.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaneAppPickerSheet(
    apps: List<AppInfo>,
    existingKeys: Set<String>,
    themedIcons: Boolean,
    onToggle: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Add apps to pane",
    selectedHint: String = "Tap to add or remove · ${existingKeys.size} on this pane",
    selectedContentDescription: String = "On this pane",
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val trimmed = query.trim()
    val filtered = remember(apps, trimmed) {
        if (trimmed.isEmpty()) {
            apps
        } else {
            apps.mapNotNull { app ->
                val score = fuzzyMatchScore(trimmed, app.label)
                    ?: fuzzyMatchScore(trimmed, app.packageName)
                score?.let { app to it }
            }.sortedWith(compareBy({ it.second }, { it.first.label.lowercase() }))
                .map { it.first }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZuppColors.Panel,
        contentColor = ZuppColors.Text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ZuppColors.StrokeStrong) },
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 640.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ZuppColors.Text,
                    )
                    Text(
                        text = selectedHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuppColors.Muted,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close app picker", tint = ZuppColors.Text)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(ZuppColors.PanelHi)
                    .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = ZuppColors.Muted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search apps",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZuppColors.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = ZuppColors.Text),
                        cursorBrush = SolidColor(ZuppColors.Accent),
                        decorationBox = { field ->
                            Box(Modifier.fillMaxWidth(), Alignment.CenterStart) { field() }
                        },
                    )
                }
            }
            LazyVerticalGrid(
                state = androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 28.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.key }) { app ->
                    val label = app.label.trim().ifEmpty { app.packageName }
                    val onPane = app.key in existingKeys
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(role = Role.Button) { onToggle(app) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(56.dp)) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(18.dp))
                                    .then(
                                        if (onPane) Modifier.border(2.dp, ZuppColors.Accent, RoundedCornerShape(18.dp))
                                        else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                val mono = app.iconMonochrome
                                val icon = app.icon
                                when {
                                    themedIcons && mono != null -> Image(
                                        bitmap = mono,
                                        contentDescription = null,
                                        colorFilter = ColorFilter.tint(ZuppColors.Text),
                                        modifier = Modifier.fillMaxSize().padding(6.dp),
                                    )
                                    icon != null -> Image(
                                        bitmap = icon,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    else -> Text(
                                        label.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ZuppColors.Text,
                                    )
                                }
                            }
                            if (onPane) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = selectedContentDescription,
                                    tint = ZuppColors.Accent,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp),
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (onPane) ZuppColors.Accent else ZuppColors.Text,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
