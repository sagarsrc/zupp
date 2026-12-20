package com.zupp.gestures.ui.settings.pickers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.PrimaryButton
import com.zupp.gestures.ui.components.StatusPill
import com.zupp.gestures.ui.theme.ZuppColors

/**
 * Bottom sheet for choosing up to four dock apps, in tap order.
 * Pre-selects [current] and only calls [onSave] when the user taps Done.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DockEditorSheet(
    current: List<String>,
    apps: List<AppInfo>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selected = remember {
        mutableStateListOf<String>().apply {
            addAll(current.filter { it.isNotBlank() }.distinct().take(MAX_DOCK_APPS))
        }
    }
    var input by rememberSaveable { mutableStateOf("") }
    val query = input.trim()
    val uniqueApps = remember(apps) { apps.distinctBy { it.packageName } }
    val filtered = remember(uniqueApps, query) {
        if (query.isEmpty()) {
            uniqueApps
        } else {
            uniqueApps.filter { app ->
                app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true)
            }
        }
    }
    val full = selected.size >= MAX_DOCK_APPS

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = ZuppColors.InkSoft,
        contentColor = ZuppColors.Text,
        scrimColor = ZuppColors.Scrim,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ZuppColors.StrokeStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Edit dock",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ZuppColors.Text,
                    )
                    Text(
                        text = "Up to $MAX_DOCK_APPS apps in the dock",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuppColors.Muted,
                    )
                }
                StatusPill(
                    text = "${selected.size} / $MAX_DOCK_APPS",
                    active = selected.isNotEmpty(),
                )
            }
            PickerSearchField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Search apps…",
                description = "Search apps",
                modifier = Modifier.padding(top = 14.dp, bottom = 10.dp),
            )
            when {
                uniqueApps.isEmpty() -> {
                    EmptyState(
                        title = "No apps yet",
                        body = "Installed apps will appear here once loaded.",
                        icon = Icons.Rounded.Apps,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
                filtered.isEmpty() -> {
                    EmptyState(
                        title = "No matches",
                        body = "Try a different app name or package.",
                        icon = Icons.Rounded.Search,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 440.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = filtered,
                            key = { app -> app.key },
                        ) { app ->
                            val order = selected.indexOf(app.packageName)
                            val isSelected = order >= 0
                            val canToggle = isSelected || !full
                            PickerRowCard(
                                icon = app.icon,
                                label = app.label,
                                subtitle = if (isSelected) "In dock · position ${order + 1}" else null,
                                enabled = canToggle,
                                selected = isSelected,
                                onClick = {
                                    if (isSelected) {
                                        selected.remove(app.packageName)
                                    } else if (selected.size < MAX_DOCK_APPS) {
                                        selected.add(app.packageName)
                                    }
                                },
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (isSelected) {
                                            Text(
                                                text = "${order + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZuppColors.Accent,
                                            )
                                        }
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = null,
                                            enabled = canToggle,
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = ZuppColors.Accent,
                                                checkmarkColor = ZuppColors.OnAccent,
                                                uncheckedColor = ZuppColors.Muted,
                                                disabledUncheckedColor = ZuppColors.StrokeStrong,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
            PrimaryButton(
                text = "Done",
                onClick = { onSave(selected.toList()) },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        }
    }
}

private const val MAX_DOCK_APPS = 4
