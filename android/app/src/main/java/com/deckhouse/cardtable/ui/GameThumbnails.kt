package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
        GameCategory.TRICK -> listOf(Color(0xFF14532D), Color(0xFF07251A))
        GameCategory.SHEDDING -> listOf(Color(0xFF1E3A5F), Color(0xFF0B1C33))
        GameCategory.CASINO -> listOf(Color(0xFF4C1D24), Color(0xFF210B10))
        GameCategory.PARTY -> listOf(Color(0xFF4A2B13), Color(0xFF211106))
        GameCategory.SOLO -> listOf(Color(0xFF233936), Color(0xFF0E1D1B))
        else -> listOf(Color(0xFF114231), Color(0xFF071F17))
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
            .background(Brush.linearGradient(colors = accentBg))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = ringColor.copy(alpha = 0.24f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.5f, size.height * 0.52f)
            )
            drawCircle(
                color = ringColor.copy(alpha = 0.45f),
                radius = size.minDimension * 0.42f,
                center = Offset(size.width * 0.5f, size.height * 0.52f),
                style = Stroke(width = 1.6f)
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
    val suitColor = if (card.suit.isRed) DeckColors.SuitRed else Color(0xFF0F172A)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = DeckColors.IvoryCard,
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        shadowElevation = 4.dp,
        modifier = modifier.size(width = 32.dp, height = 46.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = card.rank.label,
                    color = suitColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 9.sp
                )
            }
            Text(
                text = card.suit.symbol,
                color = suitColor,
                fontSize = 15.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}
