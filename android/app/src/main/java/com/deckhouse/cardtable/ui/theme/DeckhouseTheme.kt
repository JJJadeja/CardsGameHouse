package com.deckhouse.cardtable.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit

object DeckColors {
    val DeepBg = Color(0xFF061812)
    val FeltSurface = Color(0xFF0A2A1F)
    val FeltGlowCenter = Color(0xFF17523B)
    val WoodHighlight = Color(0xFF7B3F1F)
    val WoodMahogany = Color(0xFF4A220F)
    val WoodDeep = Color(0xFF281006)
    val CardContainer = Color(0xFF10382B)
    val GoldAccent = Color(0xFFEED27E)
    val GoldDark = Color(0xFFB78D33)
    val EmeraldHighlight = Color(0xFF34D399)
    val IvoryCard = Color(0xFFFAF8F2)
    val CardBevelEdge = Color(0xFFC8BCA4)
    val InkDark = Color(0xFF1A1306)
    val SuitRed = Color(0xFFDC2626)
    val RoseLoss = Color(0xFFF43F5E)
}

private val DarkScheme = darkColorScheme(
    primary = DeckColors.GoldAccent,
    onPrimary = DeckColors.InkDark,
    secondary = DeckColors.EmeraldHighlight,
    background = DeckColors.DeepBg,
    surface = DeckColors.FeltSurface,
    onBackground = Color.White,
    onSurface = Color.White
)

private val BaseTypography = Typography()
private val TightPlatformStyle = PlatformTextStyle(includeFontPadding = false)

private fun TextStyle.tight(): TextStyle = copy(
    lineHeight = TextUnit.Unspecified,
    platformStyle = TightPlatformStyle
)

private val DeckTypography = BaseTypography.copy(
    titleLarge = BaseTypography.titleLarge.tight(),
    titleMedium = BaseTypography.titleMedium.tight(),
    titleSmall = BaseTypography.titleSmall.tight(),
    bodyLarge = BaseTypography.bodyLarge.tight(),
    bodyMedium = BaseTypography.bodyMedium.tight(),
    bodySmall = BaseTypography.bodySmall.tight(),
    labelLarge = BaseTypography.labelLarge.tight(),
    labelMedium = BaseTypography.labelMedium.tight(),
    labelSmall = BaseTypography.labelSmall.tight()
)

@Composable
fun DeckhouseTheme(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val clampedDensity = Density(
        density = density.density,
        fontScale = density.fontScale.coerceIn(0.85f, 1.06f)
    )
    CompositionLocalProvider(LocalDensity provides clampedDensity) {
        MaterialTheme(
            colorScheme = DarkScheme,
            typography = DeckTypography,
            content = content
        )
    }
}
