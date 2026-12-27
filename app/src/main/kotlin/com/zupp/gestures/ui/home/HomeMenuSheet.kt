package com.zupp.gestures.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.zupp.gestures.ui.components.IconBadge
import com.zupp.gestures.ui.theme.ZuppColors

/** Long-press-on-empty-space menu: wallpaper, settings, change launcher. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeMenuSheet(
    onDismiss: () -> Unit,
    onWallpaper: () -> Unit,
    onOpenSettings: () -> Unit,
    onChangeHomeApp: () -> Unit,
    onAddPane: () -> Unit,
    onAddWidget: () -> Unit,
    onAddApps: () -> Unit,
    onEditHome: () -> Unit,
    onWallpaperBackdrop: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZuppColors.Panel,
        contentColor = ZuppColors.Text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ZuppColors.StrokeStrong) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
        ) {
            Text(
                text = "Home screen",
                style = MaterialTheme.typography.titleLarge,
                color = ZuppColors.Text,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
            )
            HomeMenuRow(
                icon = Icons.Rounded.Edit,
                title = "Edit home",
                subtitle = "Move or remove apps, folders and widgets",
                onClick = {
                    onDismiss()
                    onEditHome()
                },
            )
            HomeMenuRow(
                icon = Icons.Rounded.Apps,
                title = "Add apps",
                subtitle = "Pick apps to place on this pane",
                onClick = {
                    onDismiss()
                    onAddApps()
                },
            )
            HomeMenuRow(
                icon = Icons.Rounded.Widgets,
                title = "Add widget",
                subtitle = "Place a widget on this pane",
                onClick = {
                    onDismiss()
                    onAddWidget()
                },
            )
            HomeMenuRow(
                icon = Icons.Rounded.Add,
                title = "Add a pane",
                subtitle = "Add an extra Home pane after Home",
                onClick = {
                    onDismiss()
                    onAddPane()
                },
            )
            HomeMenuRow(
                icon = Icons.Rounded.Wallpaper,
                title = "Wallpaper & style",
                subtitle = "Change wallpaper, colours and icons",
                onClick = {
                    onDismiss()
                    onWallpaper()
                },
            )
            HomeMenuRow(
                icon = Icons.Rounded.Wallpaper,
                title = "Wallpaper backdrop",
                subtitle = "Dimness and icon label contrast",
                onClick = {
                    onDismiss()
                    onWallpaperBackdrop()
                },
            )
            HomeMenuRow(
                icon = Icons.Rounded.Settings,
                title = "Zupp settings",
                subtitle = "Gestures, dock and personalisation",
                onClick = {
                    onDismiss()
                    onOpenSettings()
                },
            )
            HomeMenuRow(
                icon = Icons.Rounded.Home,
                title = "Change home app",
                subtitle = "Switch back to another launcher",
                onClick = {
                    onDismiss()
                    onChangeHomeApp()
                },
            )
        }
    }
}

@Composable
private fun HomeMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, size = 36.dp, iconSize = 18.dp, tint = ZuppColors.Text, background = ZuppColors.PanelHi)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ZuppColors.Text)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ZuppColors.Muted)
        }
    }
}
