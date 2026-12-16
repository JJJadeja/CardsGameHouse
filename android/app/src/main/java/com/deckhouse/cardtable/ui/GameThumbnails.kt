package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.model.GameCategory
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun GameThumbnail(
    mode: GameMode,
    modifier: Modifier = Modifier
) {
    val (leftCard, rightCard) = mode.thumbnailCards()
    val accentBg = when (mode.category) {
        GameCategory.TRICK -> listOf(Color(0xFF155E34), Color(0xFF062116))
        GameCategory.SHEDDING -> listOf(Color(0xFF1D426E), Color(0xFF0A192E))
        GameCategory.CASINO -> listOf(Color(0xFF5D1F27), Color(0xFF210A0E))
        GameCategory.PARTY -> listOf(Color(0xFF5C3316), Color(0xFF221106))
        GameCategory.SOLO -> listOf(Color(0xFF24433F), Color(0xFF0B1C1A))
        else -> listOf(Color(0xFF134D38), Color(0xFF061E15))
    }
    val ringColor = when (mode.category) {
        GameCategory.TRICK -> DeckColors.GoldAccent
        GameCategory.SHEDDING -> Color(0xFF38BDF8)
        GameCategory.CASINO -> Color(0xFFF59E0B)
        GameCategory.PARTY -> Color(0xFFFB7185)
        GameCategory.SOLO -> DeckColors.EmeraldHighlight
        else -> DeckColors.GoldAccent
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = 74.dp, height = 66.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.radialGradient(colors = accentBg))
            .border(1.2.dp, ringColor.copy(alpha = 0.62f), RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = ringColor.copy(alpha = 0.18f),
                radius = size.minDimension * 0.43f,
                center = Offset(size.width * 0.5f, size.height * 0.52f)
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.52f),
                radius = size.minDimension * 0.43f,
                center = Offset(size.width * 0.5f, size.height * 0.52f),
                style = Stroke(width = 1.4f)
            )
        }

        MiniThumbnailCard(
            card = leftCard,
            modifier = Modifier
                .offset(x = (-10).dp, y = 2.dp)
                .rotate(-10f)
        )
        MiniThumbnailCard(
            card = rightCard,
            modifier = Modifier
                .offset(x = 10.dp, y = (-1).dp)
                .rotate(9f)
        )
    }
}

@Composable
private fun MiniThumbnailCard(
    card: PlayingCard,
    modifier: Modifier = Modifier
) {
    val suitColor = if (card.suit.isRed) Color(0xFFB91C1C) else Color(0xFF0F172A)
    val suitPath = remember { Path() }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xFFFFFCF5),
        border = BorderStroke(1.dp, Color(0xFFD6CBB8)),
        shadowElevation = 4.dp,
        modifier = modifier.size(width = 33.dp, height = 47.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFFFFFEFA), Color(0xFFFAF4E6), Color(0xFFF3EBD8))
                    )
                )
                .padding(2.5.dp)
                .border(0.65.dp, DeckColors.GoldDark.copy(alpha = 0.42f), RoundedCornerShape(4.dp))
                .padding(2.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = card.rank.label,
                    color = suitColor,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 8.5.sp,
                    maxLines = 1,
                    softWrap = false
                )
                Canvas(modifier = Modifier.size(6.dp)) {
                    drawSuitVector(
                        suit = card.suit,
                        cx = size.width * 0.5f,
                        cy = size.height * 0.5f,
                        r = size.minDimension * 0.42f,
                        color = suitColor,
                        path = suitPath
                    )
                }
            }

            // Crisp vector center emblem (zero Android system emojis)
            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = 1.dp, y = 3.dp)
                    .size(16.dp)
            ) {
                drawSuitVector(
                    suit = card.suit,
                    cx = size.width * 0.5f,
                    cy = size.height * 0.5f,
                    r = size.minDimension * 0.42f,
                    color = suitColor,
                    path = suitPath
                )
            }
        }
    }
}
