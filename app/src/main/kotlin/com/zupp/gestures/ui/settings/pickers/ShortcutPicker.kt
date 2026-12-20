package com.zupp.gestures.ui.settings.pickers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.ShortcutInfo
import com.zupp.gestures.data.ShortcutRepository
import com.zupp.gestures.ui.components.EmptyState
import com.zupp.gestures.ui.components.GhostButton
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.components.ZuppTopBar
import com.zupp.gestures.ui.theme.ZuppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Two-step shortcut chooser: pick a publishing app (unless [packageName] is given),
 * then pick one of its launcher shortcuts.
 */
@Composable
fun ShortcutPicker(
    apps: List<AppInfo>,
    onPick: (ShortcutInfo) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    packageName: String? = null,
) {
    val context = LocalContext.current.applicationContext
    val repository = remember(context) { ShortcutRepository(context) }
    var chosenPackage by rememberSaveable(packageName) { mutableStateOf(packageName) }

    val pkg = chosenPackage
    if (pkg == null) {
        var shortcutApps by remember { mutableStateOf<List<AppInfo>?>(null) }
        LaunchedEffect(repository) {
            shortcutApps = withContext(Dispatchers.IO) { repository.appsWithShortcuts() }
        }
        val available = shortcutApps
        if (available == null) {
            ZuppBackground(modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    ZuppTopBar(title = "Choose an app", onBack = onBack)
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = ZuppColors.Accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        } else {
            AppPicker(
                apps = available,
                title = "Choose an app",
                onPick = { app -> chosenPackage = app.packageName },
                onBack = onBack,
                modifier = modifier,
            )
        }
        return
    }

    var loading by remember(pkg) { mutableStateOf(true) }
    var shortcuts by remember(pkg) { mutableStateOf<List<ShortcutInfo>>(emptyList()) }
    LaunchedEffect(repository, pkg) {
        loading = true
        shortcuts = withContext(Dispatchers.IO) { repository.loadShortcuts(pkg) }
        loading = false
    }

    val goBack: () -> Unit = {
        if (packageName == null) chosenPackage = null else onBack()
    }
    val appLabel = remember(apps, pkg) { apps.firstOrNull { it.packageName == pkg }?.label }

    ZuppBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            ZuppTopBar(
                title = "Choose a shortcut",
                subtitle = appLabel?.let { "Shortcuts from $it" } ?: pkg,
                onBack = goBack,
            )
            when {
                loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = ZuppColors.Accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                shortcuts.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyState(
                            title = "No shortcuts",
                            body = "No shortcuts available for this app",
                            icon = Icons.Rounded.Bolt,
                        )
                        if (packageName == null) {
                            GhostButton(
                                text = "Choose another app",
                                onClick = { chosenPackage = null },
                            )
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            items = shortcuts,
                            key = { shortcut -> "${shortcut.packageName}/${shortcut.shortcutId}" },
                        ) { shortcut ->
                            PickerRowCard(
                                icon = shortcut.icon,
                                label = shortcut.label,
                                subtitle = "from ${shortcut.packageName}",
                                onClick = { onPick(shortcut) },
                            )
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
