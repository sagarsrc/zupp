package com.zupp.gestures.ui.home

import android.appwidget.AppWidgetProviderInfo
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.systemGestureExclusion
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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.StrokeCap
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
import com.zupp.gestures.widget.WidgetSizing
import com.zupp.gestures.widget.WidgetSpanLimits
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val LongPressMillis = 400L

data class WorkspaceDrag(
    val item: HomeItem,
    val pageId: String,
    val sourceIndex: Int,
    val pointer: Offset,
    val grabCellX: Int = 0,
    val grabCellY: Int = 0,
)

private enum class ResizeHandle(
    val affectsLeft: Boolean,
    val affectsRight: Boolean,
    val affectsTop: Boolean,
    val affectsBottom: Boolean,
) {
    TOP_START(true, false, true, false),
    TOP_END(false, true, true, false),
    BOTTOM_START(true, false, false, true),
    BOTTOM_END(false, true, false, true),
    LEFT(true, false, false, false),
    RIGHT(false, true, false, false),
    TOP(false, false, true, false),
    BOTTOM(false, false, false, true),
}

private data class WidgetResizeSession(
    val pageId: String,
    val itemId: String,
    val appWidgetId: Int,
    val startCol: Int,
    val startRow: Int,
    val startSpanX: Int,
    val startSpanY: Int,
    val col: Int,
    val row: Int,
    val spanX: Int,
    val spanY: Int,
    val limits: WidgetSpanLimits,
    val handle: ResizeHandle,
    val stepX: Float,
    val stepY: Float,
)

internal fun randomToken(): String = UUID.randomUUID().toString().take(8)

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
    dragState: MutableState<WorkspaceDrag?>,
    onDropDrag: () -> Unit,
    wallpaperEnabled: Boolean = false,
    labelShadowStrength: Float = 0.8f,
    logoOnlyHome: Boolean = false,
    modifier: Modifier = Modifier,
    dropRegistry: HomeDropRegistry? = null,
) {
    val resizeState = remember { mutableStateOf<WidgetResizeSession?>(null) }
    val cellBounds = remember { mutableStateMapOf<String, Rect>() }
    val pagesState = rememberUpdatedState(pages)
    val changeState = rememberUpdatedState(onWorkspaceChange)
    val dropDrag = rememberUpdatedState(onDropDrag)
    val context = LocalContext.current
    val widgetHost = remember(context) { WidgetHostRepository.get(context.applicationContext) }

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
                .fillMaxWidth(),
        ) {
            run {
                val resize = resizeState.value
                val effectivePages = remember(pages, resize, gridCols, gridRows) {
                    if (resize == null) pages
                    else pages.map { p ->
                        if (p.id != resize.pageId) p
                        else p.resizeWidget(
                            itemId = resize.itemId,
                            anchorIndex = resize.row * gridCols + resize.col,
                            spanX = resize.spanX,
                            spanY = resize.spanY,
                            cols = gridCols,
                            rows = gridRows,
                        ) ?: p
                    }
                }
                val page = effectivePages
                    .getOrNull(pageIndex.coerceIn(0, (effectivePages.size - 1).coerceAtLeast(0)))
                    ?: effectivePages.firstOrNull()
                    ?: return@run
                val cells = page.cells
                val occupied = remember(cells, gridCols, gridRows) { page.widgetOccupiedCells(gridCols, gridRows) }
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    val gap = 4.dp
                    val cellW = (maxWidth - gap * (gridCols - 1)) / gridCols
                    val cellH = (maxHeight - gap * (gridRows - 1)) / gridRows
                    val density = LocalDensity.current
                    val cellWpx = with(density) { cellW.toPx() }
                    val cellHpx = with(density) { cellH.toPx() }
                    val gapPx = with(density) { gap.toPx() }
                    val stepXpx = cellWpx + gapPx
                    val stepYpx = cellHpx + gapPx
                    LaunchedEffect(cellWpx, cellHpx, gapPx) {
                        widgetHost.updateCellMetrics(cellWpx, cellHpx, gapPx)
                    }

                    fun startResize(
                        handle: ResizeHandle,
                        item: HomeItem.Widget,
                        index: Int,
                        spanX: Int,
                        spanY: Int,
                        limits: WidgetSpanLimits,
                    ) {
                        val startCol = index % gridCols
                        val startRow = index / gridCols
                        resizeState.value = WidgetResizeSession(
                            pageId = page.id,
                            itemId = item.itemId,
                            appWidgetId = item.appWidgetId,
                            startCol = startCol,
                            startRow = startRow,
                            startSpanX = spanX,
                            startSpanY = spanY,
                            col = startCol,
                            row = startRow,
                            spanX = spanX,
                            spanY = spanY,
                            limits = limits,
                            handle = handle,
                            stepX = stepXpx.coerceAtLeast(1f),
                            stepY = stepYpx.coerceAtLeast(1f),
                        )
                    }

                    fun dragResize(delta: Offset) {
                        val s = resizeState.value ?: return
                        val originalPage = pagesState.value.firstOrNull { it.id == s.pageId } ?: return
                        val dxCells = (delta.x / s.stepX).roundToInt()
                        val dyCells = (delta.y / s.stepY).roundToInt()
                        val (newCol, newSpanX) = if (
                            s.limits.resizeHorizontal &&
                            (s.handle.affectsLeft || s.handle.affectsRight)
                        ) {
                            WidgetSizing.resizeAxis(
                                startStart = s.startCol,
                                startSpan = s.startSpanX,
                                deltaCells = dxCells,
                                minSpan = s.limits.minSpanX,
                                maxSpan = s.limits.maxSpanX,
                                gridCells = gridCols,
                                affectsStart = s.handle.affectsLeft,
                            )
                        } else {
                            s.startCol to s.startSpanX
                        }
                        val (newRow, newSpanY) = if (
                            s.limits.resizeVertical &&
                            (s.handle.affectsTop || s.handle.affectsBottom)
                        ) {
                            WidgetSizing.resizeAxis(
                                startStart = s.startRow,
                                startSpan = s.startSpanY,
                                deltaCells = dyCells,
                                minSpan = s.limits.minSpanY,
                                maxSpan = s.limits.maxSpanY,
                                gridCells = gridRows,
                                affectsStart = s.handle.affectsTop,
                            )
                        } else {
                            s.startRow to s.startSpanY
                        }
                        val anchor = newRow * gridCols + newCol
                        if (!originalPage.areaFreeForWidget(
                                anchor,
                                newSpanX,
                                newSpanY,
                                gridCols,
                                gridRows,
                                ignoreItemId = s.itemId,
                            )
                        ) {
                            return
                        }
                        if (newCol != s.col || newRow != s.row || newSpanX != s.spanX || newSpanY != s.spanY) {
                            resizeState.value = s.copy(
                                col = newCol,
                                row = newRow,
                                spanX = newSpanX,
                                spanY = newSpanY,
                            )
                        }
                    }

                    fun endResize() {
                        val s = resizeState.value ?: return
                        resizeState.value = null
                        if (s.col == s.startCol && s.row == s.startRow &&
                            s.spanX == s.startSpanX && s.spanY == s.startSpanY
                        ) {
                            return
                        }
                        val currentPages = pagesState.value
                        val anchor = s.row * gridCols + s.col
                        val newPages = currentPages.map { p ->
                            if (p.id != s.pageId) p
                            else p.resizeWidget(s.itemId, anchor, s.spanX, s.spanY, gridCols, gridRows) ?: p
                        }
                        if (newPages != currentPages) changeState.value(newPages)
                    }

                    // Non-widget cells (apps, folders, empty drop targets).
                    for (row in 0 until gridRows) {
                        for (col in 0 until gridCols) {
                            val index = row * gridCols + col
                            if (occupied.containsKey(index)) continue
                            val item = cells.getOrNull(index)
                            if (item is HomeItem.Widget) continue
                            val x = cellW * col + gap * col
                            val y = cellH * row + gap * row
                            val boundsKey = "${page.id}#$index"
                            Box(
                                modifier = Modifier
                                    .offset(x, y)
                                    .size(cellW, cellH)
                                    .onGloballyPositioned { coords ->
                                        val r = coords.boundsInRoot()
                                        if (cellBounds[boundsKey] != r) cellBounds[boundsKey] = r
                                        dropRegistry?.update(page.id, index, r)
                                    },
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
                                        wallpaperEnabled = wallpaperEnabled,
                                        labelShadowStrength = labelShadowStrength,
                                        logoOnlyHome = logoOnlyHome,
                                        onDragStart = { pos ->
                                            dragState.value = WorkspaceDrag(item, page.id, index, pos)
                                        },
                                        onDragMove = { pos ->
                                            val cur = dragState.value
                                            if (cur != null && cur.pageId == page.id && cur.sourceIndex == index) {
                                                dragState.value = cur.copy(pointer = pos)
                                            }
                                        },
                                        onDragEnd = { dropDrag.value() },
                                        onDragCancel = { dragState.value = null },
                                    )
                                }
                            }
                        }
                    }

                    // Widgets live in a keyed layer so resizing from any edge keeps the same
                    // AppWidgetHostView alive (no re-inflate / layout flicker).
                    for (index in cells.indices) {
                        val item = cells.getOrNull(index) as? HomeItem.Widget ?: continue
                        val col = index % gridCols
                        val row = index / gridCols
                        val spanX = item.spanXClamped.coerceIn(1, gridCols - col)
                        val spanY = item.spanYClamped.coerceIn(1, gridRows - row)
                        val w = cellW * spanX + gap * (spanX - 1)
                        val h = cellH * spanY + gap * (spanY - 1)
                        val x = cellW * col + gap * col
                        val y = cellH * row + gap * row
                        val boundsKey = "${page.id}#$index"
                        key(page.id, item.itemId) {
                            val info = remember(item.appWidgetId) { widgetHost.providerInfo(item.appWidgetId) }
                            val limits = remember(info, cellWpx, cellHpx, gapPx, gridCols, gridRows) {
                                if (info == null) {
                                    WidgetSpanLimits(
                                        defaultSpanX = spanX,
                                        defaultSpanY = spanY,
                                        minSpanX = spanX,
                                        minSpanY = spanY,
                                        maxSpanX = spanX,
                                        maxSpanY = spanY,
                                        resizeHorizontal = false,
                                        resizeVertical = false,
                                    )
                                } else {
                                    WidgetSizing.limits(info, gridCols, gridRows, cellWpx, cellHpx, gapPx)
                                }
                            }
                            val resizingThis = resizeState.value?.itemId == item.itemId
                            Box(
                                modifier = Modifier
                                    .offset(x, y)
                                    .size(w, h)
                                    .onGloballyPositioned { coords ->
                                        val r = coords.boundsInRoot()
                                        if (cellBounds[boundsKey] != r) cellBounds[boundsKey] = r
                                        dropRegistry?.update(page.id, index, r)
                                    },
                            ) {
                                WidgetCell(
                                    item = item,
                                    info = info,
                                    limits = limits,
                                    editMode = editMode,
                                    isResizing = resizingThis,
                                    onRemove = { onRemoveWidget(item) },
                                    onEnterEdit = onEnterEdit,
                                    onDragStart = { pos ->
                                        val rect = cellBounds["${page.id}#$index"]
                                        val grabX = if (rect != null) {
                                            (((pos.x - rect.left) / stepXpx).toInt())
                                                .coerceIn(0, (spanX - 1).coerceAtLeast(0))
                                        } else 0
                                        val grabY = if (rect != null) {
                                            (((pos.y - rect.top) / stepYpx).toInt())
                                                .coerceIn(0, (spanY - 1).coerceAtLeast(0))
                                        } else 0
                                        dragState.value = WorkspaceDrag(
                                            item = item,
                                            pageId = page.id,
                                            sourceIndex = index,
                                            pointer = pos,
                                            grabCellX = grabX,
                                            grabCellY = grabY,
                                        )
                                    },
                                    onDragMove = { pos ->
                                        val cur = dragState.value
                                        if (cur != null && cur.pageId == page.id && cur.sourceIndex == index) {
                                            dragState.value = cur.copy(pointer = pos)
                                        }
                                    },
                                    onDragEnd = { dropDrag.value() },
                                    onDragCancel = { dragState.value = null },
                                    onResizeStart = { handle ->
                                        startResize(handle, item, index, spanX, spanY, limits)
                                    },
                                    onResizeDrag = { delta -> dragResize(delta) },
                                    onResizeEnd = { endResize() },
                                    onResizeCancel = { resizeState.value = null },
                                )
                            }
                        }
                    }
                }
            }

        }
    }
}

@Composable
internal fun WorkspaceDragOverlay(
    dragState: State<WorkspaceDrag?>,
    removeBounds: MutableMap<String, Rect>,
    originProvider: () -> Offset,
    stripWidthPx: Float,
    stripHeightPx: Float,
    gridCols: Int,
    gridRows: Int,
    targetAllowed: (WorkspaceDrag, Int, Int, Int) -> Boolean,
    appsByKey: Map<String, AppInfo>,
    themedIcons: Boolean,
    wallpaperEnabled: Boolean,
    labelShadowStrength: Float,
    logoOnlyHome: Boolean,
    modifier: Modifier = Modifier,
) {
    val drag = dragState.value
    val density = LocalDensity.current
    val gapPx = with(density) { 4.dp.toPx() }
    val origin = originProvider()
    val tilePx = with(density) { 52.dp.toPx() }
    Box(modifier = modifier.fillMaxSize()) {
        if (drag != null) {
            val gridLeft = with(density) { 16.dp.toPx() }
            val gridTop = with(density) { 68.dp.toPx() }
            val gridW = (stripWidthPx - with(density) { 32.dp.toPx() }).coerceAtLeast(1f)
            val gridH = (stripHeightPx - with(density) { 74.dp.toPx() }).coerceAtLeast(1f)
            val local = drag.pointer - origin
            val overRemove = removeBounds["remove"]?.contains(drag.pointer) == true
            val cellW = (gridW - gapPx * (gridCols - 1)) / gridCols
            val cellH = (gridH - gapPx * (gridRows - 1)) / gridRows
            val stepX = cellW + gapPx
            val stepY = cellH + gapPx
            var highlight: Rect? = null
            if (!overRemove && local.x in 0f..gridW && local.y in 0f..gridH) {
                val pointerCol = (local.x / stepX).toInt().coerceIn(0, gridCols - 1)
                val pointerRow = (local.y / stepY).toInt().coerceIn(0, gridRows - 1)
                val item = drag.item
                if (item is HomeItem.Widget) {
                    val spanX = item.spanXClamped.coerceIn(1, gridCols)
                    val spanY = item.spanYClamped.coerceIn(1, gridRows)
                    val col = (pointerCol - drag.grabCellX).coerceIn(0, gridCols - spanX)
                    val row = (pointerRow - drag.grabCellY).coerceIn(0, gridRows - spanY)
                    val anchor = row * gridCols + col
                    if (targetAllowed(drag, anchor, spanX, spanY)) {
                        val x = gridLeft + col * stepX
                        val y = gridTop + row * stepY
                        val w = cellW * spanX + gapPx * (spanX - 1)
                        val h = cellH * spanY + gapPx * (spanY - 1)
                        highlight = Rect(x, y, x + w, y + h)
                    }
                } else {
                    val anchor = pointerRow * gridCols + pointerCol
                    if (targetAllowed(drag, anchor, 1, 1)) {
                        val x = gridLeft + pointerCol * stepX
                        val y = gridTop + pointerRow * stepY
                        highlight = Rect(x, y, x + cellW, y + cellH)
                    }
                }
            }
            highlight?.let { hr ->
                Box(
                    modifier = Modifier
                        .offset(with(density) { hr.left.toDp() }, with(density) { hr.top.toDp() })
                        .size(with(density) { hr.width.toDp() }, with(density) { hr.height.toDp() })
                        .clip(RoundedCornerShape(22.dp))
                        .background(ZuppColors.Accent.copy(alpha = 0.12f))
                        .border(1.5.dp, ZuppColors.Accent.copy(alpha = 0.65f), RoundedCornerShape(22.dp)),
                )
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .onGloballyPositioned { coords ->
                        val r = coords.boundsInRoot()
                        if (removeBounds["remove"] != r) removeBounds["remove"] = r
                    }
                    .clip(RoundedCornerShape(50))
                    .background(if (overRemove) ZuppColors.Danger else ZuppColors.Panel)
                    .border(1.dp, ZuppColors.Danger, RoundedCornerShape(50))
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val fg = if (overRemove) Color(0xFF2A0606) else ZuppColors.Danger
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
        is HomeItem.Widget -> Unit
    }
}

@Composable
private fun WidgetCell(
    item: HomeItem.Widget,
    info: AppWidgetProviderInfo?,
    limits: WidgetSpanLimits,
    editMode: Boolean,
    isResizing: Boolean,
    onRemove: () -> Unit,
    onEnterEdit: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onResizeStart: (ResizeHandle) -> Unit,
    onResizeDrag: (Offset) -> Unit,
    onResizeEnd: () -> Unit,
    onResizeCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val host = remember(context) { WidgetHostRepository.get(context.applicationContext) }
    val density = LocalDensity.current
    val overlayCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val shape = RoundedCornerShape(24.dp)
    val dragStartState = rememberUpdatedState(onDragStart)
    val dragMoveState = rememberUpdatedState(onDragMove)
    val dragEndState = rememberUpdatedState(onDragEnd)
    val dragCancelState = rememberUpdatedState(onDragCancel)
    val enterEditState = rememberUpdatedState(onEnterEdit)

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .then(
                    if (editMode) {
                        Modifier
                            .background(ZuppColors.Panel.copy(alpha = 0.28f))
                            .border(
                                width = if (isResizing) 2.dp else 1.dp,
                                color = if (isResizing) ZuppColors.Accent else ZuppColors.StrokeStrong,
                                shape = shape,
                            )
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (!editMode) {
                        Modifier.pointerInput(item.itemId) {
                            val holdMs = 500L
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
                                            (change.position - start).getDistance() < 24.dp.toPx()
                                        ) {
                                            fired = true
                                            try {
                                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                            } catch (_: RuntimeException) {
                                                // Feedback is optional.
                                            }
                                            enterEditState.value()
                                        }
                                    } else if (!change.pressed) {
                                        downTime = 0L
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .onGloballyPositioned { coords ->
                    if (coords.size.width > 0 && coords.size.height > 0) {
                        val wDp = coords.size.width / density.density
                        val hDp = coords.size.height / density.density
                        host.updateSize(item.appWidgetId, wDp, hDp)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (info == null) {
                Text(
                    text = "Widget unavailable · remove in edit mode",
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

        if (editMode) {
            // Transparent overlay so widget content cannot steal edit-mode move gestures.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { overlayCoords[0] = it }
                    .pointerInput(item.itemId) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val startRoot = overlayCoords[0]?.localToRoot(down.position) ?: down.position
                            val slop = viewConfiguration.touchSlop
                            var started = false
                            var ended = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    change.consume()
                                    val root = overlayCoords[0]?.localToRoot(change.position) ?: change.position
                                    if (!started && (root - startRoot).getDistance() >= slop) {
                                        started = true
                                        dragStartState.value(startRoot)
                                    }
                                    if (started) {
                                        if (change.pressed) {
                                            dragMoveState.value(root)
                                        } else {
                                            ended = true
                                            dragEndState.value()
                                            break
                                        }
                                    } else if (!change.pressed) {
                                        break
                                    }
                                }
                            } finally {
                                if (started && !ended) dragCancelState.value()
                            }
                        }
                    },
            )

            val handles = when {
                limits.resizeHorizontal && limits.resizeVertical -> listOf(
                    ResizeHandle.TOP_START,
                    ResizeHandle.TOP_END,
                    ResizeHandle.BOTTOM_START,
                    ResizeHandle.BOTTOM_END,
                )
                limits.resizeHorizontal -> listOf(ResizeHandle.LEFT, ResizeHandle.RIGHT)
                limits.resizeVertical -> listOf(ResizeHandle.TOP, ResizeHandle.BOTTOM)
                else -> emptyList()
            }
            handles.forEach { handle ->
                WidgetResizeHandle(
                    handle = handle,
                    onStart = { onResizeStart(handle) },
                    onDrag = onResizeDrag,
                    onEnd = onResizeEnd,
                    onCancel = onResizeCancel,
                    modifier = Modifier
                        .align(handle.alignment())
                        .offset(handle.offsetX(), handle.offsetY()),
                )
            }

            val badgeModifier = if (limits.resizeHorizontal) {
                Modifier.align(Alignment.TopCenter).offset(y = 6.dp)
            } else {
                Modifier.align(Alignment.TopStart).offset(x = 6.dp, y = 6.dp)
            }
            RemoveBadge(onClick = onRemove, modifier = badgeModifier)
        }
    }
}

private fun ResizeHandle.alignment(): Alignment = when (this) {
    ResizeHandle.TOP_START -> Alignment.TopStart
    ResizeHandle.TOP_END -> Alignment.TopEnd
    ResizeHandle.BOTTOM_START -> Alignment.BottomStart
    ResizeHandle.BOTTOM_END -> Alignment.BottomEnd
    ResizeHandle.LEFT -> Alignment.CenterStart
    ResizeHandle.RIGHT -> Alignment.CenterEnd
    ResizeHandle.TOP -> Alignment.TopCenter
    ResizeHandle.BOTTOM -> Alignment.BottomCenter
}

private fun ResizeHandle.offsetX(): Dp = when (this) {
    ResizeHandle.TOP_START, ResizeHandle.BOTTOM_START, ResizeHandle.LEFT -> (-8).dp
    ResizeHandle.TOP_END, ResizeHandle.BOTTOM_END, ResizeHandle.RIGHT -> 8.dp
    ResizeHandle.TOP, ResizeHandle.BOTTOM -> 0.dp
}

private fun ResizeHandle.offsetY(): Dp = when (this) {
    ResizeHandle.TOP_START, ResizeHandle.TOP_END, ResizeHandle.TOP -> (-8).dp
    ResizeHandle.BOTTOM_START, ResizeHandle.BOTTOM_END, ResizeHandle.BOTTOM -> 8.dp
    ResizeHandle.LEFT, ResizeHandle.RIGHT -> 0.dp
}

@Composable
private fun WidgetResizeHandle(
    handle: ResizeHandle,
    onStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onEnd: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val startState = rememberUpdatedState(onStart)
    val dragState = rememberUpdatedState(onDrag)
    val endState = rememberUpdatedState(onEnd)
    val cancelState = rememberUpdatedState(onCancel)
    Box(
        modifier = modifier
            .size(38.dp)
            .systemGestureExclusion()
            .onGloballyPositioned { coordsRef[0] = it }
            .pointerInput(handle) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    val startRoot = coordsRef[0]?.localToRoot(down.position) ?: down.position
                    startState.value()
                    var ended = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            val root = coordsRef[0]?.localToRoot(change.position) ?: change.position
                            if (change.pressed) {
                                dragState.value(root - startRoot)
                            } else {
                                ended = true
                                endState.value()
                                break
                            }
                        }
                    } finally {
                        if (!ended) cancelState.value()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val stroke = 2.5.dp.toPx()
            val len = size.minDimension * 0.55f
            val color = ZuppColors.Accent
            when (handle) {
                ResizeHandle.TOP_START -> {
                    drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke, StrokeCap.Round)
                    drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke, StrokeCap.Round)
                }
                ResizeHandle.TOP_END -> {
                    drawLine(color, Offset(size.width, 0f), Offset(size.width - len, 0f), stroke, StrokeCap.Round)
                    drawLine(color, Offset(size.width, 0f), Offset(size.width, len), stroke, StrokeCap.Round)
                }
                ResizeHandle.BOTTOM_START -> {
                    drawLine(color, Offset(0f, size.height), Offset(len, size.height), stroke, StrokeCap.Round)
                    drawLine(color, Offset(0f, size.height), Offset(0f, size.height - len), stroke, StrokeCap.Round)
                }
                ResizeHandle.BOTTOM_END -> {
                    drawLine(color, Offset(size.width, size.height), Offset(size.width - len, size.height), stroke, StrokeCap.Round)
                    drawLine(color, Offset(size.width, size.height), Offset(size.width, size.height - len), stroke, StrokeCap.Round)
                }
                ResizeHandle.LEFT -> {
                    drawLine(color, Offset(0f, size.height * 0.2f), Offset(0f, size.height * 0.8f), stroke, StrokeCap.Round)
                }
                ResizeHandle.RIGHT -> {
                    drawLine(color, Offset(size.width, size.height * 0.2f), Offset(size.width, size.height * 0.8f), stroke, StrokeCap.Round)
                }
                ResizeHandle.TOP -> {
                    drawLine(color, Offset(size.width * 0.2f, 0f), Offset(size.width * 0.8f, 0f), stroke, StrokeCap.Round)
                }
                ResizeHandle.BOTTOM -> {
                    drawLine(color, Offset(size.width * 0.2f, size.height), Offset(size.width * 0.8f, size.height), stroke, StrokeCap.Round)
                }
            }
        }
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
