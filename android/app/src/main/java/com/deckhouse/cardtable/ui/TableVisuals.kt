package com.deckhouse.cardtable.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.R
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.FeltTheme
import com.deckhouse.cardtable.model.GameRuleInfo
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
/**
 * Formats card suit symbols with explicit text presentation selector (\uFE0E) and crisp
 * high-contrast colors so spades/clubs never turn into dim dark emojis on dark surfaces.
 */
internal fun suitRichText(raw: String, darkBg: Boolean = true): AnnotatedString = buildAnnotatedString {
    val redColor = if (darkBg) Color(0xFFFF6B6B) else Color(0xFFDC2626)
    val blackColor = if (darkBg) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    var i = 0
    while (i < raw.length) {
        val ch = raw[i]
        val nextIsSelector = (i + 1 < raw.length && raw[i + 1] == '\uFE0E')
        when (ch) {
            '♥', '♦' -> {
                withStyle(SpanStyle(color = redColor, fontWeight = FontWeight.Black)) {
                    append(ch)
                    append('\uFE0E')
                }
                if (nextIsSelector) i++
            }
            '♠', '♣' -> {
                withStyle(SpanStyle(color = blackColor, fontWeight = FontWeight.Black)) {
                    append(ch)
                    append('\uFE0E')
                }
                if (nextIsSelector) i++
            }
            '\uFE0F' -> {
                // Skip emoji variation selector if any appeared
            }
            else -> append(ch)
        }
        i++
    }
}

@Composable
internal fun SuitRichText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: TextUnit = 12.sp,
    lineHeight: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    darkBg: Boolean = true
) {
    Text(
        text = suitRichText(text, darkBg = darkBg),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign
    )
}

@Composable
internal fun ParlorHeaderChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    accentColor: Color = DeckColors.GoldAccent,
    textColor: Color = if (primary) DeckColors.InkDark else accentColor
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (primary) accentColor else Color(0xFF1A0F0A).copy(alpha = 0.88f),
        border = BorderStroke(if (primary) 0.dp else 0.9.dp, accentColor.copy(alpha = 0.72f)),
        shadowElevation = if (primary) 2.dp else 0.dp,
        modifier = modifier
            .height(25.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 9.dp)
        ) {
            Text(
                text = label,
                color = textColor,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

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
    val topRailInset = if (topSeatsContent != null) {
        if (isCompactPhoneLandscape) 42.dp else if (isLandscape) 60.dp else 78.dp
    } else {
        if (isCompactPhoneLandscape) 2.dp else 4.dp
    }

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Atmospheric chandelier-lit clubhouse parlor room backdrop (matches lobby)
            Image(
                painter = painterResource(id = R.drawable.parlor_clubhouse_room),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val vignette = Brush.radialGradient(
                            colors = listOf(
                                Color(0x96140B06),
                                Color(0xCC0D0704),
                                Color(0xEB050302)
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.42f),
                            radius = size.maxDimension * 0.78f
                        )
                        val overheadGlow = Brush.radialGradient(
                            colors = listOf(Color(0x28FDE6A8), Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.maxDimension * 0.50f
                        )
                        onDrawBehind {
                            drawRect(vignette)
                            drawRect(overheadGlow)
                        }
                    }
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(
                        horizontal = if (isCompactPhoneLandscape) 6.dp else if (isLandscape) 8.dp else 6.dp,
                        vertical = if (isCompactPhoneLandscape) 2.dp else 4.dp
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(8f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = headerContent
                )

                // Middle Parlor Arena: Left Rail Seat + (Straddled North Seats + Framed Table) + Right Rail Seat
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .zIndex(2f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (leftSeatContent != null) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .zIndex(4f)
                                    .widthIn(max = if (isCompactPhoneLandscape) 118.dp else if (isLandscape) 144.dp else 136.dp)
                                    .offset(x = if (isCompactPhoneLandscape) 13.dp else 15.dp)
                            ) {
                                leftSeatContent()
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            FramedCenterCardTable(
                                feltTheme = feltTheme,
                                isLandscape = isLandscape,
                                isCompactPhoneLandscape = isCompactPhoneLandscape,
                                hasTopSeats = topSeatsContent != null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(top = topRailInset)
                                    .heightIn(min = if (isCompactPhoneLandscape) 128.dp else 168.dp)
                                    .zIndex(1f),
                                content = feltContent
                            )

                            if (topSeatsContent != null) {
                                Box(
                                    contentAlignment = Alignment.TopCenter,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.TopCenter)
                                        .offset(y = if (isCompactPhoneLandscape) (-12).dp else if (isLandscape) (-6).dp else 0.dp)
                                        .zIndex(5f)
                                ) {
                                    topSeatsContent()
                                }
                            }
                        }

                        if (rightSeatContent != null) {
                            Box(
                                contentAlignment = Alignment.CenterEnd,
                                modifier = Modifier
                                    .zIndex(4f)
                                    .widthIn(max = if (isCompactPhoneLandscape) 118.dp else if (isLandscape) 144.dp else 136.dp)
                                    .offset(x = if (isCompactPhoneLandscape) (-13).dp else (-15).dp)
                            ) {
                                rightSeatContent()
                            }
                        }
                    }

                    // Floating toast overlay so alerts never squash the felt table downward
                    if (topAlertContent != null) {
                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(
                                    top = if (topSeatsContent != null) (topRailInset + if (isCompactPhoneLandscape) 24.dp else 32.dp) else 8.dp,
                                    start = 48.dp,
                                    end = 48.dp
                                )
                                .zIndex(12f)
                        ) {
                            topAlertContent()
                        }
                    }
                }

                if (playerSeatContent != null || bottomDockContent != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(5f)
                            .padding(
                                top = if (isCompactPhoneLandscape) 2.dp else 4.dp,
                                bottom = 1.dp
                            ),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (playerSeatContent != null) {
                            Box(
                                contentAlignment = Alignment.BottomStart,
                                modifier = Modifier
                                    .widthIn(max = if (isCompactPhoneLandscape) 106.dp else 138.dp)
                                    .offset(y = if (isCompactPhoneLandscape) (-2).dp else (-4).dp)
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
}

@Composable
internal fun FramedCenterCardTable(
    feltTheme: FeltTheme,
    isLandscape: Boolean,
    isCompactPhoneLandscape: Boolean = false,
    hasTopSeats: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val feltBase = Color(feltTheme.hex)
    val feltCenterGlow = remember(feltTheme) {
        Color(
            red = (feltBase.red + 0.13f).coerceAtMost(1f),
            green = (feltBase.green + 0.17f).coerceAtMost(1f),
            blue = (feltBase.blue + 0.11f).coerceAtMost(1f),
            alpha = 1f
        )
    }
    val outerCorner = if (isCompactPhoneLandscape) 34.dp else if (isLandscape) 44.dp else 28.dp
    val leatherCorner = (outerCorner - 4.dp).coerceAtLeast(18.dp)
    val feltCorner = (leatherCorner - 3.dp).coerceAtLeast(14.dp)
    val topFeltPad = when {
        hasTopSeats && isCompactPhoneLandscape -> 30.dp
        hasTopSeats && isLandscape -> 34.dp
        hasTopSeats -> 32.dp
        isCompactPhoneLandscape -> 4.dp
        else -> 7.dp
    }

    // Outer Sculpted Stadium-Oval Mahogany Rail + Brass Inlay & Studs
    Box(
        modifier = modifier
            .shadow(elevation = 14.dp, shape = RoundedCornerShape(outerCorner), clip = false)
            .clip(RoundedCornerShape(outerCorner))
            .drawWithCache {
                val woodBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF945732),
                        DeckColors.WoodHighlight,
                        DeckColors.WoodMahogany,
                        DeckColors.WoodDeep,
                        Color(0xFF210E06)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
                val grainLight = Color(0xFFFFE4B5).copy(alpha = 0.055f)
                val grainDark = Color.Black.copy(alpha = 0.16f)
                val cr = outerCorner.toPx()
                onDrawBehind {
                    drawRect(woodBrush)
                    var gx = 10f
                    while (gx < size.width) {
                        drawLine(grainLight, Offset(gx, 0f), Offset(gx + 18f, size.height), strokeWidth = 1.5f)
                        drawLine(grainDark, Offset(gx + 7f, 0f), Offset(gx + 25f, size.height), strokeWidth = 1.0f)
                        gx += 26f
                    }
                    // Specular upper rim highlight + subtle gold inlay
                    drawRoundRect(
                        color = Color(0xFFFFEBC4).copy(alpha = 0.30f),
                        topLeft = Offset(1.5f, 1.5f),
                        size = Size(size.width - 3f, size.height - 3f),
                        cornerRadius = CornerRadius(cr - 1.5f, cr - 1.5f),
                        style = Stroke(width = 1.6f)
                    )
                    drawRoundRect(
                        color = DeckColors.GoldAccent.copy(alpha = 0.28f),
                        topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                        size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                        cornerRadius = CornerRadius((cr - 4.dp.toPx()).coerceAtLeast(10f), (cr - 4.dp.toPx()).coerceAtLeast(10f)),
                        style = Stroke(width = 0.8f)
                    )
                    // 4 domed brass rivets resting along the curved rail shoulders
                    val w = size.width
                    val h = size.height
                    val sx = (cr * 0.42f).coerceAtLeast(18f)
                    val sy = (cr * 0.42f).coerceAtLeast(18f)
                    val studs = listOf(
                        Offset(sx, sy * 0.34f),
                        Offset(w - sx, sy * 0.34f),
                        Offset(sx, h - sy * 0.34f),
                        Offset(w - sx, h - sy * 0.34f)
                    )
                    studs.forEach { stud ->
                        drawCircle(Color(0xFF1A0D06), radius = 3.6f, center = stud)
                        drawCircle(DeckColors.GoldDark, radius = 2.9f, center = stud)
                        drawCircle(DeckColors.GoldAccent, radius = 1.5f, center = stud - Offset(0.5f, 0.5f))
                    }
                }
            }
            .padding(if (isCompactPhoneLandscape) 5.dp else if (isLandscape) 6.5.dp else 7.dp)
    ) {
        // Padded Espresso Stitched Leather Armrest Cushion Ring
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(leatherCorner))
                .drawWithCache {
                    val leatherBrush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF332119), Color(0xFF1A100C), Color(0xFF100906))
                    )
                    val stitchEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                    val cr = leatherCorner.toPx()
                    onDrawBehind {
                        drawRect(leatherBrush)
                        drawRoundRect(
                            color = DeckColors.GoldAccent.copy(alpha = 0.46f),
                            topLeft = Offset(2.5f, 2.5f),
                            size = Size(size.width - 5f, size.height - 5f),
                            cornerRadius = CornerRadius((cr - 2.5f).coerceAtLeast(8f), (cr - 2.5f).coerceAtLeast(8f)),
                            style = Stroke(width = 1.0f, pathEffect = stitchEffect)
                        )
                    }
                }
                .padding(if (isCompactPhoneLandscape) 2.5.dp else 3.5.dp)
        ) {
            // Recessed Chandelier-Lit Felt Playing Surface + Double Gold Racetrack + Brass Compass Crest
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(feltCorner))
                    .border(1.4.dp, Color(0xFF070302), RoundedCornerShape(feltCorner))
                    .drawWithCache {
                        val feltGradient = Brush.radialGradient(
                            colors = listOf(feltCenterGlow, feltBase, DeckColors.DeepBg),
                            center = Offset(size.width * 0.5f, size.height * 0.46f),
                            radius = size.maxDimension * 0.66f
                        )
                        val chandelierGlow = Brush.radialGradient(
                            colors = listOf(Color(0x32FFF4C8), Color(0x10FFF4C8), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.44f),
                            radius = size.minDimension * 0.58f
                        )
                        val weaveColor = Color.White.copy(alpha = 0.024f)
                        val w = size.width
                        val h = size.height
                        val insetX = w * 0.045f
                        val insetY = h * 0.075f
                        val trackW = (w - insetX * 2f).coerceAtLeast(36f)
                        val trackH = (h - insetY * 2f).coerceAtLeast(36f)
                        val corner = minOf(trackW, trackH) * 0.44f
                        val fcr = feltCorner.toPx()
                        onDrawBehind {
                            drawRect(feltGradient)
                            drawRect(chandelierGlow)

                            var wx = -h
                            while (wx < w + h) {
                                drawLine(weaveColor, Offset(wx, 0f), Offset(wx + h, h), strokeWidth = 0.9f)
                                wx += 18f
                            }

                            // Soft inner recessed shadow under the leather bumper
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.42f),
                                topLeft = Offset(0f, 0f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(fcr, fcr),
                                style = Stroke(width = 16f)
                            )

                            // Double-line Gold Casino Racetrack
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.26f),
                                topLeft = Offset(insetX - 1.5f, insetY - 1.5f),
                                size = Size(trackW + 3f, trackH + 3f),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 4.5f)
                            )
                            drawRoundRect(
                                color = DeckColors.GoldAccent.copy(alpha = 0.44f),
                                topLeft = Offset(insetX, insetY),
                                size = Size(trackW, trackH),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 1.6f)
                            )
                            drawRoundRect(
                                color = DeckColors.GoldAccent.copy(alpha = 0.16f),
                                topLeft = Offset(insetX + 4.5f, insetY + 4.5f),
                                size = Size((trackW - 9f).coerceAtLeast(18f), (trackH - 9f).coerceAtLeast(18f)),
                                cornerRadius = CornerRadius((corner - 4f).coerceAtLeast(6f), (corner - 4f).coerceAtLeast(6f)),
                                style = Stroke(width = 0.85f)
                            )

                            // Subtle ornate center medallion watermark
                            val crestR = minOf(trackW, trackH) * 0.19f
                            val cCenter = Offset(w * 0.5f, h * 0.52f)
                            drawCircle(DeckColors.GoldAccent.copy(alpha = 0.085f), radius = crestR, center = cCenter, style = Stroke(1.3f))
                            drawCircle(DeckColors.GoldAccent.copy(alpha = 0.05f), radius = crestR * 0.72f, center = cCenter, style = Stroke(0.85f))
                            drawLine(
                                DeckColors.GoldAccent.copy(alpha = 0.055f),
                                Offset(cCenter.x - crestR * 0.55f, cCenter.y),
                                Offset(cCenter.x + crestR * 0.55f, cCenter.y),
                                strokeWidth = 0.9f
                            )
                            drawLine(
                                DeckColors.GoldAccent.copy(alpha = 0.055f),
                                Offset(cCenter.x, cCenter.y - crestR * 0.55f),
                                Offset(cCenter.x, cCenter.y + crestR * 0.55f),
                                strokeWidth = 0.9f
                            )
                        }
                    }
                    .padding(
                        start = if (isCompactPhoneLandscape) 10.dp else if (isLandscape) 12.dp else 8.dp,
                        end = if (isCompactPhoneLandscape) 10.dp else if (isLandscape) 12.dp else 8.dp,
                        top = topFeltPad,
                        bottom = if (isCompactPhoneLandscape) 4.dp else 7.dp
                    ),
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
    modifier: Modifier = Modifier,
    cardWidth: Dp? = null,
    badgeLabel: String? = null,
    badgeColor: Color = DeckColors.GoldAccent
) {
    val offsetX = remember(card.id) { Animatable(entryOffsetX) }
    val offsetY = remember(card.id) { Animatable(entryOffsetY) }
    val popScale = remember(card.id) { Animatable(0.80f) }
    val popAlpha = remember(card.id) { Animatable(0.25f) }
    LaunchedEffect(card.id) {
        offsetX.animateTo(0f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        offsetY.animateTo(0f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        popAlpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(card.id) {
        popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow))
    }

    val isHighlighted = isLatest || !badgeLabel.isNullOrBlank()
    val ringColor = if (!badgeLabel.isNullOrBlank()) badgeColor else DeckColors.GoldAccent

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.graphicsLayer {
            translationX = offsetX.value
            translationY = offsetY.value
            scaleX = popScale.value
            scaleY = popScale.value
            alpha = popAlpha.value
        }
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            Box(
                modifier = if (isHighlighted) {
                    Modifier
                        .border(1.8.dp, ringColor, RoundedCornerShape(9.dp))
                        .padding(1.dp)
                } else {
                    Modifier
                }
            ) {
                OriginalPlayingCardView(
                    card = card,
                    isPlayable = true,
                    isCompactTrick = isCompactTrick,
                    cardWidth = cardWidth
                )
            }
            if (!badgeLabel.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = ringColor,
                    shadowElevation = 2.dp,
                    modifier = Modifier.offset(y = (-6).dp)
                ) {
                    Text(
                        text = badgeLabel,
                        color = Color(0xFF1A0F05),
                        fontSize = 6.5.sp,
                        lineHeight = 7.2.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
        if (!seatLabel.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (isHighlighted) Color(0xFF2B1C06).copy(alpha = 0.94f) else Color(0xFF071A12).copy(alpha = 0.88f),
                border = BorderStroke(
                    0.6.dp,
                    if (isHighlighted) ringColor.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.22f)
                )
            ) {
                Text(
                    text = seatLabel,
                    color = if (isHighlighted) DeckColors.GoldAccent else Color(0xFFE5F2EC),
                    fontSize = 7.4.sp,
                    lineHeight = 8.4.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 64.dp)
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * Spatial compass trick arena: places each played card facing the exact seat that played it
 * (Bottom = You, Left = West, Top = North row, Right = East) with mathematically scaled sizing
 * so cards never clip in compact landscape or overlap illegibly.
 */
@Composable
internal fun CompassTrickArena(
    plays: List<Pair<Int, PlayingCard>>,
    totalPlayers: Int,
    isLandscape: Boolean,
    seatLabel: (Int) -> String,
    modifier: Modifier = Modifier,
    winningSeat: Int? = null,
    pickupSeat: Int? = null,
    emptyPrompt: String = "Tap or drag a card up to lead"
) {
    val partition = remember(totalPlayers, isLandscape) {
        partitionRivalSeats(totalPlayers, isLandscape)
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        if (plays.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF071F16).copy(alpha = 0.68f),
                border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.28f))
            ) {
                SuitRichText(
                    text = emptyPrompt,
                    color = Color(0xFFE5DEC9).copy(alpha = 0.88f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        } else {
            val topPlays = plays.filter { it.first in partition.topSeats }
            val leftPlays = plays.filter { it.first == partition.leftSeat }
            val rightPlays = plays.filter { it.first == partition.rightSeat }
            val bottomPlays = plays.filter { it.first == 0 }
            val hasTopAndBottom = topPlays.isNotEmpty() && bottomPlays.isNotEmpty()
            val heightFactor = if (hasTopAndBottom) 0.285f else if (isLandscape) 0.36f else 0.34f
            val cardW = (maxHeight * heightFactor).coerceIn(
                minimumValue = 34.dp,
                maximumValue = if (isLandscape) 48.dp else 58.dp
            )
            val latestPlay = plays.lastOrNull()

            @Composable
            fun renderPlay(seat: Int, card: PlayingCard, dx: Float, dy: Float, cardModifier: Modifier = Modifier) {
                val isLatest = latestPlay != null && latestPlay.first == seat && latestPlay.second == card
                val isWin = winningSeat == seat
                val isPickup = pickupSeat == seat
                val badge = when {
                    isPickup -> "THULLA"
                    isWin -> "WIN"
                    isLatest -> "NEW"
                    else -> null
                }
                val badgeCol = when {
                    isPickup -> DeckColors.RoseLoss
                    isWin -> DeckColors.EmeraldHighlight
                    else -> DeckColors.GoldAccent
                }
                SmoothTrickCard(
                    card = card,
                    isCompactTrick = true,
                    cardWidth = cardW,
                    seatLabel = seatLabel(seat),
                    entryOffsetX = dx,
                    entryOffsetY = dy,
                    isLatest = isLatest || isWin || isPickup,
                    badgeLabel = badge,
                    badgeColor = badgeCol,
                    modifier = cardModifier
                )
            }

            if (topPlays.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (topPlays.size >= 3) 4.dp else 8.dp),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 1.dp)
                ) {
                    topPlays.forEach { (seat, card) ->
                        renderPlay(seat, card, 0f, -38f)
                    }
                }
            }

            if (leftPlays.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((-14).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = (maxWidth * 0.14f).coerceIn(10.dp, 76.dp))
                ) {
                    leftPlays.forEach { (seat, card) ->
                        renderPlay(seat, card, -48f, -6f)
                    }
                }
            }

            if (rightPlays.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((-14).dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = (maxWidth * 0.14f).coerceIn(10.dp, 76.dp))
                ) {
                    rightPlays.forEach { (seat, card) ->
                        renderPlay(seat, card, 48f, -6f)
                    }
                }
            }

            if (bottomPlays.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 1.dp)
                ) {
                    bottomPlays.forEach { (seat, card) ->
                        renderPlay(seat, card, 0f, 38f)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeatTransferPill(
    text: String?,
    isTake: Boolean = true,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !text.isNullOrBlank(),
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(150)),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isTake) Color(0xFF0A3A2B).copy(alpha = 0.95f) else Color(0xFF43131E).copy(alpha = 0.95f),
            border = BorderStroke(1.dp, if (isTake) DeckColors.EmeraldHighlight else Color(0xFFFB7185)),
            shadowElevation = 4.dp
        ) {
            SuitRichText(
                text = text.orEmpty(),
                color = Color.White,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
internal fun ParlorResultDialog(
    won: Boolean,
    title: String,
    detail: String,
    onPlayAgain: () -> Unit,
    onLobby: () -> Unit,
    playAgainLabel: String = "Play Again",
    lobbyLabel: String = "Lobby"
) {
    val accent = if (won) DeckColors.GoldAccent else Color(0xFFFB7185)
    val badgeBg = if (won) Color(0xFF0D4430) else Color(0xFF4A121E)
    val badgeText = if (won) "VICTORY" else "ROUND OVER"
    val emblemSuit = if (won) Suit.SPADES else Suit.DIAMONDS

    Dialog(
        onDismissRequest = onPlayAgain,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color(0xFF170D08),
            border = BorderStroke(1.8.dp, accent.copy(alpha = 0.92f)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 264.dp, max = 350.dp)
                .padding(horizontal = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF28160C), Color(0xFF140B06), Color(0xFF0D0704))
                        )
                    )
                    .padding(5.dp)
                    .border(0.7.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(17.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Gold/Crimson Medallion Crest
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(badgeBg)
                            .border(1.6.dp, accent, CircleShape)
                    ) {
                        val p = remember { Path() }
                        Canvas(modifier = Modifier.size(22.dp)) {
                            drawSuitVector(emblemSuit, size.width * 0.5f, size.height * 0.5f, size.minDimension * 0.44f, accent, p)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeBg,
                        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = badgeText,
                            color = accent,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }

                    SuitRichText(
                        text = title,
                        color = Color(0xFFFFF8E6),
                        fontSize = 16.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )

                    HorizontalDivider(color = accent.copy(alpha = 0.22f), thickness = 0.8.dp)

                    SuitRichText(
                        text = detail,
                        color = Color(0xFFE7DEC9),
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 150.dp)
                            .verticalScroll(rememberScrollState())
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onLobby,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(38.dp)
                        ) {
                            Text(
                                text = lobbyLabel,
                                color = accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Button(
                            onClick = onPlayAgain,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (won) DeckColors.GoldAccent else Color(0xFFE5B94C),
                                contentColor = DeckColors.InkDark
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1.25f).height(38.dp)
                        ) {
                            Text(
                                text = playAgainLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ParlorRulesDialog(
    title: String,
    guide: GameRuleInfo,
    onDismiss: () -> Unit,
    subtitleLine: String? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF140C08),
            border = BorderStroke(1.5.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 280.dp, max = 420.dp)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Color(0xFF24140B), Color(0xFF110905))))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "HOW TO PLAY",
                    color = DeckColors.EmeraldHighlight,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.2.sp
                )
                SuitRichText(
                    text = title,
                    color = DeckColors.GoldAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
                if (!subtitleLine.isNullOrBlank()) {
                    SuitRichText(
                        text = subtitleLine,
                        color = Color(0xFFD6CBB4),
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.25f))
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SuitRichText(
                        text = guide.origin,
                        color = DeckColors.GoldAccent.copy(alpha = 0.92f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    SuitRichText(
                        text = "Goal: ${guide.goal}",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    SuitRichText(
                        text = "Deck & Scoring: ${guide.deckAndScoring}",
                        color = Color(0xFFD5E6DE),
                        fontSize = 11.sp,
                        lineHeight = 14.5.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    guide.rules.forEachIndexed { idx, line ->
                        SuitRichText(
                            text = "${idx + 1}. $line",
                            color = Color(0xFFF3ECE0),
                            fontSize = 11.sp,
                            lineHeight = 14.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF0A2E21),
                        border = BorderStroke(0.7.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.5f))
                    ) {
                        SuitRichText(
                            text = "Tip: ${guide.touchHint}",
                            color = Color(0xFFA7F3D0),
                            fontSize = 10.5.sp,
                            lineHeight = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeckColors.GoldAccent,
                        contentColor = DeckColors.InkDark
                    ),
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Text("Got It", fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
internal fun ParlorInfoDialog(
    title: String,
    body: String,
    confirmLabel: String = "OK",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit = onConfirm
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF150C08),
            border = BorderStroke(1.4.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(min = 250.dp, max = 340.dp)
                .padding(horizontal = 20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(Color(0xFF24140B), Color(0xFF100804))))
                    .padding(16.dp)
            ) {
                SuitRichText(
                    text = title,
                    color = DeckColors.GoldAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black
                )
                SuitRichText(
                    text = body,
                    color = Color(0xFFEEE6D5),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onConfirm,
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeckColors.GoldAccent,
                        contentColor = DeckColors.InkDark
                    ),
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Text(confirmLabel, fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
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
            val emblemPath = remember { Path() }
            Canvas(modifier = Modifier.size(if (w < 42.dp) 10.dp else if (isSmall) 13.dp else 16.dp)) {
                drawSuitVector(Suit.SPADES, size.width * 0.5f, size.height * 0.5f, size.minDimension * 0.42f, DeckColors.GoldAccent, emblemPath)
            }
        }
    }
}
