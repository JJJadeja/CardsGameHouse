package com.deckhouse.cardtable.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.FeltTheme
import com.deckhouse.cardtable.model.GameCategory
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private data class AmbientFloatingCardSpec(
    val card: PlayingCard,
    val baseX: Float,
    val baseY: Float,
    val driftAmpX: Float,
    val driftAmpY: Float,
    val freqX: Float,
    val freqY: Float,
    val phase: Float,
    val spinSpeedY: Float,
    val spinSpeedZ: Float,
    val tiltAmpX: Float,
    val depthScale: Float,
    val baseAlpha: Float
)

private val AMBIENT_FLOATING_SPECS = listOf(
    AmbientFloatingCardSpec(PlayingCard(Suit.SPADES, Rank.ACE), 0.10f, 0.16f, 0.055f, 0.065f, 0.31f, 0.24f, 0.2f, 22f, 8f, 18f, 0.92f, 0.72f),
    AmbientFloatingCardSpec(PlayingCard(Suit.HEARTS, Rank.KING), 0.86f, 0.14f, 0.060f, 0.050f, 0.27f, 0.33f, 1.3f, -19f, -7f, 16f, 0.88f, 0.68f),
    AmbientFloatingCardSpec(PlayingCard(Suit.DIAMONDS, Rank.QUEEN), 0.24f, 0.78f, 0.050f, 0.060f, 0.23f, 0.29f, 2.4f, 16f, 9f, 15f, 0.78f, 0.56f),
    AmbientFloatingCardSpec(PlayingCard(Suit.CLUBS, Rank.JACK), 0.78f, 0.74f, 0.065f, 0.055f, 0.29f, 0.21f, 3.1f, -24f, -6f, 20f, 0.84f, 0.62f),
    AmbientFloatingCardSpec(PlayingCard(Suit.HEARTS, Rank.ACE), 0.50f, 0.12f, 0.070f, 0.045f, 0.22f, 0.26f, 4.0f, 14f, 5f, 14f, 0.66f, 0.44f),
    AmbientFloatingCardSpec(PlayingCard(Suit.SPADES, Rank.TEN), 0.15f, 0.48f, 0.045f, 0.075f, 0.25f, 0.19f, 0.9f, -17f, 11f, 17f, 0.62f, 0.42f),
    AmbientFloatingCardSpec(PlayingCard(Suit.DIAMONDS, Rank.SEVEN), 0.90f, 0.44f, 0.048f, 0.070f, 0.28f, 0.22f, 5.1f, 21f, -10f, 16f, 0.70f, 0.48f),
    AmbientFloatingCardSpec(PlayingCard(Suit.CLUBS, Rank.ACE), 0.65f, 0.24f, 0.052f, 0.052f, 0.18f, 0.27f, 2.1f, -13f, 6f, 12f, 0.56f, 0.34f),
    AmbientFloatingCardSpec(PlayingCard(Suit.HEARTS, Rank.QUEEN), 0.34f, 0.26f, 0.055f, 0.048f, 0.21f, 0.25f, 4.8f, 15f, -8f, 14f, 0.58f, 0.36f),
    AmbientFloatingCardSpec(PlayingCard(Suit.SPADES, Rank.KING), 0.44f, 0.84f, 0.062f, 0.044f, 0.24f, 0.20f, 1.7f, -18f, 7f, 15f, 0.64f, 0.42f),
    AmbientFloatingCardSpec(PlayingCard(Suit.DIAMONDS, Rank.JACK), 0.66f, 0.86f, 0.050f, 0.058f, 0.26f, 0.23f, 3.8f, 20f, -9f, 19f, 0.54f, 0.34f),
    AmbientFloatingCardSpec(PlayingCard(Suit.CLUBS, Rank.NINE), 0.06f, 0.86f, 0.042f, 0.050f, 0.19f, 0.24f, 5.7f, 16f, 12f, 14f, 0.52f, 0.30f)
)

/**
 * Full-arena zero-gravity Deckhouse parlor space:
 * Deep midnight emerald/mahogany atmosphere, warm chandelier/portal floor rings,
 * golden stardust motes, and 12 playing cards tumbling slowly in 3D weightless orbits.
 */
@Composable
fun ZeroGravityCardSpace(
    feltTheme: FeltTheme,
    cardBack: CardBackTheme,
    isCarouselActive: Boolean,
    modifier: Modifier = Modifier
) {
    var simTime by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    simTime += dt
                }
                lastNs = ns
            }
        }
    }

    val feltAccent = Color(feltTheme.hex)
    val density = LocalDensity.current.density
    val vortexAlpha by animateFloatAsState(
        targetValue = if (isCarouselActive) 1f else 0.58f,
        animationSpec = tween(600),
        label = "vortex_alpha"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }

        // Atmospheric Midnight-Emerald + Mahogany Parlor Glow + Orbital Vortex Rings + Golden Motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Outer midnight parlor room gradient matching Deckhouse theme
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        feltAccent.copy(alpha = 0.55f),
                        Color(0xFF14241C),
                        Color(0xFF160B06),
                        Color(0xFF070403)
                    ),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = maxOf(w, h) * 0.78f
                )
            )

            // Soft chandelier halo top-center
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(DeckColors.GoldAccent.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.22f),
                    radius = minOf(w, h) * 0.55f
                ),
                topLeft = Offset(w * 0.12f, -h * 0.05f),
                size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.54f)
            )

            // Glowing parlor table orbital rings underneath floating game showcase
            val ringCenter = Offset(w * 0.5f, h * 0.76f)
            val rx = minOf(w * 0.40f, 210.dp.toPx())
            val ry = minOf(h * 0.13f, 44.dp.toPx())
            val pulse = 1f + 0.03f * sin(simTime * 1.6f)

            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        DeckColors.EmeraldHighlight.copy(alpha = 0.28f * vortexAlpha),
                        DeckColors.GoldAccent.copy(alpha = 0.12f * vortexAlpha),
                        Color.Transparent
                    ),
                    center = ringCenter,
                    radius = rx * 1.15f
                ),
                topLeft = Offset(ringCenter.x - rx * 1.1f, ringCenter.y - ry * 1.4f),
                size = androidx.compose.ui.geometry.Size(rx * 2.2f, ry * 2.8f)
            )

            listOf(1.0f, 0.74f, 0.48f).forEachIndexed { idx, factor ->
                val curRx = rx * factor * pulse
                val curRy = ry * factor * pulse
                drawOval(
                    color = (if (idx == 1) DeckColors.EmeraldHighlight else DeckColors.GoldAccent)
                        .copy(alpha = (0.34f - idx * 0.07f) * vortexAlpha),
                    topLeft = Offset(ringCenter.x - curRx, ringCenter.y - curRy),
                    size = androidx.compose.ui.geometry.Size(curRx * 2f, curRy * 2f),
                    style = Stroke(width = (2.0f - idx * 0.45f).dp.toPx())
                )
            }

            // Slow drifting golden parlor stardust motes
            for (m in 0 until 26) {
                val seed = m * 1.37f
                val mx = ((sin(simTime * 0.16f + seed * 2.1f) * 0.12f) + ((m * 0.193f) % 1f)) * w
                val my = (((1f - ((simTime * (0.015f + (m % 4) * 0.004f) + m * 0.13f) % 1f))) * h)
                val twinkle = 0.25f + 0.55f * (0.5f + 0.5f * sin(simTime * 2.1f + seed))
                val r = (1.1f + (m % 3) * 0.7f).dp.toPx()
                drawCircle(
                    color = (if (m % 3 == 0) DeckColors.EmeraldHighlight else DeckColors.GoldAccent).copy(alpha = twinkle * 0.65f),
                    radius = r,
                    center = Offset(mx, my)
                )
            }
        }

        // 12 Zero-Gravity Tumbling 3D Playing Cards
        AMBIENT_FLOATING_SPECS.forEach { spec ->
            val xNorm = (spec.baseX + spec.driftAmpX * sin(simTime * spec.freqX * (2f * PI.toFloat()) * 0.25f + spec.phase)).coerceIn(0.03f, 0.94f)
            val yNorm = (spec.baseY + spec.driftAmpY * cos(simTime * spec.freqY * (2f * PI.toFloat()) * 0.25f + spec.phase * 1.4f)).coerceIn(0.04f, 0.92f)
            val rotY = (simTime * spec.spinSpeedY + spec.phase * 57f) % 360f
            val rotZ = (sin(simTime * 0.55f + spec.phase) * 18f) + ((simTime * spec.spinSpeedZ) % 360f) * 0.15f
            val rotX = spec.tiltAmpX * sin(simTime * 0.7f + spec.phase)

            val radY = (rotY * PI / 180.0).toFloat()
            val showBack = cos(radY) < 0f
            val edgeAlpha = (abs(cos(radY)) * 0.78f + 0.22f) * spec.baseAlpha * (if (isCarouselActive) 0.78f else 1f)

            val cardW = 40.dp
            val cardH = 58.dp
            val px = xNorm * widthPx - with(LocalDensity.current) { (cardW / 2).toPx() }
            val py = yNorm * heightPx - with(LocalDensity.current) { (cardH / 2).toPx() }

            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = px
                        translationY = py
                        scaleX = spec.depthScale
                        scaleY = spec.depthScale
                        rotationY = rotY
                        rotationX = rotX
                        rotationZ = rotZ
                        cameraDistance = 12f * density
                        alpha = edgeAlpha.coerceIn(0.12f, 0.88f)
                    }
            ) {
                if (showBack) {
                    FloatingMiniCardBack(cardBack = cardBack, modifier = Modifier.size(cardW, cardH))
                } else {
                    FloatingMiniCardFront(card = spec.card, modifier = Modifier.size(cardW, cardH))
                }
            }
        }
    }
}

@Composable
private fun FloatingMiniCardFront(card: PlayingCard, modifier: Modifier = Modifier) {
    val suitColor = if (card.suit.isRed) Color(0xFFB91C1C) else Color(0xFF0F172A)
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = Color(0xFFFFFDF7),
        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.78f)),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .border(0.7.dp, DeckColors.GoldDark.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
                .padding(2.5.dp)
        ) {
            Text(
                text = card.rank.label,
                color = suitColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.TopStart)
            )
            Text(
                text = card.suit.symbol,
                color = suitColor,
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.Center)
            )
            Text(
                text = card.suit.symbol,
                color = suitColor,
                fontSize = 9.sp,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

@Composable
private fun FloatingMiniCardBack(cardBack: CardBackTheme, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = Color(cardBack.hex),
        border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f), RoundedCornerShape(4.dp))
        ) {
            Text("✦", color = DeckColors.GoldAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Interactive 3D Floating Game Card Showcase:
 * - Materializes on swipe / arrow tap / search / category change.
 * - Smoothly floats away back into zero-gravity space after 5.5s of idle.
 * - Supports horizontal swipes + side card peeking + "< • • • >" orbital controls.
 */
@Composable
fun FloatingGameShowcaseCarousel(
    games: List<GameMode>,
    focusedIndex: Int,
    cardsVisible: Boolean,
    favoriteGames: Set<String>,
    requestedPlayers: Int?,
    isCompactHeight: Boolean,
    onSwipeActive: () -> Unit,
    onChangeIndex: (Int) -> Unit,
    onLaunchGame: (GameMode) -> Unit,
    onShowInfo: (GameMode) -> Unit,
    onToggleFavorite: (GameMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeCount = games.size
    val clampedIdx = if (safeCount > 0) focusedIndex.coerceIn(0, safeCount - 1) else 0
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    val cardScale by animateFloatAsState(
        targetValue = if (cardsVisible) 1f else 0.72f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "floating_cards_scale"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (cardsVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (cardsVisible) 320 else 650, easing = FastOutSlowInEasing),
        label = "floating_cards_alpha"
    )
    val driftOutY by animateDpAsState(
        targetValue = if (cardsVisible) 0.dp else (-46).dp,
        animationSpec = tween(durationMillis = if (cardsVisible) 380 else 720, easing = FastOutSlowInEasing),
        label = "floating_cards_drift_y"
    )
    val driftRotateZ by animateFloatAsState(
        targetValue = if (cardsVisible) 0f else -8f,
        animationSpec = tween(durationMillis = 680),
        label = "floating_cards_rotz"
    )

    val density = LocalDensity.current.density
    val centerCardW = if (isCompactHeight) 146.dp else 164.dp
    val centerCardH = if (isCompactHeight) 186.dp else 212.dp
    val sideCardW = if (isCompactHeight) 106.dp else 118.dp
    val sideCardH = if (isCompactHeight) 144.dp else 164.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .pointerInput(safeCount, clampedIdx, cardsVisible) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAccumulator = 0f
                        onSwipeActive()
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulator += dragAmount
                        if (safeCount > 1 && abs(dragAccumulator) > 62f) {
                            val step = if (dragAccumulator < 0f) 1 else -1
                            val next = ((clampedIdx + step) % safeCount + safeCount) % safeCount
                            onChangeIndex(next)
                            dragAccumulator = 0f
                        }
                    },
                    onDragEnd = {
                        dragAccumulator = 0f
                        onSwipeActive()
                    }
                )
            }
    ) {
        // Idle Zero-Gravity State Hint when cards have drifted away
        AnimatedVisibility(
            visible = !cardsVisible,
            enter = fadeIn(tween(500, delayMillis = 150)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.94f)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clickable { onSwipeActive() }
                    .padding(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF0A241B).copy(alpha = 0.80f),
                    border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.65f)),
                    shadowElevation = 8.dp
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "ZERO-GRAVITY PARLOR",
                            color = DeckColors.GoldAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = if (safeCount > 0) "Swipe or tap to summon ${games[clampedIdx].title}" else "No matching games",
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Materialized 3D Floating Game Card Showcase (with left/right angled perspective neighbors)
        if (safeCount > 0 && cardAlpha > 0.02f) {
            val prevIdx = ((clampedIdx - 1) % safeCount + safeCount) % safeCount
            val nextIdx = (clampedIdx + 1) % safeCount
            val centerMode = games[clampedIdx]

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = driftOutY)
                    .graphicsLayer {
                        scaleX = cardScale
                        scaleY = cardScale
                        rotationZ = driftRotateZ
                        alpha = cardAlpha
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (safeCount > 2) {
                        val leftMode = games[prevIdx]
                        FloatingGameShowcaseCard(
                            mode = leftMode,
                            isFeatured = false,
                            isFavorite = leftMode.name in favoriteGames,
                            requestedPlayers = requestedPlayers,
                            onSelect = {
                                onSwipeActive()
                                onChangeIndex(prevIdx)
                            },
                            onInfo = { onShowInfo(leftMode) },
                            onToggleFavorite = { onToggleFavorite(leftMode) },
                            modifier = Modifier
                                .size(sideCardW, sideCardH)
                                .offset(x = -(centerCardW * 0.78f))
                                .graphicsLayer {
                                    rotationY = 26f
                                    scaleX = 0.88f
                                    scaleY = 0.88f
                                    cameraDistance = 12f * density
                                    alpha = 0.80f
                                }
                        )

                        val rightMode = games[nextIdx]
                        FloatingGameShowcaseCard(
                            mode = rightMode,
                            isFeatured = false,
                            isFavorite = rightMode.name in favoriteGames,
                            requestedPlayers = requestedPlayers,
                            onSelect = {
                                onSwipeActive()
                                onChangeIndex(nextIdx)
                            },
                            onInfo = { onShowInfo(rightMode) },
                            onToggleFavorite = { onToggleFavorite(rightMode) },
                            modifier = Modifier
                                .size(sideCardW, sideCardH)
                                .offset(x = centerCardW * 0.78f)
                                .graphicsLayer {
                                    rotationY = -26f
                                    scaleX = 0.88f
                                    scaleY = 0.88f
                                    cameraDistance = 12f * density
                                    alpha = 0.80f
                                }
                        )
                    }

                    FloatingGameShowcaseCard(
                        mode = centerMode,
                        isFeatured = true,
                        isFavorite = centerMode.name in favoriteGames,
                        requestedPlayers = requestedPlayers,
                        onSelect = { onLaunchGame(centerMode) },
                        onInfo = { onShowInfo(centerMode) },
                        onToggleFavorite = { onToggleFavorite(centerMode) },
                        modifier = Modifier.size(centerCardW, centerCardH)
                    )
                }

                // Glowing <  • • • •  > Orbital Navigation Controls (matching GIF concept in Deckhouse gold/emerald)
                if (safeCount > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0A241B).copy(alpha = 0.90f),
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .size(34.dp)
                                .clickable {
                                    onSwipeActive()
                                    onChangeIndex(prevIdx)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Game", tint = DeckColors.GoldAccent, modifier = Modifier.size(20.dp))
                            }
                        }

                        // Compact 5-dot orbital progress indicator
                        val dotCount = minOf(5, safeCount)
                        val activeDot = clampedIdx % dotCount
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (d in 0 until dotCount) {
                                val active = d == activeDot
                                Box(
                                    modifier = Modifier
                                        .size(if (active) 9.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(if (active) DeckColors.GoldAccent else Color.White.copy(alpha = 0.35f))
                                )
                            }
                            Text(
                                text = "${clampedIdx + 1}/$safeCount",
                                color = Color.White.copy(alpha = 0.76f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0A241B).copy(alpha = 0.90f),
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.75f)),
                            modifier = Modifier
                                .size(34.dp)
                                .clickable {
                                    onSwipeActive()
                                    onChangeIndex(nextIdx)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next Game", tint = DeckColors.GoldAccent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingGameShowcaseCard(
    mode: GameMode,
    isFeatured: Boolean,
    isFavorite: Boolean,
    requestedPlayers: Int?,
    onSelect: () -> Unit,
    onInfo: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColors = when (mode.category) {
        GameCategory.TRICK -> listOf(Color(0xFF176038), Color(0xFF0B2C1A), Color(0xFF06160D))
        GameCategory.SHEDDING -> listOf(Color(0xFF224B7D), Color(0xFF10243F), Color(0xFF081220))
        GameCategory.CASINO -> listOf(Color(0xFF6E212B), Color(0xFF330E13), Color(0xFF160608))
        GameCategory.PARTY -> listOf(Color(0xFF6E3C17), Color(0xFF351B09), Color(0xFF180C04))
        GameCategory.SOLO -> listOf(Color(0xFF21524B), Color(0xFF0E2926), Color(0xFF061513))
        else -> listOf(Color(0xFF17553B), Color(0xFF0B291C), Color(0xFF05140D))
    }
    val rimColor = if (isFeatured) DeckColors.GoldAccent else Color(0xFF8C7448).copy(alpha = 0.65f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF120C08),
        border = BorderStroke(if (isFeatured) 2.dp else 1.2.dp, rimColor),
        shadowElevation = if (isFeatured) 16.dp else 6.dp,
        modifier = modifier
            .shadow(if (isFeatured) 18.dp else 4.dp, RoundedCornerShape(18.dp), ambientColor = DeckColors.GoldAccent, spotColor = DeckColors.GoldAccent)
            .clickable(onClick = onSelect)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(catColors))
                .padding(if (isFeatured) 10.dp else 7.dp)
        ) {
            // Top Utility Row on Featured Card (Favorite + Info)
            if (isFeatured) {
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = mode.orientationTag(requestedPlayers).substringBefore(" "),
                            color = DeckColors.GoldAccent,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onInfo, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Filled.Info, contentDescription = "Rules", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onToggleFavorite, modifier = Modifier.size(26.dp)) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorite",
                                tint = DeckColors.GoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Center Card Artwork + Title + Play CTA
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = if (isFeatured) 22.dp else 6.dp)
            ) {
                GameThumbnail(
                    mode = mode,
                    modifier = Modifier.graphicsLayer {
                        val s = if (isFeatured) 1.24f else 0.94f
                        scaleX = s
                        scaleY = s
                    }
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = mode.title,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = if (isFeatured) 14.sp else 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (isFeatured) {
                        Text(
                            text = mode.subtitle,
                            color = DeckColors.EmeraldHighlight,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (isFeatured) {
                    Button(
                        onClick = onSelect,
                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        modifier = Modifier.fillMaxWidth().height(28.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DeckColors.InkDark, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("PLAY", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
