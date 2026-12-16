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

        // Arched wingback leather parlor chair behind torso with plush tuft highlight & brass studs
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF5A2A15), Color(0xFF311509), Color(0xFF160803))
            ),
            topLeft = Offset(w * 0.13f, h * 0.36f),
            size = Size(w * 0.74f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.35f, w * 0.35f)
        )
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF7B3B1E).copy(alpha = 0.55f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.54f),
                radius = w * 0.35f
            ),
            topLeft = Offset(w * 0.18f, h * 0.42f),
            size = Size(w * 0.64f, h * 0.52f),
            cornerRadius = CornerRadius(w * 0.30f, w * 0.30f)
        )
        drawRoundRect(
            color = if (isTurn) DeckColors.GoldAccent.copy(alpha = 0.90f) else Color(0xFF8C5630).copy(alpha = 0.65f),
            topLeft = Offset(w * 0.13f, h * 0.36f),
            size = Size(w * 0.74f, h * 0.64f),
            cornerRadius = CornerRadius(w * 0.35f, w * 0.35f),
            style = Stroke(width = if (isTurn) 2.2f else 1.3f)
        )
        // Brass upholstery studs along upper chair curve
        val studColor = if (isTurn) DeckColors.GoldAccent else Color(0xFFD6A85A).copy(alpha = 0.75f)
        drawCircle(studColor, radius = 1.6f, center = Offset(w * 0.22f, h * 0.54f))
        drawCircle(studColor, radius = 1.6f, center = Offset(w * 0.78f, h * 0.54f))
        drawCircle(studColor, radius = 1.6f, center = Offset(w * 0.30f, h * 0.42f))
        drawCircle(studColor, radius = 1.6f, center = Offset(w * 0.70f, h * 0.42f))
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
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.08f), Size(headR * 0.44f, headR * 0.24f), style = Stroke(2.8f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.08f), Size(headR * 0.44f, headR * 0.24f), style = Stroke(2.8f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color(0xFFFEF08A), radius = headR * 0.25f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFFFEF08A), radius = headR * 0.25f, center = Offset(rightEyeX, eyeY))
                            drawCircle(inkOutline, radius = headR * 0.11f, center = Offset(leftEyeX, eyeY))
                            drawCircle(inkOutline, radius = headR * 0.11f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK, ToonMood.IDLE -> {
                            val dx = if (mood == ToonMood.THINK) 2f else 0f
                            val dy = if (mood == ToonMood.THINK) -1.5f else 0f
                            drawOval(Color(0xFF10B981), topLeft = Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.19f), size = Size(headR * 0.44f, headR * 0.38f))
                            drawOval(Color(0xFF10B981), topLeft = Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.19f), size = Size(headR * 0.44f, headR * 0.38f))
                            drawOval(inkOutline, topLeft = Offset(leftEyeX - headR * 0.09f + dx, eyeY - headR * 0.14f + dy), size = Size(headR * 0.18f, headR * 0.28f))
                            drawOval(inkOutline, topLeft = Offset(rightEyeX - headR * 0.09f + dx, eyeY - headR * 0.14f + dy), size = Size(headR * 0.18f, headR * 0.28f))
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(leftEyeX - 1.5f, eyeY - 1.8f))
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(rightEyeX - 1.5f, eyeY - 1.8f))
                        }
                    }
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.16f, headCy + headR * 0.18f), Offset(w * 0.34f, headCy + headR * 0.26f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.17f, headCy + headR * 0.34f), Offset(w * 0.35f, headCy + headR * 0.34f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.84f, headCy + headR * 0.18f), Offset(w * 0.66f, headCy + headR * 0.26f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawLine(Color(0xFFE2E8F0), Offset(w * 0.83f, headCy + headR * 0.34f), Offset(w * 0.65f, headCy + headR * 0.34f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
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

                    if (mood == ToonMood.HAPPY) {
                        drawArc(inkOutline, 180f, 180f, false, Offset(leftEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                        drawArc(inkOutline, 180f, 180f, false, Offset(rightEyeX - headR * 0.17f, eyeY - headR * 0.08f), Size(headR * 0.34f, headR * 0.22f), style = Stroke(2.4f, cap = StrokeCap.Round))
                    } else {
                        val pr = if (mood == ToonMood.SHOCK) headR * 0.10f else headR * 0.15f
                        drawCircle(inkOutline, radius = pr, center = Offset(leftEyeX, eyeY))
                        drawCircle(inkOutline, radius = pr, center = Offset(rightEyeX, eyeY))
                        drawCircle(Color.White, radius = headR * 0.055f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
                        drawCircle(Color.White, radius = headR * 0.055f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.5f - headR * 0.30f, headCy + headR * 0.16f)
                    pathA.lineTo(w * 0.5f + headR * 0.30f, headCy + headR * 0.16f)
                    pathA.lineTo(w * 0.50f, headCy + (if (mood == ToonMood.SHOCK) headR * 0.78f else headR * 0.62f))
                    pathA.close()
                    drawPath(pathA, Brush.verticalGradient(listOf(Color(0xFFFBBF24), Color(0xFFD97706))))
                    drawPath(pathA, inkOutline, style = Stroke(outlineW * 0.75f, join = StrokeJoin.Round))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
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
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(leftEyeX - 1.5f, eyeY - 1.5f))
                            drawCircle(Color.White, radius = headR * 0.055f, center = Offset(rightEyeX - 1.5f, eyeY - 1.5f))
                        }
                    }
                    pathA.reset()
                    pathA.moveTo(w * 0.45f, headCy + headR * 0.26f); pathA.lineTo(w * 0.55f, headCy + headR * 0.26f); pathA.lineTo(w * 0.50f, headCy + headR * 0.60f); pathA.close()
                    drawPath(pathA, Color(0xFFF59E0B))
                    drawPath(pathA, inkOutline, style = Stroke(1.0f, join = StrokeJoin.Round))
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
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
                    drawLine(Color(0xFF93C5FD).copy(alpha = 0.85f), Offset(leftEyeX - headR * 0.28f, eyeY - headR * 0.08f), Offset(leftEyeX + headR * 0.10f, eyeY + headR * 0.14f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF93C5FD).copy(alpha = 0.85f), Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.08f), Offset(rightEyeX + headR * 0.16f, eyeY + headR * 0.14f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    // Subtle nose shadow + confident smile
                    drawLine(Color(0xFFC2825A), Offset(w * 0.5f, eyeY + headR * 0.18f), Offset(w * 0.5f - headR * 0.06f, headCy + headR * 0.26f), strokeWidth = 1.4f, cap = StrokeCap.Round)
                    drawHumanMouth(w, headCy, headR, mood)
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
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
                    drawHumanEyes(headR, eyeY + headR * 0.04f, leftEyeX, rightEyeX, mood, browColor = Color(0xFF1C1917))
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
                    if (useSeatedPose) drawHeldMiniCardFan(w, h)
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
                    drawHumanEyes(headR, eyeY, leftEyeX, rightEyeX, mood, browColor = Color(0xFF1E1B2E))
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
    val cardW = w * 0.15f
    val cardH = h * 0.22f
    val cy = h * 0.85f
    val spots = listOf(
        Triple(-18f, w * 0.40f, Color(0xFFC81E2B)),
        Triple(0f, w * 0.50f, Color(0xFF0F172A)),
        Triple(18f, w * 0.60f, Color(0xFFC81E2B))
    )
    spots.forEach { (deg, cx, pipColor) ->
        rotate(degrees = deg, pivot = Offset(cx, cy)) {
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFFFFEFA), Color(0xFFF3E6CE))),
                topLeft = Offset(cx - cardW * 0.5f, cy - cardH * 0.5f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3.5f, 3.5f)
            )
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(cx - cardW * 0.5f, cy - cardH * 0.5f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(3.5f, 3.5f),
                style = Stroke(1.3f)
            )
            drawCircle(
                color = pipColor,
                radius = cardW * 0.16f,
                center = Offset(cx - cardW * 0.22f, cy - cardH * 0.24f)
            )
            drawCircle(
                color = pipColor.copy(alpha = 0.85f),
                radius = cardW * 0.20f,
                center = Offset(cx, cy + cardH * 0.04f)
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
    browColor: Color = Color(0xFF1C1917)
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

    when (mood) {
        ToonMood.HAPPY -> {
            drawArc(ink, 180f, 180f, false, Offset(leftEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.4f, cap = StrokeCap.Round))
            drawArc(ink, 180f, 180f, false, Offset(rightEyeX - headR * 0.20f, eyeY - headR * 0.08f), Size(headR * 0.40f, headR * 0.24f), style = Stroke(2.4f, cap = StrokeCap.Round))
        }
        ToonMood.SHOCK -> {
            drawOval(Color.White, topLeft = Offset(leftEyeX - headR * 0.24f, eyeY - headR * 0.20f), size = Size(headR * 0.48f, headR * 0.40f))
            drawOval(Color.White, topLeft = Offset(rightEyeX - headR * 0.24f, eyeY - headR * 0.20f), size = Size(headR * 0.48f, headR * 0.40f))
            drawCircle(ink, radius = headR * 0.11f, center = Offset(leftEyeX, eyeY))
            drawCircle(ink, radius = headR * 0.11f, center = Offset(rightEyeX, eyeY))
        }
        ToonMood.THINK, ToonMood.IDLE -> {
            val dx = if (mood == ToonMood.THINK) 1.5f else 0f
            val dy = if (mood == ToonMood.THINK) -1.2f else 0f
            // Almond-shaped sclera + shaded iris + upper eyelid crease
            drawOval(Color(0xFFFFFBF7), topLeft = Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.14f), size = Size(headR * 0.44f, headR * 0.28f))
            drawOval(Color(0xFFFFFBF7), topLeft = Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.14f), size = Size(headR * 0.44f, headR * 0.28f))
            drawCircle(Color(0xFF292524), radius = headR * 0.13f, center = Offset(leftEyeX + dx, eyeY + dy))
            drawCircle(Color(0xFF292524), radius = headR * 0.13f, center = Offset(rightEyeX + dx, eyeY + dy))
            drawArc(ink, 195f, 150f, false, Offset(leftEyeX - headR * 0.22f, eyeY - headR * 0.14f), Size(headR * 0.44f, headR * 0.26f), style = Stroke(1.8f, cap = StrokeCap.Round))
            drawArc(ink, 195f, 150f, false, Offset(rightEyeX - headR * 0.22f, eyeY - headR * 0.14f), Size(headR * 0.44f, headR * 0.26f), style = Stroke(1.8f, cap = StrokeCap.Round))
            drawCircle(Color.White, radius = headR * 0.045f, center = Offset(leftEyeX - 1.2f, eyeY - 1.2f))
            drawCircle(Color.White, radius = headR * 0.045f, center = Offset(rightEyeX - 1.2f, eyeY - 1.2f))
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
                    .offset(x = (i * 4).dp)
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
    val isCompactPhoneLandscape = LocalConfiguration.current.screenHeightDp < 480
    val bustSize = if (isCompactPhoneLandscape) avatarSize.coerceIn(56.dp, 64.dp) else avatarSize.coerceAtLeast(70.dp)
    val cleanName = playerName.trim().ifBlank { "Player" }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .widthIn(min = bustSize + 10.dp, max = (bustSize + 30.dp).coerceAtLeast(108.dp))
            .clickable(onClick = onTapCharacter)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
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

        // Speech bubble floats above character without pushing down the felt table or hand dock
        AnimatedVisibility(
            visible = !speech.isNullOrBlank(),
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = if (isCompactPhoneLandscape) (-16).dp else (-20).dp)
                .zIndex(6f)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = DeckColors.IvoryCard.copy(alpha = 0.96f),
                border = BorderStroke(1.2.dp, DeckColors.GoldAccent),
                shadowElevation = 4.dp,
                modifier = Modifier.widthIn(max = 114.dp)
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
    val isCompactPhoneLandscape = LocalConfiguration.current.screenHeightDp < 480
    val bustSize = if (isCompactPhoneLandscape) {
        avatarSize.coerceIn(50.dp, 58.dp)
    } else {
        avatarSize.coerceAtLeast(if (compactHorizontal) 68.dp else 76.dp)
    }
    val cleanName = displayName.substringBefore(" · ").trim().ifBlank { avatar.displayName }

    val bubbleAlign = when (speechAlignment) {
        Alignment.Start -> Alignment.TopStart
        Alignment.End -> Alignment.TopEnd
        else -> Alignment.TopCenter
    }

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier.widthIn(min = bustSize + 14.dp, max = (bustSize + 44.dp).coerceAtLeast(112.dp))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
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
                compact = compactHorizontal || isCompactPhoneLandscape,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Speech bubble floats cleanly over rival seat without inflating table seat height
        AnimatedVisibility(
            visible = !speech.isNullOrBlank(),
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(bubbleAlign)
                .offset(y = if (isCompactPhoneLandscape) (-14).dp else (-18).dp)
                .zIndex(6f)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = DeckColors.IvoryCard,
                border = BorderStroke(1.dp, DeckColors.GoldAccent),
                shadowElevation = 3.dp,
                modifier = Modifier.widthIn(max = 110.dp)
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
