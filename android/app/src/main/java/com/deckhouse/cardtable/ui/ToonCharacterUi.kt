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
 * Soft parlor spotlight & curved mahogany/leather armchair silhouette behind half-body
 * seated characters leaning onto the table rail (no rigid boxy frame cropping shoulders).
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

        // Ambient parlor spotlight glow around shoulders & head
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (isTurn) DeckColors.GoldAccent.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.46f),
                radius = maxOf(w, h) * 0.65f
            ),
            topLeft = Offset(-w * 0.08f, -h * 0.06f),
            size = Size(w * 1.16f, h * 1.08f)
        )

        // Arched wingback leather parlor chair behind torso
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF4F2412), Color(0xFF2B1208), Color(0xFF180904))
            ),
            topLeft = Offset(w * 0.14f, h * 0.38f),
            size = Size(w * 0.72f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.34f, w * 0.34f)
        )
        drawRoundRect(
            color = if (isTurn) DeckColors.GoldAccent.copy(alpha = 0.85f) else Color(0xFF7B4828).copy(alpha = 0.58f),
            topLeft = Offset(w * 0.14f, h * 0.38f),
            size = Size(w * 0.72f, h * 0.62f),
            cornerRadius = CornerRadius(w * 0.34f, w * 0.34f),
            style = Stroke(width = if (isTurn) 2.2f else 1.2f)
        )
    }
}

/**
 * Sleek classic Hoyle Board Games beveled mahogany-and-ivory nameplate ribbon
 * placed directly along the table rail below the character's waist/elbows.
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
    val rimColor = if (isTurn) DeckColors.GoldAccent else Color(0xFF6B3D20)
    val plateBrush = if (isTurn) {
        Brush.verticalGradient(
            listOf(Color(0xFFFFF6CC), Color(0xFFF2C85B), Color(0xFFC88F24))
        )
    } else {
        Brush.verticalGradient(
            listOf(Color(0xFFFCF4E3), Color(0xFFE9D7B3), Color(0xFFCBB080))
        )
    }

    Box(
        modifier = modifier
            .shadow(elevation = if (isTurn) 6.dp else 3.dp, shape = outerShape)
            .clip(outerShape)
            .background(Color(0xFF261209))
            .border(if (isTurn) 1.3.dp else 0.9.dp, rimColor, outerShape)
            .padding(1.5.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(innerShape)
                .background(plateBrush)
                .border(0.6.dp, Color(0xFF7B5728).copy(alpha = 0.6f), innerShape)
                .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = 1.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val pinR = 1.3f
                val pinColor = Color(0xFF6B4418).copy(alpha = 0.72f)
                drawCircle(pinColor, radius = pinR, center = Offset(2.5f, size.height * 0.5f))
                drawCircle(pinColor, radius = pinR, center = Offset(size.width - 2.5f, size.height * 0.5f))
            }
            Text(
                text = text,
                color = Color(0xFF1B1007),
                fontSize = if (compact) 8.8.sp else 9.5.sp,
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
            targetValue = -2.2f,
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
            mood == ToonMood.HAPPY -> 1.05f
            mood == ToonMood.SHOCK -> 1.03f
            isTurn -> 1.02f
            mood == ToonMood.THINK -> 0.99f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "toon_scale"
    )
    val tilt by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.THINK -> -2.5f
            ToonMood.HAPPY -> 2.2f
            ToonMood.SHOCK -> -1.8f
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
        contentAlignment = Alignment.BottomCenter,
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

            // Half-body seated proportions when leaning on table rail vs compact face badge
            val headCy = if (useSeatedPose) h * 0.35f else h * 0.46f
            val headR = if (useSeatedPose) w * 0.23f else w * 0.29f
            val eyeY = headCy - headR * 0.04f
            val leftEyeX = w * 0.5f - headR * 0.38f
            val rightEyeX = w * 0.5f + headR * 0.38f
            val outlineW = (w * 0.024f).coerceIn(1.3f, 2.8f)

            when (avatar) {
                CharacterAvatar.BYTE, CharacterAvatar.CARD_KID, CharacterAvatar.FOUJI, CharacterAvatar.KANO -> Unit

                CharacterAvatar.FELIX -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.67f
                    val torsoW = if (useSeatedPose) w * 0.78f else w * 0.72f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF111827))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(
                        color = inkOutline,
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.16f),
                        style = Stroke(outlineW)
                    )
                    // Tuxedo shirt V + red bowtie + gold cuff buttons
                    pathA.reset()
                    pathA.moveTo(w * 0.41f, torsoTop); pathA.lineTo(w * 0.59f, torsoTop); pathA.lineTo(w * 0.50f, torsoTop + h * 0.20f); pathA.close()
                    drawPath(pathA, Color(0xFFF8FAFC))
                    drawLine(Color(0xFFE11D48), Offset(w * 0.40f, torsoTop + h * 0.04f), Offset(w * 0.60f, torsoTop + h * 0.04f), strokeWidth = (w * 0.055f).coerceAtLeast(2.4f), cap = StrokeCap.Round)
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.036f, center = Offset(w * 0.5f, torsoTop + h * 0.06f))

                    // Ears
                    pathA.reset()
                    pathA.moveTo(w * 0.27f, headCy - headR * 0.22f); pathA.lineTo(w * 0.23f, headCy - headR * 1.25f); pathA.lineTo(w * 0.44f, headCy - headR * 0.75f); pathA.close()
                    pathB.reset()
                    pathB.moveTo(w * 0.73f, headCy - headR * 0.22f); pathB.lineTo(w * 0.77f, headCy - headR * 1.25f); pathB.lineTo(w * 0.56f, headCy - headR * 0.75f); pathB.close()
                    drawPath(pathA, Color(0xFF283548))
                    drawPath(pathB, Color(0xFF283548))
                    drawPath(pathA, inkOutline, style = Stroke(outlineW, join = StrokeJoin.Round))
                    drawPath(pathB, inkOutline, style = Stroke(outlineW, join = StrokeJoin.Round))

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF3E4E65), Color(0xFF232E3F)),
                            center = Offset(w * 0.44f, headCy - headR * 0.18f),
                            radius = headR * 1.15f
                        ),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    drawOval(Color(0xFFF8FAFC), topLeft = Offset(w * 0.5f - headR * 0.60f, headCy + headR * 0.02f), size = Size(headR * 1.20f, headR * 0.68f))
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(leftEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.8f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(rightEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.8f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color(0xFFFEF08A), radius = headR * 0.24f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFFFEF08A), radius = headR * 0.24f, center = Offset(rightEyeX, eyeY))
                            drawCircle(inkOutline, radius = headR * 0.11f, center = Offset(leftEyeX, eyeY))
                            drawCircle(inkOutline, radius = headR * 0.11f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK, ToonMood.IDLE -> {
                            val dx = if (mood == ToonMood.THINK) 2f else 0f
                            val dy = if (mood == ToonMood.THINK) -1.5f else 0f
                            drawCircle(Color(0xFF10B981), radius = headR * 0.21f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF10B981), radius = headR * 0.21f, center = Offset(rightEyeX, eyeY))
                            drawCircle(inkOutline, radius = headR * 0.10f, center = Offset(leftEyeX + dx, eyeY + dy))
                            drawCircle(inkOutline, radius = headR * 0.10f, center = Offset(rightEyeX + dx, eyeY + dy))
                            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
                            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
                        }
                    }
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.16f, headCy + headR * 0.20f), Offset(w * 0.34f, headCy + headR * 0.28f), strokeWidth = 1.5f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.84f, headCy + headR * 0.20f), Offset(w * 0.66f, headCy + headR * 0.28f), strokeWidth = 1.5f, cap = StrokeCap.Round)
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.SQUAWK -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.67f
                    val torsoW = if (useSeatedPose) w * 0.78f else w * 0.72f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF090D16))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    // Pirate captain gold epaulettes + brass buttons
                    drawRoundRect(DeckColors.GoldAccent, Offset(torsoX, torsoTop), Size(w * 0.14f, h * 0.06f), CornerRadius(3f))
                    drawRoundRect(DeckColors.GoldAccent, Offset(torsoX + torsoW - w * 0.14f, torsoTop), Size(w * 0.14f, h * 0.06f), CornerRadius(3f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.030f, center = Offset(w * 0.41f, torsoTop + h * 0.12f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.030f, center = Offset(w * 0.59f, torsoTop + h * 0.12f))

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C)), center = Offset(w * 0.45f, headCy - headR * 0.15f), radius = headR * 1.15f),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    // Tricorn Pirate Hat
                    drawArc(Color(0xFF0F172A), 180f, 180f, true, Offset(w * 0.5f - headR * 1.25f, headCy - headR * 1.35f), Size(headR * 2.5f, headR * 1.2f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.18f, center = Offset(w * 0.5f, headCy - headR * 0.96f))

                    drawCircle(Color.White, radius = headR * 0.30f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color.White, radius = headR * 0.30f, center = Offset(rightEyeX, eyeY))
                    if (mood == ToonMood.HAPPY) {
                        drawArc(inkOutline, 180f, 180f, false, Offset(leftEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                        drawArc(inkOutline, 180f, 180f, false, Offset(rightEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                    } else {
                        val pr = if (mood == ToonMood.SHOCK) headR * 0.09f else headR * 0.14f
                        drawCircle(inkOutline, radius = pr, center = Offset(leftEyeX, eyeY))
                        drawCircle(inkOutline, radius = pr, center = Offset(rightEyeX, eyeY))
                        drawCircle(Color.White, radius = headR * 0.05f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
                        drawCircle(Color.White, radius = headR * 0.05f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.5f - headR * 0.30f, headCy + headR * 0.18f)
                    pathA.lineTo(w * 0.5f + headR * 0.30f, headCy + headR * 0.18f)
                    pathA.lineTo(w * 0.50f, headCy + (if (mood == ToonMood.SHOCK) headR * 0.78f else headR * 0.62f))
                    pathA.close()
                    drawPath(pathA, Color(0xFFF59E0B))
                    drawPath(pathA, inkOutline, style = Stroke(outlineW * 0.75f, join = StrokeJoin.Round))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.HOOT -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.67f
                    val torsoW = if (useSeatedPose) w * 0.78f else w * 0.72f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF78350F), Color(0xFF451A03))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawRoundRect(Color(0xFFFDE68A), Offset(w * 0.43f, torsoTop), Size(w * 0.14f, h * 0.22f), CornerRadius(3f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.036f, center = Offset(w * 0.5f, torsoTop + h * 0.07f))

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFF92400E), Color(0xFF5C2807)), center = Offset(w * 0.45f, headCy - headR * 0.15f), radius = headR * 1.15f),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    drawCircle(Color(0xFFFEF3C7), radius = headR * 0.35f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color(0xFFFEF3C7), radius = headR * 0.35f, center = Offset(rightEyeX, eyeY))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.35f, center = Offset(leftEyeX, eyeY), style = Stroke(2.0f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.35f, center = Offset(rightEyeX, eyeY), style = Stroke(2.0f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.48f, eyeY), Offset(w * 0.52f, eyeY), strokeWidth = 2.0f)
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(inkOutline, 180f, 180f, false, Offset(leftEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                            drawArc(inkOutline, 180f, 180f, false, Offset(rightEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                        }
                        else -> {
                            val pr = if (mood == ToonMood.SHOCK) headR * 0.09f else headR * 0.15f
                            val dx = if (mood == ToonMood.THINK) 2f else 0f
                            val dy = if (mood == ToonMood.THINK) -1.5f else 0f
                            drawCircle(inkOutline, radius = pr, center = Offset(leftEyeX + dx, eyeY + dy))
                            drawCircle(inkOutline, radius = pr, center = Offset(rightEyeX + dx, eyeY + dy))
                            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
                            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
                        }
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.45f, headCy + headR * 0.26f); pathA.lineTo(w * 0.55f, headCy + headR * 0.26f); pathA.lineTo(w * 0.50f, headCy + headR * 0.58f); pathA.close()
                    drawPath(pathA, Color(0xFFF59E0B))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.ACE_MAVERICK -> {
                    val torsoTop = if (useSeatedPose) h * 0.53f else h * 0.66f
                    val torsoW = if (useSeatedPose) w * 0.78f else w * 0.72f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF1E40AF), Color(0xFF0F1E4A))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    // Crisp white shirt collar + sky blue tie + pocket square
                    drawRoundRect(color = Color(0xFFF8FAFC), topLeft = Offset(w * 0.43f, torsoTop + h * 0.01f), size = Size(w * 0.14f, h * 0.24f), cornerRadius = CornerRadius(w * 0.03f))
                    drawLine(color = Color(0xFF38BDF8), start = Offset(w * 0.50f, torsoTop + h * 0.02f), end = Offset(w * 0.50f, torsoTop + h * 0.23f), strokeWidth = (w * 0.052f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                    drawLine(color = DeckColors.GoldAccent, start = Offset(torsoX + torsoW * 0.20f, torsoTop + h * 0.11f), end = Offset(torsoX + torsoW * 0.30f, torsoTop + h * 0.11f), strokeWidth = 2.0f)

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFFFDEC2), Color(0xFFD99E76)), center = Offset(w * 0.45f, headCy - headR * 0.18f), radius = headR * 1.1f),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    drawArc(Color(0xFF0F172A), 175f, 190f, true, Offset(w * 0.5f - headR * 1.08f, headCy - headR * 1.15f), Size(headR * 2.16f, headR * 1.25f))
                    drawRoundRect(Color(0xFF0F172A), Offset(leftEyeX - headR * 0.38f, eyeY - headR * 0.16f), Size(headR * 0.72f, headR * 0.40f), CornerRadius(w * 0.03f))
                    drawRoundRect(Color(0xFF0F172A), Offset(rightEyeX - headR * 0.34f, eyeY - headR * 0.16f), Size(headR * 0.72f, headR * 0.40f), CornerRadius(w * 0.03f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.46f, eyeY - headR * 0.04f), Offset(w * 0.54f, eyeY - headR * 0.04f), strokeWidth = 1.8f)
                    drawLine(Color(0xFF60A5FA), Offset(leftEyeX - headR * 0.24f, eyeY - headR * 0.04f), Offset(leftEyeX + headR * 0.12f, eyeY - headR * 0.04f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF60A5FA), Offset(rightEyeX - headR * 0.12f, eyeY - headR * 0.04f), Offset(rightEyeX + headR * 0.24f, eyeY - headR * 0.04f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawHumanMouth(w, headCy, headR, mood)
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.RAJA_ROYAL -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.66f
                    val torsoW = if (useSeatedPose) w * 0.78f else w * 0.72f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFFB91C1C), Color(0xFF6B0F0F))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.5f, torsoTop + 2f), Offset(w * 0.5f, h * 0.96f), strokeWidth = 2.4f)
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.025f, center = Offset(w * 0.5f, torsoTop + h * 0.09f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.025f, center = Offset(w * 0.5f, torsoTop + h * 0.17f))

                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFE7AD7B), Color(0xFFBD7E4B)), center = Offset(w * 0.45f, headCy - headR * 0.12f), radius = headR * 1.1f),
                        radius = headR,
                        center = Offset(w * 0.5f, headCy + headR * 0.06f)
                    )
                    drawCircle(inkOutline, radius = headR, center = Offset(w * 0.5f, headCy + headR * 0.06f), style = Stroke(outlineW))
                    drawArc(Color(0xFFB45309), 175f, 190f, true, Offset(w * 0.5f - headR * 1.25f, headCy - headR * 1.25f), Size(headR * 2.50f, headR * 1.45f))
                    drawRoundRect(Color(0xFFF59E0B), Offset(w * 0.5f - headR * 1.12f, headCy - headR * 0.65f), Size(headR * 2.24f, headR * 0.30f), CornerRadius(w * 0.05f))
                    drawCircle(Color(0xFFEF4444), radius = headR * 0.15f, center = Offset(w * 0.50f, headCy - headR * 0.80f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.18f, center = Offset(w * 0.50f, headCy - headR * 0.80f), style = Stroke(1.6f))
                    drawHumanEyes(headR, eyeY, leftEyeX, rightEyeX, mood)
                    drawArc(Color(0xFF1E1B18), 0f, 180f, false, Offset(w * 0.5f - headR * 0.54f, headCy + headR * 0.25f), Size(headR * 0.54f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                    drawArc(Color(0xFF1E1B18), 0f, 180f, false, Offset(w * 0.5f, headCy + headR * 0.25f), Size(headR * 0.54f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
                }

                CharacterAvatar.ARIA_SHARK -> {
                    val torsoTop = if (useSeatedPose) h * 0.54f else h * 0.66f
                    val torsoW = if (useSeatedPose) w * 0.78f else w * 0.72f
                    val torsoX = (w - torsoW) * 0.5f
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF047857), Color(0xFF064E3B))),
                        topLeft = Offset(torsoX, torsoTop),
                        size = Size(torsoW, h - torsoTop),
                        cornerRadius = CornerRadius(w * 0.16f)
                    )
                    drawRoundRect(color = inkOutline, topLeft = Offset(torsoX, torsoTop), size = Size(torsoW, h - torsoTop), cornerRadius = CornerRadius(w * 0.16f), style = Stroke(outlineW))
                    drawArc(DeckColors.GoldAccent, 15f, 150f, false, Offset(w * 0.37f, torsoTop - h * 0.02f), Size(w * 0.26f, h * 0.12f), style = Stroke(2.2f, cap = StrokeCap.Round))

                    drawCircle(Color(0xFF1E1B2E), radius = headR * 1.18f, center = Offset(w * 0.5f, headCy - headR * 0.08f))
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFFFDFC4), Color(0xFFDDA57E)), center = Offset(w * 0.45f, headCy - headR * 0.15f), radius = headR * 1.05f),
                        radius = headR * 0.96f,
                        center = Offset(w * 0.5f, headCy)
                    )
                    drawCircle(inkOutline, radius = headR * 0.96f, center = Offset(w * 0.5f, headCy), style = Stroke(outlineW))
                    drawArc(Color(0xFF1E1B2E), 185f, 170f, true, Offset(w * 0.5f - headR * 1.02f, headCy - headR * 1.02f), Size(headR * 2.04f, headR * 1.02f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.13f, center = Offset(w * 0.5f - headR * 0.98f, headCy + headR * 0.22f))
                    drawCircle(DeckColors.GoldAccent, radius = headR * 0.13f, center = Offset(w * 0.5f + headR * 0.98f, headCy + headR * 0.22f))
                    drawHumanEyes(headR, eyeY, leftEyeX, rightEyeX, mood)
                    drawHumanMouth(w, headCy, headR, mood)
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
                alignment = Alignment.BottomCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (useSeatedPose) 0.dp else 3.dp)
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
                contentScale = if (useSeatedPose) ContentScale.Fit else ContentScale.Crop,
                alignment = if (useSeatedPose) Alignment.BottomCenter else Alignment.TopCenter,
                modifier = if (useSeatedPose) {
                    Modifier.fillMaxSize()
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
    val cardW = w * 0.14f
    val cardH = h * 0.21f
    val cy = h * 0.85f
    listOf(-18f to (w * 0.41f), 0f to (w * 0.50f), 18f to (w * 0.59f)).forEach { (deg, cx) ->
        rotate(degrees = deg, pivot = Offset(cx, cy)) {
            drawRoundRect(
                color = Color(0xFFFFFDF8),
                topLeft = Offset(cx - cardW * 0.5f, cy - cardH * 0.5f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(cx - cardW * 0.5f, cy - cardH * 0.5f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3f, 3f),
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
    mood: ToonMood
) {
    val ink = Color(0xFF0F172A)
    when (mood) {
        ToonMood.HAPPY -> {
            drawArc(ink, 180f, 180f, false, Offset(leftEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.6f, cap = StrokeCap.Round))
            drawArc(ink, 180f, 180f, false, Offset(rightEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.6f, cap = StrokeCap.Round))
        }
        ToonMood.SHOCK -> {
            drawCircle(Color.White, radius = headR * 0.26f, center = Offset(leftEyeX, eyeY))
            drawCircle(Color.White, radius = headR * 0.26f, center = Offset(rightEyeX, eyeY))
            drawCircle(ink, radius = headR * 0.12f, center = Offset(leftEyeX, eyeY))
            drawCircle(ink, radius = headR * 0.12f, center = Offset(rightEyeX, eyeY))
        }
        ToonMood.THINK, ToonMood.IDLE -> {
            val dx = if (mood == ToonMood.THINK) 1.5f else 0f
            val dy = if (mood == ToonMood.THINK) -1.5f else 0f
            drawCircle(Color.White, radius = headR * 0.23f, center = Offset(leftEyeX, eyeY))
            drawCircle(Color.White, radius = headR * 0.23f, center = Offset(rightEyeX, eyeY))
            drawCircle(ink, radius = headR * 0.14f, center = Offset(leftEyeX + dx, eyeY + dy))
            drawCircle(ink, radius = headR * 0.14f, center = Offset(rightEyeX + dx, eyeY + dy))
            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(leftEyeX - 1.2f, eyeY - 1.2f))
            drawCircle(Color.White, radius = headR * 0.05f, center = Offset(rightEyeX - 1.2f, eyeY - 1.2f))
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
    modifier: Modifier = Modifier
) {
    val stackCount = cardCount.coerceIn(0, 3)
    if (stackCount == 0) return
    Box(
        modifier = modifier.size(width = 22.dp, height = 20.dp),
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
                    .offset(x = (i * 4.dp))
                    .rotate(angle)
                    .size(width = 11.dp, height = 16.dp)
                    .background(Color(0xFFF5EFE2), RoundedCornerShape(2.5.dp))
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
    avatarSize: Dp = 84.dp,
    onTapCharacter: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // 80–100dp half-body player leaning cleanly onto the bottom-left parlor rail
    val bustSize = avatarSize.coerceAtLeast(70.dp)
    val cleanName = playerName.trim().ifBlank { "Player" }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = modifier
            .widthIn(min = bustSize + 10.dp, max = (bustSize + 30.dp).coerceAtLeast(116.dp))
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
                    .widthIn(max = 116.dp)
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

        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.size(width = bustSize + 12.dp, height = bustSize)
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

        HoyleNameplatePlaque(
            text = cleanName,
            isTurn = isTurn,
            compact = bustSize < 78.dp,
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
    avatarSize: Dp = 80.dp,
    compactHorizontal: Boolean = false,
    speechAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    modifier: Modifier = Modifier
) {
    // 72–96dp half-body rival leaning onto the parlor rail; clean full name on ribbon + stat pill beside shoulder
    val bustSize = avatarSize.coerceAtLeast(if (compactHorizontal) 68.dp else 76.dp)
    val cleanName = displayName.substringBefore(" · ").trim().ifBlank { avatar.displayName }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = modifier.widthIn(min = bustSize + 14.dp, max = (bustSize + 44.dp).coerceAtLeast(122.dp))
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
                    .widthIn(max = 112.dp)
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

        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.size(width = bustSize + 20.dp, height = bustSize)
        ) {
            ParlorChairBack(
                isTurn = isTurn,
                accentColor = Color(avatar.accentHex),
                modifier = Modifier
                    .size(width = bustSize + 8.dp, height = bustSize)
                    .align(Alignment.BottomCenter)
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

            // Compact status pill & mini cards resting beside shoulder without stealing nameplate space
            if (statLabel.isNotBlank() || cardCount > 0) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(bottom = 3.dp)
                ) {
                    if (statLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (isTurn) DeckColors.GoldAccent else Color(0xFF0E291F).copy(alpha = 0.94f),
                            border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.85f))
                        ) {
                            Text(
                                text = statLabel,
                                color = if (isTurn) DeckColors.InkDark else DeckColors.GoldAccent,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (cardCount > 0) {
                        MiniCardBackFan(cardCount = cardCount)
                    }
                }
            }
        }

        HoyleNameplatePlaque(
            text = cleanName,
            isTurn = isTurn,
            compact = compactHorizontal,
            modifier = Modifier.fillMaxWidth()
        )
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
            modifier = Modifier.size(width = size + 10.dp, height = size)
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
            modifier = Modifier.fillMaxWidth()
        )
    }
}
