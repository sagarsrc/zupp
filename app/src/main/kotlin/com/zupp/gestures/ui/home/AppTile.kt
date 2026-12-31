package com.zupp.gestures.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zupp.gestures.core.model.GestureId
import com.zupp.gestures.data.AppInfo
import com.zupp.gestures.ui.theme.ZuppColors

@Composable
fun AppTile(
    app: AppInfo,
    onTap: () -> Unit,
    onSwipe: (GestureId) -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    hapticsEnabled: Boolean = true,
    tileSize: Dp = 56.dp,
    themedIcons: Boolean = false,
    showBadge: Boolean = false,
    labelShadowAlpha: Float = 0f,
    showLabel: Boolean = true,
    dragKey: Any? = null,
    onDragStart: ((Offset) -> Unit)? = null,
    onDragMove: ((Offset) -> Unit)? = null,
    onDragEnd: ((Offset) -> Unit)? = null,
    onDragCancel: (() -> Unit)? = null,
) {
    val label = app.label.trim().ifEmpty { app.packageName.ifBlank { app.activityName } }
    val gestureModifier = if (
        dragKey != null &&
        onDragStart != null &&
        onDragMove != null &&
        onDragEnd != null &&
        onDragCancel != null
    ) {
        modifier.dockTileGestures(
            key = dragKey,
            label = label,
            hapticsEnabled = hapticsEnabled,
            onTap = onTap,
            onSwipe = onSwipe,
            onLongPress = { onLongPress?.invoke() },
            onDragStart = onDragStart,
            onDragMove = onDragMove,
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
        )
    } else {
        modifier.iconSwipeTarget(
            onTap,
            onSwipe,
            onLongPress = onLongPress,
            hapticsEnabled = hapticsEnabled,
        )
    }
    DockTile(
        label = label,
        tileSize = tileSize,
        labelShadowAlpha = labelShadowAlpha,
        showLabel = showLabel,
        modifier = gestureModifier,
    ) {
        AppIconImage(app = app, label = label, themedIcons = themedIcons, modifier = Modifier.fillMaxSize())
        if (showBadge) {
            BadgeDot(Modifier.align(Alignment.TopEnd).padding(2.dp))
        }
    }
}

/** Shared app icon renderer: themed monochrome layer, bitmap icon, or letter fallback. */
@Composable
internal fun AppIconImage(
    app: AppInfo,
    label: String,
    themedIcons: Boolean,
    modifier: Modifier = Modifier,
) {
    val mono = app.iconMonochrome
    if (themedIcons && mono != null) {
        Box(
            modifier = modifier.background(ZuppColors.PanelHi),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = mono,
                contentDescription = null,
                colorFilter = ColorFilter.tint(ZuppColors.Text),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }
    val icon = app.icon
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        Box(
            modifier = modifier.background(ZuppColors.PanelHi),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label.takeIf { it.isNotEmpty() }
                    ?.let { it.substring(0, Character.charCount(it.codePointAt(0))).uppercase() }
                    .orEmpty(),
                modifier = Modifier.clearAndSetSemantics {},
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = ZuppColors.Text,
                maxLines = 1,
            )
        }
    }
}

/** Small accent notification dot with a dark rim. */
@Composable
internal fun BadgeDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(12.dp).clip(CircleShape).background(ZuppColors.Ink),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(ZuppColors.Accent))
    }
}

@Composable
internal fun DockTile(
    label: String,
    tileSize: Dp,
    modifier: Modifier,
    labelShadowAlpha: Float = 0f,
    showLabel: Boolean = true,
    icon: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    Column(
        modifier = modifier.width(tileSize + 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(tileSize)
                .clip(RoundedCornerShape(18.dp))
                .then(
                    if (!showLabel) {
                        Modifier.semantics { contentDescription = label }
                    } else {
                        Modifier
                    },
                ),
        ) {
            icon()
        }
        if (showLabel) {
            Text(
                text = label,
                style = if (labelShadowAlpha > 0f) {
                    MaterialTheme.typography.labelMedium.copy(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = labelShadowAlpha.coerceIn(0f, 1f)),
                            offset = Offset(0f, 2f),
                            blurRadius = 10f,
                        ),
                    )
                } else {
                    MaterialTheme.typography.labelMedium
                },
                color = ZuppColors.Text,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
