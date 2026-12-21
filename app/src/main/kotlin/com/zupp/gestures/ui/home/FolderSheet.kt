package com.zupp.gestures.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppRef
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.ui.components.PrimaryButton
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.components.ZuppTopBar
import com.zupp.gestures.ui.theme.ZuppColors
import kotlin.math.abs

private const val SheetLongPressMillis = 400L

@Composable
fun FolderSheet(
    folder: HomeItem.Folder,
    appsByKey: Map<String, AppInfo>,
    allApps: List<AppInfo>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onRename: (String) -> Unit,
    onChangeApps: (List<AppRef>) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showRename by remember { mutableStateOf(false) }
    var showRemove by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf(folder.name) }

    val apps = remember(folder.apps, appsByKey) {
        folder.apps.mapNotNull { appsByKey[it.key] }
    }

    ZuppBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            ZuppTopBar(
                title = folder.name.ifBlank { "Folder" },
                subtitle = when (apps.size) {
                    0 -> "Empty folder"
                    1 -> "1 app"
                    else -> "${apps.size} apps"
                },
                onBack = onDismiss,
                actions = {
                    IconButton(onClick = { showAppPicker = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add apps to folder",
                            tint = ZuppColors.Accent,
                        )
                    }
                    IconButton(
                        onClick = {
                            renameText = folder.name
                            showRename = true
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Rename folder",
                            tint = ZuppColors.Text,
                        )
                    }
                    IconButton(onClick = { showRemove = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove folder",
                            tint = ZuppColors.Text,
                        )
                    }
                },
            )

            if (apps.isEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                ) {
                    Text(
                        text = "This folder is empty. Add apps to it, or remove the folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZuppColors.Muted,
                        textAlign = TextAlign.Center,
                    )
                    PrimaryButton(
                        text = "Add apps",
                        icon = Icons.Rounded.Add,
                        onClick = { showAppPicker = true },
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "add-apps") {
                        AddAppsTile(onClick = { showAppPicker = true })
                    }
                    itemsIndexed(
                        items = apps,
                        key = { index, app -> "${app.key}#$index" },
                    ) { _, app ->
                        val label = app.label.takeIf { it.isNotBlank() } ?: app.packageName
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sheetTileGestures(
                                    key = "${app.key}#${folder.itemId}",
                                    hapticsEnabled = true,
                                    onTap = { onOpenApp(app) },
                                    onSwipe = { gesture -> onIconSwipe(gesture, app) },
                                    onLongPress = { onLongPressApp(app) },
                                )
                                .padding(horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            WorkspaceIcon(
                                app = app,
                                label = label,
                                themedIcons = themedIcons,
                                badge = badges[app.packageName] ?: 0,
                                showBadge = showBadges,
                                size = 48.dp,
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = ZuppColors.Text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        val folderName = folder.name.ifBlank { "folder" }
        PaneAppPickerSheet(
            apps = allApps,
            existingKeys = folder.apps.map { it.key }.toSet(),
            themedIcons = themedIcons,
            title = "Add apps to $folderName",
            selectedHint = "Tap to add or remove · ${folder.apps.size} in this folder",
            selectedContentDescription = "In this folder",
            onToggle = { app ->
                val inFolder = folder.apps.any { it.key == app.key }
                val next = if (inFolder) {
                    folder.apps.filterNot { it.key == app.key }
                } else {
                    folder.apps + app.ref
                }
                onChangeApps(next)
            },
            onDismiss = { showAppPicker = false },
        )
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Rename folder", color = ZuppColors.Text) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Folder name") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = ZuppColors.Text,
                        unfocusedTextColor = ZuppColors.Text,
                        cursorColor = ZuppColors.Accent,
                        focusedBorderColor = ZuppColors.Accent,
                        unfocusedBorderColor = ZuppColors.StrokeStrong,
                        focusedLabelColor = ZuppColors.Accent,
                        unfocusedLabelColor = ZuppColors.Muted,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = renameText.trim()
                        showRename = false
                        if (name.isNotEmpty()) onRename(name)
                    },
                ) {
                    Text("Rename", color = ZuppColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) {
                    Text("Cancel", color = ZuppColors.Muted)
                }
            },
            containerColor = ZuppColors.Panel,
        )
    }

    if (showRemove) {
        AlertDialog(
            onDismissRequest = { showRemove = false },
            title = { Text("Remove folder?", color = ZuppColors.Text) },
            text = {
                Text(
                    text = "The folder is removed from the home screen. Its apps stay installed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZuppColors.Muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemove = false
                        onRemove()
                    },
                ) {
                    Text("Remove", color = ZuppColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemove = false }) {
                    Text("Cancel", color = ZuppColors.Muted)
                }
            },
            containerColor = ZuppColors.Panel,
        )
    }
}

@Composable
private fun AddAppsTile(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ZuppColors.PanelHi)
                .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = ZuppColors.Accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = "Add apps",
            style = MaterialTheme.typography.labelMedium,
            color = ZuppColors.Accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun Modifier.sheetTileGestures(
    key: Any,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    onLongPress: () -> Unit,
): Modifier {
    val view = LocalView.current
    val tapState = rememberUpdatedState(onTap)
    val swipeState = rememberUpdatedState(onSwipe)
    val longPressState = rememberUpdatedState(onLongPress)
    val hapticsState = rememberUpdatedState(hapticsEnabled)

    return this.pointerInput(key, view) {
        val slop = viewConfiguration.touchSlop
        val swipePx = 24.dp.toPx()
        fun feedback(type: Int) {
            if (!hapticsState.value) return
            try {
                view.performHapticFeedback(type)
            } catch (_: RuntimeException) {
                // Feedback is optional.
            }
        }
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            var finished = false
            var longPressed = false
            var remaining = SheetLongPressMillis
            while (true) {
                val event = if (!finished) {
                    withTimeoutOrNull(remaining) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (event == null) {
                    finished = true
                    longPressed = true
                    feedback(HapticFeedbackConstants.LONG_PRESS)
                    continue
                }
                event.changes.forEach { it.consume() }
                val change = event.changes.firstOrNull { it.id == down.id }
                    ?: event.changes.firstOrNull()
                if (change == null) break
                if (!change.pressed) {
                    if (longPressed) {
                        longPressState.value()
                    } else if (!finished) {
                        val delta = change.position - down.position
                        val elapsed = change.uptimeMillis - down.uptimeMillis
                        val isSwipe = abs(delta.y) >= swipePx && abs(delta.y) > abs(delta.x)
                        if (isSwipe) {
                            feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            swipeState.value(
                                if (delta.y < 0) GestureId.ICON_SWIPE_UP
                                else GestureId.ICON_SWIPE_DOWN
                            )
                        } else if (delta.getDistance() < slop && elapsed < SheetLongPressMillis) {
                            tapState.value()
                        }
                    }
                    break
                }
                if (!finished) {
                    val elapsed = change.uptimeMillis - down.uptimeMillis
                    remaining = (SheetLongPressMillis - elapsed).coerceAtLeast(0L)
                    val delta = change.position - down.position
                    val isSwipe = abs(delta.y) >= swipePx && abs(delta.y) > abs(delta.x)
                    if (isSwipe) {
                        finished = true
                        feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        swipeState.value(
                            if (delta.y < 0) GestureId.ICON_SWIPE_UP
                            else GestureId.ICON_SWIPE_DOWN
                        )
                    }
                }
            }
        }
    }
}
