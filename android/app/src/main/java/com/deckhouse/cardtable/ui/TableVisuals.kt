package com.deckhouse.cardtable.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.zIndex
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.FeltTheme
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import com.deckhouse.cardtable.ui.theme.DeckColors

/**
 * Generates collision-free keys per card instance (handles 2-deck games while staying stable across reorders/plays).
 */
internal fun stableCardKeys(cards: List<PlayingCard>): List<String> {
    val counts = HashMap<String, Int>(cards.size)
    return cards.map { c ->
        val seen = (counts[c.id] ?: 0) + 1
        counts[c.id] = seen
        "${c.id}#$seen"
    }
}

/**
 * Luxury PC Hollyboard-style mahogany wood rail, stitched padded leather armrest cushion,
 * chandelier-lit recessed felt surface, and brass corner brackets.
 */
@Composable
internal fun ClubhouseTableContainer(
    feltTheme: FeltTheme,
    isLandscape: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    val isCompactPhoneLandscape = isLandscape && LocalConfiguration.current.screenHeightDp < 480
    val feltBase = Color(feltTheme.hex)
    val feltCenterGlow = remember(feltTheme) {
        Color(
            red = (feltBase.red + 0.10f).coerceAtMost(1f),
            green = (feltBase.green + 0.14f).coerceAtMost(1f),
            blue = (feltBase.blue + 0.09f).coerceAtMost(1f),
            alpha = 1f
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val roomBg = Brush.radialGradient(
                    colors = listOf(Color(0xFF28160C), Color(0xFF100A07), Color(0xFF040706)),
                    center = Offset(size.width * 0.5f, size.height * 0.44f),
                    radius = size.maxDimension * 0.85f
                )
                onDrawBehind {
                    drawRect(roomBg)
                }
            }
            .safeDrawingPadding()
            .padding(if (isLandscape) 6.dp else 5.dp)
    ) {
        // Sculpted 3D Mahogany Desk Frame + Beveled Brass Corner Brackets
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(28.dp))
                .drawWithCache {
                    val woodBrush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF7D4829),
                            DeckColors.WoodHighlight,
                            DeckColors.WoodMahogany,
                            DeckColors.WoodDeep,
                            Color(0xFF1D0D06)
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height)
                    )
                    val grainLight = Color(0xFFFFE4B5).copy(alpha = 0.045f)
                    val grainDark = Color.Black.copy(alpha = 0.14f)
                    onDrawBehind {
                        drawRect(woodBrush)
                        var gx = 10f
                        while (gx < size.width) {
                            drawLine(grainLight, Offset(gx, 0f), Offset(gx + 22f, size.height), strokeWidth = 1.8f)
                            drawLine(grainDark, Offset(gx + 8f, 0f), Offset(gx + 30f, size.height), strokeWidth = 1.2f)
                            gx += 28f
                        }
                        // Inner beveled specular rim on wood
                        drawRoundRect(
                            color = Color(0xFFFFE8BE).copy(alpha = 0.22f),
                            topLeft = Offset(2f, 2f),
                            size = Size(size.width - 4f, size.height - 4f),
                            cornerRadius = CornerRadius(26.dp.toPx(), 26.dp.toPx()),
                            style = Stroke(width = 2f)
                        )
                        // 4 Beveled Brass Corner Plates + Domed Studs
                        val w = size.width
                        val h = size.height
                        val plateSize = 26f
                        val corners = listOf(
                            Offset(0f, 0f) to Offset(12f, 12f),
                            Offset(w - plateSize, 0f) to Offset(w - 12f, 12f),
                            Offset(0f, h - plateSize) to Offset(12f, h - 12f),
                            Offset(w - plateSize, h - plateSize) to Offset(w - 12f, h - 12f)
                        )
                        corners.forEach { (platePos, stud) ->
                            drawRoundRect(
                                brush = Brush.linearGradient(listOf(DeckColors.GoldAccent.copy(alpha = 0.35f), DeckColors.GoldDark.copy(alpha = 0.22f))),
                                topLeft = platePos,
                                size = Size(plateSize, plateSize),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                            drawCircle(Color(0xFF1A0D06), radius = 5.4f, center = stud)
                            drawCircle(DeckColors.GoldDark, radius = 4.6f, center = stud)
                            drawCircle(DeckColors.GoldAccent, radius = 2.6f, center = stud - Offset(0.7f, 0.7f))
                        }
                    }
                }
                .padding(if (isLandscape) 8.dp else 7.dp)
        ) {
            // Padded Espresso/Black Stitched Leather Armrest Cushion Ring
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .drawWithCache {
                        val leatherBrush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF2B1C16), Color(0xFF170E0A), Color(0xFF120B08))
                        )
                        val stitchEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        onDrawBehind {
                            drawRect(leatherBrush)
                            drawRoundRect(
                                color = DeckColors.GoldAccent.copy(alpha = 0.42f),
                                topLeft = Offset(3.5f, 3.5f),
                                size = Size(size.width - 7f, size.height - 7f),
                                cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                                style = Stroke(width = 1.2f, pathEffect = stitchEffect)
                            )
                        }
                    }
                    .padding(if (isLandscape) 5.dp else 4.5.dp)
            ) {
                // Recessed Felt Playing Surface with Inner Shadow + Chandelier Pool + Casino Gold Racetrack
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.5.dp, Color(0xFF0A0503), RoundedCornerShape(18.dp))
                        .drawWithCache {
                            val feltGradient = Brush.radialGradient(
                                colors = listOf(feltCenterGlow, feltBase, DeckColors.DeepBg),
                                center = Offset(size.width * 0.5f, size.height * 0.46f),
                                radius = size.maxDimension * 0.64f
                            )
                            val chandelierGlow = Brush.radialGradient(
                                colors = listOf(Color(0x28FFF3C4), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.45f),
                                radius = size.minDimension * 0.48f
                            )
                            val weaveColor = Color.White.copy(alpha = 0.024f)
                            val w = size.width
                            val h = size.height
                            val insetX = w * 0.055f
                            val insetY = h * 0.105f
                            val trackW = (w - insetX * 2f).coerceAtLeast(40f)
                            val trackH = (h - insetY * 2f).coerceAtLeast(40f)
                            val corner = minOf(trackW, trackH) * 0.44f
                            onDrawBehind {
                                drawRect(feltGradient)
                                drawRect(chandelierGlow)

                                // Subtle diagonal baize weave
                                var wx = -h
                                while (wx < w + h) {
                                    drawLine(weaveColor, Offset(wx, 0f), Offset(wx + h, h), strokeWidth = 1.0f)
                                    wx += 20f
                                }

                                // Recessed inner cushion shadow around edge of felt
                                drawRoundRect(
                                    color = Color.Black.copy(alpha = 0.36f),
                                    topLeft = Offset(0f, 0f),
                                    size = Size(w, h),
                                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                                    style = Stroke(width = 16f)
                                )

                                // Double-line Gold Casino Racetrack
                                drawRoundRect(
                                    color = Color.Black.copy(alpha = 0.25f),
                                    topLeft = Offset(insetX - 2f, insetY - 2f),
                                    size = Size(trackW + 4f, trackH + 4f),
                                    cornerRadius = CornerRadius(corner, corner),
                                    style = Stroke(width = 6f)
                                )
                                drawRoundRect(
                                    color = DeckColors.GoldAccent.copy(alpha = 0.42f),
                                    topLeft = Offset(insetX, insetY),
                                    size = Size(trackW, trackH),
                                    cornerRadius = CornerRadius(corner, corner),
                                    style = Stroke(width = 2.0f)
                                )
                                drawRoundRect(
                                    color = DeckColors.GoldAccent.copy(alpha = 0.18f),
                                    topLeft = Offset(insetX + 6f, insetY + 6f),
                                    size = Size((trackW - 12f).coerceAtLeast(20f), (trackH - 12f).coerceAtLeast(20f)),
                                    cornerRadius = CornerRadius((corner - 5f).coerceAtLeast(8f), (corner - 5f).coerceAtLeast(8f)),
                                    style = Stroke(width = 1.0f)
                                )

                                // Center table brass compass emblem
                                val crestR = minOf(trackW, trackH) * 0.14f
                                val cCenter = Offset(w * 0.5f, h * 0.48f)
                                drawCircle(DeckColors.GoldAccent.copy(alpha = 0.08f), radius = crestR, center = cCenter, style = Stroke(1.6f))
                                drawCircle(DeckColors.GoldAccent.copy(alpha = 0.05f), radius = crestR * 0.75f, center = cCenter, style = Stroke(1.0f))
                            }
                        }
                        .padding(if (isCompactPhoneLandscape) 4.dp else if (isLandscape) 8.dp else 7.dp),
                    content = content
                )
            }
        }
    }
}

internal data class RivalSeatPartition(
    val leftSeat: Int?,
    val topSeats: List<Int>,
    val rightSeat: Int?
)

/**
 * Distributes rival seat indices around the outer table perimeter:
 * - Solo (1P): no rival seats
 * - 2P: rival sits across top rim (North)
 * - 3P Landscape: West + East flanking framed felt so center felt gets full height
 * - 4P+ Landscape: West (seat 1), North (2..n-2), East (n-1)
 * - Portrait: all rivals along North rail
 */
internal fun partitionRivalSeats(
    totalPlayers: Int,
    isLandscape: Boolean
): RivalSeatPartition {
    if (totalPlayers <= 1) return RivalSeatPartition(null, emptyList(), null)
    if (totalPlayers == 2) return RivalSeatPartition(null, listOf(1), null)
    if (!isLandscape) return RivalSeatPartition(null, (1 until totalPlayers).toList(), null)
    if (totalPlayers == 3) {
        return RivalSeatPartition(leftSeat = 1, topSeats = emptyList(), rightSeat = 2)
    }
    return RivalSeatPartition(
        leftSeat = 1,
        topSeats = (2 until (totalPlayers - 1)).toList(),
        rightSeat = totalPlayers - 1
    )
}

/**
 * Classic Hoyle-inspired parlor card room:
 * Outer screen is dark mahogany wainscot parlor where half-body characters sit/lean along the rail;
 * Center is a framed mahogany + brass + stitched leather + chandelier-lit green felt card table.
 */
@Composable
internal fun HoyleParlorTableLayout(
    feltTheme: FeltTheme,
    isLandscape: Boolean,
    headerContent: @Composable RowScope.() -> Unit,
    topAlertContent: (@Composable () -> Unit)? = null,
    topSeatsContent: (@Composable () -> Unit)? = null,
    leftSeatContent: (@Composable () -> Unit)? = null,
    rightSeatContent: (@Composable () -> Unit)? = null,
    playerSeatContent: (@Composable () -> Unit)? = null,
    bottomDockContent: (@Composable () -> Unit)? = null,
    feltContent: @Composable BoxScope.() -> Unit
) {
    val isCompactPhoneLandscape = isLandscape && LocalConfiguration.current.screenHeightDp < 480

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val roomBg = Brush.radialGradient(
                    colors = listOf(Color(0xFF331B0F), Color(0xFF190D07), Color(0xFF090503)),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.maxDimension * 0.88f
                )
                val wainscotLine = Color(0xFFFFD89B).copy(alpha = 0.032f)
                val wainscotShadow = Color.Black.copy(alpha = 0.22f)
                onDrawBehind {
                    drawRect(roomBg)
                    var px = 18f
                    while (px < size.width) {
                        drawLine(wainscotShadow, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2f)
                        drawLine(wainscotLine, Offset(px + 2f, 0f), Offset(px + 2f, size.height), strokeWidth = 1f)
                        px += 54f
                    }
                }
            }
            .safeDrawingPadding()
            .padding(horizontal = if (isLandscape) 6.dp else 5.dp, vertical = if (isCompactPhoneLandscape) 2.dp else 3.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(4f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = headerContent
            )

            if (topAlertContent != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(4f)
                        .padding(top = 1.dp)
                ) {
                    topAlertContent()
                }
            }

            // Middle Parlor Arena: Left Rail Seat + (North Rail Seats + Framed Center Card Table) + Right Rail Seat
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = if (isCompactPhoneLandscape) 0.dp else 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leftSeatContent != null) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .zIndex(2f)
                            .offset(x = 6.dp)
                            .padding(end = 2.dp)
                    ) {
                        leftSeatContent()
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (topSeatsContent != null) {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(2f)
                                .offset(y = if (isCompactPhoneLandscape) 12.dp else 8.dp)
                        ) {
                            topSeatsContent()
                        }
                    }

                    FramedCenterCardTable(
                        feltTheme = feltTheme,
                        isLandscape = isLandscape,
                        isCompactPhoneLandscape = isCompactPhoneLandscape,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .heightIn(min = if (isCompactPhoneLandscape) 126.dp else 170.dp)
                            .zIndex(1f),
                        content = feltContent
                    )
                }

                if (rightSeatContent != null) {
                    Box(
                        contentAlignment = Alignment.CenterEnd,
                        modifier = Modifier
                            .zIndex(2f)
                            .offset(x = (-6).dp)
                            .padding(start = 2.dp)
                    ) {
                        rightSeatContent()
                    }
                }
            }

            if (playerSeatContent != null || bottomDockContent != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(3f)
                        .padding(top = if (isCompactPhoneLandscape) 1.dp else 2.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (playerSeatContent != null) {
                        Box(
                            contentAlignment = Alignment.BottomStart,
                            modifier = Modifier.offset(y = if (isCompactPhoneLandscape) (-2).dp else (-5).dp)
                        ) {
                            playerSeatContent()
                        }
                    }
                    if (bottomDockContent != null) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            bottomDockContent()
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FramedCenterCardTable(
    feltTheme: FeltTheme,
    isLandscape: Boolean,
    isCompactPhoneLandscape: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val feltBase = Color(feltTheme.hex)
    val feltCenterGlow = remember(feltTheme) {
        Color(
            red = (feltBase.red + 0.11f).coerceAtMost(1f),
            green = (feltBase.green + 0.15f).coerceAtMost(1f),
            blue = (feltBase.blue + 0.10f).coerceAtMost(1f),
            alpha = 1f
        )
    }

    // Outer Sculpted Mahogany Desk Frame + Brass Corner Studs
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (isCompactPhoneLandscape) 18.dp else 22.dp))
            .drawWithCache {
                val woodBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF834C2B),
                        DeckColors.WoodHighlight,
                        DeckColors.WoodMahogany,
                        DeckColors.WoodDeep,
                        Color(0xFF1D0D06)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
                val grainLight = Color(0xFFFFE4B5).copy(alpha = 0.05f)
                val grainDark = Color.Black.copy(alpha = 0.15f)
                onDrawBehind {
                    drawRect(woodBrush)
                    var gx = 10f
                    while (gx < size.width) {
                        drawLine(grainLight, Offset(gx, 0f), Offset(gx + 20f, size.height), strokeWidth = 1.6f)
                        drawLine(grainDark, Offset(gx + 8f, 0f), Offset(gx + 28f, size.height), strokeWidth = 1.1f)
                        gx += 28f
                    }
                    drawRoundRect(
                        color = Color(0xFFFFE8BE).copy(alpha = 0.24f),
                        topLeft = Offset(1.5f, 1.5f),
                        size = Size(size.width - 3f, size.height - 3f),
                        cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx()),
                        style = Stroke(width = 1.8f)
                    )
                    val w = size.width
                    val h = size.height
                    val plateSize = 20f
                    val corners = listOf(
                        Offset(0f, 0f) to Offset(10f, 10f),
                        Offset(w - plateSize, 0f) to Offset(w - 10f, 10f),
                        Offset(0f, h - plateSize) to Offset(10f, h - 10f),
                        Offset(w - plateSize, h - plateSize) to Offset(w - 10f, h - 10f)
                    )
                    corners.forEach { (platePos, stud) ->
                        drawRoundRect(
                            brush = Brush.linearGradient(listOf(DeckColors.GoldAccent.copy(alpha = 0.38f), DeckColors.GoldDark.copy(alpha = 0.24f))),
                            topLeft = platePos,
                            size = Size(plateSize, plateSize),
                            cornerRadius = CornerRadius(7f, 7f)
                        )
                        drawCircle(Color(0xFF1A0D06), radius = 4.6f, center = stud)
                        drawCircle(DeckColors.GoldDark, radius = 3.8f, center = stud)
                        drawCircle(DeckColors.GoldAccent, radius = 2.0f, center = stud - Offset(0.6f, 0.6f))
                    }
                }
            }
            .padding(if (isCompactPhoneLandscape) 4.dp else if (isLandscape) 6.dp else 6.5.dp)
    ) {
        // Stitched Leather Cushion Ring
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(if (isCompactPhoneLandscape) 15.dp else 17.dp))
                .drawWithCache {
                    val leatherBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF2D1D16), Color(0xFF170E0A), Color(0xFF120B08))
                    )
                    val stitchEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
                    onDrawBehind {
                        drawRect(leatherBrush)
                        drawRoundRect(
                            color = DeckColors.GoldAccent.copy(alpha = 0.44f),
                            topLeft = Offset(3f, 3f),
                            size = Size(size.width - 6f, size.height - 6f),
                            cornerRadius = CornerRadius(15.dp.toPx(), 15.dp.toPx()),
                            style = Stroke(width = 1.1f, pathEffect = stitchEffect)
                        )
                    }
                }
                .padding(if (isCompactPhoneLandscape) 2.5.dp else if (isLandscape) 4.dp else 4.5.dp)
        ) {
            // Recessed Chandelier-Lit Felt Playing Surface + Casino Gold Racetrack
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.4.dp, Color(0xFF0A0503), RoundedCornerShape(14.dp))
                    .drawWithCache {
                        val feltGradient = Brush.radialGradient(
                            colors = listOf(feltCenterGlow, feltBase, DeckColors.DeepBg),
                            center = Offset(size.width * 0.5f, size.height * 0.46f),
                            radius = size.maxDimension * 0.68f
                        )
                        val chandelierGlow = Brush.radialGradient(
                            colors = listOf(Color(0x28FFF3C4), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.45f),
                            radius = size.minDimension * 0.52f
                        )
                        val weaveColor = Color.White.copy(alpha = 0.025f)
                        val w = size.width
                        val h = size.height
                        val insetX = w * 0.045f
                        val insetY = h * 0.075f
                        val trackW = (w - insetX * 2f).coerceAtLeast(36f)
                        val trackH = (h - insetY * 2f).coerceAtLeast(36f)
                        val corner = minOf(trackW, trackH) * 0.36f
                        onDrawBehind {
                            drawRect(feltGradient)
                            drawRect(chandelierGlow)

                            var wx = -h
                            while (wx < w + h) {
                                drawLine(weaveColor, Offset(wx, 0f), Offset(wx + h, h), strokeWidth = 1.0f)
                                wx += 18f
                            }

                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.34f),
                                topLeft = Offset(0f, 0f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                style = Stroke(width = 14f)
                            )

                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.24f),
                                topLeft = Offset(insetX - 2f, insetY - 2f),
                                size = Size(trackW + 4f, trackH + 4f),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 5f)
                            )
                            drawRoundRect(
                                color = DeckColors.GoldAccent.copy(alpha = 0.44f),
                                topLeft = Offset(insetX, insetY),
                                size = Size(trackW, trackH),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 1.8f)
                            )
                            drawRoundRect(
                                color = DeckColors.GoldAccent.copy(alpha = 0.18f),
                                topLeft = Offset(insetX + 5f, insetY + 5f),
                                size = Size((trackW - 10f).coerceAtLeast(18f), (trackH - 10f).coerceAtLeast(18f)),
                                cornerRadius = CornerRadius((corner - 4f).coerceAtLeast(6f), (corner - 4f).coerceAtLeast(6f)),
                                style = Stroke(width = 0.9f)
                            )

                            val crestR = minOf(trackW, trackH) * 0.14f
                            val cCenter = Offset(w * 0.5f, h * 0.50f)
                            drawCircle(DeckColors.GoldAccent.copy(alpha = 0.08f), radius = crestR, center = cCenter, style = Stroke(1.4f))
                            drawCircle(DeckColors.GoldAccent.copy(alpha = 0.05f), radius = crestR * 0.72f, center = cCenter, style = Stroke(0.9f))
                        }
                    }
                    .padding(if (isLandscape) 6.dp else 7.dp),
                content = content
            )
        }
    }
}

internal fun directionalEntryOffset(seatIndex: Int, totalSeats: Int): Pair<Float, Float> {
    if (seatIndex == 0) return 0f to 58f
    if (totalSeats <= 2) return 0f to -58f
    val half = totalSeats / 2f
    return when {
        seatIndex < half -> -64f to -14f
        seatIndex.toFloat() == half -> 0f to -58f
        else -> 64f to -14f
    }
}

@Composable
internal fun SmoothTrickCard(
    card: PlayingCard,
    isCompactTrick: Boolean = false,
    seatLabel: String? = null,
    entryOffsetX: Float = 0f,
    entryOffsetY: Float = -42f,
    isLatest: Boolean = false,
    modifier: Modifier = Modifier
) {
    val offsetX = remember(card.id) { Animatable(entryOffsetX) }
    val offsetY = remember(card.id) { Animatable(entryOffsetY) }
    val popScale = remember(card.id) { Animatable(0.84f) }
    val popAlpha = remember(card.id) { Animatable(0.25f) }
    LaunchedEffect(card.id) {
        offsetX.animateTo(0f, tween(durationMillis = 400, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        offsetY.animateTo(0f, tween(durationMillis = 400, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        popAlpha.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.graphicsLayer {
            translationX = offsetX.value
            translationY = offsetY.value
            scaleX = popScale.value
            scaleY = popScale.value
            alpha = popAlpha.value
        }
    ) {
        Box(
            modifier = if (isLatest) {
                Modifier
                    .border(2.dp, DeckColors.GoldAccent, RoundedCornerShape(11.dp))
                    .padding(1.5.dp)
            } else {
                Modifier
            }
        ) {
            OriginalPlayingCardView(
                card = card,
                isPlayable = true,
                isCompactTrick = isCompactTrick
            )
        }
        if (!seatLabel.isNullOrBlank()) {
            Text(
                text = seatLabel,
                color = if (isLatest) DeckColors.GoldAccent else Color.White.copy(alpha = 0.85f),
                fontSize = if (isLatest) 9.sp else 8.5.sp,
                fontWeight = if (isLatest) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Fast cached vector suit renderer replacing heavy BoxWithConstraints + nested Text composables per card.
 */
@Composable
internal fun FastVectorPipCanvas(
    rank: Rank,
    suit: Suit,
    color: Color,
    isCompactTrick: Boolean
) {
    val coords = remember(rank) { fastPipCoordinates(fastSuitCountForRank(rank)) }
    val glyphPath = remember { Path() }
    val baseRadiusFactor = when {
        isCompactTrick && coords.size <= 5 -> 0.165f
        isCompactTrick -> 0.132f
        coords.size <= 5 -> 0.165f
        else -> 0.138f
    }

    Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
        val w = size.width
        val h = size.height
        val pipR = minOf(w, h) * baseRadiusFactor
        coords.forEach { (xf, yf, inverted) ->
            val cx = w * xf
            val cy = h * yf
            if (inverted) {
                rotate(degrees = 180f, pivot = Offset(cx, cy)) {
                    drawSuitVector(suit, cx, cy, pipR, color, glyphPath)
                }
            } else {
                drawSuitVector(suit, cx, cy, pipR, color, glyphPath)
            }
        }
    }
}

internal fun DrawScope.drawSuitVector(
    suit: Suit,
    cx: Float,
    cy: Float,
    r: Float,
    color: Color,
    path: Path
) {
    path.reset()
    when (suit) {
        Suit.DIAMONDS -> {
            path.moveTo(cx, cy - r * 1.15f)
            path.lineTo(cx + r * 0.90f, cy)
            path.lineTo(cx, cy + r * 1.15f)
            path.lineTo(cx - r * 0.90f, cy)
            path.close()
            drawPath(path, color)
        }
        Suit.HEARTS -> {
            val topY = cy - r * 0.35f
            path.moveTo(cx, cy + r * 1.05f)
            path.cubicTo(cx - r * 1.35f, cy + r * 0.25f, cx - r * 1.15f, topY - r * 0.85f, cx, topY - r * 0.05f)
            path.cubicTo(cx + r * 1.15f, topY - r * 0.85f, cx + r * 1.35f, cy + r * 0.25f, cx, cy + r * 1.05f)
            path.close()
            drawPath(path, color)
        }
        Suit.SPADES -> {
            val botY = cy + r * 0.35f
            path.moveTo(cx, cy - r * 1.10f)
            path.cubicTo(cx - r * 1.35f, cy - r * 0.20f, cx - r * 1.10f, botY + r * 0.65f, cx, botY - r * 0.05f)
            path.cubicTo(cx + r * 1.10f, botY + r * 0.65f, cx + r * 1.35f, cy - r * 0.20f, cx, cy - r * 1.10f)
            path.close()
            drawPath(path, color)
            path.reset()
            path.moveTo(cx - r * 0.14f, botY - r * 0.10f)
            path.lineTo(cx + r * 0.14f, botY - r * 0.10f)
            path.lineTo(cx + r * 0.34f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.34f, cy + r * 1.05f)
            path.close()
            drawPath(path, color)
        }
        Suit.CLUBS -> {
            drawCircle(color, radius = r * 0.48f, center = Offset(cx, cy - r * 0.45f))
            drawCircle(color, radius = r * 0.46f, center = Offset(cx - r * 0.46f, cy + r * 0.14f))
            drawCircle(color, radius = r * 0.46f, center = Offset(cx + r * 0.46f, cy + r * 0.14f))
            path.moveTo(cx - r * 0.14f, cy)
            path.lineTo(cx + r * 0.14f, cy)
            path.lineTo(cx + r * 0.34f, cy + r * 1.05f)
            path.lineTo(cx - r * 0.34f, cy + r * 1.05f)
            path.close()
            drawPath(path, color)
        }
    }
}

private fun fastSuitCountForRank(rank: Rank): Int = when (rank) {
    Rank.TWO -> 2
    Rank.THREE -> 3
    Rank.FOUR -> 4
    Rank.FIVE -> 5
    Rank.SIX -> 6
    Rank.SEVEN -> 7
    Rank.EIGHT -> 8
    Rank.NINE -> 9
    Rank.TEN -> 10
    else -> 1
}

private fun fastPipCoordinates(count: Int): List<Triple<Float, Float, Boolean>> = when (count) {
    2 -> listOf(Triple(0.5f, 0.22f, false), Triple(0.5f, 0.78f, true))
    3 -> listOf(Triple(0.5f, 0.19f, false), Triple(0.5f, 0.5f, false), Triple(0.5f, 0.81f, true))
    4 -> listOf(
        Triple(0.30f, 0.21f, false), Triple(0.70f, 0.21f, false),
        Triple(0.30f, 0.79f, true), Triple(0.70f, 0.79f, true)
    )
    5 -> listOf(
        Triple(0.30f, 0.20f, false), Triple(0.70f, 0.20f, false),
        Triple(0.5f, 0.5f, false),
        Triple(0.30f, 0.80f, true), Triple(0.70f, 0.80f, true)
    )
    6 -> listOf(
        Triple(0.30f, 0.19f, false), Triple(0.70f, 0.19f, false),
        Triple(0.30f, 0.5f, false), Triple(0.70f, 0.5f, false),
        Triple(0.30f, 0.81f, true), Triple(0.70f, 0.81f, true)
    )
    7 -> listOf(
        Triple(0.30f, 0.19f, false), Triple(0.70f, 0.19f, false),
        Triple(0.5f, 0.34f, false),
        Triple(0.30f, 0.5f, false), Triple(0.70f, 0.5f, false),
        Triple(0.30f, 0.81f, true), Triple(0.70f, 0.81f, true)
    )
    8 -> listOf(
        Triple(0.30f, 0.19f, false), Triple(0.70f, 0.19f, false),
        Triple(0.5f, 0.34f, false),
        Triple(0.30f, 0.5f, false), Triple(0.70f, 0.5f, false),
        Triple(0.5f, 0.66f, true),
        Triple(0.30f, 0.81f, true), Triple(0.70f, 0.81f, true)
    )
    9 -> listOf(
        Triple(0.30f, 0.17f, false), Triple(0.70f, 0.17f, false),
        Triple(0.30f, 0.38f, false), Triple(0.70f, 0.38f, false),
        Triple(0.5f, 0.5f, false),
        Triple(0.30f, 0.62f, true), Triple(0.70f, 0.62f, true),
        Triple(0.30f, 0.83f, true), Triple(0.70f, 0.83f, true)
    )
    10 -> listOf(
        Triple(0.30f, 0.17f, false), Triple(0.70f, 0.17f, false),
        Triple(0.5f, 0.27f, false),
        Triple(0.30f, 0.38f, false), Triple(0.70f, 0.38f, false),
        Triple(0.30f, 0.62f, true), Triple(0.70f, 0.62f, true),
        Triple(0.5f, 0.73f, true),
        Triple(0.30f, 0.83f, true), Triple(0.70f, 0.83f, true)
    )
    else -> listOf(Triple(0.5f, 0.5f, false))
}

@Composable
internal fun OriginalPlayingCardView(
    card: PlayingCard,
    isPlayable: Boolean,
    isCompactTrick: Boolean = false,
    cardWidth: Dp? = null
) {
    val suitColor = if (card.suit.isRed) Color(0xFFB91C1C) else Color(0xFF0F172A)
    val cardW = cardWidth ?: if (isCompactTrick) 56.dp else 68.dp
    val scale = (cardW / 58.dp).coerceIn(0.52f, 1.35f)
    val cardH = cardW * 1.46f
    val innerH = (cardH - 2.6.dp).coerceAtLeast(24.dp)
    val cornerRankSp = (if (cardW < 42.dp) 10.0f * scale else if (cardW < 52.dp) 10.8f else 13.0f).coerceIn(8.5f, 14.0f).sp
    val cornerPipSize = if (cardW < 44.dp) 6.5.dp else if (cardW < 54.dp) 7.5.dp else 8.5.dp
    val cornerRadius = (8.5f * scale.coerceAtMost(1.05f)).coerceIn(5.5f, 10f).dp
    val showInnerBox = cardW >= 46.dp
    // Clean clearance for corner indices (especially '10') so pips & inner border never collide
    val artPadH = if (showInnerBox) (cardW * 0.235f).coerceAtLeast(11.dp) else 5.dp
    val artPadV = if (showInnerBox) (cardH * 0.095f).coerceAtLeast(6.5.dp) else 5.dp
    val cornerSuitPath = remember { Path() }

    Box(modifier = Modifier.size(width = cardW, height = cardH)) {
        // Cardstock bevel shadow lip
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 2.2.dp)
                .background(Color(0xFF7D6B54), RoundedCornerShape(cornerRadius))
        )
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = DeckColors.IvoryCard,
            border = BorderStroke(
                if (isPlayable) 1.6.dp else 1.dp,
                if (isPlayable) DeckColors.GoldAccent else Color(0xFFCFC1AA)
            ),
            shadowElevation = if (isPlayable) 4.dp else 1.5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(innerH)
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFFFFEFA), Color(0xFFF9F2E4), Color(0xFFF1E6D2))
                        )
                    )
                    .padding(horizontal = (2.6f * scale).coerceIn(2f, 3.6f).dp, vertical = (2.2f * scale).coerceIn(1.5f, 2.8f).dp)
            ) {
                // Crisp Top-Left Corner Index + Vector Suit Pip (zero system emojis)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        card.rank.label,
                        color = suitColor,
                        fontWeight = FontWeight.Black,
                        fontSize = cornerRankSp,
                        lineHeight = cornerRankSp,
                        letterSpacing = if (card.rank == Rank.TEN) (-1.1).sp else 0.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Canvas(modifier = Modifier.size(cornerPipSize)) {
                        drawSuitVector(
                            suit = card.suit,
                            cx = size.width * 0.5f,
                            cy = size.height * 0.5f,
                            r = size.minDimension * 0.42f,
                            color = suitColor,
                            path = cornerSuitPath
                        )
                    }
                }

                // Collision-Free Inner Framed Artwork
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = artPadH, vertical = artPadV)
                        .then(
                            if (showInnerBox) {
                                Modifier.border(
                                    0.85.dp,
                                    DeckColors.GoldDark.copy(alpha = if (card.rank == Rank.ACE || card.rank.power >= Rank.JACK.power) 0.68f else 0.34f),
                                    RoundedCornerShape(4.dp)
                                )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (card.rank) {
                        Rank.ACE -> {
                            val path = remember { Path() }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = minOf(size.width, size.height) * 0.42f
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                for (a in 0 until 12) {
                                    val ang = (a * 30.0) * kotlin.math.PI / 180.0
                                    drawLine(
                                        color = DeckColors.GoldDark.copy(alpha = 0.22f),
                                        start = Offset(cx + kotlin.math.cos(ang).toFloat() * r * 0.6f, cy + kotlin.math.sin(ang).toFloat() * r * 0.6f),
                                        end = Offset(cx + kotlin.math.cos(ang).toFloat() * r * 1.15f, cy + kotlin.math.sin(ang).toFloat() * r * 1.15f),
                                        strokeWidth = 1f
                                    )
                                }
                                drawCircle(color = DeckColors.GoldDark.copy(alpha = 0.52f), radius = r, center = Offset(cx, cy), style = Stroke(1.6f))
                                drawCircle(color = suitColor.copy(alpha = 0.12f), radius = r * 0.82f, center = Offset(cx, cy))
                                drawSuitVector(card.suit, cx, cy, r * 0.66f, suitColor, path)
                            }
                        }
                        Rank.JACK, Rank.QUEEN, Rank.KING -> {
                            if (!showInnerBox) {
                                val path = remember { Path() }
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawSuitVector(card.suit, size.width * 0.5f, size.height * 0.56f, minOf(size.width, size.height) * 0.28f, suitColor, path)
                                }
                            } else {
                                FastCourtCardCanvas(
                                    rank = card.rank,
                                    suit = card.suit,
                                    suitColor = suitColor,
                                    isRed = card.suit.isRed
                                )
                            }
                        }
                        else -> {
                            if (!showInnerBox) {
                                val path = remember { Path() }
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawSuitVector(card.suit, size.width * 0.5f, size.height * 0.56f, minOf(size.width, size.height) * 0.27f, suitColor, path)
                                }
                            } else {
                                FastVectorPipCanvas(
                                    rank = card.rank,
                                    suit = card.suit,
                                    color = suitColor,
                                    isCompactTrick = isCompactTrick
                                )
                            }
                        }
                    }
                }

                // Bottom-Right Inverted Corner Index + Vector Suit Pip
                if (cardW >= 38.dp) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.align(Alignment.BottomEnd).rotate(180f)
                    ) {
                        Text(
                            card.rank.label,
                            color = suitColor,
                            fontWeight = FontWeight.Black,
                            fontSize = cornerRankSp,
                            lineHeight = cornerRankSp,
                            letterSpacing = if (card.rank == Rank.TEN) (-1.1).sp else 0.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Canvas(modifier = Modifier.size(cornerPipSize)) {
                            drawSuitVector(
                                suit = card.suit,
                                cx = size.width * 0.5f,
                                cy = size.height * 0.5f,
                                r = size.minDimension * 0.42f,
                                color = suitColor,
                                path = cornerSuitPath
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Rich Hoyle Royal Court Card Artwork:
 * Double-ended velvet tunic & ermine cloak framing, diamond gold filigree backdrop,
 * jewel-studded King's Crown / Queen's Tiara / Jack's Plumed Cap, and central heraldic suit crest.
 */
@Composable
private fun FastCourtCardCanvas(
    rank: Rank,
    suit: Suit,
    suitColor: Color,
    isRed: Boolean
) {
    val suitPath = remember { Path() }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val tunicColor = if (isRed) Color(0xFFB91C1C) else Color(0xFF1D3B8B)
        val tunicDeep = if (isRed) Color(0xFF7F1D1D) else Color(0xFF0F2259)
        val gold = Color(0xFFD4A843)
        val goldHi = Color(0xFFFDE68A)

        // Rich warm royal backdrop wash + delicate diagonal gold filigree grid
        drawRect(
            brush = Brush.verticalGradient(
                listOf(tunicColor.copy(alpha = 0.14f), Color(0xFFFFFDF8), tunicColor.copy(alpha = 0.14f))
            )
        )
        val gridGold = gold.copy(alpha = 0.18f)
        val step = (w * 0.34f).coerceAtLeast(8f)
        var gx = -h
        while (gx < w + h) {
            drawLine(gridGold, Offset(gx, 0f), Offset(gx + h, h), strokeWidth = 0.7f)
            drawLine(gridGold, Offset(gx + h, 0f), Offset(gx, h), strokeWidth = 0.7f)
            gx += step
        }

        // Diagonal gold-trimmed royal sash
        val sashPath = Path().apply {
            moveTo(0f, h * 0.68f); lineTo(w, h * 0.24f)
            lineTo(w, h * 0.38f); lineTo(0f, h * 0.82f); close()
        }
        drawPath(sashPath, tunicColor.copy(alpha = 0.22f))
        drawLine(gold.copy(alpha = 0.45f), Offset(0f, h * 0.68f), Offset(w, h * 0.24f), strokeWidth = 0.9f)
        drawLine(gold.copy(alpha = 0.45f), Offset(0f, h * 0.82f), Offset(w, h * 0.38f), strokeWidth = 0.9f)

        // Mirrored Royal Bust Mantle + Crown / Tiara / Jack Plume
        fun DrawScope.drawCourtHalf() {
            // Royal velvet mantle + ermine/gold collar
            val cloak = Path().apply {
                moveTo(w * 0.10f, h * 0.43f)
                lineTo(w * 0.26f, h * 0.28f)
                lineTo(w * 0.74f, h * 0.28f)
                lineTo(w * 0.90f, h * 0.43f)
                close()
            }
            drawPath(cloak, Brush.verticalGradient(listOf(tunicColor, tunicDeep)))
            drawPath(cloak, gold, style = Stroke(1.0f, join = StrokeJoin.Round))
            // Crisp ivory/gold royal collar V
            val collar = Path().apply {
                moveTo(w * 0.34f, h * 0.28f)
                lineTo(w * 0.50f, h * 0.40f)
                lineTo(w * 0.66f, h * 0.28f)
                close()
            }
            drawPath(collar, Color(0xFFFFFBF0))
            drawPath(collar, gold, style = Stroke(0.9f))

            when (rank) {
                Rank.KING -> {
                    // Jewel-studded 3-peak Royal Crown
                    val crown = Path().apply {
                        moveTo(w * 0.20f, h * 0.27f)
                        lineTo(w * 0.22f, h * 0.11f)
                        lineTo(w * 0.37f, h * 0.19f)
                        lineTo(w * 0.50f, h * 0.06f)
                        lineTo(w * 0.63f, h * 0.19f)
                        lineTo(w * 0.78f, h * 0.11f)
                        lineTo(w * 0.80f, h * 0.27f)
                        close()
                    }
                    drawPath(crown, Brush.verticalGradient(listOf(goldHi, gold)))
                    drawPath(crown, tunicDeep.copy(alpha = 0.8f), style = Stroke(1.1f, join = StrokeJoin.Round))
                    drawCircle(tunicColor, radius = 2.0f, center = Offset(w * 0.50f, h * 0.08f))
                    drawCircle(Color(0xFF10B981), radius = 1.6f, center = Offset(w * 0.35f, h * 0.22f))
                    drawCircle(Color(0xFF10B981), radius = 1.6f, center = Offset(w * 0.65f, h * 0.22f))
                }
                Rank.QUEEN -> {
                    // Filigree Princess Tiara + Ruby & Pearl accents
                    val tiara = Path().apply {
                        moveTo(w * 0.22f, h * 0.27f)
                        lineTo(w * 0.29f, h * 0.14f)
                        lineTo(w * 0.41f, h * 0.20f)
                        lineTo(w * 0.50f, h * 0.07f)
                        lineTo(w * 0.59f, h * 0.20f)
                        lineTo(w * 0.71f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.27f)
                        close()
                    }
                    drawPath(tiara, Brush.verticalGradient(listOf(Color(0xFFFFFBEB), goldHi, gold)))
                    drawPath(tiara, suitColor.copy(alpha = 0.8f), style = Stroke(1.0f, join = StrokeJoin.Round))
                    drawCircle(tunicColor, radius = 2.0f, center = Offset(w * 0.50f, h * 0.09f))
                    drawCircle(Color(0xFFFFFEFA), radius = 1.4f, center = Offset(w * 0.30f, h * 0.15f))
                    drawCircle(Color(0xFFFFFEFA), radius = 1.4f, center = Offset(w * 0.70f, h * 0.15f))
                }
                else -> {
                    // Jack's Heraldic Shield & Gold Plumed Beret
                    val cap = Path().apply {
                        moveTo(w * 0.22f, h * 0.26f)
                        lineTo(w * 0.30f, h * 0.12f)
                        lineTo(w * 0.72f, h * 0.10f)
                        lineTo(w * 0.78f, h * 0.26f)
                        close()
                    }
                    drawPath(cap, Brush.horizontalGradient(listOf(tunicColor, tunicDeep)))
                    drawPath(cap, gold, style = Stroke(1.1f, join = StrokeJoin.Round))
                    // Gold feather plume
                    drawLine(goldHi, Offset(w * 0.64f, h * 0.14f), Offset(w * 0.82f, h * 0.06f), strokeWidth = 2.0f)
                }
            }
        }

        drawCourtHalf()
        rotate(degrees = 180f, pivot = Offset(w * 0.5f, h * 0.5f)) {
            drawCourtHalf()
        }

        // Central Gold Filigree Medallion with Sharp Vector Suit Emblem
        val medR = minOf(w, h) * 0.25f
        val c = Offset(w * 0.5f, h * 0.5f)
        drawCircle(color = Color(0xFFFFFEFA), radius = medR, center = c)
        drawCircle(color = gold, radius = medR, center = c, style = Stroke(1.7f))
        drawCircle(color = tunicColor.copy(alpha = 0.34f), radius = medR * 0.82f, center = c, style = Stroke(0.9f))
        drawSuitVector(suit, c.x, c.y, medR * 0.58f, suitColor, suitPath)
    }
}

@Composable
internal fun FaceDownCardView(
    isSmall: Boolean = false,
    cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE,
    cardWidth: Dp? = null
) {
    val w = cardWidth ?: if (isSmall) 48.dp else 62.dp
    val h = w * 1.46f
    val cornerRadius = if (w < 42.dp) 6.dp else 9.dp
    val (bgPrimary, bgDeep) = when (cardBack) {
        CardBackTheme.EMERALD_FILIGREE -> Color(0xFF0E5A38) to Color(0xFF062C1A)
        CardBackTheme.OBSIDIAN_BAUHAUS -> Color(0xFF283548) to Color(0xFF0F172A)
        CardBackTheme.CRIMSON_ARCH -> Color(0xFF7A1828) to Color(0xFF3E0A13)
    }
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = DeckColors.IvoryCard,
        border = BorderStroke(1.dp, Color(0xFFD6CBB8)),
        shadowElevation = 2.dp,
        modifier = Modifier.size(width = w, height = h)
    ) {
        // Real card-back ivory outer margin + inner double-gold guilloché pattern
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (w < 42.dp) 2.dp else 3.dp)
                .clip(RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(3.dp)))
                .background(Brush.radialGradient(colors = listOf(bgPrimary, bgDeep)))
                .border(1.1.dp, DeckColors.GoldAccent.copy(alpha = 0.88f), RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(3.dp)))
                .padding(2.dp)
                .border(0.6.dp, DeckColors.GoldAccent.copy(alpha = 0.45f), RoundedCornerShape((cornerRadius - 3.dp).coerceAtLeast(2.dp))),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width
                val ch = size.height
                val goldLine = DeckColors.GoldAccent.copy(alpha = 0.28f)
                val step = 10f
                var i = -ch
                while (i < cw + ch) {
                    drawLine(goldLine, Offset(i, 0f), Offset(i + ch, ch), strokeWidth = 0.9f)
                    drawLine(goldLine, Offset(i + ch, 0f), Offset(i, ch), strokeWidth = 0.9f)
                    i += step
                }
                val medR = minOf(cw, ch) * 0.27f
                drawCircle(color = bgDeep, radius = medR, center = Offset(cw * 0.5f, ch * 0.5f))
                drawCircle(color = DeckColors.GoldAccent.copy(alpha = 0.90f), radius = medR, center = Offset(cw * 0.5f, ch * 0.5f), style = Stroke(1.5f))
                drawCircle(color = DeckColors.GoldAccent.copy(alpha = 0.40f), radius = medR * 0.74f, center = Offset(cw * 0.5f, ch * 0.5f), style = Stroke(0.8f))
            }
            Text(
                "♠",
                color = DeckColors.GoldAccent,
                fontSize = if (w < 42.dp) 10.sp else if (isSmall) 12.sp else 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
