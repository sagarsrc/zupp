package com.zupp.gestures.ui.home

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.StockLayouts
import com.zupp.gestures.data.fuzzyMatchScore
import com.zupp.gestures.ui.components.GlassCard
import com.zupp.gestures.ui.theme.ZuppColors
import kotlin.math.abs

private const val GROUP_CARD_HEIGHT_DP = 124
private const val MAX_GROUPS = 12

/** iOS-style neutral gray remove control (white × in a gray circle). */
private val IosRemoveGray = Color(0xFF8E8E93)

/**
 * Left-most pane: app folders (sections). iOS-style edit mode:
 *  - hold anywhere on the pane (or the Edit chip) → jiggle mode
 *  - drag a card to reorder folders, ⊖ hides built-in folders / deletes custom ones
 *  - tap a folder → centered modal with its apps; in edit mode apps jiggle, ⊖ removes an app
 *    from the folder (returns to the App Drawer only), long-press-drag reorders apps
 *  - Reset folders restores automatic grouping.
 */
@Composable
fun AppLibraryPage(
    apps: List<AppInfo>,
    overrides: Map<String, String>,
    customSections: List<String>,
    sectionOrder: Map<String, List<String>>,
    groupOrder: List<String>,
    hiddenSections: Set<String>,
    isCurrentPane: Boolean,
    searchRequest: Int = 0,
    onEditModeChange: (Boolean) -> Unit = {},
    onSearchActiveChange: (Boolean) -> Unit = {},
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onSetSection: (String, String?) -> Unit,
    onAddSection: (String) -> Unit,
    onRemoveSection: (String) -> Unit,
    onReorderSection: (String, List<String>) -> Unit,
    onReorderGroups: (List<String>) -> Unit,
    onHideSection: (String) -> Unit,
    onResetGroups: () -> Unit,
    onOpenSettings: () -> Unit,
    onPaneDrag: (Float) -> Unit,
    onPaneDragEnd: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember(apps, overrides, customSections, sectionOrder, groupOrder, hiddenSections) {
        val all = StockLayouts.appLibraryGroups(apps, overrides, customSections, sectionOrder)
            .filter { it.name !in hiddenSections }
        val ordered = orderGroups(all, groupOrder)
        cappedGroups(ordered, customSections)
    }
    val allSectionNames = remember(customSections, hiddenSections) {
        StockLayouts.builtInSectionNames.filter { it !in hiddenSections } + customSections
    }

    var openGroupName by remember { mutableStateOf<String?>(null) }
    var openGroupEdit by remember { mutableStateOf(false) }
    var editMode by remember { mutableStateOf(false) }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    val imeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(false) }
    var keepSearchOnImeHide by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible && searchActive) {
            if (keepSearchOnImeHide) keepSearchOnImeHide = false else searchActive = false
        }
        wasImeVisible = imeVisible
    }
    val keyboard = LocalSoftwareKeyboardController.current
    var showAddSection by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var removeCandidate by remember { mutableStateOf<StockLayouts.AppGroup?>(null) }

    LaunchedEffect(editMode) { onEditModeChange(editMode) }
    LaunchedEffect(searchActive) { onSearchActiveChange(searchActive) }
    // Swipe down on the Groups pane opens group search (fuzzy over folder names and their apps).
    LaunchedEffect(searchRequest) {
        if (searchRequest > 0) {
            editMode = false
            searchActive = true
        }
    }
    LaunchedEffect(searchActive) {
        if (searchActive) {
            try {
                searchFocus.requestFocus()
                keyboard?.show()
            } catch (_: RuntimeException) {
                // Keyboard may be unavailable; search still works.
            }
        } else {
            searchQuery = ""
            try {
                keyboard?.hide()
            } catch (_: RuntimeException) {
                // Best-effort dismissal.
            }
        }
    }

    // System back closes the search first, then exits edit mode instead of leaving the launcher.
    BackHandler(enabled = searchActive && openGroupName == null) {
        searchActive = false
    }
    BackHandler(enabled = !searchActive && editMode && openGroupName == null) {
        editMode = false
    }

    // Returning from another app (or leaving the launcher) closes the folder modal.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                openGroupName = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Leaving the Groups pane exits edit mode and closes the modal / search.
    LaunchedEffect(isCurrentPane) {
        if (!isCurrentPane) {
            editMode = false
            openGroupName = null
            searchActive = false
        }
    }

    val trimmedQuery = searchQuery.trim()
    val searching = searchActive && trimmedQuery.isNotEmpty()
    val matchedGroups = remember(groups, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            groups.mapNotNull { group ->
                val nameScore = fuzzyMatchScore(trimmedQuery, group.name)
                val appScore = group.apps
                    .mapNotNull { fuzzyMatchScore(trimmedQuery, it.label) }
                    .minOrNull()
                val score = listOfNotNull(nameScore, appScore).minOrNull() ?: return@mapNotNull null
                group to score
            }.sortedBy { it.second }
        }
    }
    val matchedApps = remember(groups, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            groups.flatMap { group ->
                group.apps.mapNotNull { app ->
                    val score = fuzzyMatchScore(trimmedQuery, app.label)
                        ?: fuzzyMatchScore(trimmedQuery, app.packageName)
                    score?.let { Triple(app, group.name, it) }
                }
            }.sortedWith(compareBy({ it.third }, { it.first.label.lowercase() }))
        }
    }

    // Folder drag-reorder state (edit mode).
    var cardDragFrom by remember { mutableStateOf<Int?>(null) }
    var cardDragOffset by remember { mutableStateOf(Offset.Zero) }
    var cardDragHover by remember { mutableStateOf<Int?>(null) }
    val cardBounds = remember { mutableMapOf<Int, Rect>() }

    val view = LocalView.current
    fun haptic(type: Int) {
        try {
            view.performHapticFeedback(type)
        } catch (_: RuntimeException) {
            // Feedback is optional.
        }
    }

    val paneDragLatest = rememberUpdatedState(onPaneDrag)
    val paneDragEndLatest = rememberUpdatedState(onPaneDragEnd)
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val editModeLatest = rememberUpdatedState(editMode)

    val openGroup = openGroupName?.let { name -> groups.firstOrNull { it.name == name } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .onGloballyPositioned { coord -> coordsRef[0] = coord }
            // Horizontal pane swipe (browse mode only; in edit mode the pane is locked).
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
                                // Pane is locked in folder edit mode: just track until release.
                                if (!editModeLatest.value && abs(dx) > slop && abs(dx) > abs(dy) * 1.5f) {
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
            }
            // Browse: hold the pane background → edit mode. Edit: tap empty background → done.
            // (Cards consume their own downs so only background taps reach these handlers.)
            .then(
                if (editMode) {
                    // Keyed on editMode so the handler restarts with the new gesture.
                    Modifier.pointerInput(editMode) {
                        detectTapGestures(
                            onTap = {
                                haptic(HapticFeedbackConstants.CONTEXT_CLICK)
                                editMode = false
                            },
                        )
                    }
                } else {
                    Modifier.pointerInput(editMode) {
                        detectTapGestures(
                            onLongPress = {
                                haptic(HapticFeedbackConstants.LONG_PRESS)
                                editMode = true
                            },
                        )
                    }
                }
            ),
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

        if (searchActive) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(ZuppColors.Panel)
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
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search groups and apps",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZuppColors.Muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = ZuppColors.Text),
                            cursorBrush = SolidColor(ZuppColors.Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keepSearchOnImeHide = true
                                try {
                                    keyboard?.hide()
                                } catch (_: RuntimeException) {
                                    // Best-effort dismissal.
                                }
                            }),
                            decorationBox = { field ->
                                Box(Modifier.fillMaxWidth(), Alignment.CenterStart) { field() }
                            },
                        )
                    }
                }
                IconButton(onClick = { searchActive = false }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close group search",
                        tint = ZuppColors.Text,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (editMode) {
                    SmallChip(text = "Done", primary = true, onClick = { editMode = false })
                    SmallChip(text = "＋ Section", onClick = { showAddSection = true })
                    SmallChip(text = "Reset folders", onClick = { showResetConfirm = true })
                } else {
                    SmallChip(text = "Edit", onClick = {
                        haptic(HapticFeedbackConstants.LONG_PRESS)
                        editMode = true
                    })
                }
            }
            if (editMode) {
                Text(
                    text = "Hold & drag to reorder folders · tap × to hide or delete · tap a folder to edit its apps",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuppColors.Muted,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }

        if (searching) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (matchedGroups.isEmpty() && matchedApps.isEmpty()) {
                    Text(
                        text = "No groups or apps match “$trimmedQuery”",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZuppColors.Muted,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                }
                if (matchedGroups.isNotEmpty()) {
                    Text(
                        text = "Groups",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZuppColors.Muted,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                    )
                    matchedGroups.forEach { (group, _) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(ZuppColors.Panel)
                                .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(18.dp))
                                .clickable {
                                    openGroupEdit = false
                                    openGroupName = group.name
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                group.apps.take(3).forEach { app ->
                                    Box(Modifier.size(24.dp).clip(RoundedCornerShape(7.dp))) {
                                        MiniAppIcon(app = app, themedIcons = themedIcons)
                                    }
                                }
                                if (group.apps.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(ZuppColors.PanelHi),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = ZuppColors.Muted,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ZuppColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (group.apps.size == 1) "1 app" else "${group.apps.size} apps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuppColors.Muted,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                if (matchedApps.isNotEmpty()) {
                    Text(
                        text = "Apps in groups",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZuppColors.Muted,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                    )
                    matchedApps.forEach { (app, groupName, _) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(ZuppColors.Panel)
                                .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(18.dp))
                                .clickable {
                                    searchActive = false
                                    onOpenApp(app)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))) {
                                MiniAppIcon(app = app, themedIcons = themedIcons)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = app.label.trim().ifEmpty { app.packageName },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ZuppColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = groupName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuppColors.Muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        } else {
            // Fixed-height 3-column grid (max 12 compact cards) so gaps keep passing touches to the
            // gesture surface underneath on Home/Groups; overflow folders are simply omitted.
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            groups.chunked(3).forEachIndexed { rowIdx, rowGroups ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowGroups.forEachIndexed { col, group ->
                        val index = rowIdx * 3 + col
                        val isCustom = group.name in customSections
                        GroupCard(
                            group = group,
                            index = index,
                            themedIcons = themedIcons,
                            editMode = editMode,
                            showBadge = editMode,
                            badgeIsDelete = isCustom,
                            draggable = editMode,
                            isDragging = cardDragFrom == index,
                            dragOffset = if (cardDragFrom == index) cardDragOffset else Offset.Zero,
                            isDropTarget = cardDragFrom != null &&
                                cardDragHover == index && cardDragFrom != index,
                            bounds = cardBounds,
                            onClick = {
                                openGroupEdit = editMode
                                openGroupName = group.name
                            },
                            onEnterEdit = {
                                haptic(HapticFeedbackConstants.LONG_PRESS)
                                editMode = true
                            },
                            onBadge = {
                                haptic(HapticFeedbackConstants.CONTEXT_CLICK)
                                if (isCustom) {
                                    removeCandidate = group
                                } else {
                                    onHideSection(group.name)
                                }
                            },
                            onDragStart = { i ->
                                haptic(HapticFeedbackConstants.LONG_PRESS)
                                cardDragFrom = i
                                cardDragOffset = Offset.Zero
                                cardDragHover = i
                            },
                            onDragMove = { _, total ->
                                cardDragOffset = total
                            },
                            onPointerMoved = { ptr ->
                                val from = cardDragFrom
                                if (from != null && cardBounds.isNotEmpty()) {
                                    cardDragHover = groups.indices
                                        .filter { it != from }
                                        .minByOrNull { i ->
                                            val r = cardBounds[i] ?: return@minByOrNull Float.MAX_VALUE
                                            val cx = r.center.x - ptr.x
                                            val cy = r.center.y - ptr.y
                                            (cx * cx + cy * cy)
                                        } ?: from
                                }
                            },
                            onDragEnd = { i, moved, _ ->
                                val target = cardDragHover
                                if (moved && target != null && target != i &&
                                    i in groups.indices && target in groups.indices
                                ) {
                                    val names = groups.map { it.name }.toMutableList()
                                    val item = names.removeAt(i)
                                    names.add(target.coerceIn(0, names.size), item)
                                    onReorderGroups(names)
                                    haptic(HapticFeedbackConstants.CONTEXT_CLICK)
                                } else if (!moved) {
                                    openGroupEdit = true
                                    openGroupName = groups.getOrNull(i)?.name
                                }
                                cardDragFrom = null
                                cardDragOffset = Offset.Zero
                                cardDragHover = null
                            },
                            modifier = Modifier.weight(1f).height(GROUP_CARD_HEIGHT_DP.dp),
                        )
                    }
                    repeat(3 - rowGroups.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            }
        }
    }

    // ---- Folder overlay (centered modal card) ----
    if (openGroup != null) {
        var moveTarget by remember(openGroup.name) { mutableStateOf<AppInfo?>(null) }
        var modalEdit by remember(openGroup.name) { mutableStateOf(openGroupEdit) }
        var appDragFrom by remember(openGroup.name) { mutableStateOf<Int?>(null) }
        var appDragOffset by remember(openGroup.name) { mutableStateOf(Offset.Zero) }
        var appDragHover by remember(openGroup.name) { mutableStateOf<Int?>(null) }
        val appBounds = remember(openGroup.name) { mutableMapOf<Int, Rect>() }
        val canRemoveApps = true

        Dialog(
            onDismissRequest = {
                if (modalEdit) modalEdit = false else openGroupName = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB3000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            if (modalEdit) modalEdit = false else openGroupName = null
                        },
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
                            .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                openGroup.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = ZuppColors.Text,
                            )
                            Text(
                                text = if (modalEdit) {
                                    "${openGroup.apps.size} apps · hold to reorder · tap an app to move · × removes it"
                                } else {
                                    (if (openGroup.apps.size == 1) "1 app" else "${openGroup.apps.size} apps") +
                                        " · hold an app to edit, or tap to open"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = ZuppColors.Muted,
                                maxLines = 2,
                            )
                        }
                        SmallChip(
                            text = if (modalEdit) "Done" else "Edit",
                            primary = modalEdit,
                            onClick = {
                                modalEdit = !modalEdit
                                if (modalEdit) haptic(HapticFeedbackConstants.LONG_PRESS)
                            },
                        )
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
                            text = if (modalEdit) {
                                "No apps here. Long-press an app in another folder and move it here."
                            } else {
                                "No apps in this folder yet. Open another folder and move an app here."
                            },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).padding(bottom = 20.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZuppColors.Muted,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 480.dp)
                                .verticalScroll(rememberScrollState())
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
                                            bounds = appBounds,
                                            themedIcons = themedIcons,
                                            editable = modalEdit,
                                            canRemove = canRemoveApps,
                                            isDragging = appDragFrom == index,
                                            dragOffset = if (appDragFrom == index) appDragOffset else Offset.Zero,
                                            isDropTarget = appDragFrom != null &&
                                                appDragHover == index && appDragFrom != index,
                                            onTap = {
                                                if (modalEdit) {
                                                    moveTarget = app
                                                } else {
                                                    openGroupName = null
                                                    onOpenApp(app)
                                                }
                                            },
                                            onRemove = {
                                                haptic(HapticFeedbackConstants.CONTEXT_CLICK)
                                                val remaining = openGroup.apps
                                                    .filter { it.key != app.key }
                                                    .map { it.packageName }
                                                onReorderSection(openGroup.name, remaining)
                                                onSetSection(app.packageName, StockLayouts.SECTION_NONE)
                                            },
                                            onDragStart = { i ->
                                                haptic(HapticFeedbackConstants.LONG_PRESS)
                                                if (!modalEdit) modalEdit = true
                                                appDragFrom = i
                                                appDragOffset = Offset.Zero
                                                appDragHover = i
                                            },
                                            onDragMove = { _, total ->
                                                appDragOffset = total
                                            },
                                            onPointerMoved = { ptrRoot ->
                                                val from = appDragFrom
                                                if (from != null && appBounds.isNotEmpty()) {
                                                    appDragHover = appBounds.entries.minByOrNull { (_, r) ->
                                                        val cx = r.center.x - ptrRoot.x
                                                        val cy = r.center.y - ptrRoot.y
                                                        cx * cx + cy * cy
                                                    }?.key
                                                }
                                            },
                                            onDragEnd = { i, moved, _ ->
                                                val appsNow = openGroup.apps
                                                val target = appDragHover
                                                if (moved && target != null && target != i &&
                                                    i in appsNow.indices && target in appsNow.indices
                                                ) {
                                                    val list = appsNow.toMutableList()
                                                    val item = list.removeAt(i)
                                                    list.add(target.coerceIn(0, list.size), item)
                                                    onReorderSection(openGroup.name, list.map { it.packageName })
                                                    haptic(HapticFeedbackConstants.CONTEXT_CLICK)
                                                }
                                                appDragFrom = null
                                                appDragOffset = Offset.Zero
                                                appDragHover = null
                                            },
                                            onDragCancel = { _ ->
                                                appDragFrom = null
                                                appDragOffset = Offset.Zero
                                                appDragHover = null
                                            },
                                            modifier = Modifier.weight(1f),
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
            title = { Text("Delete folder “${candidate.name}”?") },
            text = { Text("The folder is removed; its apps go back to automatic folders, and stay in the App Drawer if unclassified.") },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveSection(candidate.name)
                    removeCandidate = null
                }) { Text("Delete", color = ZuppColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { removeCandidate = null }) { Text("Cancel", color = ZuppColors.Muted) }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = ZuppColors.Panel,
            titleContentColor = ZuppColors.Text,
            textContentColor = ZuppColors.Muted,
            title = { Text("Reset folders to automatic?") },
            text = {
                Text(
                    "Custom folders, folder order, hidden folders and apps moved between " +
                        "folders are reset to the automatic grouping.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    onResetGroups()
                    haptic(HapticFeedbackConstants.CONTEXT_CLICK)
                }) { Text("Reset", color = ZuppColors.Accent) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = ZuppColors.Muted) }
            },
        )
    }
}

// Order strategy: apply the user's explicit folder order (unknown folders keep default order).
private fun orderGroups(
    groups: List<StockLayouts.AppGroup>,
    groupOrder: List<String>,
): List<StockLayouts.AppGroup> {
    if (groupOrder.isEmpty()) return groups
    val index = groupOrder.withIndex().associate { it.value to it.index }
    return groups.sortedWith(compareBy { index[it.name] ?: Int.MAX_VALUE })
}

// 12-folder cap: custom folders get priority; overflow folders are simply not shown (their apps
// stay in the App Drawer, and Reset restores defaults).
private fun cappedGroups(
    groups: List<StockLayouts.AppGroup>,
    customSections: List<String>,
): List<StockLayouts.AppGroup> {
    if (groups.size <= MAX_GROUPS) return groups
    val custom = groups.filter { it.name in customSections }
    val builtIn = groups.filter { it.name !in customSections }
    val room = (MAX_GROUPS - custom.size).coerceAtLeast(0)
    val keep = (builtIn.take(room) + custom).map { it.name }.toSet()
    return groups.filter { it.name in keep }
}

@Composable
private fun SmallChip(text: String, primary: Boolean = false, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (primary) ZuppColors.Ink else ZuppColors.Text,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (primary) ZuppColors.Accent else ZuppColors.PanelHi)
            .border(1.dp, if (primary) ZuppColors.Accent else ZuppColors.Stroke, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** iOS-style jiggle: small rotation oscillation with a per-item phase offset, only while active. */
@Composable
private fun rememberJiggleRotation(
    active: Boolean,
    phase: Int,
    amplitude: Float = 2f,
): State<Float> {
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
private fun GroupCard(
    group: StockLayouts.AppGroup,
    index: Int,
    themedIcons: Boolean,
    editMode: Boolean,
    showBadge: Boolean,
    badgeIsDelete: Boolean,
    draggable: Boolean,
    isDragging: Boolean,
    dragOffset: Offset,
    isDropTarget: Boolean,
    bounds: MutableMap<Int, Rect>,
    onClick: () -> Unit,
    onEnterEdit: () -> Unit,
    onBadge: () -> Unit,
    onDragStart: (Int) -> Unit,
    onDragMove: (Int, Offset) -> Unit,
    onPointerMoved: (Offset) -> Unit,
    onDragEnd: (Int, Boolean, Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val onClickLatest by rememberUpdatedState(onClick)
    val onEnterEditLatest by rememberUpdatedState(onEnterEdit)
    val jiggle = rememberJiggleRotation(active = editMode && !isDragging, phase = index)
    Box(
        modifier = modifier
            .zIndex(if (isDragging) 2f else 0f)
            .onGloballyPositioned { coords ->
                coordsRef[0] = coords
                bounds[index] = coords.boundsInRoot()
            }
            .then(
                when {
                    draggable -> Modifier.pointerInput(group.name, index, draggable) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // Claim the down so the pane-background "tap = done" detector ignores
                            // taps on cards.
                            down.consume()
                            val downRoot = coordsRef[0]?.localToRoot(down.position) ?: down.position
                            val slop = viewConfiguration.touchSlop
                            var total = Offset.Zero
                            var last = down.position
                            var moved = false
                            var consumedAtUp = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    consumedAtUp = true
                                    break
                                }
                                // The home gesture layer claimed this gesture (e.g. multi-touch).
                                if (change.isConsumed) break
                                if (!moved) {
                                    val d = change.position - down.position
                                    if (d.getDistance() > slop) {
                                        moved = true
                                        onDragStart(index)
                                    }
                                }
                                if (moved) {
                                    total += change.position - last
                                    change.consume()
                                    onDragMove(index, total)
                                    onPointerMoved(downRoot + total)
                                }
                                last = change.position
                                if (!change.pressed) {
                                    consumedAtUp = change.isConsumed
                                    break
                                }
                            }
                            when {
                                moved -> onDragEnd(index, true, total)
                                // A badge/button click consumed this pointer: not a card tap.
                                consumedAtUp -> Unit
                                else -> onClickLatest()
                            }
                        }
                    }
                    editMode -> Modifier.pointerInput(group.name, index, editMode) {
                        detectTapGestures(onTap = { onClickLatest() })
                    }
                    else -> Modifier.pointerInput(group.name, index, editMode) {
                        detectTapGestures(
                            onTap = { onClickLatest() },
                            onLongPress = { onEnterEditLatest() },
                        )
                    }
                }
            ),
    ) {
        // Inner content carries transform + jiggle so pointer coordinates on the outer Box never
        // feed back into the drag offset.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = if (isDragging) 0f else jiggle.value
                    translationX = if (isDragging) dragOffset.x else 0f
                    translationY = if (isDragging) dragOffset.y else 0f
                    scaleX = if (isDragging) 1.05f else 1f
                    scaleY = if (isDragging) 1.05f else 1f
                    alpha = if (isDragging) 0.95f else 1f
                }
                .then(
                    if (isDropTarget) {
                        Modifier.border(1.5.dp, ZuppColors.Accent, RoundedCornerShape(22.dp))
                    } else Modifier
                ),
        ) {
            GlassCard(
                modifier = Modifier.fillMaxSize(),
                onClick = null,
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
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-6).dp, y = (-6).dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(IosRemoveGray)
                    .border(1.5.dp, ZuppColors.Ink, CircleShape)
                    .clickable(onClick = onBadge)
                    .semantics {
                        role = Role.Button
                        contentDescription = if (badgeIsDelete) {
                            "Delete folder ${group.name}"
                        } else {
                            "Hide folder ${group.name}"
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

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
    editable: Boolean,
    canRemove: Boolean,
    isDragging: Boolean,
    dragOffset: Offset,
    isDropTarget: Boolean,
    onTap: () -> Unit,
    onRemove: () -> Unit,
    onDragStart: (Int) -> Unit,
    onDragMove: (Int, Offset) -> Unit,
    onDragEnd: (Int, Boolean, Offset) -> Unit,
    onDragCancel: (Int) -> Unit,
    onPointerMoved: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = app.label.trim().ifEmpty { app.packageName }
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val view = LocalView.current
    val tapLatest by rememberUpdatedState(onTap)
    // Once a long-press fires (drag/edit start), the release must not also count as a tap.
    val longPressed = remember { booleanArrayOf(false) }
    val jiggle = rememberJiggleRotation(active = editable && !isDragging, phase = index, amplitude = 1.5f)
    Box(
        modifier = modifier
            .height(100.dp)
            .zIndex(if (isDragging) 2f else 0f)
            .onGloballyPositioned { coords ->
                coordsRef[0] = coords
                bounds[index] = coords.boundsInRoot()
            }
            .pointerInput(app.key, index) {
                var total = Offset.Zero
                var moved = false
                var downRoot = Offset.Zero
                val slop = viewConfiguration.touchSlop
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        total = Offset.Zero
                        moved = false
                        longPressed[0] = true
                        downRoot = coordsRef[0]?.localToRoot(startOffset) ?: startOffset
                        try {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        } catch (_: RuntimeException) {
                        }
                        onDragStart(index)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        total += dragAmount
                        if (total.getDistance() > slop * 0.4f) moved = true
                        onDragMove(index, total)
                        onPointerMoved(downRoot + total)
                    },
                    onDragEnd = { onDragEnd(index, moved, total) },
                    onDragCancel = { onDragCancel(index) },
                )
            }
            .pointerInput(app.key, index) {
                detectTapGestures(
                    onPress = { longPressed[0] = false },
                    onTap = {
                        if (longPressed[0]) longPressed[0] = false else tapLatest()
                    },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = if (isDragging) 0f else jiggle.value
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
            contentAlignment = Alignment.Center,
        ) {
            Column(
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
        if (editable && canRemove) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 2.dp)
                    .size(28.dp)
                    .zIndex(3f)
                    .clip(CircleShape)
                    .background(IosRemoveGray)
                    .border(1.5.dp, ZuppColors.Ink, CircleShape)
                    .clickable(onClick = onRemove)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Remove $label from folder"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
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
        title = { Text("New folder") },
        text = {
            Column {
                Text("Create a folder, then open any folder and move apps into it.")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    singleLine = true,
                    placeholder = { Text("Folder name") },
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
