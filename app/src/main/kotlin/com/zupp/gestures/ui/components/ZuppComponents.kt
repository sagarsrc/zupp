package com.zupp.gestures.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zupp.gestures.data.WallpaperWashTone
import com.zupp.gestures.ui.theme.ZuppColors

/**
 * Full-screen canvas: graphite vertical gradient with two soft aurora glows.
 * Use as the root of every screen.
 */
@Composable
fun ZuppBackground(
    modifier: Modifier = Modifier,
    wallpaper: Boolean = false,
    solidBlack: Boolean = false,
    wallpaperScrim: Float? = null,
    wallpaperTone: WallpaperWashTone = WallpaperWashTone.AUTO,
    content: @Composable BoxScope.() -> Unit,
) {
    if (wallpaperScrim != null) {
        // Window behind is transparent, showing the real Android wallpaper. The wash opacity
        // comes straight from the user's slider (0 = untouched wallpaper). Wash colour follows
        // the selected tone: AUTO = cream in light / charcoal in dark, or a fixed tone.
        val light = !ZuppColors.darkSurfaces
        val base = when (wallpaperTone) {
            WallpaperWashTone.AUTO -> if (light) Color(0xFFEFECE4) else Color(0xFF05060A)
            WallpaperWashTone.CREAM -> Color(0xFFEFECE4)
            WallpaperWashTone.CHARCOAL -> Color(0xFF05060A)
        }
        val alpha = wallpaperScrim.coerceIn(0f, 1f)
        if (alpha <= 0.001f) {
            Box(modifier = modifier.fillMaxSize(), content = content)
            return
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(base.copy(alpha = alpha))
                .background(
                    Brush.verticalGradient(
                        0f to base.copy(alpha = alpha * 0.45f),
                        0.24f to Color.Transparent,
                        0.74f to Color.Transparent,
                        1f to base.copy(alpha = alpha * 0.55f),
                    )
                ),
            content = content,
        )
        return
    }
    if (solidBlack) {
        Box(
            modifier = modifier.fillMaxSize().background(Color.Black),
            content = content,
        )
        return
    }
    val base = if (wallpaper) {
        Modifier.background(
            Brush.verticalGradient(
                0f to Color(0xC2080A10),
                0.45f to Color(0xD907080B),
                1f to Color(0xF206070A),
            )
        )
    } else {
        val light = !ZuppColors.darkSurfaces
        val gradient = if (light) {
            Brush.verticalGradient(
                0f to Color(0xFFEFECE4),
                0.45f to Color(0xFFE9E6DE),
                1f to Color(0xFFE0DCD2),
            )
        } else {
            Brush.verticalGradient(
                0f to Color(0xFF10131B),
                0.45f to ZuppColors.Ink,
                1f to Color(0xFF06070A),
            )
        }
        Modifier
            .background(ZuppColors.Ink)
            .background(gradient)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(base)
            .background(
                Brush.radialGradient(
                    colors = listOf(ZuppColors.Accent.copy(alpha = if (wallpaper) 0.05f else if (ZuppColors.darkSurfaces) 0.10f else 0.06f), Color.Transparent),
                    radius = 900f,
                )
            ),
        content = content,
    )
}

/** Rounded panel with a hairline stroke. Optional click + press-scale. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f),
        label = "cardScale",
    )
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .then(
                if (ZuppColors.darkSurfaces) Modifier
                else Modifier.shadow(5.dp, shape, clip = false)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    if (ZuppColors.darkSurfaces) {
                        listOf(ZuppColors.Panel, ZuppColors.Panel, ZuppColors.PanelHi)
                    } else {
                        listOf(ZuppColors.Panel, ZuppColors.Panel, ZuppColors.Panel)
                    }
                )
            )
            .border(BorderStroke(1.dp, ZuppColors.Stroke), shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick,
                    )
                } else Modifier
            )
            .padding(contentPadding),
        content = content,
    )
}

/** Small uppercase tracking label used above sections. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.1.sp),
        color = ZuppColors.Muted,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

/** Screen header with optional back button and trailing actions. */
@Composable
fun ZuppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (onBack != null) 8.dp else 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = ZuppColors.Text,
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = ZuppColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZuppColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            content = actions,
        )
    }
}

/** Wraps content in a spring press-scale for custom tappable surfaces. */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 700f),
        label = "pressScale",
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        content = content,
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "primaryScale",
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(50))
            .background(if (enabled) ZuppColors.Accent else ZuppColors.PanelHi)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .heightIn(min = 44.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) ZuppColors.OnAccent else ZuppColors.Muted,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) ZuppColors.OnAccent else ZuppColors.Muted,
            maxLines = 1,
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "ghostScale",
    )
    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(50))
            .background(ZuppColors.PanelHi)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(50))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ZuppColors.Text,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = ZuppColors.Text,
            maxLines = 1,
        )
    }
}

/** Rounded icon tile used in lists and headers. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = ZuppColors.Accent,
    background: Color = ZuppColors.Accent.copy(alpha = 0.12f),
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(background)
            .border(1.dp, ZuppColors.Stroke, RoundedCornerShape(size * 0.32f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Small status chip, e.g. "Connected" / "Required". */
@Composable
fun StatusPill(
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val tint = if (active) ZuppColors.Accent else ZuppColors.Muted
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(tint.copy(alpha = 0.12f))
            .border(1.dp, tint.copy(alpha = 0.25f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Gesture,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon = icon, size = 48.dp, iconSize = 24.dp, tint = ZuppColors.Muted, background = ZuppColors.PanelHi)
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = ZuppColors.Text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = ZuppColors.Muted,
            textAlign = TextAlign.Center,
        )
    }
}

/** Circular translucent icon button used for chrome (settings gear, close, top-bar actions). */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    size: Dp = 42.dp,
    iconSize: Dp = 19.dp,
    tint: Color = ZuppColors.Text,
    background: Color = if (ZuppColors.darkSurfaces) {
        Color.White.copy(alpha = 0.09f)
    } else {
        Color.White.copy(alpha = 0.66f)
    },
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 700f),
        label = "glassIconPress",
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(background)
            .border(1.dp, ZuppColors.Stroke, CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics {
                role = Role.Button
                if (contentDescription != null) this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Compact pill chip used for edit-mode actions and selectors. */
@Composable
fun ZuppChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(50)
    val bg = if (primary) ZuppColors.Accent else ZuppColors.PanelHi.copy(alpha = 0.88f)
    val fg = if (primary) ZuppColors.OnAccent else ZuppColors.Text
    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, if (primary) ZuppColors.Accent else ZuppColors.Stroke, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 34.dp)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            maxLines = 1,
        )
    }
}

/** Hairline divider. */
@Composable
fun ZuppDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(ZuppColors.Stroke),
    )
}
