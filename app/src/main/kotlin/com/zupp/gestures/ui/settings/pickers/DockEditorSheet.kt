package com.zupp.gestures.ui.settings.pickers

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.DockLayout
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.PrimaryButton
import com.zupp.gestures.ui.components.StatusPill
import com.zupp.gestures.ui.home.AppIconImage
import com.zupp.gestures.ui.theme.ZuppColors
import kotlin.math.abs
import kotlin.math.roundToInt

private data class DockEditorDrag(
    val packageName: String,
    val pointer: Offset,
    val hoverSlot: Int,
)

/**
 * Bottom sheet for choosing up to four dock apps. Selected apps appear in a fixed four-slot
 * preview strip that supports drag-to-reorder and one-tap × removal; the list below toggles
 * apps in and out. Only calls [onSave] when the user taps Done.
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
    val uniqueApps = remember(apps) { apps.distinctBy { it.packageName } }
    val appsByPackage = remember(uniqueApps) { uniqueApps.associateBy { it.packageName } }
    val selected = remember {
        mutableStateListOf<String>().apply {
            addAll(
                current
                    .filter { pkg -> pkg.isNotBlank() && appsByPackage.containsKey(pkg) }
                    .distinct()
                    .take(MAX_DOCK_APPS),
            )
        }
    }
    var input by rememberSaveable { mutableStateOf("") }
    var editorDrag by remember { mutableStateOf<DockEditorDrag?>(null) }
    val previewCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val previewBoxCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val density = LocalDensity.current

    fun slotAt(root: Offset): Int {
        val bounds = previewCoords[0]?.boundsInRoot() ?: return 0
        if (bounds.width <= 0f) return 0
        val rel = ((root.x - bounds.left) / bounds.width * MAX_DOCK_APPS)
        return rel.toInt().coerceIn(0, MAX_DOCK_APPS - 1)
    }

    val query = input.trim()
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
                        text = "Drag icons to reorder · × removes",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuppColors.Muted,
                    )
                }
                StatusPill(
                    text = "${selected.size} / $MAX_DOCK_APPS",
                    active = selected.isNotEmpty(),
                )
            }

            // Fixed four-slot preview: drag a selected app between slots to reorder it, or
            // tap its × badge to unpin it.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .onGloballyPositioned { previewBoxCoords[0] = it },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { previewCoords[0] = it },
                    verticalAlignment = Alignment.Top,
                ) {
                    val activeDrag = editorDrag
                    for (slot in 0 until MAX_DOCK_APPS) {
                        val pkg = selected.getOrNull(slot)
                        val app = pkg?.let { appsByPackage[it] }
                        val draggingThis = activeDrag != null &&
                            activeDrag.packageName == app?.packageName
                        val highlighted = activeDrag?.hoverSlot == slot
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            if (app != null) {
                                DockPreviewSlot(
                                    app = app,
                                    dragging = draggingThis,
                                    highlighted = highlighted,
                                    themedIcons = false,
                                    onRemove = {
                                        selected.remove(app.packageName)
                                        editorDrag = null
                                    },
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .dockPreviewDrag(
                                            key = app.packageName,
                                            onDragStart = { root ->
                                                val slotNow = slotAt(root)
                                                editorDrag = DockEditorDrag(
                                                    app.packageName,
                                                    root,
                                                    slotNow,
                                                )
                                            },
                                            onDragMove = { root ->
                                                val cur = editorDrag ?: return@dockPreviewDrag
                                                editorDrag = cur.copy(
                                                    pointer = root,
                                                    hoverSlot = slotAt(root),
                                                )
                                            },
                                            onDragEnd = { root ->
                                                val cur = editorDrag
                                                editorDrag = null
                                                if (cur != null) {
                                                    val from = selected.indexOf(cur.packageName)
                                                    if (from >= 0) {
                                                        val next = DockLayout.move(
                                                            selected.toList(),
                                                            from,
                                                            slotAt(root),
                                                        )
                                                        if (next != selected.toList()) {
                                                            selected.clear()
                                                            selected.addAll(next)
                                                        }
                                                    }
                                                }
                                            },
                                            onDragCancel = { editorDrag = null },
                                        ),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (highlighted) {
                                                ZuppColors.Accent.copy(alpha = 0.14f)
                                            } else {
                                                ZuppColors.PanelHi.copy(alpha = 0.35f)
                                            },
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (highlighted) {
                                                ZuppColors.Accent.copy(alpha = 0.7f)
                                            } else {
                                                ZuppColors.Stroke
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                        ),
                                )
                            }
                        }
                    }
                }
                val drag = editorDrag
                if (drag != null) {
                    val app = appsByPackage[drag.packageName]
                    if (app != null) {
                        val origin = previewBoxCoords[0]?.positionInRoot() ?: Offset.Zero
                        val local = drag.pointer - origin
                        val iconPx = with(density) { 52.dp.toPx() }
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (local.x - iconPx / 2f).roundToInt(),
                                        (local.y - iconPx / 2f).roundToInt(),
                                    )
                                }
                                .size(52.dp)
                                .graphicsLayer {
                                    scaleX = 1.08f
                                    scaleY = 1.08f
                                    shadowElevation = 14f
                                    alpha = 0.95f
                                }
                                .clip(RoundedCornerShape(15.dp)),
                        ) {
                            AppIconImage(
                                app = app,
                                label = app.label.ifBlank { app.packageName },
                                themedIcons = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }

            PickerSearchField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Search apps…",
                description = "Search apps",
                modifier = Modifier.padding(top = 12.dp, bottom = 10.dp),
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
                        modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 400.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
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
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}

@Composable
private fun DockPreviewSlot(
    app: AppInfo,
    dragging: Boolean,
    highlighted: Boolean,
    themedIcons: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .graphicsLayer { alpha = if (dragging) 0.25f else 1f },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (highlighted) ZuppColors.Accent.copy(alpha = 0.14f)
                    else ZuppColors.PanelHi.copy(alpha = 0.35f),
                )
                .border(
                    width = 1.dp,
                    color = if (highlighted) {
                        ZuppColors.Accent.copy(alpha = 0.7f)
                    } else {
                        ZuppColors.Stroke
                    },
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Box(modifier = Modifier.size(44.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(13.dp)),
                    ) {
                        AppIconImage(
                            app = app,
                            label = app.label.ifBlank { app.packageName },
                            themedIcons = themedIcons,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-6).dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF8E8E93))
                            .border(1.5.dp, ZuppColors.InkSoft, CircleShape)
                            .clickable(onClick = onRemove)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Remove ${app.label} from dock"
                                onClick { onRemove(); true }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
                Text(
                    text = app.label.ifBlank { app.packageName },
                    style = MaterialTheme.typography.labelSmall,
                    color = ZuppColors.Text,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Horizontal drag-to-reorder on a preview slot; taps fall through to the × badge. */
@Composable
private fun Modifier.dockPreviewDrag(
    key: Any,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    val view = LocalView.current
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val startState = rememberUpdatedState(onDragStart)
    val moveState = rememberUpdatedState(onDragMove)
    val endState = rememberUpdatedState(onDragEnd)
    val cancelState = rememberUpdatedState(onDragCancel)
    return this
        .onGloballyPositioned { coordsRef[0] = it }
        .pointerInput(key) {
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                var dragging = false
                var ended = false
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val delta = change.position - down.position
                        if (!dragging) {
                            val horizontal = abs(delta.x) > abs(delta.y) * 1.2f
                            if (!change.pressed) break
                            if (abs(delta.x) >= slop && horizontal) {
                                dragging = true
                                change.consume()
                                try {
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                } catch (_: RuntimeException) {
                                }
                                val root = coordsRef[0]?.localToRoot(change.position)
                                    ?: change.position
                                startState.value(root)
                            }
                        } else {
                            change.consume()
                            val root = coordsRef[0]?.localToRoot(change.position)
                                ?: change.position
                            if (change.pressed) {
                                moveState.value(root)
                            } else {
                                ended = true
                                endState.value(root)
                                break
                            }
                        }
                    }
                } finally {
                    if (dragging && !ended) cancelState.value()
                }
            }
        }
}

private const val MAX_DOCK_APPS = 4
