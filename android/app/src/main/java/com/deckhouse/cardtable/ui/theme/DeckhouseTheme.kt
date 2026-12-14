package com.deckhouse.cardtable.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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

@Composable
fun DeckhouseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
