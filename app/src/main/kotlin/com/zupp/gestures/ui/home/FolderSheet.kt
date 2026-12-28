package com.zupp.gestures.ui.home

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppRef
import com.zupp.gestures.data.HomeItem
import com.zupp.gestures.ui.theme.ZuppColors
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SheetLongPressMillis = 400L
private const val FolderAppsPerPage = 9
private val FolderModalMaxWidth = 340.dp
private val FolderModalMaxHeight = 460.dp
private val FolderGlassFill = Color(0x8010131A)
private val FolderGlassBorder = Color(0x40FFFFFF)
private val FolderGlassText = Color(0xFFF7F8FB)
private val FolderGlassMuted = Color(0xB3F7F8FB)
private val FolderGlassScrim = Color(0x4D080A0E)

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
    onMoveAppToHome: (AppRef, Offset) -> Unit = { _, _ -> },
    dropCellBounds: (Offset) -> Rect? = { null },
) {
    var showRename by remember { mutableStateOf(false) }
    var showRemove by remember { mutableStateOf(false) }
    var showAppPicker by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf(folder.name) }
    var draggingApp by remember { mutableStateOf<AppInfo?>(null) }
    var dragRootPosition by remember { mutableStateOf(Offset.Zero) }
    var folderBounds by remember { mutableStateOf<Rect?>(null) }
    var dragOutside by remember { mutableStateOf(false) }
    var folderMinimized by remember { mutableStateOf(false) }
    var dragOverKey by remember { mutableStateOf<String?>(null) }
    val tileRects = remember { mutableStateMapOf<String, Rect>() }

    val apps = remember(folder.apps, appsByKey) {
        folder.apps.distinctBy { it.key }.mapNotNull { appsByKey[it.key] }
    }
    val pageCount = maxOf(1, (apps.size + FolderAppsPerPage - 1) / FolderAppsPerPage)
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val baseScheme = MaterialTheme.colorScheme
    val folderAccent = if (ZuppColors.darkSurfaces) baseScheme.primary else baseScheme.inversePrimary
    val folderScheme = remember(baseScheme, folderAccent) {
        darkColorScheme(
            primary = folderAccent,
            onPrimary = Color(0xFF0B0F02),
            primaryContainer = Color.White.copy(alpha = 0.16f),
            onPrimaryContainer = FolderGlassText,
            secondary = folderAccent,
            onSecondary = Color(0xFF0B0F02),
            surface = Color(0xFF14171E),
            onSurface = FolderGlassText,
            surfaceVariant = Color(0xFF1A1E27),
            onSurfaceVariant = FolderGlassMuted,
            surfaceContainer = Color(0xFF161A22),
            surfaceContainerHigh = Color(0xFF1B1F28),
            surfaceContainerHighest = Color(0xFF222733),
            outline = Color(0x33FFFFFF),
            outlineVariant = Color(0x1FFFFFFF),
            scrim = Color(0xFF05060A),
            error = ZuppColors.Danger,
            onError = Color(0xFF2A0606),
        )
    }
    val hideForDrop = draggingApp != null && folderMinimized
    val dropTargetRect = if (hideForDrop) dropCellBounds(dragRootPosition) else null

    val currentOnDismiss by rememberUpdatedState(onDismiss)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            scrimAlpha = 0f,
            blurBehindRadius = if (hideForDrop) 0.dp else 38.dp,
        ),
    ) {
        MaterialTheme(
            colorScheme = folderScheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (hideForDrop) Color.Transparent else FolderGlassScrim)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            var isTap = true
                            do {
                                val event = awaitPointerEvent()
                                val touch = event.changes.firstOrNull { it.id == down.id }
                                if (event.changes.any { it.id != down.id && it.pressed } ||
                                    touch == null || touch.isConsumed ||
                                    (touch.position - down.position).getDistance() > viewConfiguration.touchSlop
                                ) {
                                    isTap = false
                                }
                                event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            if (isTap) currentOnDismiss()
                        }
                    }
                    .testTag("workspace-folder-modal-scrim"),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = FolderModalMaxWidth)
                            .fillMaxWidth()
                            .heightIn(max = FolderModalMaxHeight)
                            .graphicsLayer { alpha = if (hideForDrop) 0f else 1f }
                            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                            .onGloballyPositioned { folderBounds = it.boundsInRoot() }
                            .testTag("workspace-folder-modal-card"),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp),
                            shape = RoundedCornerShape(32.dp),
                            color = FolderGlassFill,
                            border = BorderStroke(1.dp, FolderGlassBorder),
                            shadowElevation = 0.dp,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 22.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = folder.name.ifBlank { "Folder" },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = FolderGlassText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Box {
                                    IconButton(onClick = { showOptions = true }) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = "Folder options",
                                            tint = FolderGlassMuted,
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showOptions,
                                        onDismissRequest = { showOptions = false },
                                        containerColor = Color(0xFF1B1F28),
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Manage apps", color = FolderGlassText) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = null,
                                                    tint = FolderGlassText,
                                                )
                                            },
                                            onClick = {
                                                showOptions = false
                                                showAppPicker = true
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Rename folder", color = FolderGlassText) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = null,
                                                    tint = FolderGlassText,
                                                )
                                            },
                                            onClick = {
                                                showOptions = false
                                                renameText = folder.name
                                                showRename = true
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Remove folder", color = ZuppColors.Danger) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = ZuppColors.Danger,
                                                )
                                            },
                                            onClick = {
                                                showOptions = false
                                                showRemove = true
                                            },
                                        )
                                    }
                                }
                                IconButton(onClick = onDismiss) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Close folder",
                                            tint = FolderGlassText,
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(38.dp),
                            color = FolderGlassFill,
                            border = BorderStroke(1.dp, FolderGlassBorder),
                            shadowElevation = 0.dp,
                        ) {
                            if (apps.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 32.dp, vertical = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                                ) {
                                    Text(
                                        text = "No apps yet",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = FolderGlassText,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = "Add apps to fill this folder.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = FolderGlassMuted,
                                        textAlign = TextAlign.Center,
                                    )
                                    FilledTonalButton(
                                        onClick = { showAppPicker = true },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = Color.White.copy(alpha = 0.16f),
                                            contentColor = FolderGlassText,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Manage apps")
                                    }
                                }
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(296.dp),
                                    ) { page ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 10.dp, vertical = 14.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp),
                                        ) {
                                            repeat(3) { row ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    repeat(3) { col ->
                                                        val appIndex = page * FolderAppsPerPage + row * 3 + col
                                                        val app = apps.getOrNull(appIndex)
                                                        Box(
                                                            modifier = Modifier.weight(1f),
                                                            contentAlignment = Alignment.TopCenter,
                                                        ) {
                                                            if (app != null) {
                                                                val label = app.label.takeIf { it.isNotBlank() }
                                                                    ?: app.packageName
                                                                var tileCoords by remember(app.key, folder.itemId) {
                                                                    mutableStateOf<LayoutCoordinates?>(null)
                                                                }
                                                                val dragHovered = draggingApp != null &&
                                                                    dragOverKey == app.key
                                                                Column(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .onGloballyPositioned {
                                                                            tileCoords = it
                                                                            tileRects[app.key] = it.boundsInRoot()
                                                                        }
                                                                        .sheetTileGestures(
                                                                            key = "${app.key}#${folder.itemId}",
                                                                            hapticsEnabled = true,
                                                                            onTap = { onOpenApp(app) },
                                                                            onSwipe = { gesture -> onIconSwipe(gesture, app) },
                                                                            onLongPress = { onLongPressApp(app) },
                                                                            onDragStart = { local ->
                                                                                val root = tileCoords?.localToRoot(local) ?: local
                                                                                draggingApp = app
                                                                                dragRootPosition = root
                                                                                val inside = folderBounds?.contains(root) == true
                                                                                dragOutside = !inside
                                                                                if (!inside) folderMinimized = true
                                                                                dragOverKey = if (!folderMinimized && inside) app.key else null
                                                                            },
                                                                            onDrag = { local ->
                                                                                val root = tileCoords?.localToRoot(local) ?: local
                                                                                dragRootPosition = root
                                                                                val inside = folderBounds?.contains(root) == true
                                                                                dragOutside = !inside
                                                                                if (!inside) folderMinimized = true
                                                                                dragOverKey = if (!folderMinimized && inside) {
                                                                                    tileRects.entries.firstOrNull { (_, rect) ->
                                                                                        rect.contains(root)
                                                                                    }?.key
                                                                                } else {
                                                                                    null
                                                                                }
                                                                            },
                                                                            onDragEnd = { local ->
                                                                                val root = tileCoords?.localToRoot(local) ?: local
                                                                                val inside = folderBounds?.contains(root) == true
                                                                                val dragged = draggingApp
                                                                                val targetKey = dragOverKey
                                                                                val minimize = folderMinimized || !inside
                                                                                draggingApp = null
                                                                                dragOutside = false
                                                                                folderMinimized = false
                                                                                dragOverKey = null
                                                                                if (minimize && dragged != null) {
                                                                                    onMoveAppToHome(dragged.ref, root)
                                                                                    onDismiss()
                                                                                } else if (dragged != null &&
                                                                                    targetKey != null && targetKey != dragged.key
                                                                                ) {
                                                                                    val from = folder.apps.indexOfFirst {
                                                                                        it.key == dragged.ref.key
                                                                                    }
                                                                                    val to = folder.apps.indexOfFirst { it.key == targetKey }
                                                                                    if (from >= 0 && to >= 0 && from != to) {
                                                                                        val next = folder.apps.toMutableList()
                                                                                        val moved = next.removeAt(from)
                                                                                        next.add(to.coerceIn(0, next.size), moved)
                                                                                        onChangeApps(next)
                                                                                    }
                                                                                }
                                                                            },
                                                                        )
                                                                        .clip(RoundedCornerShape(22.dp))
                                                                        .background(
                                                                            if (dragHovered) {
                                                                                Color.White.copy(alpha = 0.16f)
                                                                            } else {
                                                                                Color.Transparent
                                                                            },
                                                                        )
                                                                        .border(
                                                                            1.dp,
                                                                            if (dragHovered) {
                                                                                Color.White.copy(alpha = 0.55f)
                                                                            } else {
                                                                                Color.Transparent
                                                                            },
                                                                            RoundedCornerShape(22.dp),
                                                                        )
                                                                        .padding(vertical = 4.dp),
                                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                                ) {
                                                                    WorkspaceIcon(
                                                                        app = app,
                                                                        label = label,
                                                                        themedIcons = themedIcons,
                                                                        badge = badges[app.packageName] ?: 0,
                                                                        showBadge = showBadges,
                                                                        size = 60.dp,
                                                                        tintColor = FolderGlassText,
                                                                        fallbackBackground = Color(0x33101319),
                                                                        fallbackTextColor = FolderGlassText,
                                                                        badgeColor = folderAccent,
                                                                        badgeBorderColor = Color(0xFF14171E),
                                                                    )
                                                                    Text(
                                                                        text = label,
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        color = FolderGlassText,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        textAlign = TextAlign.Center,
                                                                        modifier = Modifier.fillMaxWidth(),
                                                                    )
                                                                }
                                                            } else {
                                                                Spacer(Modifier.height(80.dp))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (pageCount > 1) {
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.CenterHorizontally)
                                                .padding(top = 2.dp, bottom = 14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            repeat(pageCount) { page ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (pagerState.currentPage == page) {
                                                                FolderGlassText
                                                            } else {
                                                                FolderGlassText.copy(alpha = 0.35f)
                                                            },
                                                        ),
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.height(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                if (dropTargetRect != null) {
                    val density = LocalDensity.current
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    dropTargetRect.left.roundToInt(),
                                    dropTargetRect.top.roundToInt(),
                                )
                            }
                            .size(
                                width = with(density) { dropTargetRect.width.toDp() },
                                height = with(density) { dropTargetRect.height.toDp() },
                            )
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(2.dp, Color.White.copy(alpha = 0.78f), RoundedCornerShape(24.dp)),
                    )
                }
                val dragged = draggingApp
                if (dragged != null) {
                    val label = dragged.label.takeIf { it.isNotBlank() } ?: dragged.packageName
                    val density = LocalDensity.current
                    val halfPx = with(density) { 30.dp.toPx() }
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    (dragRootPosition.x - halfPx).roundToInt(),
                                    (dragRootPosition.y - halfPx).roundToInt(),
                                )
                            }
                            .graphicsLayer {
                                scaleX = 1.06f
                                scaleY = 1.06f
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        WorkspaceIcon(
                            app = dragged,
                            label = label,
                            themedIcons = themedIcons,
                            badge = badges[dragged.packageName] ?: 0,
                            showBadge = showBadges,
                            size = 60.dp,
                            tintColor = FolderGlassText,
                            fallbackBackground = Color(0x33101319),
                            fallbackTextColor = FolderGlassText,
                            badgeColor = folderAccent,
                            badgeBorderColor = Color(0xFF14171E),
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = FolderGlassText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 92.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xCC10131A))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(top = 8.dp)
                            .then(
                                if (folderMinimized) Modifier.testTag("workspace-folder-minimized") else Modifier,
                            ),
                        shape = RoundedCornerShape(50),
                        color = Color(0xCC10131A),
                        border = BorderStroke(
                            1.dp,
                            if (folderMinimized || dragOutside) {
                                Color.White.copy(alpha = 0.65f)
                            } else {
                                FolderGlassBorder
                            },
                        ),
                        shadowElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (folderMinimized) Icons.Rounded.Folder else Icons.Rounded.Home,
                                contentDescription = null,
                                tint = FolderGlassText,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = when {
                                    folderMinimized -> "${folder.name.ifBlank { "Folder" }} minimized · drop on Home"
                                    dragOutside -> "Release to move to Home"
                                    else -> "Drag out to move to Home"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = FolderGlassText,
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
            title = "Manage apps in $folderName",
            selectedHint = "Tap to add or remove · ${folder.apps.size} in this folder",
            selectedContentDescription = "In this folder",
            onToggle = { app ->
                val inFolder = folder.apps.any { it.key == app.key }
                val next = if (inFolder) {
                    folder.apps.filterNot { it.key == app.key }
                } else {
                    (folder.apps.filterNot { it.key == app.key } + app.ref).distinctBy { it.key }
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
private fun Modifier.sheetTileGestures(
    key: Any,
    hapticsEnabled: Boolean,
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    onLongPress: () -> Unit,
    onDragStart: (Offset) -> Unit = {},
    onDrag: (Offset) -> Unit = {},
    onDragEnd: (Offset) -> Unit = {},
): Modifier {
    val view = LocalView.current
    val tapState = rememberUpdatedState(onTap)
    val swipeState = rememberUpdatedState(onSwipe)
    val longPressState = rememberUpdatedState(onLongPress)
    val dragStartState = rememberUpdatedState(onDragStart)
    val dragMoveState = rememberUpdatedState(onDrag)
    val dragEndState = rememberUpdatedState(onDragEnd)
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
            var finished = false
            var longPressed = false
            var timedOut = false
            var dragging = false
            var remaining = SheetLongPressMillis
            val dragStartPx = 8.dp.toPx()
            while (true) {
                val event = if (!finished && !timedOut) {
                    withTimeoutOrNull(remaining) { awaitPointerEvent() }
                } else {
                    awaitPointerEvent()
                }
                if (event == null) {
                    if (!timedOut && !finished) {
                        timedOut = true
                        longPressed = true
                        feedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                    continue
                }
                val change = event.changes.firstOrNull { it.id == down.id }
                    ?: event.changes.firstOrNull()
                if (change == null) break
                val delta = change.position - down.position
                if (!change.pressed) {
                    if (dragging) {
                        event.changes.forEach { it.consume() }
                        dragEndState.value(change.position)
                    } else if (longPressed && !finished) {
                        event.changes.forEach { it.consume() }
                        longPressState.value()
                    } else if (!finished) {
                        val elapsed = change.uptimeMillis - down.uptimeMillis
                        val isSwipe = abs(delta.y) >= swipePx && abs(delta.y) > abs(delta.x)
                        if (isSwipe) {
                            feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            swipeState.value(
                                if (delta.y < 0) GestureId.ICON_SWIPE_UP
                                else GestureId.ICON_SWIPE_DOWN
                            )
                        } else if (delta.getDistance() < slop && elapsed < SheetLongPressMillis &&
                            !change.isConsumed
                        ) {
                            tapState.value()
                        }
                    }
                    break
                }
                if (!finished) {
                    if (timedOut) {
                        if (delta.getDistance() >= dragStartPx) {
                            if (!dragging) {
                                dragging = true
                                dragStartState.value(down.position)
                            }
                            event.changes.forEach { it.consume() }
                            dragMoveState.value(change.position)
                        }
                    } else {
                        val elapsed = change.uptimeMillis - down.uptimeMillis
                        remaining = (SheetLongPressMillis - elapsed).coerceAtLeast(0L)
                        val isVerticalSwipe = abs(delta.y) >= swipePx && abs(delta.y) > abs(delta.x)
                        val isHorizontalMove = abs(delta.x) >= slop && abs(delta.x) > abs(delta.y)
                        if (isVerticalSwipe) {
                            finished = true
                            event.changes.forEach { it.consume() }
                            feedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            swipeState.value(
                                if (delta.y < 0) GestureId.ICON_SWIPE_UP
                                else GestureId.ICON_SWIPE_DOWN
                            )
                        } else if (change.isConsumed || isHorizontalMove) {
                            // Leave horizontal movement to the folder pager.
                            finished = true
                        }
                    }
                }
            }
        }
    }
}
