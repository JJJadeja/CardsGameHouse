package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 60fps Sequential Board Spotlight overlay (zero duplicate popup cards):
 * 1) Rotating golden sunburst rays + 4-point star sparkles centered on the REAL combo line
 * 2) Curved crimson-gold ribbon banner (+ optional golden ×N star crest on multi-combo finale)
 * 3) Pop-in "+PTS ★" pill with firework burst rays
 * 4) Glowing quadratic-Bezier comet trail flying directly into the scorer's live score pill
 * 5) Impact shockwave ring + starburst flash directly on the score pill
 *
 * Strictly non-blocking (no pointerInput) so gameplay stays responsive.
 */
@Composable
fun ComboBurstOverlay(
    progress: Float,
    ribbonTitle: String,
    starBadgeText: String?,
    actorLabel: String,
    pointsEarned: Int,
    accentColor: Color,
    isPlayerScore: Boolean,
    centerOffset: Offset,
    targetOffset: Offset,
    safeTopY: Float = 0f,
    isMultiplierFinale: Boolean = false,
    stepBadge: String? = null,
    showScorePill: Boolean = true,
    pillTextOverride: String? = null,
    belowOffsetDp: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    val p = progress.coerceIn(0f, 1f)
    if (p >= 1f || pointsEarned <= 0) return

    val density = LocalDensity.current

    // Keep ribbon cleanly below top header/scoreboard if the combo line is near the top edge
    val ribbonHeightPx = with(density) { (if (isMultiplierFinale) 86.dp else 54.dp).toPx() }
    val preferAboveOffset = with(density) { (if (isMultiplierFinale) 76.dp else 56.dp).toPx() }
    val placeRibbonBelow = centerOffset.y - preferAboveOffset - ribbonHeightPx * 0.5f < safeTopY
    val ribbonCenterY = if (placeRibbonBelow) {
        centerOffset.y + with(density) { belowOffsetDp.toPx() }
    } else {
        centerOffset.y - preferAboveOffset
    }

    val sunburstAlpha = when {
        p < 0.14f -> p / 0.14f
        p < 0.48f -> 1f
        p < 0.68f -> ((0.68f - p) / 0.20f).coerceIn(0f, 1f)
        else -> 0f
    }
    val ribbonAlpha = when {
        p < 0.08f -> p / 0.08f
        p < 0.72f -> 1f
        else -> ((1f - p) / 0.28f).coerceIn(0f, 1f)
    }
    val ribbonScale = when {
        p < 0.18f -> 0.55f + 0.45f * easeOutBack((p / 0.18f).coerceIn(0f, 1f))
        else -> 1f
    }

    // "+PTS ★" pill pops at the combo line, then curves along a sparkling comet arc to the score pill
    val pillStart = Offset(
        x = centerOffset.x,
        y = if (placeRibbonBelow) ribbonCenterY + with(density) { 26.dp.toPx() }
        else ribbonCenterY - with(density) { (if (isMultiplierFinale) 40.dp else 30.dp).toPx() }
    )
    val curveDir = if (targetOffset.x >= pillStart.x) 1f else -1f
    val controlPt = Offset(
        x = (if (curveDir > 0f) max(pillStart.x, targetOffset.x) else min(pillStart.x, targetOffset.x)) +
            curveDir * with(density) { 74.dp.toPx() },
        y = (pillStart.y + targetOffset.y) * 0.48f - with(density) { 16.dp.toPx() }
    )
    val flightT = ((p - 0.40f) / 0.34f).coerceIn(0f, 1f)
    val easedFlightT = easeInOutCubic(flightT)
    val pillPos = if (p < 0.40f) pillStart else quadBezier(pillStart, controlPt, targetOffset, easedFlightT)
    val pillAlpha = when {
        p < 0.16f -> 0f
        p < 0.24f -> (p - 0.16f) / 0.08f
        p < 0.74f -> 1f
        p < 0.80f -> ((0.80f - p) / 0.06f).coerceIn(0f, 1f)
        else -> 0f
    }
    val pillScale = when {
        p < 0.16f -> 0.5f
        p < 0.28f -> 0.65f + 0.45f * easeOutBack(((p - 0.16f) / 0.12f).coerceIn(0f, 1f))
        p > 0.40f -> 1.04f - 0.24f * flightT
        else -> 1.02f
    }

    val impactT = ((p - 0.73f) / 0.27f).coerceIn(0f, 1f)

    Box(modifier = modifier.fillMaxSize()) {
        // 1) GPU Canvas: radial sunburst rays, sparkles, firework burst, comet trail, impact shockwave
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (sunburstAlpha > 0f) {
                val rayCount = if (isMultiplierFinale) 18 else 12
                val baseOuter = if (isMultiplierFinale) 142.dp.toPx() else 96.dp.toPx()
                val outerR = baseOuter + 32.dp.toPx() * min(1f, p * 2.8f)
                rotate(degrees = p * 38f, pivot = centerOffset) {
                    val path = Path()
                    for (i in 0 until rayCount) {
                        val baseAngle = (i * (360f / rayCount)) * (PI / 180.0)
                        val spread = if (i % 2 == 0) 0.11 else 0.06
                        val x1 = centerOffset.x + cos(baseAngle - spread).toFloat() * outerR
                        val y1 = centerOffset.y + sin(baseAngle - spread).toFloat() * outerR
                        val x2 = centerOffset.x + cos(baseAngle + spread).toFloat() * outerR
                        val y2 = centerOffset.y + sin(baseAngle + spread).toFloat() * outerR
                        path.reset()
                        path.moveTo(centerOffset.x, centerOffset.y)
                        path.lineTo(x1, y1)
                        path.lineTo(x2, y2)
                        path.close()
                        val rayColor = if (i % 2 == 0) DeckColors.GoldAccent else accentColor
                        drawPath(
                            path = path,
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    rayColor.copy(alpha = sunburstAlpha * if (isMultiplierFinale) 0.62f else 0.44f),
                                    rayColor.copy(alpha = sunburstAlpha * 0.16f),
                                    Color.Transparent
                                ),
                                center = centerOffset,
                                radius = outerR
                            )
                        )
                    }
                }
            }

            // Bursting 4-point star sparkles around the actual winning combo line
            if (p in 0.04f..0.68f) {
                val sparkT = ((p - 0.04f) / 0.64f).coerceIn(0f, 1f)
                val sparkAlpha = (1f - sparkT * sparkT).coerceIn(0f, 1f)
                val starCount = if (isMultiplierFinale) 22 else 14
                for (i in 0 until starCount) {
                    val angle = (i * 137.508) * (PI / 180.0)
                    val speed = 0.55f + (i % 5) * 0.16f
                    val dist = (28.dp.toPx() + (if (isMultiplierFinale) 130.dp.toPx() else 92.dp.toPx()) * sparkT * speed)
                    val sx = centerOffset.x + cos(angle).toFloat() * dist
                    val sy = centerOffset.y + sin(angle).toFloat() * dist
                    val r = (3.2.dp.toPx() + (i % 3) * 1.9.dp.toPx()) * (1f - sparkT * 0.45f)
                    drawFourPointStar(
                        center = Offset(sx, sy),
                        outerRadius = r,
                        color = if (i % 3 == 0) Color.White.copy(alpha = sparkAlpha)
                        else accentColor.copy(alpha = sparkAlpha * 0.95f)
                    )
                }
            }

            // Firework rays right when the "+PTS ★" pill pops
            if (showScorePill && p in 0.18f..0.44f) {
                val fwT = ((p - 0.18f) / 0.26f).coerceIn(0f, 1f)
                val fwAlpha = (1f - fwT).coerceIn(0f, 1f)
                for (i in 0 until 12) {
                    val angle = (i * (360f / 12f) + 15f) * (PI / 180.0)
                    val inner = 16.dp.toPx() + 38.dp.toPx() * fwT
                    val outer = inner + 18.dp.toPx() * (1f - fwT * 0.5f)
                    drawLine(
                        color = (if (i % 2 == 0) Color(0xFFFFF4C2) else DeckColors.GoldAccent).copy(alpha = fwAlpha * 0.9f),
                        start = Offset(pillStart.x + cos(angle).toFloat() * inner, pillStart.y + sin(angle).toFloat() * inner),
                        end = Offset(pillStart.x + cos(angle).toFloat() * outer, pillStart.y + sin(angle).toFloat() * outer),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Sparkling golden comet arc flying straight into the scorer's live score pill
            if (showScorePill && flightT > 0.01f && p < 0.85f) {
                val trailFade = if (p > 0.72f) ((0.85f - p) / 0.13f).coerceIn(0f, 1f) else 1f
                val segments = 20
                val headT = easedFlightT
                val tailStartT = (headT - 0.44f).coerceAtLeast(0f)
                for (s in 0 until segments) {
                    val t0 = tailStartT + (headT - tailStartT) * (s.toFloat() / segments)
                    val t1 = tailStartT + (headT - tailStartT) * ((s + 1).toFloat() / segments)
                    val pt0 = quadBezier(pillStart, controlPt, targetOffset, t0)
                    val pt1 = quadBezier(pillStart, controlPt, targetOffset, t1)
                    val frac = (s + 1).toFloat() / segments
                    drawLine(
                        color = DeckColors.GoldAccent.copy(alpha = trailFade * frac * 0.58f),
                        start = pt0,
                        end = pt1,
                        strokeWidth = (1.8.dp.toPx() + 8.dp.toPx() * frac),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = trailFade * frac * 0.94f),
                        start = pt0,
                        end = pt1,
                        strokeWidth = (0.9.dp.toPx() + 2.8.dp.toPx() * frac),
                        cap = StrokeCap.Round
                    )
                }
                for (k in 0 until 5) {
                    val kt = (headT - k * 0.07f).coerceAtLeast(0f)
                    if (kt > 0.01f) {
                        val kp = quadBezier(pillStart, controlPt, targetOffset, kt)
                        val jx = sin((k * 4.3 + p * 20.0)).toFloat() * 7.dp.toPx()
                        val jy = cos((k * 5.7 + p * 16.0)).toFloat() * 7.dp.toPx()
                        drawFourPointStar(
                            center = Offset(kp.x + jx, kp.y + jy),
                            outerRadius = (4.2.dp.toPx() - k * 0.5.dp.toPx()).coerceAtLeast(1.8.dp.toPx()),
                            color = Color(0xFFFFF8DC).copy(alpha = trailFade * (1f - k * 0.16f))
                        )
                    }
                }
            }

            // Impact shockwave burst on the scorer's live score pill
            if (showScorePill && impactT > 0f) {
                val impAlpha = (1f - impactT * impactT).coerceIn(0f, 1f)
                val coreR = 24.dp.toPx() + 24.dp.toPx() * (1f - impactT)
                val ringR = 12.dp.toPx() + (if (isMultiplierFinale) 68.dp.toPx() else 52.dp.toPx()) * easeOutCubic(impactT)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = impAlpha * 0.92f),
                            DeckColors.GoldAccent.copy(alpha = impAlpha * 0.65f),
                            Color.Transparent
                        ),
                        center = targetOffset,
                        radius = coreR
                    ),
                    center = targetOffset,
                    radius = coreR
                )
                drawCircle(
                    color = DeckColors.GoldAccent.copy(alpha = impAlpha * 0.95f),
                    center = targetOffset,
                    radius = ringR,
                    style = Stroke(width = (3.2.dp.toPx() * (1f - impactT * 0.65f)).coerceAtLeast(1f))
                )
                for (i in 0 until 14) {
                    val angle = (i * (360f / 14f)) * (PI / 180.0)
                    val len0 = 7.dp.toPx() + 18.dp.toPx() * impactT
                    val len1 = len0 + 18.dp.toPx() * (1f - impactT * 0.45f)
                    drawLine(
                        color = (if (i % 2 == 0) Color.White else DeckColors.GoldAccent).copy(alpha = impAlpha * 0.9f),
                        start = Offset(targetOffset.x + cos(angle).toFloat() * len0, targetOffset.y + sin(angle).toFloat() * len0),
                        end = Offset(targetOffset.x + cos(angle).toFloat() * len1, targetOffset.y + sin(angle).toFloat() * len1),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 2) Curved crimson-gold ribbon banner (no duplicate cards blocking the real board!)
        val bannerW = if (isMultiplierFinale) 186.dp else 168.dp
        val bannerH = if (isMultiplierFinale) 86.dp else 54.dp
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .zIndex(4f)
                .size(width = bannerW, height = bannerH)
                .offset {
                    IntOffset(
                        (centerOffset.x - with(density) { bannerW.toPx() * 0.5f }).roundToInt(),
                        (ribbonCenterY - with(density) { bannerH.toPx() * 0.5f }).roundToInt()
                    )
                }
                .graphicsLayer {
                    alpha = ribbonAlpha
                    scaleX = ribbonScale
                    scaleY = ribbonScale
                }
        ) {
            val ribH = if (isMultiplierFinale) 52.dp else 46.dp
            Canvas(modifier = Modifier.size(width = bannerW - 4.dp, height = ribH)) {
                val w = size.width
                val h = size.height
                val leftTail = Path().apply {
                    moveTo(w * 0.04f, h * 0.28f)
                    lineTo(w * 0.24f, h * 0.20f)
                    lineTo(w * 0.24f, h * 0.72f)
                    lineTo(w * 0.04f, h * 0.80f)
                    lineTo(w * 0.11f, h * 0.54f)
                    close()
                }
                drawPath(leftTail, Color(0xFF7F1D1D))
                drawPath(leftTail, DeckColors.GoldAccent, style = Stroke(width = 1.5.dp.toPx()))
                val rightTail = Path().apply {
                    moveTo(w * 0.96f, h * 0.28f)
                    lineTo(w * 0.76f, h * 0.20f)
                    lineTo(w * 0.76f, h * 0.72f)
                    lineTo(w * 0.96f, h * 0.80f)
                    lineTo(w * 0.89f, h * 0.54f)
                    close()
                }
                drawPath(rightTail, Color(0xFF7F1D1D))
                drawPath(rightTail, DeckColors.GoldAccent, style = Stroke(width = 1.5.dp.toPx()))
                val front = Path().apply {
                    moveTo(w * 0.14f, h * 0.22f)
                    quadraticTo(w * 0.50f, -h * 0.02f, w * 0.86f, h * 0.22f)
                    lineTo(w * 0.84f, h * 0.72f)
                    quadraticTo(w * 0.50f, h * 0.48f, w * 0.16f, h * 0.72f)
                    close()
                }
                drawPath(
                    front,
                    Brush.verticalGradient(
                        listOf(Color(0xFFEF4444), Color(0xFFB91C1C), Color(0xFF7F1D1D))
                    )
                )
                drawPath(front, DeckColors.GoldAccent, style = Stroke(width = 1.9.dp.toPx()))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = if (isMultiplierFinale) 11.dp else 9.dp)
            ) {
                Text(
                    text = ribbonTitle,
                    color = Color(0xFFFFF8DC),
                    fontSize = if (ribbonTitle.length > 8) 11.5.sp else 13.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
            }

            // Tiny step/actor micro-tag tucked cleanly on the bottom rim of the ribbon
            if (!isMultiplierFinale) {
                val tagText = if (!stepBadge.isNullOrBlank()) "$actorLabel · $stepBadge" else actorLabel
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isPlayerScore) Color(0xFF064E3B) else Color(0xFF451A03),
                    border = BorderStroke(0.9.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 30.dp)
                ) {
                    Text(
                        text = tagText,
                        color = Color(0xFFFFF8E6),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }

            // Shiny golden 8-point star crest on multi-combo ×N finale!
            if (isMultiplierFinale && !starBadgeText.isNullOrBlank()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(top = 31.dp)
                        .size(52.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawBurstStarBadge(
                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                            outerRadius = size.minDimension * 0.48f,
                            innerRadius = size.minDimension * 0.34f
                        )
                    }
                    Text(
                        text = starBadgeText,
                        color = Color(0xFF451A03),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }
        }

        // 3) Flying "+PTS ★" gold-rimmed score pill curving directly into the scorer's live score pill
        if (showScorePill && pillAlpha > 0.01f) {
            val pw = if ((pillTextOverride?.length ?: 0) > 5) 108.dp else 92.dp
            val ph = 30.dp
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .zIndex(8f)
                    .size(width = pw, height = ph)
                    .offset {
                        IntOffset(
                            (pillPos.x - with(density) { pw.toPx() * 0.5f }).roundToInt(),
                            (pillPos.y - with(density) { ph.toPx() * 0.5f }).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                    }
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0F1D32).copy(alpha = 0.96f),
                    border = BorderStroke(1.8.dp, DeckColors.GoldAccent),
                    modifier = Modifier.shadow(10.dp, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp)
                    ) {
                        Text(
                            text = pillTextOverride ?: "+$pointsEarned",
                            color = Color(0xFFFFF8DC),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        Text(
                            text = "★",
                            color = DeckColors.GoldAccent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawFourPointStar(center: Offset, outerRadius: Float, color: Color) {
    val inner = outerRadius * 0.28f
    val path = Path().apply {
        moveTo(center.x, center.y - outerRadius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + outerRadius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + outerRadius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - outerRadius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawBurstStarBadge(center: Offset, outerRadius: Float, innerRadius: Float) {
    val points = 8
    val path = Path()
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val angle = (i * (180.0 / points) - 90.0) * (PI / 180.0)
        val x = center.x + cos(angle).toFloat() * r
        val y = center.y + sin(angle).toFloat() * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path = path,
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFD97706)),
            center = Offset(center.x, center.y - outerRadius * 0.15f),
            radius = outerRadius * 1.15f
        )
    )
    drawPath(path = path, color = Color(0xFFFFF8DC), style = Stroke(width = 1.6.dp.toPx()))
}

private fun quadBezier(p0: Offset, p1: Offset, p2: Offset, t: Float): Offset {
    val u = 1f - t
    return Offset(
        x = u * u * p0.x + 2f * u * t * p1.x + t * t * p2.x,
        y = u * u * p0.y + 2f * u * t * p1.y + t * t * p2.y
    )
}

private fun easeOutCubic(t: Float): Float {
    val f = 1f - t
    return 1f - f * f * f
}

private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f

private fun easeOutBack(t: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}
