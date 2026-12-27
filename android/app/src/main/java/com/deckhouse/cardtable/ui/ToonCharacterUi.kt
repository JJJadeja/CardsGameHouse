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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.RoomTheme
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
        CharacterAvatar.JESAL,
        CharacterAvatar.CARD_KID,
        CharacterAvatar.BYTE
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
    teamIsAlly: Boolean? = null,
    showChairBack: Boolean = false,
    chairLeanBias: Float = 0f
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
                        mood == ToonMood.SHOCK -> 480
                        mood == ToonMood.HAPPY -> 700
                        else -> 1100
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
        animationSpec = tween(260),
        label = "chair_primary_glow"
    )
    val activeRoom = LocalRoomTheme.current
    val woodDark = when (activeRoom) {
        RoomTheme.MAHOGANY_PARLOR -> Color(0xFF2B130B)
        RoomTheme.ROYAL_VIP -> Color(0xFF26170A)
        RoomTheme.HERITAGE_TEAK -> Color(0xFF2E1A0C)
        RoomTheme.MIDNIGHT_SUITE -> Color(0xFF151922)
    }
    val woodRim = when (activeRoom) {
        RoomTheme.MAHOGANY_PARLOR -> Color(0xFF6B3A20)
        RoomTheme.ROYAL_VIP -> Color(0xFF8C6629)
        RoomTheme.HERITAGE_TEAK -> Color(0xFF754624)
        RoomTheme.MIDNIGHT_SUITE -> Color(0xFF3E4A5C)
    }
    val leatherTop = when (activeRoom) {
        RoomTheme.MIDNIGHT_SUITE -> Color(0xFF2A2D36)
        else -> Color(0xFF3A2218)
    }
    val leatherBot = Color(0xFF140B08)
    val skewX = (-chairLeanBias * 0.08f).coerceIn(-0.10f, 0.10f)
    val chairOuter = remember { Path() }
    val chairInner = remember { Path() }
    val highlightArch = remember { Path() }

    Canvas(
        modifier = modifier.graphicsLayer {
            clip = false
            rotationZ = -chairLeanBias * 1.6f
        }
    ) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Soft borderless ambient turn halo behind the chair & shoulders
        val haloAlpha = when {
            mood == ToonMood.HAPPY -> 0.24f + pulse * 0.08f
            mood == ToonMood.SHOCK -> 0.24f + pulse * 0.08f
            isTurn -> 0.19f + pulse * 0.07f
            mood == ToonMood.THINK -> 0.10f
            else -> 0f
        }
        if (haloAlpha > 0.01f) {
            val haloCenter = Offset(w * 0.5f, h * 0.52f)
            val haloRadius = (minOf(w, h) * (0.48f + pulse * 0.02f)).coerceAtLeast(8f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = haloAlpha),
                        primaryGlow.copy(alpha = haloAlpha * 0.18f),
                        Color.Transparent
                    ),
                    center = haloCenter,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = haloCenter
            )
        }

        if (showChairBack) {
            val topShift = w * skewX
            val leftTopX = w * 0.14f + topShift
            val rightTopX = w * 0.86f + topShift
            val archTopY = h * 0.08f
            val shoulderY = h * 0.30f
            val waistY = h * 0.68f
            val baseLeftX = w * 0.05f
            val baseRightX = w * 0.95f
            val bottomY = h * 1.06f
            val leftWingX = w * 0.03f + topShift * 0.45f
            val rightWingX = w * 0.97f + topShift * 0.45f
            val topCenterX = w * 0.50f + topShift

            // Subtle ambient shadow grounding the wingback chair silhouette
            chairOuter.reset()
            chairOuter.moveTo(baseLeftX, bottomY)
            chairOuter.lineTo(w * 0.04f, waistY)
            chairOuter.lineTo(leftWingX, shoulderY)
            chairOuter.smoothQuadTo(leftWingX, shoulderY, leftTopX - w * 0.03f, archTopY + h * 0.04f, topCenterX, archTopY)
            chairOuter.smoothQuadTo(topCenterX, archTopY, rightTopX + w * 0.03f, archTopY + h * 0.04f, rightWingX, shoulderY)
            chairOuter.lineTo(w * 0.96f, waistY)
            chairOuter.lineTo(baseRightX, bottomY)
            chairOuter.close()
            drawPath(
                path = chairOuter,
                color = Color.Black.copy(alpha = 0.52f),
                style = Stroke(width = (w * 0.06f).coerceIn(3.5f, 8f), cap = StrokeCap.Round)
            )
            // Carved mahogany outer frame
            drawPath(
                path = chairOuter,
                brush = Brush.verticalGradient(
                    colors = listOf(woodRim, woodDark, Color(0xFF0E0705)),
                    startY = archTopY,
                    endY = bottomY
                )
            )
            drawPath(
                path = chairOuter,
                color = (if (isTurn) DeckColors.GoldAccent else woodRim).copy(alpha = if (isTurn) 0.78f else 0.52f),
                style = Stroke(width = if (isTurn) 2.0f else 1.35f)
            )

            // Inner tufted espresso-leather backrest cushion
            val padInsetX = w * 0.065f
            val padInsetTop = h * 0.065f
            val innerLeftWingX = leftWingX + padInsetX
            val innerRightWingX = rightWingX - padInsetX
            val innerShoulderY = shoulderY + padInsetTop * 0.45f
            val innerTopY = archTopY + padInsetTop
            chairInner.reset()
            chairInner.moveTo(baseLeftX + padInsetX, bottomY)
            chairInner.lineTo(w * 0.04f + padInsetX, waistY)
            chairInner.lineTo(innerLeftWingX, innerShoulderY)
            chairInner.smoothQuadTo(
                innerLeftWingX,
                innerShoulderY,
                leftTopX + padInsetX * 0.35f,
                innerTopY,
                topCenterX,
                innerTopY
            )
            chairInner.smoothQuadTo(
                topCenterX,
                innerTopY,
                rightTopX - padInsetX * 0.35f,
                innerTopY,
                innerRightWingX,
                innerShoulderY
            )
            chairInner.lineTo(w * 0.96f - padInsetX, waistY)
            chairInner.lineTo(baseRightX - padInsetX, bottomY)
            chairInner.close()
            drawPath(
                path = chairInner,
                brush = Brush.verticalGradient(
                    colors = listOf(leatherTop, leatherBot),
                    startY = archTopY,
                    endY = bottomY
                )
            )
            drawPath(
                path = chairInner,
                color = Color.Black.copy(alpha = 0.58f),
                style = Stroke(width = 1.4f)
            )

            // Subtle warm rim specular glow along top leather arch (matches overhead parlor lamp)
            val hiStartX = leftTopX + padInsetX
            val hiEndX = rightTopX - padInsetX
            val hiSideY = shoulderY + h * 0.03f
            highlightArch.reset()
            highlightArch.moveTo(hiStartX, hiSideY)
            highlightArch.smoothQuadTo(hiStartX, hiSideY, topCenterX, archTopY + padInsetTop * 1.15f, hiEndX, hiSideY)
            drawPath(
                path = highlightArch,
                color = Color(0xFFFFD8A8).copy(alpha = 0.22f),
                style = Stroke(width = 1.6f, cap = StrokeCap.Round)
            )

            // Subtle brass nailhead studs framing the wings (matches painted center throne)
            val studColor = Color(0xFFD6B06A).copy(alpha = 0.42f)
            listOf(0.38f, 0.52f, 0.66f, 0.80f).forEach { ry ->
                val sxL = w * 0.11f + topShift * (1f - ry) * 0.4f
                val sxR = w * 0.89f + topShift * (1f - ry) * 0.4f
                val sy = h * ry
                val sr = (w * 0.012f).coerceIn(0.9f, 1.5f)
                drawCircle(studColor, radius = sr, center = Offset(sxL, sy))
                drawCircle(studColor, radius = sr, center = Offset(sxR, sy))
            }

            // Faint classic diamond tufting buttons on upper leather visible beside head
            val tuftColor = Color.Black.copy(alpha = 0.46f)
            val tackHighlight = Color(0xFFB89262).copy(alpha = 0.24f)
            listOf(0.36f, 0.54f, 0.72f).forEach { ry ->
                val y = h * ry
                listOf(0.24f, 0.76f).forEach { rx ->
                    val x = w * rx + topShift * (1f - ry) * 0.65f
                    drawCircle(tuftColor, radius = (w * 0.022f).coerceIn(1.4f, 2.8f), center = Offset(x, y))
                    drawCircle(tackHighlight, radius = (w * 0.009f).coerceIn(0.7f, 1.3f), center = Offset(x - 0.5f, y - 0.5f))
                }
            }

            // Smooth bottom vignette tucking chair gently behind the mahogany rail
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.74f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.46f)
                ),
                topLeft = Offset(0f, 0f),
                size = Size(w, h)
            )
        }
    }
}

private fun Path.smoothQuadTo(
    x0: Float,
    y0: Float,
    cx: Float,
    cy: Float,
    x1: Float,
    y1: Float
) {
    cubicTo(
        x0 + (2f / 3f) * (cx - x0),
        y0 + (2f / 3f) * (cy - y0),
        x1 + (2f / 3f) * (cx - x1),
        y1 + (2f / 3f) * (cy - y1),
        x1,
        y1
    )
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
    cardCount: Int? = null,
    hideThinkingDots: Boolean = false,
    roomBlendTint: Color? = null,
    softBottomFade: Boolean = false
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

    val calmSeatedRig = useSeatedPose && (
        avatar == CharacterAvatar.BYTE ||
            avatar == CharacterAvatar.CARD_KID ||
            avatar == CharacterAvatar.FOUJI ||
            avatar == CharacterAvatar.KANO ||
            avatar == CharacterAvatar.VM ||
            avatar == CharacterAvatar.MUNNABHAI ||
            avatar == CharacterAvatar.JESAL
        )
    val baseScale by animateFloatAsState(
        targetValue = when {
            calmSeatedRig && (mood == ToonMood.HAPPY || mood == ToonMood.SHOCK) -> 1.028f
            calmSeatedRig && (isTurn || mood == ToonMood.THINK) -> 1.022f
            calmSeatedRig -> 1f
            mood == ToonMood.HAPPY -> 1.065f
            mood == ToonMood.SHOCK -> 1.035f
            mood == ToonMood.THINK -> 1.045f
            isTurn -> 1.035f
            else -> 1f
        },
        animationSpec = if (calmSeatedRig) {
            tween(durationMillis = 320, easing = FastOutSlowInEasing)
        } else {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)
        },
        label = "toon_scale"
    )
    val baseTilt by animateFloatAsState(
        targetValue = if (calmSeatedRig) 0f else when (mood) {
            ToonMood.THINK -> if (facingBias < 0f) 3.2f else -3.2f
            ToonMood.HAPPY -> 1.8f
            ToonMood.SHOCK -> -2.2f
            ToonMood.IDLE -> 0f
        },
        animationSpec = tween(220),
        label = "toon_tilt"
    )
    val baseRotX by animateFloatAsState(
        targetValue = if (calmSeatedRig) 0f else when (mood) {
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

    val breathScaleY = if (calmSeatedRig) 1f else if (fullMotion) 1f + 0.032f * breath else if (gentleMotion) 1f + 0.015f * breath else 1f
    val breathScaleX = if (calmSeatedRig) 1f else if (fullMotion) 1f - 0.015f * breath else if (gentleMotion) 1f - 0.007f * breath else 1f
    val moodWaveY = when {
        calmSeatedRig -> 0f
        !fullMotion -> if (isTurn && gentleMotion) -1.2f * abs(breath) else 0f
        mood == ToonMood.HAPPY -> -abs(happyWave) * 5.8f
        mood == ToonMood.THINK -> -1.5f + breath * 1.1f
        mood == ToonMood.SHOCK -> shockJitter * 0.9f
        isTurn -> -2.6f * (breath * 0.5f + 0.5f)
        else -> -1.8f * breath
    }
    val moodWaveRotZ = when {
        calmSeatedRig -> 0f
        !fullMotion -> if (gentleMotion) sway * 1.1f else 0f
        mood == ToonMood.HAPPY -> happyWave * 5.4f
        mood == ToonMood.THINK -> thinkWave * 2.9f
        mood == ToonMood.SHOCK -> shockJitter * 1.6f
        else -> sway * 2.1f
    }
    val moodWaveRotY = when {
        calmSeatedRig -> 0f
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
                    scaleX = baseScale * breathScaleX * (if (calmSeatedRig) 1f else impScaleX.value)
                    scaleY = baseScale * breathScaleY * (if (calmSeatedRig) 1f else quirkScaleY.value * impScaleY.value)
                    rotationZ = if (calmSeatedRig) 0f else (baseTilt + moodWaveRotZ + quirkRotZ.value + impRotZ.value)
                    rotationY = if (calmSeatedRig) 0f else (moodWaveRotY + quirkRotY.value)
                    rotationX = if (!calmSeatedRig && fullMotion) baseRotX + quirkRotX.value else 0f
                    translationX = if (calmSeatedRig) 0f else impShiftX.value
                    translationY = if (calmSeatedRig) 0f else (moodWaveY + quirkShiftY.value + impShiftY.value)
                    if (softBottomFade) {
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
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
                CharacterAvatar.BYTE,
                CharacterAvatar.CARD_KID,
                CharacterAvatar.FOUJI,
                CharacterAvatar.KANO,
                CharacterAvatar.VM,
                CharacterAvatar.MUNNABHAI,
                CharacterAvatar.JESAL -> Unit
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
            avatar == CharacterAvatar.MUNNABHAI ||
            avatar == CharacterAvatar.JESAL
        ) {
            if (useSeatedPose) {
                CharacterPuppetRig(
                    avatar = avatar,
                    mood = effectiveMood,
                    isTurn = isTurn,
                    roomBlendTint = roomBlendTint,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val heroRes = when (avatar) {
                    CharacterAvatar.FOUJI -> R.drawable.fouji_clean
                    CharacterAvatar.KANO -> R.drawable.kano_clean
                    CharacterAvatar.VM -> R.drawable.vm_clean
                    CharacterAvatar.MUNNABHAI -> R.drawable.munnabhai_clean
                    CharacterAvatar.JESAL -> R.drawable.jesal_clean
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
        if (softBottomFade) {
            // Softly blend the lower torso into the far leather rail so no hard flat cutoff floats mid-chair
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.70f to Color.Transparent,
                        1.0f to Color.Black
                    ),
                    blendMode = BlendMode.DstOut
                )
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
                        if (!hideThinkingDots) {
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
    cardCount: Int? = null,
    turnTimerSeconds: Int? = null
) {
    val isCompactPhoneLandscape = LocalConfiguration.current.screenHeightDp < 480
    val bustSize = if (isCompactPhoneLandscape) 82.dp else avatarSize.coerceAtLeast(106.dp)
    val cleanName = playerName.trim().ifBlank { "Player" }

    var localTapMood by remember(avatar) { mutableStateOf<ToonMood?>(null) }
    var localTapLine by remember(avatar) { mutableStateOf<String?>(null) }
    var tapCycle by remember(avatar) { mutableIntStateOf(0) }
    var tapNonce by remember(avatar) { mutableIntStateOf(0) }
    var turnSecsLeft by remember(isTurn, turnTimerSeconds) {
        mutableIntStateOf(turnTimerSeconds ?: 0)
    }

    LaunchedEffect(isTurn, turnTimerSeconds) {
        if (!isTurn || turnTimerSeconds == null || turnTimerSeconds <= 0) {
            turnSecsLeft = turnTimerSeconds ?: 0
            return@LaunchedEffect
        }
        var remaining = turnTimerSeconds
        turnSecsLeft = remaining
        while (remaining > 0) {
            delay(1000L)
            remaining--
            turnSecsLeft = remaining
        }
    }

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
    val timerLabel = if (isTurn && turnTimerSeconds != null && turnTimerSeconds > 0) "${turnSecsLeft}s" else null
    val baseTag = subTag?.takeIf { it.isNotBlank() } ?: if (isTurn) "TURN" else null
    val plateTag = when {
        baseTag != null && timerLabel != null -> "$baseTag · $timerLabel"
        timerLabel != null -> timerLabel
        else -> baseTag
    }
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
    teamIsAlly: Boolean? = null,
    hideMiniCardBadge: Boolean = false,
    hideThinkingDots: Boolean = false,
    roomBlendEnabled: Boolean = false,
    anchorNameplateTight: Boolean = false,
    preserveFullName: Boolean = false,
    hideNameplate: Boolean = false,
    speechBesideAvatar: Boolean = false,
    allowLandscapeHeroSize: Boolean = false,
    showChairBack: Boolean = false,
    chairLeanBias: Float = 0f
) {
    val isCompactPhoneLandscape = LocalConfiguration.current.screenHeightDp < 480
    val isSideSeat = speechAlignment == Alignment.Start || speechAlignment == Alignment.End
    val bustSize = if (allowLandscapeHeroSize) {
        avatarSize
    } else if (isCompactPhoneLandscape) {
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
    val cleanName = if (preserveFullName) {
        displayName.trim().ifBlank { avatar.displayName }
    } else {
        displayName.substringBefore(" · ").trim().ifBlank { avatar.displayName }
    }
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
                min = bustSize + 8.dp,
                max = if (allowLandscapeHeroSize && bustSize <= 64.dp) {
                    bustSize + 28.dp
                } else if (isCompactPhoneLandscape) {
                    bustSize + if (isSideSeat) 24.dp else 30.dp
                } else if (preserveFullName) {
                    (bustSize + 74.dp).coerceAtLeast(168.dp)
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
                    showChairBack = showChairBack,
                    chairLeanBias = chairLeanBias,
                    modifier = Modifier
                        .size(
                            width = bustSize + if (showChairBack) 34.dp else 14.dp,
                            height = bustSize + if (showChairBack) 12.dp else 0.dp
                        )
                        .align(Alignment.BottomCenter)
                        .offset(y = if (showChairBack) 4.dp else 0.dp)
                )
                val activeRoom = LocalRoomTheme.current
                val ambientTint = if (roomBlendEnabled) {
                    when (activeRoom) {
                        RoomTheme.MAHOGANY_PARLOR -> Color(0xFFFFD199).copy(alpha = 0.16f)
                        RoomTheme.ROYAL_VIP -> Color(0xFFF6D98B).copy(alpha = 0.17f)
                        RoomTheme.HERITAGE_TEAK -> Color(0xFFFFC58B).copy(alpha = 0.18f)
                        RoomTheme.MIDNIGHT_SUITE -> Color(0xFFA9C8F0).copy(alpha = 0.18f)
                    }
                } else null
                ToonCharacterHead(
                    avatar = avatar,
                    mood = effectiveMood,
                    isTurn = isTurn,
                    accentColor = if (isTurn) DeckColors.GoldAccent else Color(avatar.accentHex),
                    size = bustSize,
                    useSeatedPose = true,
                    facingBias = facingBias,
                    emoteNonce = emoteNonce,
                    cardCount = if (hideMiniCardBadge) 0 else cardCount,
                    hideThinkingDots = hideThinkingDots,
                    roomBlendTint = ambientTint,
                    softBottomFade = roomBlendEnabled,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = if (anchorNameplateTight) 2.dp else 0.dp)
                )
            }

            if (!hideNameplate) {
                val showRolePill = !teamBadge.isNullOrBlank() && teamIsAlly != null
                val showFan = cardCount > 0 && !hideMiniCardBadge
                val flipBadgeSides = speechAlignment == Alignment.End
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(8f)
                        .graphicsLayer { clip = false }
                ) {
                    HoyleNameplatePlaque(
                        text = cleanName,
                        isTurn = isTurn,
                        compact = compactHorizontal || isCompactPhoneLandscape,
                        subTag = secondaryTag.ifEmpty { null },
                        teamIsAlly = teamIsAlly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                    )
                    if (showRolePill || showFan) {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.dp)
                                .align(Alignment.TopCenter)
                                .graphicsLayer { clip = false }
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                                    .padding(horizontal = 3.dp)
                                    .offset(y = 1.dp)
                                    .graphicsLayer { clip = false }
                            ) {
                                val roleBlock: @Composable () -> Unit = {
                                    if (showRolePill) {
                                        TeamRoleMicroPill(
                                            label = teamBadge.orEmpty(),
                                            isAlly = teamIsAlly == true
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }
                                }
                                val fanBlock: @Composable () -> Unit = {
                                    if (showFan) {
                                        MiniCardBackFan(
                                            cardCount = cardCount,
                                            showCount = true,
                                            highlight = isTurn,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = 0.88f
                                                scaleY = 0.88f
                                                transformOrigin = TransformOrigin(
                                                    if (flipBadgeSides) 0f else 1f,
                                                    1f
                                                )
                                            }
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.width(1.dp))
                                    }
                                }
                                if (flipBadgeSides) {
                                    fanBlock()
                                    roleBlock()
                                } else {
                                    roleBlock()
                                    fanBlock()
                                }
                            }
                        }
                    }
                }
            }
        }

        if (speechBesideAvatar) {
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(0.dp)
                    .graphicsLayer { clip = false }
                    .zIndex(6f)
            ) {
                AnimatedVisibility(
                    visible = !displaySpeech.isNullOrBlank(),
                    enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.86f, animationSpec = tween(150)),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.90f, animationSpec = tween(120)),
                    modifier = Modifier
                        .wrapContentWidth(align = Alignment.Start, unbounded = true)
                        .offset(x = (-4).dp, y = (-24).dp)
                ) {
                    SeatActionSpeechPill(
                        text = displaySpeech.orEmpty(),
                        isTurn = isTurn,
                        maxWidth = if (isCompactPhoneLandscape || LocalConfiguration.current.screenWidthDp >= 520) 132.dp else 108.dp
                    )
                }
            }
        } else {
            AnimatedVisibility(
                visible = !displaySpeech.isNullOrBlank(),
                enter = fadeIn(tween(130)) + scaleIn(initialScale = 0.86f, animationSpec = tween(150)),
                exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.90f, animationSpec = tween(120)),
                modifier = Modifier
                    .align(bubbleAlign)
                    .offset(
                        y = when {
                            isCompactPhoneLandscape && !isSideSeat -> (-22).dp
                            isCompactPhoneLandscape -> (-18).dp
                            else -> (-26).dp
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
    roomBlendTint: Color? = null,
    modifier: Modifier = Modifier
) {
    val tintFilter = remember(roomBlendTint) {
        roomBlendTint?.let { ColorFilter.tint(it, BlendMode.SrcAtop) }
    }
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
            ToonMood.HAPPY -> 1.008f
            ToonMood.SHOCK -> 1.006f
            else -> 1.005f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    ToonMood.HAPPY -> 2800
                    ToonMood.SHOCK -> 2400
                    else -> 5100 + seedOffset
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rig_body_y"
    )
    val bodyScaleX by rigTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.999f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5100 + seedOffset, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rig_body_x"
    )

    val headRot by rigTransition.animateFloat(
        initialValue = when (mood) {
            ToonMood.HAPPY -> -0.6f
            ToonMood.SHOCK -> -0.45f
            ToonMood.THINK -> -0.35f
            ToonMood.IDLE -> -0.25f
        },
        targetValue = when (mood) {
            ToonMood.HAPPY -> 0.6f
            ToonMood.SHOCK -> 0.45f
            ToonMood.THINK -> 0.35f
            ToonMood.IDLE -> 0.25f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    ToonMood.HAPPY -> 3200
                    ToonMood.SHOCK -> 2400
                    ToonMood.THINK -> 5600
                    ToonMood.IDLE -> 6400 + seedOffset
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
            ToonMood.HAPPY -> -1.4f
            ToonMood.SHOCK -> -0.9f
            ToonMood.THINK -> -0.7f
            ToonMood.IDLE -> -0.6f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    ToonMood.HAPPY -> 2800
                    ToonMood.SHOCK -> 2400
                    else -> 5100 + seedOffset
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
        if (avatar == CharacterAvatar.JESAL) {
            Image(
                painter = painterResource(id = R.drawable.jesal_clean),
                contentDescription = avatar.displayName,
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                colorFilter = tintFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.50f, 0.96f)
                        scaleX = bodyScaleX
                        scaleY = bodyScaleY
                        rotationZ = headRot * 0.65f
                        translationY = headY * 0.8f
                    }
            )
            return@Box
        }

        // Layer 1: Clean card-free torso, shoulders & neck cap (bottom-anchored breathing)
        Image(
            painter = painterResource(id = spec.bodyRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomCenter,
            colorFilter = tintFilter,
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
                colorFilter = tintFilter,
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

