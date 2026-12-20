package com.zupp.gestures.ui.home


import android.text.format.DateFormat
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.PathEffect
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

/**
 * Home area. Pane model (left → right): Groups (pane 0) · Home (pane 1, always decluttered) ·
 * optional extra panes (2..pages.size) · App drawer (passed in as the strip's last slot).
 */
@Composable
fun HomeScreen(
    state: HomeState,
    pages: List<HomePage>,
    apps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    sectionOverrides: Map<String, String>,
    customSections: List<String>,
    pane: Int,
    onPaneChange: (Int) -> Unit,
    onAddPane: () -> Unit,
    onRemovePane: (Int) -> Unit,
    pagingEnabled: Boolean,
    onSetSection: (String, String?) -> Unit,
    onAddSection: (String) -> Unit,
    onRemoveSection: (String) -> Unit,
    onWorkspaceChange: (List<HomePage>) -> Unit,
    onOpenFolder: (HomePage, HomeItem.Folder) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onLongPressEmpty: () -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onOpenDrawer: () -> Unit,
    onEditDock: () -> Unit,
    onFixSetup: () -> Unit,
    onIconSwipe: (GestureId, AppInfo) -> Unit,
    onFolderSwipe: () -> Unit,
    onHomeGesture: (GestureId) -> Unit,
    onOpenSettings: () -> Unit,
    drawerContent: @Composable (
        onPaneDrag: (Float) -> Unit,
        onPaneDragEnd: (Float, Float) -> Unit,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentGesture by rememberUpdatedState(onHomeGesture)
    val currentSettings by rememberUpdatedState(onOpenSettings)
    val currentLongPressEmpty by rememberUpdatedState(onLongPressEmpty)
    val currentPagingEnabled by rememberUpdatedState(pagingEnabled)
    val dragBridge = remember { PaneDragBridge() }
    var dragging by remember { mutableStateOf(false) }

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

    ZuppBackground(modifier.fillMaxSize(), wallpaper = true) {
        // Keep the touch surface edge-to-edge. Only interactive controls intercept input.
        AndroidView(
            factory = { context ->
                GestureView(context).apply {
                    onGesture = { currentGesture(it) }
                    onLongPress = { currentLongPressEmpty() }
                }
            },
            modifier = Modifier.fillMaxSize(),
            onReset = null,
            onRelease = { it.reset() },
            update = { view ->
                view.hapticsEnabled = state.hapticsEnabled
                view.pagingEnabled = currentPagingEnabled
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
                .safeDrawingPadding()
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
                val paneCount = pages.size + 2
                val widthDp = with(density) { widthPx.toDp() }
                var offsetPx by remember {
                    mutableStateOf(-pane.coerceIn(0, paneCount - 1) * widthPx)
                }
                var dragStartPx by remember { mutableStateOf(0f) }
                // Smoothed velocity tracked here (children's single-frame velocity is noisy at lift).
                var lastDragDx by remember { mutableStateOf(0f) }
                var lastDragTime by remember { mutableStateOf(0L) }
                var dragStartTime by remember { mutableStateOf(0L) }
                var smoothedVelocity by remember { mutableStateOf(0f) }

                // Settle animation: also keyed on `dragging` so grabbing the strip cancels any
                // in-flight settle, and releasing without a pane change springs back here.
                LaunchedEffect(pane, widthPx, dragging) {
                    if (!dragging && widthPx > 0f) {
                        val target = -pane.coerceIn(0, paneCount - 1) * widthPx
                        if (kotlin.math.abs(offsetPx - target) > 0.5f) {
                            animate(
                                initialValue = offsetPx,
                                targetValue = target,
                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                            ) { v, _ -> offsetPx = v }
                        }
                    }
                }

                val onDragStart: () -> Unit = {
                    if (!dragging) {
                        dragging = true
                        dragStartPx = offsetPx
                        lastDragDx = 0f
                        lastDragTime = 0L
                        dragStartTime = android.os.SystemClock.uptimeMillis()
                        smoothedVelocity = 0f
                    }
                }
                val onDrag: (Float) -> Unit = { dxPx ->
                    val now = android.os.SystemClock.uptimeMillis()
                    if (!dragging) {
                        dragging = true
                        dragStartPx = offsetPx
                        lastDragDx = 0f
                        lastDragTime = now
                        dragStartTime = now
                        smoothedVelocity = 0f
                    } else {
                        val dt = now - lastDragTime
                        if (dt > 0L) {
                            val instant = (dxPx - lastDragDx) / dt * 1000f
                            smoothedVelocity = smoothedVelocity * 0.5f + instant * 0.5f
                            lastDragDx = dxPx
                            lastDragTime = now
                        }
                    }
                    val minPx = -(paneCount - 1) * widthPx
                    val raw = dragStartPx + dxPx
                    offsetPx = when {
                        raw > 0f -> raw * 0.25f
                        raw < minPx -> minPx + (raw - minPx) * 0.25f
                        else -> raw
                    }
                }
                val onDragEnd: (Float, Float) -> Unit = { dxPx, _ ->
                    if (dragging) {
                        dragging = false
                        val safeWidth = widthPx.coerceAtLeast(1f)
                        val pageFloat = -(dragStartPx + dxPx) / safeWidth
                        // Trust velocity that agrees with the drag direction. Prefer the smoothed
                        // frame velocity, fall back to the average over the whole drag (fast flicks
                        // often deliver only one or two move samples).
                        val elapsedMs = (android.os.SystemClock.uptimeMillis() - dragStartTime).coerceAtLeast(1L)
                        val avgVelocity = dxPx / elapsedMs * 1000f
                        val vx = when {
                            dxPx == 0f -> 0f
                            (smoothedVelocity > 0f) == (dxPx > 0f) && abs(smoothedVelocity) >= 900f -> smoothedVelocity
                            (avgVelocity > 0f) == (dxPx > 0f) -> avgVelocity
                            else -> 0f
                        }
                        val decided = when {
                            vx <= -900f -> ceil(pageFloat + 0.001f)
                            vx >= 900f -> floor(pageFloat - 0.001f)
                            else -> pageFloat.roundToInt().toFloat()
                        }
                        val target = decided.toInt().coerceIn(0, paneCount - 1)
                        // Setting dragging=false re-runs the settle LaunchedEffect: it snaps back
                        // when target == pane, or animates to the new pane after onPaneChange.
                        if (target != pane) onPaneChange(target)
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
                                .graphicsLayer { translationX = offsetPx },
                        ) {
                        // Slot 0: Groups (left-most pane).
                        Box(Modifier.width(widthDp).fillMaxHeight()) {
                            AppLibraryPage(
                                apps = apps,
                                overrides = sectionOverrides,
                                customSections = customSections,
                                themedIcons = state.themedIcons,
                                onOpenApp = onOpenApp,
                                onSetSection = onSetSection,
                                onAddSection = onAddSection,
                                onRemoveSection = onRemoveSection,
                                onPaneDrag = onDrag,
                                onPaneDragEnd = onDragEnd,
                                modifier = Modifier.fillMaxSize().padding(top = 4.dp),
                            )
                        }
                        // Slots 1..pages.size: Home + extra panes.
                        for (i in 1..pages.size) {
                            val pageIndex = i - 1
                            Box(Modifier.width(widthDp).fillMaxHeight()) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    HomeClockBlock(
                                        needsSetup = state.needsSetup,
                                        onFixSetup = onFixSetup,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                                    )
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 12.dp)) {
                                        Workspace(
                                            pages = pages,
                                            appsByKey = appsByKey,
                                            badges = state.badges,
                                            showBadges = state.showBadges,
                                            themedIcons = state.themedIcons,
                                            hapticsEnabled = state.hapticsEnabled,
                                            pageIndex = pageIndex,
                                            onPageIndexChange = {},
                                            onOpenApp = onOpenApp,
                                            onLongPressApp = onLongPressApp,
                                            onIconSwipe = onIconSwipe,
                                            onFolderSwipe = onFolderSwipe,
                                            onPaneDrag = onDrag,
                                            onPaneDragEnd = onDragEnd,
                                            onWorkspaceChange = onWorkspaceChange,
                                            onOpenFolder = onOpenFolder,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }
                            // Last slot: App Drawer.
                            Box(Modifier.width(widthDp).fillMaxHeight()) {
                                drawerContent(onDrag, onDragEnd)
                            }
                        }
                    }
                }
            }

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
                        dragging = dragging,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            if (state.dockVisible) {
                HomeDock(state, onOpenApp, onEditDock, onIconSwipe)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ZuppColors.PanelHi)
                            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
                            .clickable(onClick = onOpenDrawer)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = ZuppColors.Text,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Open apps", style = MaterialTheme.typography.labelLarge, color = ZuppColors.Text)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Dock hidden · turn it on in Settings",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZuppColors.Muted,
                    )
                }
            }
        }

        // Floating gear: no reserved top bar, sits over the top-right corner on every pane.
            Box(
                modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                contentAlignment = Alignment.TopEnd,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 10.dp, end = 16.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(ZuppColors.PanelHi)
                        .border(1.dp, ZuppColors.Stroke, CircleShape)
                        .clickable(onClick = currentSettings)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Zupp settings"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = ZuppColors.Text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
}

/** Bridges GestureView callbacks (created outside the strip) to the live drag controller. */
private class PaneDragBridge {
    var onDragStart: () -> Unit = {}
    var onDrag: (Float) -> Unit = {}
    var onDragEnd: (Float, Float) -> Unit = { _, _ -> }
}

/**
 * Thin position indicator for the interior panes (Home + extra panes). Leftmost Groups and
 * rightmost App drawer panes have their own obvious UI, so the indicator is not shown there.
 */
@Composable
private fun PaneIndicator(
    pane: Int,
    pageCount: Int,
    onPaneChange: (Int) -> Unit,
    onAddPane: () -> Unit,
    onRemovePane: (Int) -> Unit,
    dragging: Boolean = false,
) {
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
                style = MaterialTheme.typography.labelMedium,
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
    onFixSetup: () -> Unit,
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
    Column(modifier = modifier.padding(top = 16.dp)) {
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
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Set default",
                        style = MaterialTheme.typography.labelLarge,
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
                        hapticsEnabled = state.hapticsEnabled,
                        tileSize = tileSize,
                        themedIcons = state.themedIcons,
                        showBadge = state.showBadges && (state.badges[app.packageName] ?: 0) > 0,
                    )
                }
            }
            if (state.dockApps.size < 4) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    DockAddTile(
                        label = if (state.dockApps.isEmpty()) "Pin apps" else "Add",
                        tileSize = tileSize,
                        onClick = onEditDock,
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
            style = MaterialTheme.typography.labelMedium,
            color = ZuppColors.Muted,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}
