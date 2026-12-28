package com.zupp.gestures.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.data.ShortcutInfo
import com.zupp.gestures.data.ShortcutRepository
import com.zupp.gestures.ui.components.SectionLabel
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.theme.ZuppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val MenuIconCorner = RoundedCornerShape(14.dp)
private val ShortcutIconCorner = RoundedCornerShape(10.dp)

private fun appTitle(app: AppInfo): String =
    app.label.trim().ifEmpty { app.packageName.ifBlank { app.activityName } }

private fun initialFor(label: String): String {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return ""
    return trimmed.substring(0, Character.charCount(trimmed.codePointAt(0))).uppercase()
}

/**
 * Long-press context sheet for an app: header, up to four launcher shortcuts, and
 * system actions (add to home, app info, uninstall).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppContextMenu(
    app: AppInfo,
    onDismiss: () -> Unit,
    onOpenApp: (AppInfo) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onUninstall: (AppInfo) -> Unit,
    onLaunchShortcut: (ShortcutInfo) -> Unit,
    onAddToHome: ((AppInfo) -> Unit)? = null,
    onAddToFolder: ((AppInfo) -> Unit)? = null,
    onRemoveFromHome: ((AppInfo) -> Unit)? = null,
    onRemoveFromFolder: ((AppInfo) -> Unit)? = null,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var shortcuts by remember(app.packageName) { mutableStateOf<List<ShortcutInfo>>(emptyList()) }
    var loadingShortcuts by remember(app.packageName) { mutableStateOf(true) }

    LaunchedEffect(app.packageName) {
        loadingShortcuts = true
        shortcuts = withContext(Dispatchers.IO) {
            ShortcutRepository(context.applicationContext).loadShortcuts(app.packageName)
        }
        loadingShortcuts = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZuppColors.Panel,
        contentColor = ZuppColors.Text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            AppHeader(app = app, onClick = {
                onDismiss()
                onOpenApp(app)
            })

            if (loadingShortcuts) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = ZuppColors.Accent,
                        strokeWidth = 2.dp,
                    )
                }
            } else if (shortcuts.isNotEmpty()) {
                SectionLabel(text = "Shortcuts")
                shortcuts.take(4).forEach { shortcut ->
                    ShortcutRow(
                        shortcut = shortcut,
                        onClick = {
                            onDismiss()
                            onLaunchShortcut(shortcut)
                        },
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            ZuppDivider()
            Spacer(Modifier.height(6.dp))

            if (onRemoveFromFolder != null) {
                MenuRow(
                    icon = Icons.Rounded.RemoveCircleOutline,
                    label = "Remove from folder",
                    onClick = {
                        onDismiss()
                        onRemoveFromFolder(app)
                    },
                )
            }
            if (onRemoveFromHome != null) {
                MenuRow(
                    icon = Icons.Rounded.RemoveCircleOutline,
                    label = "Remove from Home screen",
                    onClick = {
                        onDismiss()
                        onRemoveFromHome(app)
                    },
                )
            }
            if (onAddToFolder != null) {
                MenuRow(
                    icon = Icons.Rounded.Folder,
                    label = "Add to folder",
                    onClick = {
                        onDismiss()
                        onAddToFolder(app)
                    },
                )
            }
            if (onAddToHome != null) {
                MenuRow(
                    icon = Icons.Rounded.Add,
                    label = "Add to Home screen",
                    onClick = {
                        onDismiss()
                        onAddToHome(app)
                    },
                )
            }
            MenuRow(
                icon = Icons.Rounded.Info,
                label = "App info",
                onClick = {
                    onDismiss()
                    onAppInfo(app)
                },
            )
            MenuRow(
                icon = Icons.Rounded.Delete,
                label = "Uninstall",
                tint = ZuppColors.Danger,
                onClick = {
                    onDismiss()
                    onUninstall(app)
                },
            )

            Spacer(Modifier.height(12.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

@Composable
private fun AppHeader(
    app: AppInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = appTitle(app)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClickLabel = "Open $title", onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(MenuIconCorner),
            contentAlignment = Alignment.Center,
        ) {
            val icon = app.icon
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ZuppColors.PanelHi),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initialFor(title),
                        modifier = Modifier.clearAndSetSemantics {},
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ZuppColors.Text,
                        maxLines = 1,
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ShortcutRow(
    shortcut: ShortcutInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClickLabel = "Launch ${shortcut.label}", onClick = onClick)
            .semantics { role = Role.Button }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(ShortcutIconCorner)
                .background(ZuppColors.PanelHi),
            contentAlignment = Alignment.Center,
        ) {
            val icon = shortcut.icon
            if (icon != null) {
                Image(
                    bitmap = icon,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = ZuppColors.Accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Text(
            text = shortcut.label,
            style = MaterialTheme.typography.bodyMedium,
            color = ZuppColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = ZuppColors.Text,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { role = Role.Button }
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = tint,
            maxLines = 1,
        )
    }
}
