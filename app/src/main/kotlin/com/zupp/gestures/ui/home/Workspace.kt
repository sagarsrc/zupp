package com.zupp.gestures.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.data.HomePage
import com.zupp.gestures.data.WallpaperBackdrop
import com.zupp.gestures.data.WORKSPACE_CELLS
import com.zupp.gestures.data.WORKSPACE_COLS
import com.zupp.gestures.data.WORKSPACE_ROWS
import com.zupp.gestures.ui.theme.ZuppColors
import com.zupp.gestures.widget.WidgetHostRepository
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val LongPressMillis = 400L

private data class DragState(
    val item: HomeItem,
    val pageId: String,
    val sourceIndex: Int,
    val pointer: Offset,
)

private fun randomToken(): String = UUID.randomUUID().toString().take(8)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Workspace(
    pages: List<HomePage>,
    appsByKey: Map<String, AppInfo>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    hapticsEnabled: Boolean,
    pageIndex: Int,
    gridCols: Int,
    gridRows: Int,
    editMode: Boolean,
    onExitEdit: () -> Unit,
    onEnterEdit: () -> Unit,
    onPageIndexChange: (Int) -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onFolderSwipe: () -> Unit,
    onPaneDrag: (Float) -> Unit,
    onPaneDragEnd: (Float, Float) -> Unit,
    onWorkspaceChange: (List<HomePage>) -> Unit,
    onOpenFolder: (HomePage, HomeItem.Folder) -> Unit,
    onRemoveWidget: (HomeItem.Widget) -> Unit,
    wallpaperEnabled: Boolean = false,
    labelShadowStrength: Float = 0.8f,
    logoOnlyHome: Boolean = false,
    modifier: Modifier = Modifier,
    dropRegistry: HomeDropRegistry? = null,
) {
    val dragState = remember { mutableStateOf<DragState?>(null) }
    val cellBounds = remember { mutableStateMapOf<String, Rect>() }
    val removeBounds = remember { mutableStateMapOf<String, Rect>() }
    val areaRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val pagesState = rememberUpdatedState(pages)
    val changeState = rememberUpdatedState(onWorkspaceChange)

    fun applyDrop(state: DragState) {
        val currentPages = pagesState.value
        val page = currentPages.firstOrNull { it.id == state.pageId } ?: return
        val cells = page.cells
        val srcIndex = state.sourceIndex
        if (srcIndex !in cells.indices) return
        val dragged = cells[srcIndex] ?: return
        val pointer = state.pointer
        val overRemove = removeBounds["remove"]?.contains(pointer) == true
        val targetIndex: Int = if (overRemove) {
            -1
        } else {
            (0 until (gridCols * gridRows)).firstOrNull { idx ->
                idx != srcIndex && (cellBounds["${page.id}#$idx"]?.contains(pointer) == true)
            } ?: return
        }

        val newCells = cells.toMutableList()
        when {
            targetIndex == -1 -> newCells[srcIndex] = null
            else -> {
                val target = newCells.getOrNull(targetIndex)
                when {
                    target == null -> {
                        newCells[targetIndex] = dragged
                        newCells[srcIndex] = null
                    }
                    dragged is HomeItem.App && target is HomeItem.App -> {
                        val folder = HomeItem.Folder(
                            itemId = "folder-${randomToken()}",
                            name = "Folder",
                            apps = listOf(target.ref, dragged.ref),
                        )
                        newCells[targetIndex] = folder
                        newCells[srcIndex] = null
                    }
                    dragged is HomeItem.App && target is HomeItem.Folder -> {
                        val already = target.apps.any { it.key == dragged.ref.key }
                        newCells[targetIndex] =
                            if (already) target else target.copy(apps = target.apps + dragged.ref)
                        newCells[srcIndex] = null
                    }
                    dragged is HomeItem.Folder && target is HomeItem.App -> {
                        newCells[targetIndex] = dragged
                        newCells[srcIndex] = target
                    }
                    dragged is HomeItem.Folder && target is HomeItem.Folder -> {
                        newCells[targetIndex] = dragged
                        newCells[srcIndex] = target
                    }
                    else -> {}
                }
            }
        }
        val newPages = currentPages.map { p ->
            if (p.id == page.id) p.copy(cells = newCells.toList()) else p
        }
        if (newPages != currentPages) changeState.value(newPages)
    }

    fun removeItem(page: HomePage, index: Int) {
        val item = page.cells.getOrNull(index) ?: return
        if (item is HomeItem.Widget) {
            onRemoveWidget(item)
            return
        }
        val currentPages = pagesState.value
        val newPages = currentPages.map { p ->
            if (p.id != page.id) p
            else {
                val cells = p.cells.toMutableList()
                if (index in cells.indices) cells[index] = null
                p.copy(cells = cells)
            }
        }
        if (newPages != currentPages) changeState.value(newPages)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (editMode) {
                    Modifier.pointerInput(editMode) {
                        detectTapGestures(onTap = { onExitEdit() })
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onGloballyPositioned { areaRef[0] = it },
        ) {
            run {
                val page = pages.getOrNull(pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0)))
                    ?: pages.firstOrNull()
                    ?: return@run
                val cells = page.cells
                val drag = dragState.value
                val hovered = if (drag != null && drag.pageId == page.id) {
                    (0 until (gridCols * gridRows)).firstOrNull { idx ->
                        idx != drag.sourceIndex && cellBounds["${page.id}#$idx"]?.contains(drag.pointer) == true
                    }
                } else {
                    null
                }
                val occupied = remember(cells, gridCols, gridRows) { page.widgetOccupiedCells(gridCols, gridRows) }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    val gap = 4.dp
                    val cellW = (maxWidth - gap * (gridCols - 1)) / gridCols
                    val cellH = (maxHeight - gap * (gridRows - 1)) / gridRows
                    for (row in 0 until gridRows) {
                        for (col in 0 until gridCols) {
                            val index = row * gridCols + col
                            val anchor = occupied[index]
                            if (anchor != null && anchor != index) continue
                            val item = cells.getOrNull(index)
                            val spanX = (item as? HomeItem.Widget)?.spanXClamped ?: 1
                            val spanY = (item as? HomeItem.Widget)?.spanYClamped ?: 1
                            val w = cellW * spanX + gap * (spanX - 1)
                            val h = cellH * spanY + gap * (spanY - 1)
                            val x = cellW * col + gap * col
                            val y = cellH * row + gap * row
                            val key = "${page.id}#$index"
                            Box(
                                modifier = Modifier
                                    .offset(x, y)
                                    .size(w, h)
                                    .onGloballyPositioned { coords ->
                                        val r = coords.boundsInRoot()
                                        if (cellBounds[key] != r) cellBounds[key] = r
                                        dropRegistry?.update(page.id, index, r)
                                    }
                                    .then(
                                        if (hovered == index) {
                                            Modifier
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(ZuppColors.Accent.copy(alpha = 0.10f))
                                                .border(1.dp, ZuppColors.Accent.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                                        } else {
                                            Modifier
                                        }
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item != null) {
                                    WorkspaceCell(
                                        item = item,
                                        page = page,
                                        index = index,
                                        appsByKey = appsByKey,
                                        badges = badges,
                                        showBadges = showBadges,
                                        themedIcons = themedIcons,
                                        hapticsEnabled = hapticsEnabled,
                                        editMode = editMode,
                                        onRemove = { removeItem(page, index) },
                                        onEnterEdit = onEnterEdit,
                                        onOpenApp = onOpenApp,
                                        onLongPressApp = onLongPressApp,
                                        onIconSwipe = onIconSwipe,
                                        onFolderSwipe = onFolderSwipe,
                                        onPaneDrag = onPaneDrag,
                                        onPaneDragEnd = onPaneDragEnd,
                                        onOpenFolder = onOpenFolder,
                                        onRemoveWidget = onRemoveWidget,
                                        wallpaperEnabled = wallpaperEnabled,
                                        labelShadowStrength = labelShadowStrength,
                                        logoOnlyHome = logoOnlyHome,
                                        onDragStart = { pos ->
                                            dragState.value = DragState(item, page.id, index, pos)
                                        },
                                        onDragMove = { pos ->
                                            val cur = dragState.value
                                            if (cur != null && cur.pageId == page.id && cur.sourceIndex == index) {
                                                dragState.value = cur.copy(pointer = pos)
                                            }
                                        },
                                        onDragEnd = {
                                            val finished = dragState.value
                                            dragState.value = null
                                            if (finished != null) applyDrop(finished)
                                        },
                                        onDragCancel = { dragState.value = null },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val drag = dragState.value
            if (drag != null) {
                val hoveredRemove = removeBounds["remove"]?.contains(drag.pointer) == true
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 6.dp)
                        .onGloballyPositioned { coords ->
                            val r = coords.boundsInRoot()
                            if (removeBounds["remove"] != r) removeBounds["remove"] = r
                        }
                        .clip(RoundedCornerShape(50))
                        .background(if (hoveredRemove) ZuppColors.Danger else ZuppColors.Panel)
                        .border(1.dp, ZuppColors.Danger, RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val fg = if (hoveredRemove) Color(0xFF2A0606) else ZuppColors.Danger
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                    )
                }

                val origin = areaRef[0]?.positionInRoot() ?: Offset.Zero
                val tilePx = with(LocalDensity.current) { 52.dp.toPx() }
                val rel = drag.pointer - origin
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (rel.x - tilePx / 2f).roundToInt(),
                                (rel.y - tilePx / 2f).roundToInt(),
                            )
                        }
                        .graphicsLayer {
                            scaleX = 1.08f
                            scaleY = 1.08f
                            alpha = 0.94f
                            shadowElevation = 16f
                        },
                ) {
                    DragPreview(
                        item = drag.item,
                        appsByKey = appsByKey,
                        themedIcons = themedIcons,
                        wallpaperEnabled = wallpaperEnabled,
                        labelShadowStrength = labelShadowStrength,
                        logoOnlyHome = logoOnlyHome,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspaceCell(
    item: HomeItem,
    page: HomePage,
    index: Int,
    appsByKey: Map<String, AppInfo>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    hapticsEnabled: Boolean,
    editMode: Boolean,
    onRemove: () -> Unit,
    onEnterEdit: () -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onFolderSwipe: () -> Unit,
    onPaneDrag: (Float) -> Unit,
    onPaneDragEnd: (Float, Float) -> Unit,
    onOpenFolder: (HomePage, HomeItem.Folder) -> Unit,
    onRemoveWidget: (HomeItem.Widget) -> Unit,
    wallpaperEnabled: Boolean = false,
    labelShadowStrength: Float = 0.8f,
    logoOnlyHome: Boolean = false,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val key = "${page.id}#$index#${item.itemId}"
    val pressed = remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed.value) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 800f),
        label = "tilePress",
    )
    val jiggle = rememberJiggleRotation(active = editMode, phase = index)
    when (item) {
        is HomeItem.App -> {
            val app = appsByKey[item.ref.key]
            val label = app?.label?.takeIf { it.isNotBlank() } ?: item.ref.packageName
            val badge = app?.let { badges[it.packageName] ?: 0 } ?: 0
            Box(contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                            rotationZ = jiggle.value
                        }
                        .workspaceTileGestures(
                            key = key,
                            isFolder = false,
                            hapticsEnabled = hapticsEnabled,
                            onTap = { if (!editMode && app != null) onOpenApp(app) },
                            onSwipe = { gesture -> if (!editMode && app != null) onIconSwipe(gesture, app) },
                            onLongPress = { if (!editMode && app != null) onLongPressApp(app) },
                            onPaneDrag = { if (!editMode) onPaneDrag(it) },
                            onPaneDragEnd = { d, v -> if (!editMode) onPaneDragEnd(d, v) },
                            onPressChanged = { pressed.value = it },
                            onDragStart = onDragStart,
                            onDragMove = onDragMove,
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel,
                        )
                        .padding(horizontal = 2.dp)
                        .then(
                            if (logoOnlyHome) {
                                Modifier.semantics { contentDescription = label }
                            } else {
                                Modifier
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WorkspaceIcon(
                        app = app,
                        label = label,
                        themedIcons = themedIcons,
                        badge = badge,
                        showBadge = showBadges,
                    )
                    if (!logoOnlyHome) {
                        Text(
                            text = label,
                            style = labelStyleWithShadow(
                                MaterialTheme.typography.labelMedium,
                                wallpaperEnabled,
                                labelShadowStrength,
                            ),
                            color = ZuppColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (editMode) {
                    RemoveBadge(
                        onClick = onRemove,
                        modifier = Modifier.align(Alignment.TopStart).offset(x = 2.dp, y = (-4).dp),
                    )
                }
            }
        }
        is HomeItem.Folder -> {
            val label = item.name.ifBlank { "Folder" }
            Box(contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = pressScale
                            scaleY = pressScale
                            rotationZ = jiggle.value
                        }
                        .workspaceTileGestures(
                            key = key,
                            isFolder = true,
                            hapticsEnabled = hapticsEnabled,
                            onTap = { if (!editMode) onOpenFolder(page, item) },
                            onSwipe = { if (!editMode) onFolderSwipe() },
                            onLongPress = { if (!editMode) onEnterEdit() },
                            onPaneDrag = { if (!editMode) onPaneDrag(it) },
                            onPaneDragEnd = { d, v -> if (!editMode) onPaneDragEnd(d, v) },
                            onPressChanged = { pressed.value = it },
                            onDragStart = onDragStart,
                            onDragMove = onDragMove,
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel,
                        )
                        .padding(horizontal = 2.dp)
                        .then(
                            if (logoOnlyHome) {
                                Modifier.semantics { contentDescription = label }
                            } else {
                                Modifier
                            },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FolderPreview(folder = item, appsByKey = appsByKey, themedIcons = themedIcons)
                    if (!logoOnlyHome) {
                        Text(
                            text = label,
                            style = labelStyleWithShadow(
                                MaterialTheme.typography.labelMedium,
                                wallpaperEnabled,
                                labelShadowStrength,
                            ),
                            color = ZuppColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (editMode) {
                    RemoveBadge(
                        onClick = onRemove,
                        modifier = Modifier.align(Alignment.TopStart).offset(x = 2.dp, y = (-4).dp),
                    )
                }
            }
        }
        is HomeItem.Widget -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                WidgetCell(
                    item = item,
                    editMode = editMode,
                    onRemove = { onRemoveWidget(item) },
                    onEnterEdit = onEnterEdit,
                )
                if (editMode) {
                    RemoveBadge(
                        onClick = { onRemoveWidget(item) },
                        modifier = Modifier.align(Alignment.TopStart).offset(x = 6.dp, y = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetCell(
    item: HomeItem.Widget,
    editMode: Boolean,
    onRemove: () -> Unit,
    onEnterEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val host = remember(context) { WidgetHostRepository.get(context) }
    val density = LocalDensity.current
    var confirmRemove by remember { mutableStateOf(false) }
    var lastWidth by remember(item.appWidgetId) { mutableStateOf(0) }
    var lastHeight by remember(item.appWidgetId) { mutableStateOf(0) }
    val info = remember(item.appWidgetId) { host.providerInfo(item.appWidgetId) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(20.dp))
            .background(ZuppColors.Panel)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(20.dp))
            .onGloballyPositioned { coords ->
                val w = with(density) { coords.size.width.toDp().value.roundToInt() }
                val h = with(density) { coords.size.height.toDp().value.roundToInt() }
                if (w > 0 && h > 0 && (w != lastWidth || h != lastHeight)) {
                    lastWidth = w
                    lastHeight = h
                    host.updateSize(item.appWidgetId, w, h)
                }
            }
            .pointerInput(item.itemId) {
                val holdMs = 700L
                awaitPointerEventScope {
                    var downTime = 0L
                    var start = Offset.Zero
                    var fired = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull() ?: continue
                        if (change.pressed && downTime == 0L) {
                            downTime = change.uptimeMillis
                            start = change.position
                            fired = false
                        } else if (change.pressed && !fired) {
                            if (change.uptimeMillis - downTime >= holdMs &&
                                (change.position - start).getDistance() < 24.dp.toPx() &&
                                !editMode
                            ) {
                                fired = true
                                onEnterEdit()
                            }
                        } else if (!change.pressed) {
                            downTime = 0L
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (info == null) {
            Text(
                text = "Widget unavailable · hold to remove",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(12.dp),
            )
        } else {
            AndroidView(
                factory = { host.createView(item.appWidgetId, info) },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            containerColor = ZuppColors.Panel,
            titleContentColor = ZuppColors.Text,
            textContentColor = ZuppColors.Muted,
            title = { Text("Remove widget?") },
            text = { Text("Removes this widget from the pane.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    onRemove()
                }) { Text("Remove", color = ZuppColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text("Cancel", color = ZuppColors.Muted) }
            },
        )
    }
}

private val WorkspaceRemoveGray = Color(0xFF8E8E93)

@Composable
private fun RemoveBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(WorkspaceRemoveGray)
            .border(1.5.dp, ZuppColors.Ink, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Remove from home",
            tint = Color.White,
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun rememberJiggleRotation(active: Boolean, phase: Int, amplitude: Float = 1.8f): State<Float> {
    val still = remember { mutableFloatStateOf(0f) }
    if (!active) return still
    val transition = rememberInfiniteTransition(label = "jiggle")
    return transition.animateFloat(
        initialValue = -amplitude,
        targetValue = amplitude,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 140,
                delayMillis = (phase % 4) * 35,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "jiggleAngle",
    )
}

@Composable
private fun DragPreview(
    item: HomeItem,
    appsByKey: Map<String, AppInfo>,
    themedIcons: Boolean,
    wallpaperEnabled: Boolean = false,
    labelShadowStrength: Float = 0.8f,
    logoOnlyHome: Boolean = false,
) {
    when (item) {
        is HomeItem.App -> {
            val app = appsByKey[item.ref.key]
            val label = app?.label?.takeIf { it.isNotBlank() } ?: item.ref.packageName
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WorkspaceIcon(
                    app = app,
                    label = label,
                    themedIcons = themedIcons,
                    size = 58.dp,
                )
                if (!logoOnlyHome) {
                    Text(
                        text = label,
                        style = labelStyleWithShadow(
                            MaterialTheme.typography.labelMedium,
                            wallpaperEnabled,
                            labelShadowStrength,
                        ),
                        color = ZuppColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(72.dp),
                    )
                }
            }
        }
        is HomeItem.Folder -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FolderPreview(
                    folder = item,
                    appsByKey = appsByKey,
                    themedIcons = themedIcons,
                    size = 58.dp,
                )
                if (!logoOnlyHome) {
                    Text(
                        text = item.name.ifBlank { "Folder" },
                        style = labelStyleWithShadow(
                            MaterialTheme.typography.labelMedium,
                            wallpaperEnabled,
                            labelShadowStrength,
                        ),
                        color = ZuppColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(72.dp),
                    )
                }
            }
        }
        is HomeItem.Widget -> {
            Text(
                text = "Widget",
                style = labelStyleWithShadow(
                    MaterialTheme.typography.labelMedium,
                    wallpaperEnabled,
                    labelShadowStrength,
                ),
                color = ZuppColors.Text,
            )
        }
    }
}

/** Subtle drop shadow on app/folder labels so they read over a bright wallpaper. */
@Composable
private fun labelStyleWithShadow(
    base: TextStyle,
    wallpaperEnabled: Boolean,
    strength: Float,
): TextStyle = if (wallpaperEnabled && ZuppColors.darkSurfaces) {
    base.copy(
        shadow = Shadow(
            color = Color.Black.copy(alpha = WallpaperBackdrop.shadowAlpha(strength)),
            offset = Offset(0f, 2f),
            blurRadius = 10f,
        ),
    )
} else {
    base
}

@Composable
internal fun WorkspaceIcon(
    app: AppInfo?,
    label: String,
    themedIcons: Boolean,
    badge: Int = 0,
    showBadge: Boolean = false,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    tintColor: Color = ZuppColors.Text,
    fallbackBackground: Color = ZuppColors.PanelHi,
    fallbackTextColor: Color = ZuppColors.Text,
    badgeColor: Color = ZuppColors.Accent,
    badgeBorderColor: Color = ZuppColors.Ink,
) {
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val mono = app?.iconMonochrome
            val icon = app?.icon
            when {
                app == null -> LetterFallback(label, fallbackBackground, fallbackTextColor)
                themedIcons && mono != null -> Image(
                    bitmap = mono,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.tint(tintColor),
                    modifier = Modifier.fillMaxSize(),
                )
                icon != null -> Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                else -> LetterFallback(label, fallbackBackground, fallbackTextColor)
            }
        }
        if (showBadge && badge > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
                    .border(1.5.dp, badgeBorderColor, CircleShape),
            )
        }
    }
}

@Composable
private fun LetterFallback(
    label: String,
    background: Color = ZuppColors.PanelHi,
    textColor: Color = ZuppColors.Text,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = firstLetter(label),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
        )
    }
}

private fun firstLetter(label: String): String {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return "?"
    return trimmed.substring(0, Character.charCount(trimmed.codePointAt(0))).uppercase()
}

@Composable
internal fun FolderPreview(
    folder: HomeItem.Folder,
    appsByKey: Map<String, AppInfo>,
    themedIcons: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(18.dp))
            .background(ZuppColors.PanelHi.copy(alpha = 0.72f))
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(18.dp))
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        val apps = folder.apps.mapNotNull { appsByKey[it.key] }.take(9)
        if (apps.isEmpty()) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = ZuppColors.Muted,
                modifier = Modifier.size(size * 0.48f),
            )
        } else {
            // Showcase the actual count: 1 app gets one big icon, 2 apps get two halves,
            // 3–4 fill a 2×2, 5–6 a 2×3, and only 7–9 fall back to a compact 3×3 grid.
            val cols = when (apps.size) {
                1 -> 1
                2, 3, 4, 5, 6 -> 2
                else -> 3
            }
            val inner = size - 12.dp
            val gap = if (cols <= 2) (size * 0.045f) else (size * 0.03f)
            var mini = (inner - gap * (cols - 1).toFloat()) / cols.toFloat()
            if (apps.size == 1) mini *= 0.88f
            val corner = (mini * 0.28f).coerceAtLeast(2.5.dp)
            Column(
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                apps.chunked(cols).forEach { rowApps ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rowApps.forEach { app ->
                            FolderPreviewIcon(
                                app = app,
                                themedIcons = themedIcons,
                                size = mini,
                                corner = corner,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderPreviewIcon(
    app: AppInfo,
    themedIcons: Boolean,
    size: Dp,
    corner: Dp,
) {
    val fallbackFontSize = (size.value * 0.4f).coerceIn(7f, 16f).sp
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        MiniAppIcon(app = app, themedIcons = themedIcons, fallbackFontSize = fallbackFontSize)
    }
}

@Composable
private fun MiniAppIcon(
    app: AppInfo,
    themedIcons: Boolean,
    fallbackFontSize: androidx.compose.ui.unit.TextUnit = 8.sp,
) {
    val mono = app.iconMonochrome
    val icon = app.icon
    when {
        themedIcons && mono != null -> Image(
            bitmap = mono,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.tint(ZuppColors.Text),
            modifier = Modifier.fillMaxSize(),
        )
        icon != null -> Image(
            bitmap = icon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        else -> Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ZuppColors.Panel),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = firstLetter(app.label),
                fontSize = fallbackFontSize,
                fontWeight = FontWeight.SemiBold,
                color = ZuppColors.Text,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Modifier.workspaceTileGestures(
    key: Any,
    isFolder: Boolean,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    onLongPress: () -> Unit,
    onPaneDrag: (Float) -> Unit,
    onPaneDragEnd: (Float, Float) -> Unit,
    onPressChanged: (Boolean) -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
): Modifier {
    val view = LocalView.current
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val tapState = rememberUpdatedState(onTap)
    val swipeState = rememberUpdatedState(onSwipe)
    val folderSwipeState = rememberUpdatedState(onSwipe)
    val longPressState = rememberUpdatedState(onLongPress)
    val dragStartState = rememberUpdatedState(onDragStart)
    val dragMoveState = rememberUpdatedState(onDragMove)
    val dragEndState = rememberUpdatedState(onDragEnd)
    val dragCancelState = rememberUpdatedState(onDragCancel)
    val hapticsState = rememberUpdatedState(hapticsEnabled)
    val paneDragState = rememberUpdatedState(onPaneDrag)
    val paneDragEndState = rememberUpdatedState(onPaneDragEnd)
    val pressState = rememberUpdatedState(onPressChanged)

    return this
        .onGloballyPositioned { coordsRef[0] = it }
        .pointerInput(key, isFolder, view) {
            val slop = viewConfiguration.touchSlop
            val swipePx = 24.dp.toPx()
            val folderSwipePx = 16.dp.toPx()
            fun isSwipeDelta(delta: Offset): Boolean = if (isFolder) {
                abs(delta.y) >= folderSwipePx && abs(delta.y) > abs(delta.x)
            } else {
                abs(delta.y) >= swipePx && abs(delta.y) > abs(delta.x)
            }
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
                pressState.value(true)
                var longPressed = false
                var swiped = false
                var finished = false
                var dragActive = false
                var paneDragging = false
                var paneAnchorX = 0f
                var paneEnded = false
                var paneLastRel = 0f
                var remaining = LongPressMillis
                try {
                    while (true) {
                        val event = if (!finished) {
                            withTimeoutOrNull(remaining) { awaitPointerEvent() }
                        } else {
                            awaitPointerEvent()
                        }
                        if (event == null) {
                            longPressed = true
                            finished = true
                            feedback(HapticFeedbackConstants.LONG_PRESS)
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id }
                            ?: event.changes.firstOrNull()
                        if (change == null) break
                        // Another layer (home gesture layer) claimed this gesture (e.g. two-finger).
                        if (change.isConsumed) break
                        event.changes.forEach { it.consume() }
                        val delta = change.position - down.position
                        val distance = delta.getDistance()
                        // Root coordinates for pane drags: the tile is inside the translated strip,
                        // so local positions would feed back into the strip offset (flicker).
                        val rootX = coordsRef[0]?.localToRoot(change.position)?.x ?: change.position.x
                        when {
                            paneDragging -> {
                                val rel = rootX - paneAnchorX
                                paneLastRel = rel
                                if (change.pressed) {
                                    paneDragState.value(rel)
                                } else {
                                    paneEnded = true
                                    paneDragEndState.value(rel, 0f)
                                    break
                                }
                            }
                            longPressed -> {
                                val rootPos = coordsRef[0]?.localToRoot(change.position)
                                    ?: change.position
                                if (!dragActive && distance >= slop) {
                                    dragActive = true
                                    dragStartState.value(rootPos)
                                }
                                if (dragActive && change.pressed) dragMoveState.value(rootPos)
                                if (!change.pressed) {
                                    if (dragActive) {
                                        dragActive = false
                                        dragEndState.value()
                                    } else {
                                        longPressState.value()
                                    }
                                    break
                                }
                            }
                            swiped -> {
                                if (!change.pressed) break
                            }
                            else -> {
                                val elapsed = change.uptimeMillis - down.uptimeMillis
                                remaining = (LongPressMillis - elapsed).coerceAtLeast(0L)
                                val horizontalPaneDrag = abs(delta.x) >= slop &&
                                    abs(delta.x) > abs(delta.y) * 1.2f
                                if (horizontalPaneDrag) {
                                    paneDragging = true
                                    paneAnchorX = rootX // root-anchored: relative movement starts at zero
                                    swiped = true
                                    finished = true
                                    if (!change.pressed) {
                                        paneEnded = true
                                        paneDragEndState.value(0f, 0f)
                                        break
                                    }
                                } else if (isSwipeDelta(delta)) {
                                    swiped = true
                                    finished = true
                                    feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    if (isFolder) {
                                        folderSwipeState.value(GestureId.FOLDER_SWIPE)
                                    } else {
                                        swipeState.value(
                                            if (delta.y < 0) GestureId.ICON_SWIPE_UP
                                            else GestureId.ICON_SWIPE_DOWN
                                        )
                                    }
                                    if (!change.pressed) break
                                } else if (!change.pressed) {
                                    if (distance < slop && elapsed < LongPressMillis) {
                                        tapState.value()
                                    }
                                    break
                                }
                            }
                        }
                    }
                } finally {
                    pressState.value(false)
                    if (paneDragging && !paneEnded) {
                        paneDragEndState.value(paneLastRel, 0f)
                    }
                    if (dragActive) dragCancelState.value()
                }
            }
        }
}
