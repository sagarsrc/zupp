package com.zupp.gestures.ui.drawer

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppRanking
import com.zupp.gestures.data.AppUsage
import com.zupp.gestures.data.fuzzyMatchScore
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.GlassIconButton
import com.zupp.gestures.ui.components.SectionLabel
import com.zupp.gestures.ui.components.ZuppChip
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.home.PaneGear
import com.zupp.gestures.ui.theme.ZuppColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

// Touch width of the A–Z rail strip; also the gutter the pull-down search
// gesture ignores so rail touches never open search.
private val RailTouchWidth = 56.dp

private val DrawerTileCorner = RoundedCornerShape(16.dp)
private const val TOP_APPS_LIMIT = 4

/** One row in the flattened grid model: either a letter header or an app cell. */
private sealed interface DrawerItem {
    data object TopHeader : DrawerItem
    data class TopApp(val app: AppInfo) : DrawerItem
    data class Header(val letter: String) : DrawerItem
    data class App(val app: AppInfo) : DrawerItem
}

private data class DrawerIndex(
    val items: List<DrawerItem>,
    val letters: List<String>,
    val headerIndex: Map<String, Int>,
    /** Section letter for every item index (headers and apps) — drives the scroll hint. */
    val letterAtItem: List<String?>,
)

private fun displayLabel(app: AppInfo): String =
    app.label.trim().ifEmpty { app.packageName.ifBlank { app.activityName } }

private fun letterFor(app: AppInfo): String {
    val first = displayLabel(app).firstOrNull()
    return if (first != null && first.isLetter()) first.uppercaseChar().toString() else "#"
}

private fun buildIndex(apps: List<AppInfo>): DrawerIndex {
    val comparator = Comparator<String> { a, b ->
        val ra = if (a == "#") 1 else 0
        val rb = if (b == "#") 1 else 0
        if (ra != rb) ra.compareTo(rb) else a.compareTo(b)
    }
    val grouped = apps.distinctBy { it.key }
        .groupBy { letterFor(it) }
        .toSortedMap(comparator)

    val items = ArrayList<DrawerItem>()
    val letterAtItem = ArrayList<String?>()
    val headerIndex = LinkedHashMap<String, Int>()
    grouped.forEach { (letter, list) ->
        headerIndex[letter] = items.size
        items += DrawerItem.Header(letter)
        letterAtItem += letter
        list.sortedBy { displayLabel(it).lowercase() }.forEach {
            items += DrawerItem.App(it)
            letterAtItem += letter
        }
    }
    return DrawerIndex(
        items = items,
        letters = headerIndex.keys.toList(),
        headerIndex = headerIndex,
        letterAtItem = letterAtItem,
    )
}

/**
 * App drawer with a search pill, alphabetically sectioned 4-column app grid and side index rail.
 * It can be embedded in a pane or hosted as a full-screen bottom-up overlay via [onClose].
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppDrawer(
    apps: List<AppInfo>,
    usage: Map<String, AppUsage>,
    isCurrentPane: Boolean = true,
    fallbackKeys: List<String>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    startSearch: Boolean = false,
    onOpenSettings: () -> Unit,
    onUninstallApp: (AppInfo) -> Unit = {},
    onClose: (() -> Unit)? = null,
    backgroundColor: Color = Color.Black,
    onPaneDrag: (Float) -> Unit = {},
    onPaneDragEnd: (Float, Float) -> Unit = { _, _ -> },
    onDragOutStart: ((AppInfo, Offset) -> Unit)? = null,
    onDragOutMove: ((Offset) -> Unit)? = null,
    onDragOutEnd: ((AppInfo, Offset) -> Unit)? = null,
    onDragOutCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val snapshot = apps.toList()
    val index = remember(snapshot) { buildIndex(snapshot) }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    // Pressing Back while the keyboard is shown is consumed by the IME; close search in the
    // same gesture so leaving search never needs three Back presses.
    val imeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(false) }
    var keepSearchOnImeHide by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (wasImeVisible && !imeVisible && searchActive) {
            if (keepSearchOnImeHide) keepSearchOnImeHide = false else searchActive = false
        }
        wasImeVisible = imeVisible
    }
    val searchFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val trimmedQuery = searchQuery.trim()
    val searching = searchActive && trimmedQuery.isNotEmpty()
    val matchedApps = remember(snapshot, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            snapshot.mapNotNull { app ->
                val score = fuzzyMatchScore(trimmedQuery, displayLabel(app))
                    ?: fuzzyMatchScore(trimmedQuery, app.packageName)
                score?.let { app to it }
            }.sortedWith(compareBy({ it.second }, { displayLabel(it.first).lowercase() }))
                .map { it.first }
        }
    }
    // Mixed LRU + most-used ranking, recomputed when usage changes and when the drawer opens.
    // Always a full row of 4: unused slots are filled with dock apps, then the start of the A–Z list.
    val topApps = remember(snapshot, usage, isCurrentPane, fallbackKeys) {
        val byKey = snapshot.associateBy { it.key }
        val picked = LinkedHashSet<String>()
        AppRanking.rank(
            keys = snapshot.map { it.key },
            usage = usage,
            nowMs = System.currentTimeMillis(),
            limit = TOP_APPS_LIMIT,
        ).forEach { key -> if (key in byKey) picked += key }
        fallbackKeys.forEach { key ->
            if (picked.size < TOP_APPS_LIMIT && key in byKey) picked += key
        }
        snapshot.forEach { app ->
            if (picked.size < TOP_APPS_LIMIT) picked += app.key
        }
        picked.take(TOP_APPS_LIMIT).mapNotNull { byKey[it] }
    }
    val displayItems = remember(index, topApps) {
        if (topApps.isEmpty()) {
            index.items
        } else {
            buildList(index.items.size + topApps.size + 1) {
                add(DrawerItem.TopHeader)
                topApps.forEach { add(DrawerItem.TopApp(it)) }
                addAll(index.items)
            }
        }
    }
    val topOffset = if (topApps.isEmpty()) 0 else 1 + topApps.size
    val displayHeaderIndex = remember(index, topOffset) {
        if (topOffset == 0) index.headerIndex
        else index.headerIndex.mapValues { it.value + topOffset }
    }
    val displayLetterAtItem = remember(index, topApps, topOffset) {
        if (topOffset == 0) index.letterAtItem
        else List<String?>(topOffset) { null } + index.letterAtItem
    }
    val badgeMap = remember(badges) { badges.toMap() }
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    LaunchedEffect(isCurrentPane, startSearch) {
        if (isCurrentPane && startSearch) searchActive = true
    }
    LaunchedEffect(isCurrentPane) {
        if (!isCurrentPane) {
            searchActive = false
            searchQuery = ""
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
    LaunchedEffect(searching) {
        if (isCurrentPane) gridState.scrollToItem(0)
    }
    BackHandler(enabled = isCurrentPane && onClose != null && !searchActive) {
        onClose?.invoke()
    }
    BackHandler(enabled = isCurrentPane && searchActive) {
        searchActive = false
    }
    // Letter currently at the top of the grid (for the scroll hint while browsing).
    val currentLetter by remember(index, displayLetterAtItem, gridState) {
        derivedStateOf {
            val i = gridState.firstVisibleItemIndex
            val list = displayLetterAtItem
            list.getOrNull(i.coerceIn(0, (list.size - 1).coerceAtLeast(0)))
        }
    }
    var railActive by remember(index) { mutableStateOf<String?>(null) }
    var scrollBubble by remember(index) { mutableStateOf<String?>(null) }
    val railJumpJob = remember { arrayOfNulls<Job>(1) }
    LaunchedEffect(currentLetter, gridState.isScrollInProgress, railActive) {
        if (railActive != null) {
            scrollBubble = null
            return@LaunchedEffect
        }
        if (gridState.isScrollInProgress) {
            scrollBubble = currentLetter
        } else {
            delay(450)
            if (!gridState.isScrollInProgress && railActive == null) scrollBubble = null
        }
    }
    val bubbleLetter = railActive ?: scrollBubble
    val dragLatest by rememberUpdatedState(onPaneDrag)
    val dragEndLatest by rememberUpdatedState(onPaneDragEnd)
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .onGloballyPositioned { coord -> coordsRef[0] = coord }
            // Forward live horizontal drags to the pane strip; vertical drags bail so the
            // A–Z grid scrolls normally.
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
                                    anchorDx = dx
                                } else if (abs(dy) > slop) {
                                    break // vertical drag: leave it to the grid / pull-down search
                                }
                            }
                            if (tracking) {
                                lastRel = dx - anchorDx
                                change.consume()
                                if (change.pressed) {
                                    dragLatest(lastRel)
                                } else {
                                    ended = true
                                    dragEndLatest(lastRel, 0f)
                                    break
                                }
                            } else if (!change.pressed) {
                                break
                            }
                        }
                    } finally {
                        if (tracking && !ended) dragEndLatest(lastRel, 0f)
                    }
                }
            }
            // Swipe down at the top of the drawer opens the inline search (same gesture as
            // swipe down on the Groups pane).
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val startedAtTop =
                        gridState.firstVisibleItemIndex == 0 &&
                        gridState.firstVisibleItemScrollOffset == 0
                    // Touches on the A–Z rail must scrub letters, never trigger pull-down search.
                    val nearRail = down.position.x >= size.width - RailTouchWidth.toPx()
                    val slop = viewConfiguration.touchSlop
                    val trigger = 56.dp.toPx()
                    var tracking = false
                    var aborted = !startedAtTop || nearRail
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change != null) {
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!tracking && !aborted) {
                                if (abs(dy) > slop && abs(dy) > abs(dx) * 1.2f && dy > 0f) {
                                    tracking = true
                                } else if (abs(dx) > slop || (abs(dy) > slop && dy < 0f)) {
                                    aborted = true
                                }
                            }
                            if (!change.pressed) {
                                if (!aborted && tracking && dy >= trigger) searchActive = true
                                tracking = false
                                aborted = true
                            }
                        }
                        if (event.changes.none { it.pressed }) break
                    }
                }
            },
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 6.dp, bottom = 12.dp)) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 6.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ZuppColors.Muted.copy(alpha = 0.45f)),
                )
                // Search pill / inline search field and close share one row: 20dp gutter.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (searchActive) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(26.dp))
                                .background(ZuppColors.Panel)
                                .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(26.dp))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = ZuppColors.Muted,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search apps",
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
                        GlassIconButton(
                            icon = Icons.Rounded.Close,
                            onClick = { searchActive = false },
                            contentDescription = "Close search",
                        )
                    } else {
                        SearchPill(
                            onSearch = { searchActive = true },
                            modifier = Modifier.weight(1f),
                        )
                        if (onClose != null) {
                            GlassIconButton(
                                icon = Icons.Rounded.Close,
                                onClick = { onClose() },
                                contentDescription = "Close app drawer",
                            )
                        }
                    }
                }

                if (searching) {
                    if (matchedApps.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState(
                                title = "No apps match “$trimmedQuery”",
                                body = "Try a different app name.",
                                icon = Icons.Rounded.Search,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 28.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(
                                items = matchedApps,
                                key = { app -> "search:${app.key}" },
                            ) { app ->
                                DrawerAppCell(
                                    app = app,
                                    showBadge = showBadges && (badgeMap[app.packageName] ?: 0) > 0,
                                    themedIcons = themedIcons,
                                    onOpenApp = onOpenApp,
                                    onLongPressApp = onLongPressApp,
                                    onDragOutStart = onDragOutStart,
                                    onDragOutMove = onDragOutMove,
                                    onDragOutEnd = onDragOutEnd,
                                    onDragOutCancel = onDragOutCancel,
                                )
                            }
                        }
                    }
                } else if (index.items.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            title = "No apps found",
                            body = "No launchable apps are available on this device.",
                            icon = Icons.Rounded.Apps,
                        )
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 54.dp,
                                top = 4.dp,
                                bottom = 28.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(
                                items = displayItems,
                                key = { item ->
                                    when (item) {
                                        DrawerItem.TopHeader -> "top_header"
                                        is DrawerItem.TopApp -> "top:${item.app.key}"
                                        is DrawerItem.Header -> "header:${item.letter}"
                                        is DrawerItem.App -> "app:${item.app.key}"
                                    }
                                },
                                span = { item ->
                                    if (item is DrawerItem.Header || item is DrawerItem.TopHeader) {
                                        GridItemSpan(maxLineSpan)
                                    } else {
                                        GridItemSpan(1)
                                    }
                                },
                            ) { item ->
                                when (item) {
                                    DrawerItem.TopHeader -> SectionLabel(
                                        text = "Top apps",
                                        modifier = Modifier.padding(start = 2.dp, top = 8.dp, bottom = 2.dp),
                                    )
                                    is DrawerItem.TopApp -> DrawerAppCell(
                                        app = item.app,
                                        showBadge = showBadges && (badgeMap[item.app.packageName] ?: 0) > 0,
                                        themedIcons = themedIcons,
                                        onOpenApp = onOpenApp,
                                        onLongPressApp = onLongPressApp,
                                        onDragOutStart = onDragOutStart,
                                        onDragOutMove = onDragOutMove,
                                        onDragOutEnd = onDragOutEnd,
                                        onDragOutCancel = onDragOutCancel,
                                    )
                                    is DrawerItem.Header -> Text(
                                        text = item.letter,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            letterSpacing = 0.6.sp,
                                        ),
                                        color = ZuppColors.Muted,
                                        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 2.dp),
                                    )
                                    is DrawerItem.App -> DrawerAppCell(
                                        app = item.app,
                                        showBadge = showBadges && (badgeMap[item.app.packageName] ?: 0) > 0,
                                        themedIcons = themedIcons,
                                        onOpenApp = onOpenApp,
                                        onLongPressApp = onLongPressApp,
                                        onDragOutStart = onDragOutStart,
                                        onDragOutMove = onDragOutMove,
                                        onDragOutEnd = onDragOutEnd,
                                        onDragOutCancel = onDragOutCancel,
                                    )
                                }
                            }
                        }

                        if (index.letters.size > 1) {
                            AlphabetRail(
                                letters = index.letters,
                                currentLetter = currentLetter,
                                onActiveChange = { railActive = it },
                                onJump = { letter ->
                                    displayHeaderIndex[letter]?.let { target ->
                                        // One in-flight jump: cancel the previous scrollToItem so
                                        // rapid letter changes don't queue overlapping scrolls.
                                        railJumpJob[0]?.cancel()
                                        railJumpJob[0] = scope.launch {
                                            gridState.scrollToItem(target)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .padding(vertical = 8.dp),
                            )
                        }

                        // Big letter hint while scrolling or scrubbing the alphabet rail.
                        val hint = bubbleLetter
                        if (hint != null) {
                            ScrollLetterHint(
                                letter = hint,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 72.dp),
                            )
                        }
                    }
                }
            }
    }
}

@Composable
private fun SearchPill(
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "searchPillPress",
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(26.dp))
            .background(ZuppColors.Panel)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onSearch,
            )
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = ZuppColors.Muted,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Search apps",
            style = MaterialTheme.typography.bodyMedium,
            color = ZuppColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DrawerAppCell(
    app: AppInfo,
    showBadge: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onDragOutStart: ((AppInfo, Offset) -> Unit)? = null,
    onDragOutMove: ((Offset) -> Unit)? = null,
    onDragOutEnd: ((AppInfo, Offset) -> Unit)? = null,
    onDragOutCancel: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val label = displayLabel(app)
    val pressed = remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed.value) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 800f),
        label = "drawerCellPress",
    )
    Box(contentAlignment = Alignment.Center) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(DrawerTileCorner)
                .then(
                    Modifier.drawerCellGestures(
                        app = app,
                        label = label,
                        onTap = { onOpenApp(app) },
                        onLongPress = { onLongPressApp(app) },
                        onDragStart = onDragOutStart,
                        onDragMove = onDragOutMove,
                        onDragEnd = onDragOutEnd,
                        onDragCancel = onDragOutCancel,
                        onPressChanged = { pressed.value = it },
                    )
                )
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            DrawerAppIcon(
                app = app,
                label = label,
                themedIcons = themedIcons,
                showBadge = showBadge,
                size = 54.dp,
                corner = 16.dp,
                fontSize = 21.sp,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = ZuppColors.Text,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Tap opens the app, stationary long-press opens the app options sheet, and holding then dragging
 * hands the icon to the Home drop overlay. Movement before the long-press threshold is left
 * unconsumed so the grid still scrolls normally.
 */
@Composable
private fun Modifier.drawerCellGestures(
    app: AppInfo,
    label: String,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDragStart: ((AppInfo, Offset) -> Unit)?,
    onDragMove: ((Offset) -> Unit)?,
    onDragEnd: ((AppInfo, Offset) -> Unit)?,
    onDragCancel: (() -> Unit)?,
    onPressChanged: (Boolean) -> Unit,
): Modifier {
    val view = LocalView.current
    val coordsRef = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val tapState = rememberUpdatedState(onTap)
    val longPressState = rememberUpdatedState(onLongPress)
    val dragStartState = rememberUpdatedState(onDragStart)
    val dragMoveState = rememberUpdatedState(onDragMove)
    val dragEndState = rememberUpdatedState(onDragEnd)
    val dragCancelState = rememberUpdatedState(onDragCancel)
    val pressState = rememberUpdatedState(onPressChanged)
    return this
        .onGloballyPositioned { coordsRef[0] = it }
        .semantics {
            role = Role.Button
            onClick(label = "Open $label") { tapState.value(); true }
            onLongClick(label = "App options for $label") { longPressState.value(); true }
        }
        .pointerInput(app.key) {
            val slop = viewConfiguration.touchSlop
            val longPressMs = 300L
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                // Own the down like clickable does: blocks the drawer-level background
                // long-press (edit mode) from stealing a cell hold before our drag starts.
                down.consume()
                var longPressed = false
                var dragStarted = false
                var finished = false
                var remaining = longPressMs
                pressState.value(true)
                try {
                    while (true) {
                        val event = if (!longPressed && !finished) {
                            withTimeoutOrNull(remaining) { awaitPointerEvent() }
                        } else {
                            awaitPointerEvent()
                        }
                        if (event == null) {
                            longPressed = true
                            try {
                                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            } catch (_: RuntimeException) {
                            }
                            continue
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val delta = change.position - down.position
                        val root = coordsRef[0]?.localToRoot(change.position) ?: change.position
                        if (!longPressed) {
                            if (change.isConsumed) break
                            if (delta.getDistance() > slop) {
                                // Vertical scroll / pane swipe: leave the stream to the container.
                                break
                            }
                            if (!change.pressed) {
                                if (delta.getDistance() <= slop) tapState.value()
                                finished = true
                                break
                            }
                            val elapsed = change.uptimeMillis - down.uptimeMillis
                            remaining = (longPressMs - elapsed).coerceAtLeast(1L)
                        } else if (!dragStarted) {
                            change.consume()
                            if (delta.getDistance() >= slop) {
                                dragStarted = true
                                dragStartState.value?.invoke(app, root)
                            } else if (!change.pressed) {
                                longPressState.value()
                                finished = true
                                break
                            }
                        } else {
                            change.consume()
                            if (change.pressed) {
                                dragMoveState.value?.invoke(root)
                            } else {
                                dragStarted = false
                                dragEndState.value?.invoke(app, root)
                                finished = true
                                break
                            }
                        }
                    }
                } finally {
                    pressState.value(false)
                    if (dragStarted) dragCancelState.value?.invoke()
                }
            }
        }
}

@Composable
private fun rememberDrawerJiggle(active: Boolean, phase: Int): State<Float> {
    val still = remember { mutableFloatStateOf(0f) }
    if (!active) return still
    val transition = rememberInfiniteTransition(label = "drawerJiggle")
    return transition.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 140,
                delayMillis = (kotlin.math.abs(phase) % 4) * 35,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "drawerJiggleAngle",
    )
}

@Composable
private fun DrawerAppIcon(
    app: AppInfo,
    label: String,
    themedIcons: Boolean,
    showBadge: Boolean,
    size: Dp,
    corner: Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(corner)
    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(ZuppColors.PanelHi),
            contentAlignment = Alignment.Center,
        ) {
            val mono = app.iconMonochrome
            val icon = app.icon
            if (themedIcons && mono != null) {
                Image(
                    bitmap = mono,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.tint(ZuppColors.Text),
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = label.takeIf { it.isNotEmpty() }
                        ?.let { it.substring(0, Character.charCount(it.codePointAt(0))).uppercase() }
                        .orEmpty(),
                    modifier = Modifier.clearAndSetSemantics {},
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = ZuppColors.Text,
                    maxLines = 1,
                )
            }
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(ZuppColors.Accent)
                    .border(1.5.dp, ZuppColors.Ink, CircleShape),
            )
        }
    }
}

@Composable
private fun ScrollLetterHint(
    letter: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(68.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ZuppColors.PanelHi)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(20.dp))
            .semantics {
                contentDescription = "Section $letter"
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = ZuppColors.Accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun AlphabetRail(
    letters: List<String>,
    currentLetter: String?,
    onActiveChange: (String?) -> Unit,
    onJump: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val jump by rememberUpdatedState(onJump)
    val activeChange by rememberUpdatedState(onActiveChange)
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var active by remember(letters) { mutableStateOf<String?>(null) }
    val hideJob = remember { arrayOfNulls<Job>(1) }
    fun setActive(letter: String?) {
        if (active == letter) return
        active = letter
        activeChange(letter)
    }
    Box(
        modifier = modifier
            .width(RailTouchWidth)
            .semantics {
                contentDescription = "Alphabet index"
                role = Role.Button
                onClick {
                    letters.firstOrNull()?.let { jump(it) }
                    true
                }
            }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    fun pick(y: Float): String {
                        val height = size.height.coerceAtLeast(1)
                        val index = ((y / height) * letters.size).toInt().coerceIn(0, letters.size - 1)
                        return letters[index]
                    }
                    fun tick() {
                        try {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        } catch (_: RuntimeException) {
                        }
                    }
                    var scrubbing = false
                    var jumped = false
                    var current = ""
                    // Bubble feedback only (no jump) — used on finger down so a right-edge
                    // back gesture can still bail before the grid moves.
                    fun show(y: Float) {
                        val letter = pick(y)
                        if (letter != current) {
                            val changed = current.isNotEmpty()
                            current = letter
                            setActive(letter)
                            if (changed) tick()
                        }
                    }
                    fun enter(y: Float, force: Boolean = false) {
                        val letter = pick(y)
                        if (letter != current || (force && !jumped)) {
                            val changed = letter != current
                            current = letter
                            setActive(letter)
                            jump(letter)
                            jumped = true
                            if (changed) tick()
                        }
                        scrubbing = true
                    }
                    // A new touch supersedes any pending bubble hide.
                    hideJob[0]?.cancel()
                    hideJob[0] = null
                    // Own the stream from finger down: the grid behind never scrolls, and
                    // root pull-down search / long-press edit never see a clean stream.
                    down.consume()
                    show(down.position.y)
                    var bailedHorizontally = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!scrubbing) {
                                // Horizontal swipes (e.g. the system back gesture from the right
                                // edge) must never scrub the rail.
                                if (abs(dx) > slop && abs(dx) > abs(dy)) {
                                    bailedHorizontally = true
                                    break
                                }
                                if (abs(dy) > slop) enter(change.position.y, force = true)
                            } else if (abs(dx) > abs(dy) * 1.5f &&
                                abs(dx) > slop * 2
                            ) {
                                break
                            } else if (change.pressed) {
                                enter(change.position.y)
                            }
                            if (scrubbing) {
                                change.consume()
                            }
                            if (!change.pressed) {
                                if (!scrubbing) {
                                    // Tap on a letter: jump on release, not on touch-down.
                                    enter(change.position.y, force = true)
                                }
                                break
                            }
                        }
                    } finally {
                        // Keep the bubble + highlight briefly after release (and after a tap);
                        // hide immediately only for horizontal back-gesture bail-outs.
                        val delayMs = if (bailedHorizontally) 0L else 400L
                        hideJob[0] = scope.launch {
                            delay(delayMs)
                            setActive(null)
                        }
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // Letters sit flush at the screen edge; the rest of the strip is touch area.
                .padding(end = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { letter ->
                val isActive = letter == active
                val isCurrent = letter == currentLetter
                // Equal-weight slots: slot height is exactly height / letters.size, so
                // pick(y) maps the finger to the letter visually under it.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = letter,
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 0.sp,
                            fontSize = 10.5.sp,
                        ),
                        fontWeight = if (isActive || isCurrent) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isActive -> ZuppColors.OnAccent
                            isCurrent -> ZuppColors.Accent
                            else -> ZuppColors.Muted
                        },
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .then(if (isActive) Modifier.background(ZuppColors.Accent) else Modifier)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}
