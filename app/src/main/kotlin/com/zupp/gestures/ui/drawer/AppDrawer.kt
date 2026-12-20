package com.zupp.gestures.ui.drawer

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.SectionLabel
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.theme.ZuppColors
import kotlinx.coroutines.launch
import kotlin.math.abs

private val DrawerTileCorner = RoundedCornerShape(18.dp)

/** One row in the flattened grid model: either a letter header or an app cell. */
private sealed interface DrawerItem {
    data class Header(val letter: String) : DrawerItem
    data class App(val app: AppInfo) : DrawerItem
}

private data class DrawerIndex(
    val items: List<DrawerItem>,
    val letters: List<String>,
    val headerIndex: Map<String, Int>,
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
    val headerIndex = LinkedHashMap<String, Int>()
    grouped.forEach { (letter, list) ->
        headerIndex[letter] = items.size
        items += DrawerItem.Header(letter)
        list.sortedBy { displayLabel(it).lowercase() }.forEach { items += DrawerItem.App(it) }
    }
    return DrawerIndex(items = items, letters = headerIndex.keys.toList(), headerIndex = headerIndex)
}

/**
 * Embedded app drawer strip slot: search pill, alphabetically sectioned 4-column app grid
 * with a side index rail. Back navigation is owned by the host.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppDrawer(
    apps: List<AppInfo>,
    recents: List<AppInfo>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onSearch: () -> Unit,
    onPaneDrag: (Float) -> Unit,
    onPaneDragEnd: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = apps.toList()
    val index = remember(snapshot) { buildIndex(snapshot) }
    val recentApps = remember(recents) { recents.distinctBy { it.key }.take(4) }
    val badgeMap = remember(badges) { badges.toMap() }
    val recentsOffset = if (recentApps.isNotEmpty()) 1 else 0
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val dragLatest by rememberUpdatedState(onPaneDrag)
    val dragEndLatest by rememberUpdatedState(onPaneDragEnd)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZuppColors.InkSoft)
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
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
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
                SearchPill(
                    onSearch = onSearch,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 72.dp, top = 10.dp, bottom = 10.dp),
                )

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
                                end = 30.dp,
                                top = 2.dp,
                                bottom = 24.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (recentApps.isNotEmpty()) {
                                item(
                                    key = "recents",
                                    span = { GridItemSpan(maxLineSpan) },
                                ) {
                                    RecentsHeader(
                                        recents = recentApps,
                                        badges = badgeMap,
                                        showBadges = showBadges,
                                        themedIcons = themedIcons,
                                        onOpenApp = onOpenApp,
                                        onLongPressApp = onLongPressApp,
                                    )
                                }
                            }
                            items(
                                items = index.items,
                                key = { item ->
                                    when (item) {
                                        is DrawerItem.Header -> "header:${item.letter}"
                                        is DrawerItem.App -> "app:${item.app.key}"
                                    }
                                },
                                span = { item ->
                                    if (item is DrawerItem.Header) {
                                        GridItemSpan(maxLineSpan)
                                    } else {
                                        GridItemSpan(1)
                                    }
                                },
                            ) { item ->
                                when (item) {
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
                                onJump = { letter ->
                                    index.headerIndex[letter]?.let { target ->
                                        scope.launch {
                                            gridState.animateScrollToItem(target + recentsOffset)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .padding(vertical = 8.dp),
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
private fun RecentsHeader(
    recents: List<AppInfo>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Stock-style suggested row: four suggested apps in one row above a divider, then A–Z.
    Column(modifier = modifier.padding(bottom = 4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            recents.take(4).forEach { app ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    DrawerRecentTile(
                        app = app,
                        showBadge = showBadges && (badges[app.packageName] ?: 0) > 0,
                        themedIcons = themedIcons,
                        onOpenApp = onOpenApp,
                        onLongPressApp = onLongPressApp,
                    )
                }
            }
            repeat((4 - recents.size.coerceAtMost(4)).coerceAtLeast(0)) {
                Spacer(Modifier.weight(1f))
            }
        }
        ZuppDivider(Modifier.padding(top = 8.dp, bottom = 4.dp))
    }
}

@Composable
private fun DrawerRecentTile(
    app: AppInfo,
    showBadge: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = displayLabel(app)
    val recentInteraction = remember { MutableInteractionSource() }
    val recentPressed by recentInteraction.collectIsPressedAsState()
    val recentScale by animateFloatAsState(
        targetValue = if (recentPressed) 0.90f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 800f),
        label = "recentCellPress",
    )
    Column(
        modifier = modifier
            .width(64.dp)
            .graphicsLayer { scaleX = recentScale; scaleY = recentScale }
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                interactionSource = recentInteraction,
                indication = null,
                onClickLabel = "Open $label",
                onLongClickLabel = "App options for $label",
                onClick = { onOpenApp(app) },
                onLongClick = { onLongPressApp(app) },
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        DrawerAppIcon(
            app = app,
            label = label,
            themedIcons = themedIcons,
            showBadge = showBadge,
            size = 44.dp,
            corner = 14.dp,
            fontSize = 17.sp,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
            color = ZuppColors.Text,
            textAlign = TextAlign.Center,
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
private fun AlphabetRail(
    letters: List<String>,
    onJump: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val jump by rememberUpdatedState(onJump)
    var active by remember(letters) { mutableStateOf<String?>(null) }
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
                    active = current
                    jump(current)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        val next = pick(change.position.y)
                        if (next != current) {
                            current = next
                            active = next
                            jump(next)
                        }
                        change.consume()
                    }
                    active = null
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
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = if (isActive) ZuppColors.OnAccent else ZuppColors.Muted,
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


