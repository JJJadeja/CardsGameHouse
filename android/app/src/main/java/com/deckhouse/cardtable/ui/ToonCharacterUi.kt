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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun ToonCharacterHead(
    avatar: CharacterAvatar,
    mood: ToonMood,
    isTurn: Boolean,
    accentColor: Color,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "toon_breathe")
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -3.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe_y"
    )

    val scale by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.HAPPY -> 1.10f
            ToonMood.SHOCK -> 1.07f
            ToonMood.THINK -> 0.98f
            ToonMood.IDLE -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "toon_scale"
    )
    val tilt by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.THINK -> -5f
            ToonMood.HAPPY -> 4f
            ToonMood.SHOCK -> -3.5f
            ToonMood.IDLE -> 0f
        },
        animationSpec = tween(220),
        label = "toon_tilt"
    )
    val glowColor by animateColorAsState(
        targetValue = when {
            mood == ToonMood.SHOCK -> Color(0xFFFB7185)
            mood == ToonMood.HAPPY -> DeckColors.GoldAccent
            isTurn -> DeckColors.GoldAccent
            else -> accentColor.copy(alpha = 0.65f)
        },
        animationSpec = tween(250),
        label = "toon_glow"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = tilt
                translationY = breathe
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            // Soft felt contact shadow beneath character bust
            drawOval(
                color = Color.Black.copy(alpha = 0.42f),
                topLeft = Offset(w * 0.16f, h * 0.85f),
                size = Size(w * 0.68f, h * 0.13f)
            )

            // Radiant studio halo backdrop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowColor.copy(alpha = if (isTurn || mood != ToonMood.IDLE) 0.46f else 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.50f),
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = Offset(w * 0.5f, h * 0.50f)
            )

            // Subtle crisp turn-halo ring
            drawCircle(
                color = glowColor.copy(alpha = if (isTurn) 0.92f else 0.36f),
                radius = w * 0.46f,
                center = Offset(w * 0.5f, h * 0.50f),
                style = Stroke(width = (w * if (isTurn) 0.042f else 0.028f).coerceAtLeast(1.8f))
            )

            val eyeY = h * 0.46f
            val leftEyeX = w * 0.38f
            val rightEyeX = w * 0.62f

            when (avatar) {
                CharacterAvatar.BYTE -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B))),
                        topLeft = Offset(w * 0.20f, h * 0.72f),
                        size = Size(w * 0.60f, h * 0.22f),
                        cornerRadius = CornerRadius(w * 0.14f)
                    )
                    drawLine(
                        color = Color(0xFF38BDF8),
                        start = Offset(w * 0.36f, h * 0.82f),
                        end = Offset(w * 0.64f, h * 0.82f),
                        strokeWidth = w * 0.035f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = DeckColors.GoldAccent,
                        start = Offset(w * 0.5f, h * 0.06f),
                        end = Offset(w * 0.5f, h * 0.19f),
                        strokeWidth = (w * 0.045f).coerceAtLeast(2.2f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = glowColor, radius = w * 0.065f, center = Offset(w * 0.5f, h * 0.06f))
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF64748B), Color(0xFF334155))),
                        topLeft = Offset(w * 0.18f, h * 0.18f),
                        size = Size(w * 0.64f, h * 0.56f),
                        cornerRadius = CornerRadius(w * 0.17f)
                    )
                    drawRoundRect(
                        color = Color(0xFF09111E),
                        topLeft = Offset(w * 0.24f, h * 0.28f),
                        size = Size(w * 0.52f, h * 0.34f),
                        cornerRadius = CornerRadius(w * 0.10f)
                    )
                    val ledColor = when (mood) {
                        ToonMood.SHOCK -> Color(0xFFFB7185)
                        ToonMood.HAPPY -> Color(0xFFFDE047)
                        ToonMood.THINK -> Color(0xFFA7F3D0)
                        ToonMood.IDLE -> Color(0xFF38BDF8)
                    }
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(ledColor, 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.06f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                            drawArc(ledColor, 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.06f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawLine(ledColor, Offset(leftEyeX, h * 0.36f), Offset(leftEyeX, h * 0.50f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                            drawLine(ledColor, Offset(rightEyeX, h * 0.36f), Offset(rightEyeX, h * 0.50f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                        }
                        ToonMood.THINK -> {
                            drawCircle(ledColor, radius = w * 0.04f, center = Offset(w * 0.36f, h * 0.44f))
                            drawCircle(ledColor, radius = w * 0.04f, center = Offset(w * 0.50f, h * 0.44f))
                            drawCircle(ledColor, radius = w * 0.04f, center = Offset(w * 0.64f, h * 0.44f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(ledColor, radius = w * 0.055f, center = Offset(leftEyeX, h * 0.44f))
                            drawCircle(ledColor, radius = w * 0.055f, center = Offset(rightEyeX, h * 0.44f))
                        }
                    }
                }

                CharacterAvatar.FELIX -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF374151), Color(0xFF111827))),
                        topLeft = Offset(w * 0.21f, h * 0.72f),
                        size = Size(w * 0.58f, h * 0.22f),
                        cornerRadius = CornerRadius(w * 0.14f)
                    )
                    drawLine(
                        color = Color(0xFFF43F5E),
                        start = Offset(w * 0.34f, h * 0.76f),
                        end = Offset(w * 0.66f, h * 0.76f),
                        strokeWidth = (w * 0.055f).coerceAtLeast(2.5f),
                        cap = StrokeCap.Round
                    )
                    drawCircle(color = DeckColors.GoldAccent, radius = w * 0.052f, center = Offset(w * 0.5f, h * 0.80f))

                    val leftEar = Path().apply {
                        moveTo(w * 0.22f, h * 0.36f)
                        lineTo(w * 0.20f, h * 0.10f)
                        lineTo(w * 0.42f, h * 0.24f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(w * 0.78f, h * 0.36f)
                        lineTo(w * 0.80f, h * 0.10f)
                        lineTo(w * 0.58f, h * 0.24f)
                        close()
                    }
                    drawPath(leftEar, Color(0xFF273244))
                    drawPath(rightEar, Color(0xFF273244))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF3B495E), Color(0xFF1F2937)),
                            center = Offset(w * 0.44f, h * 0.42f),
                            radius = w * 0.34f
                        ),
                        radius = w * 0.31f,
                        center = Offset(w * 0.5f, h * 0.50f)
                    )
                    drawOval(Color(0xFFF8FAFC), topLeft = Offset(w * 0.31f, h * 0.49f), size = Size(w * 0.38f, h * 0.24f))
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3.2f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3.2f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color(0xFFFEF08A), radius = w * 0.08f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFFFEF08A), radius = w * 0.08f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK -> {
                            drawCircle(Color(0xFF10B981), radius = w * 0.06f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF10B981), radius = w * 0.06f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.028f, center = Offset(leftEyeX + 2f, eyeY - 2f))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.028f, center = Offset(rightEyeX + 2f, eyeY - 2f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(Color(0xFF10B981), radius = w * 0.06f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF10B981), radius = w * 0.06f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(rightEyeX, eyeY))
                        }
                    }
                    drawLine(Color(0xFFCBD5E1), Offset(w * 0.15f, h * 0.56f), Offset(w * 0.30f, h * 0.58f), strokeWidth = 1.8f)
                    drawLine(Color(0xFFCBD5E1), Offset(w * 0.85f, h * 0.56f), Offset(w * 0.70f, h * 0.58f), strokeWidth = 1.8f)
                }

                CharacterAvatar.SQUAWK -> {
                    drawRoundRect(
                        color = Color(0xFF0F172A),
                        topLeft = Offset(w * 0.21f, h * 0.72f),
                        size = Size(w * 0.58f, h * 0.22f),
                        cornerRadius = CornerRadius(w * 0.14f)
                    )
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.035f, center = Offset(w * 0.42f, h * 0.82f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.035f, center = Offset(w * 0.58f, h * 0.82f))

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFEF4444), Color(0xFFB91C1C)),
                            center = Offset(w * 0.45f, h * 0.44f),
                            radius = w * 0.34f
                        ),
                        radius = w * 0.31f,
                        center = Offset(w * 0.5f, h * 0.50f)
                    )
                    drawArc(Color(0xFF0F172A), 180f, 180f, true, Offset(w * 0.15f, h * 0.10f), Size(w * 0.70f, h * 0.40f))
                    drawCircle(Color(0xFFFDE047), radius = w * 0.052f, center = Offset(w * 0.5f, h * 0.22f))
                    drawCircle(Color.White, radius = w * 0.092f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color.White, radius = w * 0.092f, center = Offset(rightEyeX, eyeY))
                    if (mood == ToonMood.HAPPY) {
                        drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(leftEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                        drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(rightEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                    } else {
                        val pr = if (mood == ToonMood.SHOCK) w * 0.025f else w * 0.042f
                        drawCircle(Color(0xFF0F172A), radius = pr, center = Offset(leftEyeX, eyeY))
                        drawCircle(Color(0xFF0F172A), radius = pr, center = Offset(rightEyeX, eyeY))
                    }
                    val beak = Path().apply {
                        moveTo(w * 0.42f, h * 0.56f)
                        lineTo(w * 0.58f, h * 0.56f)
                        lineTo(w * 0.50f, if (mood == ToonMood.SHOCK) h * 0.73f else h * 0.68f)
                        close()
                    }
                    drawPath(beak, Color(0xFFF59E0B))
                }

                CharacterAvatar.HOOT -> {
                    drawRoundRect(
                        color = Color(0xFF451A03),
                        topLeft = Offset(w * 0.20f, h * 0.72f),
                        size = Size(w * 0.60f, h * 0.22f),
                        cornerRadius = CornerRadius(w * 0.14f)
                    )
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.042f, center = Offset(w * 0.5f, h * 0.79f))

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF92400E), Color(0xFF5C2807)),
                            center = Offset(w * 0.44f, h * 0.43f),
                            radius = w * 0.34f
                        ),
                        radius = w * 0.32f,
                        center = Offset(w * 0.5f, h * 0.50f)
                    )
                    drawCircle(Color(0xFFFEF3C7), radius = w * 0.11f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color(0xFFFEF3C7), radius = w * 0.11f, center = Offset(rightEyeX, eyeY))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.11f, center = Offset(leftEyeX, eyeY), style = Stroke(2.4f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.11f, center = Offset(rightEyeX, eyeY), style = Stroke(2.4f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.49f, eyeY), Offset(w * 0.51f, eyeY), strokeWidth = 2.4f)
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(leftEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(rightEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.025f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.025f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.044f, center = Offset(leftEyeX + 2f, eyeY - 2f))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.044f, center = Offset(rightEyeX + 2f, eyeY - 2f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.046f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.046f, center = Offset(rightEyeX, eyeY))
                        }
                    }
                    val beak = Path().apply {
                        moveTo(w * 0.44f, h * 0.58f)
                        lineTo(w * 0.56f, h * 0.58f)
                        lineTo(w * 0.50f, h * 0.68f)
                        close()
                    }
                    drawPath(beak, Color(0xFFF59E0B))
                }

                CharacterAvatar.CARD_KID -> {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(Color(0xFF15803D), Color(0xFF0F5132))),
                        topLeft = Offset(w * 0.20f, h * 0.72f),
                        size = Size(w * 0.60f, h * 0.23f),
                        cornerRadius = CornerRadius(w * 0.15f)
                    )
                    drawRoundRect(
                        color = Color(0xFFFAF8F2),
                        topLeft = Offset(w * 0.42f, h * 0.72f),
                        size = Size(w * 0.16f, h * 0.21f),
                        cornerRadius = CornerRadius(w * 0.04f)
                    )
                    drawLine(
                        color = DeckColors.GoldAccent,
                        start = Offset(w * 0.35f, h * 0.72f),
                        end = Offset(w * 0.50f, h * 0.88f),
                        strokeWidth = (w * 0.03f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = DeckColors.GoldAccent,
                        start = Offset(w * 0.65f, h * 0.72f),
                        end = Offset(w * 0.50f, h * 0.88f),
                        strokeWidth = (w * 0.03f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFFDE2C4), Color(0xFFEDBC8A)),
                            center = Offset(w * 0.44f, h * 0.42f),
                            radius = w * 0.33f
                        ),
                        radius = w * 0.30f,
                        center = Offset(w * 0.5f, h * 0.48f)
                    )
                    drawCircle(Color(0xFFFCA5A5).copy(alpha = 0.45f), radius = w * 0.055f, center = Offset(w * 0.31f, h * 0.54f))
                    drawCircle(Color(0xFFFCA5A5).copy(alpha = 0.45f), radius = w * 0.055f, center = Offset(w * 0.69f, h * 0.54f))
                    drawArc(Color(0xFF1E293B), 180f, 180f, true, Offset(w * 0.18f, h * 0.12f), Size(w * 0.64f, h * 0.44f))
                    drawRoundRect(
                        color = DeckColors.GoldAccent,
                        topLeft = Offset(w * 0.18f, h * 0.30f),
                        size = Size(w * 0.64f, h * 0.065f),
                        cornerRadius = CornerRadius(w * 0.04f)
                    )

                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color.White, radius = w * 0.08f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color.White, radius = w * 0.08f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.038f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.038f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.044f, center = Offset(leftEyeX + 1.5f, eyeY - 2f))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.044f, center = Offset(rightEyeX + 1.5f, eyeY - 2f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.044f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.044f, center = Offset(rightEyeX, eyeY))
                        }
                    }
                    when (mood) {
                        ToonMood.HAPPY -> drawArc(Color(0xFF7F1D1D), 0f, 180f, true, Offset(w * 0.39f, h * 0.56f), Size(w * 0.22f, h * 0.13f))
                        ToonMood.SHOCK -> drawCircle(Color(0xFF7F1D1D), radius = w * 0.06f, center = Offset(w * 0.5f, h * 0.64f))
                        ToonMood.THINK -> {
                            val path = Path().apply {
                                moveTo(w * 0.42f, h * 0.62f)
                                lineTo(w * 0.58f, h * 0.59f)
                            }
                            drawPath(path, color = Color(0xFF0F172A), style = Stroke(2.8f, cap = StrokeCap.Round))
                        }
                        ToonMood.IDLE -> drawArc(Color(0xFF0F172A), 15f, 150f, false, Offset(w * 0.41f, h * 0.55f), Size(w * 0.18f, h * 0.09f), style = Stroke(2.6f, cap = StrokeCap.Round))
                    }
                }
            }
        }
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
                2 -> if (i == 0) -10f else 10f
                else -> (i - 1) * 12f
            }
            Box(
                modifier = Modifier
                    .offset(x = (i * 5).dp)
                    .rotate(angle)
                    .size(width = 12.dp, height = 17.dp)
                    .background(Color(0xFF0F5132), RoundedCornerShape(3.dp))
                    .border(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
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
    avatarSize: Dp = 42.dp,
    compactHorizontal: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
    ) {
        AnimatedVisibility(visible = !speech.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = DeckColors.IvoryCard,
                border = BorderStroke(1.dp, DeckColors.GoldAccent),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = speech.orEmpty(),
                    color = DeckColors.InkDark,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        if (compactHorizontal) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ToonCharacterHead(
                    avatar = avatar,
                    mood = mood,
                    isTurn = isTurn,
                    accentColor = if (isTurn) DeckColors.GoldAccent else Color(avatar.accentHex),
                    size = avatarSize
                )
                MiniCardBackFan(cardCount = cardCount)
            }
        } else {
            Box(contentAlignment = Alignment.BottomEnd) {
                ToonCharacterHead(
                    avatar = avatar,
                    mood = mood,
                    isTurn = isTurn,
                    accentColor = if (isTurn) DeckColors.GoldAccent else Color(avatar.accentHex),
                    size = avatarSize
                )
                if (cardCount > 0) {
                    MiniCardBackFan(
                        cardCount = cardCount,
                        modifier = Modifier.offset(x = 8.dp, y = (-2).dp)
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isTurn) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.58f),
            border = BorderStroke(
                0.8.dp,
                if (isTurn) Color(0xFFFFF8D6) else DeckColors.GoldAccent.copy(alpha = 0.35f)
            )
        ) {
            Text(
                text = "$displayName · $statLabel",
                color = if (isTurn) DeckColors.InkDark else Color.White.copy(alpha = 0.92f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun InteractiveToonStageBadge(
    avatar: CharacterAvatar,
    mood: ToonMood,
    speech: String?,
    size: Dp = 76.dp,
    onTapCharacter: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onTapCharacter)
    ) {
        if (!speech.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = DeckColors.IvoryCard,
                border = BorderStroke(1.dp, DeckColors.GoldAccent),
                shadowElevation = 4.dp,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Text(
                    text = speech,
                    color = DeckColors.InkDark,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        ToonCharacterHead(
            avatar = avatar,
            mood = mood,
            isTurn = mood == ToonMood.HAPPY || mood == ToonMood.THINK,
            accentColor = Color(avatar.accentHex),
            size = size
        )
    }
}
