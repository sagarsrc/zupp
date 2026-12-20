package com.zupp.gestures.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import android.view.HapticFeedbackConstants
import androidx.compose.ui.geometry.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties


import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.StockLayouts
import com.zupp.gestures.ui.components.GlassCard
import com.zupp.gestures.ui.theme.ZuppColors

/**
 * Left-most pane: app groups/sections (left = swipe right from Home). Sections are auto-built
 * from app categories (AI & Agents, Communication, Social, Media, Productivity, Shopping,
 * Payments, Food & Travel, Health & Fitness, Games, Utilities, Other) and can be customised:
 * add your own sections, move any app to any section, or reset it to automatic.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLibraryPage(
    apps: List<AppInfo>,
    overrides: Map<String, String>,
    customSections: List<String>,
    sectionOrder: Map<String, List<String>>,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onSetSection: (String, String?) -> Unit,
    onAddSection: (String) -> Unit,
    onRemoveSection: (String) -> Unit,
    onReorderSection: (String, List<String>) -> Unit,
    onOpenSettings: () -> Unit,
    onPaneDrag: (Float) -> Unit,
    onPaneDragEnd: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember(apps, overrides, customSections, sectionOrder) {
        cappedGroups(
            StockLayouts.appLibraryGroups(apps, overrides, customSections, sectionOrder),
            customSections,
        )
    }
    val allSectionNames = remember(customSections) {
        StockLayouts.builtInSectionNames + customSections + "Other"
    }
    var openGroupName by remember { mutableStateOf<String?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var showAddSection by remember { mutableStateOf(false) }
    var removeCandidate by remember { mutableStateOf<StockLayouts.AppGroup?>(null) }
    // Live pane-drag forwarding: horizontal drags anywhere on the Groups pane (cards included)
    // move the shared strip 1:1 with the finger; vertical drags bail to content.
    val paneDragLatest = rememberUpdatedState(onPaneDrag)
    val paneDragEndLatest = rememberUpdatedState(onPaneDragEnd)
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }

    val openGroup = openGroupName?.let { name -> groups.firstOrNull { it.name == name } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .onGloballyPositioned { coord -> coordsRef[0] = coord }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var tracking = false
                    var anchorDx = 0f
                    var lastRel = 0f
                    var ended = false
                    val downRoot = coordsRef[0]?.localToRoot(down.position)
                    val downRootX = downRoot?.x ?: down.position.x
                    val downRootY = downRoot?.y ?: down.position.y
                    try {
                        while (true) {
                            val event = awaitPointerEvent(
                                if (tracking) PointerEventPass.Initial else PointerEventPass.Main,
                            )
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val curRoot = coordsRef[0]?.localToRoot(change.position)
                            val dx = (curRoot?.x ?: change.position.x) - downRootX
                            val dy = (curRoot?.y ?: change.position.y) - downRootY
                            if (!tracking) {
                                if (abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) {
                                    tracking = true
                                    anchorDx = dx // relative movement starts at zero (no jump)
                                } else if (abs(dy) > slop) {
                                    break
                                }
                            }
                            if (tracking) {
                                lastRel = dx - anchorDx
                                change.consume()
                                if (change.pressed) {
                                    paneDragLatest.value(lastRel)
                                } else {
                                    ended = true
                                    paneDragEndLatest.value(lastRel, 0f)
                                    break
                                }
                            } else if (!change.pressed) {
                                break
                            }
                        }
                    } finally {
                        if (tracking && !ended) paneDragEndLatest.value(lastRel, 0f)
                    }
                }
            },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Groups", style = MaterialTheme.typography.headlineSmall, color = ZuppColors.Text)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${apps.size} apps · ${groups.size} sections",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZuppColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            PaneGear(onClick = onOpenSettings)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallChip(text = if (editMode) "Done" else "Edit sections", onClick = { editMode = !editMode })
            if (editMode) {
                SmallChip(text = "＋ Section", onClick = { showAddSection = true })
            }
        }
        if (editMode) {
            Text(
                text = "Open a section and long-press an app to move it to another section.",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }

        // Non-scrollable 3-column grid (max 12 compact cards) so gaps keep passing touches to
        // the gesture surface underneath; overflow categories are merged into "Other".
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            groups.chunked(3).forEach { rowGroups ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowGroups.forEach { group ->
                        val isCustom = group.name in customSections
                        GroupCard(
                            group = group,
                            themedIcons = themedIcons,
                            editMode = editMode,
                            removable = editMode && isCustom,
                            onClick = { openGroupName = group.name },
                            onRemove = { removeCandidate = group },
                            modifier = Modifier.weight(1f).height(124.dp),
                        )
                    }
                    repeat(3 - rowGroups.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    // ---- Section overlay (centered modal card): apps in the group; long-press to move ----
    if (openGroup != null) {
        var moveTarget by remember(openGroup.name) { mutableStateOf<AppInfo?>(null) }
        Dialog(
            onDismissRequest = { openGroupName = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { openGroupName = null },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .heightIn(max = 600.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(28.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                openGroup.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = ZuppColors.Text,
                            )
                            Text(
                                text = (if (openGroup.apps.size == 1) "1 app" else "${openGroup.apps.size} apps") +
                                    " · long-press an app to move it",
                                style = MaterialTheme.typography.labelMedium,
                                color = ZuppColors.Muted,
                                maxLines = 2,
                            )
                        }
                        IconButton(onClick = { openGroupName = null }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close ${openGroup.name}",
                                tint = ZuppColors.Text,
                            )
                        }
                    }
                    if (openGroup.apps.isEmpty()) {
                        Text(
                            text = "No apps in this section yet. Open another section, long-press an app and move it here.",
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).padding(bottom = 20.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZuppColors.Muted,
                        )
                    } else {
                        // Reorderable grid: hold an app and drag it to move it inside the section.
                        var dragFrom by remember(openGroup.name) { mutableStateOf<Int?>(null) }
                        var dragOffset by remember(openGroup.name) { mutableStateOf(Offset.Zero) }
                        var dragHover by remember(openGroup.name) { mutableStateOf<Int?>(null) }
                        val bounds = remember(openGroup.name) { mutableMapOf<Int, Rect>() }
                        val scroll = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 480.dp)
                                .verticalScroll(scroll)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            openGroup.apps.chunked(4).forEachIndexed { rowIdx, rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    rowApps.forEachIndexed { col, app ->
                                        val index = rowIdx * 4 + col
                                        SectionGridCell(
                                            app = app,
                                            index = index,
                                            bounds = bounds,
                                            themedIcons = themedIcons,
                                            isDragging = dragFrom == index,
                                            dragOffset = if (dragFrom == index) dragOffset else Offset.Zero,
                                            isDropTarget = dragFrom != null && dragHover == index && dragFrom != index,
                                            modifier = Modifier.weight(1f),
                                            onTap = { onOpenApp(app) },
                                            onDragStart = { i ->
                                                dragFrom = i
                                                dragOffset = Offset.Zero
                                                dragHover = i
                                            },
                                            onDragMove = { i, ptr ->
                                                dragOffset = ptr // relative to drag start; resolved below
                                            },
                                            onDragEnd = { i, moved, total ->
                                                val appsNow = openGroup.apps
                                                val target = dragHover
                                                if (moved && target != null && target != i &&
                                                    i in appsNow.indices && target in appsNow.indices
                                                ) {
                                                    val list = appsNow.toMutableList()
                                                    val item = list.removeAt(i)
                                                    list.add(target.coerceIn(0, list.size), item)
                                                    onReorderSection(openGroup.name, list.map { it.packageName })
                                                } else if (!moved) {
                                                    moveTarget = appsNow.getOrNull(i)
                                                }
                                                dragFrom = null
                                                dragOffset = Offset.Zero
                                                dragHover = null
                                            },
                                            onPointerMoved = { ptrRoot ->
                                                if (dragFrom != null && bounds.isNotEmpty()) {
                                                    dragHover = bounds.entries.minByOrNull { (_, r) ->
                                                        val cx = r.center.x - ptrRoot.x
                                                        val cy = r.center.y - ptrRoot.y
                                                        cx * cx + cy * cy
                                                    }?.key
                                                }
                                            },
                                        )
                                    }
                                    repeat(4 - rowApps.size) {
                                        Spacer(Modifier.weight(1f).height(100.dp))
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        }

        val moving = moveTarget
        if (moving != null) {
            SectionPickerDialog(
                app = moving,
                currentSection = overrides[moving.packageName],
                sections = allSectionNames,
                onPick = { chosen ->
                    onSetSection(moving.packageName, chosen)
                    moveTarget = null
                },
                onDismiss = { moveTarget = null },
            )
        }
    }

    if (showAddSection) {
        AddSectionDialog(
            onConfirm = { name ->
                onAddSection(name)
                showAddSection = false
            },
            onDismiss = { showAddSection = false },
        )
    }

    val candidate = removeCandidate
    if (candidate != null) {
        AlertDialog(
            onDismissRequest = { removeCandidate = null },
            containerColor = ZuppColors.Panel,
            titleContentColor = ZuppColors.Text,
            textContentColor = ZuppColors.Muted,
            title = { Text("Remove “${candidate.name}”?") },
            text = { Text("Apps in this section return to their automatic groups.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveSection(candidate.name)
                    removeCandidate = null
                }) { Text("Remove", color = ZuppColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { removeCandidate = null }) { Text("Cancel", color = ZuppColors.Muted) }
            },
        )
    }
}

private fun cappedGroups(
    groups: List<StockLayouts.AppGroup>,
    customSections: List<String>,
): List<StockLayouts.AppGroup> {
    if (groups.size <= 12) return groups
    // Keep custom sections and "Other" first, fill remaining slots with built-in sections in
    // order, and merge dropped built-in sections' apps into "Other".
    val custom = groups.filter { it.name in customSections }
    val other = groups.firstOrNull { it.name == "Other" }
    val builtIn = groups.filter { it.name !in customSections && it.name != "Other" }
    val room = (12 - custom.size - (if (other != null) 1 else 0)).coerceAtLeast(0)
    val keptBuiltIn = builtIn.take(room)
    val droppedApps = builtIn.drop(room).flatMap { it.apps }
    val mergedOther = (if (other != null) other.apps else emptyList()) + droppedApps
    val result = ArrayList<StockLayouts.AppGroup>()
    val keptNames = (keptBuiltIn + custom).map { it.name }.toSet()
    for (g in groups) {
        if (g.name in keptNames) result.add(g)
    }
    if (mergedOther.isNotEmpty()) {
        result.add(
            StockLayouts.AppGroup(
                id = "cat:Other",
                name = "Other",
                apps = mergedOther.distinctBy { it.key }
                    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label }),
            )
        )
    }
    return result.take(12)
}

@Composable
private fun SmallChip(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = ZuppColors.Text,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(ZuppColors.PanelHi)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

@Composable
private fun GroupCard(
    group: StockLayouts.AppGroup,
    themedIcons: Boolean,
    editMode: Boolean,
    removable: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        GlassCard(
            modifier = Modifier.fillMaxSize(),
            onClick = onClick,
            contentPadding = PaddingValues(12.dp),
            shape = RoundedCornerShape(22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                group.apps.take(3).forEach { app ->
                    Box(modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp))) {
                        MiniAppIcon(app = app, themedIcons = themedIcons)
                    }
                }
                if (group.apps.isEmpty()) {
                    Box(
                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(ZuppColors.PanelHi),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = ZuppColors.Muted, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = group.name,
                style = MaterialTheme.typography.titleSmall,
                color = ZuppColors.Text,
                minLines = 1,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (group.apps.size == 1) "1 app" else "${group.apps.size} apps",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                maxLines = 1,
            )
        }
        if (removable) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ZuppColors.Danger)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove ${group.name} section",
                    tint = ColorWhite,
                    modifier = Modifier.size(15.dp),
                )
            }
        } else if (editMode) {
            // keep card clickable to inspect/move in edit mode
        }
    }
}

private val ColorWhite = androidx.compose.ui.graphics.Color(0xFFFFFFFF)



@Composable
private fun MiniAppIcon(app: AppInfo, themedIcons: Boolean) {
    val mono = app.iconMonochrome
    if (themedIcons && mono != null) {
        Box(Modifier.fillMaxSize().background(ZuppColors.PanelHi), contentAlignment = Alignment.Center) {
            Image(
                bitmap = mono,
                contentDescription = null,
                colorFilter = ColorFilter.tint(ZuppColors.Text),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else if (app.icon != null) {
        Image(
            bitmap = app.icon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize().background(ZuppColors.PanelHi),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                app.label.take(1).uppercase(),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = ZuppColors.Text,
            )
        }
    }
}

@Composable
private fun SectionGridCell(
    app: AppInfo,
    index: Int,
    bounds: MutableMap<Int, Rect>,
    themedIcons: Boolean,
    isDragging: Boolean,
    dragOffset: Offset,
    isDropTarget: Boolean,
    onTap: () -> Unit,
    onDragStart: (Int) -> Unit,
    onDragMove: (Int, Offset) -> Unit,
    onDragEnd: (Int, Boolean, Offset) -> Unit,
    onPointerMoved: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = app.label.trim().ifEmpty { app.packageName }
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val view = LocalView.current
    val startPointerRef = remember { arrayOfNulls<Offset>(1) }
    val tapLatest by rememberUpdatedState(onTap)
    Box(
        modifier = modifier
            .height(100.dp)
            .zIndex(if (isDragging) 2f else 0f)
            .onGloballyPositioned { coords ->
                coordsRef[0] = coords
                bounds[index] = coords.boundsInRoot()
            }
            .pointerInput(app.key, index) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downRoot = coordsRef[0]?.localToRoot(down.position) ?: down.position
                    val slop = viewConfiguration.touchSlop
                    val decision = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull "cancel"
                            val d = c.position - down.position
                            if (!c.pressed) {
                                return@withTimeoutOrNull if (d.getDistance() < slop) "tap" else "scroll"
                            }
                            if (d.getDistance() > slop) return@withTimeoutOrNull "scroll"
                        }
                        @Suppress("UNREACHABLE_CODE")
                        "cancel"
                    }
                    when (decision) {
                        "tap" -> tapLatest()
                        "scroll", "cancel" -> Unit
                        else -> {
                            // Long-press reached: start reorder drag; release without moving opens Move dialog.
                            startPointerRef[0] = downRoot
                            try {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            } catch (_: RuntimeException) {
                            }
                            onDragStart(index)
                            var total = Offset.Zero
                            var last = down.position
                            var moved = false
                            while (true) {
                                val e = awaitPointerEvent()
                                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                c.consume()
                                val delta = c.position - last
                                last = c.position
                                total += delta
                                if (!moved && total.getDistance() > slop * 0.4f) moved = true
                                onDragMove(index, total)
                                onPointerMoved(downRoot + total)
                                if (!c.pressed) break
                            }
                            onDragEnd(index, moved, total)
                        }
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isDragging) {
                        translationX = dragOffset.x
                        translationY = dragOffset.y
                        scaleX = 1.06f
                        scaleY = 1.06f
                        alpha = 0.94f
                    }
                }
                .then(
                    if (isDropTarget) {
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(ZuppColors.Accent.copy(alpha = 0.10f))
                            .border(1.dp, ZuppColors.Accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                    } else Modifier
                )
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp))) {
                MiniAppIcon(app = app, themedIcons = themedIcons)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}


@Composable
private fun SectionPickerDialog(
    app: AppInfo,
    currentSection: String?,
    sections: List<String>,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZuppColors.Panel,
        titleContentColor = ZuppColors.Text,
        textContentColor = ZuppColors.Muted,
        title = { Text("Move ${app.label} to…") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                // "Automatic" resets the override.
                DialogOption(
                    text = "Automatic",
                    selected = currentSection == null,
                    onClick = { onPick(null) },
                )
                sections.forEach { section ->
                    DialogOption(
                        text = section,
                        selected = currentSection == section,
                        onClick = { onPick(section) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ZuppColors.Muted) }
        },
    )
}

@Composable
private fun DialogOption(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) ZuppColors.Accent else ZuppColors.Text,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Text("Current", style = MaterialTheme.typography.labelMedium, color = ZuppColors.Accent)
        }
    }
}

@Composable
private fun AddSectionDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZuppColors.Panel,
        titleContentColor = ZuppColors.Text,
        textContentColor = ZuppColors.Muted,
        title = { Text("New section") },
        text = {
            Column {
                Text("Create a section, then open any section and long-press an app to move it here.")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    singleLine = true,
                    placeholder = { Text("Section name") },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name) },
                enabled = name.isNotBlank(),
            ) { Text("Create", color = ZuppColors.Accent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = ZuppColors.Muted) }
        },
    )
}
