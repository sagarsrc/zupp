package com.zupp.gestures.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Zupp brand tokens. Dark-first, graphite canvas with a single signal-lime accent. */
object ZuppColors {
    val Ink = Color(0xFF07080B)
    val InkSoft = Color(0xFF0C0E13)
    val Panel = Color(0xFF12141A)
    val PanelHi = Color(0xFF1A1D26)
    val Stroke = Color(0x1FFFFFFF)
    val StrokeStrong = Color(0x33FFFFFF)
    val Text = Color(0xFFF4F5F7)
    val Muted = Color(0xFF9298A6)
    val DefaultAccent = Color(0xFFC9F73A)

    /** Accent token; may be replaced by a wallpaper-derived colour via ZuppTheme(dynamicAccent). */
    var Accent: Color by mutableStateOf(DefaultAccent)
        internal set

    val OnAccent = Color(0xFF0B0F02)
    val Violet = Color(0xFFA78BFA)
    val Teal = Color(0xFF5EEAD4)
    val Danger = Color(0xFFFF6B6B)
    val Scrim = Color(0xCC05060A)
}

private val ZuppDarkScheme = darkColorScheme(
    primary = ZuppColors.Accent,
    onPrimary = ZuppColors.OnAccent,
    primaryContainer = ZuppColors.Accent.copy(alpha = 0.18f),
    onPrimaryContainer = ZuppColors.Accent,
    secondary = ZuppColors.Violet,
    onSecondary = Color(0xFF120C2B),
    secondaryContainer = ZuppColors.Violet.copy(alpha = 0.18f),
    onSecondaryContainer = ZuppColors.Violet,
    tertiary = ZuppColors.Teal,
    onTertiary = Color(0xFF04201C),
    background = ZuppColors.Ink,
    onBackground = ZuppColors.Text,
    surface = ZuppColors.Panel,
    onSurface = ZuppColors.Text,
    surfaceVariant = ZuppColors.PanelHi,
    onSurfaceVariant = ZuppColors.Muted,
    surfaceContainer = ZuppColors.Panel,
    surfaceContainerHigh = ZuppColors.PanelHi,
    surfaceContainerHighest = ZuppColors.PanelHi,
    surfaceContainerLow = ZuppColors.InkSoft,
    surfaceContainerLowest = ZuppColors.Ink,
    outline = ZuppColors.StrokeStrong,
    outlineVariant = ZuppColors.Stroke,
    error = ZuppColors.Danger,
    onError = Color(0xFF2A0606),
    scrim = ZuppColors.Scrim,
)

private val ZuppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 76.sp,
        lineHeight = 80.sp,
        letterSpacing = (-2.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-1.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.4.sp,
    ),
)

private val ZuppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun ZuppTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicAccent: Color? = null,
    content: @Composable () -> Unit,
) {
    val accent = dynamicAccent ?: ZuppColors.DefaultAccent
    SideEffect { ZuppColors.Accent = accent }
    MaterialTheme(
        colorScheme = ZuppDarkScheme,
        typography = ZuppTypography,
        shapes = ZuppShapes,
        content = content,
    )
}
