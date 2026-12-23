package com.deckhouse.cardtable.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.R
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Prioritizes richly illustrated clubhouse characters before procedural avatars
 * so 2P–4P tables look cohesive and premium.
 */
fun prioritizedRivals(
    playerAvatar: CharacterAvatar,
    gameMode: GameMode? = null
): List<CharacterAvatar> {
    val signatureRivals = favoriteGameRivalsFor(gameMode, playerAvatar)
    val preferred = listOf(
        CharacterAvatar.FOUJI,
        CharacterAvatar.KANO,
        CharacterAvatar.VM,
        CharacterAvatar.MUNNABHAI,
        CharacterAvatar.CARD_KID,
        CharacterAvatar.BYTE,
        CharacterAvatar.RAJA_ROYAL,
        CharacterAvatar.ACE_MAVERICK,
        CharacterAvatar.ARIA_SHARK,
        CharacterAvatar.FELIX,
        CharacterAvatar.SQUAWK,
        CharacterAvatar.HOOT
    )
    return (signatureRivals + preferred + CharacterAvatar.entries)
        .distinct()
        .filter { it != playerAvatar }
}

private val REDUNDANT_CARD_COUNT_REGEX = Regex("\\b\\d+\\s*c\\b", RegexOption.IGNORE_CASE)

private fun extractSecondaryStatTag(rawStat: String, cardCount: Int): String {
    if (rawStat.isBlank()) return ""
    val parts = rawStat.split("·", "|", "•")
        .map { it.trim() }
        .filter { part ->
            part.isNotBlank() &&
                !(cardCount > 0 && REDUNDANT_CARD_COUNT_REGEX.matches(part)) &&
                part != "${cardCount}c" &&
                part != "$cardCount cards" &&
                part != "$cardCount card"
        }
        .map { part ->
            when {
                part.equals("House Dealer", ignoreCase = true) -> "Dealer"
                part.equals("Dealer · ?", ignoreCase = true) -> "Dealer"
                else -> part
            }
        }
    return parts.joinToString(" · ").take(18)
}

/**
 * Soft parlor spotlight, pulsing radiant turn halo, and curved mahogany/leather armchair
 * silhouette behind half-body seated characters leaning onto the table rail.
 */
@Composable
fun ParlorChairBack(
    isTurn: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    mood: ToonMood = ToonMood.IDLE,
    teamIsAlly: Boolean? = null
) {
    val pulseActive = isTurn || mood == ToonMood.HAPPY || mood == ToonMood.SHOCK
    val pulse = if (pulseActive) {
        val infinite = rememberInfiniteTransition(label = "chair_turn_pulse")
        val p by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when {
                        mood == ToonMood.SHOCK -> 360
                        mood == ToonMood.HAPPY -> 520
                        else -> 860
                    },
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "chair_halo_alpha"
        )
        p
    } else {
        0f
    }

    val primaryGlow by animateColorAsState(
        targetValue = when {
            mood == ToonMood.SHOCK -> Color(0xFFFB7185)
            mood == ToonMood.HAPPY -> Color(0xFFFFE57F)
            isTurn -> DeckColors.GoldAccent
            mood == ToonMood.THINK -> Color(0xFF93C5FD)
            teamIsAlly == true -> Color(0xFF10B981)
            teamIsAlly == false -> Color(0xFFF43F5E)
            else -> accentColor
        },
        animationSpec = tween(220),
        label = "chair_primary_glow"
    )
    val rimColor by animateColorAsState(
        targetValue = when {
            mood == ToonMood.SHOCK -> Color(0xFFFDA4AF)
            mood == ToonMood.HAPPY -> Color(0xFFFFF3B0)
            isTurn -> DeckColors.GoldAccent
            teamIsAlly == true -> Color(0xFF34D399)
            teamIsAlly == false -> Color(0xFFFB7185)
            else -> Color(0xFF6F4526)
        },
        animationSpec = tween(220),
        label = "chair_rim_color"
    )

    Canvas(modifier = modifier.graphicsLayer { clip = false }) {
        val w = size.width
        val h = size.height

        // Strictly contained soft radial spotlight so the halo fades cleanly to transparent
        // before reaching the top/side bounds (prevents flat edge clipping).
        val haloAlpha = when {
            mood == ToonMood.HAPPY -> 0.48f + pulse * 0.24f
            mood == ToonMood.SHOCK -> 0.44f + pulse * 0.24f
            isTurn -> 0.38f + pulse * 0.22f
            mood == ToonMood.THINK -> 0.24f
            teamIsAlly != null -> 0.20f
            else -> 0.14f
        }
        val midGlow = when {
            mood == ToonMood.SHOCK -> Color(0xFFE11D48).copy(alpha = haloAlpha * 0.36f)
            mood == ToonMood.HAPPY -> DeckColors.GoldAccent.copy(alpha = haloAlpha * 0.38f)
            isTurn -> DeckColors.EmeraldHighlight.copy(alpha = 0.10f + pulse * 0.10f)
            else -> primaryGlow.copy(alpha = haloAlpha * 0.24f)
        }
        val haloCenter = Offset(w * 0.5f, h * 0.55f)
        val haloRadius = (minOf(w, h) * (0.45f + pulse * 0.04f)).coerceAtLeast(8f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryGlow.copy(alpha = haloAlpha),
                    midGlow,
                    primaryGlow.copy(alpha = haloAlpha * 0.12f),
                    Color.Transparent
                ),
                center = haloCenter,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = haloCenter
        )

        // Arched wingback leather parlor chair behind torso with plush tuft highlight & brass studs
        val chairTop = if (isTurn || mood == ToonMood.HAPPY) Color(0xFF6B351A) else if (mood == ToonMood.SHOCK) Color(0xFF5A1D24) else Color(0xFF3E1D0E)
        val chairMid = if (isTurn || mood == ToonMood.HAPPY) Color(0xFF3A190B) else if (mood == ToonMood.SHOCK) Color(0xFF300E13) else Color(0xFF230F07)
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(chairTop, chairMid, Color(0xFF120602))
            ),
            topLeft = Offset(w * 0.14f, h * 0.36f),
            size = Size(w * 0.72f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.34f, w * 0.34f)
        )
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (isTurn || mood == ToonMood.HAPPY) Color(0xFF9A5226).copy(alpha = 0.55f) else Color(0xFF5A2A15).copy(alpha = 0.32f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.54f),
                radius = w * 0.34f
            ),
            topLeft = Offset(w * 0.19f, h * 0.42f),
            size = Size(w * 0.62f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
        )
        drawRoundRect(
            color = rimColor.copy(alpha = if (pulseActive) 0.85f + pulse * 0.15f else if (teamIsAlly != null) 0.72f else 0.55f),
            topLeft = Offset(w * 0.14f, h * 0.36f),
            size = Size(w * 0.72f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.34f, w * 0.34f),
            style = Stroke(width = if (pulseActive) 2.5f else if (teamIsAlly != null) 1.55f else 1.1f)
        )
        if (pulseActive) {
            val ringColor = when {
                mood == ToonMood.SHOCK -> Color(0xFFFB7185)
                mood == ToonMood.HAPPY -> DeckColors.GoldAccent
                else -> DeckColors.EmeraldHighlight
            }
            drawRoundRect(
                color = ringColor.copy(alpha = 0.26f + pulse * 0.38f),
                topLeft = Offset(w * 0.09f, h * 0.31f),
                size = Size(w * 0.82f, h * 0.69f),
                cornerRadius = CornerRadius(w * 0.39f, w * 0.39f),
                style = Stroke(width = 1.6f)
            )
        }
        val studColor = if (pulseActive) DeckColors.GoldAccent else Color(0xFFB58947).copy(alpha = 0.55f)
        drawCircle(studColor, radius = 1.4f, center = Offset(w * 0.23f, h * 0.54f))
        drawCircle(studColor, radius = 1.4f, center = Offset(w * 0.77f, h * 0.54f))
        drawCircle(studColor, radius = 1.4f, center = Offset(w * 0.31f, h * 0.42f))
        drawCircle(studColor, radius = 1.4f, center = Offset(w * 0.69f, h * 0.42f))
    }
}

/**
 * Sleek beveled nameplate plaque along the table rail.
 * Active turn gleams bright brushed gold with a live glowing emerald dot;
 * inactive seats sit in refined dark espresso & muted bronze so the active player pops instantly.
 */
@Composable
fun HoyleNameplatePlaque(
    text: String,
    isTurn: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    subTag: String? = null,
    teamIsAlly: Boolean? = null
) {
    val outerShape = RoundedCornerShape(6.dp)
    val innerShape = RoundedCornerShape(4.5.dp)
    val rimColor = when {
        isTurn -> DeckColors.GoldAccent
        teamIsAlly == true -> Color(0xFF34D399).copy(alpha = 0.88f)
        teamIsAlly == false -> Color(0xFFFB7185).copy(alpha = 0.78f)
        else -> Color(0xFF7B5630).copy(alpha = 0.78f)
    }
    val plateBrush = if (isTurn) {
        Brush.verticalGradient(
            listOf(Color(0xFFFFF4C2), Color(0xFFF3CA5A), Color(0xFFC98E1F))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFF281911), Color(0xFF1A100A), Color(0xFF120A06))
        )
    }
    val textColor = if (isTurn) Color(0xFF1A0F05) else Color(0xFFF3E7CE)
    val cleanSub = subTag?.trim().orEmpty()

    val dotAlpha = if (isTurn) {
        val infinite = rememberInfiniteTransition(label = "plate_dot")
        val a by infinite.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
            label = "dot_a"
        )
        a
    } else {
        0f
    }

    Box(
        modifier = modifier
            .shadow(elevation = if (isTurn) 7.dp else 2.5.dp, shape = outerShape)
            .clip(outerShape)
            .background(Color(0xFF140904))
            .border(if (isTurn) 1.4.dp else if (teamIsAlly != null) 1.1.dp else 0.85.dp, rimColor, outerShape)
            .padding(1.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(innerShape)
                .background(plateBrush)
                .padding(
                    horizontal = if (compact) 4.dp else 6.dp,
                    vertical = if (compact) 2.5.dp else 3.dp
                )
        ) {
            if (isTurn) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 4.5.dp else 5.5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF059669).copy(alpha = dotAlpha))
                        .border(0.6.dp, Color(0xFFECFDF5), CircleShape)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = text,
                color = textColor,
                fontSize = if (compact) 8.4.sp else 9.2.sp,
                lineHeight = if (compact) 9.5.sp else 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.1.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (cleanSub.isNotEmpty()) {
                Spacer(modifier = Modifier.width(3.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (isTurn) Color(0xFF1E1308).copy(alpha = 0.82f)
                            else Color(0xFF0C2E21).copy(alpha = 0.92f)
                        )
                        .border(
                            0.5.dp,
                            DeckColors.GoldAccent.copy(alpha = if (isTurn) 0.55f else 0.45f),
                            RoundedCornerShape(3.dp)
                        )
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = suitRichText(cleanSub, darkBg = true),
                        color = DeckColors.GoldAccent,
                        fontSize = if (compact) 6.9.sp else 7.4.sp,
                        lineHeight = if (compact) 7.8.sp else 8.4.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamRoleMicroPill(
    label: String,
    isAlly: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = if (isAlly) Color(0xFF064E3B).copy(alpha = 0.96f) else Color(0xFF4C0519).copy(alpha = 0.95f),
        border = BorderStroke(
            0.8.dp,
            if (isAlly) Color(0xFF34D399) else Color(0xFFFB7185)
        ),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Text(
            text = label,
            color = if (isAlly) Color(0xFFA7F3D0) else Color(0xFFFECDD3),
            fontSize = 6.5.sp,
            lineHeight = 7.2.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 4.5.dp, vertical = 1.dp)
        )
    }
}

@Composable
fun ToonCharacterHead(
    avatar: CharacterAvatar,
    mood: ToonMood,
    isTurn: Boolean,
    accentColor: Color,
    size: Dp,
    modifier: Modifier = Modifier,
    useSeatedPose: Boolean = false,
    facingBias: Float = 0f,
    emoteNonce: Int = 0,
    cardCount: Int? = null
) {
    val showHeldCards = useSeatedPose && (cardCount == null || cardCount > 0)
    val fullMotion = useSeatedPose
    val gentleMotion = useSeatedPose || size >= 46.dp
    val seed = avatar.ordinal
    val phaseRad = remember(seed) { seed * 1.43 }

    // Continuous staggered idle & emotion clocks (unconditional when gentleMotion is true)
    val breathPhase: Float
    val swayPhase: Float
    val fxPhase: Float
    if (gentleMotion) {
        val infinite = rememberInfiniteTransition(label = "toon_life_$seed")
        val breathPeriod = remember(seed) { 2550 + (seed % 5) * 310 }
        val swayPeriod = remember(seed) { 4800 + (seed % 4) * 670 }
        val bp by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(breathPeriod, easing = LinearEasing), RepeatMode.Restart),
            label = "breath_p"
        )
        val sp by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(swayPeriod, easing = LinearEasing), RepeatMode.Restart),
            label = "sway_p"
        )
        val fp by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1350, easing = LinearEasing), RepeatMode.Restart),
            label = "fx_p"
        )
        breathPhase = bp
        swayPhase = sp
        fxPhase = fp
    } else {
        breathPhase = 0f
        swayPhase = 0f
        fxPhase = 0f
    }

    val breath = if (gentleMotion) sin(breathPhase * 2.0 * PI + phaseRad).toFloat() else 0f
    val sway = if (gentleMotion) sin(swayPhase * 2.0 * PI + phaseRad * 0.7).toFloat() else 0f
    val lookSway = if (gentleMotion) cos(swayPhase * 2.0 * PI + phaseRad * 1.3).toFloat() else 0f
    val happyWave = if (gentleMotion) sin(fxPhase * 4.0 * PI + phaseRad).toFloat() else 0f
    val thinkWave = if (gentleMotion) sin(swayPhase * 4.0 * PI + phaseRad).toFloat() else 0f
    val shockJitter = if (gentleMotion) sin(fxPhase * 12.0 * PI + phaseRad).toFloat() else 0f

    // Staggered blinking & Hoyle-style idle quirks
    var isBlinking by remember(avatar) { mutableStateOf(false) }
    var idlePeekMood by remember(avatar) { mutableStateOf<ToonMood?>(null) }
    var idleGazeX by remember(avatar) { mutableFloatStateOf(0f) }

    val quirkRotZ = remember(avatar) { Animatable(0f) }
    val quirkRotY = remember(avatar) { Animatable(0f) }
    val quirkRotX = remember(avatar) { Animatable(0f) }
    val quirkShiftY = remember(avatar) { Animatable(0f) }
    val quirkScaleY = remember(avatar) { Animatable(1f) }

    val impShiftX = remember(avatar) { Animatable(0f) }
    val impShiftY = remember(avatar) { Animatable(0f) }
    val impScaleX = remember(avatar) { Animatable(1f) }
    val impScaleY = remember(avatar) { Animatable(1f) }
    val impRotZ = remember(avatar) { Animatable(0f) }

    val latestMood by rememberUpdatedState(mood)
    val latestFacing by rememberUpdatedState(facingBias)

    LaunchedEffect(avatar, gentleMotion) {
        if (!gentleMotion) return@LaunchedEffect
        delay(((seed * 530L) % 2400L) + 800L)
        while (true) {
            delay(Random.nextLong(2300L, 4900L))
            if (latestMood != ToonMood.SHOCK && latestMood != ToonMood.HAPPY) {
                isBlinking = true
                delay(125L)
                isBlinking = false
                if (Random.nextInt(4) == 0) {
                    delay(115L)
                    isBlinking = true
                    delay(100L)
                    isBlinking = false
                }
            }
        }
    }

    LaunchedEffect(avatar, fullMotion) {
        if (!fullMotion) return@LaunchedEffect
        var quirkIdx = seed
        delay(1200L + ((seed * 970L) % 3600L))
        while (true) {
            delay(Random.nextLong(3400L, 6800L))
            if (latestMood != ToonMood.IDLE) continue
            when (quirkIdx % 4) {
                0 -> {
                    // Peek down closely at held cards
                    idlePeekMood = ToonMood.THINK
                    val tiltDir = if (seed % 2 == 0) -3.8f else 3.8f
                    launch { quirkRotX.animateTo(11f, tween(220, easing = FastOutSlowInEasing)) }
                    launch { quirkShiftY.animateTo(2.8f, tween(220, easing = FastOutSlowInEasing)) }
                    quirkRotZ.animateTo(tiltDir, tween(220, easing = FastOutSlowInEasing))
                    delay(660L)
                    launch { quirkRotX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                    launch { quirkShiftY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                    quirkRotZ.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                    idlePeekMood = null
                }
                1 -> {
                    // Glance left & right across the table like reading tells
                    val dir = if (latestFacing != 0f) latestFacing else if (Random.nextBoolean()) 1f else -1f
                    idleGazeX = dir * 2.2f
                    launch { quirkRotY.animateTo(dir * 14f, tween(260, easing = FastOutSlowInEasing)) }
                    quirkRotZ.animateTo(dir * 2.8f, tween(260, easing = FastOutSlowInEasing))
                    delay(480L)
                    idleGazeX = -dir * 1.9f
                    launch { quirkRotY.animateTo(-dir * 9f, tween(320, easing = FastOutSlowInEasing)) }
                    quirkRotZ.animateTo(-dir * 2.0f, tween(320, easing = FastOutSlowInEasing))
                    delay(400L)
                    idleGazeX = 0f
                    launch { quirkRotY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                    quirkRotZ.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                }
                2 -> {
                    // Playful confident chuckle / double-nod
                    idlePeekMood = ToonMood.HAPPY
                    repeat(2) {
                        launch { quirkScaleY.animateTo(1.055f, tween(95)) }
                        quirkShiftY.animateTo(-4.2f, tween(95))
                        launch { quirkScaleY.animateTo(0.965f, tween(95)) }
                        quirkShiftY.animateTo(0.8f, tween(95))
                    }
                    launch { quirkScaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy)) }
                    quirkShiftY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                    delay(220L)
                    idlePeekMood = null
                }
                else -> {
                    // Relaxed Hoyle inhale stretch & shoulder settle
                    launch { quirkScaleY.animateTo(1.06f, tween(380, easing = FastOutSlowInEasing)) }
                    launch { quirkRotX.animateTo(-5f, tween(380, easing = FastOutSlowInEasing)) }
                    quirkShiftY.animateTo(-3.2f, tween(380, easing = FastOutSlowInEasing))
                    delay(260L)
                    launch { quirkScaleY.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)) }
                    launch { quirkRotX.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                    quirkShiftY.animateTo(0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow))
                }
            }
            quirkIdx++
        }
    }

    var initializedMood by remember(avatar) { mutableStateOf(false) }
    LaunchedEffect(mood, emoteNonce, fullMotion) {
        idlePeekMood = null
        if (!fullMotion) return@LaunchedEffect
        val firstIdle = !initializedMood && mood == ToonMood.IDLE && emoteNonce == 0
        initializedMood = true
        if (firstIdle) return@LaunchedEffect

        // Smoothly release any in-flight quirk so real emotion hits cleanly
        launch { quirkRotX.snapTo(0f) }
        launch { quirkRotY.snapTo(0f) }
        launch { quirkRotZ.snapTo(0f) }
        launch { quirkShiftY.snapTo(0f) }
        launch { quirkScaleY.snapTo(1f) }

        when (mood) {
            ToonMood.HAPPY -> {
                launch {
                    impScaleY.animateTo(0.89f, tween(65))
                    impScaleY.animateTo(1.13f, tween(115))
                    impScaleY.animateTo(0.93f, tween(105))
                    impScaleY.animateTo(1.08f, tween(95))
                    impScaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impScaleX.animateTo(1.10f, tween(65))
                    impScaleX.animateTo(0.91f, tween(115))
                    impScaleX.animateTo(1.07f, tween(105))
                    impScaleX.animateTo(0.94f, tween(95))
                    impScaleX.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impShiftY.animateTo(2.5f, tween(65))
                    impShiftY.animateTo(-12f, tween(115))
                    impShiftY.animateTo(0f, tween(105))
                    impShiftY.animateTo(-6.5f, tween(95))
                    impShiftY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impRotZ.animateTo(-4.5f, tween(70))
                    impRotZ.animateTo(6.8f, tween(115))
                    impRotZ.animateTo(-5.2f, tween(110))
                    impRotZ.animateTo(3.0f, tween(95))
                    impRotZ.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                }
            }
            ToonMood.SHOCK -> {
                launch {
                    impScaleY.animateTo(1.15f, tween(60))
                    impScaleY.animateTo(0.90f, tween(120))
                    impScaleY.animateTo(1.04f, tween(90))
                    impScaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impScaleX.animateTo(0.88f, tween(60))
                    impScaleX.animateTo(1.10f, tween(120))
                    impScaleX.animateTo(0.97f, tween(90))
                    impScaleX.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impShiftY.animateTo(-6.5f, tween(60))
                    impShiftY.animateTo(2.5f, tween(110))
                    impShiftY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    for (dx in listOf(9.5f, -9.0f, 6.5f, -4.5f, 2.5f, 0f)) {
                        impShiftX.animateTo(dx, tween(52))
                    }
                }
                launch {
                    for (rz in listOf(-7.5f, 6.0f, -4.2f, 2.2f, 0f)) {
                        impRotZ.animateTo(rz, tween(58))
                    }
                }
            }
            ToonMood.THINK -> {
                val leanDir = if (latestFacing < 0f) 4.2f else -4.2f
                launch {
                    impShiftY.animateTo(-3.5f, tween(130))
                    impShiftY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impScaleY.animateTo(1.05f, tween(130))
                    impScaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impRotZ.animateTo(leanDir, tween(140))
                    impRotZ.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                }
            }
            ToonMood.IDLE -> {
                // Crisp action nod when a rival draws, discards, or bids
                val nodDir = when {
                    latestFacing > 0f -> 3.8f
                    latestFacing < 0f -> -3.8f
                    else -> 2.8f
                }
                launch {
                    impShiftY.animateTo(-4.8f, tween(90))
                    impShiftY.animateTo(1.8f, tween(95))
                    impShiftY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impScaleY.animateTo(1.06f, tween(90))
                    impScaleY.animateTo(0.96f, tween(95))
                    impScaleY.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
                }
                launch {
                    impRotZ.animateTo(nodDir, tween(90))
                    impRotZ.animateTo(0f, spring(Spring.DampingRatioMediumBouncy))
                }
            }
        }
    }

    val effectiveMood = if (mood != ToonMood.IDLE) mood else (idlePeekMood ?: ToonMood.IDLE)
    val blinkNow = isBlinking && effectiveMood != ToonMood.SHOCK && effectiveMood != ToonMood.HAPPY
    val activeGazeX = if (effectiveMood == ToonMood.THINK) thinkWave * 2.2f else idleGazeX

    val baseScale by animateFloatAsState(
        targetValue = when {
            mood == ToonMood.HAPPY -> 1.065f
            mood == ToonMood.SHOCK -> 1.035f
            mood == ToonMood.THINK -> 1.045f
            isTurn -> 1.035f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "toon_scale"
    )
    val baseTilt by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.THINK -> if (facingBias < 0f) 3.2f else -3.2f
            ToonMood.HAPPY -> 1.8f
            ToonMood.SHOCK -> -2.2f
            ToonMood.IDLE -> 0f
        },
        animationSpec = tween(220),
        label = "toon_tilt"
    )
    val baseRotX by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.THINK -> 6.0f
            ToonMood.HAPPY -> -3.0f
            ToonMood.SHOCK -> -4.5f
            ToonMood.IDLE -> 0f
        },
        animationSpec = tween(220),
        label = "toon_rotx"
    )
    val glowColor by animateColorAsState(
        targetValue = when {
            mood == ToonMood.SHOCK -> Color(0xFFFB7185)
            mood == ToonMood.HAPPY -> DeckColors.GoldAccent
            isTurn -> DeckColors.GoldAccent
            else -> accentColor.copy(alpha = 0.7f)
        },
        animationSpec = tween(220),
        label = "toon_glow"
    )

    val usesCutoutRig = avatar == CharacterAvatar.VM && useSeatedPose && effectiveMood == ToonMood.IDLE
    val breathScaleY = if (usesCutoutRig) 1f else if (fullMotion) 1f + 0.032f * breath else if (gentleMotion) 1f + 0.015f * breath else 1f
    val breathScaleX = if (usesCutoutRig) 1f else if (fullMotion) 1f - 0.015f * breath else if (gentleMotion) 1f - 0.007f * breath else 1f
    val moodWaveY = when {
        usesCutoutRig -> 0f
        !fullMotion -> if (isTurn && gentleMotion) -1.2f * abs(breath) else 0f
        mood == ToonMood.HAPPY -> -abs(happyWave) * 5.8f
        mood == ToonMood.THINK -> -1.5f + breath * 1.1f
        mood == ToonMood.SHOCK -> shockJitter * 0.9f
        isTurn -> -2.6f * (breath * 0.5f + 0.5f)
        else -> -1.8f * breath
    }
    val moodWaveRotZ = when {
        usesCutoutRig -> 0f
        !fullMotion -> if (gentleMotion) sway * 1.1f else 0f
        mood == ToonMood.HAPPY -> happyWave * 5.4f
        mood == ToonMood.THINK -> thinkWave * 2.9f
        mood == ToonMood.SHOCK -> shockJitter * 1.6f
        else -> sway * 2.1f
    }
    val moodWaveRotY = when {
        usesCutoutRig -> 0f
        !fullMotion -> 0f
        mood == ToonMood.THINK -> facingBias * 4.5f + thinkWave * 6.5f
        mood == ToonMood.HAPPY -> happyWave * 4.5f
        else -> facingBias * 5.5f + lookSway * 5.8f
    }

    val pathA = remember { Path() }
    val pathB = remember { Path() }
    val inkOutline = Color(0xFF121014)

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .size(size)
            .graphicsLayer { clip = false }
    ) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = if (useSeatedPose) TransformOrigin(0.5f, 1.0f) else TransformOrigin.Center
                    cameraDistance = 12f * density
                    clip = false
                    scaleX = baseScale * breathScaleX * impScaleX.value
                    scaleY = baseScale * breathScaleY * quirkScaleY.value * impScaleY.value
                    rotationZ = baseTilt + moodWaveRotZ + quirkRotZ.value + impRotZ.value
                    rotationY = moodWaveRotY + quirkRotY.value
                    rotationX = if (fullMotion) baseRotX + quirkRotX.value else 0f
                    translationX = impShiftX.value
                    translationY = moodWaveY + quirkShiftY.value + impShiftY.value
                }
        ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            if (!useSeatedPose) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.30f), Color(0xFF0A1D16))
                    ),
                    radius = w * 0.47f,
                    center = Offset(w * 0.5f, h * 0.50f)
                )
                drawCircle(
                    color = glowColor.copy(alpha = if (isTurn) 0.96f else 0.50f),
                    radius = w * 0.47f,
                    center = Offset(w * 0.5f, h * 0.50f),
                    style = Stroke(width = (w * if (isTurn) 0.052f else 0.032f).coerceAtLeast(1.8f))
                )
            }

            // Half-body seated proportions when leaning on table rail vs compact face badge
            val headCy = if (useSeatedPose) h * 0.35f else h * 0.46f
            val headR = if (useSeatedPose) w * 0.23f else w * 0.29f
            val eyeY = headCy - headR * 0.04f
            val leftEyeX = w * 0.5f - headR * 0.38f
            val rightEyeX = w * 0.5f + headR * 0.38f
            val outlineW = (w * 0.024f).coerceIn(1.3f, 2.8f)

            when (avatar) {
                CharacterAvatar.BYTE, CharacterAvatar.CARD_KID, CharacterAvatar.FOUJI, CharacterAvatar.KANO, CharacterAvatar.VM, CharacterAvatar.MUNNABHAI -> Unit

                CharacterAvatar.FELIX -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.67f
                    val torsoW = if (useSeatedPose) w * 0.80f else w * 0.74f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF3B485E), Color(0xFF1E2634), Color(0xFF0E131B))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.18f)
                    )
                    drawRoundRect(
                        color = inkOutline,
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.18f),
                        style = Stroke(outlineW)
                    )
                    // Tuxedo shirt V + crisp notched lapels + sculpted crimson bowtie
                    pathA.reset()
                    pathA.moveTo(w * 0.39f, torsoTop); pathA.lineTo(w * 0.61f, torsoTop); pathA.lineTo(w * 0.50f, torsoTop + h * 0.22f); pathA.close()
                    drawPath(pathA, Color(0xFFF8FAFC))
                    drawLine(Color(0xFF94A3B8), Offset(w * 0.39f, torsoTop), Offset(w * 0.50f, torsoTop + h * 0.22f), strokeWidth = 1.6f)
                    drawLine(Color(0xFF94A3B8), Offset(w * 0.61f, torsoTop), Offset(w * 0.50f, torsoTop + h * 0.22f), strokeWidth = 1.6f)
                    pathB.reset()
                    pathB.moveTo(w * 0.41f, torsoTop + h * 0.02f)
                    pathB.lineTo(w * 0.50f, torsoTop + h * 0.055f)
                    pathB.lineTo(w * 0.59f, torsoTop + h * 0.02f)
                    pathB.lineTo(w * 0.59f, torsoTop + h * 0.09f)
                    pathB.lineTo(w * 0.50f, torsoTop + h * 0.055f)
                    pathB.lineTo(w * 0.41f, torsoTop + h * 0.09f)
                    pathB.close()
                    drawPath(pathB, Color(0xFFE11D48))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.032f, center = Offset(w * 0.5f, torsoTop + h * 0.055f))

                    // Pointed Cat Ears with warm inner pink ear lining
                    pathA.reset()
                    pathA.moveTo(w * 0.27f, headCy - headR * 0.18f); pathA.lineTo(w * 0.21f, headCy - headR * 1.28f); pathA.lineTo(w * 0.45f, headCy - headR * 0.76f); pathA.close()
                    pathB.reset()
                    pathB.moveTo(w * 0.73f, headCy - headR * 0.18f); pathB.lineTo(w * 0.79f, headCy - headR * 1.28f); pathB.lineTo(w * 0.55f, headCy - headR * 0.76f); pathB.close()
                    drawPath(pathA, Color(0xFF283548))
                    drawPath(pathB, Color(0xFF283548))
                    drawPath(pathA, inkOutline, style = Stroke(outlineW, join = StrokeJoin.Round))
                    drawPath(pathB, inkOutline, style = Stroke(outlineW, join = StrokeJoin.Round))
                    drawCircle(Color(0xFFFDA4AF).copy(alpha = 0.7f), radius = headR * 0.16f, center = Offset(w * 0.30f, headCy - headR * 0.76f))
                    drawCircle(Color(0xFFFDA4AF).copy(alpha = 0.7f), radius = headR * 0.16f, center = Offset(w * 0.70f, headCy - headR * 0.76f))

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF475A75), Color(0xFF263347), Color(0xFF17202D)),
                            center = Offset(w * 0.44f, headCy - headR * 0.22f),
                            radius = headR * 1.18f
                        ),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    drawOval(Color(0xFFF8FAFC), topLeft = Offset(w * 0.5f - headR * 0.62f, headCy + headR * 0.02f), size = Size(headR * 1.24f, headR * 0.70f))
                    // Cute pink cat nose & muzzle smile
                    pathA.reset()
                    pathA.moveTo(w * 0.47f, headCy + headR * 0.16f)
                    pathA.lineTo(w * 0.53f, headCy + headR * 0.16f)
                    pathA.lineTo(w * 0.50f, headCy + headR * 0.30f)
                    pathA.close()
                    drawPath(pathA, Color(0xFFFB7185))
                    when {
                        effectiveMood == ToonMood.HAPPY -> {
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.08f), Size(headR * 0.44f, headR * 0.24f), style = Stroke(2.8f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.08f), Size(headR * 0.44f, headR * 0.24f), style = Stroke(2.8f, cap = StrokeCap.Round))
                        }
                        effectiveMood == ToonMood.SHOCK -> {
                            drawCircle(Color(0xFFFEF08A), radius = headR * 0.25f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFFFEF08A), radius = headR * 0.25f, center = Offset(rightEyeX, eyeY))
                            drawCircle(inkOutline, radius = headR * 0.11f, center = Offset(leftEyeX, eyeY))
                            drawCircle(inkOutline, radius = headR * 0.11f, center = Offset(rightEyeX, eyeY))
                        }
                        blinkNow -> {
                            drawLine(inkOutline, Offset(leftEyeX - headR * 0.20f, eyeY), Offset(leftEyeX + headR * 0.20f, eyeY), strokeWidth = 2.4f, cap = StrokeCap.Round)
                            drawLine(inkOutline, Offset(rightEyeX - headR * 0.20f, eyeY), Offset(rightEyeX + headR * 0.20f, eyeY), strokeWidth = 2.4f, cap = StrokeCap.Round)
                        }
                        else -> {
                            val dx = (if (effectiveMood == ToonMood.THINK) 1.8f else 0f) + activeGazeX
                            val dy = if (effectiveMood == ToonMood.THINK) -1.5f else 0f
                            drawOval(Color(0xFF10B981), topLeft = Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.19f), size = Size(headR * 0.44f, headR * 0.38f))
                            drawOval(Color(0xFF10B981), topLeft = Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.19f), size = Size(headR * 0.44f, headR * 0.38f))
                            drawOval(inkOutline, topLeft = Offset(leftEyeX - headR * 0.09f + dx, eyeY - headR * 0.14f + dy), size = Size(headR * 0.18f, headR * 0.28f))
                            drawOval(inkOutline, topLeft = Offset(rightEyeX - headR * 0.09f + dx, eyeY - headR * 0.14f + dy), size = Size(headR * 0.18f, headR * 0.28f))
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(leftEyeX - 1.5f + dx * 0.3f, eyeY - 1.8f))
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(rightEyeX - 1.5f + dx * 0.3f, eyeY - 1.8f))
                        }
                    }
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.16f, headCy + headR * 0.18f), Offset(w * 0.34f, headCy + headR * 0.26f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.17f, headCy + headR * 0.34f), Offset(w * 0.35f, headCy + headR * 0.34f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.84f, headCy + headR * 0.18f), Offset(w * 0.66f, headCy + headR * 0.26f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.83f, headCy + headR * 0.34f), Offset(w * 0.65f, headCy + headR * 0.34f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    if (showHeldCards) drawHeldMiniCardFan(w, h, sway * 3.5f)
                }

                CharacterAvatar.SQUAWK -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.67f
                    val torsoW = if (useSeatedPose) w * 0.80f else w * 0.74f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A), Color(0xFF070B12))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.18f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.18f), style = Stroke(outlineW))
                    // Pirate captain gold epaulettes + crimson ascot + brass double-breasted buttons
                    pathA.reset()
                    pathA.moveTo(w * 0.40f, torsoTop); pathA.lineTo(w * 0.60f, torsoTop); pathA.lineTo(w * 0.50f, torsoTop + h * 0.16f); pathA.close()
                    drawPath(pathA, Color(0xFFDC2626))
                    drawRoundRect(DeckColors.GoldAccent, Offset(torsoX, torsoTop), Size(w * 0.15f, h * 0.06f), CornerRadius(3f))
                    drawRoundRect(DeckColors.GoldAccent, Offset(torsoX + torsoW - w * 0.15f, torsoTop), Size(w * 0.15f, h * 0.06f), CornerRadius(3f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.028f, center = Offset(w * 0.39f, torsoTop + h * 0.12f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.028f, center = Offset(w * 0.61f, torsoTop + h * 0.12f))

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFF87171), Color(0xFFDC2626), Color(0xFF991B1B)), center = Offset(w * 0.44f, headCy - headR * 0.18f), radius = headR * 1.15f),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    // White parrot cheek patches
                    drawOval(Color(0xFFFFFBEB), topLeft = Offset(leftEyeX - headR * 0.32f, eyeY - headR * 0.26f), size = Size(headR * 0.64f, headR * 0.54f))
                    drawOval(Color(0xFFFFFBEB), topLeft = Offset(rightEyeX - headR * 0.32f, eyeY - headR * 0.26f), size = Size(headR * 0.64f, headR * 0.54f))
                    // Tricorn Pirate Hat with gold braid rim & crest
                    drawArc(Color(0xFF0F172A), 180f, 180f, true, Offset(w * 0.5f - headR * 1.28f, headCy - headR * 1.38f), Size(headR * 2.56f, headR * 1.24f))
                    drawArc(DeckColors.GoldAccent, 188f, 164f, false, Offset(w * 0.5f - headR * 1.24f, headCy - headR * 1.34f), Size(headR * 2.48f, headR * 1.18f), style = Stroke(1.8f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.18f, center = Offset(w * 0.5f, headCy - headR * 0.96f))

                    if (effectiveMood == ToonMood.HAPPY) {
                        drawArc(inkOutline, 180f, 180f, false, Offset(leftEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                        drawArc(inkOutline, 180f, 180f, false, Offset(rightEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                    } else if (blinkNow) {
                        drawLine(inkOutline, Offset(leftEyeX - headR * 0.15f, eyeY), Offset(leftEyeX + headR * 0.15f, eyeY), strokeWidth = 2.2f, cap = StrokeCap.Round)
                        drawLine(inkOutline, Offset(rightEyeX - headR * 0.15f, eyeY), Offset(rightEyeX + headR * 0.15f, eyeY), strokeWidth = 2.2f, cap = StrokeCap.Round)
                    } else {
                        val pr = if (effectiveMood == ToonMood.SHOCK) headR * 0.10f else headR * 0.15f
                        drawCircle(inkOutline, radius = pr, center = Offset(leftEyeX + activeGazeX * 0.7f, eyeY))
                        drawCircle(inkOutline, radius = pr, center = Offset(rightEyeX + activeGazeX * 0.7f, eyeY))
                        drawCircle(Color.White, radius = headR * 0.055f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
                        drawCircle(Color.White, radius = headR * 0.055f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.5f - headR * 0.30f, headCy + headR * 0.16f)
                    pathA.lineTo(w * 0.5f + headR * 0.30f, headCy + headR * 0.16f)
                    pathA.lineTo(w * 0.50f, headCy + (if (effectiveMood == ToonMood.SHOCK) headR * 0.78f else headR * 0.62f))
                    pathA.close()
                    drawPath(pathA, Brush.verticalGradient(listOf(Color(0xFFFBBF24), Color(0xFFD97706))))
                    drawPath(pathA, inkOutline, style = Stroke(outlineW * 0.75f, join = StrokeJoin.Round))
                    if (showHeldCards) drawHeldMiniCardFan(w, h, sway * 3.5f)
                }

                CharacterAvatar.HOOT -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.67f
                    val torsoW = if (useSeatedPose) w * 0.80f else w * 0.74f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF92400E), Color(0xFF5A2506), Color(0xFF341402))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.18f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.18f), style = Stroke(outlineW))
                    drawRoundRect(Color(0xFFFDE68A), Offset(w * 0.42f, torsoTop), Size(w * 0.16f, h * 0.22f), CornerRadius(3f))
                    drawLine(Color(0xFF78350F), Offset(w * 0.37f, torsoTop), Offset(w * 0.48f, torsoTop + h * 0.18f), strokeWidth = 2.0f)
                    drawLine(Color(0xFF78350F), Offset(w * 0.63f, torsoTop), Offset(w * 0.52f, torsoTop + h * 0.18f), strokeWidth = 2.0f)
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.036f, center = Offset(w * 0.5f, torsoTop + h * 0.07f))

                    // Owl feathered brow tufts
                    pathA.reset()
                    pathA.moveTo(w * 0.5f - headR * 0.85f, headCy - headR * 0.45f)
                    pathA.lineTo(w * 0.5f - headR * 1.05f, headCy - headR * 1.12f)
                    pathA.lineTo(w * 0.5f - headR * 0.30f, headCy - headR * 0.82f)
                    pathA.close()
                    pathB.reset()
                    pathB.moveTo(w * 0.5f + headR * 0.85f, headCy - headR * 0.45f)
                    pathB.lineTo(w * 0.5f + headR * 1.05f, headCy - headR * 1.12f)
                    pathB.lineTo(w * 0.5f + headR * 0.30f, headCy - headR * 0.82f)
                    pathB.close()
                    drawPath(pathA, Color(0xFF78350F))
                    drawPath(pathB, Color(0xFF78350F))

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFB45309), Color(0xFF78350F), Color(0xFF4A1D04)), center = Offset(w * 0.44f, headCy - headR * 0.18f), radius = headR * 1.15f),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    drawCircle(Color(0xFFFEF3C7), radius = headR * 0.36f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color(0xFFFEF3C7), radius = headR * 0.36f, center = Offset(rightEyeX, eyeY))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.36f, center = Offset(leftEyeX, eyeY), style = Stroke(2.2f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.36f, center = Offset(rightEyeX, eyeY), style = Stroke(2.2f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.48f, eyeY), Offset(w * 0.52f, eyeY), strokeWidth = 2.0f)
                    when {
                        effectiveMood == ToonMood.HAPPY -> {
                            drawArc(inkOutline, 180f, 180f, false, Offset(leftEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                            drawArc(inkOutline, 180f, 180f, false, Offset(rightEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                        }
                        blinkNow -> {
                            drawLine(inkOutline, Offset(leftEyeX - headR * 0.16f, eyeY), Offset(leftEyeX + headR * 0.16f, eyeY), strokeWidth = 2.2f, cap = StrokeCap.Round)
                            drawLine(inkOutline, Offset(rightEyeX - headR * 0.16f, eyeY), Offset(rightEyeX + headR * 0.16f, eyeY), strokeWidth = 2.2f, cap = StrokeCap.Round)
                        }
                        else -> {
                            val pr = if (effectiveMood == ToonMood.SHOCK) headR * 0.09f else headR * 0.15f
                            val dx = (if (effectiveMood == ToonMood.THINK) 1.6f else 0f) + activeGazeX * 0.8f
                            val dy = if (effectiveMood == ToonMood.THINK) -1.5f else 0f
                            drawCircle(inkOutline, radius = pr, center = Offset(leftEyeX + dx, eyeY + dy))
                            drawCircle(inkOutline, radius = pr, center = Offset(rightEyeX + dx, eyeY + dy))
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
                        }
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.45f, headCy + headR * 0.26f); pathA.lineTo(w * 0.55f, headCy + headR * 0.26f); pathA.lineTo(w * 0.50f, headCy + headR * 0.60f); pathA.close()
                    drawPath(pathA, Color(0xFFF59E0B))
                    drawPath(pathA, inkOutline, style = Stroke(1.0f, join = StrokeJoin.Round))
                    if (showHeldCards) drawHeldMiniCardFan(w, h, sway * 3.5f)
                }

                CharacterAvatar.ACE_MAVERICK -> {
                    val torsoTop = if (useSeatedPose) h * 0.53f else h * 0.66f
                    val torsoW = if (useSeatedPose) w * 0.82f else w * 0.74f
                    val torsoX = (w - torsoW) * 0.5f
                    // Tailored midnight blazer with shaded shoulder volume
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF1E3A8A), Color(0xFF15296B), Color(0xFF0A153A))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.18f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.18f), style = Stroke(outlineW))
                    // Crisp white V dress shirt + notched lapels + silk tie + gold tie-bar & pocket square
                    pathA.reset()
                    pathA.moveTo(w * 0.39f, torsoTop); pathA.lineTo(w * 0.61f, torsoTop); pathA.lineTo(w * 0.50f, torsoTop + h * 0.26f); pathA.close()
                    drawPath(pathA, Color(0xFFF8FAFC))
                    // Blazer notched lapels
                    pathB.reset()
                    pathB.moveTo(w * 0.34f, torsoTop + h * 0.01f); pathB.lineTo(w * 0.40f, torsoTop); pathB.lineTo(w * 0.48f, torsoTop + h * 0.21f); pathB.lineTo(w * 0.38f, torsoTop + h * 0.14f); pathB.close()
                    drawPath(pathB, Color(0xFF2849A8))
                    pathB.reset()
                    pathB.moveTo(w * 0.66f, torsoTop + h * 0.01f); pathB.lineTo(w * 0.60f, torsoTop); pathB.lineTo(w * 0.52f, torsoTop + h * 0.21f); pathB.lineTo(w * 0.62f, torsoTop + h * 0.14f); pathB.close()
                    drawPath(pathB, Color(0xFF2849A8))
                    // Silk tie
                    pathA.reset()
                    pathA.moveTo(w * 0.475f, torsoTop + h * 0.02f); pathA.lineTo(w * 0.525f, torsoTop + h * 0.02f); pathA.lineTo(w * 0.54f, torsoTop + h * 0.21f); pathA.lineTo(w * 0.50f, torsoTop + h * 0.26f); pathA.lineTo(w * 0.46f, torsoTop + h * 0.21f); pathA.close()
                    drawPath(pathA, Brush.verticalGradient(listOf(Color(0xFF38BDF8), Color(0xFF0284C7))))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.47f, torsoTop + h * 0.11f), Offset(w * 0.53f, torsoTop + h * 0.11f), strokeWidth = 1.6f)
                    // Silk pocket square
                    pathA.reset()
                    pathA.moveTo(torsoX + torsoW * 0.17f, torsoTop + h * 0.12f); pathA.lineTo(torsoX + torsoW * 0.24f, torsoTop + h * 0.06f); pathA.lineTo(torsoX + torsoW * 0.30f, torsoTop + h * 0.12f); pathA.close()
                    drawPath(pathA, Color(0xFFFEF08A))

                    // Neck + warm ears
                    drawRoundRect(Color(0xFFD5966E), Offset(w * 0.44f, headCy + headR * 0.72f), Size(w * 0.12f, h * 0.10f), CornerRadius(3f))
                    drawCircle(Color(0xFFE3A67D), radius = headR * 0.20f, center = Offset(w * 0.5f - headR * 0.96f, headCy + headR * 0.05f))
                    drawCircle(Color(0xFFE3A67D), radius = headR * 0.20f, center = Offset(w * 0.5f + headR * 0.96f, headCy + headR * 0.05f))

                    // Sculpted head with warm skin shading & cheek tint
                    drawOval(
                        brush = Brush.radialGradient(listOf(Color(0xFFFFE1C6), Color(0xFFEAAD84), Color(0xFFC9875E)), center = Offset(w * 0.44f, headCy - headR * 0.20f), radius = headR * 1.18f),
                        topLeft = Offset(w * 0.5f - headR * 0.94f, headCy - headR * 0.98f),
                        size = Size(headR * 1.88f, headR * 1.98f)
                    )
                    drawOval(inkOutline, topLeft = Offset(w * 0.5f - headR * 0.94f, headCy - headR * 0.98f), size = Size(headR * 1.88f, headR * 1.98f), style = Stroke(outlineW))
                    // Pompadour dark hair with sleek wave highlight
                    drawArc(Color(0xFF111827), 174f, 192f, true, Offset(w * 0.5f - headR * 1.06f, headCy - headR * 1.24f), Size(headR * 2.12f, headR * 1.28f))
                    drawArc(Color(0xFF475569).copy(alpha = 0.65f), 205f, 110f, false, Offset(w * 0.5f - headR * 0.80f, headCy - headR * 1.12f), Size(headR * 1.60f, headR * 0.60f), style = Stroke(2.2f, cap = StrokeCap.Round))
                    // Aviator Sunglasses with gold rims & specular lens sheen
                    val glassW = headR * 0.78f
                    val glassH = headR * 0.46f
                    drawRoundRect(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B))), Offset(leftEyeX - headR * 0.42f, eyeY - headR * 0.18f), Size(glassW, glassH), CornerRadius(w * 0.04f))
                    drawRoundRect(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B))), Offset(rightEyeX - headR * 0.36f, eyeY - headR * 0.18f), Size(glassW, glassH), CornerRadius(w * 0.04f))
                    drawRoundRect(DeckColors.GoldAccent, Offset(leftEyeX - headR * 0.42f, eyeY - headR * 0.18f), Size(glassW, glassH), CornerRadius(w * 0.04f), style = Stroke(1.3f))
                    drawRoundRect(DeckColors.GoldAccent, Offset(rightEyeX - headR * 0.36f, eyeY - headR * 0.18f), Size(glassW, glassH), CornerRadius(w * 0.04f), style = Stroke(1.3f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.46f, eyeY - headR * 0.05f), Offset(w * 0.54f, eyeY - headR * 0.05f), strokeWidth = 1.9f)
                    val sheenShift = sway * headR * 0.08f
                    drawLine(Color(0xFF93C5FD).copy(alpha = 0.85f), Offset(leftEyeX - headR * 0.28f + sheenShift, eyeY - headR * 0.08f), Offset(leftEyeX + headR * 0.10f + sheenShift, eyeY + headR * 0.14f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF93C5FD).copy(alpha = 0.85f), Offset(rightEyeX - headR * 0.22f + sheenShift, eyeY - headR * 0.08f), Offset(rightEyeX + headR * 0.16f + sheenShift, eyeY + headR * 0.14f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    // Subtle nose shadow + confident smile
                    drawLine(Color(0xFFC2825A), Offset(w * 0.5f, eyeY + headR * 0.18f), Offset(w * 0.5f - headR * 0.06f, headCy + headR * 0.26f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawHumanMouth(w, headCy, headR, effectiveMood)
                    if (showHeldCards) drawHeldMiniCardFan(w, h, sway * 3.5f)
                }

                CharacterAvatar.RAJA_ROYAL -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.66f
                    val torsoW = if (useSeatedPose) w * 0.82f else w * 0.74f
                    val torsoX = (w - torsoW) * 0.5f
                    // Royal crimson silk sherwani + gold brocade collar + royal gold sash
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFDC2626), Color(0xFF991B1B), Color(0xFF5C0C0C))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.18f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.18f), style = Stroke(outlineW))
                    // Diagonal royal gold & saffron sash
                    pathA.reset()
                    pathA.moveTo(torsoX + torsoW * 0.18f, torsoTop)
                    pathA.lineTo(torsoX + torsoW * 0.34f, torsoTop)
                    pathA.lineTo(torsoX + torsoW * 0.86f, h)
                    pathA.lineTo(torsoX + torsoW * 0.68f, h)
                    pathA.close()
                    drawPath(pathA, Brush.linearGradient(listOf(Color(0xFFFDE047), Color(0xFFD97706))))
                    // Gold Nehru collar & jewel buttons
                    drawRoundRect(DeckColors.GoldAccent, Offset(w * 0.40f, torsoTop - h * 0.015f), Size(w * 0.20f, h * 0.06f), CornerRadius(w * 0.03f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.5f, torsoTop + h * 0.04f), Offset(w * 0.5f, h * 0.96f), strokeWidth = 2.2f)
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.024f, center = Offset(w * 0.5f, torsoTop + h * 0.10f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.024f, center = Offset(w * 0.5f, torsoTop + h * 0.18f))

                    // Neck + warm ears
                    drawRoundRect(Color(0xFFAD6D3C), Offset(w * 0.44f, headCy + headR * 0.72f), Size(w * 0.12f, h * 0.10f), CornerRadius(3f))
                    drawCircle(Color(0xFFD6935E), radius = headR * 0.20f, center = Offset(w * 0.5f - headR * 0.95f, headCy + headR * 0.10f))
                    drawCircle(Color(0xFFD6935E), radius = headR * 0.20f, center = Offset(w * 0.5f + headR * 0.95f, headCy + headR * 0.10f))

                    // Sculpted warm face oval with cheek warmth & jawline shadow
                    val rajaFaceCy = headCy + headR * 0.06f
                    drawOval(
                        brush = Brush.radialGradient(listOf(Color(0xFFF1BA87), Color(0xFFCF8A53), Color(0xFFA76635)), center = Offset(w * 0.44f, rajaFaceCy - headR * 0.20f), radius = headR * 1.15f),
                        topLeft = Offset(w * 0.5f - headR * 0.93f, rajaFaceCy - headR * 0.95f),
                        size = Size(headR * 1.86f, headR * 1.94f)
                    )
                    drawOval(inkOutline, topLeft = Offset(w * 0.5f - headR * 0.93f, rajaFaceCy - headR * 0.95f), size = Size(headR * 1.86f, headR * 1.94f), style = Stroke(outlineW))
                    // Subtle warm cheek blush
                    drawCircle(Color(0xFFEA580C).copy(alpha = 0.18f), radius = headR * 0.24f, center = Offset(leftEyeX - headR * 0.15f, rajaFaceCy + headR * 0.22f))
                    drawCircle(Color(0xFFEA580C).copy(alpha = 0.18f), radius = headR * 0.24f, center = Offset(rightEyeX + headR * 0.15f, rajaFaceCy + headR * 0.22f))

                    // Royal Layered Saffron/Crimson Turban (Pagri) + Plume Kalgi
                    // Feather plume behind jewel
                    pathA.reset()
                    pathA.moveTo(w * 0.50f, headCy - headR * 0.85f)
                    pathA.lineTo(w * 0.42f, headCy - headR * 1.56f)
                    pathA.lineTo(w * 0.56f, headCy - headR * 1.48f)
                    pathA.close()
                    drawPath(pathA, Brush.verticalGradient(listOf(Color(0xFFFFFBEB), Color(0xFFFDE68A))))
                    drawArc(
                        brush = Brush.verticalGradient(listOf(Color(0xFFF59E0B), Color(0xFFB45309))),
                        startAngle = 175f,
                        sweepAngle = 190f,
                        useCenter = true,
                        topLeft = Offset(w * 0.5f - headR * 1.24f, headCy - headR * 1.32f),
                        size = Size(headR * 2.48f, headR * 1.46f)
                    )
                    drawArc(inkOutline, 175f, 190f, false, Offset(w * 0.5f - headR * 1.24f, headCy - headR * 1.32f), Size(headR * 2.48f, headR * 1.46f), style = Stroke(outlineW * 0.85f))
                    // Crossed cloth wrap folds on turban
                    drawLine(Color(0xFF78350F).copy(alpha = 0.65f), Offset(w * 0.5f - headR * 1.04f, headCy - headR * 0.58f), Offset(w * 0.5f + headR * 0.42f, headCy - headR * 1.18f), strokeWidth = 2.0f)
                    drawLine(Color(0xFF78350F).copy(alpha = 0.65f), Offset(w * 0.5f + headR * 1.04f, headCy - headR * 0.58f), Offset(w * 0.5f - headR * 0.42f, headCy - headR * 1.18f), strokeWidth = 2.0f)
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(Color(0xFFB45309), Color(0xFFFACC15), Color(0xFFB45309))),
                        topLeft = Offset(w * 0.5f - headR * 1.10f, headCy - headR * 0.64f),
                        size = Size(headR * 2.20f, headR * 0.28f),
                        cornerRadius = CornerRadius(w * 0.06f)
                    )
                    // Ruby & Gold Kalgi Brooch
                    drawCircle(Color(0xFFDC2626), radius = headR * 0.16f, center = Offset(w * 0.50f, headCy - headR * 0.82f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.19f, center = Offset(w * 0.50f, headCy - headR * 0.82f), style = Stroke(1.8f))

                    // Expressive almond eyes + defined dark eyebrows + sculpted nose
                    drawHumanEyes(headR, eyeY + headR * 0.04f, leftEyeX, rightEyeX, effectiveMood, browColor = Color(0xFF1C1917), isBlinking = blinkNow, gazeX = activeGazeX)
                    drawLine(Color(0xFF9A5B2C), Offset(w * 0.5f, eyeY + headR * 0.12f), Offset(w * 0.5f - headR * 0.05f, rajaFaceCy + headR * 0.22f), strokeWidth = 1.5f, cap = StrokeCap.Round)
                    // Rich curled handlebar moustache + neat royal goatee
                    pathA.reset()
                    pathA.moveTo(w * 0.50f, rajaFaceCy + headR * 0.26f)
                    pathA.quadraticBezierTo(w * 0.5f - headR * 0.36f, rajaFaceCy + headR * 0.22f, w * 0.5f - headR * 0.58f, rajaFaceCy + headR * 0.38f)
                    pathA.quadraticBezierTo(w * 0.5f - headR * 0.24f, rajaFaceCy + headR * 0.44f, w * 0.50f, rajaFaceCy + headR * 0.34f)
                    pathA.quadraticBezierTo(w * 0.5f + headR * 0.24f, rajaFaceCy + headR * 0.44f, w * 0.5f + headR * 0.58f, rajaFaceCy + headR * 0.38f)
                    pathA.quadraticBezierTo(w * 0.5f + headR * 0.36f, rajaFaceCy + headR * 0.22f, w * 0.50f, rajaFaceCy + headR * 0.26f)
                    pathA.close()
                    drawPath(pathA, Color(0xFF1C1917))
                    // Smile below moustache + neat royal chin beard
                    drawArc(Color(0xFF7F1D1D), 12f, 156f, false, Offset(w * 0.5f - headR * 0.22f, rajaFaceCy + headR * 0.42f), Size(headR * 0.44f, headR * 0.20f), style = Stroke(2.0f, cap = StrokeCap.Round))
                    pathB.reset()
                    pathB.moveTo(w * 0.5f - headR * 0.20f, rajaFaceCy + headR * 0.72f)
                    pathB.lineTo(w * 0.5f + headR * 0.20f, rajaFaceCy + headR * 0.72f)
                    pathB.lineTo(w * 0.50f, rajaFaceCy + headR * 0.96f)
                    pathB.close()
                    drawPath(pathB, Color(0xFF1C1917))
                    if (showHeldCards) drawHeldMiniCardFan(w, h, sway * 3.5f)
                }

                CharacterAvatar.ARIA_SHARK -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.66f
                    val torsoW = if (useSeatedPose) w * 0.80f else w * 0.74f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF059669), Color(0xFF065F46), Color(0xFF022C22))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.18f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.18f), style = Stroke(outlineW))
                    // Silk neckline + gold collar & emerald pendant
                    pathA.reset()
                    pathA.moveTo(w * 0.39f, torsoTop); pathA.lineTo(w * 0.61f, torsoTop); pathA.lineTo(w * 0.50f, torsoTop + h * 0.16f); pathA.close()
                    drawPath(pathA, Color(0xFFF3C6A5))
                    drawArc(DeckColors.GoldAccent, 12f, 156f, false, Offset(w * 0.37f, torsoTop - h * 0.02f), Size(w * 0.26f, h * 0.13f), style = Stroke(2.0f, cap = StrokeCap.Round))
                    drawCircle(Color(0xFF34D399), radius = w * 0.026f, center = Offset(w * 0.50f, torsoTop + h * 0.11f))

                    // Flowing dark plum hair halo behind head
                    drawCircle(Color(0xFF1E1B2E), radius = headR * 1.22f, center = Offset(w * 0.5f, headCy - headR * 0.05f))
                    drawOval(
                        brush = Brush.radialGradient(listOf(Color(0xFFFFE2CA), Color(0xFFE2A881), Color(0xFFC2825A)), center = Offset(w * 0.44f, headCy - headR * 0.18f), radius = headR * 1.08f),
                        topLeft = Offset(w * 0.5f - headR * 0.90f, headCy - headR * 0.94f),
                        size = Size(headR * 1.80f, headR * 1.90f)
                    )
                    drawOval(inkOutline, topLeft = Offset(w * 0.5f - headR * 0.90f, headCy - headR * 0.94f), size = Size(headR * 1.80f, headR * 1.90f), style = Stroke(outlineW))
                    // Side-swept bangs & hair sheen
                    drawArc(Color(0xFF1E1B2E), 182f, 176f, true, Offset(w * 0.5f - headR * 1.02f, headCy - headR * 1.04f), Size(headR * 2.04f, headR * 1.06f))
                    drawArc(Color(0xFF6D28D9).copy(alpha = 0.45f), 200f, 100f, false, Offset(w * 0.5f - headR * 0.78f, headCy - headR * 0.94f), Size(headR * 1.56f, headR * 0.50f), style = Stroke(2.0f, cap = StrokeCap.Round))
                    drawCircle(Color(0xFFFB7185).copy(alpha = 0.22f), radius = headR * 0.22f, center = Offset(leftEyeX - headR * 0.14f, headCy + headR * 0.22f))
                    drawCircle(Color(0xFFFB7185).copy(alpha = 0.22f), radius = headR * 0.22f, center = Offset(rightEyeX + headR * 0.14f, headCy + headR * 0.22f))
                    // Gold hoop earrings
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.14f, center = Offset(w * 0.5f - headR * 0.98f, headCy + headR * 0.22f), style = Stroke(2.0f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.14f, center = Offset(w * 0.5f + headR * 0.98f, headCy + headR * 0.22f), style = Stroke(2.0f))
                    drawHumanEyes(headR, eyeY, leftEyeX, rightEyeX, effectiveMood, browColor = Color(0xFF1E1B2E), isBlinking = blinkNow, gazeX = activeGazeX)
                    drawHumanMouth(w, headCy, headR, effectiveMood)
                    if (showHeldCards) drawHeldMiniCardFan(w, h, sway * 3.5f)
                }
            }
        }

        if (avatar == CharacterAvatar.BYTE && !useSeatedPose) {
            val byteRes = when (effectiveMood) {
                ToonMood.HAPPY -> R.drawable.robot_head_happy
                ToonMood.THINK -> R.drawable.robot_head_think
                ToonMood.SHOCK -> R.drawable.robot_head_shock
                ToonMood.IDLE -> R.drawable.robot_head_idle
            }
            Crossfade(
                targetState = byteRes,
                animationSpec = tween(durationMillis = 155),
                label = "byte_expr_xfade",
                modifier = Modifier.fillMaxSize()
            ) { resId ->
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = avatar.displayName,
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                )
            }
        } else if (
            avatar == CharacterAvatar.BYTE ||
            avatar == CharacterAvatar.CARD_KID ||
            avatar == CharacterAvatar.FOUJI ||
            avatar == CharacterAvatar.KANO ||
            avatar == CharacterAvatar.VM ||
            avatar == CharacterAvatar.MUNNABHAI
        ) {
            if (useSeatedPose) {
                CharacterPuppetRig(
                    avatar = avatar,
                    mood = effectiveMood,
                    isTurn = isTurn,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val heroRes = when (avatar) {
                    CharacterAvatar.FOUJI -> R.drawable.fouji_clean
                    CharacterAvatar.KANO -> R.drawable.kano_clean
                    CharacterAvatar.VM -> R.drawable.vm_clean
                    CharacterAvatar.MUNNABHAI -> R.drawable.munnabhai_clean
                    else -> R.drawable.card_kid_clean
                }
                Crossfade(
                    targetState = heroRes,
                    animationSpec = tween(durationMillis = 160),
                    label = "hero_expr_xfade",
                    modifier = Modifier.fillMaxSize()
                ) { resId ->
                    Image(
                        painter = painterResource(id = resId),
                        contentDescription = avatar.displayName,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        }

        // Expressive Hoyle-style animated FX overlay (unclipped) for real active emotions
        if (useSeatedPose && mood != ToonMood.IDLE) {
            val fxSide = if (facingBias < 0f) -1f else 1f
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { clip = false }
                    .zIndex(5f)
            ) {
                val w = this.size.width
                val h = this.size.height
                when (mood) {
                    ToonMood.HAPPY -> {
                        val starSeeds = listOf(
                            Triple(0.18f, 0.24f, 0.00f),
                            Triple(0.84f, 0.22f, 0.28f),
                            Triple(0.30f, 0.08f, 0.54f),
                            Triple(0.72f, 0.10f, 0.78f)
                        )
                        starSeeds.forEach { (sx, sy, offset) ->
                            val t = (fxPhase + offset) % 1f
                            val alpha = sin(t * PI).toFloat().coerceIn(0f, 1f)
                            val r = (w * (0.042f + 0.030f * alpha)).coerceIn(2.6f, 8.5f)
                            val cx = w * sx + sin(t * 2.0 * PI).toFloat() * w * 0.025f
                            val cy = h * sy - t * h * 0.20f
                            val starColor = if (offset < 0.4f) Color(0xFFFFF3B0) else DeckColors.GoldAccent
                            rotate(degrees = t * 90f, pivot = Offset(cx, cy)) {
                                drawFourPointSparkle(Offset(cx, cy), r, starColor.copy(alpha = alpha * 0.96f))
                            }
                        }
                    }
                    ToonMood.THINK -> {
                        val baseX = if (fxSide > 0f) w * 0.78f else w * 0.22f
                        val stepX = fxSide * w * 0.075f
                        for (i in 0..2) {
                            val t = (fxPhase + i * 0.26f) % 1f
                            val pulse = 0.45f + 0.55f * sin(t * PI).toFloat().coerceIn(0f, 1f)
                            val r = (w * (0.026f + i * 0.009f) * (0.85f + 0.22f * pulse)).coerceIn(2.0f, 5.8f)
                            val cx = baseX + stepX * i
                            val cy = h * (0.24f - i * 0.055f) - pulse * h * 0.03f
                            drawCircle(Color(0xFF1A0F05).copy(alpha = 0.78f), radius = r + 1.1f, center = Offset(cx, cy))
                            drawCircle(Color(0xFFFFF8DC).copy(alpha = 0.72f + 0.28f * pulse), radius = r, center = Offset(cx, cy))
                            drawCircle(DeckColors.GoldAccent.copy(alpha = 0.75f), radius = r, center = Offset(cx, cy), style = Stroke(0.9f))
                        }
                    }
                    ToonMood.SHOCK -> {
                        val flare = 0.75f + 0.25f * sin(fxPhase * 4.0 * PI).toFloat()
                        val rays = listOf(-142f, -118f, -90f, -62f, -38f)
                        val origin = Offset(w * 0.5f, h * 0.18f)
                        rays.forEachIndexed { idx, deg ->
                            val rad = deg * (PI / 180.0)
                            val inner = w * (0.30f + (idx % 2) * 0.03f)
                            val outer = inner + w * (0.11f * flare)
                            val p1 = Offset(origin.x + cos(rad).toFloat() * inner, origin.y + sin(rad).toFloat() * inner)
                            val p2 = Offset(origin.x + cos(rad).toFloat() * outer, origin.y + sin(rad).toFloat() * outer)
                            val c = if (idx % 2 == 0) Color(0xFFFB7185) else Color(0xFFFDE047)
                            drawLine(Color(0xFF1C090D).copy(alpha = 0.75f), p1, p2, strokeWidth = 4.2f, cap = StrokeCap.Round)
                            drawLine(c.copy(alpha = 0.95f), p1, p2, strokeWidth = 2.4f, cap = StrokeCap.Round)
                        }
                        // Cute bobbing comic sweat drop near temple
                        val dropBob = abs(sin(fxPhase * 2.0 * PI).toFloat()) * h * 0.055f
                        val dx = if (fxSide > 0f) w * 0.78f else w * 0.22f
                        val dy = h * 0.26f + dropBob
                        val dr = (w * 0.042f).coerceIn(2.8f, 6.2f)
                        drawCircle(Color(0xFF0C4A6E), radius = dr + 1.0f, center = Offset(dx, dy))
                        drawCircle(Color(0xFF7DD3FC), radius = dr, center = Offset(dx, dy))
                        drawCircle(Color.White.copy(alpha = 0.85f), radius = dr * 0.36f, center = Offset(dx - dr * 0.28f, dy - dr * 0.28f))
                    }
                    ToonMood.IDLE -> Unit
                }
            }
        }
    }
}

private fun DrawScope.drawFourPointSparkle(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.30f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawHeldMiniCardFan(w: Float, h: Float, rustleDeg: Float = 0f) {
    val cardW = w * 0.15f
    val cardH = h * 0.22f
    val cy = h * 0.85f
    val spots = listOf(
        Pair(-18f - rustleDeg * 0.6f, w * 0.40f),
        Pair(rustleDeg * 0.25f, w * 0.50f),
        Pair(18f + rustleDeg * 0.6f, w * 0.60f)
    )
    spots.forEach { (deg, cx) ->
        rotate(degrees = deg, pivot = Offset(cx, cy)) {
            val left = cx - cardW * 0.5f
            val top = cy - cardH * 0.5f
            // Crisp ivory-white outer border + comic ink outline
            drawRoundRect(
                color = Color(0xFFF7F2E6),
                topLeft = Offset(left, top),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3.5f, 3.5f)
            )
            // Face-down deep emerald-green card back panel
            val inset = (cardW * 0.13f).coerceAtLeast(1.6f)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF1B643B), Color(0xFF0E3E23))),
                topLeft = Offset(left + inset, top + inset),
                size = Size(cardW - inset * 2f, cardH - inset * 2f),
                cornerRadius = CornerRadius(2.0f, 2.0f)
            )
            // Fine gold inner frame + subtle center diamond emblem
            val goldInset = inset + (cardW * 0.07f).coerceAtLeast(0.9f)
            drawRoundRect(
                color = DeckColors.GoldAccent.copy(alpha = 0.88f),
                topLeft = Offset(left + goldInset, top + goldInset),
                size = Size((cardW - goldInset * 2f).coerceAtLeast(2f), (cardH - goldInset * 2f).coerceAtLeast(2f)),
                cornerRadius = CornerRadius(1.2f, 1.2f),
                style = Stroke(0.9f)
            )
            drawCircle(
                color = DeckColors.GoldAccent.copy(alpha = 0.85f),
                radius = (cardW * 0.13f).coerceAtLeast(1.1f),
                center = Offset(cx, cy)
            )
            drawRoundRect(
                color = Color(0xFF121014),
                topLeft = Offset(left, top),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3.5f, 3.5f),
                style = Stroke(1.3f)
            )
        }
    }
}

private fun DrawScope.drawHumanEyes(
    headR: Float,
    eyeY: Float,
    leftEyeX: Float,
    rightEyeX: Float,
    mood: ToonMood,
    browColor: Color = Color(0xFF1C1917),
    isBlinking: Boolean = false,
    gazeX: Float = 0f
) {
    val ink = Color(0xFF0F172A)
    // Defined expressive eyebrows so human faces feel warm & natural, never blank
    val browLift = when (mood) {
        ToonMood.SHOCK -> -headR * 0.10f
        ToonMood.THINK -> -headR * 0.04f
        else -> 0f
    }
    drawLine(browColor, Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.28f + browLift), Offset(leftEyeX + headR * 0.20f, eyeY - headR * 0.31f + browLift), strokeWidth = 2.0f, cap = StrokeCap.Round)
    drawLine(browColor, Offset(rightEyeX - headR * 0.20f, eyeY - headR * 0.31f + browLift), Offset(rightEyeX + headR * 0.22f, eyeY - headR * 0.28f + browLift), strokeWidth = 2.0f, cap = StrokeCap.Round)

    when {
        mood == ToonMood.HAPPY -> {
            drawArc(ink, 180f, 180f, false, Offset(leftEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.4f, cap = StrokeCap.Round))
            drawArc(ink, 180f, 180f, false, Offset(rightEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.4f, cap = StrokeCap.Round))
        }
        mood == ToonMood.SHOCK -> {
            drawOval(Color.White, topLeft = Offset(leftEyeX - headR * 0.24f, eyeY - headR * 0.20f), size = Size(headR * 0.48f, headR * 0.40f))
            drawOval(Color.White, topLeft = Offset(rightEyeX - headR * 0.24f, eyeY - headR * 0.20f), size = Size(headR * 0.48f, headR * 0.40f))
            drawCircle(ink, radius = headR * 0.11f, center = Offset(leftEyeX, eyeY))
            drawCircle(ink, radius = headR * 0.11f, center = Offset(rightEyeX, eyeY))
        }
        isBlinking -> {
            drawLine(ink, Offset(leftEyeX - headR * 0.20f, eyeY), Offset(leftEyeX + headR * 0.20f, eyeY), strokeWidth = 2.1f, cap = StrokeCap.Round)
            drawLine(ink, Offset(rightEyeX - headR * 0.20f, eyeY), Offset(rightEyeX + headR * 0.20f, eyeY), strokeWidth = 2.1f, cap = StrokeCap.Round)
        }
        else -> {
            val dx = (if (mood == ToonMood.THINK) 1.4f else 0f) + gazeX * 0.75f
            val dy = if (mood == ToonMood.THINK) -1.2f else 0f
            // Almond-shaped sclera + shaded iris + upper eyelid crease
            drawOval(Color(0xFFFFFBF7), topLeft = Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.14f), size = Size(headR * 0.44f, headR * 0.28f))
            drawOval(Color(0xFFFFFBF7), topLeft = Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.14f), size = Size(headR * 0.44f, headR * 0.28f))
            drawCircle(Color(0xFF292524), radius = headR * 0.13f, center = Offset(leftEyeX + dx, eyeY + dy))
            drawCircle(Color(0xFF292524), radius = headR * 0.13f, center = Offset(rightEyeX + dx, eyeY + dy))
            drawArc(ink, 195f, 150f, false, Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.14f), Size(headR * 0.44f, headR * 0.26f), style = Stroke(1.8f, cap = StrokeCap.Round))
            drawArc(ink, 195f, 150f, false, Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.14f), Size(headR * 0.44f, headR * 0.26f), style = Stroke(1.8f, cap = StrokeCap.Round))
            drawCircle(Color.White, radius = headR * 0.045f, center = Offset(leftEyeX - 1.2f + dx * 0.25f, eyeY - 1.2f))
            drawCircle(Color.White, radius = headR * 0.045f, center = Offset(rightEyeX - 1.2f + dx * 0.25f, eyeY - 1.2f))
        }
    }
}

private fun DrawScope.drawHumanMouth(
    w: Float,
    headCy: Float,
    headR: Float,
    mood: ToonMood
) {
    when (mood) {
        ToonMood.HAPPY -> drawArc(Color(0xFF7F1D1D), 0f, 180f, true, Offset(w * 0.5f - headR * 0.36f, headCy + headR * 0.25f), Size(headR * 0.72f, headR * 0.42f))
        ToonMood.SHOCK -> drawCircle(Color(0xFF7F1D1D), radius = headR * 0.20f, center = Offset(w * 0.5f, headCy + headR * 0.50f))
        ToonMood.THINK -> drawLine(Color(0xFF0F172A), Offset(w * 0.5f - headR * 0.26f, headCy + headR * 0.45f), Offset(w * 0.5f + headR * 0.26f, headCy + headR * 0.38f), strokeWidth = 2.4f, cap = StrokeCap.Round)
        ToonMood.IDLE -> drawArc(Color(0xFF0F172A), 15f, 150f, false, Offset(w * 0.5f - headR * 0.28f, headCy + headR * 0.26f), Size(headR * 0.56f, headR * 0.28f), style = Stroke(2.2f, cap = StrokeCap.Round))
    }
}

@Composable
fun MiniCardBackFan(
    cardCount: Int,
    modifier: Modifier = Modifier,
    showCount: Boolean = true,
    highlight: Boolean = false
) {
    if (cardCount <= 0) return
    val stackCount = cardCount.coerceIn(1, 5)
    val singleW = if (showCount) 17.dp else 12.dp
    val singleH = if (showCount) 22.dp else 17.dp
    val stepX = if (showCount) 4.6f else 3.8f
    val fanW = ((stackCount - 1) * stepX + (if (showCount) 19f else 14f)).dp
    val fanH = if (showCount) 27.dp else 21.dp
    val frontIndex = stackCount - 1

    val popScale = remember { Animatable(1f) }
    val popLift = remember { Animatable(0f) }
    var lastCount by remember { mutableIntStateOf(cardCount) }
    LaunchedEffect(cardCount) {
        val delta = cardCount - lastCount
        lastCount = cardCount
        if (delta == 0) return@LaunchedEffect
        if (delta > 0) {
            launch { popLift.animateTo(-4f, tween(80)); popLift.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
            popScale.animateTo(1.26f, tween(80))
            popScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
        } else {
            popScale.animateTo(0.86f, tween(70))
            popScale.animateTo(1.14f, tween(85))
            popScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
        }
    }

    val rustle = if (highlight) {
        val infinite = rememberInfiniteTransition(label = "fan_rustle")
        val r by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(720, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "fan_r"
        )
        r
    } else {
        0f
    }

    Box(
        modifier = modifier
            .size(width = fanW, height = fanH)
            .graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1.0f)
                scaleX = popScale.value
                scaleY = popScale.value
                translationY = popLift.value
                rotationZ = rustle * 2.8f
            },
        contentAlignment = Alignment.BottomStart
    ) {
        for (i in 0 until stackCount) {
            val baseAngle = when (stackCount) {
                1 -> 0f
                2 -> if (i == 0) -12f else 8f
                3 -> when (i) {
                    0 -> -18f
                    1 -> -3f
                    else -> 11f
                }
                4 -> when (i) {
                    0 -> -22f
                    1 -> -10f
                    2 -> 2f
                    else -> 14f
                }
                else -> when (i) {
                    0 -> -26f
                    1 -> -15f
                    2 -> -4f
                    3 -> 7f
                    else -> 18f
                }
            }
            val arcLift = when (stackCount) {
                1 -> 0f
                2 -> if (i == 0) -1f else 0f
                else -> {
                    val mid = (stackCount - 1) / 2f
                    val dist = abs(i - mid)
                    dist * 0.6f - 1.2f
                }
            }
            val angle = baseAngle + rustle * (i - (stackCount - 1) / 2f) * 2.0f
            val isFront = i == frontIndex
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = (i * stepX).dp, y = if (isFront) 0.dp else arcLift.dp)
                    .rotate(angle)
                    .size(width = singleW, height = singleH)
                    .shadow(if (isFront) 2.5.dp else 1.dp, RoundedCornerShape(3.2.dp))
                    .background(Color(0xFFF6F0E3), RoundedCornerShape(3.2.dp))
                    .padding(1.dp)
                    .background(
                        if (isFront && highlight) Color(0xFF0E5E3A)
                        else if (isFront) Color(0xFF0B462B)
                        else Color(0xFF07311E),
                        RoundedCornerShape(2.3.dp)
                    )
                    .border(
                        width = if (isFront && highlight) 1.dp else 0.75.dp,
                        color = if (isFront && highlight) Color(0xFFFFF1A8) else DeckColors.GoldAccent.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(2.3.dp)
                    )
            ) {
                if (isFront && showCount) {
                    Text(
                        text = cardCount.toString(),
                        color = Color(0xFFFFF8DC),
                        fontSize = if (cardCount >= 10) 8.8.sp else 9.6.sp,
                        lineHeight = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun SeatActionSpeechPill(
    text: String,
    isTurn: Boolean,
    maxWidth: Dp,
    modifier: Modifier = Modifier
) {
    val lower = text.lowercase()
    val (bgColor, borderColor, inkColor) = when {
        "took" in lower || "drew" in lower || "draw" in lower || "pick" in lower || "go fish" in lower ->
            Triple(Color(0xFF0B3D2E), DeckColors.EmeraldHighlight, Color(0xFFECFDF5))
        "drop" in lower || "discard" in lower || "fold" in lower || "thulla" in lower || "bust" in lower || "bluff!" in lower || "caught" in lower ->
            Triple(Color(0xFF4C111E), Color(0xFFFB7185), Color(0xFFFFF1F2))
        "won" in lower || "win" in lower || "declare" in lower || "cut" in lower || "trump" in lower || "uno" in lower ->
            Triple(Color(0xFF422C08), DeckColors.GoldAccent, Color(0xFFFFFBEB))
        "play" in lower || "pass" in lower || "check" in lower || "chaal" in lower || "raise" in lower || "blind" in lower || "bid" in lower || "call" in lower ->
            Triple(Color(0xFF15283C), Color(0xFF7DD3FC), Color(0xFFF0F9FF))
        else ->
            Triple(
                Color(0xFF20130C).copy(alpha = 0.96f),
                if (isTurn) DeckColors.GoldAccent else Color(0xFFB58A4A),
                Color(0xFFFFF7E2)
            )
    }
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bgColor.copy(alpha = 0.97f),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 4.dp,
        modifier = modifier.widthIn(max = maxWidth)
    ) {
        Text(
            text = suitRichText(text, darkBg = true),
            color = inkColor,
            fontSize = 8.0.sp,
            lineHeight = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
        )
    }
}

private val TAP_EMOTE_CYCLE = listOf(ToonMood.HAPPY, ToonMood.THINK, ToonMood.SHOCK)

private fun inferMoodFromSpeech(speech: String): ToonMood? {
    val lower = speech.lowercase()
    return when {
        "playing" in lower || "thinking" in lower -> null
        "thulla" in lower || "bust" in lower || "pack" in lower || "fold" in lower ||
            "caught" in lower || "bluff!" in lower || "took pile" in lower ||
            "picked up" in lower || "miss" in lower || "alert" in lower ||
            "penalty" in lower || "draw 2" in lower || "draw 4" in lower ||
            "+2" in lower || "+4" in lower -> ToonMood.SHOCK
        "won" in lower || "win" in lower || "declare" in lower || "cut!" in lower ||
            "bombed" in lower || "captured" in lower || "truth" in lower || "uno" in lower ||
            "slapped" in lower || "book" in lower || "sweep" in lower || "blackjack" in lower ||
            "natural" in lower || "marriage" in lower || "optimal" in lower || "safe" in lower -> ToonMood.HAPPY
        else -> null
    }
}

@Composable
fun PlayerTableSeat(
    avatar: CharacterAvatar,
    playerName: String,
    mood: ToonMood,
    isTurn: Boolean,
    speech: String?,
    avatarSize: Dp = 84.dp,
    onTapCharacter: () -> Unit = {},
    modifier: Modifier = Modifier,
    subTag: String? = null,
    teamBadge: String? = null,
    teamIsAlly: Boolean? = null,
    cardCount: Int? = null
) {
    val isCompactPhoneLandscape = LocalConfiguration.current.screenHeightDp < 480
    val bustSize = if (isCompactPhoneLandscape) 82.dp else avatarSize.coerceAtLeast(106.dp)
    val cleanName = playerName.trim().ifBlank { "Player" }

    var localTapMood by remember(avatar) { mutableStateOf<ToonMood?>(null) }
    var localTapLine by remember(avatar) { mutableStateOf<String?>(null) }
    var tapCycle by remember(avatar) { mutableIntStateOf(0) }
    var tapNonce by remember(avatar) { mutableIntStateOf(0) }

    LaunchedEffect(tapNonce) {
        if (tapNonce == 0) return@LaunchedEffect
        delay(1750L)
        localTapMood = null
        localTapLine = null
    }

    val callerSpeech = speech?.takeIf {
        it.isNotBlank() && !it.equals(avatar.idleLine, ignoreCase = true)
    }
    var visibleCallerSpeech by remember(avatar) { mutableStateOf<String?>(null) }
    var speechNonce by remember(avatar) { mutableIntStateOf(0) }
    LaunchedEffect(callerSpeech) {
        visibleCallerSpeech = callerSpeech
        if (callerSpeech != null) {
            speechNonce++
            delay(2200L)
            visibleCallerSpeech = null
        }
    }
    val effectiveMood = localTapMood ?: mood
    val displaySpeech = localTapLine ?: visibleCallerSpeech
    val plateTag = subTag?.takeIf { it.isNotBlank() } ?: if (isTurn) "TURN" else null
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .widthIn(
                min = bustSize + 8.dp,
                max = if (isCompactPhoneLandscape) 104.dp else (bustSize + 30.dp).coerceAtLeast(136.dp)
            )
            .graphicsLayer { clip = false }
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                val nextMood = TAP_EMOTE_CYCLE[tapCycle % TAP_EMOTE_CYCLE.size]
                tapCycle++
                localTapMood = nextMood
                localTapLine = nextMood.lineFor(avatar)
                tapNonce++
                onTapCharacter()
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { clip = false }
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .size(width = bustSize + 14.dp, height = bustSize)
                    .graphicsLayer { clip = false }
            ) {
                ParlorChairBack(
                    isTurn = isTurn,
                    accentColor = Color(avatar.accentHex),
                    mood = effectiveMood,
                    teamIsAlly = teamIsAlly,
                    modifier = Modifier.fillMaxSize()
                )
                ToonCharacterHead(
                    avatar = avatar,
                    mood = effectiveMood,
                    isTurn = isTurn,
                    accentColor = Color(avatar.accentHex),
                    size = bustSize,
                    useSeatedPose = true,
                    facingBias = 0.45f,
                    emoteNonce = tapNonce + speechNonce,
                    cardCount = cardCount,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
                if (!teamBadge.isNullOrBlank() && teamIsAlly != null) {
                    TeamRoleMicroPill(
                        label = teamBadge,
                        isAlly = teamIsAlly,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(y = 2.dp)
                            .zIndex(4f)
                    )
                }
            }

            HoyleNameplatePlaque(
                text = cleanName,
                isTurn = isTurn,
                compact = isCompactPhoneLandscape,
                subTag = plateTag,
                teamIsAlly = teamIsAlly,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnimatedVisibility(
            visible = !displaySpeech.isNullOrBlank(),
            enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.86f, animationSpec = tween(150)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.90f, animationSpec = tween(120)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = if (isCompactPhoneLandscape) (-11).dp else (-15).dp)
                .zIndex(6f)
        ) {
            SeatActionSpeechPill(
                text = displaySpeech.orEmpty(),
                isTurn = isTurn,
                maxWidth = 118.dp
            )
        }
    }
}

@Composable
fun RivalSeatPod(
    avatar: CharacterAvatar,
    displayName: String,
    statLabel: String,
    cardCount: Int,
    mood: ToonMood,
    isTurn: Boolean,
    speech: String?,
    avatarSize: Dp = 80.dp,
    compactHorizontal: Boolean = false,
    speechAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    modifier: Modifier = Modifier,
    allowTapEmote: Boolean = false,
    teamBadge: String? = null,
    teamIsAlly: Boolean? = null
) {
    val isCompactPhoneLandscape = LocalConfiguration.current.screenHeightDp < 480
    val isSideSeat = speechAlignment == Alignment.Start || speechAlignment == Alignment.End
    val bustSize = if (isCompactPhoneLandscape) {
        when {
            isSideSeat -> 90.dp
            compactHorizontal -> 66.dp
            else -> 76.dp
        }
    } else {
        when {
            isSideSeat -> avatarSize.coerceAtLeast(108.dp)
            compactHorizontal -> avatarSize.coerceAtLeast(86.dp)
            else -> avatarSize.coerceAtLeast(110.dp)
        }
    }
    val cleanName = displayName.substringBefore(" · ").trim().ifBlank { avatar.displayName }
    val secondaryTag = remember(statLabel, cardCount) {
        extractSecondaryStatTag(statLabel, cardCount)
    }

    var autoMood by remember(avatar) { mutableStateOf<ToonMood?>(null) }
    var tapMood by remember(avatar) { mutableStateOf<ToonMood?>(null) }
    var tapSpeech by remember(avatar) { mutableStateOf<String?>(null) }
    var tapCycle by remember(avatar) { mutableIntStateOf(0) }
    var emoteNonce by remember(avatar) { mutableIntStateOf(0) }
    var prevCardCount by remember(avatar) { mutableIntStateOf(cardCount) }

    LaunchedEffect(speech) {
        val raw = speech?.trim().orEmpty()
        if (raw.isEmpty() || raw.equals(avatar.idleLine, ignoreCase = true) || raw.equals("Playing...", ignoreCase = true)) {
            return@LaunchedEffect
        }
        emoteNonce++
        val inferred = inferMoodFromSpeech(raw)
        if (inferred != null) {
            autoMood = inferred
            delay(1750L)
            autoMood = null
        }
    }

    LaunchedEffect(cardCount) {
        val prev = prevCardCount
        val delta = cardCount - prev
        prevCardCount = cardCount
        if (prev > 0 && delta in 2..18) {
            autoMood = ToonMood.SHOCK
            emoteNonce++
            delay(1600L)
            autoMood = null
        } else if (prev > 0 && cardCount == 0 && mood != ToonMood.SHOCK) {
            autoMood = ToonMood.HAPPY
            emoteNonce++
            delay(1800L)
            autoMood = null
        }
    }

    LaunchedEffect(tapMood, tapSpeech) {
        if (tapMood == null && tapSpeech == null) return@LaunchedEffect
        delay(1700L)
        tapMood = null
        tapSpeech = null
    }

    val effectiveMood = tapMood
        ?: if (mood != ToonMood.IDLE) mood else autoMood
        ?: if (isTurn) ToonMood.THINK else ToonMood.IDLE
    val callerSpeech = speech?.takeIf {
        it.isNotBlank() && !it.equals(avatar.idleLine, ignoreCase = true)
    }
    val displaySpeech = tapSpeech ?: callerSpeech
    val facingBias = when (speechAlignment) {
        Alignment.Start -> 1f
        Alignment.End -> -1f
        else -> 0f
    }
    val bubbleAlign = when (speechAlignment) {
        Alignment.Start -> Alignment.TopStart
        Alignment.End -> Alignment.TopEnd
        else -> Alignment.TopCenter
    }
    // Place fanned card count on the outer hand corner facing the table — never covering the face
    val fanAlign = if (speechAlignment == Alignment.End) Alignment.BottomStart else Alignment.BottomEnd
    val fanOffsetX = if (speechAlignment == Alignment.End) (-2).dp else 2.dp

    val tapModifier = if (allowTapEmote) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) {
            val nextMood = TAP_EMOTE_CYCLE[tapCycle % TAP_EMOTE_CYCLE.size]
            tapCycle++
            tapMood = nextMood
            tapSpeech = nextMood.lineFor(avatar)
            emoteNonce++
        }
    } else {
        Modifier
    }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .widthIn(
                min = bustSize + 10.dp,
                max = if (isCompactPhoneLandscape) {
                    bustSize + if (isSideSeat) 24.dp else 30.dp
                } else {
                    (bustSize + 38.dp).coerceAtLeast(118.dp)
                }
            )
            .graphicsLayer { clip = false }
            .then(tapModifier)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { clip = false }
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .size(width = bustSize + 18.dp, height = bustSize)
                    .graphicsLayer { clip = false }
            ) {
                ParlorChairBack(
                    isTurn = isTurn,
                    accentColor = Color(avatar.accentHex),
                    mood = effectiveMood,
                    teamIsAlly = teamIsAlly,
                    modifier = Modifier
                        .size(width = bustSize + 12.dp, height = bustSize)
                        .align(Alignment.BottomCenter)
                )
                ToonCharacterHead(
                    avatar = avatar,
                    mood = effectiveMood,
                    isTurn = isTurn,
                    accentColor = if (isTurn) DeckColors.GoldAccent else Color(avatar.accentHex),
                    size = bustSize,
                    useSeatedPose = true,
                    facingBias = facingBias,
                    emoteNonce = emoteNonce,
                    cardCount = cardCount,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                // Card count stamped directly inside the mini fanned cards held at the character's hand edge
                if (cardCount > 0) {
                    MiniCardBackFan(
                        cardCount = cardCount,
                        showCount = true,
                        highlight = isTurn,
                        modifier = Modifier
                            .align(fanAlign)
                            .offset(x = fanOffsetX, y = 2.dp)
                            .zIndex(3f)
                    )
                }

                if (!teamBadge.isNullOrBlank() && teamIsAlly != null) {
                    val badgeAlign = when {
                        cardCount <= 0 -> Alignment.BottomCenter
                        speechAlignment == Alignment.End -> Alignment.BottomEnd
                        else -> Alignment.BottomStart
                    }
                    val badgeOffsetX = when {
                        cardCount <= 0 -> 0.dp
                        speechAlignment == Alignment.End -> 2.dp
                        else -> (-2).dp
                    }
                    TeamRoleMicroPill(
                        label = teamBadge,
                        isAlly = teamIsAlly,
                        modifier = Modifier
                            .align(badgeAlign)
                            .offset(x = badgeOffsetX, y = 2.dp)
                            .zIndex(4f)
                    )
                }
            }

            HoyleNameplatePlaque(
                text = cleanName,
                isTurn = isTurn,
                compact = compactHorizontal || isCompactPhoneLandscape,
                subTag = secondaryTag.ifEmpty { null },
                teamIsAlly = teamIsAlly,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnimatedVisibility(
            visible = !displaySpeech.isNullOrBlank(),
            enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.86f, animationSpec = tween(150)),
            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.90f, animationSpec = tween(120)),
            modifier = Modifier
                .align(bubbleAlign)
                .offset(
                    y = when {
                        isCompactPhoneLandscape && !isSideSeat -> 2.dp
                        isCompactPhoneLandscape -> (-6).dp
                        else -> (-12).dp
                    }
                )
                .zIndex(6f)
        ) {
            SeatActionSpeechPill(
                text = displaySpeech.orEmpty(),
                isTurn = isTurn,
                maxWidth = 114.dp
            )
        }
    }
}

@Composable
fun InteractiveToonStageBadge(
    avatar: CharacterAvatar,
    mood: ToonMood,
    speech: String?,
    size: Dp = 74.dp,
    onTapCharacter: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = Modifier
            .widthIn(min = size + 16.dp, max = size + 36.dp)
            .clickable(onClick = onTapCharacter)
    ) {
        if (!speech.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = DeckColors.IvoryCard,
                border = BorderStroke(1.2.dp, DeckColors.GoldAccent),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .widthIn(max = 152.dp)
            ) {
                Text(
                    text = speech,
                    color = DeckColors.InkDark,
                    fontSize = 9.sp,
                    lineHeight = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .size(width = size + 12.dp, height = size)
                .graphicsLayer { clip = false }
        ) {
            ParlorChairBack(
                isTurn = mood == ToonMood.HAPPY || mood == ToonMood.THINK,
                accentColor = Color(avatar.accentHex),
                mood = mood,
                modifier = Modifier.fillMaxSize()
            )
            ToonCharacterHead(
                avatar = avatar,
                mood = mood,
                isTurn = mood == ToonMood.HAPPY || mood == ToonMood.THINK,
                accentColor = Color(avatar.accentHex),
                size = size,
                useSeatedPose = true,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        HoyleNameplatePlaque(
            text = avatar.displayName,
            isTurn = true,
            compact = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Option 1 layered cutout puppet rig for VM:
 * - Bottom-anchored chest breathing torso
 * - Neck-pivoted head with natural randomized eyelid blinking (incl. occasional double-blink)
 *   and subtle diagonal sheen across both rimless glass lenses
 * - Elbow-pivoted forearm, silver kara, red braided bracelet, and fanned cards with phase lag
 */
private data class RigSpec(
    val bodyRes: Int,
    val headRes: Int,
    val blinkRes: Int,
    val neckPivotX: Float,
    val neckPivotY: Float,
    val idleRotMin: Float,
    val idleRotMax: Float,
    val turnRotMin: Float,
    val turnRotMax: Float,
    val hasGlassesGlint: Boolean = false,
    val hasVisorGlint: Boolean = false
)

private fun rigSpecFor(avatar: CharacterAvatar): RigSpec = when (avatar) {
    CharacterAvatar.FOUJI -> RigSpec(
        bodyRes = R.drawable.fouji_rig_body,
        headRes = R.drawable.fouji_rig_head,
        blinkRes = R.drawable.fouji_rig_blink,
        neckPivotX = 0.500f,
        neckPivotY = 0.438f,
        idleRotMin = -1.7f,
        idleRotMax = 1.7f,
        turnRotMin = -2.6f,
        turnRotMax = 2.4f
    )
    CharacterAvatar.KANO -> RigSpec(
        bodyRes = R.drawable.kano_rig_body,
        headRes = R.drawable.kano_rig_head,
        blinkRes = R.drawable.kano_rig_blink,
        neckPivotX = 0.543f,
        neckPivotY = 0.469f,
        idleRotMin = -2.0f,
        idleRotMax = 2.1f,
        turnRotMin = -2.9f,
        turnRotMax = 2.8f
    )
    CharacterAvatar.BYTE -> RigSpec(
        bodyRes = R.drawable.robot_rig_body,
        headRes = R.drawable.robot_rig_head,
        blinkRes = R.drawable.robot_rig_blink,
        neckPivotX = 0.500f,
        neckPivotY = 0.387f,
        idleRotMin = -1.5f,
        idleRotMax = 1.5f,
        turnRotMin = -2.3f,
        turnRotMax = 2.3f,
        hasVisorGlint = true
    )
    CharacterAvatar.VM -> RigSpec(
        bodyRes = R.drawable.vm_rig_body,
        headRes = R.drawable.vm_rig_head,
        blinkRes = R.drawable.vm_rig_blink,
        neckPivotX = 0.500f,
        neckPivotY = 0.492f,
        idleRotMin = -2.0f,
        idleRotMax = 2.2f,
        turnRotMin = -2.8f,
        turnRotMax = 1.9f,
        hasGlassesGlint = true
    )
    CharacterAvatar.MUNNABHAI -> RigSpec(
        bodyRes = R.drawable.munnabhai_rig_body,
        headRes = R.drawable.munnabhai_rig_head,
        blinkRes = R.drawable.munnabhai_rig_blink,
        neckPivotX = 0.480f,
        neckPivotY = 0.602f,
        idleRotMin = -1.7f,
        idleRotMax = 1.8f,
        turnRotMin = -2.5f,
        turnRotMax = 2.5f
    )
    else -> RigSpec(
        bodyRes = R.drawable.card_kid_rig_body,
        headRes = R.drawable.card_kid_rig_head,
        blinkRes = R.drawable.card_kid_rig_blink,
        neckPivotX = 0.500f,
        neckPivotY = 0.488f,
        idleRotMin = -1.9f,
        idleRotMax = 2.0f,
        turnRotMin = -2.8f,
        turnRotMax = 2.6f
    )
}

@Composable
private fun CharacterPuppetRig(
    avatar: CharacterAvatar,
    mood: ToonMood,
    isTurn: Boolean,
    modifier: Modifier = Modifier
) {
    val spec = remember(avatar) { rigSpecFor(avatar) }
    val seedOffset = remember(avatar) { (avatar.ordinal % 5) * 370 }
    var blinking by remember(avatar) { mutableStateOf(false) }

    LaunchedEffect(avatar) {
        // Stagger initial blink per character so seats never blink in unison
        delay(600L + (avatar.ordinal % 5) * 480L)
        while (true) {
            delay(2300L + Random.nextLong(2700L))
            blinking = true
            delay(125L)
            blinking = false
            if (Random.nextFloat() < 0.25f) {
                delay(130L)
                blinking = true
                delay(115L)
                blinking = false
            }
        }
    }

    val blinkAlpha by animateFloatAsState(
        targetValue = if (blinking && mood != ToonMood.SHOCK) 1f else 0f,
        animationSpec = tween(durationMillis = 65),
        label = "rig_blink_${avatar.name}"
    )

    val rigTransition = rememberInfiniteTransition(label = "rig_${avatar.name}")

    val bodyScaleY by rigTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = when (mood) {
            ToonMood.HAPPY -> 1.032f
            ToonMood.SHOCK -> 1.028f
            else -> 1.022f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    ToonMood.HAPPY -> 1250
                    ToonMood.SHOCK -> 900
                    else -> 2950 + seedOffset
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rig_body_y"
    )
    val bodyScaleX by rigTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.996f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2950 + seedOffset, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rig_body_x"
    )

    val headRot by rigTransition.animateFloat(
        initialValue = when (mood) {
            ToonMood.HAPPY -> spec.turnRotMin * 1.15f
            ToonMood.SHOCK -> -1.4f
            ToonMood.THINK -> spec.turnRotMin
            ToonMood.IDLE -> if (isTurn) spec.turnRotMin else spec.idleRotMin
        },
        targetValue = when (mood) {
            ToonMood.HAPPY -> spec.turnRotMax * 1.15f
            ToonMood.SHOCK -> 1.4f
            ToonMood.THINK -> spec.turnRotMax
            ToonMood.IDLE -> if (isTurn) spec.turnRotMax else spec.idleRotMax
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    ToonMood.HAPPY -> 1100
                    ToonMood.SHOCK -> 550
                    ToonMood.THINK -> 2150
                    ToonMood.IDLE -> if (isTurn) 2350 else 3900 + seedOffset
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rig_head_rot"
    )
    val headY by rigTransition.animateFloat(
        initialValue = 0f,
        targetValue = when (mood) {
            ToonMood.HAPPY -> -5.2f
            ToonMood.SHOCK -> -3.6f
            ToonMood.THINK -> -3.4f
            ToonMood.IDLE -> if (isTurn) -3.8f else -2.6f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    ToonMood.HAPPY -> 900
                    ToonMood.SHOCK -> 620
                    else -> if (isTurn) 2350 else 3900 + seedOffset
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rig_head_y"
    )

    val glintCycle by rigTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rig_glint"
    )

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
    ) {
        // Layer 1: Clean card-free torso, shoulders & neck cap (bottom-anchored breathing)
        Image(
            painter = painterResource(id = spec.bodyRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.50f, 1.00f)
                    scaleX = bodyScaleX
                    scaleY = bodyScaleY
                }
        )

        // Layer 2: Independent neck-pivoted head + staggered eyelid/visor blink + optional lens/visor glint
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(spec.neckPivotX, spec.neckPivotY)
                    rotationZ = headRot
                    translationY = headY
                }
        ) {
            Image(
                painter = painterResource(id = spec.headRes),
                contentDescription = avatar.displayName,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                modifier = Modifier.fillMaxSize()
            )
            Image(
                painter = painterResource(id = spec.blinkRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = blinkAlpha }
            )
            if (spec.hasGlassesGlint || spec.hasVisorGlint) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sweepWindow = 0.21f
                    if (glintCycle <= sweepWindow) {
                        val rawT = (glintCycle / sweepWindow).coerceIn(0f, 1f)
                        val easedT = rawT * rawT * (3f - 2f * rawT)
                        val drawSize = minOf(size.width, size.height)
                        val offsetX = (size.width - drawSize) * 0.5f
                        val offsetY = size.height - drawSize
                        if (spec.hasGlassesGlint) {
                            val alphaPeak = sin(rawT * PI).toFloat().coerceIn(0f, 1f) * 0.56f
                            val lenses = listOf(Pair(0.359f, 0.0f), Pair(0.516f, 0.08f))
                            lenses.forEach { (leftFrac, delayOffset) ->
                                val localT = ((easedT - delayOffset) / (1f - delayOffset)).coerceIn(0f, 1f)
                                if (localT > 0f && localT < 1f) {
                                    val lx = offsetX + drawSize * leftFrac
                                    val ly = offsetY + drawSize * 0.238f
                                    val lw = drawSize * 0.125f
                                    val lh = drawSize * 0.078f
                                    val bandW = lw * 0.62f
                                    val sweepX = lx - bandW + localT * (lw + bandW * 2.1f)
                                    clipRect(left = lx, top = ly, right = lx + lw, bottom = ly + lh) {
                                        rotate(
                                            degrees = 24f,
                                            pivot = Offset(sweepX + bandW * 0.5f, ly + lh * 0.5f)
                                        ) {
                                            drawRoundRect(
                                                brush = Brush.horizontalGradient(
                                                    colors = listOf(
                                                        Color.Transparent,
                                                        Color.White.copy(alpha = alphaPeak),
                                                        Color.Transparent
                                                    ),
                                                    startX = sweepX,
                                                    endX = sweepX + bandW
                                                ),
                                                topLeft = Offset(sweepX, ly - lh * 0.5f),
                                                size = Size(bandW, lh * 2.0f),
                                                cornerRadius = CornerRadius(bandW * 0.25f)
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (spec.hasVisorGlint) {
                            val alphaPeak = sin(rawT * PI).toFloat().coerceIn(0f, 1f) * 0.42f
                            val lx = offsetX + drawSize * 0.365f
                            val ly = offsetY + drawSize * 0.195f
                            val lw = drawSize * 0.270f
                            val lh = drawSize * 0.125f
                            val bandW = lw * 0.34f
                            val sweepX = lx - bandW + easedT * (lw + bandW * 2.0f)
                            clipRect(left = lx, top = ly, right = lx + lw, bottom = ly + lh) {
                                rotate(
                                    degrees = 22f,
                                    pivot = Offset(sweepX + bandW * 0.5f, ly + lh * 0.5f)
                                ) {
                                    drawRoundRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color(0xFF67E8F9).copy(alpha = alphaPeak),
                                                Color.Transparent
                                            ),
                                            startX = sweepX,
                                            endX = sweepX + bandW
                                        ),
                                        topLeft = Offset(sweepX, ly - lh * 0.5f),
                                        size = Size(bandW, lh * 2.0f),
                                        cornerRadius = CornerRadius(bandW * 0.25f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

