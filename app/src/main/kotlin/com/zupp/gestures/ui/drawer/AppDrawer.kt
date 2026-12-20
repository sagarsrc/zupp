package com.zupp.gestures.ui.drawer

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppRanking
import com.zupp.gestures.data.AppUsage
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.SectionLabel
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.home.PaneGear
import com.zupp.gestures.ui.theme.ZuppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val DrawerTileCorner = RoundedCornerShape(18.dp)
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
 * Embedded app drawer strip slot: search pill, alphabetically sectioned 4-column app grid
 * with a side index rail. Back navigation is owned by the host.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppDrawer(
    apps: List<AppInfo>,
    usage: Map<String, AppUsage>,
    isCurrentPane: Boolean,
    fallbackKeys: List<String>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onPaneDrag: (Float) -> Unit,
    onPaneDragEnd: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = apps.toList()
    val index = remember(snapshot) { buildIndex(snapshot) }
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
            .background(Color.Black)
            .onGloballyPositioned { coord -> coordsRef[0] = coord }
            // Forward live horizontal drags to the strip; vertical drags bail immediately so
            // the A–Z grid scrolls normally. Never dismisses locally — the host snaps the strip.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val slop = viewConfiguration.touchSlop
                    var tracking = false
                    var anchorDx = 0f
                    var lastRel = 0f
                    var ended = false
                    // Root (screen) coordinates: the handler lives inside the translated strip, so
                    // local pointer positions move with the strip (feedback loop -> flicker).
                    val downRoot = coordsRef[0]?.localToRoot(down.position)
                    val downRootX = downRoot?.x ?: down.position.x
                    val downRootY = downRoot?.y ?: down.position.y
                    try {
                        while (true) {
                            // Once horizontal tracking starts, consume in the Initial pass so the
                            // LazyVerticalGrid underneath never receives drag frames.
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
                                    break // vertical drag: leave it to the grid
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
            },
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 8.dp, bottom = 12.dp)) {
                // Search pill and gear share one row: same 20dp gutter, vertically centred.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SearchPill(onSearch = onSearch, modifier = Modifier.weight(1f))
                    PaneGear(onClick = onOpenSettings)
                }

                if (index.items.isEmpty()) {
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
                                start = 12.dp,
                                end = 34.dp,
                                top = 2.dp,
                                bottom = 24.dp,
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
                                        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                                    )
                                    is DrawerItem.TopApp -> DrawerAppCell(
                                        app = item.app,
                                        showBadge = showBadges && (badgeMap[item.app.packageName] ?: 0) > 0,
                                        themedIcons = themedIcons,
                                        onOpenApp = onOpenApp,
                                        onLongPressApp = onLongPressApp,
                                    )
                                    is DrawerItem.Header -> SectionLabel(
                                        text = item.letter,
                                        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                                    )
                                    is DrawerItem.App -> DrawerAppCell(
                                        app = item.app,
                                        showBadge = showBadges && (badgeMap[item.app.packageName] ?: 0) > 0,
                                        themedIcons = themedIcons,
                                        onOpenApp = onOpenApp,
                                        onLongPressApp = onLongPressApp,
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
                                        scope.launch {
                                            // Immediate while scrubbing; no queued animations.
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
                                    .padding(end = 52.dp),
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
            .clip(RoundedCornerShape(24.dp))
            .background(ZuppColors.Panel)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onSearch,
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = ZuppColors.Muted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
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
    modifier: Modifier = Modifier,
) {
    val label = displayLabel(app)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 800f),
        label = "drawerCellPress",
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(DrawerTileCorner)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = "Open $label",
                onLongClickLabel = "App options for $label",
                onClick = { onOpenApp(app) },
                onLongClick = { onLongPressApp(app) },
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        DrawerAppIcon(
            app = app,
            label = label,
            themedIcons = themedIcons,
            showBadge = showBadge,
            size = 56.dp,
            corner = 18.dp,
            fontSize = 22.sp,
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
            .size(60.dp)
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
    var active by remember(letters) { mutableStateOf<String?>(null) }
    fun setActive(letter: String?) {
        if (active == letter) return
        active = letter
        activeChange(letter)
    }
    Box(
        modifier = modifier
            .width(40.dp)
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
                    val down = awaitFirstDown()
                    fun pick(y: Float): String {
                        val height = size.height.coerceAtLeast(1)
                        val index = ((y / height) * letters.size).toInt().coerceIn(0, letters.size - 1)
                        return letters[index]
                    }
                    var current = pick(down.position.y)
                    setActive(current)
                    jump(current)
                    try {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    } catch (_: RuntimeException) {
                    }
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            val next = pick(change.position.y)
                            if (next != current) {
                                current = next
                                setActive(next)
                                jump(next)
                                try {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                } catch (_: RuntimeException) {
                                }
                            }
                            change.consume()
                        }
                    } finally {
                        setActive(null)
                    }
                }
            },
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { letter ->
                val isActive = letter == active
                val isCurrent = letter == currentLetter
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    fontWeight = if (isActive || isCurrent) FontWeight.Bold else FontWeight.Normal,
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
