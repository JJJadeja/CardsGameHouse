package com.deckhouse.cardtable.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.FeltTheme
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import com.deckhouse.cardtable.ui.theme.DeckColors

/**
 * Generates collision-free keys per card instance (handles 2-deck games while staying stable across reorders/plays).
 */
internal fun stableCardKeys(cards: List<PlayingCard>): List<String> {
    val counts = HashMap<String, Int>(cards.size)
    return cards.map { c ->
        val seen = (counts[c.id] ?: 0) + 1
        counts[c.id] = seen
        "${c.id}#$seen"
    }
}

/**
 * Cached luxury lounge room + mahogany wood rail + stitched leather bumper + illuminated felt table.
 */
@Composable
internal fun ClubhouseTableContainer(
    feltTheme: FeltTheme,
    isLandscape: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    val feltBase = Color(feltTheme.hex)
    val feltCenterGlow = remember(feltTheme) {
        Color(
            red = (feltBase.red + 0.08f).coerceAtMost(1f),
            green = (feltBase.green + 0.12f).coerceAtMost(1f),
            blue = (feltBase.blue + 0.07f).coerceAtMost(1f),
            alpha = 1f
        )
    }

    // Outer Lounge Room backdrop fills 100% edge-to-edge behind Android status & navigation bars
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val roomBg = Brush.radialGradient(
                    colors = listOf(Color(0xFF1D1009), Color(0xFF0B0A08), Color(0xFF050807)),
                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                    radius = size.maxDimension * 0.85f
                )
                onDrawBehind {
                    drawRect(roomBg)
                }
            }
            .safeDrawingPadding()
            .padding(if (isLandscape) 6.dp else 5.dp)
    ) {
        // Mahogany Wood Table Bezel with cached grain & brass corner rivets
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(26.dp))
                .drawWithCache {
                    val woodBrush = Brush.linearGradient(
                        colors = listOf(DeckColors.WoodHighlight, DeckColors.WoodMahogany, DeckColors.WoodDeep)
                    )
                    val grainColor = Color(0xFFFFE0A6).copy(alpha = 0.04f)
                    onDrawBehind {
                        drawRect(woodBrush)
                        var gx = 16f
                        while (gx < size.width) {
                            drawLine(grainColor, Offset(gx, 0f), Offset(gx + 18f, size.height), strokeWidth = 2f)
                            gx += 32f
                        }
                        val studOffset = 11f
                        val w = size.width
                        val h = size.height
                        listOf(
                            Offset(studOffset, studOffset),
                            Offset(w - studOffset, studOffset),
                            Offset(studOffset, h - studOffset),
                            Offset(w - studOffset, h - studOffset)
                        ).forEach { c ->
                            drawCircle(DeckColors.GoldDark, radius = 4.4f, center = c)
                            drawCircle(DeckColors.GoldAccent, radius = 2.4f, center = c - Offset(0.6f, 0.6f))
                        }
                    }
                }
                .padding(if (isLandscape) 8.dp else 6.dp)
        ) {
            // Cushioned Leather Bumper Ring + Felt Surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .border(2.dp, Color(0xFF1A0D08), RoundedCornerShape(22.dp))
                    .border(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.52f), RoundedCornerShape(22.dp))
                    .drawWithCache {
                        val feltGradient = Brush.radialGradient(
                            colors = listOf(feltCenterGlow, feltBase, DeckColors.DeepBg),
                            center = Offset(size.width * 0.5f, size.height * 0.44f),
                            radius = size.maxDimension * 0.65f
                        )
                        val weaveColor = Color.White.copy(alpha = 0.022f)
                        val w = size.width
                        val h = size.height
                        val insetX = w * 0.06f
                        val insetY = h * 0.12f
                        val trackW = (w - insetX * 2f).coerceAtLeast(40f)
                        val trackH = (h - insetY * 2f).coerceAtLeast(40f)
                        val corner = minOf(trackW, trackH) * 0.44f
                        onDrawBehind {
                            drawRect(feltGradient)
                            var wx = -h
                            while (wx < w + h) {
                                drawLine(weaveColor, Offset(wx, 0f), Offset(wx + h, h), strokeWidth = 1.1f)
                                wx += 22f
                            }
                            // Recessed oval table shadow + gold dual racetrack
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.26f),
                                topLeft = Offset(insetX - 2f, insetY - 2f),
                                size = Size(trackW + 4f, trackH + 4f),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 8f)
                            )
                            drawRoundRect(
                                color = DeckColors.GoldAccent.copy(alpha = 0.34f),
                                topLeft = Offset(insetX, insetY),
                                size = Size(trackW, trackH),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 2.0f)
                            )
                            drawRoundRect(
                                color = DeckColors.GoldAccent.copy(alpha = 0.14f),
                                topLeft = Offset(insetX + 7f, insetY + 7f),
                                size = Size((trackW - 14f).coerceAtLeast(20f), (trackH - 14f).coerceAtLeast(20f)),
                                cornerRadius = CornerRadius((corner - 6f).coerceAtLeast(8f), (corner - 6f).coerceAtLeast(8f)),
                                style = Stroke(width = 1.0f)
                            )
                            // Center table watermark emblem
                            drawCircle(
                                color = DeckColors.GoldAccent.copy(alpha = 0.06f),
                                radius = minOf(trackW, trackH) * 0.16f,
                                center = Offset(w * 0.5f, h * 0.48f),
                                style = Stroke(width = 1.5f)
                            )
                        }
                    }
                    .padding(if (isLandscape) 8.dp else 7.dp),
                content = content
            )
        }
    }
}

internal fun directionalEntryOffset(seatIndex: Int, totalSeats: Int): Pair<Float, Float> {
    if (seatIndex == 0) return 0f to 58f
    if (totalSeats <= 2) return 0f to -58f
    val half = totalSeats / 2f
    return when {
        seatIndex < half -> -64f to -14f
        seatIndex.toFloat() == half -> 0f to -58f
        else -> 64f to -14f
    }
}

@Composable
internal fun SmoothTrickCard(
    card: PlayingCard,
    isCompactTrick: Boolean = false,
    seatLabel: String? = null,
    entryOffsetX: Float = 0f,
    entryOffsetY: Float = -42f,
    isLatest: Boolean = false,
    modifier: Modifier = Modifier
) {
    val offsetX = remember(card.id) { Animatable(entryOffsetX) }
    val offsetY = remember(card.id) { Animatable(entryOffsetY) }
    val popScale = remember(card.id) { Animatable(0.84f) }
    val popAlpha = remember(card.id) { Animatable(0.25f) }
    LaunchedEffect(card.id) {
        offsetX.animateTo(0f, tween(durationMillis = 400, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        offsetY.animateTo(0f, tween(durationMillis = 400, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        popAlpha.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.graphicsLayer {
            translationX = offsetX.value
            translationY = offsetY.value
            scaleX = popScale.value
            scaleY = popScale.value
            alpha = popAlpha.value
        }
    ) {
        Box(
            modifier = if (isLatest) {
                Modifier
                    .border(2.dp, DeckColors.GoldAccent, RoundedCornerShape(11.dp))
                    .padding(1.5.dp)
            } else {
                Modifier
            }
        ) {
            OriginalPlayingCardView(
                card = card,
                isPlayable = true,
                isCompactTrick = isCompactTrick
            )
        }
        if (!seatLabel.isNullOrBlank()) {
            Text(
                text = seatLabel,
                color = if (isLatest) DeckColors.GoldAccent else Color.White.copy(alpha = 0.85f),
                fontSize = if (isLatest) 9.sp else 8.5.sp,
                fontWeight = if (isLatest) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Fast cached vector suit renderer replacing heavy BoxWithConstraints + 10 nested Text composables per card.
 */
@Composable
internal fun FastVectorPipCanvas(
    rank: Rank,
    suit: Suit,
    color: Color,
    isCompactTrick: Boolean
) {
    val coords = remember(rank) { fastPipCoordinates(fastSuitCountForRank(rank)) }
    val glyphPath = remember { Path() }
    val baseRadiusFactor = when {
        isCompactTrick && coords.size <= 5 -> 0.145f
        isCompactTrick -> 0.120f
        coords.size <= 5 -> 0.155f
        else -> 0.130f
    }

    Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
        val w = size.width
        val h = size.height
        val pipR = minOf(w, h) * baseRadiusFactor
        coords.forEach { (xf, yf, inverted) ->
            val cx = w * xf
            val cy = h * yf
            if (inverted) {
                rotate(degrees = 180f, pivot = Offset(cx, cy)) {
                    drawSuitVector(suit, cx, cy, pipR, color, glyphPath)
                }
            } else {
                drawSuitVector(suit, cx, cy, pipR, color, glyphPath)
            }
        }
    }
}

private fun DrawScope.drawSuitVector(
    suit: Suit,
    cx: Float,
    cy: Float,
    r: Float,
    color: Color,
    path: Path
) {
    path.reset()
    when (suit) {
        Suit.DIAMONDS -> {
            path.moveTo(cx, cy - r * 1.15f)
            path.lineTo(cx + r * 0.90f, cy)
            path.lineTo(cx, cy + r * 1.15f)
            path.lineTo(cx - r * 0.90f, cy)
            path.close()
            drawPath(path, color)
        }
        Suit.HEARTS -> {
            val topY = cy - r * 0.35f
            path.moveTo(cx, cy + r * 1.05f)
            path.cubicTo(cx - r * 1.35f, cy + r * 0.25f, cx - r * 1.15f, topY - r * 0.85f, cx, topY - r * 0.05f)
            path.cubicTo(cx + r * 1.15f, topY - r * 0.85f, cx + r * 1.35f, cy + r * 0.25f, cx, cy + r * 1.05f)
            path.close()
            drawPath(path, color)
        }
        Suit.SPADES -> {
            val botY = cy + r * 0.35f
            path.moveTo(cx, cy - r * 1.10f)
            path.cubicTo(cx - r * 1.35f, cy - r * 0.20f, cx - r * 1.10f, botY + r * 0.65f, cx, botY - r * 0.05f)
            path.cubicTo(cx + r * 1.10f, botY + r * 0.65f, cx + r * 1.35f, cy - r * 0.20f, cx, cy - r * 1.10f)
            path.close()
            drawPath(path, color)
            // Stem
            path.reset()
            path.moveTo(cx - r * 0.14f, botY - r * 0.10f)
            path.lineTo(cx + r * 0.14f, botY - r * 0.10f)
            path.lineTo(cx + r * 0.34f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.34f, cy + r * 1.05f)
            path.close()
            drawPath(path, color)
        }
        Suit.CLUBS -> {
            drawCircle(color, radius = r * 0.48f, center = Offset(cx, cy - r * 0.45f))
            drawCircle(color, radius = r * 0.46f, center = Offset(cx - r * 0.46f, cy + r * 0.14f))
            drawCircle(color, radius = r * 0.46f, center = Offset(cx + r * 0.46f, cy + r * 0.14f))
            path.moveTo(cx - r * 0.14f, cy)
            path.lineTo(cx + r * 0.14f, cy)
            path.lineTo(cx + r * 0.34f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.34f, cy + r * 1.05f)
            path.close()
            drawPath(path, color)
        }
    }
}

private fun fastSuitCountForRank(rank: Rank): Int = when (rank) {
    Rank.TWO -> 2
    Rank.THREE -> 3
    Rank.FOUR -> 4
    Rank.FIVE -> 5
    Rank.SIX -> 6
    Rank.SEVEN -> 7
    Rank.EIGHT -> 8
    Rank.NINE -> 9
    Rank.TEN -> 10
    else -> 1
}

private fun fastPipCoordinates(count: Int): List<Triple<Float, Float, Boolean>> = when (count) {
    2 -> listOf(Triple(0.5f, 0.22f, false), Triple(0.5f, 0.78f, true))
    3 -> listOf(Triple(0.5f, 0.19f, false), Triple(0.5f, 0.5f, false), Triple(0.5f, 0.81f, true))
    4 -> listOf(
        Triple(0.30f, 0.21f, false), Triple(0.70f, 0.21f, false),
        Triple(0.30f, 0.79f, true), Triple(0.70f, 0.79f, true)
    )
    5 -> listOf(
        Triple(0.30f, 0.20f, false), Triple(0.70f, 0.20f, false),
        Triple(0.5f, 0.5f, false),
        Triple(0.30f, 0.80f, true), Triple(0.70f, 0.80f, true)
    )
    6 -> listOf(
        Triple(0.30f, 0.19f, false), Triple(0.70f, 0.19f, false),
        Triple(0.30f, 0.5f, false), Triple(0.70f, 0.5f, false),
        Triple(0.30f, 0.81f, true), Triple(0.70f, 0.81f, true)
    )
    7 -> listOf(
        Triple(0.30f, 0.19f, false), Triple(0.70f, 0.19f, false),
        Triple(0.5f, 0.34f, false),
        Triple(0.30f, 0.5f, false), Triple(0.70f, 0.5f, false),
        Triple(0.30f, 0.81f, true), Triple(0.70f, 0.81f, true)
    )
    8 -> listOf(
        Triple(0.30f, 0.19f, false), Triple(0.70f, 0.19f, false),
        Triple(0.5f, 0.34f, false),
        Triple(0.30f, 0.5f, false), Triple(0.70f, 0.5f, false),
        Triple(0.5f, 0.66f, true),
        Triple(0.30f, 0.81f, true), Triple(0.70f, 0.81f, true)
    )
    9 -> listOf(
        Triple(0.30f, 0.17f, false), Triple(0.70f, 0.17f, false),
        Triple(0.30f, 0.38f, false), Triple(0.70f, 0.38f, false),
        Triple(0.5f, 0.5f, false),
        Triple(0.30f, 0.62f, true), Triple(0.70f, 0.62f, true),
        Triple(0.30f, 0.83f, true), Triple(0.70f, 0.83f, true)
    )
    10 -> listOf(
        Triple(0.30f, 0.17f, false), Triple(0.70f, 0.17f, false),
        Triple(0.5f, 0.27f, false),
        Triple(0.30f, 0.38f, false), Triple(0.70f, 0.38f, false),
        Triple(0.30f, 0.62f, true), Triple(0.70f, 0.62f, true),
        Triple(0.5f, 0.73f, true),
        Triple(0.30f, 0.83f, true), Triple(0.70f, 0.83f, true)
    )
    else -> listOf(Triple(0.5f, 0.5f, false))
}

@Composable
internal fun OriginalPlayingCardView(
    card: PlayingCard,
    isPlayable: Boolean,
    isCompactTrick: Boolean = false,
    cardWidth: androidx.compose.ui.unit.Dp? = null
) {
    val suitColor = if (card.suit.isRed) DeckColors.SuitRed else Color(0xFF0F172A)
    val cardW = cardWidth ?: if (isCompactTrick) 58.dp else 72.dp
    val scale = (cardW / 58.dp).coerceIn(0.55f, 1.35f)
    val cardH = cardW * 1.48f
    val innerH = (cardH - 3.dp).coerceAtLeast(24.dp)
    val cornerRankSp = (if (isCompactTrick || cardWidth != null) 11.5f * scale else 14f).coerceIn(8.5f, 15f).sp
    val cornerSuitSp = (if (isCompactTrick || cardWidth != null) 9.5f * scale else 11.5f).coerceIn(7.5f, 12.5f).sp
    val cornerRadius = (10f * scale.coerceAtMost(1.05f)).coerceIn(6f, 10f).dp

    Box(modifier = Modifier.size(width = cardW, height = cardH)) {
        // Lightweight cardstock bevel edge (zero heavy software shadow passes)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 2.5.dp)
                .background(DeckColors.CardBevelEdge, RoundedCornerShape(cornerRadius))
        )
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = DeckColors.IvoryCard,
            border = BorderStroke(
                if (isPlayable) 1.5.dp else 1.dp,
                if (isPlayable) DeckColors.GoldAccent else Color(0xFFCBD5E1)
            ),
            shadowElevation = if (isPlayable) 3.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(innerH)
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = (3f * scale).coerceIn(2f, 4.dp.value).dp, vertical = (2.5f * scale).coerceIn(1.5f, 3.dp.value).dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        card.rank.label,
                        color = suitColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = cornerRankSp,
                        lineHeight = cornerRankSp
                    )
                    Text(
                        card.suit.symbol,
                        color = suitColor,
                        fontSize = cornerSuitSp,
                        lineHeight = cornerSuitSp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = (if (isCompactTrick || cardWidth != null) 10f * scale else 14f).coerceIn(5f, 14f).dp,
                            vertical = (if (isCompactTrick || cardWidth != null) 8f * scale else 10f).coerceIn(5f, 10f).dp
                        )
                        .border(
                            0.8.dp,
                            DeckColors.GoldDark.copy(alpha = if (card.rank == Rank.ACE || card.rank.power >= Rank.JACK.power) 0.55f else 0.28f),
                            RoundedCornerShape(4.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (card.rank) {
                        Rank.ACE -> {
                            val path = remember { Path() }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = minOf(size.width, size.height) * 0.39f
                                drawCircle(
                                    color = DeckColors.GoldDark.copy(alpha = 0.30f),
                                    radius = r,
                                    style = Stroke(1.5f)
                                )
                                drawCircle(
                                    color = suitColor.copy(alpha = 0.12f),
                                    radius = r * 0.78f
                                )
                                drawSuitVector(card.suit, size.width * 0.5f, size.height * 0.5f, r * 0.65f, suitColor, path)
                            }
                        }
                        Rank.JACK, Rank.QUEEN, Rank.KING -> {
                            if (isCompactTrick) {
                                val courtScale = scale.coerceIn(0.66f, 1.08f)
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("♛", color = DeckColors.GoldDark, fontSize = (10f * courtScale).sp, lineHeight = (11f * courtScale).sp)
                                    Text(
                                        "${card.rank.label}${card.suit.symbol}",
                                        color = suitColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = (10.5f * courtScale).sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            } else {
                                FastCourtCardCanvas(
                                    rank = card.rank,
                                    suitSymbol = card.suit.symbol,
                                    suitColor = suitColor,
                                    isRed = card.suit.isRed
                                )
                            }
                        }
                        else -> FastVectorPipCanvas(
                            rank = card.rank,
                            suit = card.suit,
                            color = suitColor,
                            isCompactTrick = isCompactTrick
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.BottomEnd).rotate(180f)
                ) {
                    Text(
                        card.rank.label,
                        color = suitColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = cornerRankSp,
                        lineHeight = cornerRankSp
                    )
                    Text(
                        card.suit.symbol,
                        color = suitColor,
                        fontSize = cornerSuitSp,
                        lineHeight = cornerSuitSp
                    )
                }
            }
        }
    }
}

@Composable
private fun FastCourtCardCanvas(
    rank: Rank,
    suitSymbol: String,
    suitColor: Color,
    isRed: Boolean
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val tunicColor = if (isRed) Color(0xFFB91C1C) else Color(0xFF1E3A8A)
            val gold = Color(0xFFD4A843)
            val goldHi = Color(0xFFFDE68A)

            val sashPath = Path().apply {
                moveTo(0f, h * 0.68f)
                lineTo(w, h * 0.24f)
                lineTo(w, h * 0.42f)
                lineTo(0f, h * 0.86f)
                close()
            }
            drawPath(sashPath, tunicColor.copy(alpha = 0.14f))

            when (rank) {
                Rank.KING -> {
                    val crown = Path().apply {
                        moveTo(w * 0.22f, h * 0.30f)
                        lineTo(w * 0.25f, h * 0.14f)
                        lineTo(w * 0.38f, h * 0.22f)
                        lineTo(w * 0.50f, h * 0.10f)
                        lineTo(w * 0.62f, h * 0.22f)
                        lineTo(w * 0.75f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.30f)
                        close()
                    }
                    drawPath(crown, gold)
                    drawPath(crown, suitColor.copy(alpha = 0.75f), style = Stroke(1.3f, join = StrokeJoin.Round))
                    drawCircle(suitColor, radius = 2.4f, center = Offset(w * 0.50f, h * 0.10f))
                    drawCircle(goldHi, radius = 2.0f, center = Offset(w * 0.50f, h * 0.23f))
                }
                Rank.QUEEN -> {
                    val tiara = Path().apply {
                        moveTo(w * 0.24f, h * 0.29f)
                        lineTo(w * 0.30f, h * 0.17f)
                        lineTo(w * 0.42f, h * 0.22f)
                        lineTo(w * 0.50f, h * 0.11f)
                        lineTo(w * 0.58f, h * 0.22f)
                        lineTo(w * 0.70f, h * 0.17f)
                        lineTo(w * 0.76f, h * 0.29f)
                        close()
                    }
                    drawPath(tiara, goldHi)
                    drawPath(tiara, suitColor.copy(alpha = 0.7f), style = Stroke(1.2f, join = StrokeJoin.Round))
                    drawCircle(tunicColor, radius = 2.2f, center = Offset(w * 0.50f, h * 0.11f))
                }
                else -> {
                    val shield = Path().apply {
                        moveTo(w * 0.32f, h * 0.13f)
                        lineTo(w * 0.68f, h * 0.13f)
                        lineTo(w * 0.65f, h * 0.25f)
                        lineTo(w * 0.50f, h * 0.31f)
                        lineTo(w * 0.35f, h * 0.25f)
                        close()
                    }
                    drawPath(shield, tunicColor.copy(alpha = 0.85f))
                    drawPath(shield, gold, style = Stroke(1.5f, join = StrokeJoin.Round))
                }
            }

            val bDiam = Path().apply {
                moveTo(w * 0.50f, h * 0.71f)
                lineTo(w * 0.64f, h * 0.80f)
                lineTo(w * 0.50f, h * 0.89f)
                lineTo(w * 0.36f, h * 0.80f)
                close()
            }
            drawPath(bDiam, gold.copy(alpha = 0.82f))
        }

        Surface(
            shape = RoundedCornerShape(5.dp),
            color = Color.White.copy(alpha = 0.84f),
            border = BorderStroke(0.8.dp, DeckColors.GoldDark.copy(alpha = 0.55f))
        ) {
            Text(
                text = "${rank.label}$suitSymbol",
                color = suitColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
internal fun FaceDownCardView(
    isSmall: Boolean = false,
    cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE,
    cardWidth: androidx.compose.ui.unit.Dp? = null
) {
    val w = cardWidth ?: if (isSmall) 48.dp else 64.dp
    val h = w * 1.46f
    val cornerRadius = if (w < 42.dp) 6.dp else 10.dp
    val bgColor = when (cardBack) {
        CardBackTheme.EMERALD_FILIGREE -> Color(0xFF0B462B)
        CardBackTheme.OBSIDIAN_BAUHAUS -> Color(0xFF1E293B)
        CardBackTheme.CRIMSON_ARCH -> Color(0xFF5C111E)
    }
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = bgColor,
        border = BorderStroke(1.5.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
        shadowElevation = 2.dp,
        modifier = Modifier.size(width = w, height = h)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.65f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width
                val ch = size.height
                val goldLine = DeckColors.GoldAccent.copy(alpha = 0.30f)
                val step = 12f
                var i = -ch
                while (i < cw + ch) {
                    drawLine(goldLine, Offset(i, 0f), Offset(i + ch, ch), strokeWidth = 1f)
                    drawLine(goldLine, Offset(i + ch, 0f), Offset(i, ch), strokeWidth = 1f)
                    i += step
                }
                drawCircle(color = bgColor, radius = minOf(cw, ch) * 0.25f)
                drawCircle(color = DeckColors.GoldAccent.copy(alpha = 0.8f), radius = minOf(cw, ch) * 0.25f, style = Stroke(1.4f))
            }
            Text(
                "♠",
                color = DeckColors.GoldAccent,
                fontSize = if (isSmall) 13.sp else 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
