package com.shahmat.chess.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp

/**
 * SHAHMAT Editorial Luxury Color System
 * Dark Obsidian + Burnished Royal Gold (default) & Warm Ivory Parchment (light).
 */
object ShahmatPalette {
    val ObsidianBg = Color(0xFF0B0E13)
    val ObsidianSurface = Color(0xFF131820)
    val ObsidianElevated = Color(0xFF1B222D)
    val ObsidianBorder = Color(0xFF283140)
    val RoyalGold = Color(0xFFD4AF37)
    val RoyalGoldSoft = Color(0xFFE6C86E)
    val RoyalGoldMuted = Color(0x33D4AF37)
    val IvoryText = Color(0xFFF3EFE6)
    val SlateSecondary = Color(0xFF9AA3B2)
    val EmeraldAccent = Color(0xFF4CAF7D)
    val CrimsonAlert = Color(0xFFE05252)

    val LightParchmentBg = Color(0xFFF6F2EA)
    val LightParchmentSurface = Color(0xFFECE6D9)
    val LightParchmentElevated = Color(0xFFE2DAC9)
    val LightInk = Color(0xFF1A1917)
    val LightGold = Color(0xFF9A7619)
}

private val DarkScheme = darkColorScheme(
    primary = ShahmatPalette.RoyalGold,
    onPrimary = Color(0xFF141108),
    primaryContainer = Color(0xFF2E2610),
    onPrimaryContainer = ShahmatPalette.RoyalGoldSoft,
    secondary = Color(0xFF8DA2C0),
    onSecondary = Color(0xFF0F141C),
    background = ShahmatPalette.ObsidianBg,
    onBackground = ShahmatPalette.IvoryText,
    surface = ShahmatPalette.ObsidianSurface,
    onSurface = ShahmatPalette.IvoryText,
    surfaceVariant = ShahmatPalette.ObsidianElevated,
    onSurfaceVariant = ShahmatPalette.SlateSecondary,
    outline = ShahmatPalette.ObsidianBorder,
    error = ShahmatPalette.CrimsonAlert
)

private val HighContrastDarkScheme = DarkScheme.copy(
    primary = Color(0xFFFFDF5D),
    background = Color(0xFF000000),
    surface = Color(0xFF0E1014),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    outline = Color(0xFF606B7D)
)

private val LightScheme = lightColorScheme(
    primary = ShahmatPalette.LightGold,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDBB),
    onPrimaryContainer = Color(0xFF332504),
    secondary = Color(0xFF47586E),
    onSecondary = Color.White,
    background = ShahmatPalette.LightParchmentBg,
    onBackground = ShahmatPalette.LightInk,
    surface = ShahmatPalette.LightParchmentSurface,
    onSurface = ShahmatPalette.LightInk,
    surfaceVariant = ShahmatPalette.LightParchmentElevated,
    onSurfaceVariant = Color(0xFF565147),
    outline = Color(0xFFC8BFA8),
    error = Color(0xFFC62828)
)

private val EditorialTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun ShahmatTheme(
    darkTheme: Boolean = true,
    highContrast: Boolean = false,
    isArabicRtl: Boolean = true,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val scheme = when {
        darkTheme && highContrast -> HighContrastDarkScheme
        darkTheme -> DarkScheme
        else -> LightScheme
    }
    val direction = if (isArabicRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * fontScale).coerceIn(0.85f, 1.45f)
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides direction,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = EditorialTypography,
            content = content
        )
    }
}
