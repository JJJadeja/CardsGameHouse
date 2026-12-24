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
import androidx.compose.material.icons.filled.Settings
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

private data class AmbientOrbitCardSpec(
    val card: PlayingCard,
    val radiusX: Float,
    val radiusY: Float,
    val baseAngleDeg: Float,
    val orbitDegPerSec: Float,
    val bobAmpY: Float,
    val phase: Float,
    val spinSpeedY: Float,
    val spinSpeedZ: Float,
    val tiltAmpX: Float,
    val depthScale: Float,
    val baseAlpha: Float
)

private val AMBIENT_ORBIT_SPECS = listOf(
    // Outer orbital ring around the parlor room
    AmbientOrbitCardSpec(PlayingCard(Suit.SPADES, Rank.ACE), 0.40f, 0.36f, 0f, 4.8f, 0.025f, 0.2f, 20f, 7f, 16f, 0.96f, 0.90f),
    AmbientOrbitCardSpec(PlayingCard(Suit.HEARTS, Rank.KING), 0.41f, 0.37f, 45f, 4.8f, 0.028f, 1.1f, -18f, -6f, 15f, 0.92f, 0.86f),
    AmbientOrbitCardSpec(PlayingCard(Suit.DIAMONDS, Rank.QUEEN), 0.39f, 0.35f, 90f, 4.8f, 0.022f, 2.0f, 16f, 8f, 14f, 0.86f, 0.82f),
    AmbientOrbitCardSpec(PlayingCard(Suit.CLUBS, Rank.JACK), 0.40f, 0.36f, 135f, 4.8f, 0.026f, 2.9f, -22f, -5f, 18f, 0.88f, 0.84f),
    AmbientOrbitCardSpec(PlayingCard(Suit.HEARTS, Rank.ACE), 0.41f, 0.37f, 180f, 4.8f, 0.024f, 3.8f, 14f, 5f, 13f, 0.94f, 0.88f),
    AmbientOrbitCardSpec(PlayingCard(Suit.SPADES, Rank.TEN), 0.38f, 0.35f, 225f, 4.8f, 0.027f, 4.7f, -16f, 10f, 16f, 0.82f, 0.78f),
    AmbientOrbitCardSpec(PlayingCard(Suit.DIAMONDS, Rank.SEVEN), 0.40f, 0.36f, 270f, 4.8f, 0.023f, 5.4f, 19f, -9f, 15f, 0.86f, 0.82f),
    AmbientOrbitCardSpec(PlayingCard(Suit.CLUBS, Rank.ACE), 0.39f, 0.36f, 315f, 4.8f, 0.025f, 0.9f, -15f, 6f, 12f, 0.90f, 0.84f),
    // Inner orbital ring closer to the chandelier
    AmbientOrbitCardSpec(PlayingCard(Suit.HEARTS, Rank.QUEEN), 0.25f, 0.23f, 28f, -6.2f, 0.020f, 1.7f, 15f, -7f, 13f, 0.68f, 0.64f),
    AmbientOrbitCardSpec(PlayingCard(Suit.SPADES, Rank.KING), 0.26f, 0.24f, 118f, -6.2f, 0.022f, 2.6f, -17f, 6f, 14f, 0.72f, 0.68f),
    AmbientOrbitCardSpec(PlayingCard(Suit.DIAMONDS, Rank.JACK), 0.24f, 0.22f, 208f, -6.2f, 0.019f, 3.5f, 18f, -8f, 17f, 0.66f, 0.60f),
    AmbientOrbitCardSpec(PlayingCard(Suit.CLUBS, Rank.NINE), 0.25f, 0.23f, 298f, -6.2f, 0.021f, 4.9f, 16f, 10f, 13f, 0.68f, 0.62f)
)

/**
 * Painted Parlor Clubhouse Room + 12 Weightless Vector Playing Cards Orbiting & Turning Round Together.
 * Every swap/summon/dismiss sweeps ALL 12 cards round the room in a circular orbit while twisting them in 3D.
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
    var orbitAngleAccumRad by remember { mutableFloatStateOf(0f) }
    var orbitVelocityRad by remember { mutableFloatStateOf(0f) }
    var twistAngleAccumDeg by remember { mutableFloatStateOf(0f) }
    var twistVelocityDeg by remember { mutableFloatStateOf(0f) }
    var swirlBurst by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(swapPulseKey) {
        if (swapPulseKey > 0) {
            val dir = if (swapDirection >= 0) 1 else -1
            orbitVelocityRad = dir * 2.55f
            twistVelocityDeg = dir * 580f
            swirlBurst = 1f
        }
    }

    LaunchedEffect(isCarouselActive) {
        val dir = if (isCarouselActive) 1 else -1
        orbitVelocityRad = dir * 1.45f
        twistVelocityDeg = dir * 360f
        swirlBurst = 0.80f
    }

    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    simTime += dt
                    orbitAngleAccumRad += orbitVelocityRad * dt
                    orbitVelocityRad *= (1f - 3.1f * dt).coerceAtLeast(0f)
                    twistAngleAccumDeg += twistVelocityDeg * dt
                    twistVelocityDeg *= (1f - 3.4f * dt).coerceAtLeast(0f)
                    swirlBurst *= (1f - 2.8f * dt).coerceAtLeast(0f)
                }
                lastNs = ns
            }
        }
    }

    val feltAccent = Color(feltTheme.hex)
    val density = LocalDensity.current.density
    val dimAlpha by animateFloatAsState(
        targetValue = if (isCarouselActive) 0.50f else 0.28f,
        animationSpec = tween(420),
        label = "parlor_dim_alpha"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }

        // Painted Club Regale Clubhouse Room Backdrop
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
                    center = Offset(w * 0.5f, h * 0.45f),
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

        // 12 Crisp Vector Playing Cards turning round in circular room orbits + twisting in 3D on every swap
        AMBIENT_ORBIT_SPECS.forEachIndexed { idx, spec ->
            val baseRad = (spec.baseAngleDeg + simTime * spec.orbitDegPerSec) * (PI.toFloat() / 180f)
            val ringFactor = if (idx < 8) 1.0f else 0.78f
            val theta = baseRad + orbitAngleAccumRad * ringFactor
            val expand = 1f + swirlBurst * 0.09f

            val xNorm = (0.50f + spec.radiusX * expand * cos(theta)).coerceIn(0.04f, 0.96f)
            val yNorm = (0.47f + spec.radiusY * expand * sin(theta) + spec.bobAmpY * sin(simTime * 0.9f + spec.phase)).coerceIn(0.05f, 0.93f)

            val rotY = (simTime * spec.spinSpeedY + spec.phase * 57f + twistAngleAccumDeg * (0.82f + (idx % 3) * 0.18f)) % 360f
            val rotZ = (sin(simTime * 0.55f + spec.phase) * 16f) +
                ((simTime * spec.spinSpeedZ) % 360f) * 0.14f +
                swirlBurst * swapDirection * (24f + (idx % 4) * 6f)
            val rotX = spec.tiltAmpX * sin(simTime * 0.7f + spec.phase) + swirlBurst * 16f * cos(spec.phase)

            val radY = (rotY * PI / 180.0).toFloat()
            val showBack = cos(radY) < 0f
            val edgeAlpha = (abs(cos(radY)) * 0.72f + 0.28f) * spec.baseAlpha * (if (isCarouselActive) 0.58f else 0.96f)

            val cardW = if (maxHeight < 340.dp) 36.dp else 44.dp
            val cardH = cardW * 1.46f
            val px = xNorm * widthPx - with(LocalDensity.current) { (cardW / 2).toPx() }
            val py = yNorm * heightPx - with(LocalDensity.current) { (cardH / 2).toPx() }
            val burstScale = spec.depthScale * (1f + swirlBurst * 0.09f)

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
                        alpha = edgeAlpha.coerceIn(0.20f, 0.96f)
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
 * - Idle: room stays open with orbiting cards and a slim bottom hint pill.
 * - Appear: single card sweeps & twists forward OUT OF the orbiting card ring into the center.
 * - Swap: outgoing card sweeps & twists BACK INTO the orbiting card ring while the new game card sweeps & twists IN FROM the ring, in sync with all 12 room cards turning round!
 * - Disappear (5.5s idle): card shrinks, twists, and flies back into the orbiting room cards.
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
    onOpenSettings: (GameMode) -> Unit = {},
    customizedModes: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    val safeCount = games.size
    val clampedIdx = if (safeCount > 0) focusedIndex.coerceIn(0, safeCount - 1) else 0
    var dragAccumulator by remember { mutableFloatStateOf(0f) }
    var swapDir by remember { mutableIntStateOf(1) }

    var activeMode by remember { mutableStateOf<GameMode?>(null) }
    var exitingMode by remember { mutableStateOf<GameMode?>(null) }
    var enterDir by remember { mutableIntStateOf(1) }
    var exitDir by remember { mutableIntStateOf(1) }

    val enterProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(1f) }

    val targetMode = if (cardsVisible && safeCount > 0) games[clampedIdx] else null

    LaunchedEffect(targetMode, cardsVisible) {
        val previous = activeMode
        if (targetMode == null) {
            if (previous != null) {
                exitDir = 1
                exitProgress.snapTo(0f)
                exitingMode = previous
                activeMode = null
            }
        } else if (previous == null) {
            exitingMode = null
            enterDir = swapDir
            enterProgress.snapTo(0f)
            activeMode = targetMode
        } else if (previous != targetMode) {
            exitDir = swapDir
            enterDir = swapDir
            exitProgress.snapTo(0f)
            enterProgress.snapTo(0f)
            exitingMode = previous
            activeMode = targetMode
        }
    }

    LaunchedEffect(exitingMode) {
        if (exitingMode != null) {
            val dur = if (activeMode == null) 620 else 440
            exitProgress.animateTo(1f, tween(durationMillis = dur, easing = FastOutSlowInEasing))
            exitingMode = null
        }
    }

    LaunchedEffect(activeMode) {
        if (activeMode != null) {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val density = LocalDensity.current.density
    val centerCardW = if (isCompactHeight) 176.dp else 224.dp
    val centerCardH = if (isCompactHeight) 208.dp else 274.dp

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
            visible = activeMode == null && exitingMode == null,
            enter = fadeIn(tween(380, delayMillis = 80)),
            exit = fadeOut(tween(150)),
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

        if (safeCount > 0 && (activeMode != null || exitingMode != null)) {
            val prevIdx = ((clampedIdx - 1) % safeCount + safeCount) % safeCount
            val nextIdx = (clampedIdx + 1) % safeCount
            val controlsAlpha = if (activeMode != null) (enterProgress.value * 1.4f).coerceIn(0f, 1f) else (1f - exitProgress.value).coerceIn(0f, 1f)

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(centerCardW, centerCardH)
                ) {
                    // Outgoing Card: twists, shrinks, and sweeps out into the orbiting ring of room cards
                    exitingMode?.let { outMode ->
                        val ep = exitProgress.value
                        val arcAngle = ep * (PI.toFloat() * 0.55f)
                        val outX = -exitDir * sin(arcAngle) * 148f
                        val outY = -72f * (1f - cos(arcAngle * 0.85f)) - ep * 24f
                        val outScale = 1f - 0.78f * ep
                        val outRotY = -exitDir * 190f * ep
                        val outRotX = 18f * ep
                        val outRotZ = -exitDir * 28f * ep
                        val outAlpha = ((1f - ep) * 1.35f).coerceIn(0f, 1f)

                        FloatingSingleShowcaseCard(
                            mode = outMode,
                            isFavorite = outMode.name in favoriteGames,
                            requestedPlayers = requestedPlayers,
                            isCompactHeight = isCompactHeight,
                            onSelect = {},
                            onInfo = {},
                            onToggleFavorite = {},
                            modifier = Modifier
                                .size(centerCardW, centerCardH)
                                .graphicsLayer {
                                    translationX = outX * density
                                    translationY = outY * density
                                    scaleX = outScale
                                    scaleY = outScale
                                    rotationY = outRotY
                                    rotationX = outRotX
                                    rotationZ = outRotZ
                                    cameraDistance = 14f * density
                                    alpha = outAlpha
                                }
                        )
                    }

                    // Incoming / Active Card: emerges from the orbiting card ring, grows, and twists forward
                    activeMode?.let { inMode ->
                        val ip = enterProgress.value
                        val inv = 1f - ip
                        val arcAngle = inv * (PI.toFloat() * 0.52f)
                        val inX = enterDir * sin(arcAngle) * 145f
                        val inY = -66f * (1f - cos(arcAngle * 0.85f)) - inv * 20f
                        val inScale = 0.24f + 0.76f * ip
                        val inRotY = enterDir * 175f * inv
                        val inRotX = -16f * inv
                        val inRotZ = enterDir * 24f * inv
                        val inAlpha = (ip * 1.45f).coerceIn(0f, 1f)

                        FloatingSingleShowcaseCard(
                            mode = inMode,
                            isFavorite = inMode.name in favoriteGames,
                            requestedPlayers = requestedPlayers,
                            isCompactHeight = isCompactHeight,
                            onSelect = { onLaunchGame(inMode) },
                            onInfo = { onShowInfo(inMode) },
                            onToggleFavorite = { onToggleFavorite(inMode) },
                            onSettings = { onOpenSettings(inMode) },
                            hasCustomSettings = inMode.name in customizedModes,
                            modifier = Modifier
                                .size(centerCardW, centerCardH)
                                .graphicsLayer {
                                    translationX = inX * density
                                    translationY = inY * density
                                    scaleX = inScale
                                    scaleY = inScale
                                    rotationY = inRotY
                                    rotationX = inRotX
                                    rotationZ = inRotZ
                                    cameraDistance = 14f * density
                                    alpha = inAlpha
                                }
                        )
                    }
                }

                if (safeCount > 1) {
                    val arrowSize = if (isCompactHeight) 30.dp else 34.dp
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.graphicsLayer {
                            alpha = controlsAlpha
                        }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0E1D15).copy(alpha = 0.92f),
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.78f)),
                            modifier = Modifier
                                .size(arrowSize)
                                .clickable {
                                    swapDir = -1
                                    onSwipeActive()
                                    onChangeIndex(prevIdx, -1)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous Game", tint = DeckColors.GoldAccent, modifier = Modifier.size(if (isCompactHeight) 18.dp else 20.dp))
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isCompactHeight) 4.dp else 5.dp)
                            ) {
                                for (d in 0 until dotCount) {
                                    val active = d == activeDot
                                    Box(
                                        modifier = Modifier
                                            .size(if (active) 7.5.dp else 5.dp)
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
                                .size(arrowSize)
                                .clickable {
                                    swapDir = 1
                                    onSwipeActive()
                                    onChangeIndex(nextIdx, 1)
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next Game", tint = DeckColors.GoldAccent, modifier = Modifier.size(if (isCompactHeight) 18.dp else 20.dp))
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
    onSettings: () -> Unit = {},
    hasCustomSettings: Boolean = false,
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
                    if (mode.hasSpecificSettings()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (hasCustomSettings) DeckColors.GoldAccent.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, DeckColors.GoldAccent.copy(alpha = if (hasCustomSettings) 0.95f else 0.55f), CircleShape)
                                .clickable(onClick = onSettings)
                        ) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = "Rules & Twists",
                                tint = DeckColors.GoldAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            if (hasCustomSettings) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .align(Alignment.TopEnd)
                                        .offset(x = (-2).dp, y = 2.dp)
                                        .background(DeckColors.GoldAccent, CircleShape)
                                )
                            }
                        }
                    }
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
                    .padding(top = if (isCompactHeight) 24.dp else 32.dp)
            ) {
                val previewCardW = if (isCompactHeight) 40.dp else 54.dp
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.height(if (isCompactHeight) 64.dp else 94.dp)
                ) {
                    Canvas(modifier = Modifier.size(if (isCompactHeight) 66.dp else 94.dp)) {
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
                            .offset(x = if (isCompactHeight) (-13).dp else (-16).dp, y = 3.dp)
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
                            .offset(x = if (isCompactHeight) 13.dp else 16.dp, y = (-2).dp)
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
                        fontSize = if (isCompactHeight) 13.5.sp else 17.sp,
                        lineHeight = if (isCompactHeight) 15.5.sp else 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = mode.subtitle,
                        color = DeckColors.EmeraldHighlight,
                        fontSize = if (isCompactHeight) 9.5.sp else 10.5.sp,
                        lineHeight = if (isCompactHeight) 11.5.sp else 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Button(
                    onClick = onSelect,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompactHeight) 30.dp else 36.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DeckColors.InkDark, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PLAY NOW", color = DeckColors.InkDark, fontSize = if (isCompactHeight) 11.sp else 11.5.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
