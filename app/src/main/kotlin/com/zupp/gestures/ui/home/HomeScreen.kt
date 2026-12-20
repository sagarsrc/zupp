package com.zupp.gestures.ui.home

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zupp.gestures.core.gesture.GestureView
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
import kotlinx.coroutines.delay

/**
 * Home area. Pane model (left → right): Groups (pane 0) · Home (pane 1, always decluttered) ·
 * optional extra panes (2..pages.size) · App drawer (rendered by AppRoot as the rightmost pane).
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
    onPaneSwipe: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentGesture by rememberUpdatedState(onHomeGesture)
    val currentSettings by rememberUpdatedState(onOpenSettings)
    val currentLongPressEmpty by rememberUpdatedState(onLongPressEmpty)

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
            update = { it.hapticsEnabled = state.hapticsEnabled },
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
                .padding(top = 8.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Wordmark doubles as a second, reachable settings entry.
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = currentSettings)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Zupp settings"
                        }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("ZUPP", style = MaterialTheme.typography.labelSmall, color = ZuppColors.Text)
                    Spacer(Modifier.width(8.dp))
                    Spacer(Modifier.size(6.dp).background(ZuppColors.Accent, CircleShape))
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ZuppColors.PanelHi)
                        .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
                        .clickable(onClick = currentSettings)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Open Zupp settings"
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = ZuppColors.Accent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.labelLarge,
                        color = ZuppColors.Text,
                    )
                }
            }

            AnimatedContent(
                targetState = pane,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState > initialState
                    if (forward) {
                        (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(140)))
                    } else {
                        (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(140)))
                    }
                },
                label = "homePane",
            ) { currentPane ->
                if (currentPane <= 0) {
                    // Left-most pane: app groups/sections with editable membership.
                    AppLibraryPage(
                        apps = apps,
                        overrides = sectionOverrides,
                        customSections = customSections,
                        themedIcons = state.themedIcons,
                        onOpenApp = onOpenApp,
                        onSetSection = onSetSection,
                        onAddSection = onAddSection,
                        onRemoveSection = onRemoveSection,
                        onGoHome = { onPaneChange(1) },
                        modifier = Modifier.fillMaxSize().padding(top = 4.dp),
                    )
                } else {
                    val pageIndex = (currentPane - 1).coerceIn(0, (pages.size - 1).coerceAtLeast(0))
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
                                onPageIndexChange = { onPaneChange(it + 1) },
                                onOpenApp = onOpenApp,
                                onLongPressApp = onLongPressApp,
                                onIconSwipe = onIconSwipe,
                                onFolderSwipe = onFolderSwipe,
                                onPaneSwipe = onPaneSwipe,
                                onWorkspaceChange = onWorkspaceChange,
                                onOpenFolder = onOpenFolder,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        PaneIndicator(
                            pane = currentPane,
                            pageCount = pages.size,
                            onPaneChange = onPaneChange,
                            onAddPane = onAddPane,
                            onRemovePane = onRemovePane,
                        )
                    }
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
    }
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
