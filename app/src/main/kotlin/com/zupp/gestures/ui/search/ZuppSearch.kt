package com.zupp.gestures.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.SectionLabel
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.theme.ZuppColors

/** A non-app launcher entry (Zupp settings, change launcher, Android settings, app info). */
private data class SpecialEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
    val action: () -> Unit,
)

private sealed interface SearchItem {
    val key: String

    data class Special(
        val entryKey: String,
        val title: String,
        val subtitle: String,
        val icon: ImageVector,
        val action: () -> Unit,
    ) : SearchItem {
        override val key: String get() = "special:$entryKey"
    }

    data class App(val app: AppInfo) : SearchItem {
        override val key: String get() = "app:${app.key}"
    }
}

@Composable
fun ZuppSearch(
    apps: List<AppInfo>,
    recents: List<AppInfo>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    onOpenApp: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onChangeHomeApp: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onWebSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val query = input.trim()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    val specials = remember(onOpenSettings, onChangeHomeApp, onOpenSystemSettings, onOpenAppInfo) {
        listOf(
            SpecialEntry(
                key = "zupp-settings",
                title = "Zupp settings",
                subtitle = "Gestures, dock and setup",
                keywords = "zupp settings preferences configure gestures dock",
                icon = Icons.Rounded.Settings,
                action = onOpenSettings,
            ),
            SpecialEntry(
                key = "home-app",
                title = "Change home app",
                subtitle = "Switch back to another launcher",
                keywords = "home app launcher default change switch pixel launcher",
                icon = Icons.Rounded.Home,
                action = onChangeHomeApp,
            ),
            SpecialEntry(
                key = "android-settings",
                title = "Android settings",
                subtitle = "System settings",
                keywords = "android system settings device",
                icon = Icons.Rounded.Tune,
                action = onOpenSystemSettings,
            ),
            SpecialEntry(
                key = "app-info",
                title = "Zupp app info",
                subtitle = "Permissions, storage, uninstall",
                keywords = "zupp app info about uninstall permissions",
                icon = Icons.Rounded.Info,
                action = onOpenAppInfo,
            ),
        )
    }

    val quickApps = remember(apps, recents) {
        if (recents.isNotEmpty()) recents.take(8) else apps.take(6)
    }
    val matchedSpecials = remember(query, specials) { rankedSpecials(specials, query) }
    val matchedApps = remember(apps, query) { rankedApps(apps, query) }
    val openFirst: () -> Unit = {
        if (query.isNotEmpty()) {
            when {
                matchedSpecials.isNotEmpty() -> matchedSpecials.first().action()
                matchedApps.isNotEmpty() -> onOpenApp(matchedApps.first())
            }
        }
    }

    BackHandler(onBack = onDismiss)
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        try {
            keyboard?.show()
        } catch (_: RuntimeException) {
            // The keyboard may be unavailable; search still works.
        }
    }
    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }

    ZuppBackground(modifier.fillMaxSize()) {
        // Keep touches in the margins from reaching the home gesture view.
        Box(Modifier.matchParentSize().pointerInput(keyboard) {
            detectTapGestures(onTap = {
                try {
                    keyboard?.hide()
                } catch (_: RuntimeException) {
                    // Dismissal is best-effort.
                }
            })
        })
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close search", tint = ZuppColors.Text)
                }
                val style = MaterialTheme.typography.titleLarge
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                        .focusRequester(focusRequester)
                        .semantics { contentDescription = "Search apps and Zupp settings" },
                    singleLine = true,
                    textStyle = style.copy(color = ZuppColors.Text),
                    cursorBrush = SolidColor(ZuppColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { openFirst() }),
                    decorationBox = { field ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), Alignment.CenterStart) {
                            if (input.isEmpty()) {
                                Text(
                                    "Search apps and settings…",
                                    modifier = Modifier.clearAndSetSemantics {},
                                    style = style,
                                    color = ZuppColors.Muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            field()
                        }
                    },
                )
            }
            ZuppDivider(Modifier.padding(horizontal = 20.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
            ) {
                if (query.isEmpty()) {
                    item { SectionLabel("Zupp & system", Modifier.padding(horizontal = 16.dp)) }
                    items(specials, key = { "special:${it.key}" }) { entry ->
                        SpecialRow(entry.key, entry.title, entry.subtitle, entry.icon, entry.action)
                    }
                    if (quickApps.isNotEmpty()) {
                        item {
                            SectionLabel(
                                "Quick launch",
                                Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp),
                            )
                        }
                        items(quickApps, key = { "app:${it.key}" }) { app ->
                            AppRow(
                                app = app,
                                query = "",
                                themedIcons = themedIcons,
                                showBadge = showBadges && (badges[app.packageName] ?: 0) > 0,
                                onClick = { onOpenApp(app) },
                            )
                        }
                    } else if (apps.isEmpty()) {
                        item {
                            EmptyState(
                                title = "No apps available",
                                body = "Apps and Zupp settings will appear here.",
                                icon = Icons.Rounded.Search,
                            )
                        }
                    }
                } else {
                    items(matchedSpecials, key = { "special:${it.key}" }) { entry ->
                        SpecialRow(entry.key, entry.title, entry.subtitle, entry.icon, entry.action)
                    }
                    items(matchedApps, key = { "app:${it.key}" }) { app ->
                        AppRow(
                            app = app,
                            query = query,
                            themedIcons = themedIcons,
                            showBadge = showBadges && (badges[app.packageName] ?: 0) > 0,
                            onClick = { onOpenApp(app) },
                        )
                    }
                    if (matchedSpecials.isEmpty() && matchedApps.isEmpty()) {
                        item {
                            EmptyState(
                                title = "No matches",
                                body = "Try an app name, or search the web below.",
                                icon = Icons.Rounded.Search,
                            )
                        }
                    }
                    item {
                        WebSearchRow(query = query, onClick = { onWebSearch(query) })
                    }
                }
            }
        }
    }
}

private fun rankedSpecials(specials: List<SpecialEntry>, query: String): List<SearchItem.Special> {
    if (query.isEmpty()) return emptyList()
    return specials
        .mapNotNull { entry ->
            val titleIndex = entry.title.indexOf(query, ignoreCase = true)
            val keywordHit = entry.keywords.contains(query, ignoreCase = true)
            val rank = when {
                titleIndex == 0 -> 0
                titleIndex > 0 -> 1
                keywordHit -> 2
                else -> return@mapNotNull null
            }
            rank to SearchItem.Special(entry.key, entry.title, entry.subtitle, entry.icon, entry.action)
        }
        .sortedBy { it.first }
        .map { it.second }
}

private fun rankedApps(apps: List<AppInfo>, query: String): List<AppInfo> {
    if (query.isEmpty()) return emptyList()
    val prefixes = mutableListOf<AppInfo>()
    val substrings = mutableListOf<AppInfo>()
    val packages = mutableListOf<AppInfo>()
    for (app in apps) {
        val index = app.label.indexOf(query, ignoreCase = true)
        when {
            index == 0 -> prefixes.add(app)
            index > 0 -> substrings.add(app)
            app.packageName.contains(query, ignoreCase = true) -> packages.add(app)
        }
    }
    return prefixes + substrings + packages
}

@Composable
private fun SpecialRow(
    entryKey: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    action: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = action)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(ZuppColors.PanelHi),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ZuppColors.Accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WebSearchRow(query: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(MaterialTheme.shapes.small).background(ZuppColors.Accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = null,
                tint = ZuppColors.Accent,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = "Search the web for \u201C$query\u201D",
            style = MaterialTheme.typography.titleMedium,
            color = ZuppColors.Accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AppRow(
    app: AppInfo,
    query: String,
    themedIcons: Boolean,
    showBadge: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp)) {
            val tile = Modifier.size(44.dp).clip(MaterialTheme.shapes.small)
            val icon = app.icon
            val mono = app.iconMonochrome
            if (themedIcons && mono != null) {
                Image(
                    bitmap = mono,
                    contentDescription = null,
                    modifier = tile.background(ZuppColors.PanelHi).padding(7.dp),
                    colorFilter = ColorFilter.tint(ZuppColors.Text),
                )
            } else if (icon != null) {
                Image(bitmap = icon, contentDescription = null, modifier = tile)
            } else {
                Box(
                    modifier = tile.background(ZuppColors.PanelHi).clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        app.label.ifBlank { app.packageName }.take(1).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = ZuppColors.Text,
                    )
                }
            }
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(ZuppColors.Accent),
                )
            }
        }
        Column(Modifier.weight(1f)) {
            val label = remember(app.label, query) {
                buildAnnotatedString {
                    append(app.label)
                    if (query.isNotEmpty()) {
                        val highlight = SpanStyle(color = ZuppColors.Accent)
                        var start = app.label.indexOf(query, ignoreCase = true)
                        while (start >= 0) {
                            val end = start + query.length
                            addStyle(highlight, start, end)
                            start = app.label.indexOf(query, startIndex = end, ignoreCase = true)
                        }
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
