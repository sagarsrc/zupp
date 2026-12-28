package com.zupp.gestures.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.zupp.gestures.data.WallpaperBackdrop
import com.zupp.gestures.data.WallpaperWashTone
import com.zupp.gestures.ui.components.ZuppChip
import com.zupp.gestures.ui.theme.ZuppColors
import kotlin.math.roundToInt

/** Modal sheet for Home wallpaper backdrop: show toggle, dimness and label shadow sliders. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WallpaperSheet(
    wallpaperEnabled: Boolean,
    wallpaperDim: Float,
    wallpaperTone: WallpaperWashTone,
    labelShadowStrength: Float,
    onWallpaperEnabledChange: (Boolean) -> Unit,
    onWallpaperDimChange: (Float) -> Unit,
    onWallpaperToneChange: (WallpaperWashTone) -> Unit,
    onLabelShadowStrengthChange: (Float) -> Unit,
    onDismiss: () -> Unit,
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Wallpaper backdrop",
                style = MaterialTheme.typography.titleLarge,
                color = ZuppColors.Text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Choose how much wallpaper shows and how text stands out.",
                style = MaterialTheme.typography.bodyMedium,
                color = ZuppColors.Muted,
            )
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = wallpaperEnabled,
                        role = Role.Switch,
                        onValueChange = onWallpaperEnabledChange,
                    )
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Show wallpaper",
                        style = MaterialTheme.typography.titleMedium,
                        color = ZuppColors.Text,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Use your Android wallpaper behind Home",
                        style = MaterialTheme.typography.bodySmall,
                        color = ZuppColors.Muted,
                    )
                }
                Switch(
                    checked = wallpaperEnabled,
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

            Spacer(Modifier.height(14.dp))

            val dim = WallpaperBackdrop.coerceDim(wallpaperDim)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Wallpaper wash",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZuppColors.Text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(dim * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = ZuppColors.Accent,
                )
                ZuppChip(
                    text = "Clear",
                    primary = dim <= 0.001f,
                    onClick = { onWallpaperDimChange(0f) },
                )
            }
            Slider(
                value = dim,
                onValueChange = onWallpaperDimChange,
                valueRange = 0f..WallpaperBackdrop.MAX_DIM,
                colors = zuppSliderColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Wallpaper wash slider" },
            )
            Text(
                text = "0% shows your full wallpaper · 90% nearly hides it",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Wash colour",
                style = MaterialTheme.typography.titleMedium,
                color = ZuppColors.Text,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Tint laid over the wallpaper when wash is above 0%",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WallpaperToneChip(
                    label = "Auto",
                    selected = wallpaperTone == WallpaperWashTone.AUTO,
                    onClick = { onWallpaperToneChange(WallpaperWashTone.AUTO) },
                )
                WallpaperToneChip(
                    label = "Cream",
                    selected = wallpaperTone == WallpaperWashTone.CREAM,
                    onClick = { onWallpaperToneChange(WallpaperWashTone.CREAM) },
                )
                WallpaperToneChip(
                    label = "Dark",
                    selected = wallpaperTone == WallpaperWashTone.CHARCOAL,
                    onClick = { onWallpaperToneChange(WallpaperWashTone.CHARCOAL) },
                )
            }

            Spacer(Modifier.height(14.dp))

            val shadow = WallpaperBackdrop.shadowAlpha(labelShadowStrength)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Label shadow",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZuppColors.Text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(shadow * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = ZuppColors.Accent,
                )
            }
            Slider(
                value = shadow,
                onValueChange = onLabelShadowStrengthChange,
                valueRange = 0f..1f,
                colors = zuppSliderColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Label shadow slider" },
            )
            Text(
                text = "Adds a dark outline behind icon and folder names for readability",
                style = MaterialTheme.typography.bodySmall,
                color = ZuppColors.Muted,
            )
        }
    }
}

@Composable
private fun WallpaperToneChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ZuppChip(text = label, primary = selected, onClick = onClick)
}

@Composable
private fun zuppSliderColors() = SliderDefaults.colors(
    thumbColor = ZuppColors.Accent,
    activeTrackColor = ZuppColors.Accent,
    inactiveTrackColor = ZuppColors.PanelHi,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)
