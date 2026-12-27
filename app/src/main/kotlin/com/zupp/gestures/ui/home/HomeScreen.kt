package com.zupp.gestures.ui.home


import android.text.format.DateFormat
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zupp.gestures.core.gesture.GestureView
import com.zupp.gestures.R
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.data.HomePage
import com.zupp.gestures.data.WallpaperBackdrop
import com.zupp.gestures.ui.common.displayTitle
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.theme.ZuppColors
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

/**
 * Home area. Pane model (left → right): Groups (pane 0) · Home (pane 1, always decluttered) ·
 * optional extra panes (2..pages.size). The App Drawer is a bottom-up overlay hosted by AppRoot.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    pages: List<HomePage>,
    apps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    sectionOverrides: Map<String, String>,
    customSections: List<String>,
    sectionOrder: Map<String, List<String>>,
    groupOrder: List<String>,
    hiddenSections: Set<String>,
    pane: Int,
    homeEditMode: Boolean,
    onExitHomeEdit: () -> Unit,
    onEnterHomeEdit: () -> Unit,
    onOpenHomeMenu: () -> Unit,
    gridCols: Int,
    gridRows: Int,
    onPaneChange: (Int) -> Unit,
    onAddPane: () -> Unit,
    onRemovePane: (Int) -> Unit,
    pagingEnabled: Boolean,
    onSetSection: (String, String?) -> Unit,
    onAddSection: (String) -> Unit,
    onRemoveSection: (String) -> Unit,
    onReorderSection: (String, List<String>) -> Unit,
    onReorderGroups: (List<String>) -> Unit,
    onHideSection: (String) -> Unit,
    onResetGroups: () -> Unit,
    onWorkspaceChange: (List<HomePage>) -> Unit,
    onOpenFolder: (HomePage, HomeItem.Folder) -> Unit,
    onRemoveWidget: (HomeItem.Widget) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onLongPressEmpty: () -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onOpenDrawer: () -> Unit,
    onEditDock: () -> Unit,
    onFixSetup: () -> Unit,
    onFixAccessibility: () -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onFolderSwipe: () -> Unit,
    onHomeGesture: (GestureId) -> Unit,
    onOpenSettings: () -> Unit,
    wallpaperEnabled: Boolean = false,
    wallpaperDim: Float = 0.4f,
    labelShadowStrength: Float = 0.8f,
    logoOnlyHome: Boolean = false,
    onLogoOnlyHomeChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val homeLabelShadowAlpha = if (wallpaperEnabled) {
        WallpaperBackdrop.shadowAlpha(labelShadowStrength)
    } else {
        0f
    }
    val currentGesture by rememberUpdatedState(onHomeGesture)
    val currentSettings by rememberUpdatedState(onOpenSettings)
    val currentLongPressEmpty by rememberUpdatedState(onLongPressEmpty)
    val currentPagingEnabled by rememberUpdatedState(pagingEnabled)
    val dragBridge = remember { PaneDragBridge() }
    // True while the strip is dragged or settling: drives gear / indicator fade.
    val motionState = remember { mutableStateOf(false) }
    var libraryEditMode by remember { mutableStateOf(false) }
    var librarySearchActive by remember { mutableStateOf(false) }
    var groupsSearchRequest by remember { mutableStateOf(0) }
    // Icon/folder up-swipes are extra bindings; when one is bound, leave upward swipes to them.
    val extraUpSwipeBound = state.boundGestures.containsKey(GestureId.ICON_SWIPE_UP) ||
        state.boundGestures.containsKey(GestureId.FOLDER_SWIPE)
    // Icon/folder down-swipes shadow the root SWIPE_DOWN: the layer commits at 20dp, before
    // IconGesture's 24dp, and double-fires with FOLDER_SWIPE's 16dp dispatch. Leave downward
    // swipes to them when bound.
    val extraDownSwipeBound = state.boundGestures.containsKey(GestureId.ICON_SWIPE_DOWN) ||
        state.boundGestures.containsKey(GestureId.FOLDER_SWIPE)
    // Collapse identical results when both the legacy GestureView and the pane-wide gesture
    // layer resolve the same lift.
    val gestureDedupe = remember { arrayOfNulls<Any>(2) }
    val gestureDispatch: (GestureId) -> Unit = { gesture ->
        val now = SystemClock.uptimeMillis()
        val previous = gestureDedupe[0] as? GestureId
        val previousAt = gestureDedupe[1] as? Long ?: 0L
        if (previous != gesture || now - previousAt > 250L) {
            gestureDedupe[0] = gesture
            gestureDedupe[1] = now
            currentGesture(gesture)
        }
    }

    // Accessibility: expose every bound home gesture as a custom action on the gesture surface.
    val gestureActions = remember(state.boundGestures) {
        state.boundGestures
            .filter { it.key.isHomeScreenGesture }
            .map { (gesture, spec) ->
                CustomAccessibilityAction("${gesture.title}: ${spec.displayTitle()}") {
                    currentGesture(gesture)
                    true
                }
            }
    }

    ZuppBackground(
        modifier.fillMaxSize().homeGestureLayer(
            pane = pane,
            allowGroupSwipeDown = !libraryEditMode && !librarySearchActive,
            allowHomeSwipeDown = !homeEditMode && !librarySearchActive && !extraDownSwipeBound,
            allowSwipeUp = !extraUpSwipeBound && !libraryEditMode && !librarySearchActive,
            allowDoubleTapSwipe = !libraryEditMode && !librarySearchActive,
            hapticsEnabled = state.hapticsEnabled,
            onGesture = gestureDispatch,
            onGroupsSwipeDown = { groupsSearchRequest++ },
        ),
        solidBlack = !wallpaperEnabled,
        wallpaperScrim = if (wallpaperEnabled) WallpaperBackdrop.coerceDim(wallpaperDim) else null,
    ) {
        // Keep the touch surface edge-to-edge. Only interactive controls intercept input.
        AndroidView(
            factory = { context ->
                GestureView(context).apply {
                    onGesture = gestureDispatch
                    onLongPress = { currentLongPressEmpty() }
                }
            },
            modifier = Modifier.fillMaxSize(),
            onReset = null,
            onRelease = { it.reset() },
            update = { view ->
                view.hapticsEnabled = state.hapticsEnabled
                view.pagingEnabled = currentPagingEnabled
                // The pane-wide gesture layer owns multi-touch and (unless an icon/folder
                // up-swipe is bound) SWIPE_UP on every pane.
                view.dispatchMultiTouch = false
                view.dispatchSwipeUp = extraUpSwipeBound
                view.onPaneDrag = if (currentPagingEnabled) {
                    { d ->
                        dragBridge.onDragStart()
                        dragBridge.onDrag(d)
                    }
                } else {
                    null
                }
                view.onPaneDragEnd = if (currentPagingEnabled) {
                    { d, v -> dragBridge.onDragEnd(d, v) }
                } else {
                    null
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                // systemBars + displayCutout only: safeDrawing also includes the IME in this
                // Compose version, which squeezed the whole home Column (workspace + dock)
                // above the keyboard whenever Spotlight search opened over Home.
                .systemBarsPadding()
                .displayCutoutPadding()
                .semantics {
                    contentDescription = "Home screen"
                    customActions = gestureActions
                }
                .focusable()
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(
                modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(),
            ) {
                val density = LocalDensity.current
                val scope = rememberCoroutineScope()
                val widthPx = constraints.maxWidth.toFloat()
                val paneCount = pages.size + 1
                val widthDp = with(density) { widthPx.toDp() }
                val offsetState = remember { mutableFloatStateOf(-pane.coerceIn(0, paneCount - 1) * widthPx) }
                // Plain (non-observed) drag state: dragging never recomposes the home subtree.
                val drag = remember { StripDragState() }

                // Programmatic pane changes (dots, chips and back) animate here.
                LaunchedEffect(pane, widthPx, paneCount) {
                    if (widthPx <= 0f) return@LaunchedEffect
                    if (drag.settlingTarget == pane) {
                        // Came from our own drag release; the momentum settle is already running.
                        drag.settlingTarget = null
                        return@LaunchedEffect
                    }
                    drag.settleJob?.cancel()
                    val targetPx = -pane.coerceIn(0, paneCount - 1) * widthPx
                    if (abs(offsetState.floatValue - targetPx) > 0.5f) {
                        drag.settleToken += 1
                        val token = drag.settleToken
                        motionState.value = true
                        drag.settleJob = launch {
                            try {
                                animate(
                                    initialValue = offsetState.floatValue,
                                    targetValue = targetPx,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                                ) { v, _ -> offsetState.floatValue = v }
                            } finally {
                                if (drag.settleToken == token && !drag.dragging) motionState.value = false
                            }
                        }
                    }
                }

                // Drag progress is sent as dx relative to the slop-crossing anchor, so the strip
                // starts moving exactly under the finger (no teleport on activation).
                val onDragStart: () -> Unit = {
                    if (pagingEnabled && !drag.dragging) {
                        drag.settleJob?.cancel()
                        drag.settleToken += 1
                        drag.dragging = true
                        motionState.value = true
                        drag.dragStartPx = offsetState.floatValue
                        drag.dragStartPane = (-drag.dragStartPx / widthPx.coerceAtLeast(1f))
                            .roundToInt().coerceIn(0, paneCount - 1)
                        drag.samples.clear()
                        drag.samples.addLast(SystemClock.uptimeMillis() to 0f)
                    }
                }
                val onDrag: (Float) -> Unit = { dxPx ->
                    if (pagingEnabled) {
                        if (!drag.dragging) onDragStart()
                        val now = SystemClock.uptimeMillis()
                        drag.samples.addLast(now to dxPx)
                        while (drag.samples.size > 2 && now - drag.samples.first().first > 120L) {
                            drag.samples.removeFirst()
                        }
                        val minPx = -(paneCount - 1) * widthPx
                        val raw = drag.dragStartPx + dxPx
                        offsetState.floatValue = when {
                            raw > 0f -> raw * 0.25f
                            raw < minPx -> minPx + (raw - minPx) * 0.25f
                            else -> raw
                        }
                    }
                }
                val onDragEnd: (Float, Float) -> Unit = { dxPx, _ ->
                    if (drag.dragging) {
                        drag.dragging = false
                        val safeW = widthPx.coerceAtLeast(1f)
                        val now = SystemClock.uptimeMillis()
                        val first = drag.samples.firstOrNull()
                        val last = drag.samples.lastOrNull()
                        var vx = 0f
                        if (first != null && last != null && last.first > first.first &&
                            now - last.first <= 80L
                        ) {
                            vx = (last.second - first.second) / (last.first - first.first) * 1000f
                        }
                        if (dxPx != 0f && ((vx > 0f) != (dxPx > 0f))) vx = 0f
                        // Content moving left (dx < 0) advances to the next pane.
                        val pageFloat = drag.dragStartPane - dxPx / safeW
                        val fling = abs(vx) >= 420f
                        val target = when {
                            fling && vx < 0f -> drag.dragStartPane + 1
                            fling && vx > 0f -> drag.dragStartPane - 1
                            else -> pageFloat.roundToInt()
                        }.coerceIn(0, paneCount - 1)
                        val targetPx = -target * safeW
                        drag.settleJob?.cancel()
                        drag.settleToken += 1
                        val token = drag.settleToken
                        drag.settlingTarget = target
                        motionState.value = true
                        if (target != pane) onPaneChange(target)
                        drag.settleJob = scope.launch {
                            try {
                                animate(
                                    initialValue = offsetState.floatValue,
                                    targetValue = targetPx,
                                    initialVelocity = vx,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 380f),
                                ) { v, _ -> offsetState.floatValue = v }
                            } finally {
                                if (drag.settleToken == token && !drag.dragging) motionState.value = false
                            }
                        }
                    }
                }

                dragBridge.onDragStart = onDragStart
                dragBridge.onDrag = onDrag
                dragBridge.onDragEnd = onDragEnd

                Box(Modifier.fillMaxSize().clipToBounds()) {
                    // wrapContentWidth(unbounded) lets the Row keep its full strip width without
                    // being clamped (and therefore centred) by the screen width.
                    Box(
                        modifier = Modifier
                            .wrapContentWidth(unbounded = true, align = Alignment.Start)
                            .fillMaxHeight(),
                    ) {
                        Row(
                            modifier = Modifier
                                .width(widthDp * paneCount.toFloat())
                                .fillMaxHeight()
                                // Draw-phase translation only: no relayout/recomposition per
                                // drag frame (layout offset would relayout 3 panes every frame).
                                .graphicsLayer { translationX = offsetState.floatValue },
                        ) {
                        // Slot 0: Groups (left-most pane).
                        Box(Modifier.width(widthDp).fillMaxHeight()) {
                            AppLibraryPage(
                                apps = apps,
                                overrides = sectionOverrides,
                                customSections = customSections,
                                sectionOrder = sectionOrder,
                                groupOrder = groupOrder,
                                hiddenSections = hiddenSections,
                                isCurrentPane = pane == 0,
                                searchRequest = groupsSearchRequest,
                                onEditModeChange = { libraryEditMode = it },
                                onSearchActiveChange = { librarySearchActive = it },
                                themedIcons = state.themedIcons,
                                onOpenApp = onOpenApp,
                                onSetSection = onSetSection,
                                onAddSection = onAddSection,
                                onRemoveSection = onRemoveSection,
                                onReorderSection = onReorderSection,
                                onReorderGroups = onReorderGroups,
                                onHideSection = onHideSection,
                                onResetGroups = onResetGroups,
                                onOpenSettings = currentSettings,
                                onPaneDrag = onDrag,
                                onPaneDragEnd = onDragEnd,
                                modifier = Modifier.fillMaxSize().padding(top = 4.dp),
                            )
                        }
                        // Slots 1..pages.size: Home + extra panes.
                        for (i in 1..pages.size) {
                            val pageIndex = i - 1
                            Box(Modifier.width(widthDp).fillMaxHeight()) {
                                // Clock removed: workspace fills the pane, padded to clear the gear.
                                Box(modifier = Modifier.fillMaxSize().padding(top = 68.dp)) {
                                        Workspace(
                                            pages = pages,
                                            appsByKey = appsByKey,
                                            badges = state.badges,
                                            showBadges = state.showBadges,
                                            themedIcons = state.themedIcons,
                                            hapticsEnabled = state.hapticsEnabled,
                                            pageIndex = pageIndex,
                                            gridCols = gridCols,
                                            gridRows = gridRows,
                                            editMode = homeEditMode && pane == pageIndex + 1,
                                            onExitEdit = onExitHomeEdit,
                                            onEnterEdit = onEnterHomeEdit,
                                            onPageIndexChange = {},
                                            onOpenApp = onOpenApp,
                                            onLongPressApp = onLongPressApp,
                                            onIconSwipe = onIconSwipe,
                                            onFolderSwipe = onFolderSwipe,
                                            onPaneDrag = onDrag,
                                            onPaneDragEnd = onDragEnd,
                                            onWorkspaceChange = onWorkspaceChange,
                                            onOpenFolder = onOpenFolder,
                                            onRemoveWidget = onRemoveWidget,
                                            wallpaperEnabled = wallpaperEnabled,
                                            labelShadowStrength = labelShadowStrength,
                                            logoOnlyHome = logoOnlyHome,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                }
                                // Gear lives inside the Home pane slot so it slides with the pane.
                                PaneGear(
                                    onClick = currentSettings,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 14.dp, end = 20.dp),
                                )
                                if (homeEditMode && pane == pageIndex + 1) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 14.dp, end = 84.dp),
                                        horizontalAlignment = Alignment.End,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "＋ Add",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZuppColors.Text,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(ZuppColors.PanelHi)
                                                    .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
                                                    .clickable(onClick = onOpenHomeMenu)
                                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = if (logoOnlyHome) "Show labels" else "Hide labels",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZuppColors.Text,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(ZuppColors.PanelHi)
                                                    .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
                                                    .clickable { onLogoOnlyHomeChange(!logoOnlyHome) }
                                                    .padding(horizontal = 11.dp, vertical = 6.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "Done",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ZuppColors.Ink,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(ZuppColors.Accent)
                                                    .clickable(onClick = onExitHomeEdit)
                                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Tap × to remove · hold & drag to move",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ZuppColors.Muted,
                                            textAlign = TextAlign.End,
                                            maxLines = 2,
                                            modifier = Modifier.width(170.dp),
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }

            // Bottom chrome (indicator + quick-launch dock) is shared by Groups and Home panes.
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (pane in 1..pages.size) {
                            PaneIndicator(
                                pane = pane,
                                pageCount = pages.size,
                                onPaneChange = onPaneChange,
                                onAddPane = onAddPane,
                                onRemovePane = onRemovePane,
                                draggingState = motionState,
                                labelShadowAlpha = homeLabelShadowAlpha,
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    if (state.dockVisible) {
                        HomeDock(
                            state,
                            onOpenApp,
                            onEditDock,
                            onIconSwipe,
                            onLongPress = onEnterHomeEdit,
                            labelShadowAlpha = homeLabelShadowAlpha,
                            showLabel = !logoOnlyHome,
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(ZuppColors.PanelHi)
                                    .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
                                    .clickable(onClick = onOpenDrawer)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = null,
                                    tint = ZuppColors.Text,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("Open apps", style = MaterialTheme.typography.labelMedium, color = ZuppColors.Text)
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Dock hidden · turn it on in Settings",
                                style = labelStyleWithShadow(
                                    MaterialTheme.typography.labelMedium,
                                    homeLabelShadowAlpha,
                                ),
                                color = ZuppColors.Muted,
                            )
                        }
                    }
                }
            }

        }
}

/** Plain drag bookkeeping for the pane strip (never read during composition). */
private class StripDragState {
    var dragging = false
    var dragStartPx = 0f
    var dragStartPane = 0
    var settleJob: Job? = null
    var settleToken = 0
    var settlingTarget: Int? = null
    val samples = ArrayDeque<Pair<Long, Float>>()
}

/** Bridges GestureView callbacks (created outside the strip) to the live drag controller. */
private class PaneDragBridge {
    var onDragStart: () -> Unit = {}
    var onDrag: (Float) -> Unit = {}
    var onDragEnd: (Float, Float) -> Unit = { _, _ -> }
}

/**
 * Thin position indicator for the interior panes (Home + extra panes). The leftmost Groups pane
 * has its own obvious UI, so the indicator is not shown there.
 */
@Composable
private fun PaneIndicator(
    pane: Int,
    pageCount: Int,
    onPaneChange: (Int) -> Unit,
    onAddPane: () -> Unit,
    onRemovePane: (Int) -> Unit,
    draggingState: State<Boolean>,
    labelShadowAlpha: Float = 0f,
) {
    val dragging = draggingState.value
    var editMode by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Dots always stay perfectly centred regardless of chips on either side.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            for (page in 0 until pageCount) {
                val selected = pane == page + 1
                val width by animateDpAsState(
                    targetValue = if (selected) 18.dp else 6.dp,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                    label = "paneDotWidth",
                )
                val color by animateColorAsState(
                    targetValue = if (selected) ZuppColors.Accent else ZuppColors.StrokeStrong,
                    animationSpec = tween(220),
                    label = "paneDotColor",
                )
                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 40.dp)
                        .clip(CircleShape)
                        .clickable { onPaneChange(page + 1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = width, height = 5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(color),
                    )
                }
            }
        }
        if (!dragging) {
            if (editMode) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PaneChip(text = "＋ Pane", onClick = onAddPane)
                    if (pageCount > 1) {
                        PaneChip(text = "Remove", onClick = { onRemovePane(pane - 1) })
                    }
                }
            }
            Text(
                text = if (editMode) "Done" else "Edit",
                style = labelStyleWithShadow(MaterialTheme.typography.labelMedium, labelShadowAlpha),
                color = ZuppColors.Muted,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .clip(RoundedCornerShape(50))
                    .clickable { editMode = !editMode }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun PaneChip(text: String, onClick: () -> Unit) {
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
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun HomeClockBlock(
    needsSetup: Boolean,
    needsAccessibility: Boolean,
    onFixSetup: () -> Unit,
    onFixAccessibility: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = remember(locale) {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        DateTimeFormatter.ofPattern(pattern, locale)
    }
    val dateFormat = remember(locale) {
        DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)
    }
    // Sample once for both lines across midnight, and recompose only on minute changes.
    val now by produceState(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)) {
        while (true) {
            delay(1_000L)
            value = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
        }
    }
    Column(modifier = modifier.padding(top = 14.dp)) {
        AnimatedContent(
            targetState = now.toLocalTime().format(timeFormat),
            transitionSpec = {
                (slideInVertically(tween(240)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    fadeOut(tween(120))
            },
            label = "clockMinute",
        ) { timeText ->
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Light,
                color = ZuppColors.Text,
                maxLines = 1,
            )
        }
        Text(
            text = now.toLocalDate().format(dateFormat),
            style = MaterialTheme.typography.bodyMedium,
            color = ZuppColors.Muted,
        )
        if (needsSetup) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ZuppColors.Accent.copy(alpha = 0.12f))
                    .border(1.dp, ZuppColors.Accent.copy(alpha = 0.40f), RoundedCornerShape(22.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Zupp isn't your home app yet",
                        style = MaterialTheme.typography.titleSmall,
                        color = ZuppColors.Text,
                    )
                    Text(
                        text = "Gestures only work while Zupp is your home screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuppColors.Muted,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ZuppColors.Accent)
                        .clickable(onClick = onFixSetup)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Set default",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZuppColors.OnAccent,
                        maxLines = 1,
                    )
                }
            }
        }
        if (needsAccessibility) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ZuppColors.Accent.copy(alpha = 0.12f))
                    .border(1.dp, ZuppColors.Accent.copy(alpha = 0.40f), RoundedCornerShape(22.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Gesture actions are off",
                        style = MaterialTheme.typography.titleSmall,
                        color = ZuppColors.Text,
                    )
                    Text(
                        text = "Turn on Accessibility for lock, recents, notifications and quick settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuppColors.Muted,
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ZuppColors.Accent)
                        .clickable(onClick = onFixAccessibility)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "Enable",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZuppColors.OnAccent,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Quick-launch dock: only app icons (no Apps folder logo); swipe up on Home opens the drawer. */
@Composable
private fun HomeDock(
    state: HomeState,
    onOpenApp: (AppInfo) -> Unit,
    onEditDock: () -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onLongPress: () -> Unit = {},
    labelShadowAlpha: Float = 0f,
    showLabel: Boolean = true,
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val tileSize = (maxWidth / 5 - 16.dp).coerceIn(1.dp, 56.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            state.dockApps.take(4).forEach { app ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AppTile(
                        app = app,
                        onTap = { onOpenApp(app) },
                        onSwipe = { onIconSwipe(it, app) },
                        onLongPress = onLongPress,
                        hapticsEnabled = state.hapticsEnabled,
                        tileSize = tileSize,
                        themedIcons = state.themedIcons,
                        showBadge = state.showBadges && (state.badges[app.packageName] ?: 0) > 0,
                        labelShadowAlpha = labelShadowAlpha,
                        showLabel = showLabel,
                    )
                }
            }
            if (state.dockApps.size < 4) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    DockAddTile(
                        label = if (state.dockApps.isEmpty()) "Pin apps" else "Add",
                        tileSize = tileSize,
                        onClick = onEditDock,
                        labelShadowAlpha = labelShadowAlpha,
                    )
                }
            }
        }
    }
}

/** Dashed "add" tile that opens the dock editor. */
@Composable
private fun DockAddTile(
    label: String,
    tileSize: Dp,
    onClick: () -> Unit,
    labelShadowAlpha: Float = 0f,
) {
    Column(
        modifier = Modifier
            .width(tileSize + 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Button
                contentDescription = "Pin apps in the dock"
            }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier.size(tileSize),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = ZuppColors.StrokeStrong,
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
                    ),
                )
            }
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = ZuppColors.Muted,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = label,
            style = labelStyleWithShadow(MaterialTheme.typography.labelMedium, labelShadowAlpha),
            color = ZuppColors.Muted,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** Subtle drop shadow on labels so they read over a bright wallpaper. */
private fun labelStyleWithShadow(base: TextStyle, shadowAlpha: Float): TextStyle =
    if (shadowAlpha > 0f) {
        base.copy(
            shadow = Shadow(
                color = Color.Black.copy(alpha = shadowAlpha.coerceIn(0f, 1f)),
                offset = Offset(0f, 2f),
                blurRadius = 10f,
            ),
        )
    } else {
        base
    }
