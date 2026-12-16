package com.deckhouse.cardtable.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.R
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
    AmbientFloatingCardSpec(PlayingCard(Suit.SPADES, Rank.ACE), 0.12f, 0.18f, 0.055f, 0.060f, 0.31f, 0.24f, 0.2f, 20f, 7f, 16f, 0.94f, 0.88f),
    AmbientFloatingCardSpec(PlayingCard(Suit.HEARTS, Rank.KING), 0.85f, 0.16f, 0.058f, 0.048f, 0.27f, 0.33f, 1.3f, -18f, -6f, 15f, 0.90f, 0.86f),
    AmbientFloatingCardSpec(PlayingCard(Suit.DIAMONDS, Rank.QUEEN), 0.22f, 0.74f, 0.050f, 0.058f, 0.23f, 0.29f, 2.4f, 15f, 8f, 14f, 0.82f, 0.78f),
    AmbientFloatingCardSpec(PlayingCard(Suit.CLUBS, Rank.JACK), 0.80f, 0.72f, 0.062f, 0.052f, 0.29f, 0.21f, 3.1f, -22f, -5f, 18f, 0.86f, 0.82f),
    AmbientFloatingCardSpec(PlayingCard(Suit.HEARTS, Rank.ACE), 0.50f, 0.14f, 0.068f, 0.044f, 0.22f, 0.26f, 4.0f, 13f, 5f, 13f, 0.74f, 0.70f),
    AmbientFloatingCardSpec(PlayingCard(Suit.SPADES, Rank.TEN), 0.16f, 0.46f, 0.044f, 0.070f, 0.25f, 0.19f, 0.9f, -16f, 10f, 16f, 0.72f, 0.68f),
    AmbientFloatingCardSpec(PlayingCard(Suit.DIAMONDS, Rank.SEVEN), 0.88f, 0.44f, 0.046f, 0.066f, 0.28f, 0.22f, 5.1f, 19f, -9f, 15f, 0.76f, 0.72f),
    AmbientFloatingCardSpec(PlayingCard(Suit.CLUBS, Rank.ACE), 0.66f, 0.28f, 0.050f, 0.050f, 0.18f, 0.27f, 2.1f, -12f, 6f, 11f, 0.66f, 0.58f),
    AmbientFloatingCardSpec(PlayingCard(Suit.HEARTS, Rank.QUEEN), 0.34f, 0.28f, 0.052f, 0.046f, 0.21f, 0.25f, 4.8f, 14f, -7f, 13f, 0.68f, 0.62f),
    AmbientFloatingCardSpec(PlayingCard(Suit.SPADES, Rank.KING), 0.48f, 0.80f, 0.058f, 0.042f, 0.24f, 0.20f, 1.7f, -17f, 6f, 14f, 0.74f, 0.70f),
    AmbientFloatingCardSpec(PlayingCard(Suit.DIAMONDS, Rank.JACK), 0.68f, 0.82f, 0.048f, 0.054f, 0.26f, 0.23f, 3.8f, 18f, -8f, 17f, 0.64f, 0.56f),
    AmbientFloatingCardSpec(PlayingCard(Suit.CLUBS, Rank.NINE), 0.08f, 0.82f, 0.040f, 0.048f, 0.19f, 0.24f, 5.7f, 15f, 10f, 13f, 0.62f, 0.54f)
)

/**
 * Painted Parlor Clubhouse Room + 12 Weightless Tumbling Vector Playing Cards & Gold Guilloché Backs.
 * Reacts to every swap/summon/dismiss with a synchronized 3D twist burst across all floating cards.
 */
@Composable
fun ZeroGravityCardSpace(
    feltTheme: FeltTheme,
    cardBack: CardBackTheme,
    isCarouselActive: Boolean,
    swapPulseKey: Int = 0,
    swapDirection: Int = 1,
    modifier: Modifier = Modifier
) {
    var simTime by remember { mutableFloatStateOf(0f) }
    var twistAngleAccum by remember { mutableFloatStateOf(0f) }
    var twistVelocity by remember { mutableFloatStateOf(0f) }
    var swirlBurst by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(swapPulseKey) {
        if (swapPulseKey > 0) {
            val dir = if (swapDirection >= 0) 1 else -1
            twistVelocity = dir * 560f
            swirlBurst = 1f
        }
    }

    LaunchedEffect(isCarouselActive) {
        twistVelocity = if (isCarouselActive) 340f else -420f
        swirlBurst = 0.85f
    }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    simTime += dt
                    twistAngleAccum += twistVelocity * dt
                    twistVelocity *= (1f - 3.6f * dt).coerceAtLeast(0f)
                    swirlBurst *= (1f - 3.0f * dt).coerceAtLeast(0f)
                }
                lastNs = ns
            }
        }
    }

    val feltAccent = Color(feltTheme.hex)
    val density = LocalDensity.current.density
    val dimAlpha by animateFloatAsState(
        targetValue = if (isCarouselActive) 0.52f else 0.30f,
        animationSpec = tween(420),
        label = "parlor_dim_alpha"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }

        // Painted Deckhouse Clubhouse Room Backdrop
        Image(
            painter = painterResource(id = R.drawable.parlor_clubhouse_room),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Warm atmospheric parlor vignette + subtle theme tint + golden chandelier dust motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        feltAccent.copy(alpha = dimAlpha * 0.45f),
                        Color(0xFF0A140F).copy(alpha = dimAlpha + 0.14f),
                        Color(0xFF060302).copy(alpha = (dimAlpha + 0.36f).coerceAtMost(0.86f))
                    ),
                    center = Offset(w * 0.5f, h * 0.42f),
                    radius = maxOf(w, h) * 0.78f
                )
            )

            // Soft golden chandelier dust motes drifting in weightless air
            for (m in 0 until 24) {
                val seed = m * 1.41f
                val mx = ((sin(simTime * 0.15f + seed * 2.1f) * 0.11f) + ((m * 0.193f) % 1f)) * w
                val my = (((1f - ((simTime * (0.014f + (m % 4) * 0.003f) + m * 0.13f) % 1f))) * h)
                val twinkle = 0.25f + 0.55f * (0.5f + 0.5f * sin(simTime * 2.0f + seed))
                val r = (1.0f + (m % 3) * 0.6f).dp.toPx()
                drawCircle(
                    color = DeckColors.GoldAccent.copy(alpha = twinkle * 0.62f),
                    radius = r,
                    center = Offset(mx, my)
                )
            }
        }

        // 12 Crisp Vector Playing Cards tumbling slowly in Zero Gravity + twisting together on swap
        AMBIENT_FLOATING_SPECS.forEachIndexed { idx, spec ->
            val swirlOffsetX = swirlBurst * 0.035f * sin(spec.phase + idx)
            val swirlOffsetY = swirlBurst * 0.030f * cos(spec.phase + idx)
            val xNorm = (spec.baseX + spec.driftAmpX * sin(simTime * spec.freqX * (2f * PI.toFloat()) * 0.25f + spec.phase) + swirlOffsetX).coerceIn(0.04f, 0.94f)
            val yNorm = (spec.baseY + spec.driftAmpY * cos(simTime * spec.freqY * (2f * PI.toFloat()) * 0.25f + spec.phase * 1.4f) + swirlOffsetY).coerceIn(0.05f, 0.90f)
            val rotY = (simTime * spec.spinSpeedY + spec.phase * 57f + twistAngleAccum * (0.80f + (idx % 3) * 0.22f)) % 360f
            val rotZ = (sin(simTime * 0.55f + spec.phase) * 18f) +
                ((simTime * spec.spinSpeedZ) % 360f) * 0.15f +
                swirlBurst * swapDirection * (22f + (idx % 4) * 6f)
            val rotX = spec.tiltAmpX * sin(simTime * 0.7f + spec.phase) + swirlBurst * 16f * cos(spec.phase)

            val radY = (rotY * PI / 180.0).toFloat()
            val showBack = cos(radY) < 0f
            val edgeAlpha = (abs(cos(radY)) * 0.72f + 0.28f) * spec.baseAlpha * (if (isCarouselActive) 0.56f else 0.96f)

            val cardW = 44.dp
            val cardH = cardW * 1.46f
            val px = xNorm * widthPx - with(LocalDensity.current) { (cardW / 2).toPx() }
            val py = yNorm * heightPx - with(LocalDensity.current) { (cardH / 2).toPx() }
            val burstScale = spec.depthScale * (1f + swirlBurst * 0.08f)

            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = px
                        translationY = py
                        scaleX = burstScale
                        scaleY = burstScale
                        rotationY = rotY
                        rotationX = rotX
                        rotationZ = rotZ
                        cameraDistance = 12f * density
                        alpha = edgeAlpha.coerceIn(0.18f, 0.96f)
                    }
            ) {
                if (showBack) {
                    FaceDownCardView(
                        isSmall = true,
                        cardBack = cardBack,
                        cardWidth = cardW
                    )
                } else {
                    OriginalPlayingCardView(
                        card = spec.card,
                        isPlayable = false,
                        isCompactTrick = true,
                        cardWidth = cardW
                    )
                }
            }
        }
    }
}

/**
 * Single-Card 3D Floating Game Showcase:
 * - Room stays completely unobstructed until user swipes (only a whisper-clean bottom hint pill).
 * - Appear animation: single card flies forward twisting out of zero-gravity spin (180° -> 0°, scale 0.28 -> 1).
 * - Swap animation: twists 90° edge-on, swaps to new game mid-spin, and twists back face-forward while all room cards twist.
 * - Disappear animation: after 5.5s idle, twists and shrinks back up into zero-gravity orbit (-210° spin, scale 1 -> 0.24).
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
    onChangeIndex: (Int, Int) -> Unit,
    onLaunchGame: (GameMode) -> Unit,
    onShowInfo: (GameMode) -> Unit,
    onToggleFavorite: (GameMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeCount = games.size
    val clampedIdx = if (safeCount > 0) focusedIndex.coerceIn(0, safeCount - 1) else 0
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    var swapDir by remember { mutableIntStateOf(1) }
    var displayedIdx by remember { mutableIntStateOf(clampedIdx) }
    var isDismissing by remember { mutableStateOf(false) }

    // 1. Appear / Disappear 3D zero-gravity animation driver
    val presence = remember { Animatable(if (cardsVisible) 1f else 0f) }
    LaunchedEffect(cardsVisible) {
        if (cardsVisible) {
            isDismissing = false
            displayedIdx = clampedIdx
            presence.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        } else {
            isDismissing = true
            presence.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing)
            )
        }
    }

    // 2. Two-stage 3D twist-swap animation when changing game card
    val swapTwistY = remember { Animatable(0f) }
    val swapTiltZ = remember { Animatable(0f) }
    val swapScaleDip = remember { Animatable(1f) }
    LaunchedEffect(clampedIdx) {
        if (cardsVisible && displayedIdx != clampedIdx) {
            val dir = swapDir
            swapTwistY.animateTo(dir * 90f, tween(115, easing = FastOutSlowInEasing))
            swapTiltZ.snapTo(-dir * 12f)
            swapScaleDip.snapTo(0.86f)
            displayedIdx = clampedIdx
            swapTwistY.snapTo(-dir * 90f)
            swapTwistY.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        } else {
            displayedIdx = clampedIdx
        }
    }
    LaunchedEffect(clampedIdx) {
        if (cardsVisible) {
            swapTiltZ.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
        }
    }
    LaunchedEffect(clampedIdx) {
        if (cardsVisible) {
            swapScaleDip.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    val p = presence.value
    val inv = 1f - p
    val presenceScale = (if (isDismissing) 0.24f + 0.76f * p else 0.28f + 0.72f * p) * swapScaleDip.value
    val presenceAlpha = (p * 1.38f).coerceIn(0f, 1f)
    val presenceTwistY = if (isDismissing) -210f * inv else 180f * inv
    val presenceTiltX = if (isDismissing) 22f * inv else -18f * inv
    val presenceTiltZ = if (isDismissing) 26f * inv else -20f * inv
    val presenceFloatY = if (isDismissing) -115f * inv else -72f * inv
    val presenceFloatX = if (isDismissing) 34f * inv else 0f

    val density = LocalDensity.current.density
    val centerCardW = if (isCompactHeight) 192.dp else 224.dp
    val centerCardH = if (isCompactHeight) 210.dp else 274.dp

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
                        if (safeCount > 1 && abs(dragAccumulator) > 54f) {
                            val step = if (dragAccumulator < 0f) 1 else -1
                            swapDir = step
                            val next = ((clampedIdx + step) % safeCount + safeCount) % safeCount
                            onChangeIndex(next, step)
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
        // Unobstructed room when idle: only a subtle slim bottom caption pill
        AnimatedVisibility(
            visible = !cardsVisible && p < 0.15f,
            enter = fadeIn(tween(420, delayMillis = 80)),
            exit = fadeOut(tween(160)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0E0805).copy(alpha = 0.72f),
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                modifier = Modifier.clickable { onSwipeActive() }
            ) {
                Text(
                    text = if (safeCount > 0) "← Swipe parlor to summon ${games[clampedIdx].title} →" else "No matching games",
                    color = DeckColors.GoldAccent.copy(alpha = 0.94f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Single Centered Luxury 3D Game Card + < • • • > Swap Bar
        val renderIdx = displayedIdx.coerceIn(0, (safeCount - 1).coerceAtLeast(0))
        if (safeCount > 0 && p > 0.01f) {
            val prevIdx = ((clampedIdx - 1) % safeCount + safeCount) % safeCount
            val nextIdx = (clampedIdx + 1) % safeCount
            val centerMode = games[renderIdx]

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FloatingSingleShowcaseCard(
                    mode = centerMode,
                    isFavorite = centerMode.name in favoriteGames,
                    requestedPlayers = requestedPlayers,
                    isCompactHeight = isCompactHeight,
                    onSelect = { onLaunchGame(centerMode) },
                    onInfo = { onShowInfo(centerMode) },
                    onToggleFavorite = { onToggleFavorite(centerMode) },
                    modifier = Modifier
                        .size(centerCardW, centerCardH)
                        .graphicsLayer {
                            translationX = presenceFloatX * density
                            translationY = presenceFloatY * density
                            scaleX = presenceScale
                            scaleY = presenceScale
                            rotationY = presenceTwistY + swapTwistY.value
                            rotationX = presenceTiltX
                            rotationZ = presenceTiltZ + swapTiltZ.value
                            cameraDistance = 14f * density
                            alpha = presenceAlpha
                        }
                )

                if (safeCount > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.graphicsLayer {
                            alpha = (p * p).coerceIn(0f, 1f)
                            translationY = (1f - p) * 18f * density
                        }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0E1D15).copy(alpha = 0.92f),
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.78f)),
                            modifier = Modifier
                                .size(34.dp)
                                .clickable {
                                    swapDir = -1
                                    onSwipeActive()
                                    onChangeIndex(prevIdx, -1)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Game", tint = DeckColors.GoldAccent, modifier = Modifier.size(20.dp))
                            }
                        }

                        val dotCount = minOf(5, safeCount)
                        val activeDot = clampedIdx % dotCount
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0D0805).copy(alpha = 0.76f),
                            border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                for (d in 0 until dotCount) {
                                    val active = d == activeDot
                                    Box(
                                        modifier = Modifier
                                            .size(if (active) 8.dp else 5.5.dp)
                                            .clip(CircleShape)
                                            .background(if (active) DeckColors.GoldAccent else Color.White.copy(alpha = 0.35f))
                                    )
                                }
                                Text(
                                    text = "${clampedIdx + 1}/$safeCount",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 4.dp)
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0E1D15).copy(alpha = 0.92f),
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.78f)),
                            modifier = Modifier
                                .size(34.dp)
                                .clickable {
                                    swapDir = 1
                                    onSwipeActive()
                                    onChangeIndex(nextIdx, 1)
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
private fun FloatingSingleShowcaseCard(
    mode: GameMode,
    isFavorite: Boolean,
    requestedPlayers: Int?,
    isCompactHeight: Boolean,
    onSelect: () -> Unit,
    onInfo: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (leftCard, rightCard) = mode.thumbnailCards()
    val catColors = when (mode.category) {
        GameCategory.TRICK -> listOf(Color(0xFF19663C), Color(0xFF0B2E1B), Color(0xFF06160D))
        GameCategory.SHEDDING -> listOf(Color(0xFF234D80), Color(0xFF10243E), Color(0xFF081220))
        GameCategory.CASINO -> listOf(Color(0xFF72212C), Color(0xFF340D13), Color(0xFF170608))
        GameCategory.PARTY -> listOf(Color(0xFF743F18), Color(0xFF361B09), Color(0xFF190C04))
        GameCategory.SOLO -> listOf(Color(0xFF21554E), Color(0xFF0E2A26), Color(0xFF061513))
        else -> listOf(Color(0xFF18583D), Color(0xFF0B291C), Color(0xFF05140D))
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF120C08),
        border = BorderStroke(2.2.dp, DeckColors.GoldAccent),
        shadowElevation = 20.dp,
        modifier = modifier
            .shadow(22.dp, RoundedCornerShape(22.dp), ambientColor = DeckColors.GoldAccent, spotColor = DeckColors.GoldAccent)
            .clickable(onClick = onSelect)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(catColors))
                .padding(4.dp)
                .border(0.9.dp, DeckColors.GoldAccent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(if (isCompactHeight) 8.dp else 11.dp)
        ) {
            // Top Utility Row: Orientation Pill + Rules + Favorite
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color.Black.copy(alpha = 0.48f),
                    border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.50f))
                ) {
                    Text(
                        text = mode.orientationTag(requestedPlayers),
                        color = DeckColors.GoldAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onInfo, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = "Rules", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onToggleFavorite, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite",
                            tint = DeckColors.GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Center Full-Detail Vector Playing Cards + Clean Uncropped Title + PLAY CTA
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = if (isCompactHeight) 28.dp else 32.dp)
            ) {
                val previewCardW = if (isCompactHeight) 44.dp else 54.dp
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.height(if (isCompactHeight) 74.dp else 94.dp)
                ) {
                    Canvas(modifier = Modifier.size(if (isCompactHeight) 76.dp else 94.dp)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(DeckColors.GoldAccent.copy(alpha = 0.24f), Color.Transparent)
                            ),
                            radius = size.minDimension * 0.5f
                        )
                        drawCircle(
                            color = DeckColors.GoldAccent.copy(alpha = 0.45f),
                            radius = size.minDimension * 0.46f,
                            style = Stroke(width = 1.4f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = (-16).dp, y = 3.dp)
                            .rotate(-11f)
                    ) {
                        OriginalPlayingCardView(
                            card = leftCard,
                            isPlayable = true,
                            isCompactTrick = true,
                            cardWidth = previewCardW
                        )
                    }
                    Box(
                        modifier = Modifier
                            .offset(x = 16.dp, y = (-2).dp)
                            .rotate(10f)
                    ) {
                        OriginalPlayingCardView(
                            card = rightCard,
                            isPlayable = true,
                            isCompactTrick = true,
                            cardWidth = previewCardW
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = mode.title,
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = if (isCompactHeight) 14.5.sp else 17.sp,
                        lineHeight = if (isCompactHeight) 17.sp else 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = mode.subtitle,
                        color = DeckColors.EmeraldHighlight,
                        fontSize = if (isCompactHeight) 10.sp else 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onSelect,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompactHeight) 32.dp else 36.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DeckColors.InkDark, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PLAY NOW", color = DeckColors.InkDark, fontSize = 11.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
