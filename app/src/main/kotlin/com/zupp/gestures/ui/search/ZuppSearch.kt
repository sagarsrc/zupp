package com.zupp.gestures.ui.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.AppUsage
import com.zupp.gestures.data.CalcResult
import com.zupp.gestures.data.QueryChoiceBoost
import com.zupp.gestures.data.SettingsShortcut
import com.zupp.gestures.data.ShortcutCandidate
import com.zupp.gestures.data.ShortcutInfo
import com.zupp.gestures.data.ShortcutSearch
import com.zupp.gestures.data.SpotlightCalc
import com.zupp.gestures.data.SpotlightSearch
import com.zupp.gestures.data.SpotlightSettingsCatalog
import com.zupp.gestures.data.SpotlightShortcutRepository
import com.zupp.gestures.ui.theme.ZuppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun ZuppSearch(
    apps: List<AppInfo>,
    recents: List<AppInfo>,
    usage: Map<String, AppUsage>,
    badges: Map<String, Int>,
    showBadges: Boolean,
    themedIcons: Boolean,
    loadShortcuts: (String) -> List<ShortcutInfo>,
    onOpenApp: (AppInfo) -> Unit,
    onOpenShortcut: (ShortcutInfo) -> Unit,
    onDismiss: () -> Unit,
    onWebSearch: (String) -> Unit,
    lookupChoiceApp: (String) -> String? = { null },
    onRecordAppChoice: (String, String) -> Unit = { _, _ -> },
    onOpenSettingsAction: (String) -> Unit = {},
    scrimColor: Color = Color(0xEA07080B),
    modifier: Modifier = Modifier,
) {
    var input by rememberSaveable { mutableStateOf("") }
    val query = input.trim()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    val matches = remember(apps, query, usage) {
        SpotlightSearch.rankMatches(apps, query, usage)
    }
    val appsByKey = remember(apps) { apps.associateBy { it.key } }
    var choiceTick by remember { mutableIntStateOf(0) }
    val rememberedKey = remember(query, choiceTick, lookupChoiceApp) {
        if (query.isEmpty()) null else lookupChoiceApp(query)
    }
    val boostedMatches = remember(matches, query, appsByKey, rememberedKey) {
        QueryChoiceBoost.apply(matches, appsByKey, query, rememberedKey)
    }
    val topHitApp = remember(boostedMatches, recents, apps, usage, query) {
        SpotlightSearch.topHit(boostedMatches, recents, apps, usage, query)
    }
    val suggestions = remember(apps, recents, usage) {
        SpotlightSearch.suggestedApps(apps, recents, usage)
    }
    val suggestionRows = remember(suggestions) { suggestions.chunked(4) }
    val autocompleteApp = topHitApp?.takeIf {
        query.isNotEmpty() &&
            it.label.length > query.length &&
            it.label.startsWith(query, ignoreCase = true)
    }

    val context = LocalContext.current
    val shortcutRepo = remember(context) { SpotlightShortcutRepository(context.applicationContext) }
    var allShortcuts by remember { mutableStateOf(shortcutRepo.getCached()) }
    LaunchedEffect(shortcutRepo) {
        // Never wipe a populated cache with a transient refresh failure.
        val cached = shortcutRepo.loadCached()
        if (cached.isNotEmpty() || allShortcuts.isEmpty()) allShortcuts = cached
        val fresh = shortcutRepo.refresh()
        if (fresh.isNotEmpty() || allShortcuts.isEmpty()) allShortcuts = fresh
    }
    val shortcutMatches = remember(allShortcuts, query) {
        if (query.isEmpty()) emptyList()
        else ShortcutSearch.rankShortcuts(allShortcuts, query, limit = 4)
    }

    val calcResult = remember(query) {
        if (query.isBlank()) null else SpotlightCalc.compute(query)
    }
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1200)
            copied = false
        }
    }
    LaunchedEffect(query) { copied = false }

    // Resolve once which Settings deep links this device can actually open.
    val availableSettingsActions by produceState<Set<String>?>(null, context) {
        value = withContext(Dispatchers.Default) {
            val pm = context.packageManager
            SpotlightSettingsCatalog.all.mapNotNull { item ->
                runCatching {
                    if (pm.queryIntentActivities(Intent(item.action), 0).isNotEmpty()) {
                        item.action
                    } else {
                        null
                    }
                }.getOrNull()
            }.toSet()
        }
    }
    val settingsMatches = remember(query, availableSettingsActions) {
        if (query.isEmpty()) emptyList()
        else SpotlightSettingsCatalog.search(
            query,
            limit = 3,
            availableActions = availableSettingsActions,
        )
    }

    val openAppAndRecord: (AppInfo) -> Unit = { app ->
        if (query.isNotEmpty()) {
            onRecordAppChoice(query, app.key)
            choiceTick++
        }
        onOpenApp(app)
    }

    var topShortcuts by remember { mutableStateOf<List<ShortcutInfo>>(emptyList()) }
    LaunchedEffect(topHitApp?.packageName, query.isEmpty()) {
        val pkg = topHitApp?.packageName
        if (pkg == null || query.isEmpty()) {
            topShortcuts = emptyList()
            return@LaunchedEffect
        }
        topShortcuts = withContext(Dispatchers.IO) {
            runCatching { loadShortcuts(pkg) }.getOrDefault(emptyList())
        }
    }

    val openTopHit: () -> Unit = {
        if (query.isNotEmpty()) topHitApp?.let(openAppAndRecord)
    }

    BackHandler(onBack = onDismiss)
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
            // Focus can be requested again by tapping the field.
        }
        try {
            keyboard?.show()
        } catch (_: RuntimeException) {
            // Search remains usable when the keyboard is unavailable.
        }
    }
    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }

    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .matchParentSize()
                .background(scrimColor)
                .pointerInput(keyboard) {
                    detectTapGestures(onTap = {
                        try {
                            keyboard?.hide()
                        } catch (_: RuntimeException) {
                            // Dismissal is best-effort.
                        }
                    })
                }
        )
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp),
            ) {
                if (query.isEmpty()) {
                    if (suggestionRows.isNotEmpty()) {
                        item(key = "empty-suggestions-header") {
                            SearchSectionHeader("Suggestions")
                        }
                        items(
                            items = suggestionRows,
                            key = { row -> "empty-suggestions:${row.first().key}" },
                        ) { row ->
                            SuggestedAppsRow(
                                row = row,
                                themedIcons = themedIcons,
                                showBadges = showBadges,
                                badges = badges,
                                onOpenApp = onOpenApp,
                            )
                        }
                    }
                } else {
                    calcResult?.let { result ->
                        item(key = "calc-result") {
                            CalcResultCard(
                                result = result,
                                copied = copied,
                                onClick = {
                                    runCatching {
                                        context.getSystemService(ClipboardManager::class.java)
                                            ?.setPrimaryClip(
                                                ClipData.newPlainText("result", result.copyText)
                                            )
                                    }
                                    copied = true
                                },
                            )
                        }
                    }
                    if (topHitApp != null) {
                        item(key = "top-hit") {
                            SearchSectionHeader("Top Hit")
                            TopHitCard(
                                topHit = topHitApp,
                                shortcuts = topShortcuts,
                                fallbackApps = boostedMatches.drop(1).take(
                                    (3 - topShortcuts.size.coerceAtMost(3)).coerceAtLeast(0)
                                ),
                                themedIcons = themedIcons,
                                showBadges = showBadges,
                                badges = badges,
                                onOpenApp = openAppAndRecord,
                                onOpenShortcut = onOpenShortcut,
                            )
                        }
                    }

                    if (shortcutMatches.isNotEmpty()) {
                        item(key = "shortcuts-header") {
                            SearchSectionHeader("Shortcuts", showDivider = true)
                        }
                        items(
                            items = shortcutMatches,
                            key = { sc -> "shortcut:" + ShortcutSearch.keyOf(sc) },
                        ) { sc ->
                            ShortcutResultRow(
                                candidate = sc,
                                hostApp = apps.firstOrNull { it.packageName == sc.packageName },
                                shortcutRepo = shortcutRepo,
                                onClick = {
                                    onOpenShortcut(
                                        ShortcutInfo(
                                            packageName = sc.packageName,
                                            shortcutId = sc.shortcutId,
                                            label = sc.label,
                                            appLabel = sc.appLabel,
                                        )
                                    )
                                },
                            )
                        }
                    }

                    item(key = "web-suggestions-header") {
                        SearchSectionHeader("Suggestions", showDivider = true)
                    }
                    item(key = "web-search") {
                        WebSearchRow(query = query, onClick = { onWebSearch(query) })
                    }
                    if (autocompleteApp != null) {
                        item(key = "autocomplete") {
                            AutocompleteRow(
                                app = autocompleteApp,
                                query = query,
                                onClick = {
                                    input = autocompleteApp.label
                                    try {
                                        focusRequester.requestFocus()
                                    } catch (_: Exception) {
                                        // The field can be focused manually.
                                    }
                                    try {
                                        keyboard?.show()
                                    } catch (_: RuntimeException) {
                                        // Keep the completed query even without a keyboard.
                                    }
                                },
                            )
                        }
                    }

                    val remainingApps = boostedMatches.drop(1)
                    if (remainingApps.isNotEmpty()) {
                        item(key = "apps-header") {
                            SearchSectionHeader("Apps", showDivider = true)
                        }
                        items(
                            items = remainingApps,
                            key = { app -> "app-result:${app.key}" },
                        ) { app ->
                            AppResultRow(
                                app = app,
                                themedIcons = themedIcons,
                                showBadge = showBadges && (badges[app.packageName] ?: 0) > 0,
                                onClick = { openAppAndRecord(app) },
                            )
                        }
                    }

                    if (settingsMatches.isNotEmpty()) {
                        item(key = "settings-header") {
                            SearchSectionHeader("Settings", showDivider = true)
                        }
                        items(
                            items = settingsMatches,
                            key = { entry -> "settings:${entry.id}" },
                        ) { entry ->
                            SettingsResultRow(
                                item = entry,
                                onClick = { onOpenSettingsAction(entry.action) },
                            )
                        }
                    }
                }
            }

            SearchPill(
                input = input,
                onInputChange = { input = it },
                showOpen = query.isNotEmpty() && topHitApp != null,
                onOpen = openTopHit,
                focusRequester = focusRequester,
            )
        }
    }
}

@Composable
private fun SearchSectionHeader(title: String, showDivider: Boolean = false) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = title,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
            color = ZuppColors.Text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
        )
        if (showDivider) {
            Box(
                Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(ZuppColors.Stroke)
            )
        }
    }
}

@Composable
private fun TopHitCard(
    topHit: AppInfo,
    shortcuts: List<ShortcutInfo>,
    fallbackApps: List<AppInfo>,
    themedIcons: Boolean,
    showBadges: Boolean,
    badges: Map<String, Int>,
    onOpenApp: (AppInfo) -> Unit,
    onOpenShortcut: (ShortcutInfo) -> Unit,
) {
    val visibleShortcuts = shortcuts.take(3)
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(ZuppColors.Panel.copy(alpha = 0.94f))
            .border(1.dp, ZuppColors.Stroke, shape)
            .padding(horizontal = 10.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        TopHitAppSlot(
            app = topHit,
            highlighted = true,
            themedIcons = themedIcons,
            showBadge = showBadges && (badges[topHit.packageName] ?: 0) > 0,
            onClick = { onOpenApp(topHit) },
            modifier = Modifier.weight(1f),
        )
        repeat(3) { index ->
            val shortcut = visibleShortcuts.getOrNull(index)
            val fallbackIndex = index - visibleShortcuts.size
            when {
                shortcut != null -> ShortcutSlot(
                    shortcut = shortcut,
                    onClick = { onOpenShortcut(shortcut) },
                    modifier = Modifier.weight(1f),
                )
                fallbackIndex >= 0 && fallbackIndex < fallbackApps.size -> {
                    val app = fallbackApps[fallbackIndex]
                    TopHitAppSlot(
                        app = app,
                        highlighted = false,
                        themedIcons = themedIcons,
                        showBadge = showBadges && (badges[app.packageName] ?: 0) > 0,
                        onClick = { onOpenApp(app) },
                        modifier = Modifier.weight(1f),
                    )
                }
                else -> Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TopHitAppSlot(
    app: AppInfo,
    highlighted: Boolean,
    themedIcons: Boolean,
    showBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
            if (highlighted) {
                val ringShape = RoundedCornerShape(18.dp)
                Box(
                    Modifier
                        .size(68.dp)
                        .clip(ringShape)
                        .border(
                            2.dp,
                            if (ZuppColors.darkSurfaces) Color(0x80FFFFFF) else ZuppColors.Accent.copy(alpha = 0.65f),
                            ringShape,
                        )
                        .padding(2.dp),
                ) {
                    SearchAppIcon(
                        app = app,
                        size = 64.dp,
                        corner = 16.dp,
                        themedIcons = themedIcons,
                        showBadge = showBadge,
                    )
                }
            } else {
                SearchAppIcon(
                    app = app,
                    size = 56.dp,
                    corner = 14.dp,
                    themedIcons = themedIcons,
                    showBadge = showBadge,
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = app.label,
            color = ZuppColors.Text,
            fontSize = 13.sp,
            fontWeight = if (highlighted) FontWeight.Medium else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShortcutSlot(
    shortcut: ShortcutInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ZuppColors.PanelHi),
                contentAlignment = Alignment.Center,
            ) {
                val icon = shortcut.icon
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp).clip(CircleShape),
                    )
                } else {
                    Text(
                        text = shortcut.label.ifBlank { shortcut.appLabel }.take(1).uppercase(),
                        color = ZuppColors.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = shortcut.label,
            color = ZuppColors.Text,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SuggestedAppsRow(
    row: List<AppInfo>,
    themedIcons: Boolean,
    showBadges: Boolean,
    badges: Map<String, Int>,
    onOpenApp: (AppInfo) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        repeat(4) { index ->
            val app = row.getOrNull(index)
            if (app == null) {
                Box(Modifier.weight(1f))
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenApp(app) }
                        .padding(horizontal = 3.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SearchAppIcon(
                        app = app,
                        size = 58.dp,
                        corner = 15.dp,
                        themedIcons = themedIcons,
                        showBadge = showBadges && (badges[app.packageName] ?: 0) > 0,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = app.label,
                        color = ZuppColors.Text,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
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
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ZuppColors.Stroke),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = null,
                tint = ZuppColors.Text.copy(alpha = 0.85f),
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = query,
            modifier = Modifier.weight(1f),
            color = ZuppColors.Text,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(12.dp))
        Icon(
            imageVector = Icons.Rounded.NorthEast,
            contentDescription = null,
            tint = ZuppColors.Muted,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun AutocompleteRow(app: AppInfo, query: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ZuppColors.Stroke),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = ZuppColors.Muted,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = app.label.substring(0, query.length),
                color = ZuppColors.Text,
                fontSize = 18.sp,
                maxLines = 1,
            )
            Text(
                text = app.label.substring(query.length),
                modifier = Modifier.weight(1f),
                color = ZuppColors.Muted,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CalcResultCard(
    result: CalcResult,
    copied: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .padding(top = 4.dp, bottom = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(ZuppColors.Panel)
            .border(1.dp, ZuppColors.Stroke, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = result.resultText,
                color = ZuppColors.Text,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = result.expressionLabel,
                color = ZuppColors.Muted,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = if (copied) "Copied ✓" else "Tap to copy",
            color = ZuppColors.Muted,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun ShortcutResultRow(
    candidate: ShortcutCandidate,
    hostApp: AppInfo?,
    shortcutRepo: SpotlightShortcutRepository,
    onClick: () -> Unit,
) {
    val loadedIcon by produceState<ImageBitmap?>(
        initialValue = null,
        candidate.packageName,
        candidate.shortcutId,
    ) {
        value = shortcutRepo.loadIcon(candidate.packageName, candidate.shortcutId)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp)) {
            val bitmap = loadedIcon ?: hostApp?.icon
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(11.dp))
                        .background(ZuppColors.PanelHi)
                        .clearAndSetSemantics {},
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = candidate.label.ifBlank { candidate.appLabel }
                            .take(1).uppercase(),
                        color = ZuppColors.Text,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = candidate.label,
                color = ZuppColors.Text,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = candidate.appLabel,
                color = ZuppColors.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsResultRow(item: SettingsShortcut, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ZuppColors.PanelHi),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                tint = ZuppColors.Text.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = ZuppColors.Text,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                color = ZuppColors.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AppResultRow(
    app: AppInfo,
    themedIcons: Boolean,
    showBadge: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchAppIcon(
            app = app,
            size = 56.dp,
            corner = 14.dp,
            themedIcons = themedIcons,
            showBadge = showBadge,
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = app.label,
            modifier = Modifier.weight(1f),
            color = ZuppColors.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SearchAppIcon(
    app: AppInfo,
    size: Dp,
    corner: Dp,
    themedIcons: Boolean,
    showBadge: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(size)) {
        val tile = Modifier.fillMaxSize().clip(RoundedCornerShape(corner))
        val icon = app.icon
        val mono = app.iconMonochrome
        if (themedIcons && mono != null) {
            Image(
                bitmap = mono,
                contentDescription = null,
                modifier = tile.background(ZuppColors.PanelHi).padding(size * 0.16f),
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
                    text = app.label.ifBlank { app.packageName }.take(1).uppercase(),
                    color = ZuppColors.Text,
                    fontSize = if (size >= 56.dp) 22.sp else 18.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(ZuppColors.Accent),
            )
        }
    }
}

@Composable
private fun SearchPill(
    input: String,
    onInputChange: (String) -> Unit,
    showOpen: Boolean,
    onOpen: () -> Unit,
    focusRequester: FocusRequester,
) {
    val pillShape = RoundedCornerShape(50)
    val clearBg = if (ZuppColors.darkSurfaces) Color(0xFFE8E8ED) else Color(0xFF3A3D45)
    val clearTint = if (ZuppColors.darkSurfaces) Color(0xFF222428) else Color(0xFFF4F5F7)
    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .padding(top = 6.dp, bottom = 12.dp)
            .fillMaxWidth()
            .height(54.dp)
            .clip(pillShape)
            .background(ZuppColors.Panel)
            .border(1.dp, ZuppColors.Stroke, pillShape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = ZuppColors.Text.copy(alpha = 0.85f),
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        BasicTextField(
            value = input,
            onValueChange = onInputChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .semantics { contentDescription = "Search apps" },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(
                color = ZuppColors.Text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Normal,
            ),
            cursorBrush = SolidColor(ZuppColors.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(
                onGo = { onOpen() },
                onSearch = { onOpen() },
                onDone = { onOpen() },
            ),
            decorationBox = { field ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 32.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (input.isEmpty()) {
                        Text(
                            text = "Search",
                            modifier = Modifier.clearAndSetSemantics {},
                            color = ZuppColors.Muted,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
            },
        )
        if (showOpen) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ZuppColors.PanelHi)
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Open",
                    color = ZuppColors.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        if (input.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(clearBg)
                    .clickable { onInputChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = clearTint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
