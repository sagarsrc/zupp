package com.zupp.gestures.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zupp.gestures.ui.theme.ZuppColors

@Composable
fun FolderTile(
    onTap: () -> Unit,
    onSwipe: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Apps",
    hapticsEnabled: Boolean = true,
    tileSize: Dp = 56.dp,
    labelShadowAlpha: Float = 0f,
) {
    DockTile(
        label = label,
        tileSize = tileSize,
        labelShadowAlpha = labelShadowAlpha,
        modifier = modifier.iconSwipeTarget(
            onTap = onTap,
            onSwipe = { onSwipe() },
            hapticsEnabled = hapticsEnabled,
            folder = true,
        ),
    ) {
        Canvas(
            Modifier.fillMaxSize()
                .background(ZuppColors.PanelHi)
                .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(18.dp))
        ) {
            val side = size.minDimension * 0.22f
            val pitch = size.minDimension * 0.29f
            val origin = center - Offset((pitch + side) / 2f, (pitch + side) / 2f)
            repeat(4) { index ->
                drawRoundRect(
                    color = if (index == 0) ZuppColors.Accent else ZuppColors.Text,
                    topLeft = origin + Offset((index % 2) * pitch, (index / 2) * pitch),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(side * 0.3f),
                )
            }
        }
    }
}
