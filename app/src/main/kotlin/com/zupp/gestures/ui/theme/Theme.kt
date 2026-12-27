package com.zupp.gestures.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zupp.gestures.data.AccentPreference
import com.zupp.gestures.data.AppearanceResolver
import com.zupp.gestures.data.SystemThemeMode

/**
 * Zupp brand tokens. Snapshots are reactive `mutableStateOf` values updated by [ZuppTheme]
 * so every existing call site recomposes when the active palette (dark/light, accent source)
 * changes.
 */
object ZuppColors {
    var Ink: Color by mutableStateOf(Color(0xFF07080B))
        internal set
    var InkSoft: Color by mutableStateOf(Color(0xFF0C0E13))
        internal set
    var Panel: Color by mutableStateOf(Color(0xFF12141A))
        internal set
    var PanelHi: Color by mutableStateOf(Color(0xFF1A1D26))
        internal set
    var Stroke: Color by mutableStateOf(Color(0x1FFFFFFF))
        internal set
    var StrokeStrong: Color by mutableStateOf(Color(0x33FFFFFF))
        internal set
    var Text: Color by mutableStateOf(Color(0xFFF4F5F7))
        internal set
    var Muted: Color by mutableStateOf(Color(0xFF9298A6))
        internal set

    /** Fixed brand constants (never change with theme). */
    val DefaultAccent = Color(0xFFC9F73A)
    val Violet = Color(0xFFA78BFA)
    val Teal = Color(0xFF5EEAD4)
    val Danger = Color(0xFFFF6B6B)

    /** Accent token; replaced by [ZuppTheme] depending on the user's accent preference. */
    var Accent: Color by mutableStateOf(DefaultAccent)
        internal set

    var OnAccent: Color by mutableStateOf(Color(0xFF0B0F02))
        internal set

    /** True when the active palette is a dark surface palette; false on light surfaces. */
    var darkSurfaces: Boolean by mutableStateOf(true)
        internal set

    var Scrim: Color by mutableStateOf(Color(0xCC05060A))
        internal set
}

/** Resolved colour tokens for the active palette. */
private data class ZuppPalette(
    val ink: Color,
    val inkSoft: Color,
    val panel: Color,
    val panelHi: Color,
    val stroke: Color,
    val strokeStrong: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val scrim: Color,
)

private val ClassicOnAccent = Color(0xFF0B0F02)
private val ClassicScrim = Color(0xCC05060A)

private fun resolvePalette(
    accentPreference: AccentPreference,
    dark: Boolean,
    dynamicDark: ColorScheme,
    dynamicLight: ColorScheme,
): ZuppPalette {
    val d = dynamicDark
    val l = dynamicLight
    return when (accentPreference) {
        AccentPreference.SYSTEM -> if (dark) {
            ZuppPalette(
                ink = Color(0xFF07080B),
                inkSoft = d.surfaceContainerLow,
                panel = d.surfaceContainer,
                panelHi = d.surfaceContainerHigh,
                stroke = d.outlineVariant,
                strokeStrong = d.outline,
                text = d.onSurface,
                muted = d.onSurfaceVariant,
                accent = d.primary,
                onAccent = d.onPrimary,
                scrim = d.scrim,
            )
        } else {
            ZuppPalette(
                ink = Color(0xFFF7F6F2),
                inkSoft = l.surfaceContainerLow,
                panel = l.surface,
                panelHi = l.surfaceContainerHigh,
                stroke = Color(0x14000000),
                strokeStrong = Color(0x33000000),
                text = l.onSurface,
                muted = l.onSurfaceVariant,
                accent = l.primary,
                onAccent = l.onPrimary,
                scrim = l.scrim,
            )
        }

        AccentPreference.WALLPAPER -> if (dark) {
            ZuppPalette(
                ink = Color(0xFF07080B),
                inkSoft = Color(0xFF0C0E13),
                panel = Color(0xFF14161C),
                panelHi = Color(0xFF1C2028),
                stroke = Color(0x14FFFFFF),
                strokeStrong = Color(0x2EFFFFFF),
                text = Color(0xFFF4F5F7),
                muted = Color(0xFF9AA0AE),
                accent = d.primary,
                onAccent = d.onPrimary,
                scrim = ClassicScrim,
            )
        } else {
            ZuppPalette(
                ink = Color(0xFFF7F6F2),
                inkSoft = Color(0xFFFBFBF9),
                panel = Color.White,
                panelHi = Color(0xFFF0F1F5),
                stroke = Color(0x1A000000),
                strokeStrong = Color(0x33000000),
                text = Color(0xFF14161A),
                muted = Color(0xFF565C68),
                accent = l.primary,
                onAccent = l.onPrimary,
                scrim = Color(0x99000000),
            )
        }

        AccentPreference.DEFAULT -> if (dark) {
            ZuppPalette(
                ink = Color(0xFF07080B),
                inkSoft = Color(0xFF0C0E13),
                panel = Color(0xFF12141A),
                panelHi = Color(0xFF1A1D26),
                stroke = Color(0x1FFFFFFF),
                strokeStrong = Color(0x33FFFFFF),
                text = Color(0xFFF4F5F7),
                muted = Color(0xFF9298A6),
                accent = ZuppColors.DefaultAccent,
                onAccent = ClassicOnAccent,
                scrim = ClassicScrim,
            )
        } else {
            ZuppPalette(
                ink = Color(0xFFF7F6F2),
                inkSoft = Color(0xFFFBFBF9),
                panel = Color.White,
                panelHi = Color(0xFFF0F1F5),
                stroke = Color(0x1A000000),
                strokeStrong = Color(0x33000000),
                text = Color(0xFF14161A),
                muted = Color(0xFF565C68),
                accent = Color(0xFF3B5A00),
                onAccent = Color.White,
                scrim = Color(0x99000000),
            )
        }
    }
}

private fun materialScheme(palette: ZuppPalette, dark: Boolean): ColorScheme {
    val accent = palette.accent
    return if (dark) {
        darkColorScheme(
            primary = accent,
            onPrimary = palette.onAccent,
            primaryContainer = accent.copy(alpha = 0.16f),
            onPrimaryContainer = accent,
            secondary = accent,
            onSecondary = palette.onAccent,
            secondaryContainer = accent.copy(alpha = 0.16f),
            onSecondaryContainer = accent,
            tertiary = ZuppColors.Teal,
            onTertiary = Color(0xFF04201C),
            background = palette.ink,
            onBackground = palette.text,
            surface = palette.panel,
            onSurface = palette.text,
            surfaceVariant = palette.panelHi,
            onSurfaceVariant = palette.muted,
            surfaceContainer = palette.panel,
            surfaceContainerHigh = palette.panelHi,
            surfaceContainerHighest = palette.panelHi,
            surfaceContainerLow = palette.inkSoft,
            surfaceContainerLowest = palette.ink,
            outline = palette.strokeStrong,
            outlineVariant = palette.stroke,
            error = ZuppColors.Danger,
            onError = Color(0xFF2A0606),
            scrim = palette.scrim,
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = palette.onAccent,
            primaryContainer = accent.copy(alpha = 0.16f),
            onPrimaryContainer = accent,
            secondary = accent,
            onSecondary = palette.onAccent,
            secondaryContainer = accent.copy(alpha = 0.16f),
            onSecondaryContainer = accent,
            tertiary = ZuppColors.Teal,
            onTertiary = Color.White,
            background = palette.ink,
            onBackground = palette.text,
            surface = palette.panel,
            onSurface = palette.text,
            surfaceVariant = palette.panelHi,
            onSurfaceVariant = palette.muted,
            surfaceContainer = palette.panel,
            surfaceContainerHigh = palette.panelHi,
            surfaceContainerHighest = palette.panelHi,
            surfaceContainerLow = palette.inkSoft,
            surfaceContainerLowest = palette.ink,
            outline = palette.strokeStrong,
            outlineVariant = palette.stroke,
            error = ZuppColors.Danger,
            onError = Color.White,
            scrim = palette.scrim,
        )
    }
}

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
    appThemeMode: SystemThemeMode = SystemThemeMode.SYSTEM,
    accentPreference: AccentPreference = AccentPreference.SYSTEM,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = AppearanceResolver.resolveDarkMode(appThemeMode, systemDark)
    val dynamicSchemes = remember(context) {
        dynamicDarkColorScheme(context) to dynamicLightColorScheme(context)
    }
    val palette = resolvePalette(
        accentPreference = accentPreference,
        dark = dark,
        dynamicDark = dynamicSchemes.first,
        dynamicLight = dynamicSchemes.second,
    )
    val scheme = materialScheme(palette, dark)
    SideEffect {
        ZuppColors.Ink = palette.ink
        ZuppColors.InkSoft = palette.inkSoft
        ZuppColors.Panel = palette.panel
        ZuppColors.PanelHi = palette.panelHi
        ZuppColors.Stroke = palette.stroke
        ZuppColors.StrokeStrong = palette.strokeStrong
        ZuppColors.Text = palette.text
        ZuppColors.Muted = palette.muted
        ZuppColors.Accent = palette.accent
        ZuppColors.OnAccent = palette.onAccent
        ZuppColors.Scrim = palette.scrim
        ZuppColors.darkSurfaces = dark
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = ZuppTypography,
        shapes = ZuppShapes,
        content = content,
    )
}
