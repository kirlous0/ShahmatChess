package com.shahmat.chess.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ============================================================================
// SHAHMAT Editorial Luxury Design Tokens (Obsidian, Ivory, Champagne Gold, Emerald)
// ============================================================================

val RoyalGold = Color(0xFFD4AF37)
val RoyalGoldLight = Color(0xFFEBD17A)
val RoyalGoldMuted = Color(0xFF9E7F22)
val ObsidianBg = Color(0xFF0B0E14)
val ObsidianSurface = Color(0xFF131822)
val ObsidianCard = Color(0xFF1A2130)
val ObsidianElevated = Color(0xFF222B3D)
val IvoryBg = Color(0xFFF6F3EC)
val IvorySurface = Color(0xFFFFFFFF)
val IvoryCard = Color(0xFFEDE7DA)
val EmeraldAccent = Color(0xFF10B981)
val RubyDanger = Color(0xFFEF4444)
val AmberWarning = Color(0xFFF59E0B)
val CyanBrilliant = Color(0xFF22D3EE)

object ShahmatPalette {
    val RoyalGold = com.shahmat.chess.ui.RoyalGold
    val RoyalGoldLight = com.shahmat.chess.ui.RoyalGoldLight
    val RoyalGoldMuted = com.shahmat.chess.ui.RoyalGoldMuted
    val ObsidianBg = com.shahmat.chess.ui.ObsidianBg
    val ObsidianSurface = com.shahmat.chess.ui.ObsidianSurface
    val ObsidianCard = com.shahmat.chess.ui.ObsidianCard
    val EmeraldAccent = com.shahmat.chess.ui.EmeraldAccent
    val CrimsonAlert = com.shahmat.chess.ui.RubyDanger
    val AmberWarning = com.shahmat.chess.ui.AmberWarning
    val CyanBrilliant = com.shahmat.chess.ui.CyanBrilliant
}

fun moveCategoryColor(category: com.shahmat.chess.classification.MoveCategory, colorBlindSafe: Boolean = false): Color {
    if (!colorBlindSafe) return Color(category.hexColor)
    // Okabe-Ito color-blind-safe high-distinction palette
    return when (category) {
        com.shahmat.chess.classification.MoveCategory.BRILLIANT -> Color(0xFF56B4E9)
        com.shahmat.chess.classification.MoveCategory.GREAT -> Color(0xFF0072B2)
        com.shahmat.chess.classification.MoveCategory.BEST -> Color(0xFF009E73)
        com.shahmat.chess.classification.MoveCategory.EXCELLENT -> Color(0xFF44AA99)
        com.shahmat.chess.classification.MoveCategory.GOOD -> Color(0xFF88CCEE)
        com.shahmat.chess.classification.MoveCategory.BOOK -> Color(0xFFE69F00)
        com.shahmat.chess.classification.MoveCategory.FORCED -> Color(0xFF999999)
        com.shahmat.chess.classification.MoveCategory.INACCURACY -> Color(0xFFF0E442)
        com.shahmat.chess.classification.MoveCategory.MISTAKE -> Color(0xFFE69F00)
        com.shahmat.chess.classification.MoveCategory.MISS -> Color(0xFFCC79A7)
        com.shahmat.chess.classification.MoveCategory.BLUNDER -> Color(0xFFD55E00)
    }
}

@Immutable
data class ShahmatSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp
)

@Immutable
data class ShahmatRadii(
    val sm: Dp = 10.dp,
    val md: Dp = 14.dp,
    val lg: Dp = 20.dp,
    val xl: Dp = 26.dp
)

@Immutable
data class ShahmatDesignTokens(
    val spacing: ShahmatSpacing = ShahmatSpacing(),
    val radii: ShahmatRadii = ShahmatRadii(),
    val cardBorderSubtle: Color = Color(0x24D4AF37),
    val cardBorderStrong: Color = Color(0x66D4AF37),
    val dividerSubtle: Color = Color(0x1FFFFFFF),
    val success: Color = EmeraldAccent,
    val warning: Color = AmberWarning,
    val danger: Color = RubyDanger,
    val brilliant: Color = CyanBrilliant
)

val LocalShahmatTokens = staticCompositionLocalOf { ShahmatDesignTokens() }

private val DarkLuxuryScheme = darkColorScheme(
    primary = RoyalGold,
    onPrimary = Color(0xFF12100B),
    primaryContainer = Color(0xFF332910),
    onPrimaryContainer = RoyalGoldLight,
    secondary = EmeraldAccent,
    onSecondary = Color(0xFF041F16),
    secondaryContainer = Color(0xFF113528),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFF60A5FA),
    background = ObsidianBg,
    onBackground = Color(0xFFF1F5F9),
    surface = ObsidianSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = ObsidianCard,
    onSurfaceVariant = Color(0xFFB6C2D2),
    outline = Color(0xFF334155),
    error = RubyDanger,
    onError = Color.White
)

private val HighContrastScheme = darkColorScheme(
    primary = Color(0xFFFFEA00),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF3D3700),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF00E676),
    onSecondary = Color.Black,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color(0xFF0D0D0D),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFFF5F5F5),
    outline = Color(0xFFFFEA00),
    error = Color(0xFFFF5252),
    onError = Color.Black
)

private val LightLuxuryScheme = lightColorScheme(
    primary = Color(0xFF8C6511),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF8E7B9),
    onPrimaryContainer = Color(0xFF2B1E02),
    secondary = Color(0xFF0D7A56),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    background = IvoryBg,
    onBackground = Color(0xFF171A21),
    surface = IvorySurface,
    onSurface = Color(0xFF171A21),
    surfaceVariant = IvoryCard,
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val ShahmatTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.5.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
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
    val colors = when {
        highContrast -> HighContrastScheme
        darkTheme -> DarkLuxuryScheme
        else -> LightLuxuryScheme
    }
    val tokens = ShahmatDesignTokens(
        cardBorderSubtle = if (darkTheme) Color(0x28D4AF37) else Color(0x228C6511),
        cardBorderStrong = if (darkTheme) Color(0x77D4AF37) else Color(0x668C6511),
        dividerSubtle = if (darkTheme) Color(0x18FFFFFF) else Color(0x16000000)
    )
    val layoutDirection = if (isArabicRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * fontScale).coerceIn(0.85f, 1.35f)
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalDensity provides scaledDensity,
        LocalShahmatTokens provides tokens
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = ShahmatTypography,
            content = content
        )
    }
}

// ============================================================================
// Reusable Editorial Luxury UI Components
// ============================================================================

@Composable
fun ShahmatTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = backContentDescription,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(4.dp))
            } else {
                Spacer(Modifier.width(6.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

@Composable
fun ShahmatLuxuryCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalShahmatTokens.current
    val shape = RoundedCornerShape(tokens.radii.lg)
    val clickMod = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else Modifier

    Surface(
        modifier = modifier.then(clickMod),
        shape = shape,
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        border = BorderStroke(
            width = if (highlighted) 1.4.dp else 1.dp,
            color = if (highlighted) tokens.cardBorderStrong else tokens.cardBorderSubtle
        )
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun ShahmatSectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun ShahmatPillBadge(
    text: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accentColor
        )
    }
}

@Composable
fun ShahmatStatTile(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
