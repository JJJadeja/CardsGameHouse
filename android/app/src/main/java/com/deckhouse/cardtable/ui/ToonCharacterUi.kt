package com.deckhouse.cardtable.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.R
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors

/**
 * Warm parlor spotlight backdrop & chair shoulder hint behind Hoyle-style seated portraits
 * without obscuring the character's head, face, clothes, or held cards.
 */
@Composable
fun ParlorChairBack(
    isTurn: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val frameR = CornerRadius(w * 0.16f, w * 0.16f)

        if (isTurn) {
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(DeckColors.GoldAccent.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.52f),
                    radius = maxOf(w, h) * 0.72f
                ),
                topLeft = Offset(-w * 0.14f, -h * 0.12f),
                size = Size(w * 1.28f, h * 1.24f)
            )
        }

        // Subtle beveled portrait alcove backdrop (classic PC board game seat frame)
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1D4E3B),
                    Color(0xFF0B241A),
                    Color(0xFF06130E)
                ),
                center = Offset(w * 0.5f, h * 0.38f),
                radius = maxOf(w, h) * 0.75f
            ),
            topLeft = Offset(1f, 1f),
            size = Size((w - 2f).coerceAtLeast(6f), (h - 2f).coerceAtLeast(6f)),
            cornerRadius = frameR
        )

        // Warm mahogany chair wing accent along bottom corners behind bust shoulders
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF5D2E18), Color(0xFF311409))
            ),
            topLeft = Offset(w * 0.04f, h * 0.60f),
            size = Size(w * 0.92f, h * 0.38f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
        )

        // Bevel rim (bright gold on active turn, subtle brass/accent when waiting)
        drawRoundRect(
            color = if (isTurn) DeckColors.GoldAccent else accentColor.copy(alpha = 0.48f),
            topLeft = Offset(1f, 1f),
            size = Size((w - 2f).coerceAtLeast(6f), (h - 2f).coerceAtLeast(6f)),
            cornerRadius = frameR,
            style = Stroke(width = if (isTurn) 2.2f else 1.2f)
        )
    }
}

/**
 * Classic Hoyle Board Games beveled parchment-and-mahogany nameplate shelf placed cleanly
 * BELOW the character bust (never overlapping the face or chest).
 */
@Composable
fun HoyleNameplatePlaque(
    text: String,
    isTurn: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val outerShape = RoundedCornerShape(4.dp)
    val innerShape = RoundedCornerShape(2.5.dp)
    val rimColor = if (isTurn) DeckColors.GoldAccent else Color(0xFF5B341C)
    val plateBrush = if (isTurn) {
        Brush.verticalGradient(
            listOf(Color(0xFFFFF4C2), Color(0xFFF0C65B), Color(0xFFC88F24))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFFAF1DD), Color(0xFFE6D4AF), Color(0xFFC7AD7E))
        )
    }

    Box(
        modifier = modifier
            .shadow(elevation = if (isTurn) 5.dp else 3.dp, shape = outerShape)
            .clip(outerShape)
            .background(Color(0xFF28130A))
            .border(if (isTurn) 1.3.dp else 1.dp, rimColor, outerShape)
            .padding(if (compact) 1.8.dp else 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(innerShape)
                .background(plateBrush)
                .border(0.7.dp, Color(0xFF7B5728).copy(alpha = 0.65f), innerShape)
                .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 1.5.dp else 2.dp)
        ) {
            // Left & right brass corner rivets on plaque
            Canvas(modifier = Modifier.matchParentSize()) {
                val pinR = 1.4f
                val pinColor = Color(0xFF6B4418).copy(alpha = 0.72f)
                drawCircle(pinColor, radius = pinR, center = Offset(2.5f, size.height * 0.5f))
                drawCircle(pinColor, radius = pinR, center = Offset(size.width - 2.5f, size.height * 0.5f))
            }
            Text(
                text = text,
                color = Color(0xFF1B1007),
                fontSize = if (compact) 8.5.sp else 9.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.15.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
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
    useSeatedPose: Boolean = false
) {
    val turnLift = if (isTurn) {
        val infinite = rememberInfiniteTransition(label = "active_turn_pulse")
        val pulse by infinite.animateFloat(
            initialValue = 0f,
            targetValue = -1.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(920),
                repeatMode = RepeatMode.Reverse
            ),
            label = "turn_y"
        )
        pulse
    } else {
        0f
    }

    val scale by animateFloatAsState(
        targetValue = when {
            mood == ToonMood.HAPPY -> 1.06f
            mood == ToonMood.SHOCK -> 1.04f
            isTurn -> 1.02f
            mood == ToonMood.THINK -> 0.99f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "toon_scale"
    )
    val tilt by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.THINK -> -3.0f
            ToonMood.HAPPY -> 2.5f
            ToonMood.SHOCK -> -2.0f
            ToonMood.IDLE -> 0f
        },
        animationSpec = tween(200),
        label = "toon_tilt"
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

    val pathA = remember { Path() }
    val pathB = remember { Path() }
    val inkOutline = Color(0xFF121014)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = tilt
                translationY = turnLift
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

            val eyeY = h * 0.44f
            val leftEyeX = w * 0.38f
            val rightEyeX = w * 0.62f
            val outlineW = (w * 0.028f).coerceIn(1.4f, 3.0f)

            when (avatar) {
                CharacterAvatar.BYTE, CharacterAvatar.CARD_KID, CharacterAvatar.FOUJI, CharacterAvatar.KANO -> Unit

                CharacterAvatar.FELIX -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF111827))),
                        topLeft = Offset(w * 0.14f, h * 0.67f),
                        size = Size(w * 0.72f, h * 0.32f),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(
                        color = inkOutline,
                        topLeft = Offset(w * 0.14f, h * 0.67f),
                        size = Size(w * 0.72f, h * 0.32f),
                        cornerRadius = CornerRadius(w * 0.16f),
                        style = Stroke(outlineW)
                    )
                    drawLine(
                        color = Color(0xFFE11D48),
                        start = Offset(w * 0.30f, h * 0.73f),
                        end = Offset(w * 0.70f, h * 0.73f),
                        strokeWidth = (w * 0.065f).coerceAtLeast(2.5f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = DeckColors.GoldAccent, radius = w * 0.052f, center = Offset(w * 0.5f, h * 0.76f))

                    pathA.reset()
                    pathA.moveTo(w * 0.20f, h * 0.36f); pathA.lineTo(w * 0.18f, h * 0.08f); pathA.lineTo(w * 0.43f, h * 0.22f); pathA.close()
                    pathB.reset()
                    pathB.moveTo(w * 0.80f, h * 0.36f); pathB.lineTo(w * 0.82f, h * 0.08f); pathB.lineTo(w * 0.57f, h * 0.22f); pathB.close()
                    drawPath(pathA, Color(0xFF283548))
                    drawPath(pathB, Color(0xFF283548))
                    drawPath(pathA, inkOutline, style = Stroke(outlineW, join = StrokeJoin.Round))
                    drawPath(pathB, inkOutline, style = Stroke(outlineW, join = StrokeJoin.Round))

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF3E4E65), Color(0xFF232E3F)),
                            center = Offset(w * 0.43f, h * 0.38f),
                            radius = w * 0.35f
                        ),
                        radius = w * 0.31f,
                        center = Offset(w * 0.5f, h * 0.46f)
                    )
                    drawCircle(inkOutline, radius = w * 0.31f, center = Offset(w * 0.5f, h * 0.46f), style = Stroke(outlineW))
                    drawOval(Color(0xFFF8FAFC), topLeft = Offset(w * 0.31f, h * 0.46f), size = Size(w * 0.38f, h * 0.22f))
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3.0f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3.0f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color(0xFFFEF08A), radius = w * 0.08f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFFFEF08A), radius = w * 0.08f, center = Offset(rightEyeX, eyeY))
                            drawCircle(inkOutline, radius = w * 0.034f, center = Offset(leftEyeX, eyeY))
                            drawCircle(inkOutline, radius = w * 0.034f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK, ToonMood.IDLE -> {
                            val dx = if (mood == ToonMood.THINK) 2f else 0f
                            val dy = if (mood == ToonMood.THINK) -1.5f else 0f
                            drawCircle(Color(0xFF10B981), radius = w * 0.065f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF10B981), radius = w * 0.065f, center = Offset(rightEyeX, eyeY))
                            drawCircle(inkOutline, radius = w * 0.032f, center = Offset(leftEyeX + dx, eyeY + dy))
                            drawCircle(inkOutline, radius = w * 0.032f, center = Offset(rightEyeX + dx, eyeY + dy))
                            drawCircle(Color.White, radius = w * 0.014f, center = Offset(leftEyeX - 1.5f, eyeY - 2f))
                            drawCircle(Color.White, radius = w * 0.014f, center = Offset(rightEyeX - 1.5f, eyeY - 2f))
                        }
                    }
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.13f, h * 0.53f), Offset(w * 0.29f, h * 0.55f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.87f, h * 0.53f), Offset(w * 0.71f, h * 0.55f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.SQUAWK -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF090D16))),
                        topLeft = Offset(w * 0.14f, h * 0.67f),
                        size = Size(w * 0.72f, h * 0.32f),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(w * 0.14f, h * 0.67f), size = Size(w * 0.72f, h * 0.32f), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.036f, center = Offset(w * 0.39f, h * 0.77f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.036f, center = Offset(w * 0.61f, h * 0.77f))

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C)), center = Offset(w * 0.44f, h * 0.41f), radius = w * 0.34f),
                        radius = w * 0.30f,
                        center = Offset(w * 0.5f, h * 0.47f)
                    )
                    drawCircle(inkOutline, radius = w * 0.30f, center = Offset(w * 0.5f, h * 0.47f), style = Stroke(outlineW))
                    drawArc(Color(0xFF0F172A), 180f, 180f, true, Offset(w * 0.14f, h * 0.08f), Size(w * 0.72f, h * 0.38f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.052f, center = Offset(w * 0.5f, h * 0.20f))
                    drawCircle(Color.White, radius = w * 0.092f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color.White, radius = w * 0.092f, center = Offset(rightEyeX, eyeY))
                    if (mood == ToonMood.HAPPY) {
                        drawArc(inkOutline, 180f, 180f, false, Offset(leftEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.6f, cap = StrokeCap.Round))
                        drawArc(inkOutline, 180f, 180f, false, Offset(rightEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.6f, cap = StrokeCap.Round))
                    } else {
                        val pr = if (mood == ToonMood.SHOCK) w * 0.028f else w * 0.044f
                        drawCircle(inkOutline, radius = pr, center = Offset(leftEyeX, eyeY))
                        drawCircle(inkOutline, radius = pr, center = Offset(rightEyeX, eyeY))
                        drawCircle(Color.White, radius = w * 0.015f, center = Offset(leftEyeX - 1.5f, eyeY - 1.8f))
                        drawCircle(Color.White, radius = w * 0.015f, center = Offset(rightEyeX - 1.5f, eyeY - 1.8f))
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.41f, h * 0.52f); pathA.lineTo(w * 0.59f, h * 0.52f); pathA.lineTo(w * 0.50f, if (mood == ToonMood.SHOCK) h * 0.69f else h * 0.64f); pathA.close()
                    drawPath(pathA, Color(0xFFF59E0B))
                    drawPath(pathA, inkOutline, style = Stroke(outlineW * 0.75f, join = StrokeJoin.Round))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.HOOT -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF78350F), Color(0xFF451A03))),
                        topLeft = Offset(w * 0.14f, h * 0.67f),
                        size = Size(w * 0.72f, h * 0.32f),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(w * 0.14f, h * 0.67f), size = Size(w * 0.72f, h * 0.32f), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.042f, center = Offset(w * 0.5f, h * 0.76f))

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFF92400E), Color(0xFF5C2807)), center = Offset(w * 0.45f, h * 0.41f), radius = w * 0.34f),
                        radius = w * 0.31f,
                        center = Offset(w * 0.5f, h * 0.46f)
                    )
                    drawCircle(inkOutline, radius = w * 0.31f, center = Offset(w * 0.5f, h * 0.46f), style = Stroke(outlineW))
                    drawCircle(Color(0xFFFEF3C7), radius = w * 0.11f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color(0xFFFEF3C7), radius = w * 0.11f, center = Offset(rightEyeX, eyeY))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.11f, center = Offset(leftEyeX, eyeY), style = Stroke(2.2f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.11f, center = Offset(rightEyeX, eyeY), style = Stroke(2.2f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.49f, eyeY), Offset(w * 0.51f, eyeY), strokeWidth = 2.2f)
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(inkOutline, 180f, 180f, false, Offset(leftEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.6f, cap = StrokeCap.Round))
                            drawArc(inkOutline, 180f, 180f, false, Offset(rightEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.6f, cap = StrokeCap.Round))
                        }
                        else -> {
                            val pr = if (mood == ToonMood.SHOCK) w * 0.026f else w * 0.045f
                            val dx = if (mood == ToonMood.THINK) 2f else 0f
                            val dy = if (mood == ToonMood.THINK) -2f else 0f
                            drawCircle(inkOutline, radius = pr, center = Offset(leftEyeX + dx, eyeY + dy))
                            drawCircle(inkOutline, radius = pr, center = Offset(rightEyeX + dx, eyeY + dy))
                            drawCircle(Color.White, radius = w * 0.015f, center = Offset(leftEyeX - 1.5f, eyeY - 2f))
                            drawCircle(Color.White, radius = w * 0.015f, center = Offset(rightEyeX - 1.5f, eyeY - 2f))
                        }
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.44f, h * 0.54f); pathA.lineTo(w * 0.56f, h * 0.54f); pathA.lineTo(w * 0.50f, h * 0.64f); pathA.close()
                    drawPath(pathA, Color(0xFFF59E0B))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.ACE_MAVERICK -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF1E40AF), Color(0xFF0F1E4A))),
                        topLeft = Offset(w * 0.14f, h * 0.66f),
                        size = Size(w * 0.72f, h * 0.33f),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(w * 0.14f, h * 0.66f), size = Size(w * 0.72f, h * 0.33f), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawRoundRect(color = Color(0xFFF8FAFC), topLeft = Offset(w * 0.42f, h * 0.67f), size = Size(w * 0.16f, h * 0.25f), cornerRadius = CornerRadius(w * 0.04f))
                    drawLine(color = Color(0xFF38BDF8), start = Offset(w * 0.50f, h * 0.68f), end = Offset(w * 0.50f, h * 0.90f), strokeWidth = (w * 0.06f).coerceAtLeast(2.2f), cap = StrokeCap.Round)

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFFFDEC2), Color(0xFFD99E76)), center = Offset(w * 0.44f, h * 0.39f), radius = w * 0.32f),
                        radius = w * 0.29f,
                        center = Offset(w * 0.5f, h * 0.46f)
                    )
                    drawCircle(inkOutline, radius = w * 0.29f, center = Offset(w * 0.5f, h * 0.46f), style = Stroke(outlineW))
                    drawArc(Color(0xFF0F172A), 175f, 190f, true, Offset(w * 0.18f, h * 0.12f), Size(w * 0.64f, h * 0.39f))
                    drawRoundRect(Color(0xFF0F172A), Offset(w * 0.24f, eyeY - h * 0.06f), Size(w * 0.23f, h * 0.13f), CornerRadius(w * 0.04f))
                    drawRoundRect(Color(0xFF0F172A), Offset(w * 0.53f, eyeY - h * 0.06f), Size(w * 0.23f, h * 0.13f), CornerRadius(w * 0.04f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.47f, eyeY - h * 0.02f), Offset(w * 0.53f, eyeY - h * 0.02f), strokeWidth = 2.0f)
                    drawLine(Color(0xFF60A5FA), Offset(w * 0.28f, eyeY - h * 0.02f), Offset(w * 0.36f, eyeY - h * 0.02f), strokeWidth = 1.5f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF60A5FA), Offset(w * 0.57f, eyeY - h * 0.02f), Offset(w * 0.65f, eyeY - h * 0.02f), strokeWidth = 1.5f, cap = StrokeCap.Round)
                    drawHumanMouth(w, h, mood)
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.RAJA_ROYAL -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFB91C1C), Color(0xFF6B0F0F))),
                        topLeft = Offset(w * 0.14f, h * 0.66f),
                        size = Size(w * 0.72f, h * 0.33f),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(w * 0.14f, h * 0.66f), size = Size(w * 0.72f, h * 0.33f), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.5f, h * 0.67f), Offset(w * 0.5f, h * 0.94f), strokeWidth = 2.4f)

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFE7AD7B), Color(0xFFBD7E4B)), center = Offset(w * 0.44f, h * 0.43f), radius = w * 0.30f),
                        radius = w * 0.28f,
                        center = Offset(w * 0.5f, h * 0.49f)
                    )
                    drawCircle(inkOutline, radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.49f), style = Stroke(outlineW))
                    drawArc(Color(0xFFB45309), 175f, 190f, true, Offset(w * 0.14f, h * 0.08f), Size(w * 0.72f, h * 0.43f))
                    drawRoundRect(Color(0xFFF59E0B), Offset(w * 0.17f, h * 0.25f), Size(w * 0.66f, h * 0.095f), CornerRadius(w * 0.06f))
                    drawCircle(Color(0xFFEF4444), radius = w * 0.048f, center = Offset(w * 0.50f, h * 0.21f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.056f, center = Offset(w * 0.50f, h * 0.21f), style = Stroke(1.8f))
                    drawHumanEyes(w, h, eyeY, leftEyeX, rightEyeX, mood)
                    drawArc(Color(0xFF1E1B18), 0f, 180f, false, Offset(w * 0.34f, h * 0.54f), Size(w * 0.16f, h * 0.07f), style = Stroke(2.6f, cap = StrokeCap.Round))
                    drawArc(Color(0xFF1E1B18), 0f, 180f, false, Offset(w * 0.50f, h * 0.54f), Size(w * 0.16f, h * 0.07f), style = Stroke(2.6f, cap = StrokeCap.Round))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.ARIA_SHARK -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF047857), Color(0xFF064E3B))),
                        topLeft = Offset(w * 0.14f, h * 0.66f),
                        size = Size(w * 0.72f, h * 0.33f),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(w * 0.14f, h * 0.66f), size = Size(w * 0.72f, h * 0.33f), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawArc(DeckColors.GoldAccent, 15f, 150f, false, Offset(w * 0.36f, h * 0.65f), Size(w * 0.28f, h * 0.14f), style = Stroke(2.2f, cap = StrokeCap.Round))

                    drawCircle(Color(0xFF1E1B2E), radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.43f))
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFFFDFC4), Color(0xFFDDA57E)), center = Offset(w * 0.44f, h * 0.41f), radius = w * 0.30f),
                        radius = w * 0.27f,
                        center = Offset(w * 0.5f, h * 0.47f)
                    )
                    drawCircle(inkOutline, radius = w * 0.27f, center = Offset(w * 0.5f, h * 0.47f), style = Stroke(outlineW))
                    drawArc(Color(0xFF1E1B2E), 185f, 170f, true, Offset(w * 0.21f, h * 0.16f), Size(w * 0.58f, h * 0.30f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.036f, center = Offset(w * 0.22f, h * 0.53f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.036f, center = Offset(w * 0.78f, h * 0.53f))
                    drawHumanEyes(w, h, eyeY, leftEyeX, rightEyeX, mood)
                    drawHumanMouth(w, h, mood)
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }
            }
        }

        if (avatar == CharacterAvatar.BYTE) {
            val byteRes = if (useSeatedPose) {
                when (mood) {
                    ToonMood.HAPPY -> R.drawable.robot_seat_happy
                    ToonMood.THINK -> R.drawable.robot_seat_think
                    ToonMood.SHOCK -> R.drawable.robot_seat_shock
                    ToonMood.IDLE -> if (isTurn) R.drawable.robot_seat_idle else R.drawable.robot_seat_hero
                }
            } else {
                when (mood) {
                    ToonMood.HAPPY -> R.drawable.robot_head_happy
                    ToonMood.THINK -> R.drawable.robot_head_think
                    ToonMood.SHOCK -> R.drawable.robot_head_shock
                    ToonMood.IDLE -> R.drawable.robot_head_idle
                }
            }
            Image(
                painter = painterResource(id = byteRes),
                contentDescription = avatar.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (useSeatedPose) 1.dp else 4.dp)
            )
        } else if (avatar == CharacterAvatar.CARD_KID || avatar == CharacterAvatar.FOUJI || avatar == CharacterAvatar.KANO) {
            val heroRes = when (avatar) {
                CharacterAvatar.FOUJI -> when (mood) {
                    ToonMood.HAPPY -> R.drawable.fouji_happy
                    ToonMood.THINK -> R.drawable.fouji_think
                    ToonMood.SHOCK -> R.drawable.fouji_shock
                    ToonMood.IDLE -> R.drawable.fouji_idle
                }
                CharacterAvatar.KANO -> when (mood) {
                    ToonMood.HAPPY -> R.drawable.kano_happy
                    ToonMood.THINK -> R.drawable.kano_think
                    ToonMood.SHOCK -> R.drawable.kano_shock
                    ToonMood.IDLE -> R.drawable.kano_idle
                }
                else -> when (mood) {
                    ToonMood.HAPPY -> R.drawable.card_kid_happy
                    ToonMood.THINK -> R.drawable.card_kid_think
                    ToonMood.SHOCK -> R.drawable.card_kid_shock
                    ToonMood.IDLE -> R.drawable.card_kid_idle
                }
            }
            Image(
                painter = painterResource(id = heroRes),
                contentDescription = avatar.displayName,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = if (useSeatedPose) {
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = 2.dp, vertical = 1.dp)
                        .graphicsLayer {
                            scaleX = 1.04f
                            scaleY = 1.04f
                        }
                } else {
                    Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                        .clip(CircleShape)
                }
            )
        }
    }
}

private fun DrawScope.drawHeldMiniCardFan(w: Float, h: Float) {
    val cardW = w * 0.15f
    val cardH = h * 0.21f
    val cy = h * 0.85f
    listOf(-16f to (w * 0.42f), 0f to (w * 0.50f), 16f to (w * 0.58f)).forEach { (deg, cx) ->
        rotate(degrees = deg, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = Color(0xFFFFFDF8),
                topLeft = Offset(cx - cardW * 0.5f, cy - cardH * 0.5f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(2.5f, 2.5f)
            )
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(cx - cardW * 0.5f, cy - cardH * 0.5f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(2.5f, 2.5f),
                style = Stroke(1.1f)
            )
        }
    }
}

private fun DrawScope.drawHumanEyes(
    w: Float,
    h: Float,
    eyeY: Float,
    leftEyeX: Float,
    rightEyeX: Float,
    mood: ToonMood
) {
    val ink = Color(0xFF0F172A)
    when (mood) {
        ToonMood.HAPPY -> {
            drawArc(ink, 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
            drawArc(ink, 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
        }
        ToonMood.SHOCK -> {
            drawCircle(Color.White, radius = w * 0.08f, center = Offset(leftEyeX, eyeY))
            drawCircle(Color.White, radius = w * 0.08f, center = Offset(rightEyeX, eyeY))
            drawCircle(ink, radius = w * 0.038f, center = Offset(leftEyeX, eyeY))
            drawCircle(ink, radius = w * 0.038f, center = Offset(rightEyeX, eyeY))
        }
        ToonMood.THINK, ToonMood.IDLE -> {
            val dx = if (mood == ToonMood.THINK) 1.5f else 0f
            val dy = if (mood == ToonMood.THINK) -2f else 0f
            drawCircle(Color.White, radius = w * 0.072f, center = Offset(leftEyeX, eyeY))
            drawCircle(Color.White, radius = w * 0.072f, center = Offset(rightEyeX, eyeY))
            drawCircle(ink, radius = w * 0.044f, center = Offset(leftEyeX + dx, eyeY + dy))
            drawCircle(ink, radius = w * 0.044f, center = Offset(rightEyeX + dx, eyeY + dy))
            drawCircle(Color.White, radius = w * 0.015f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
            drawCircle(Color.White, radius = w * 0.015f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
        }
    }
}

private fun DrawScope.drawHumanMouth(
    w: Float,
    h: Float,
    mood: ToonMood
) {
    when (mood) {
        ToonMood.HAPPY -> drawArc(Color(0xFF7F1D1D), 0f, 180f, true, Offset(w * 0.39f, h * 0.53f), Size(w * 0.22f, h * 0.13f))
        ToonMood.SHOCK -> drawCircle(Color(0xFF7F1D1D), radius = w * 0.06f, center = Offset(w * 0.5f, h * 0.61f))
        ToonMood.THINK -> drawLine(Color(0xFF0F172A), Offset(w * 0.42f, h * 0.59f), Offset(w * 0.58f, h * 0.56f), strokeWidth = 2.6f, cap = StrokeCap.Round)
        ToonMood.IDLE -> drawArc(Color(0xFF0F172A), 15f, 150f, false, Offset(w * 0.41f, h * 0.52f), Size(w * 0.18f, h * 0.09f), style = Stroke(2.4f, cap = StrokeCap.Round))
    }
}

@Composable
fun MiniCardBackFan(
    cardCount: Int,
    modifier: Modifier = Modifier
) {
    val stackCount = cardCount.coerceIn(0, 3)
    if (stackCount == 0) return
    Box(
        modifier = modifier.size(width = 24.dp, height = 22.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        for (i in 0 until stackCount) {
            val angle = when (stackCount) {
                1 -> 0f
                2 -> if (i == 0) -11f else 11f
                else -> (i - 1) * 13f
            }
            Box(
                modifier = Modifier
                    .offset(x = (i * 4.5f).dp)
                    .rotate(angle)
                    .size(width = 12.dp, height = 17.dp)
                    .background(Color(0xFFF5EFE2), RoundedCornerShape(3.dp))
                    .padding(1.dp)
                    .background(Color(0xFF0B462B), RoundedCornerShape(2.dp))
                    .border(0.7.dp, DeckColors.GoldAccent.copy(alpha = 0.9f), RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
fun PlayerTableSeat(
    avatar: CharacterAvatar,
    playerName: String,
    mood: ToonMood,
    isTurn: Boolean,
    speech: String?,
    avatarSize: Dp = 54.dp,
    onTapCharacter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Full clear chest-up Hoyle bust resting directly ABOVE the beveled wooden nameplate shelf
    val bustSize = avatarSize.coerceAtLeast(48.dp)
    val bustHeight = (bustSize * 0.88f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = modifier
            .widthIn(min = 84.dp, max = 110.dp)
            .clickable(onClick = onTapCharacter)
    ) {
        AnimatedVisibility(
            visible = !speech.isNullOrBlank(),
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140))
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = DeckColors.IvoryCard.copy(alpha = 0.96f),
                border = BorderStroke(1.2.dp, DeckColors.GoldAccent),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .widthIn(max = 104.dp)
            ) {
                Text(
                    text = speech.orEmpty(),
                    color = DeckColors.InkDark,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        // Unobscured Chest-Up Portrait Box sitting flush on the nameplate
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .size(width = bustSize + 8.dp, height = bustHeight)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
        ) {
            ParlorChairBack(
                isTurn = isTurn,
                accentColor = Color(avatar.accentHex),
                modifier = Modifier.fillMaxSize()
            )
            ToonCharacterHead(
                avatar = avatar,
                mood = mood,
                isTurn = isTurn,
                accentColor = Color(avatar.accentHex),
                size = bustSize,
                useSeatedPose = true,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // Hoyle Beveled Nameplate Shelf cleanly BELOW portrait (never overlaps face/chest!)
        HoyleNameplatePlaque(
            text = playerName,
            isTurn = isTurn,
            modifier = Modifier.fillMaxWidth()
        )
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
    avatarSize: Dp = 48.dp,
    compactHorizontal: Boolean = false,
    speechAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    modifier: Modifier = Modifier
) {
    // Hoyle Board Games Seat: clear chest-up portrait + resting card-fan beside shoulder, beveled nameplate BELOW
    val bustSize = avatarSize.coerceAtLeast(if (compactHorizontal) 42.dp else 48.dp)
    val bustHeight = (bustSize * 0.86f)
    val shelfMinWidth = bustSize + if (cardCount > 0) 28.dp else 22.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = modifier.widthIn(min = shelfMinWidth, max = bustSize + 56.dp)
    ) {
        AnimatedVisibility(
            visible = !speech.isNullOrBlank(),
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(speechAlignment)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = DeckColors.IvoryCard,
                border = BorderStroke(1.dp, DeckColors.GoldAccent),
                shadowElevation = 3.dp,
                modifier = Modifier
                    .padding(bottom = 2.dp)
                    .widthIn(max = 104.dp)
            ) {
                Text(
                    text = speech.orEmpty(),
                    color = DeckColors.InkDark,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier
                    .size(width = bustSize + 6.dp, height = bustHeight)
                    .clip(RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp))
            ) {
                ParlorChairBack(
                    isTurn = isTurn,
                    accentColor = Color(avatar.accentHex),
                    modifier = Modifier.fillMaxSize()
                )
                ToonCharacterHead(
                    avatar = avatar,
                    mood = mood,
                    isTurn = isTurn,
                    accentColor = if (isTurn) DeckColors.GoldAccent else Color(avatar.accentHex),
                    size = bustSize,
                    useSeatedPose = true,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
            if (cardCount > 0) {
                MiniCardBackFan(
                    cardCount = cardCount,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }

        HoyleNameplatePlaque(
            text = if (statLabel.isNotBlank()) "$displayName · $statLabel" else displayName,
            isTurn = isTurn,
            compact = compactHorizontal,
            modifier = Modifier.widthIn(min = shelfMinWidth)
        )
    }
}

@Composable
fun InteractiveToonStageBadge(
    avatar: CharacterAvatar,
    mood: ToonMood,
    speech: String?,
    size: Dp = 68.dp,
    onTapCharacter: () -> Unit
) {
    val bustH = size * 0.88f
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = Modifier
            .widthIn(min = size + 16.dp)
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
                    .widthIn(max = 148.dp)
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
                .size(width = size + 8.dp, height = bustH)
                .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
        ) {
            ParlorChairBack(
                isTurn = mood == ToonMood.HAPPY || mood == ToonMood.THINK,
                accentColor = Color(avatar.accentHex),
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
            modifier = Modifier.widthIn(min = size + 14.dp, max = size + 28.dp)
        )
    }
}
