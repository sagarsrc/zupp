package com.zupp.gestures.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.zupp.gestures.R
import com.zupp.gestures.core.model.ActionSpec
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AccentPreference
import com.zupp.gestures.data.AppearanceResolver
import com.zupp.gestures.data.SystemThemeMode
import com.zupp.gestures.data.ThemedIconsPreference
import com.zupp.gestures.ui.common.actionIcon
import com.zupp.gestures.ui.common.displayTitle
import com.zupp.gestures.ui.common.gestureIcon
import com.zupp.gestures.ui.components.GlassCard
import com.zupp.gestures.ui.components.IconBadge
import com.zupp.gestures.ui.components.SectionLabel
import com.zupp.gestures.ui.components.StatusPill
import com.zupp.gestures.ui.components.ZuppBackground
import com.zupp.gestures.ui.components.ZuppDivider
import com.zupp.gestures.ui.components.ZuppTopBar
import com.zupp.gestures.ui.theme.ZuppColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    bindings: Map<GestureId, ActionSpec>,
    dockPackages: List<String>,
    dockVisible: Boolean,
    hapticsEnabled: Boolean,
    isDefaultLauncher: Boolean,
    isAccessibilityEnabled: Boolean,
    onChangeHomeApp: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    themedIcons: Boolean = false,
    wallpaperColors: Boolean = false,
    notificationDots: Boolean,
    isNotificationAccessGranted: Boolean,
    onThemedIconsChange: (Boolean) -> Unit = {},
    logoOnlyHome: Boolean = false,
    onLogoOnlyHomeChange: (Boolean) -> Unit = {},
    onWallpaperColorsChange: (Boolean) -> Unit = {},
    onNotificationDotsChange: (Boolean) -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onOpenWallpaperBackdrop: () -> Unit = {},
    appThemeMode: SystemThemeMode = SystemThemeMode.SYSTEM,
    onAppThemeModeChange: (SystemThemeMode) -> Unit = {},
    accentPreference: AccentPreference = AccentPreference.SYSTEM,
    onAccentPreferenceChange: (AccentPreference) -> Unit = {},
    themedIconsMode: ThemedIconsPreference = ThemedIconsPreference.SYSTEM,
    onThemedIconsModeChange: (ThemedIconsPreference) -> Unit = {},
    spotlightScrim: Float = AppearanceResolver.AUTO_SCRIM,
    onSpotlightScrimChange: (Float) -> Unit = {},
    drawerScrim: Float = AppearanceResolver.AUTO_SCRIM,
    onDrawerScrimChange: (Float) -> Unit = {},
    onOpenNotificationAccess: () -> Unit,
    listState: LazyListState,
    onGestureClick: (GestureId) -> Unit,
    onDockVisibleChange: (Boolean) -> Unit,
    onEditDock: () -> Unit,
    gridCols: Int,
    gridRows: Int,
    onGridChange: (Int, Int) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onOpenOnboarding: () -> Unit,
    onOpenAccessibilitySetup: () -> Unit,
    onOpenPractice: () -> Unit,
    onExportConfig: () -> Unit,
    onImportConfig: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    val setupComplete = isDefaultLauncher && isAccessibilityEnabled
    val dockCount = dockPackages.size.coerceIn(0, MAX_DOCK_APPS)

    ZuppBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            ZuppTopBar(title = "Settings", onBack = onBack)
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // ---- Hero header ----
                item(key = "hero") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_zupp_logo),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gestures & inputs",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZuppColors.Text,
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = "13 home gestures + 4 extra inputs",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ZuppColors.Muted,
                                )
                            }
                        }
                    }
                }

                // ---- Setup status ----
                item(key = "setup") {
                    Column {
                        SectionLabel("Setup")
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            SetupStatusRow(
                                title = "Default launcher",
                                subtitle = if (isDefaultLauncher) "Zupp is your home app · tap to change"
                                else "Tap to make Zupp your home app",
                                ready = isDefaultLauncher,
                                onClick = onChangeHomeApp,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            SetupStatusRow(
                                title = "Accessibility actions",
                                subtitle = if (isAccessibilityEnabled) "Enabled · notifications, recents, lock"
                                else "Tap to enable system actions",
                                ready = isAccessibilityEnabled,
                                onClick = onOpenAccessibilitySetup,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button, onClick = onOpenOnboarding)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (setupComplete) "Setup guide" else "Finish setup",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (setupComplete) ZuppColors.Muted else ZuppColors.Accent,
                                    modifier = Modifier.weight(1f),
                                )
                                Chevron(tint = if (setupComplete) ZuppColors.Muted else ZuppColors.Accent)
                            }
                        }
                    }
                }

                // ---- System & recovery ----
                item(key = "system_label") {
                    Column {
                        SectionLabel("System & recovery", modifier = Modifier.padding(top = 6.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SystemRow(
                                title = "Change home app",
                                subtitle = if (isDefaultLauncher) "Switch back to another launcher"
                                else "Zupp is not your default home app",
                                icon = Icons.Rounded.Home,
                                onClick = onChangeHomeApp,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            SystemRow(
                                title = "Android settings",
                                subtitle = "System settings, apps, default apps",
                                icon = Icons.Rounded.Tune,
                                onClick = onOpenSystemSettings,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            SystemRow(
                                title = "Zupp app info",
                                subtitle = "Permissions, storage, uninstall",
                                icon = Icons.Rounded.Info,
                                onClick = onOpenAppInfo,
                            )
                        }
                    }
                }

                // ---- Personalization ----
                item(key = "personalization") {
                    Column {
                        SectionLabel("Personalization", modifier = Modifier.padding(top = 6.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SystemRow(
                                title = "Wallpaper & style",
                                subtitle = "Change wallpaper, colours and icons",
                                icon = Icons.Rounded.Wallpaper,
                                onClick = onOpenWallpaperPicker,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            SystemRow(
                                title = "Wallpaper backdrop",
                                subtitle = "Dimness and icon label contrast",
                                icon = Icons.Rounded.Wallpaper,
                                onClick = onOpenWallpaperBackdrop,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            ChoiceSelectorRow(
                                title = "Theme",
                                subtitle = null,
                                options = listOf(
                                    Triple("System", "Theme: System", appThemeMode == SystemThemeMode.SYSTEM),
                                    Triple("Dark", "Theme: Dark", appThemeMode == SystemThemeMode.DARK),
                                    Triple("Light", "Theme: Light", appThemeMode == SystemThemeMode.LIGHT),
                                ),
                                onSelect = { index ->
                                    onAppThemeModeChange(
                                        when (index) {
                                            0 -> SystemThemeMode.SYSTEM
                                            1 -> SystemThemeMode.DARK
                                            else -> SystemThemeMode.LIGHT
                                        }
                                    )
                                },
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            ChoiceSelectorRow(
                                title = "Accent colour",
                                subtitle = "System Material You, wallpaper accent, or Zupp classic",
                                options = listOf(
                                    Triple("System", "Accent: System", accentPreference == AccentPreference.SYSTEM),
                                    Triple("Wallpaper", "Accent: Wallpaper", accentPreference == AccentPreference.WALLPAPER),
                                    Triple("Zupp", "Accent: Zupp", accentPreference == AccentPreference.DEFAULT),
                                ),
                                onSelect = { index ->
                                    onAccentPreferenceChange(
                                        when (index) {
                                            0 -> AccentPreference.SYSTEM
                                            1 -> AccentPreference.WALLPAPER
                                            else -> AccentPreference.DEFAULT
                                        }
                                    )
                                },
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            ChoiceSelectorRow(
                                title = "Themed icons",
                                subtitle = "Follow system icon theme unless set",
                                options = listOf(
                                    Triple("System", "Icons: System", themedIconsMode == ThemedIconsPreference.SYSTEM),
                                    Triple("On", "Icons: On", themedIconsMode == ThemedIconsPreference.ON),
                                    Triple("Off", "Icons: Off", themedIconsMode == ThemedIconsPreference.OFF),
                                ),
                                onSelect = { index ->
                                    onThemedIconsModeChange(
                                        when (index) {
                                            0 -> ThemedIconsPreference.SYSTEM
                                            1 -> ThemedIconsPreference.ON
                                            else -> ThemedIconsPreference.OFF
                                        }
                                    )
                                },
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            ToggleRow(
                                title = "Logo-only Home icons",
                                checked = logoOnlyHome,
                                onCheckedChange = onLogoOnlyHomeChange,
                                subtitle = "Hide text below icons and folders on Home",
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            ScrimOpacityRow(
                                title = "Spotlight background opacity",
                                value = spotlightScrim,
                                fallback = 0.8f,
                                range = AppearanceResolver.MIN_SCRIM..AppearanceResolver.MAX_SPOTLIGHT_SCRIM,
                                autoChipDesc = "Spotlight Auto opacity",
                                sliderDesc = "Spotlight opacity slider",
                                onValueChange = onSpotlightScrimChange,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            ScrimOpacityRow(
                                title = "App drawer background opacity",
                                value = drawerScrim,
                                fallback = 0.95f,
                                range = AppearanceResolver.MIN_SCRIM..AppearanceResolver.MAX_DRAWER_SCRIM,
                                autoChipDesc = "Drawer Auto opacity",
                                sliderDesc = "App drawer opacity slider",
                                onValueChange = onDrawerScrimChange,
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 12.dp),
                            ) {
                                Text(
                                    text = "Home grid",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZuppColors.Text,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Columns and rows on home panes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuppColors.Muted,
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Columns",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ZuppColors.Muted,
                                        modifier = Modifier.width(74.dp),
                                    )
                                    listOf(4, 5).forEach { cols ->
                                        GridChoiceChip(
                                            label = "$cols",
                                            selected = gridCols == cols,
                                            onClick = { onGridChange(cols, gridRows) },
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Rows",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ZuppColors.Muted,
                                        modifier = Modifier.width(74.dp),
                                    )
                                    listOf(5, 6).forEach { rows ->
                                        GridChoiceChip(
                                            label = "$rows",
                                            selected = gridRows == rows,
                                            onClick = { onGridChange(gridCols, rows) },
                                        )
                                        Spacer(Modifier.width(8.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // ---- Notifications ----
                item(key = "notifications") {
                    Column {
                        SectionLabel("Notifications", modifier = Modifier.padding(top = 6.dp))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            ToggleRow(
                                title = "Notification dots",
                                checked = notificationDots,
                                onCheckedChange = onNotificationDotsChange,
                                subtitle = "Dot on app icons with notifications",
                            )
                            ZuppDivider(Modifier.padding(horizontal = 16.dp))
                            NotificationAccessRow(
                                granted = isNotificationAccessGranted,
                                onClick = onOpenNotificationAccess,
                            )
                        }
                    }
                }

                // ---- Gesture bindings by category ----
                GestureId.grouped.forEach { (category, gestures) ->
                    item(key = "label_${category.name}") {
                        SectionLabel(category.label, modifier = Modifier.padding(top = 6.dp))
                    }
                    item(key = "group_${category.name}") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            gestures.forEachIndexed { index, gesture ->
                                val spec = bindings[gesture]
                                GestureRow(
                                    gesture = gesture,
                                    spec = spec,
                                    onClick = { onGestureClick(gesture) },
                                )
                                if (index != gestures.lastIndex) {
                                    ZuppDivider(Modifier.padding(horizontal = 16.dp))
                                }
                            }
                        }
                    }
                }

                // ---- Dock ----
                item(key = "dock_label") {
                    SectionLabel("Dock", modifier = Modifier.padding(top = 6.dp))
                }
                item(key = "dock") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        ToggleRow(
                            title = "Show dock",
                            checked = dockVisible,
                            onCheckedChange = onDockVisibleChange,
                        )
                        ZuppDivider(Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button, onClick = onEditDock)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dock apps",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZuppColors.Text,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "$dockCount of $MAX_DOCK_APPS pinned · drag icons on Home or from the drawer",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuppColors.Muted,
                                )
                            }
                            Text(
                                text = "Edit",
                                style = MaterialTheme.typography.labelLarge,
                                color = ZuppColors.Accent,
                            )
                            Spacer(Modifier.width(4.dp))
                            Chevron()
                        }
                    }
                }

                // ---- Feedback ----
                item(key = "feedback_label") {
                    SectionLabel("Feedback", modifier = Modifier.padding(top = 6.dp))
                }
                item(key = "feedback") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        ToggleRow(
                            title = "Haptic feedback",
                            checked = hapticsEnabled,
                            onCheckedChange = onHapticsChange,
                        )
                    }
                }

                // ---- Practice ----
                item(key = "practice_label") {
                    SectionLabel("Practice", modifier = Modifier.padding(top = 6.dp))
                }
                item(key = "practice") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onOpenPractice,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconBadge(
                                icon = Icons.Rounded.PlayArrow,
                                size = 36.dp,
                                iconSize = 18.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gesture practice",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ZuppColors.Text,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "Try every gesture on a live pad",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZuppColors.Muted,
                                )
                            }
                            Chevron()
                        }
                    }
                }

                // ---- Backup & restore ----
                item(key = "backup_label") {
                    SectionLabel("Backup & restore", modifier = Modifier.padding(top = 6.dp))
                }
                item(key = "backup") {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        SystemRow(
                            title = "Save configuration",
                            subtitle = "Export gestures, layout, groups and settings to a file",
                            icon = Icons.Rounded.Save,
                            onClick = onExportConfig,
                        )
                        ZuppDivider(Modifier.padding(horizontal = 16.dp))
                        SystemRow(
                            title = "Import configuration",
                            subtitle = "Restore everything from a saved Zupp backup",
                            icon = Icons.Rounded.Download,
                            onClick = { showImportDialog = true },
                        )
                    }
                }

                // ---- Reset ----
                item(key = "reset") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        onClick = { showResetDialog = true },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = ZuppColors.Danger,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Reset gestures to defaults",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZuppColors.Danger,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = ZuppColors.Panel,
            titleContentColor = ZuppColors.Text,
            textContentColor = ZuppColors.Muted,
            title = { Text(text = "Import configuration?") },
            text = {
                Text(
                    text = "Gestures, home layout, groups, dock and preferences are replaced by the backup and Zupp restarts.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        onImportConfig()
                    },
                ) {
                    Text(text = "Import", color = ZuppColors.Accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(text = "Cancel", color = ZuppColors.Muted)
                }
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = ZuppColors.Panel,
            titleContentColor = ZuppColors.Text,
            textContentColor = ZuppColors.Muted,
            title = { Text(text = "Reset all gesture bindings?") },
            text = {
                Text(
                    text = "Every gesture returns to Zupp's default action. Custom app and shortcut choices will be cleared.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        onReset()
                    },
                ) {
                    Text(text = "Reset", color = ZuppColors.Danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(text = "Cancel", color = ZuppColors.Muted)
                }
            },
        )
    }
}

private const val MAX_DOCK_APPS = 4

@Composable
private fun SetupStatusRow(
    title: String,
    subtitle: String,
    ready: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ZuppColors.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
            )
        }
        Spacer(Modifier.width(8.dp))
        StatusPill(
            text = if (ready) "Ready" else "Needs setup",
            active = ready,
        )
        Spacer(Modifier.width(4.dp))
        Chevron()
    }
}

@Composable
private fun SystemRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = icon,
            size = 36.dp,
            iconSize = 18.dp,
            tint = ZuppColors.Text,
            background = ZuppColors.PanelHi,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Chevron()
    }
}

@Composable
private fun GestureRow(
    gesture: GestureId,
    spec: ActionSpec?,
    onClick: () -> Unit,
) {
    val bound = spec != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = gestureIcon(gesture),
            size = 36.dp,
            iconSize = 18.dp,
            tint = if (bound) ZuppColors.Accent else ZuppColors.Muted,
            background = if (bound) {
                ZuppColors.Accent.copy(alpha = 0.12f)
            } else {
                ZuppColors.PanelHi
            },
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = gesture.title,
                style = MaterialTheme.typography.titleSmall,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (spec != null) {
                    Icon(
                        imageVector = actionIcon(spec.type),
                        contentDescription = null,
                        tint = ZuppColors.Accent,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = spec?.displayTitle() ?: "Not set",
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuppColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Chevron()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ZuppColors.Text,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuppColors.Muted,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ZuppColors.OnAccent,
                checkedTrackColor = ZuppColors.Accent,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = ZuppColors.Muted,
                uncheckedTrackColor = ZuppColors.PanelHi,
                uncheckedBorderColor = ZuppColors.StrokeStrong,
            ),
        )
    }
}

@Composable
private fun NotificationAccessRow(
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(
            icon = Icons.Rounded.Notifications,
            size = 36.dp,
            iconSize = 18.dp,
            tint = if (granted) ZuppColors.Accent else ZuppColors.Muted,
            background = if (granted) {
                ZuppColors.Accent.copy(alpha = 0.12f)
            } else {
                ZuppColors.PanelHi
            },
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Notification access",
                style = MaterialTheme.typography.titleSmall,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (granted) "Granted · dots are live"
                else "Tap to allow Zupp to show notification dots",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        StatusPill(
            text = if (granted) "Ready" else "Off",
            active = granted,
        )
        Spacer(Modifier.width(4.dp))
        Chevron()
    }
}

@Composable
private fun ChoiceSelectorRow(
    title: String,
    subtitle: String?,
    options: List<Triple<String, String, Boolean>>,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = ZuppColors.Text,
        )
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, (label, contentDesc, selected) ->
                SelectorChip(
                    label = label,
                    contentDesc = contentDesc,
                    selected = selected,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

@Composable
private fun SelectorChip(
    label: String,
    contentDesc: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) ZuppColors.Accent else ZuppColors.PanelHi)
            .border(1.dp, if (selected) ZuppColors.Accent else ZuppColors.Stroke, shape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = contentDesc
                role = Role.Button
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) ZuppColors.OnAccent else ZuppColors.Text,
            maxLines = 1,
        )
    }
}

@Composable
private fun ScrimOpacityRow(
    title: String,
    value: Float,
    fallback: Float,
    range: ClosedFloatingPointRange<Float>,
    autoChipDesc: String,
    sliderDesc: String,
    onValueChange: (Float) -> Unit,
) {
    val isAuto = value < 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = ZuppColors.Text,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isAuto) "Auto" else "${(value * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                color = ZuppColors.Accent,
            )
            Spacer(Modifier.width(8.dp))
            SelectorChip(
                label = "Auto",
                contentDesc = autoChipDesc,
                selected = isAuto,
                onClick = { onValueChange(AppearanceResolver.AUTO_SCRIM) },
            )
        }
        Slider(
            value = if (value >= 0f) value else fallback,
            onValueChange = onValueChange,
            valueRange = range,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = sliderDesc },
        )
        Text(
            text = "Auto adapts to system and wallpaper; move slider to set explicitly",
            style = MaterialTheme.typography.bodySmall,
            color = ZuppColors.Muted,
        )
    }
}

@Composable
private fun Chevron(tint: Color = ZuppColors.Muted) {
    Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(20.dp),
    )
}

@Composable
private fun GridChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) ZuppColors.Ink else ZuppColors.Text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) ZuppColors.Accent else ZuppColors.PanelHi)
            .border(1.dp, if (selected) ZuppColors.Accent else ZuppColors.Stroke, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}
