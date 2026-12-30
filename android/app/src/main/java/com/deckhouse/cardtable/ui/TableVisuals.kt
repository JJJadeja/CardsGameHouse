package com.deckhouse.cardtable.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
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
import com.deckhouse.cardtable.model.PortraitTableStyle
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.RoomTheme
import com.deckhouse.cardtable.model.Suit
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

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
 * Computes hand spacing so cards never overlap when they fit within the available dock width,
 * tightening gently only when large hands exceed the viewport.
 */
internal fun adaptiveHandCardSpacing(
    availableWidth: Dp,
    cardWidth: Dp,
    cardCount: Int,
    preferredGap: Dp = 5.dp,
    minGap: Dp = (-8).dp
): Dp {
    if (cardCount <= 1) return 0.dp
    val totalPreferred = cardWidth * cardCount + preferredGap * (cardCount - 1)
    if (totalPreferred <= availableWidth) return preferredGap
    val rawGap = (availableWidth - cardWidth * cardCount) / (cardCount - 1).toFloat()
    return rawGap.coerceAtLeast(minGap)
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

                            }
                        }
                ) {
                    ClubRegaleFeltWatermark(
                        isCompact = isCompactPhoneLandscape || !isLandscape,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isCompactPhoneLandscape) 4.dp else if (isLandscape) 8.dp else 7.dp),
                        content = content
                    )
                }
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
 * Returns (label, isAlly) for alternating clockwise partnership seating (0, 2, 4... vs 1, 3, 5...),
 * where teammates always sit strictly opposite / alternating — never adjacent.
 */
internal fun teamSeatRole(
    seatIndex: Int,
    totalPlayers: Int,
    isTeamGame: Boolean
): Pair<String, Boolean>? {
    if (!isTeamGame || totalPlayers < 4 || totalPlayers % 2 != 0) return null
    val isAlly = seatIndex % 2 == 0
    val label = when {
        seatIndex == 0 -> "YOUR TEAM"
        isAlly && totalPlayers == 4 -> "PARTNER"
        isAlly -> "ALLY"
        else -> "RIVAL"
    }
    return label to isAlly
}

@Composable
internal fun FeltScoreStrip(
    left: String,
    center: String? = null,
    right: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF071B13).copy(alpha = 0.84f),
        border = BorderStroke(0.75.dp, DeckColors.GoldAccent.copy(alpha = 0.36f)),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 9.dp, vertical = 2.5.dp)
        ) {
            SuitRichText(
                text = left,
                color = Color(0xFFA7F3D0),
                fontSize = 8.4.sp,
                lineHeight = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            if (!center.isNullOrBlank()) {
                Text("│", color = DeckColors.GoldAccent.copy(alpha = 0.4f), fontSize = 8.sp)
                SuitRichText(
                    text = center,
                    color = DeckColors.GoldAccent,
                    fontSize = 8.2.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            if (!right.isNullOrBlank()) {
                Text("│", color = DeckColors.GoldAccent.copy(alpha = 0.4f), fontSize = 8.sp)
                SuitRichText(
                    text = right,
                    color = Color(0xFFFECDD3),
                    fontSize = 8.4.sp,
                    lineHeight = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CollectedTenChip(card: PlayingCard) {
    Surface(
        shape = RoundedCornerShape(3.5.dp),
        color = Color(0xFFFFFBF0),
        border = BorderStroke(0.75.dp, DeckColors.GoldAccent),
        shadowElevation = 1.dp
    ) {
        SuitRichText(
            text = "10${card.suit.symbol}",
            color = if (card.suit.isRed) Color(0xFFDC2626) else Color(0xFF0F172A),
            darkBg = false,
            fontSize = 8.0.sp,
            lineHeight = 8.8.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 3.5.dp, vertical = 1.dp)
        )
    }
}

/**
 * Clean gold-rimmed Hukam/trump suit emblem shown on the felt after reveal so the
 * returned card is never duplicated as a ghost card face beside the trick.
 */
@Composable
internal fun HukamSuitEmblem(
    suit: Suit,
    label: String = "Hukam",
    width: Dp = 44.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val suitColor = if (suit.isRed) Color(0xFFB91C1C) else Color(0xFF0F172A)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = DeckColors.IvoryCard,
            border = BorderStroke(1.5.dp, DeckColors.GoldAccent),
            shadowElevation = 3.dp,
            modifier = Modifier.size(width = width, height = width * 1.18f)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().padding(2.dp)
            ) {
                Text(
                    text = suit.symbol,
                    color = suitColor,
                    fontSize = (width.value * 0.48f).coerceIn(16f, 24f).sp,
                    lineHeight = (width.value * 0.52f).coerceIn(18f, 26f).sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = suit.label.take(5).uppercase(),
                    color = suitColor.copy(alpha = 0.85f),
                    fontSize = 6.5.sp,
                    lineHeight = 7.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        SuitRichText(
            text = "$label ${suit.symbol}",
            color = DeckColors.GoldAccent,
            fontSize = 7.8.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
internal fun MindiTensStrip(
    yourTens: List<PlayingCard>,
    oppTens: List<PlayingCard>,
    yourTricks: Int,
    oppTricks: Int,
    trumpLabel: String,
    totalTens: Int = 4,
    modifier: Modifier = Modifier
) {
    val safeTotal = totalTens.coerceAtLeast(yourTens.size + oppTens.size).coerceAtLeast(1)
    val remainingTens = (safeTotal - yourTens.size - oppTens.size).coerceAtLeast(0)
    val centerTag = if (remainingTens > 0) "$trumpLabel · $remainingTens left" else "$trumpLabel · All $safeTotal out"

    Surface(
        shape = RoundedCornerShape(11.dp),
        color = Color(0xFF061911).copy(alpha = 0.90f),
        border = BorderStroke(0.85.dp, DeckColors.GoldAccent.copy(alpha = 0.48f)),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 5.dp, vertical = 2.5.dp)
        ) {
            // Your team Mindi capsule (left-to-right: label, count/total, captured 10 chips, tricks)
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = Color(0xFF064E3B).copy(alpha = 0.58f),
                border = BorderStroke(0.65.dp, Color(0xFF34D399).copy(alpha = 0.52f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.8.dp)
                ) {
                    Text(
                        text = "US MINDI",
                        color = Color(0xFF6EE7B7),
                        fontSize = 7.4.sp,
                        lineHeight = 8.4.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${yourTens.size}/$safeTotal",
                        color = Color.White,
                        fontSize = 9.0.sp,
                        lineHeight = 9.8.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (yourTens.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            yourTens.forEach { CollectedTenChip(it) }
                        }
                    }
                    Text(
                        text = "· ${yourTricks}T",
                        color = Color(0xFFD1FAE5).copy(alpha = 0.90f),
                        fontSize = 7.6.sp,
                        lineHeight = 8.4.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Center Hukam & remaining 10s indicator
            SuitRichText(
                text = centerTag,
                color = DeckColors.GoldAccent,
                fontSize = 8.0.sp,
                lineHeight = 9.0.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 3.dp)
            )

            // Opponents Mindi capsule (same readable left-to-right order)
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = Color(0xFF4C0519).copy(alpha = 0.56f),
                border = BorderStroke(0.65.dp, Color(0xFFFB7185).copy(alpha = 0.50f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.5.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.8.dp)
                ) {
                    Text(
                        text = "OPP MINDI",
                        color = Color(0xFFFDA4AF),
                        fontSize = 7.4.sp,
                        lineHeight = 8.4.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "${oppTens.size}/$safeTotal",
                        color = Color.White,
                        fontSize = 9.0.sp,
                        lineHeight = 9.8.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (oppTens.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            oppTens.forEach { CollectedTenChip(it) }
                        }
                    }
                    Text(
                        text = "· ${oppTricks}T",
                        color = Color(0xFFFFE4E6).copy(alpha = 0.90f),
                        fontSize = 7.6.sp,
                        lineHeight = 8.4.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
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
    fontFamily: FontFamily? = null,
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
        fontFamily = fontFamily,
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

internal data class ParlorMenuAction(
    val label: String,
    val checked: Boolean? = null,
    val accentColor: Color? = null,
    val onClick: () -> Unit
)

@Composable
internal fun ParlorTableMenuButton(
    seatCounts: List<Int> = emptyList(),
    selectedSeatCount: Int = 0,
    onSelectSeatCount: ((Int) -> Unit)? = null,
    extraActions: List<ParlorMenuAction> = emptyList(),
    onHostWifi: (() -> Unit)? = null,
    onJoinWifi: (() -> Unit)? = null,
    onNewDeal: (() -> Unit)? = null,
    onOpenRules: (() -> Unit)? = null,
    onExitLobby: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val hasSeatPicker = seatCounts.size > 1 && onSelectSeatCount != null
    val hasWifi = onHostWifi != null || onJoinWifi != null

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1A0F0A).copy(alpha = 0.88f))
                .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
        ) {
            Icon(
                imageVector = Icons.Filled.Menu,
                contentDescription = "Table Menu",
                tint = DeckColors.GoldAccent,
                modifier = Modifier.size(19.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(Color(0xFF1A110B))
        ) {
            if (extraActions.isNotEmpty()) {
                extraActions.forEach { action ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = action.label,
                                color = action.accentColor ?: DeckColors.GoldAccent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = if (action.checked != null) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = if (action.checked) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.3f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            expanded = false
                            action.onClick()
                        }
                    )
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            }

            if (hasSeatPicker) {
                seatCounts.forEach { count ->
                    val active = count == selectedSeatCount
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "$count Players",
                                color = if (active) DeckColors.GoldAccent else Color.White,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = if (active) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = DeckColors.GoldAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            expanded = false
                            onSelectSeatCount?.invoke(count)
                        }
                    )
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            }

            if (hasWifi) {
                onHostWifi?.let { host ->
                    DropdownMenuItem(
                        text = { Text("Host Wi-Fi Table", color = DeckColors.GoldAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Filled.Wifi, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(16.dp)) },
                        onClick = {
                            expanded = false
                            host()
                        }
                    )
                }
                onJoinWifi?.let { join ->
                    DropdownMenuItem(
                        text = { Text("Join Wi-Fi Table", color = Color.White, fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Filled.Wifi, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp)) },
                        onClick = {
                            expanded = false
                            join()
                        }
                    )
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
            }

            onNewDeal?.let { deal ->
                DropdownMenuItem(
                    text = { Text("New Deal", color = Color.White, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(16.dp)) },
                    onClick = {
                        expanded = false
                        deal()
                    }
                )
            }

            onOpenRules?.let { rules ->
                DropdownMenuItem(
                    text = { Text("Rules", color = Color.White, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.MenuBook, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(16.dp)) },
                    onClick = {
                        expanded = false
                        rules()
                    }
                )
            }

            onExitLobby?.let { exit ->
                DropdownMenuItem(
                    text = { Text("Exit to Lobby", color = Color(0xFFFDA4AF), fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(16.dp)) },
                    onClick = {
                        expanded = false
                        exit()
                    }
                )
            }
        }
    }
}

private val CARD_FLIGHT_EASING = CubicBezierEasing(0.20f, 0.86f, 0.30f, 1.0f)

internal data class TableCardFlightSpec(
    val id: Long,
    val fromKey: String,
    val toKey: String,
    val fromRootOffset: Offset? = null,
    val toRootOffset: Offset? = null,
    val card: PlayingCard? = null,
    val startFaceUp: Boolean = false,
    val endFaceUp: Boolean = false,
    val cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE,
    val cardWidthDp: Float = 40f,
    val durationMs: Int = 340,
    val delayMs: Int = 0,
    val arcLiftDp: Float = 36f,
    val startRotation: Float = -10f,
    val endRotation: Float = 3f,
    val startScale: Float = 0.72f,
    val midScale: Float = 1.20f,
    val endScale: Float = 0.96f,
    val glowColor: Color = DeckColors.GoldAccent,
    val showLandingRing: Boolean = true,
    val solidTint: Color? = null,
    val solidLabel: String? = null,
    val onLanded: (() -> Unit)? = null
)

@Stable
internal class TableCardFlightController {
    private var nextId: Long = 1L
    private val anchors = HashMap<String, Offset>()
    val flights = mutableStateListOf<TableCardFlightSpec>()
    var rootOrigin by mutableStateOf(Offset.Zero)
    var defaultCardBack by mutableStateOf(CardBackTheme.EMERALD_FILIGREE)

    fun registerAnchor(key: String, centerInRoot: Offset) {
        anchors[key] = centerInRoot
    }

    fun anchorInRoot(key: String): Offset? = anchors[key]

    fun clear() {
        flights.clear()
    }

    fun remove(id: Long) {
        val idx = flights.indexOfFirst { it.id == id }
        if (idx >= 0) flights.removeAt(idx)
    }

    fun launch(
        fromKey: String,
        toKey: String,
        card: PlayingCard? = null,
        startFaceUp: Boolean = false,
        endFaceUp: Boolean = card != null,
        fromRootOffset: Offset? = null,
        toRootOffset: Offset? = null,
        cardBack: CardBackTheme = defaultCardBack,
        cardWidthDp: Float = 40f,
        durationMs: Int = 340,
        delayMs: Int = 0,
        arcLiftDp: Float = 36f,
        startRotation: Float = -10f,
        endRotation: Float = 3f,
        startScale: Float = 0.74f,
        midScale: Float = 1.20f,
        endScale: Float = 0.96f,
        glowColor: Color = DeckColors.GoldAccent,
        showLandingRing: Boolean = true,
        solidTint: Color? = null,
        solidLabel: String? = null,
        onLanded: (() -> Unit)? = null
    ) {
        if (flights.size >= 24) {
            flights.removeAt(0)
        }
        val canFaceUp = card != null || solidTint != null
        flights.add(
            TableCardFlightSpec(
                id = nextId++,
                fromKey = fromKey,
                toKey = toKey,
                fromRootOffset = fromRootOffset,
                toRootOffset = toRootOffset,
                card = card,
                startFaceUp = startFaceUp && canFaceUp,
                endFaceUp = endFaceUp && canFaceUp,
                cardBack = cardBack,
                cardWidthDp = cardWidthDp,
                durationMs = durationMs.coerceIn(140, 900),
                delayMs = delayMs.coerceAtLeast(0),
                arcLiftDp = arcLiftDp,
                startRotation = startRotation,
                endRotation = endRotation,
                startScale = startScale,
                midScale = midScale,
                endScale = endScale,
                glowColor = glowColor,
                showLandingRing = showLandingRing,
                solidTint = solidTint,
                solidLabel = solidLabel,
                onLanded = onLanded
            )
        )
    }

    fun launchTrickSweep(
        plays: List<Pair<Int, PlayingCard>>,
        winnerSeat: Int,
        cardWidthDp: Float = 38f,
        isPickup: Boolean = false
    ) {
        if (plays.isEmpty()) return
        val targetKey = if (winnerSeat == 0) "player_hand" else "seat_$winnerSeat"
        val tint = if (isPickup) DeckColors.RoseLoss else DeckColors.EmeraldHighlight
        val mid = (plays.size - 1) * 0.5f
        plays.forEachIndexed { idx, (seat, card) ->
            val fromKey = if (anchors.containsKey("trick_$seat")) "trick_$seat" else "center"
            launch(
                fromKey = fromKey,
                toKey = targetKey,
                card = card,
                startFaceUp = true,
                endFaceUp = isPickup && winnerSeat == 0,
                cardWidthDp = cardWidthDp,
                durationMs = 350,
                delayMs = idx * 42,
                arcLiftDp = 30f + idx * 5f,
                startRotation = (idx - mid) * 7f,
                endRotation = if (winnerSeat == 0) (idx - mid) * 4f else (idx - mid) * 14f,
                startScale = 0.96f,
                midScale = 1.12f,
                endScale = 0.62f,
                glowColor = tint,
                showLandingRing = idx == plays.lastIndex
            )
        }
    }

    fun launchSeatPlay(
        fromSeat: Int,
        toKey: String = "center",
        card: PlayingCard? = null,
        faceUpAtEnd: Boolean = true,
        fromRootOffset: Offset? = null,
        cardWidthDp: Float = 40f,
        glowColor: Color = DeckColors.GoldAccent,
        onLanded: (() -> Unit)? = null
    ) {
        val fromKey = if (fromSeat == 0) "player_hand" else "seat_$fromSeat"
        val startFace = fromSeat == 0 && card != null
        val spinStart = when {
            fromSeat == 0 -> -6f
            fromSeat == 1 -> -16f
            else -> 14f
        }
        val restTilt = if (card != null) ((card.id.hashCode() and 0x7) - 3.5f) * 1.1f else 0f
        launch(
            fromKey = fromKey,
            toKey = toKey,
            card = card,
            startFaceUp = startFace,
            endFaceUp = faceUpAtEnd,
            fromRootOffset = fromRootOffset,
            cardWidthDp = cardWidthDp,
            durationMs = if (fromSeat == 0) 295 else 340,
            arcLiftDp = if (fromSeat == 0) 42f else 36f,
            startRotation = spinStart,
            endRotation = restTilt,
            startScale = if (fromSeat == 0) 0.96f else 0.72f,
            midScale = 1.22f,
            endScale = 0.98f,
            glowColor = glowColor,
            showLandingRing = true,
            onLanded = onLanded
        )
    }

    fun launchDrawToSeat(
        fromKey: String,
        toSeat: Int,
        card: PlayingCard? = null,
        startFaceUp: Boolean = false,
        cardWidthDp: Float = 38f,
        delayMs: Int = 0,
        onLanded: (() -> Unit)? = null
    ) {
        val toKey = if (toSeat == 0) "player_hand" else "seat_$toSeat"
        val endFace = toSeat == 0 && card != null
        launch(
            fromKey = fromKey,
            toKey = toKey,
            card = card,
            startFaceUp = startFaceUp,
            endFaceUp = endFace,
            cardWidthDp = cardWidthDp,
            durationMs = if (toSeat == 0) 320 else 330,
            delayMs = delayMs,
            arcLiftDp = if (toSeat == 0) 34f else 32f,
            startRotation = -6f,
            endRotation = if (toSeat == 0) 2f else if (toSeat == 1) -12f else 12f,
            startScale = 0.92f,
            midScale = 1.18f,
            endScale = if (toSeat == 0) 1.02f else 0.62f,
            glowColor = DeckColors.EmeraldHighlight,
            showLandingRing = toSeat != 0,
            onLanded = onLanded
        )
    }

    internal fun resolveLocal(key: String, rootOverride: Offset?, size: IntSize): Offset {
        if (rootOverride != null) return rootOverride - rootOrigin
        anchors[key]?.let { return it - rootOrigin }
        if (key.startsWith("trick_")) {
            anchors["center"]?.let { return it - rootOrigin }
        }
        val fallbackKey = when (key) {
            "seat_0" -> "slot_player"
            "player_hand" -> "slot_dock"
            "center", "stock", "discard" -> "slot_center"
            "seat_dealer", "dealer" -> "slot_top"
            else -> if (key.startsWith("seat_")) "slot_top" else null
        }
        if (fallbackKey != null) {
            anchors[fallbackKey]?.let { base ->
                val local = base - rootOrigin
                val w = size.width.toFloat().coerceAtLeast(1f)
                return when (key) {
                    "stock" -> local - Offset(w * 0.045f, 0f)
                    "discard" -> local + Offset(w * 0.025f, 0f)
                    else -> local
                }
            }
        }
        val w = size.width.toFloat().coerceAtLeast(1f)
        val h = size.height.toFloat().coerceAtLeast(1f)
        return when (key) {
            "stock" -> Offset(w * 0.41f, h * 0.49f)
            "discard" -> Offset(w * 0.50f, h * 0.49f)
            "player_hand", "slot_dock" -> Offset(w * 0.56f, h * 0.87f)
            "seat_0", "slot_player" -> Offset(w * 0.11f, h * 0.86f)
            "slot_left" -> Offset(w * 0.12f, h * 0.46f)
            "slot_right" -> Offset(w * 0.88f, h * 0.46f)
            "slot_top", "seat_dealer", "dealer" -> Offset(w * 0.50f, h * 0.22f)
            else -> Offset(w * 0.50f, h * 0.48f)
        }
    }
}

internal val LocalCardFlightController = staticCompositionLocalOf<TableCardFlightController?> { null }

@Composable
internal fun rememberCardFlightController(cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE): TableCardFlightController {
    val controller = remember { TableCardFlightController() }
    controller.defaultCardBack = cardBack
    return controller
}

@Composable
internal fun Modifier.cardFlightAnchor(key: String): Modifier {
    val controller = LocalCardFlightController.current ?: return this
    return this.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            val b = coords.boundsInRoot()
            if (b.width > 1f && b.height > 1f) {
                controller.registerAnchor(key, b.center)
            }
        }
    }
}

@Composable
internal fun TableCardFlightOverlay(
    controller: TableCardFlightController,
    modifier: Modifier = Modifier
) {
    var overlaySize by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    controller.rootOrigin = coords.positionInRoot()
                    overlaySize = coords.size
                }
            }
            .graphicsLayer { clip = false }
    ) {
        if (overlaySize.width > 0 && overlaySize.height > 0) {
            controller.flights.forEach { spec ->
                key(spec.id) {
                    FlyingCardActor(
                        spec = spec,
                        controller = controller,
                        overlaySize = overlaySize,
                        onFinished = { finishedId -> controller.remove(finishedId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FlyingCardActor(
    spec: TableCardFlightSpec,
    controller: TableCardFlightController,
    overlaySize: IntSize,
    onFinished: (Long) -> Unit
) {
    val localDensity = LocalDensity.current
    val start = remember(spec.id) { controller.resolveLocal(spec.fromKey, spec.fromRootOffset, overlaySize) }
    val end = remember(spec.id) { controller.resolveLocal(spec.toKey, spec.toRootOffset, overlaySize) }
    val progress = remember(spec.id) { Animatable(0f) }
    val ringProgress = remember(spec.id) { Animatable(0f) }
    var visible by remember(spec.id) { mutableStateOf(spec.delayMs == 0) }
    var landed by remember(spec.id) { mutableStateOf(false) }

    LaunchedEffect(spec.id) {
        try {
            if (spec.delayMs > 0) {
                delay(spec.delayMs.toLong())
            }
            visible = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = spec.durationMs, easing = CARD_FLIGHT_EASING)
            )
            landed = true
            spec.onLanded?.invoke()
            if (spec.showLandingRing) {
                ringProgress.animateTo(1f, tween(durationMillis = 190, easing = FastOutSlowInEasing))
            }
        } finally {
            if (!landed) {
                spec.onLanded?.invoke()
            }
            onFinished(spec.id)
        }
    }

    if (!visible) return

    val cardW = spec.cardWidthDp.dp
    val cardH = cardW * 1.46f
    val halfWPx = with(localDensity) { (cardW * 0.5f).toPx() }
    val halfHPx = with(localDensity) { (cardH * 0.5f).toPx() }
    val arcLiftPx = with(localDensity) { spec.arcLiftDp.dp.toPx() }

    val dx = end.x - start.x
    val dy = end.y - start.y
    val dist = hypot(dx, dy)
    val scaledLift = (arcLiftPx * (dist / 260f).coerceIn(0.65f, 1.55f)).coerceAtMost(with(localDensity) { 96.dp.toPx() })
    val lateralCurve = if (abs(dx) < abs(dy) * 0.40f) {
        (if (dx >= 0f) 1f else -1f) * scaledLift * 0.34f
    } else {
        0f
    }
    val ctrlX = (start.x + end.x) * 0.5f + lateralCurve
    val ctrlY = (start.y + end.y) * 0.5f - scaledLift

    val t = progress.value.coerceIn(0f, 1f)
    val inv = 1f - t
    val curX = inv * inv * start.x + 2f * inv * t * ctrlX + t * t * end.x
    val curY = inv * inv * start.y + 2f * inv * t * ctrlY + t * t * end.y
    val bell = sin(t * PI).toFloat().coerceIn(0f, 1f)

    val baseScale = spec.startScale + (spec.endScale - spec.startScale) * t
    val peakBoost = (spec.midScale - maxOf(spec.startScale, spec.endScale)).coerceAtLeast(0.06f)
    val curScale = baseScale + peakBoost * bell
    val curRotZ = spec.startRotation + (spec.endRotation - spec.startRotation) * t + bell * (if (dx >= 0f) 6f else -6f)
    val curPitchX = bell * 16f

    val flips = spec.startFaceUp != spec.endFaceUp
    val flipT = if (flips) FastOutSlowInEasing.transform(((t - 0.16f) / 0.62f).coerceIn(0f, 1f)) else 0f
    val rawAngleY = flipT * 180f
    val showingFace = if (!flips) spec.startFaceUp else if (rawAngleY <= 90f) spec.startFaceUp else spec.endFaceUp
    val curRotY = if (!flips) 0f else if (rawAngleY <= 90f) rawAngleY else rawAngleY - 180f

    val cardAlpha = when {
        landed -> 0f
        t < 0.08f -> (t / 0.08f).coerceIn(0.35f, 1f)
        t > 0.90f -> ((1f - t) / 0.10f).coerceIn(0.15f, 1f)
        else -> 1f
    }
    val shadowOffsetPx = with(localDensity) { (3.dp + (15.dp * bell)).toPx() }

    if (spec.showLandingRing && (t >= 0.78f || landed)) {
        val rt = if (landed) ringProgress.value else ((t - 0.78f) / 0.22f) * 0.28f
        val rAlpha = (1f - rt).coerceIn(0f, 1f) * 0.68f
        val ringR = halfWPx * (0.65f + rt * 1.15f)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = spec.glowColor.copy(alpha = rAlpha),
                radius = ringR,
                center = end,
                style = Stroke(width = (3.2f - rt * 2.0f).coerceAtLeast(1f))
            )
        }
    }

    if (!landed) {
        // Soft elevated drop shadow projected onto the felt
        Box(
            modifier = Modifier
                .size(width = cardW, height = cardH)
                .graphicsLayer {
                    translationX = curX - halfWPx + shadowOffsetPx * 0.18f
                    translationY = curY - halfHPx + shadowOffsetPx
                    scaleX = curScale * (0.94f - bell * 0.08f)
                    scaleY = curScale * (0.94f - bell * 0.08f)
                    rotationZ = curRotZ
                    alpha = (0.34f * (0.45f + bell * 0.55f)) * cardAlpha
                }
                .background(Color.Black, RoundedCornerShape(8.dp))
        )

        // Flying playing card with true 3D flip + subtle accent flight rim
        Box(
            modifier = Modifier
                .size(width = cardW, height = cardH)
                .graphicsLayer {
                    translationX = curX - halfWPx
                    translationY = curY - halfHPx
                    scaleX = curScale
                    scaleY = curScale
                    rotationZ = curRotZ
                    rotationX = curPitchX
                    rotationY = curRotY
                    cameraDistance = 14f * this.density
                    alpha = cardAlpha
                    clip = false
                }
                .drawBehind {
                    if (bell > 0.05f) {
                        drawRoundRect(
                            color = spec.glowColor.copy(alpha = bell * 0.58f),
                            topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                            size = Size(this.size.width + 4.dp.toPx(), this.size.height + 4.dp.toPx()),
                            cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx()),
                            style = Stroke(width = 1.8.dp.toPx())
                        )
                    }
                }
        ) {
            if (showingFace && spec.card != null) {
                OriginalPlayingCardView(
                    card = spec.card,
                    isPlayable = true,
                    isCompactTrick = true,
                    cardWidth = cardW
                )
            } else if (showingFace && spec.solidTint != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = spec.solidTint,
                    border = BorderStroke(1.5.dp, Color.White),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = spec.solidLabel.orEmpty(),
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = (spec.cardWidthDp * 0.30f).coerceIn(10f, 16f).sp,
                            maxLines = 1
                        )
                    }
                }
            } else {
                FaceDownCardView(
                    isSmall = cardW < 46.dp,
                    cardBack = spec.cardBack,
                    cardWidth = cardW
                )
            }
        }
    }
}

@Composable
internal fun AnimatedStockPile(
    count: Int,
    cardBack: CardBackTheme,
    cardWidth: Dp,
    highlight: Boolean = false,
    anchorKey: String = "stock",
    highlightColor: Color = DeckColors.EmeraldHighlight,
    modifier: Modifier = Modifier
) {
    val cardH = cardWidth * 1.46f
    val recoilScale = remember { Animatable(1f) }
    val recoilY = remember { Animatable(0f) }
    var prevCount by remember { mutableIntStateOf(count) }

    LaunchedEffect(count) {
        val delta = count - prevCount
        prevCount = count
        if (delta == 0) return@LaunchedEffect
        if (delta < 0) {
            launch { recoilY.animateTo(-5f, tween(70)); recoilY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
            recoilScale.animateTo(0.91f, tween(70))
            recoilScale.animateTo(1.06f, tween(95))
            recoilScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
        } else {
            recoilScale.animateTo(1.12f, tween(90))
            recoilScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
        }
    }

    val pulse = if (highlight) {
        val inf = rememberInfiniteTransition(label = "stock_pulse")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(920, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "stock_p"
        )
        p
    } else 0f

    val corner = if (cardWidth < 42.dp) 6.dp else 9.dp
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .cardFlightAnchor(anchorKey)
            .graphicsLayer {
                val sc = recoilScale.value * (1f + pulse * 0.032f)
                scaleX = sc
                scaleY = sc
                translationY = recoilY.value
                clip = false
            }
    ) {
        if (count > 8) {
            Box(
                modifier = Modifier
                    .offset(x = (-3).dp, y = 3.dp)
                    .size(width = cardWidth, height = cardH)
                    .background(Color(0xFFB5A790), RoundedCornerShape(corner))
                    .border(0.6.dp, Color(0xFF3E3426), RoundedCornerShape(corner))
            )
        }
        if (count > 1) {
            Box(
                modifier = Modifier
                    .offset(x = (-1.5).dp, y = 1.5.dp)
                    .size(width = cardWidth, height = cardH)
                    .background(Color(0xFFD8CCB6), RoundedCornerShape(corner))
                    .border(0.6.dp, Color(0xFF5A4C39), RoundedCornerShape(corner))
            )
        }
        Box(
            modifier = if (highlight) {
                Modifier
                    .border(
                        width = (1.6f + pulse * 0.9f).dp,
                        color = highlightColor.copy(alpha = 0.68f + pulse * 0.32f),
                        shape = RoundedCornerShape(corner + 1.dp)
                    )
                    .padding(1.dp)
            } else {
                Modifier
            }
        ) {
            FaceDownCardView(isSmall = cardWidth < 46.dp, cardBack = cardBack, cardWidth = cardWidth)
        }
    }
}

@Composable
internal fun AnimatedDiscardPile(
    topCard: PlayingCard?,
    underCard: PlayingCard? = null,
    pileSize: Int = if (topCard != null) 1 else 0,
    cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE,
    cardWidth: Dp,
    highlightColor: Color? = null,
    isDropTarget: Boolean = false,
    anchorKey: String = "discard",
    modifier: Modifier = Modifier
) {
    val cardH = cardWidth * 1.46f
    val landScale = remember { Animatable(1f) }
    val flashAlpha = remember { Animatable(0f) }
    val changeKey = "${topCard?.id.orEmpty()}:$pileSize"
    var seenKey by remember { mutableStateOf(changeKey) }

    LaunchedEffect(changeKey) {
        if (changeKey == seenKey) return@LaunchedEffect
        seenKey = changeKey
        if (topCard != null) {
            launch {
                flashAlpha.snapTo(0.90f)
                flashAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
            }
            landScale.snapTo(1.16f)
            landScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }

    val pulse = if (highlightColor != null) {
        val inf = rememberInfiniteTransition(label = "discard_pulse")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(if (isDropTarget) 460 else 960, easing = FastOutSlowInEasing),
                RepeatMode.Reverse
            ),
            label = "discard_p"
        )
        p
    } else 0f

    val topTilt = remember(topCard?.id) {
        if (topCard == null) 0f else ((topCard.id.hashCode() and 0x7) - 3.5f) * 0.9f
    }
    val underTilt = remember(underCard?.id) {
        if (underCard == null) -6.5f else if ((underCard.id.hashCode() and 1) == 0) -7.2f else 6.4f
    }
    val corner = if (cardWidth < 42.dp) 6.dp else 9.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .cardFlightAnchor(anchorKey)
            .graphicsLayer {
                val sc = landScale.value * (1f + pulse * if (isDropTarget) 0.055f else 0.028f)
                scaleX = sc
                scaleY = sc
                clip = false
            }
    ) {
        if (pileSize > 2) {
            Box(
                modifier = Modifier
                    .rotate(if (underTilt < 0f) 5.2f else -5.2f)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(width = cardWidth, height = cardH)
                    .background(Color(0xFFCFC3AD), RoundedCornerShape(corner))
                    .border(0.7.dp, Color(0xFF7B6B54), RoundedCornerShape(corner))
            )
        }
        if (underCard != null && pileSize > 1) {
            Box(
                modifier = Modifier
                    .rotate(underTilt)
                    .offset(x = (-1.5).dp, y = 1.dp)
                    .graphicsLayer { alpha = 0.88f }
            ) {
                OriginalPlayingCardView(
                    card = underCard,
                    isPlayable = false,
                    isCompactTrick = true,
                    cardWidth = cardWidth
                )
            }
        }
        Box(
            modifier = Modifier
                .rotate(topTilt)
                .then(
                    if (highlightColor != null) {
                        Modifier
                            .border(
                                width = ((if (isDropTarget) 2.2f else 1.5f) + pulse * 0.8f).dp,
                                color = highlightColor.copy(alpha = 0.68f + pulse * 0.32f),
                                shape = RoundedCornerShape(corner + 1.dp)
                            )
                            .padding(1.dp)
                    } else {
                        Modifier
                    }
                )
                .drawBehind {
                    if (flashAlpha.value > 0.02f) {
                        drawRoundRect(
                            color = DeckColors.GoldAccent.copy(alpha = flashAlpha.value),
                            topLeft = Offset(-2.5.dp.toPx(), -2.5.dp.toPx()),
                            size = Size(this.size.width + 5.dp.toPx(), this.size.height + 5.dp.toPx()),
                            cornerRadius = CornerRadius((corner + 2.dp).toPx(), (corner + 2.dp).toPx()),
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }
                }
        ) {
            if (topCard != null) {
                OriginalPlayingCardView(
                    card = topCard,
                    isPlayable = highlightColor != null || isDropTarget,
                    isCompactTrick = true,
                    cardWidth = cardWidth
                )
            } else {
                FaceDownCardView(isSmall = true, cardBack = cardBack, cardWidth = cardWidth)
            }
        }
    }
}

@Composable
internal fun FlipRevealCard(
    card: PlayingCard,
    faceUp: Boolean,
    cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE,
    cardWidth: Dp = 54.dp,
    isPlayable: Boolean = false,
    isCompactTrick: Boolean = true,
    entryOffsetY: Float = -30f,
    cardKey: Any = card.id,
    modifier: Modifier = Modifier
) {
    val entryT = remember(cardKey) { Animatable(0f) }
    val flipAngle = remember(cardKey) { Animatable(if (faceUp) 0f else 180f) }

    LaunchedEffect(cardKey) {
        entryT.animateTo(1f, tween(durationMillis = 270, easing = CARD_FLIGHT_EASING))
    }
    LaunchedEffect(faceUp) {
        flipAngle.animateTo(
            targetValue = if (faceUp) 0f else 180f,
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
        )
    }

    val t = entryT.value
    val angle = flipAngle.value
    val showFront = angle <= 90f
    val rotY = if (showFront) angle else angle - 180f
    val flipLift = sin((angle / 180f) * PI).toFloat()

    Box(
        modifier = modifier.graphicsLayer {
            translationY = entryOffsetY * (1f - t) - flipLift * 8f
            val sc = (0.78f + 0.22f * t) + flipLift * 0.08f
            scaleX = sc
            scaleY = sc
            alpha = (0.25f + 0.75f * t).coerceIn(0f, 1f)
            rotationY = rotY
            cameraDistance = 14f * this.density
            clip = false
        }
    ) {
        if (showFront) {
            OriginalPlayingCardView(
                card = card,
                isPlayable = isPlayable,
                isCompactTrick = isCompactTrick,
                cardWidth = cardWidth
            )
        } else {
            FaceDownCardView(
                isSmall = isCompactTrick,
                cardBack = cardBack,
                cardWidth = cardWidth
            )
        }
    }
}

@Composable
internal fun AnimatedPileCountText(
    text: String,
    color: Color,
    fontSize: TextUnit = 9.5.sp,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(140)) + slideInVertically(tween(160)) { -it / 2 })
                .togetherWith(fadeOut(tween(110)) + slideOutVertically(tween(130)) { it / 2 })
        },
        label = "pile_count_text",
        modifier = modifier
    ) { value ->
        Text(
            text = value,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            maxLines = 1,
            softWrap = false
        )
    }
}

internal val LocalRoomTheme = staticCompositionLocalOf { RoomTheme.MAHOGANY_PARLOR }

internal fun RoomTheme.portraitRoomDrawable(): Int = when (this) {
    RoomTheme.MAHOGANY_PARLOR -> R.drawable.room_mahogany_parlor
    RoomTheme.ROYAL_VIP -> R.drawable.room_royal_vip
    RoomTheme.HERITAGE_TEAK -> R.drawable.room_heritage_teak
    RoomTheme.MIDNIGHT_SUITE -> R.drawable.room_midnight_suite
}

internal fun RoomTheme.landscapeRoomDrawable(): Int = when (this) {
    RoomTheme.MAHOGANY_PARLOR -> R.drawable.room_mahogany_parlor_land
    RoomTheme.ROYAL_VIP -> R.drawable.room_royal_vip_land
    RoomTheme.HERITAGE_TEAK -> R.drawable.room_heritage_teak_land
    RoomTheme.MIDNIGHT_SUITE -> R.drawable.room_midnight_suite_land
}

internal fun RoomTheme.wideRoomDrawable(): Int = when (this) {
    RoomTheme.MAHOGANY_PARLOR -> R.drawable.room_mahogany_parlor_wide
    RoomTheme.ROYAL_VIP -> R.drawable.room_royal_vip_wide
    RoomTheme.HERITAGE_TEAK -> R.drawable.room_heritage_teak_wide
    RoomTheme.MIDNIGHT_SUITE -> R.drawable.room_midnight_suite_wide
}

internal fun RoomTheme.landscapeScale(): Float = when (this) {
    RoomTheme.MAHOGANY_PARLOR -> 1.12f
    RoomTheme.ROYAL_VIP -> 1.26f
    RoomTheme.HERITAGE_TEAK -> 1.14f
    RoomTheme.MIDNIGHT_SUITE -> 1.32f
}

internal fun RoomTheme.landscapePivotY(): Float = when (this) {
    RoomTheme.MAHOGANY_PARLOR -> 0.96f
    RoomTheme.ROYAL_VIP -> 0.96f
    RoomTheme.HERITAGE_TEAK -> 0.96f
    RoomTheme.MIDNIGHT_SUITE -> 0.98f
}

internal enum class FlashResultKind {
    WIN,
    LOSS,
    PUSH
}

internal data class TableFlashResult(
    val title: String,
    val detail: String,
    val kind: FlashResultKind,
    val nonce: Long = System.nanoTime()
)

internal fun RoomTheme.displayTitle(): String = when (this) {
    RoomTheme.MAHOGANY_PARLOR -> "Mahogany Parlor"
    RoomTheme.ROYAL_VIP -> "Royal VIP"
    RoomTheme.HERITAGE_TEAK -> "Heritage Teak"
    RoomTheme.MIDNIGHT_SUITE -> "Midnight Suite"
}

internal enum class CasinoButtonStyle {
    GOLD,
    EMERALD,
    DARK,
    SAPPHIRE
}

@Composable
internal fun CasinoActionButton(
    label: String,
    style: CasinoButtonStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 36.dp
) {
    val bgBrush = when (style) {
        CasinoButtonStyle.GOLD -> Brush.verticalGradient(
            listOf(Color(0xFFFFF1BA), Color(0xFFE7BA4E), Color(0xFFB8811D))
        )
        CasinoButtonStyle.EMERALD -> Brush.verticalGradient(
            listOf(Color(0xFF4ADE80), Color(0xFF10B981), Color(0xFF047857))
        )
        CasinoButtonStyle.SAPPHIRE -> Brush.verticalGradient(
            listOf(Color(0xFF60A5FA), Color(0xFF2563EB), Color(0xFF1D4ED8))
        )
        CasinoButtonStyle.DARK -> Brush.verticalGradient(
            listOf(Color(0xFF2F231C), Color(0xFF1A120E), Color(0xFF110B08))
        )
    }
    val borderBrush = when (style) {
        CasinoButtonStyle.GOLD -> Brush.verticalGradient(listOf(Color(0xFFFFF9DC), Color(0xFF8C5D11)))
        CasinoButtonStyle.EMERALD -> Brush.verticalGradient(listOf(Color(0xFFA7F3D0), Color(0xFF064E3B)))
        CasinoButtonStyle.SAPPHIRE -> Brush.verticalGradient(listOf(Color(0xFFBFDBFE), Color(0xFF1E3A8A)))
        CasinoButtonStyle.DARK -> Brush.verticalGradient(listOf(Color(0xFFB69148), Color(0xFF4B3721)))
    }
    val textColor = when (style) {
        CasinoButtonStyle.GOLD -> Color(0xFF1E1205)
        CasinoButtonStyle.EMERALD -> Color(0xFF032316)
        CasinoButtonStyle.SAPPHIRE -> Color.White
        CasinoButtonStyle.DARK -> Color(0xFFF5E6C3)
    }
    val shape = RoundedCornerShape(999.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .shadow(if (enabled) 7.dp else 0.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(1.15.dp, borderBrush), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .drawBehind {
                // Soft fading top specular sheen for machined casino hardware without a harsh oval line
                val sheenH = (size.height * 0.48f).coerceAtLeast(4f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (style == CasinoButtonStyle.DARK) 0.14f else 0.24f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = sheenH
                    ),
                    topLeft = Offset(1.5.dp.toPx(), 1.dp.toPx()),
                    size = Size((size.width - 3.dp.toPx()).coerceAtLeast(4f), sheenH),
                    cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                )
            }
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 11.sp,
            letterSpacing = 0.65.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun FeltHandLabel(
    title: String,
    rankTag: String? = null,
    accent: Color = DeckColors.GoldAccent,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
    ) {
        Text(
            text = title.uppercase(),
            color = accent.copy(alpha = 0.94f),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            letterSpacing = 1.6.sp,
            maxLines = 1,
            softWrap = false
        )
        if (!rankTag.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF071B13).copy(alpha = 0.78f))
                    .border(0.75.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 7.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = rankTag.uppercase(),
                    color = Color(0xFFFFF5D6),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.0.sp,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
internal fun BettingRingZone(
    label: String,
    chipAmount: Int?,
    active: Boolean = true,
    emptyCenterText: String? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    ringSize: Dp = 54.dp,
    compact: Boolean = false
) {
    val metalAccent = Color(LocalRoomTheme.current.metalAccentHex)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp),
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ringSize)
                .clip(CircleShape)
                .background(
                    if (chipAmount != null) Color.Black.copy(alpha = 0.24f)
                    else Color.Black.copy(alpha = 0.14f)
                )
                .drawBehind {
                    val r = size.minDimension * 0.5f - 2.dp.toPx()
                    val dash = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
                    drawCircle(
                        color = metalAccent.copy(alpha = if (active) 0.72f else 0.30f),
                        radius = r,
                        style = Stroke(width = 1.3.dp.toPx(), pathEffect = dash)
                    )
                    drawCircle(
                        color = metalAccent.copy(alpha = if (active) 0.22f else 0.10f),
                        radius = r - 4.dp.toPx(),
                        style = Stroke(width = 0.8.dp.toPx())
                    )
                }
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        ) {
            if (chipAmount != null) {
                ClayPokerChipButton(
                    amount = chipAmount,
                    selected = true,
                    enabled = onClick != null,
                    dimWhenDisabled = false,
                    compact = compact,
                    onClick = { onClick?.invoke() }
                )
            } else if (!emptyCenterText.isNullOrBlank()) {
                Text(
                    text = emptyCenterText,
                    color = metalAccent.copy(alpha = if (active) 0.78f else 0.42f),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                VectorDiamondOrnament(
                    color = metalAccent.copy(alpha = if (active) 0.36f else 0.20f),
                    size = 7.dp
                )
            }
        }
        Text(
            text = label.uppercase(),
            color = metalAccent.copy(alpha = if (chipAmount != null) 0.90f else 0.52f),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 7.2.sp,
            letterSpacing = 1.2.sp,
            maxLines = 1
        )
    }
}

@Composable
internal fun CasinoConsoleBar(
    bankrollText: String,
    stakeText: String,
    statusLabel: String,
    statusValue: String,
    modifier: Modifier = Modifier
) {
    val metalAccent = Color(LocalRoomTheme.current.metalAccentHex)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF281A12).copy(alpha = 0.95f), Color(0xFF130C08).copy(alpha = 0.96f))
                )
            )
            .border(BorderStroke(1.dp, metalAccent.copy(alpha = 0.48f)), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = "BANKROLL",
                    color = metalAccent.copy(alpha = 0.62f),
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Text(
                    text = bankrollText,
                    color = Color(0xFFFFF3C4),
                    fontFamily = FontFamily.Serif,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(metalAccent.copy(alpha = 0.24f))
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "ACTIVE BET",
                    color = metalAccent.copy(alpha = 0.62f),
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Text(
                    text = stakeText,
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(22.dp)
                    .background(metalAccent.copy(alpha = 0.24f))
            )
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.widthIn(min = 56.dp)
            ) {
                Text(
                    text = statusLabel.uppercase(),
                    color = metalAccent.copy(alpha = 0.62f),
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.End
                )
                val isWinDelta = statusValue.startsWith("+")
                val isLossDelta = statusValue.startsWith("-")
                if (isWinDelta || isLossDelta) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (isWinDelta) Color(0xFF064E3B).copy(alpha = 0.90f)
                                else Color(0xFF7F1D1D).copy(alpha = 0.88f)
                            )
                            .border(
                                width = 0.8.dp,
                                color = if (isWinDelta) Color(0xFF34D399).copy(alpha = 0.65f)
                                else Color(0xFFFB7185).copy(alpha = 0.65f),
                                shape = RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = statusValue,
                            color = if (isWinDelta) Color(0xFFA7F3D0) else Color(0xFFFECDD3),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.End
                        )
                    }
                } else {
                    Text(
                        text = statusValue,
                        color = metalAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

/**
 * Fixed-height slot preventing any vertical jumping when flash result banners animate in/out.
 */
@Composable
internal fun FlashResultSlot(
    result: TableFlashResult?,
    modifier: Modifier = Modifier,
    slotHeight: Dp = 54.dp,
    compact: Boolean = false
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(slotHeight)
    ) {
        FlashResultBanner(result = result, compact = compact)
    }
}

@Composable
internal fun FlashResultBanner(
    result: TableFlashResult?,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val bgBrush = when (result?.kind) {
        FlashResultKind.WIN -> Brush.horizontalGradient(
            listOf(Color(0xF5043628), Color(0xFC0A5C48), Color(0xF5043628))
        )
        FlashResultKind.LOSS -> Brush.horizontalGradient(
            listOf(Color(0xF53B080A), Color(0xFC6E1418), Color(0xF53B080A))
        )
        FlashResultKind.PUSH -> Brush.horizontalGradient(
            listOf(Color(0xF53A1804), Color(0xFC683009), Color(0xF53A1804))
        )
        null -> Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }
    val borderBrush = when (result?.kind) {
        FlashResultKind.WIN -> Brush.linearGradient(
            listOf(Color(0xFFFFF6CE), Color(0xFFDAA93B), Color(0xFFFFF0AE))
        )
        FlashResultKind.LOSS -> Brush.linearGradient(
            listOf(Color(0xFFFFC1CC), Color(0xFFDC2626), Color(0xFFFB7185))
        )
        FlashResultKind.PUSH -> Brush.linearGradient(
            listOf(Color(0xFFFEF08A), Color(0xFFD97706), Color(0xFFFDE68A))
        )
        null -> Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
    }
    val titleColor = when (result?.kind) {
        FlashResultKind.WIN -> Color(0xFFFFF5CE)
        FlashResultKind.LOSS -> Color(0xFFFFE4E6)
        FlashResultKind.PUSH -> Color(0xFFFEF3C7)
        null -> Color.White
    }
    val gemColor = when (result?.kind) {
        FlashResultKind.WIN -> Color(0xFFF6D574)
        FlashResultKind.LOSS -> Color(0xFFFB7185)
        FlashResultKind.PUSH -> Color(0xFFFBBF24)
        null -> Color.Transparent
    }

    val sheenProgress = remember { Animatable(0f) }
    LaunchedEffect(result?.nonce) {
        if (result != null) {
            sheenProgress.snapTo(0f)
            sheenProgress.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
        }
    }

    AnimatedVisibility(
        visible = result != null,
        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f)),
        exit = fadeOut(tween(240)) + scaleOut(targetScale = 0.90f, animationSpec = tween(220)),
        modifier = modifier
    ) {
        if (result != null) {
            val shape = RoundedCornerShape(14.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .shadow(18.dp, shape, ambientColor = gemColor, spotColor = Color.Black)
                    .clip(shape)
                    .background(bgBrush)
                    .border(BorderStroke(1.6.dp, borderBrush), shape)
                    .drawBehind {
                        // Subtle inner hairline gold frame + diagonal metallic sheen sweep
                        val inset = 2.6.dp.toPx()
                        drawRoundRect(
                            color = gemColor.copy(alpha = 0.34f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2f, size.height - inset * 2f),
                            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                            style = Stroke(width = 0.75.dp.toPx())
                        )
                        val p = sheenProgress.value
                        if (p > 0f && p < 1f) {
                            val sx = -size.width * 0.25f + p * size.width * 1.5f
                            val band = size.width * 0.24f
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.26f), Color.Transparent),
                                    startX = sx,
                                    endX = sx + band
                                ),
                                topLeft = Offset(sx, 0f),
                                size = Size(band, size.height)
                            )
                        }
                    }
                    .padding(horizontal = if (compact) 14.dp else 16.dp, vertical = if (compact) 4.dp else 7.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
                ) {
                    VectorDiamondOrnament(color = gemColor, size = if (compact) 6.dp else 8.dp)
                    if (compact) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = result.title,
                                color = titleColor,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.8.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (result.detail.isNotBlank()) {
                                Text(
                                    text = "·  ${result.detail}",
                                    color = titleColor.copy(alpha = 0.86f),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.25.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = result.title,
                                color = titleColor,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.5.sp,
                                letterSpacing = 1.1.sp,
                                maxLines = 1
                            )
                            if (result.detail.isNotBlank()) {
                                Text(
                                    text = result.detail,
                                    color = titleColor.copy(alpha = 0.84f),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.35.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    VectorDiamondOrnament(color = gemColor, size = if (compact) 6.dp else 8.dp)
                }
            }
        }
    }
}

/**
 * Engraved brushed-brass dealer plaque inlaid directly onto the far curved wood table rail.
 */
@Composable
internal fun BrassRailNameplate(
    name: String,
    badgeText: String? = null,
    modifier: Modifier = Modifier
) {
    val room = LocalRoomTheme.current
    val brassPalette = when (room) {
        RoomTheme.MIDNIGHT_SUITE -> listOf(
            Color(0xFFE7EEF6),
            Color(0xFFC3D0DF),
            Color(0xFF94A7BC)
        )
        RoomTheme.HERITAGE_TEAK -> listOf(
            Color(0xFFF6D7AC),
            Color(0xFFD5A160),
            Color(0xFFA06D32)
        )
        RoomTheme.ROYAL_VIP -> listOf(
            Color(0xFFFFF1BE),
            Color(0xFFE0B85A),
            Color(0xFFA87A20)
        )
        RoomTheme.MAHOGANY_PARLOR -> listOf(
            Color(0xFFFAEBBC),
            Color(0xFFD9B25A),
            Color(0xFF9E7524)
        )
    }
    val outerRimColor = when (room) {
        RoomTheme.MIDNIGHT_SUITE -> Color(0xFF475569)
        else -> Color(0xFF3E260C)
    }
    val rivetColor = when (room) {
        RoomTheme.MIDNIGHT_SUITE -> Color(0xFF64748B)
        else -> Color(0xFF5D3C12)
    }
    val plateShape = RoundedCornerShape(7.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = plateShape,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(plateShape)
            .background(Brush.verticalGradient(brassPalette))
            .border(BorderStroke(1.25.dp, outerRimColor), plateShape)
            .drawBehind {
                // Fine horizontal brushed-metal grain lines
                val lightGrain = Color.White.copy(alpha = 0.14f)
                val darkGrain = Color(0xFF2B1A08).copy(alpha = 0.08f)
                val step = 3.dp.toPx()
                var y = step
                var flip = false
                while (y < size.height - 1.dp.toPx()) {
                    drawLine(
                        color = if (flip) lightGrain else darkGrain,
                        start = Offset(2.dp.toPx(), y),
                        end = Offset(size.width - 2.dp.toPx(), y),
                        strokeWidth = 0.7f
                    )
                    flip = !flip
                    y += step
                }
                // Inner recessed bevel highlight frame
                val inset = 2.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.36f),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                    style = Stroke(width = 0.75.dp.toPx())
                )
                // Turned left & right brass corner rivets with subtle screw slots
                val rivetR = 1.9.dp.toPx()
                val cy = size.height * 0.5f
                listOf(7.dp.toPx(), size.width - 7.dp.toPx()).forEach { cx ->
                    drawCircle(
                        color = rivetColor.copy(alpha = 0.88f),
                        radius = rivetR,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.48f),
                        radius = rivetR * 0.50f,
                        center = Offset(cx - 0.5f, cy - 0.5f)
                    )
                    drawLine(
                        color = Color(0xFF1F1205).copy(alpha = 0.65f),
                        start = Offset(cx - rivetR * 0.65f, cy + 0.3f),
                        end = Offset(cx + rivetR * 0.65f, cy - 0.3f),
                        strokeWidth = 0.8f
                    )
                }
            }
            .padding(horizontal = 15.dp, vertical = 3.5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                text = name,
                color = Color(0xFF231407),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                fontSize = 10.5.sp,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            val cleanBadge = badgeText?.trim().orEmpty()
            if (cleanBadge.isNotEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF0E2B1E))
                        .border(BorderStroke(0.8.dp, Color(0xFF5A3E14)), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = cleanBadge,
                        color = Color(0xFFD7F8E3),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 7.8.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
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
    flightController: TableCardFlightController? = null,
    roomTheme: RoomTheme = LocalRoomTheme.current,
    tableStyle: PortraitTableStyle = PortraitTableStyle.CLASSIC,
    feltBadgeText: String? = null,
    topRailNameplate: (@Composable () -> Unit)? = null,
    largeTablePlayers: Int = 0,
    showPortraitRoomBackdrop: Boolean = false,
    clipTopSeatsToRail: Boolean = false,
    topRailInsetOverride: Dp? = null,
    feltContent: @Composable BoxScope.() -> Unit
) {
    val isCompactPhoneLandscape = isLandscape && LocalConfiguration.current.screenHeightDp < 480
    val isSoloPatience = !isLandscape && tableStyle == PortraitTableStyle.SOLO_PATIENCE
    val isCompactLargeTable = isLandscape && largeTablePlayers >= 6
    val isEightPlayerTable = isLandscape && largeTablePlayers >= 8
    val isImmersivePortraitRoom = !isLandscape && (
        tableStyle == PortraitTableStyle.DEALER_CASINO || tableStyle == PortraitTableStyle.SPLIT_HOUSE
    )
    val isImmersiveLandscapeRoom = isLandscape && tableStyle != PortraitTableStyle.SOLO_PATIENCE
    val isImmersiveDealerLandscape = isImmersiveLandscapeRoom && !isCompactLargeTable && (
        tableStyle == PortraitTableStyle.DEALER_CASINO || tableStyle == PortraitTableStyle.SPLIT_HOUSE
    )
    val hideBottomPlayerAvatar = isImmersivePortraitRoom || isImmersiveLandscapeRoom
    val topRailInset = topRailInsetOverride ?: if (topSeatsContent != null) {
        if (isCompactPhoneLandscape) 42.dp else if (isLandscape) 60.dp else 72.dp
    } else {
        if (isCompactPhoneLandscape) 2.dp else if (isSoloPatience) 2.dp else 4.dp
    }
    val resolvedFlights = flightController ?: remember { TableCardFlightController() }
    val roomCenter = Color(roomTheme.roomCenterHex)
    val roomMid = Color(roomTheme.roomMidHex)
    val roomOuter = Color(roomTheme.roomOuterHex)
    val lampGlow = Color(roomTheme.lampGlowHex)
    val sconceGlow = Color(roomTheme.sconceGlowHex)
    val metalAccent = Color(roomTheme.metalAccentHex)

    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides 0.dp,
        LocalCardFlightController provides resolvedFlights,
        LocalRoomTheme provides roomTheme
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isImmersivePortraitRoom || isImmersiveLandscapeRoom) {
                val bgDrawable = when {
                    isCompactLargeTable -> roomTheme.wideRoomDrawable()
                    isImmersiveLandscapeRoom -> roomTheme.landscapeRoomDrawable()
                    else -> roomTheme.portraitRoomDrawable()
                }
                val bgScale = when {
                    isCompactLargeTable -> 1f
                    isImmersiveLandscapeRoom -> roomTheme.landscapeScale()
                    else -> 1f
                }
                val bgPivotY = when {
                    isCompactLargeTable -> 0.5f
                    isImmersiveLandscapeRoom -> roomTheme.landscapePivotY()
                    else -> 0.5f
                }
                // Full-bleed illustrated first-person seated club room scene matching active RoomTheme
                Image(
                    painter = painterResource(id = bgDrawable),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (isImmersiveLandscapeRoom && !isCompactLargeTable) {
                                Modifier.graphicsLayer {
                                    scaleX = bgScale
                                    scaleY = bgScale
                                    transformOrigin = TransformOrigin(0.5f, bgPivotY)
                                }
                            } else Modifier
                        )
                )
                // Optional subtle tint over the felt area when user chooses Navy, Slate, or Mahogany felt
                if (feltTheme != FeltTheme.EMERALD) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawOval(
                                    color = Color(feltTheme.hex).copy(alpha = 0.54f),
                                    topLeft = Offset(size.width * 0.08f, size.height * (if (isImmersiveLandscapeRoom) 0.34f else 0.30f)),
                                    size = Size(size.width * 0.84f, size.height * 0.56f)
                                )
                            }
                    )
                }
                // Soft top header readability scrim & subtle bottom edge vignette
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = if (isImmersiveLandscapeRoom) 0.62f else 0.58f),
                                0.16f to Color.Transparent,
                                0.84f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.66f)
                            )
                        )
                )
            } else if (showPortraitRoomBackdrop && !isLandscape) {
                // Full-bleed illustrated parlor room behind framed portrait boards (e.g. Chatai 8×8)
                Image(
                    painter = painterResource(id = roomTheme.portraitRoomDrawable()),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.62f),
                                0.20f to Color.Black.copy(alpha = 0.42f),
                                0.78f to Color.Black.copy(alpha = 0.52f),
                                1.0f to Color.Black.copy(alpha = 0.78f)
                            )
                        )
                )
            } else {
                // Cohesive angled top-down parlor room canvas for Solo Patience & Landscape tables
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val roomBase = Brush.radialGradient(
                                colors = listOf(roomCenter, roomMid, roomOuter),
                                center = Offset(w * 0.5f, h * 0.42f),
                                radius = size.maxDimension * 0.88f
                            )
                            val overheadLamp = Brush.radialGradient(
                                colors = listOf(lampGlow, lampGlow.copy(alpha = lampGlow.alpha * 0.28f), Color.Transparent),
                                center = Offset(w * 0.5f, h * 0.08f),
                                radius = size.maxDimension * 0.56f
                            )
                            val leftSconce = Brush.radialGradient(
                                colors = listOf(sconceGlow, Color.Transparent),
                                center = Offset(0f, h * 0.28f),
                                radius = w * 0.58f
                            )
                            val rightSconce = Brush.radialGradient(
                                colors = listOf(sconceGlow, Color.Transparent),
                                center = Offset(w, h * 0.28f),
                                radius = w * 0.58f
                            )
                            val floorShadow = Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f)),
                                startY = h * 0.72f,
                                endY = h
                            )
                            val panelLine = metalAccent.copy(alpha = 0.045f)
                            val seamDark = Color.Black.copy(alpha = 0.22f)
                            onDrawBehind {
                                drawRect(roomBase)
                                val step = (w * 0.16f).coerceAtLeast(48f)
                                var px = step
                                while (px < w) {
                                    drawLine(seamDark, Offset(px, 0f), Offset(px, h), strokeWidth = 2f)
                                    drawLine(panelLine, Offset(px + 1.5f, 0f), Offset(px + 1.5f, h), strokeWidth = 1f)
                                    px += step
                                }
                                drawLine(metalAccent.copy(alpha = 0.09f), Offset(0f, h * 0.80f), Offset(w, h * 0.80f), strokeWidth = 1.2f)
                                drawRect(leftSconce)
                                drawRect(rightSconce)
                                drawRect(overheadLamp)
                                drawRect(floorShadow)
                            }
                        }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(
                        horizontal = if (isCompactPhoneLandscape) 6.dp else if (isLandscape) 8.dp else if (isSoloPatience) 4.dp else 9.dp,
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

                // Middle Parlor Arena
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .zIndex(2f)
                ) {
                    val arenaHeight = maxHeight
                    if (isImmersivePortraitRoom) {
                        val railLineY = (arenaHeight * 0.278f).coerceIn(156.dp, 236.dp)
                        // Seated Opponent/Dealer nestled deeper inside the painted tufted leather armchair & clipped behind the far wood rail
                        if (topSeatsContent != null) {
                            Box(
                                contentAlignment = Alignment.BottomCenter,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(railLineY)
                                    .align(Alignment.TopCenter)
                                    .drawWithContent {
                                        clipRect(
                                            left = -1000f,
                                            top = -1000f,
                                            right = size.width + 1000f,
                                            bottom = size.height
                                        ) {
                                            this@drawWithContent.drawContent()
                                        }
                                    }
                                    .cardFlightAnchor("slot_top")
                                    .zIndex(4f)
                            ) {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        translationY = if (topRailNameplate != null) 10.dp.toPx() else 0f
                                    }
                                ) {
                                    topSeatsContent()
                                }
                            }
                        }
                        // Engraved brushed brass nameplate inlaid dead-center onto the curved glossy wood rail
                        if (topRailNameplate != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .padding(top = (railLineY - 11.dp).coerceAtLeast(0.dp))
                                    .zIndex(6f)
                            ) {
                                topRailNameplate()
                            }
                        }
                        // Clean transparent playfield anchored strictly inside the painted curved rail & cupholders
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .cardFlightAnchor("slot_center")
                                .padding(
                                    top = (arenaHeight * (if (topSeatsContent != null) 0.308f else 0.14f)).coerceIn(128.dp, 250.dp),
                                    start = 24.dp,
                                    end = 24.dp,
                                    bottom = (arenaHeight * 0.068f).coerceIn(32.dp, 64.dp)
                                )
                                .zIndex(3f),
                            content = feltContent
                        )
                    } else if (isImmersiveLandscapeRoom) {
                        val landscapeRailY = when {
                            isImmersiveDealerLandscape -> (arenaHeight * 0.295f).coerceIn(80.dp, 134.dp)
                            isCompactLargeTable -> (arenaHeight * 0.37f).coerceIn(100.dp, 140.dp)
                            else -> (arenaHeight * 0.345f).coerceIn(92.dp, 136.dp)
                        }
                        if (topSeatsContent != null) {
                            Box(
                                contentAlignment = Alignment.BottomCenter,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(landscapeRailY)
                                    .align(Alignment.TopCenter)
                                    .then(
                                        if (isImmersiveDealerLandscape) {
                                            Modifier.drawWithContent {
                                                clipRect(
                                                    left = -1000f,
                                                    top = -1000f,
                                                    right = size.width + 1000f,
                                                    bottom = size.height
                                                ) {
                                                    this@drawWithContent.drawContent()
                                                }
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .cardFlightAnchor("slot_top")
                                    .zIndex(4f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                                        .graphicsLayer {
                                            translationY = if (topRailNameplate != null) 20.dp.toPx() else 0f
                                        }
                                ) {
                                    topSeatsContent()
                                }
                            }
                        }
                        if (topRailNameplate != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .padding(top = (landscapeRailY - 10.dp).coerceAtLeast(0.dp))
                                    .zIndex(6f)
                            ) {
                                topRailNameplate()
                            }
                        }
                        val sideSeatMaxW = when {
                            isCompactLargeTable && isEightPlayerTable -> if (isCompactPhoneLandscape) 96.dp else 112.dp
                            isCompactLargeTable -> if (isCompactPhoneLandscape) 114.dp else 132.dp
                            isCompactPhoneLandscape -> 124.dp
                            else -> 146.dp
                        }
                        val sideAlignY = when {
                            isImmersiveDealerLandscape -> 0f
                            isCompactLargeTable && isEightPlayerTable -> 0.06f
                            isCompactLargeTable -> 0.04f
                            else -> 0.02f
                        }
                        val sideOuterPad = when {
                            isCompactLargeTable && isEightPlayerTable -> 12.dp
                            isCompactLargeTable -> 22.dp
                            else -> 10.dp
                        }
                        if (leftSeatContent != null) {
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .align(BiasAlignment(-1f, sideAlignY))
                                    .zIndex(5f)
                                    .cardFlightAnchor("slot_left")
                                    .widthIn(max = sideSeatMaxW)
                                    .padding(start = sideOuterPad)
                            ) {
                                leftSeatContent()
                            }
                        }
                        if (rightSeatContent != null) {
                            Box(
                                contentAlignment = Alignment.CenterEnd,
                                modifier = Modifier
                                    .align(BiasAlignment(1f, sideAlignY))
                                    .zIndex(5f)
                                    .cardFlightAnchor("slot_right")
                                    .widthIn(max = sideSeatMaxW)
                                    .padding(end = sideOuterPad)
                            ) {
                                rightSeatContent()
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .cardFlightAnchor("slot_center")
                                .padding(
                                    top = if (topSeatsContent != null) {
                                        landscapeRailY + if (isImmersiveDealerLandscape) 18.dp else 6.dp
                                    } else {
                                        16.dp
                                    },
                                    start = if (leftSeatContent != null) {
                                        when {
                                            isCompactLargeTable -> if (isCompactPhoneLandscape) 114.dp else 132.dp
                                            isCompactPhoneLandscape -> 110.dp
                                            else -> 134.dp
                                        }
                                    } else 32.dp,
                                    end = if (rightSeatContent != null) {
                                        when {
                                            isCompactLargeTable -> if (isCompactPhoneLandscape) 114.dp else 132.dp
                                            isCompactPhoneLandscape -> 110.dp
                                            else -> 134.dp
                                        }
                                    } else 32.dp,
                                    bottom = if (isCompactPhoneLandscape) 4.dp else 8.dp
                                )
                                .zIndex(3f),
                            content = feltContent
                        )
                    } else {
                        val sideColMaxW = when {
                            isCompactLargeTable && isEightPlayerTable -> if (isCompactPhoneLandscape) 94.dp else 108.dp
                            isCompactLargeTable -> if (isCompactPhoneLandscape) 98.dp else 112.dp
                            isCompactPhoneLandscape -> 118.dp
                            isLandscape -> 144.dp
                            else -> 136.dp
                        }
                        val sideHorizontalGap = if (isCompactLargeTable) 6.dp else 0.dp
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (leftSeatContent != null) {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .zIndex(4f)
                                        .cardFlightAnchor("slot_left")
                                        .widthIn(max = sideColMaxW)
                                        .then(
                                            if (isCompactLargeTable) {
                                                Modifier.padding(top = (topRailInset * 0.45f), end = sideHorizontalGap)
                                            } else {
                                                Modifier.offset(x = if (isCompactPhoneLandscape) 13.dp else 15.dp)
                                            }
                                        )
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
                                    roomTheme = roomTheme,
                                    tableStyle = if (isLandscape) PortraitTableStyle.CLASSIC else tableStyle,
                                    feltBadgeText = feltBadgeText,
                                    isLandscape = isLandscape,
                                    isCompactPhoneLandscape = isCompactPhoneLandscape,
                                    hasTopSeats = topSeatsContent != null,
                                    compactOuterSeats = isCompactLargeTable,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .cardFlightAnchor("slot_center")
                                        .padding(
                                            top = topRailInset,
                                            bottom = if (isCompactLargeTable) {
                                                if (isCompactPhoneLandscape) 4.dp else 10.dp
                                            } else {
                                                0.dp
                                            },
                                            start = if (isCompactLargeTable && isEightPlayerTable) 2.dp else 0.dp,
                                            end = if (isCompactLargeTable && isEightPlayerTable) 2.dp else 0.dp
                                        )
                                        .heightIn(min = if (isCompactPhoneLandscape) 128.dp else 168.dp)
                                        .zIndex(1f),
                                    content = feltContent
                                )

                                if (topSeatsContent != null) {
                                    if (!isCompactLargeTable) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .padding(top = (topRailInset - 4.dp).coerceAtLeast(0.dp))
                                                .width(if (isLandscape) 120.dp else 136.dp)
                                                .height(14.dp)
                                                .zIndex(3f)
                                                .drawBehind {
                                                    drawOval(
                                                        brush = Brush.radialGradient(
                                                            colors = listOf(Color.Black.copy(alpha = 0.56f), Color.Transparent),
                                                            center = Offset(size.width * 0.5f, size.height * 0.5f),
                                                            radius = size.width * 0.5f
                                                        )
                                                    )
                                                }
                                        )
                                    }
                                    Box(
                                        contentAlignment = if (isCompactLargeTable || clipTopSeatsToRail) Alignment.BottomCenter else Alignment.TopCenter,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (isCompactLargeTable || clipTopSeatsToRail) {
                                                    Modifier.height(topRailInset)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .align(Alignment.TopCenter)
                                            .then(
                                                if (clipTopSeatsToRail) {
                                                    Modifier.drawWithContent {
                                                        clipRect(
                                                            left = -1000f,
                                                            top = -1000f,
                                                            right = size.width + 1000f,
                                                            bottom = size.height
                                                        ) {
                                                            this@drawWithContent.drawContent()
                                                        }
                                                    }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .cardFlightAnchor("slot_top")
                                            .offset(
                                                y = when {
                                                    isCompactLargeTable -> 0.dp
                                                    clipTopSeatsToRail -> 6.dp
                                                    isCompactPhoneLandscape -> (-12).dp
                                                    isLandscape -> (-6).dp
                                                    else -> 2.dp
                                                }
                                            )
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
                                        .cardFlightAnchor("slot_right")
                                        .widthIn(max = sideColMaxW)
                                        .then(
                                            if (isCompactLargeTable) {
                                                Modifier.padding(top = (topRailInset * 0.45f), start = sideHorizontalGap)
                                            } else {
                                                Modifier.offset(x = if (isCompactPhoneLandscape) (-13).dp else (-15).dp)
                                            }
                                        )
                                ) {
                                    rightSeatContent()
                                }
                            }
                        }
                    }

                    // Floating toast overlay near bottom of felt so alerts never overlap top rival nameplates or squash the table
                    if (topAlertContent != null) {
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(
                                    bottom = if (isCompactPhoneLandscape) 4.dp else 8.dp,
                                    start = 24.dp,
                                    end = 24.dp
                                )
                                .zIndex(12f)
                        ) {
                            topAlertContent()
                        }
                    }
                }

                if ((!hideBottomPlayerAvatar && playerSeatContent != null) || bottomDockContent != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(5f)
                            .padding(
                                top = if (isCompactPhoneLandscape) 2.dp else if (!isLandscape && !isSoloPatience) 0.dp else 4.dp,
                                bottom = if (hideBottomPlayerAvatar) 5.dp else 3.dp
                            ),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // In first-person seated room mode, hide bottom standing player avatar (opponents only!)
                        if (!hideBottomPlayerAvatar && playerSeatContent != null) {
                            Box(
                                contentAlignment = Alignment.BottomStart,
                                modifier = Modifier
                                    .cardFlightAnchor("slot_player")
                                    .offset(y = if (!isLandscape && !isSoloPatience) (-4).dp else 0.dp)
                                    .widthIn(max = if (isCompactPhoneLandscape) 106.dp else 138.dp)
                            ) {
                                playerSeatContent()
                            }
                        }
                        if (bottomDockContent != null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .cardFlightAnchor("slot_dock"),
                                contentAlignment = if (hideBottomPlayerAvatar) Alignment.Center else Alignment.BottomStart
                            ) {
                                bottomDockContent()
                            }
                        }
                    }
                }
            }

            // Full-arena unclipped card-flight overlay shared across every game mode
            TableCardFlightOverlay(
                controller = resolvedFlights,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(18f)
            )
        }
    }
}

@Composable
internal fun FramedCenterCardTable(
    feltTheme: FeltTheme,
    isLandscape: Boolean,
    isCompactPhoneLandscape: Boolean = false,
    hasTopSeats: Boolean = false,
    compactOuterSeats: Boolean = false,
    roomTheme: RoomTheme = LocalRoomTheme.current,
    tableStyle: PortraitTableStyle = PortraitTableStyle.CLASSIC,
    feltBadgeText: String? = null,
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
    val woodTop = Color(roomTheme.woodTopHex)
    val woodMid = Color(roomTheme.woodMidHex)
    val woodDeep = Color(roomTheme.woodDeepHex)
    val leatherTop = Color(roomTheme.leatherTopHex)
    val leatherBot = Color(roomTheme.leatherBotHex)
    val metalAccent = Color(roomTheme.metalAccentHex)
    val metalDark = Color(roomTheme.metalDarkHex)
    val stitchColor = Color(roomTheme.stitchHex)
    val lampTint = Color(roomTheme.lampGlowHex)

    val isSoloPatience = !isLandscape && tableStyle == PortraitTableStyle.SOLO_PATIENCE
    val isCasinoPortrait = !isLandscape && tableStyle == PortraitTableStyle.DEALER_CASINO
    val isSplitPortrait = !isLandscape && tableStyle == PortraitTableStyle.SPLIT_HOUSE
    val isDuelPortrait = !isLandscape && tableStyle == PortraitTableStyle.DUEL_1V1

    val outerCorner = when {
        compactOuterSeats && isCompactPhoneLandscape -> 48.dp
        compactOuterSeats -> 60.dp
        isCompactPhoneLandscape -> 34.dp
        isLandscape -> 44.dp
        isSoloPatience -> 18.dp
        isCasinoPortrait -> 36.dp
        else -> 30.dp
    }
    val woodPad = when {
        isCompactPhoneLandscape -> 5.dp
        isLandscape -> 6.5.dp
        isSoloPatience -> 4.5.dp
        else -> 8.5.dp
    }
    val leatherPad = when {
        isCompactPhoneLandscape -> 2.5.dp
        isSoloPatience -> 2.5.dp
        else -> 4.5.dp
    }
    val leatherCorner = (outerCorner - woodPad + 1.dp).coerceAtLeast(12.dp)
    val feltCorner = (leatherCorner - leatherPad + 1.dp).coerceAtLeast(10.dp)
    val topFeltPad = when {
        compactOuterSeats -> if (isCompactPhoneLandscape) 6.dp else 10.dp
        hasTopSeats && isCompactPhoneLandscape -> 36.dp
        hasTopSeats && isLandscape -> 54.dp
        hasTopSeats -> 44.dp
        isCompactPhoneLandscape -> 4.dp
        else -> 7.dp
    }

    // Outer Sculpted Stadium-Oval Rail tinted by RoomTheme + Organic Grain & Brass/Platinum Plates
    Box(
        modifier = modifier
            .shadow(
                elevation = if (isSoloPatience) 10.dp else 20.dp,
                shape = RoundedCornerShape(outerCorner),
                ambientColor = Color.Black,
                spotColor = Color.Black,
                clip = false
            )
            .clip(RoundedCornerShape(outerCorner))
            .drawWithCache {
                val woodBrush = Brush.linearGradient(
                    colors = listOf(woodTop, woodMid, woodDeep, woodMid.copy(alpha = 0.92f), woodDeep),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
                val grainLight = Color(0xFFFFEBC4).copy(alpha = 0.055f)
                val grainDark = Color.Black.copy(alpha = 0.18f)
                val cr = outerCorner.toPx()
                val w = size.width
                val h = size.height
                val plate = if (isSoloPatience) 14.dp.toPx() else 22.dp.toPx()
                val studInset = plate * 0.48f
                val woodPath = Path()
                onDrawBehind {
                    drawRect(woodBrush)
                    // Organic gently curved wood grain (never harsh diagonal ruler lines)
                    var gx = 6f
                    var waveIdx = 0
                    while (gx < w + 24f) {
                        woodPath.reset()
                        val wobble = ((waveIdx % 3) - 1) * 9f
                        woodPath.moveTo(gx, 0f)
                        woodPath.cubicTo(
                            gx + wobble, h * 0.33f,
                            gx - wobble, h * 0.66f,
                            gx + 10f, h
                        )
                        drawPath(woodPath, grainLight, style = Stroke(width = 1.6f))
                        drawPath(woodPath, grainDark, style = Stroke(width = 0.9f))
                        gx += 19f
                        waveIdx++
                    }
                    // Top bevel specular highlight + metallic inlay
                    drawRoundRect(
                        color = Color(0xFFFFF3D6).copy(alpha = 0.28f),
                        topLeft = Offset(1.5f, 1.5f),
                        size = Size(w - 3f, h - 3f),
                        cornerRadius = CornerRadius(cr - 1.5f, cr - 1.5f),
                        style = Stroke(width = 1.8f)
                    )
                    drawRoundRect(
                        color = metalAccent.copy(alpha = 0.32f),
                        topLeft = Offset(4.5.dp.toPx(), 4.5.dp.toPx()),
                        size = Size((w - 9.dp.toPx()).coerceAtLeast(10f), (h - 9.dp.toPx()).coerceAtLeast(10f)),
                        cornerRadius = CornerRadius((cr - 4.5.dp.toPx()).coerceAtLeast(8f), (cr - 4.5.dp.toPx()).coerceAtLeast(8f)),
                        style = Stroke(width = 0.9f)
                    )
                    // Corner metal plates + domed studs (brass/gold/copper/platinum from RoomTheme)
                    val plateBrush = Brush.linearGradient(
                        listOf(metalAccent.copy(alpha = 0.42f), metalDark.copy(alpha = 0.26f))
                    )
                    val corners = listOf(
                        Offset(0f, 0f) to Offset(studInset, studInset),
                        Offset(w - plate, 0f) to Offset(w - studInset, studInset),
                        Offset(0f, h - plate) to Offset(studInset, h - studInset),
                        Offset(w - plate, h - plate) to Offset(w - studInset, h - studInset)
                    )
                    corners.forEach { (pos, stud) ->
                        drawRoundRect(
                            brush = plateBrush,
                            topLeft = pos,
                            size = Size(plate, plate),
                            cornerRadius = CornerRadius(plate * 0.45f, plate * 0.45f)
                        )
                        drawCircle(Color.Black.copy(alpha = 0.55f), radius = 4.6f, center = stud + Offset(0.5f, 0.8f))
                        drawCircle(metalDark, radius = 4.0f, center = stud)
                        drawCircle(metalAccent, radius = 2.2f, center = stud - Offset(0.8f, 0.8f))
                    }
                }
            }
            .padding(woodPad)
    ) {
        // Padded Stitched Leather Armrest Cushion Ring
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(leatherCorner))
                .drawWithCache {
                    val leatherBrush = Brush.verticalGradient(
                        colors = listOf(leatherTop, leatherBot, leatherBot.copy(alpha = 1f))
                    )
                    val stitchEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f), 0f)
                    val cr = leatherCorner.toPx()
                    onDrawBehind {
                        drawRect(leatherBrush)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.08f),
                            topLeft = Offset(1f, 1f),
                            size = Size(size.width - 2f, size.height - 2f),
                            cornerRadius = CornerRadius((cr - 1f).coerceAtLeast(6f), (cr - 1f).coerceAtLeast(6f)),
                            style = Stroke(width = 1.0f)
                        )
                        drawRoundRect(
                            color = stitchColor,
                            topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                            size = Size((size.width - 6.dp.toPx()).coerceAtLeast(10f), (size.height - 6.dp.toPx()).coerceAtLeast(10f)),
                            cornerRadius = CornerRadius((cr - 3.dp.toPx()).coerceAtLeast(6f), (cr - 3.dp.toPx()).coerceAtLeast(6f)),
                            style = Stroke(width = 1.05f, pathEffect = stitchEffect)
                        )
                    }
                }
                .padding(leatherPad)
        ) {
            // Recessed Lamp-Lit Felt Surface + Game-Family Markings & Compact Props
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(feltCorner))
                    .border(1.5.dp, Color(0xFF070302), RoundedCornerShape(feltCorner))
                    .drawWithCache {
                        val feltGradient = Brush.radialGradient(
                            colors = listOf(feltCenterGlow, feltBase, DeckColors.DeepBg),
                            center = Offset(size.width * 0.5f, size.height * 0.44f),
                            radius = size.maxDimension * 0.68f
                        )
                        val lampPool = Brush.radialGradient(
                            colors = listOf(lampTint, lampTint.copy(alpha = lampTint.alpha * 0.25f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.36f),
                            radius = size.minDimension * 0.62f
                        )
                        val weaveColor = Color.White.copy(alpha = 0.022f)
                        val w = size.width
                        val h = size.height
                        val insetX = w * (if (isSoloPatience) 0.025f else 0.055f)
                        val insetY = h * (if (isSoloPatience) 0.03f else 0.065f)
                        val trackW = (w - insetX * 2f).coerceAtLeast(36f)
                        val trackH = (h - insetY * 2f).coerceAtLeast(36f)
                        val corner = if (isSoloPatience) 12.dp.toPx() else minOf(trackW, trackH) * 0.44f
                        val fcr = feltCorner.toPx()
                        onDrawBehind {
                            drawRect(feltGradient)
                            drawRect(lampPool)

                            // Fine wool-baize weave
                            var wx = -h
                            while (wx < w + h) {
                                drawLine(weaveColor, Offset(wx, 0f), Offset(wx + h, h), strokeWidth = 0.85f)
                                wx += 18f
                            }

                            // Inner recessed cushion shadow
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.44f),
                                topLeft = Offset(0f, 0f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(fcr, fcr),
                                style = Stroke(width = 18f)
                            )

                            // Outer double-line table trim (calm on Solo Patience, lush on Casino/Duel)
                            val lineAlpha = if (isSoloPatience) 0.20f else 0.42f
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.24f),
                                topLeft = Offset(insetX - 1.5f, insetY - 1.5f),
                                size = Size(trackW + 3f, trackH + 3f),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = 4.2f)
                            )
                            drawRoundRect(
                                color = metalAccent.copy(alpha = lineAlpha),
                                topLeft = Offset(insetX, insetY),
                                size = Size(trackW, trackH),
                                cornerRadius = CornerRadius(corner, corner),
                                style = Stroke(width = if (isSoloPatience) 1.0f else 1.5f)
                            )
                            if (!isSoloPatience) {
                                drawRoundRect(
                                    color = metalAccent.copy(alpha = 0.16f),
                                    topLeft = Offset(insetX + 5f, insetY + 5f),
                                    size = Size((trackW - 10f).coerceAtLeast(18f), (trackH - 10f).coerceAtLeast(18f)),
                                    cornerRadius = CornerRadius((corner - 4f).coerceAtLeast(6f), (corner - 4f).coerceAtLeast(6f)),
                                    style = Stroke(width = 0.85f)
                                )
                            }

                            // Game-family custom felt markings (portrait-first signature layouts)
                            when {
                                isCasinoPortrait -> {
                                    // Top dealer card shoe (right) & discard tray (left) subtle felt props
                                    val propW = 26.dp.toPx()
                                    val propH = 14.dp.toPx()
                                    val propY = insetY + 18.dp.toPx()
                                    drawRoundRect(
                                        color = Color(0xFF140B07).copy(alpha = 0.56f),
                                        topLeft = Offset(insetX + 12.dp.toPx(), propY),
                                        size = Size(propW, propH),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = metalAccent.copy(alpha = 0.30f),
                                        topLeft = Offset(insetX + 12.dp.toPx(), propY),
                                        size = Size(propW, propH),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = Color(0xFF140B07).copy(alpha = 0.62f),
                                        topLeft = Offset(w - insetX - 12.dp.toPx() - propW, propY),
                                        size = Size(propW, propH),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                    )
                                    drawRoundRect(
                                        color = metalAccent.copy(alpha = 0.38f),
                                        topLeft = Offset(w - insetX - 12.dp.toPx() - propW, propY),
                                        size = Size(propW, propH),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                    // Tiny deck stripe inside the shoe
                                    drawLine(
                                        color = Color(0xFFFFFBF0).copy(alpha = 0.36f),
                                        start = Offset(w - insetX - 12.dp.toPx() - propW + 5.dp.toPx(), propY + propH * 0.5f),
                                        end = Offset(w - insetX - 12.dp.toPx() - 5.dp.toPx(), propY + propH * 0.5f),
                                        strokeWidth = 2.dp.toPx()
                                    )

                                    // Curved upper dealer payout arc
                                    drawArc(
                                        color = metalAccent.copy(alpha = 0.24f),
                                        startAngle = 200f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        topLeft = Offset(w * 0.14f, h * 0.14f),
                                        size = Size(w * 0.72f, h * 0.28f),
                                        style = Stroke(width = 1.2f)
                                    )
                                    // Lower curved betting apron ring
                                    drawArc(
                                        color = metalAccent.copy(alpha = 0.26f),
                                        startAngle = 20f,
                                        sweepAngle = 140f,
                                        useCenter = false,
                                        topLeft = Offset(w * 0.15f, h * 0.62f),
                                        size = Size(w * 0.70f, h * 0.24f),
                                        style = Stroke(width = 1.2f)
                                    )
                                    // Printed central betting diamond/ring silhouette
                                    drawCircle(
                                        color = metalAccent.copy(alpha = 0.18f),
                                        radius = (w * 0.11f).coerceIn(28f, 54f),
                                        center = Offset(w * 0.5f, h * 0.76f),
                                        style = Stroke(width = 1.3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f))
                                    )
                                }

                                isSplitPortrait -> {
                                    // Symmetric left / right split felt divider + central joker pedestal ring
                                    drawLine(
                                        color = metalAccent.copy(alpha = 0.20f),
                                        start = Offset(w * 0.5f, insetY + 26.dp.toPx()),
                                        end = Offset(w * 0.5f, h - insetY - 26.dp.toPx()),
                                        strokeWidth = 1.2f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                                    )
                                    drawCircle(
                                        color = metalAccent.copy(alpha = 0.30f),
                                        radius = (w * 0.14f).coerceIn(36f, 62f),
                                        center = Offset(w * 0.5f, h * 0.38f),
                                        style = Stroke(width = 1.6f)
                                    )
                                    drawCircle(
                                        color = Color.Black.copy(alpha = 0.18f),
                                        radius = (w * 0.14f).coerceIn(36f, 62f) - 4f,
                                        center = Offset(w * 0.5f, h * 0.38f)
                                    )
                                }

                                isDuelPortrait -> {
                                    // Calm balanced center duel mat ring
                                    drawCircle(
                                        color = metalAccent.copy(alpha = 0.22f),
                                        radius = (minOf(w, h) * 0.24f).coerceIn(50f, 110f),
                                        center = Offset(w * 0.5f, h * 0.5f),
                                        style = Stroke(width = 1.3f)
                                    )
                                    drawCircle(
                                        color = metalAccent.copy(alpha = 0.10f),
                                        radius = (minOf(w, h) * 0.19f).coerceIn(38f, 92f),
                                        center = Offset(w * 0.5f, h * 0.5f),
                                        style = Stroke(width = 0.9f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 6f), 0f))
                                    )
                                }
                            }
                        }
                    }
            ) {
                // Position Club Regale crest cleanly away from center buttons on casino / split tables
                when {
                    isCasinoPortrait -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = topFeltPad + 16.dp)
                        ) {
                            ClubRegaleFeltWatermark(isCompact = true, alphaScale = 0.95f)
                            if (!feltBadgeText.isNullOrBlank()) {
                                Text(
                                    text = feltBadgeText.uppercase(),
                                    color = metalAccent.copy(alpha = 0.42f),
                                    fontSize = 8.5.sp,
                                    letterSpacing = 1.6.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    isSplitPortrait -> {
                        ClubRegaleFeltWatermark(
                            isCompact = true,
                            alphaScale = 0.45f,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                        )
                    }
                    isSoloPatience -> {
                        ClubRegaleFeltWatermark(
                            isCompact = true,
                            alphaScale = 0.42f,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        ClubRegaleFeltWatermark(
                            isCompact = isCompactPhoneLandscape || !isLandscape,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = if (isCompactPhoneLandscape) 14.dp else if (isLandscape) 16.dp else if (isSoloPatience) 6.dp else 10.dp,
                            end = if (isCompactPhoneLandscape) 14.dp else if (isLandscape) 16.dp else if (isSoloPatience) 6.dp else 10.dp,
                            top = topFeltPad,
                            bottom = if (isCompactPhoneLandscape) 4.dp else 7.dp
                        ),
                    content = content
                )
            }
        }
    }
}

/**
 * Tactile 3D clay-composite poker chip button for portrait casino wagering controls.
 */
@Composable
internal fun ClayPokerChipButton(
    amount: Int,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dimWhenDisabled: Boolean = true,
    compact: Boolean = false
) {
    val bodyColor = when {
        amount >= 250 -> Color(0xFF4C1D95)
        amount >= 100 -> Color(0xFF18181B)
        amount >= 50 -> Color(0xFF991B1B)
        else -> Color(0xFF065F46)
    }
    val metalAccent = Color(LocalRoomTheme.current.metalAccentHex)
    val chipSize = when {
        compact && selected -> 40.dp
        compact -> 36.dp
        selected -> 52.dp
        else -> 46.dp
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(chipSize)
            .graphicsLayer {
                alpha = if (enabled || !dimWhenDisabled) 1f else 0.48f
                scaleX = if (selected) 1.06f else 1f
                scaleY = if (selected) 1.06f else 1f
            }
            .shadow(if (selected) 9.dp else 4.dp, CircleShape)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .drawBehind {
                val r = size.minDimension * 0.5f
                val c = Offset(r, r)
                // Outer clay disc
                drawCircle(color = bodyColor, radius = r, center = c)
                // 6 authentic ivory edge stripes around rim
                for (i in 0 until 6) {
                    val angle = (i * 60.0) * (PI / 180.0)
                    val sx = c.x + (cos(angle) * r * 0.78f).toFloat()
                    val sy = c.y + (sin(angle) * r * 0.78f).toFloat()
                    val ex = c.x + (cos(angle) * r * 0.99f).toFloat()
                    val ey = c.y + (sin(angle) * r * 0.99f).toFloat()
                    drawLine(
                        color = Color(0xFFFFF7E6).copy(alpha = 0.88f),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey),
                        strokeWidth = r * 0.22f
                    )
                }
                // Inner beveled medallion
                drawCircle(
                    color = Color(0xFF0B0A08).copy(alpha = 0.35f),
                    radius = r * 0.69f,
                    center = c
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFFBF0), Color(0xFFE7DAC0)),
                        center = c - Offset(r * 0.14f, r * 0.14f),
                        radius = r * 0.8f
                    ),
                    radius = r * 0.64f,
                    center = c
                )
                // Selected outer gold rim ring
                drawCircle(
                    color = if (selected) metalAccent else Color.Black.copy(alpha = 0.45f),
                    radius = r - 1.5f,
                    center = c,
                    style = Stroke(width = if (selected) 2.8f else 1.3f)
                )
            }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$amount",
                color = Color(0xFF14110B),
                fontSize = if (selected) 12.5.sp else 11.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Text(
                text = "CHIP",
                color = Color(0xFF5A4E3B),
                fontSize = 6.2.sp,
                lineHeight = 7.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VectorDiamondOrnament(color: Color, size: Dp = 8.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.5f, 0f)
            lineTo(w, h * 0.5f)
            lineTo(w * 0.5f, h)
            lineTo(0f, h * 0.5f)
            close()
        }
        drawPath(path = path, color = color)
    }
}

internal fun formatCasinoChips(amount: Int): String {
    val negative = amount < 0
    val digits = (if (negative) -amount.toLong() else amount.toLong()).toString()
    val sb = StringBuilder()
    val len = digits.length
    for (i in 0 until len) {
        if (i > 0 && (len - i) % 3 == 0) sb.append(',')
        sb.append(digits[i])
    }
    return if (negative) "-$sb" else sb.toString()
}

internal fun Modifier.feltCardContactShadow(): Modifier = this.drawBehind {
    val shadowW = size.width * 1.12f
    val shadowH = size.height * 0.34f
    val left = (size.width - shadowW) * 0.5f
    val top = size.height - shadowH * 0.52f
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color.Black.copy(alpha = 0.46f), Color.Transparent),
            center = Offset(size.width * 0.5f, top + shadowH * 0.5f),
            radius = (shadowW * 0.52f).coerceAtLeast(10f)
        ),
        topLeft = Offset(left, top),
        size = Size(shadowW, shadowH)
    )
}

@Composable
internal fun FeltCardSlotPlaceholder(
    cardWidth: Dp,
    modifier: Modifier = Modifier
) {
    val metalAccent = Color(LocalRoomTheme.current.metalAccentHex)
    val cardHeight = cardWidth * 1.4f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = cardWidth, height = cardHeight)
            .clip(RoundedCornerShape(7.dp))
            .background(Color.Black.copy(alpha = 0.14f))
            .drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                val r = 6.dp.toPx()
                drawRoundRect(
                    color = metalAccent.copy(alpha = 0.38f),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = dash)
                )
            }
    ) {
        VectorDiamondOrnament(color = metalAccent.copy(alpha = 0.28f), size = 9.dp)
    }
}

private fun DrawScope.drawHexagonOutline(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float,
    path: Path
) {
    path.reset()
    for (i in 0 until 6) {
        val angle = ((i * 60.0) - 90.0) * (PI / 180.0)
        val x = center.x + (cos(angle) * radius).toFloat()
        val y = center.y + (sin(angle) * radius).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color, style = Stroke(width = strokeWidth, join = StrokeJoin.Round))
}

@Composable
private fun ClubRegaleFeltWatermark(
    isCompact: Boolean,
    modifier: Modifier = Modifier,
    alphaScale: Float = 1f
) {
    val gold = Color(LocalRoomTheme.current.metalAccentHex)
    val hexSize = if (isCompact) 80.dp else 114.dp
    val titleSp = if (isCompact) 14.5.sp else 20.sp
    val eyebrowSp = if (isCompact) 6.5.sp else 9.sp
    val subSp = if (isCompact) 6.5.sp else 8.sp
    val hexPath = remember { Path() }

    Box(
        modifier = modifier.graphicsLayer { alpha = alphaScale },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(hexSize)) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val r = size.minDimension * 0.46f
            drawHexagonOutline(c, r, gold.copy(alpha = 0.12f), 1.4.dp.toPx(), hexPath)
            drawHexagonOutline(c, r * 0.84f, gold.copy(alpha = 0.07f), 0.8.dp.toPx(), hexPath)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 1.5.dp else 2.5.dp)
        ) {
            Text(
                text = "✦  ♛  ✦",
                color = gold.copy(alpha = 0.16f),
                fontSize = eyebrowSp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = "CLUB REGALE",
                color = gold.copy(alpha = 0.19f),
                fontSize = titleSp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (isCompact) 3.2.sp else 4.8.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 16.dp else 28.dp)
                        .height(0.8.dp)
                        .background(gold.copy(alpha = 0.14f))
                )
                Text(
                    text = "♠ ♥ ♣ ♦",
                    color = gold.copy(alpha = 0.14f),
                    fontSize = subSp,
                    letterSpacing = 1.6.sp,
                    maxLines = 1,
                    softWrap = false
                )
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 16.dp else 28.dp)
                        .height(0.8.dp)
                        .background(gold.copy(alpha = 0.14f))
                )
            }
            if (!isCompact) {
                Text(
                    text = "PRIVATE CARD CLUB",
                    color = gold.copy(alpha = 0.12f),
                    fontSize = 6.8.sp,
                    letterSpacing = 2.8.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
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
    val entryT = remember(card.id) { Animatable(0f) }
    val popScale = remember(card.id) { Animatable(0.76f) }
    val winPulse = remember { Animatable(1f) }
    val startSpin = remember(card.id, entryOffsetX) {
        when {
            entryOffsetX < -10f -> -15f
            entryOffsetX > 10f -> 15f
            else -> ((card.id.hashCode() and 0x7) - 3.5f) * 2.2f
        }
    }
    LaunchedEffect(card.id) {
        launch { entryT.animateTo(1f, tween(durationMillis = 320, easing = CARD_FLIGHT_EASING)) }
        popScale.animateTo(1.06f, tween(130, easing = FastOutSlowInEasing))
        popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    LaunchedEffect(badgeLabel) {
        if (badgeLabel == "WIN" || badgeLabel == "THULLA") {
            winPulse.animateTo(1.04f, tween(140, easing = FastOutSlowInEasing))
            winPulse.animateTo(1.01f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        } else {
            winPulse.snapTo(1f)
        }
    }

    val isHighlighted = isLatest || !badgeLabel.isNullOrBlank()
    val ringColor = if (!badgeLabel.isNullOrBlank()) badgeColor else DeckColors.GoldAccent
    val t = entryT.value
    val arcLift = sin(t * PI).toFloat() * 14f
    val labelMaxW = ((cardWidth ?: 50.dp) + 16.dp).coerceAtLeast(48.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.graphicsLayer {
            translationX = entryOffsetX * 1.45f * (1f - t)
            translationY = entryOffsetY * 1.35f * (1f - t) - arcLift
            val sc = popScale.value * winPulse.value
            scaleX = sc
            scaleY = sc
            rotationZ = startSpin * (1f - t)
            rotationX = sin(t * PI).toFloat() * 12f
            cameraDistance = 14f * this.density
            alpha = (0.28f + 0.72f * t).coerceIn(0f, 1f)
            clip = false
        }
    ) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            // Keep highlight border space reserved so cards never jitter when focus moves
            Box(
                modifier = Modifier
                    .border(
                        width = 1.6.dp,
                        color = if (isHighlighted) ringColor else Color.Transparent,
                        shape = RoundedCornerShape(9.dp)
                    )
                    .padding(1.dp)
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
                        fontSize = 6.4.sp,
                        lineHeight = 7.0.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 3.5.dp, vertical = 1.dp)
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
                    fontSize = 7.2.sp,
                    lineHeight = 8.2.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = labelMaxW)
                        .padding(horizontal = 3.5.dp, vertical = 0.8.dp)
                )
            }
        }
    }
}

/**
 * Spatial compass trick arena: places each played card facing the exact seat that played it
 * (Bottom = You, Left = West, Top = North row, Right = East). On short compact-landscape
 * tables where stacking North directly above South would shrink or overlap cards, switches
 * smoothly to a wide staggered compass row so every played card stays large and legible.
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
        modifier = modifier
            .fillMaxSize()
            .cardFlightAnchor("center"),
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

            // Deterministic sizing based on seat layout so cards never shrink-jump mid-trick.
            // SmoothTrickCard reserves 6.dp badge headroom + border/gap + seat label (~30.dp total chrome with font scaling).
            val canStackVertically = partition.topSeats.isNotEmpty()
            val topClearance = 4.dp
            val bottomClearance = 4.dp
            val midGap = 16.dp
            val chromePerCard = 30.dp
            val stackedMaxCardW =
                (maxHeight - topClearance - bottomClearance - midGap - chromePerCard * 2f) / 2.92f
            val useWideStaggeredRow =
                canStackVertically && maxWidth >= 180.dp && (stackedMaxCardW < 48.dp || (isLandscape && maxHeight < 260.dp))

            val sideCols = (if (partition.leftSeat != null) 1 else 0) + (if (partition.rightSeat != null) 1 else 0)
            val centerCols = partition.topSeats.size.coerceAtLeast(1)
            val classicTotalCols = sideCols + centerCols
            val classicColGap = if (classicTotalCols >= 5) 8.dp else 12.dp

            val wideSlots = totalPlayers.coerceAtLeast(plays.size).coerceAtLeast(1)
            val wideGap = when {
                wideSlots >= 7 -> 6.dp
                wideSlots >= 5 -> 9.dp
                else -> 14.dp
            }
            val staggerDp = if (maxHeight >= 120.dp) 4.dp else 0.dp

            val wideMaxByW = (maxWidth - 12.dp - wideGap * (wideSlots - 1)) / wideSlots.toFloat() - 8.dp
            val cardW = if (useWideStaggeredRow) {
                val availH = (maxHeight - topClearance - bottomClearance - staggerDp * 2f - chromePerCard)
                    .coerceAtLeast(32.dp)
                val maxByH = availH / 1.46f
                val cap = when {
                    wideSlots >= 7 -> 38.dp
                    wideSlots >= 5 -> 42.dp
                    else -> 48.dp
                }
                minOf(maxByH, wideMaxByW, cap).coerceAtLeast(26.dp)
            } else {
                val maxByH = if (canStackVertically) {
                    stackedMaxCardW
                } else {
                    (maxHeight - topClearance - bottomClearance - chromePerCard).coerceAtLeast(36.dp) / 1.46f
                }
                val maxByW = (maxWidth - 12.dp - classicColGap * (classicTotalCols - 1)) /
                    classicTotalCols.toFloat() - 8.dp
                val cap = if (isLandscape) 48.dp else 56.dp
                minOf(maxByH, maxByW, cap).coerceAtLeast(24.dp)
            }

            val latestPlay = plays.lastOrNull()
            val leadPlay = plays.firstOrNull()

            @Composable
            fun renderPlay(
                seat: Int,
                card: PlayingCard,
                dx: Float,
                dy: Float,
                cardModifier: Modifier = Modifier,
                turnIndex: Int = -1
            ) {
                val isLatest = latestPlay != null && latestPlay.first == seat && latestPlay.second == card
                val isLead = turnIndex == 0 && plays.size >= 2 && leadPlay != null && leadPlay.first == seat && leadPlay.second == card
                val isWin = winningSeat == seat
                val isPickup = pickupSeat == seat
                val badge = when {
                    isPickup -> "THULLA"
                    isWin -> "WIN"
                    isLatest -> "NEW"
                    isLead -> "LEAD"
                    else -> null
                }
                val badgeCol = when {
                    isPickup -> DeckColors.RoseLoss
                    isWin -> DeckColors.EmeraldHighlight
                    isLead -> Color(0xFFD5E2DC)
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
                    modifier = cardModifier.cardFlightAnchor("trick_$seat")
                )
            }

            if (useWideStaggeredRow) {
                // Exact turn-by-turn play order (1st led on left → newest played on right) so cards never jump around mid-trick
                val ordered = plays.mapIndexed { idx, play ->
                    val seat = play.first
                    val entry = when {
                        seat == 0 -> 0f to 36f
                        seat == partition.leftSeat -> -48f to -4f
                        seat == partition.rightSeat -> 48f to -4f
                        else -> 0f to -36f
                    }
                    val yShift = if (seat == 0) staggerDp else if (seat in partition.topSeats) -staggerDp else 0.dp
                    Triple(Triple(play, entry, yShift), idx, seat)
                }
                val rowMod = if (wideMaxByW < 26.dp) {
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 6.dp, end = 6.dp, top = topClearance + staggerDp, bottom = bottomClearance + staggerDp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = topClearance + staggerDp, bottom = bottomClearance + staggerDp)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(wideGap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = rowMod
                ) {
                    ordered.forEach { (item, idx, _) ->
                        val (play, entry, yShift) = item
                        val (seat, card) = play
                        key(seat, card.id) {
                            renderPlay(
                                seat = seat,
                                card = card,
                                dx = entry.first,
                                dy = entry.second,
                                cardModifier = Modifier.offset(y = yShift),
                                turnIndex = idx
                            )
                        }
                    }
                }
            } else {
                // Disjoint 3-column compass layout so West / (North over South) / East can never overlap
                Row(
                    horizontalArrangement = Arrangement.spacedBy(classicColGap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = topClearance)
                ) {
                    if (leftPlays.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            leftPlays.forEach { (seat, card) ->
                                key(seat, card.id) {
                                    renderPlay(seat, card, -48f, -6f)
                                }
                            }
                        }
                    }

                    if (topPlays.isNotEmpty() || bottomPlays.isNotEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(midGap, Alignment.CenterVertically)
                        ) {
                            if (topPlays.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(classicColGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    topPlays.forEach { (seat, card) ->
                                        key(seat, card.id) {
                                            renderPlay(seat, card, 0f, -38f)
                                        }
                                    }
                                }
                            }
                            if (bottomPlays.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    bottomPlays.forEach { (seat, card) ->
                                        key(seat, card.id) {
                                            renderPlay(seat, card, 0f, 38f)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (rightPlays.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            rightPlays.forEach { (seat, card) ->
                                key(seat, card.id) {
                                    renderPlay(seat, card, 48f, -6f)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Modifier.slideUpCardGesture(
    key: Any,
    enabled: Boolean = true,
    triggerPx: Float = 48f,
    onDragYChange: (Float) -> Unit,
    onSlideUp: () -> Unit
): Modifier {
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnDragY by rememberUpdatedState(onDragYChange)
    val latestOnSlideUp by rememberUpdatedState(onSlideUp)
    val latestTrigger by rememberUpdatedState(triggerPx)
    return this.pointerInput(key) {
        var accY = 0f
        detectVerticalDragGestures(
            onDragStart = { accY = 0f },
            onDragEnd = {
                val fire = latestEnabled && accY < -latestTrigger
                accY = 0f
                latestOnDragY(0f)
                if (fire) latestOnSlideUp()
            },
            onDragCancel = {
                accY = 0f
                latestOnDragY(0f)
            },
            onVerticalDrag = { _, dy ->
                if (latestEnabled) {
                    accY = (accY + dy).coerceIn(-128f, 16f)
                    latestOnDragY(accY)
                }
            }
        )
    }
}

@Composable
internal fun HiddenCardRevealOverlay(
    card: PlayingCard?,
    suit: Suit?,
    eyebrow: String,
    headline: String,
    subtitle: String,
    cardBack: CardBackTheme,
    isLandscape: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeSuit = card?.suit ?: suit
    val isRed = activeSuit?.isRed == true
    val enterScale = remember(card?.id, suit, headline) { Animatable(0.84f) }
    val enterAlpha = remember(card?.id, suit, headline) { Animatable(0f) }
    var flipped by remember(card?.id, headline) { mutableStateOf(false) }

    LaunchedEffect(card?.id, suit, headline) {
        launch { enterAlpha.animateTo(1f, tween(160)) }
        launch { enterScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
        if (card != null) {
            delay(130L)
            flipped = true
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .zIndex(28f)
            .background(Color.Black.copy(alpha = 0.48f * enterAlpha.value))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF071F15).copy(alpha = 0.96f),
            border = BorderStroke(2.dp, DeckColors.GoldAccent),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(max = if (isLandscape) 380.dp else 290.dp)
                .graphicsLayer {
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                }
        ) {
            val cardVisual: @Composable () -> Unit = {
                val cw = if (isLandscape) 62.dp else 80.dp
                Box(
                    modifier = Modifier
                        .border(2.dp, DeckColors.GoldAccent.copy(alpha = 0.9f), RoundedCornerShape(10.dp))
                        .padding(2.dp)
                ) {
                    if (card != null) {
                        FlipRevealCard(
                            card = card,
                            faceUp = flipped,
                            cardBack = cardBack,
                            cardWidth = cw,
                            isPlayable = true,
                            isCompactTrick = false,
                            entryOffsetY = 0f,
                            cardKey = "reveal_${card.id}"
                        )
                    } else if (activeSuit != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = DeckColors.IvoryCard,
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent),
                            modifier = Modifier.size(width = cw, height = cw * 1.42f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Text(
                                    text = activeSuit.symbol,
                                    color = if (isRed) Color(0xFFB91C1C) else Color(0xFF0F172A),
                                    fontSize = if (isLandscape) 28.sp else 36.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = activeSuit.label.uppercase(),
                                    color = if (isRed) Color(0xFF991B1B) else Color(0xFF1E293B),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }

            val textBlock: @Composable (Alignment.Horizontal) -> Unit = { align ->
                Column(
                    horizontalAlignment = align,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = DeckColors.GoldAccent.copy(alpha = 0.18f),
                        border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = eyebrow,
                            color = DeckColors.GoldAccent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    SuitRichText(
                        text = headline,
                        color = if (isRed) Color(0xFFFCA5A5) else Color.White,
                        fontSize = if (isLandscape) 16.sp else 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = if (align == Alignment.CenterHorizontally) TextAlign.Center else TextAlign.Start
                    )
                    Text(
                        text = subtitle,
                        color = Color(0xFFD1FAE5).copy(alpha = 0.92f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = if (align == Alignment.CenterHorizontally) TextAlign.Center else TextAlign.Start
                    )
                    Text(
                        text = "Tap anywhere to continue",
                        color = Color.White.copy(alpha = 0.56f),
                        fontSize = 9.5.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            if (isLandscape) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    cardVisual()
                    textBlock(Alignment.Start)
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    cardVisual()
                    textBlock(Alignment.CenterHorizontally)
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
        enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 } + scaleIn(initialScale = 0.90f, animationSpec = tween(160)),
        exit = fadeOut(tween(130)) + slideOutVertically(tween(150)) { -it / 3 },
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

internal data class ShowdownSeatHand(
    val name: String,
    val cards: List<PlayingCard>,
    val scoreLabel: String,
    val isWinner: Boolean = false,
    val subtitle: String? = null,
    val cardGroups: List<Pair<String, List<PlayingCard>>> = emptyList()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ParlorResultDialog(
    won: Boolean,
    title: String,
    detail: String,
    onPlayAgain: () -> Unit,
    onLobby: () -> Unit,
    playAgainLabel: String = "Play Again",
    lobbyLabel: String = "Lobby",
    showdownHands: List<ShowdownSeatHand> = emptyList(),
    communityCards: List<PlayingCard> = emptyList(),
    badgeOverride: String? = null,
    onUndo: (() -> Unit)? = null,
    undoLabel: String = "Undo Move"
) {
    val accent = if (won) DeckColors.GoldAccent else Color(0xFFFB7185)
    val badgeBg = if (won) Color(0xFF0D4430) else Color(0xFF4A121E)
    val badgeText = badgeOverride ?: if (won) "VICTORY" else "ROUND OVER"
    val emblemSuit = if (won) Suit.SPADES else Suit.DIAMONDS
    val hasCards = showdownHands.isNotEmpty() || communityCards.isNotEmpty()
    val hasLargeHands = showdownHands.any { it.cards.size > 6 || it.cardGroups.isNotEmpty() }
    val isCompactLandscape = LocalConfiguration.current.screenHeightDp < 480
    val useCompactGrid = !hasLargeHands && isCompactLandscape && showdownHands.size >= 3
    val dialogScrollState = rememberScrollState()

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
                .widthIn(
                    min = if (hasCards) 296.dp else 264.dp,
                    max = when {
                        hasLargeHands && isCompactLandscape -> 720.dp
                        hasLargeHands -> 620.dp
                        useCompactGrid -> 640.dp
                        hasCards -> 520.dp
                        else -> 350.dp
                    }
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF28160C), Color(0xFF140B06), Color(0xFF0D0704))
                        )
                    )
                    .padding(if (hasCards && isCompactLandscape) 4.dp else 5.dp)
                    .border(0.7.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(17.dp))
                    .padding(
                        horizontal = if (hasCards) 14.dp else 18.dp,
                        vertical = if (hasCards && isCompactLandscape) 10.dp else if (hasCards) 13.dp else 16.dp
                    )
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (hasCards && isCompactLandscape) 5.dp else if (hasCards) 6.dp else 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (hasCards && isCompactLandscape) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(badgeBg)
                                    .border(1.3.dp, accent, CircleShape)
                            ) {
                                val p = remember { Path() }
                                Canvas(modifier = Modifier.size(14.dp)) {
                                    drawSuitVector(emblemSuit, size.width * 0.5f, size.height * 0.5f, size.minDimension * 0.44f, accent, p)
                                }
                            }
                            SuitRichText(
                                text = title,
                                color = Color(0xFFFFF8E6),
                                fontSize = 14.5.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = badgeBg,
                                border = BorderStroke(0.7.dp, accent.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = badgeText,
                                    color = accent,
                                    fontSize = 7.6.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.9.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(if (hasCards) 36.dp else 44.dp)
                                .clip(CircleShape)
                                .background(badgeBg)
                                .border(1.6.dp, accent, CircleShape)
                        ) {
                            val p = remember { Path() }
                            Canvas(modifier = Modifier.size(if (hasCards) 18.dp else 22.dp)) {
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
                            fontSize = 16.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                    }

                    HorizontalDivider(color = accent.copy(alpha = 0.22f), thickness = 0.8.dp)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(
                                max = when {
                                    hasLargeHands && isCompactLandscape -> 244.dp
                                    hasLargeHands -> 430.dp
                                    hasCards && isCompactLandscape -> 182.dp
                                    hasCards -> 300.dp
                                    else -> 150.dp
                                }
                            )
                            .verticalScroll(dialogScrollState)
                    ) {
                        SuitRichText(
                            text = detail,
                            color = Color(0xFFE7DEC9),
                            fontSize = if (hasCards) 11.sp else 12.sp,
                            lineHeight = if (hasCards) 14.5.sp else 16.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (communityCards.isNotEmpty()) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF0A241A).copy(alpha = 0.78f))
                                    .border(0.7.dp, DeckColors.GoldAccent.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "BOARD CARDS",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 7.6.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.9.sp
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    communityCards.forEach { c ->
                                        OriginalPlayingCardView(
                                            card = c,
                                            isPlayable = false,
                                            isCompactTrick = true,
                                            cardWidth = 30.dp
                                        )
                                    }
                                }
                            }
                        }

                        if (showdownHands.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(if (hasLargeHands) 6.dp else 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (hasLargeHands || dialogScrollState.canScrollForward) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 2.dp)
                                    ) {
                                        Text(
                                            text = "ALL HANDS · SHOWDOWN (${showdownHands.size} PLAYERS)",
                                            color = DeckColors.GoldAccent.copy(alpha = 0.92f),
                                            fontSize = 7.8.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.8.sp
                                        )
                                        if (dialogScrollState.canScrollForward) {
                                            Text(
                                                text = "Scroll ↓ for all hands",
                                                color = Color(0xFFA7F3D0).copy(alpha = 0.9f),
                                                fontSize = 7.6.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                if (useCompactGrid) {
                                    showdownHands.chunked(2).forEach { pair ->
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            pair.forEach { entry ->
                                                val rowBg = if (entry.isWinner) Color(0xFF281D0A).copy(alpha = 0.95f) else Color(0xFF1A120C).copy(alpha = 0.92f)
                                                val rowBorder = if (entry.isWinner) DeckColors.GoldAccent.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.16f)
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(rowBg)
                                                        .border(if (entry.isWinner) 1.dp else 0.7.dp, rowBorder, RoundedCornerShape(10.dp))
                                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                                ) {
                                                    Column(
                                                        verticalArrangement = Arrangement.spacedBy(1.dp),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Text(
                                                                text = entry.name,
                                                                color = if (entry.isWinner) DeckColors.GoldAccent else Color(0xFFF3E7CE),
                                                                fontSize = 9.8.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            if (entry.isWinner) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(4.dp),
                                                                    color = DeckColors.GoldAccent
                                                                ) {
                                                                    Text(
                                                                        text = "WIN",
                                                                        color = DeckColors.InkDark,
                                                                        fontSize = 6.4.sp,
                                                                        fontWeight = FontWeight.Black,
                                                                        modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        SuitRichText(
                                                            text = entry.scoreLabel,
                                                            color = if (entry.isWinner) Color(0xFFA7F3D0) else Color(0xFFD6CFC0),
                                                            fontSize = 8.6.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (!entry.subtitle.isNullOrBlank()) {
                                                            SuitRichText(
                                                                text = entry.subtitle,
                                                                color = DeckColors.GoldAccent.copy(alpha = 0.85f),
                                                                fontSize = 7.4.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                    if (entry.cards.isNotEmpty()) {
                                                        val overlap = if (entry.cards.size > 4) (-9).dp else 2.dp
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(overlap),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                                        ) {
                                                            entry.cards.forEach { c ->
                                                                OriginalPlayingCardView(
                                                                    card = c,
                                                                    isPlayable = entry.isWinner,
                                                                    isCompactTrick = true,
                                                                    cardWidth = 28.dp
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            if (pair.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                } else showdownHands.forEach { entry ->
                                    val rowBg = if (entry.isWinner) Color(0xFF281D0A).copy(alpha = 0.95f) else Color(0xFF1A120C).copy(alpha = 0.92f)
                                    val rowBorder = if (entry.isWinner) DeckColors.GoldAccent.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.16f)
                                    if (entry.cards.size > 6 || entry.cardGroups.isNotEmpty()) {
                                        val miniW = when {
                                            entry.cards.size > 14 && isCompactLandscape -> 26.dp
                                            entry.cards.size > 14 -> 28.dp
                                            else -> 30.dp
                                        }
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(rowBg)
                                                .border(if (entry.isWinner) 1.dp else 0.7.dp, rowBorder, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(
                                                        text = entry.name,
                                                        color = if (entry.isWinner) DeckColors.GoldAccent else Color(0xFFF3E7CE),
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (entry.isWinner) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = DeckColors.GoldAccent
                                                        ) {
                                                            Text(
                                                                text = "WIN",
                                                                color = DeckColors.InkDark,
                                                                fontSize = 6.8.sp,
                                                                fontWeight = FontWeight.Black,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    SuitRichText(
                                                        text = entry.scoreLabel,
                                                        color = if (entry.isWinner) Color(0xFFA7F3D0) else Color(0xFFE7DEC9),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (!entry.subtitle.isNullOrBlank()) {
                                                        SuitRichText(
                                                            text = entry.subtitle,
                                                            color = DeckColors.GoldAccent.copy(alpha = 0.85f),
                                                            fontSize = 7.6.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                            if (entry.cardGroups.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    entry.cardGroups.forEach { (grpLabel, grpCards) ->
                                                        if (grpCards.isNotEmpty()) {
                                                            val isLoose = grpLabel.equals("Loose", ignoreCase = true)
                                                            val isPure = grpLabel.equals("Pure", ignoreCase = true) || grpLabel.equals("Tunnella", ignoreCase = true)
                                                            val grpBorder = when {
                                                                isPure -> DeckColors.EmeraldHighlight.copy(alpha = 0.65f)
                                                                isLoose -> Color(0xFFFB7185).copy(alpha = 0.45f)
                                                                else -> DeckColors.GoldAccent.copy(alpha = 0.5f)
                                                            }
                                                            Column(
                                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .background(Color.Black.copy(alpha = 0.25f))
                                                                    .border(0.7.dp, grpBorder, RoundedCornerShape(6.dp))
                                                                    .padding(horizontal = 3.dp, vertical = 2.dp)
                                                            ) {
                                                                Text(
                                                                    text = grpLabel.uppercase(),
                                                                    color = when {
                                                                        isPure -> Color(0xFFA7F3D0)
                                                                        isLoose -> Color(0xFFFDA4AF)
                                                                        else -> DeckColors.GoldAccent.copy(alpha = 0.9f)
                                                                    },
                                                                    fontSize = 5.8.sp,
                                                                    fontWeight = FontWeight.Black,
                                                                    letterSpacing = 0.4.sp,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    modifier = Modifier.padding(horizontal = 1.dp)
                                                                )
                                                                Row(
                                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    grpCards.forEach { c ->
                                                                        OriginalPlayingCardView(
                                                                            card = c,
                                                                            isPlayable = false,
                                                                            isCompactTrick = true,
                                                                            cardWidth = miniW
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            } else {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    entry.cards.forEach { c ->
                                                        OriginalPlayingCardView(
                                                            card = c,
                                                            isPlayable = entry.isWinner,
                                                            isCompactTrick = true,
                                                            cardWidth = miniW
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(rowBg)
                                                .border(if (entry.isWinner) 1.dp else 0.7.dp, rowBorder, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = entry.name,
                                                        color = if (entry.isWinner) DeckColors.GoldAccent else Color(0xFFF3E7CE),
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (entry.isWinner) {
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = DeckColors.GoldAccent
                                                        ) {
                                                            Text(
                                                                text = "WIN",
                                                                color = DeckColors.InkDark,
                                                                fontSize = 6.6.sp,
                                                                fontWeight = FontWeight.Black,
                                                                modifier = Modifier.padding(horizontal = 3.5.dp, vertical = 0.5.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                SuitRichText(
                                                    text = entry.scoreLabel,
                                                    color = if (entry.isWinner) Color(0xFFA7F3D0) else Color(0xFFD6CFC0),
                                                    fontSize = 8.8.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (!entry.subtitle.isNullOrBlank()) {
                                                    SuitRichText(
                                                        text = entry.subtitle,
                                                        color = DeckColors.GoldAccent.copy(alpha = 0.85f),
                                                        fontSize = 7.6.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (entry.cards.isNotEmpty()) {
                                                val overlap = when {
                                                    entry.cards.size > 4 -> (-9).dp
                                                    else -> 3.dp
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(overlap),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .weight(1.45f, fill = false)
                                                        .horizontalScroll(rememberScrollState())
                                                ) {
                                                    entry.cards.forEach { c ->
                                                        OriginalPlayingCardView(
                                                            card = c,
                                                            isPlayable = entry.isWinner,
                                                            isCompactTrick = true,
                                                            cardWidth = 30.dp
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

                    Spacer(modifier = Modifier.height(if (hasCards && isCompactLandscape) 0.dp else 2.dp))

                    if (onUndo != null) {
                        OutlinedButton(
                            onClick = onUndo,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.fillMaxWidth().height(if (hasCards && isCompactLandscape) 34.dp else 38.dp)
                        ) {
                            Text(
                                text = "↶  $undoLabel",
                                color = DeckColors.GoldAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onLobby,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(if (hasCards && isCompactLandscape) 34.dp else 38.dp)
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
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1.25f).height(if (hasCards && isCompactLandscape) 34.dp else 38.dp)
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
    cardWidth: Dp? = null,
    isMuted: Boolean = false,
    compactSolitaireStack: Boolean = false
) {
    val baseSuitColor = if (card.suit.isRed) Color(0xFFDC2626) else Color(0xFF0F172A)
    val suitColor = if (isMuted) baseSuitColor.copy(alpha = 0.72f) else baseSuitColor
    val cardW = cardWidth ?: if (isCompactTrick) 56.dp else 68.dp
    val scale = (cardW / 58.dp).coerceIn(0.52f, 1.35f)
    val cardH = cardW * 1.46f
    val innerH = (cardH - 2.6.dp).coerceAtLeast(24.dp)
    // Enlarged bold rank numbers so cards are instantly readable even when fanned tightly
    val cornerRankSp = (cardW.value * 0.305f).coerceIn(9.5f, 21.0f).sp
    val cornerPipSize = (cardW * 0.17f).coerceIn(6.5.dp, 12.0.dp)
    val isMiniFace = cardW <= 34.dp && !compactSolitaireStack
    val cornerRadius = (8.5f * scale.coerceAtMost(1.05f)).coerceIn(4.5f, 10f).dp
    val cornerPadH = if (isMiniFace) 1.5.dp else if (compactSolitaireStack) (cardW * 0.042f).coerceIn(1.5.dp, 3.5.dp) else (cardW * 0.065f).coerceIn(2.5.dp, 5.dp)
    val cornerPadV = if (isMiniFace) 1.5.dp else (cardH * 0.030f).coerceIn(1.8.dp, 4.dp)
    val cornerSuitPath = remember { Path() }
    val centerSuitPath = remember { Path() }
    val isAce = card.rank == Rank.ACE
    val isCourt = card.rank == Rank.JACK || card.rank == Rank.QUEEN || card.rank == Rank.KING
    val suitTintBorder = baseSuitColor.copy(alpha = if (isMuted) 0.14f else 0.24f)
    val suitTintFill = baseSuitColor.copy(alpha = if (isMuted) 0.02f else 0.045f)

    Box(modifier = Modifier.size(width = cardW, height = cardH)) {
        // Cardstock bevel shadow lip
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 2.2.dp)
                .background(if (isMuted) Color(0xFF6B655B) else Color(0xFF7D6B54), RoundedCornerShape(cornerRadius))
        )
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = if (isMuted) Color(0xFFE2DDD3) else DeckColors.IvoryCard,
            border = BorderStroke(
                if (isPlayable) 1.8.dp else 1.1.dp,
                when {
                    isPlayable -> DeckColors.GoldAccent
                    isMuted -> Color(0xFFB5AC9B)
                    else -> baseSuitColor.copy(alpha = 0.30f)
                }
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
                            colors = if (isMuted) {
                                listOf(Color(0xFFE8E3D9), Color(0xFFDFD9CD), Color(0xFFD5CEBF))
                            } else {
                                listOf(Color(0xFFFFFEFA), Color(0xFFFBF7EE), Color(0xFFF4ECDC))
                            }
                        )
                    )
                    .padding(horizontal = cornerPadH, vertical = cornerPadV)
            ) {
                // Subtle suit-tinted interior border for effortless color scanning
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(suitTintFill, RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(3.dp)))
                        .border(
                            0.9.dp,
                            suitTintBorder,
                            RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(3.dp))
                        )
                )

                // Mini-card crisp split layout (<=34.dp): centered bold rank on top, clean suit emblem on bottom — zero overlap
                if (isMiniFace) {
                    val miniRankSp = (cardW.value * if (card.rank == Rank.TEN) 0.37f else 0.42f).coerceIn(9.0f, 13.0f).sp
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 1.dp)
                    ) {
                        Text(
                            text = card.rank.label,
                            color = suitColor,
                            fontWeight = FontWeight.Black,
                            fontSize = miniRankSp,
                            lineHeight = miniRankSp,
                            letterSpacing = if (card.rank == Rank.TEN) (-1.1).sp else (-0.2).sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                        Canvas(modifier = Modifier.size((cardW * 0.56f).coerceIn(12.dp, 18.dp))) {
                            drawSuitVector(
                                suit = card.suit,
                                cx = size.width * 0.5f,
                                cy = size.height * 0.5f,
                                r = size.minDimension * 0.45f,
                                color = suitColor,
                                path = centerSuitPath
                            )
                        }
                    }
                } else {
                // Top-Left Corner Index: horizontal rank + suit for stacked solitaire columns so suits never hide or clip
                if (compactSolitaireStack) {
                    val stackRankSp = (cardW.value * if (card.rank == Rank.TEN) 0.255f else 0.305f).coerceIn(9.0f, 15.5f).sp
                    val stackPipSize = (cardW * 0.26f).coerceIn(8.0.dp, 12.5.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                            .padding(horizontal = 1.5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            card.rank.label,
                            color = suitColor,
                            fontWeight = FontWeight.Black,
                            fontSize = stackRankSp,
                            lineHeight = stackRankSp,
                            letterSpacing = if (card.rank == Rank.TEN) (-1.2).sp else (-0.2).sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                        Canvas(modifier = Modifier.size(stackPipSize)) {
                            drawSuitVector(
                                suit = card.suit,
                                cx = size.width * 0.5f,
                                cy = size.height * 0.5f,
                                r = size.minDimension * 0.45f,
                                color = suitColor,
                                path = cornerSuitPath
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 1.5.dp, top = 0.5.dp)
                    ) {
                        Text(
                            card.rank.label,
                            color = suitColor,
                            fontWeight = FontWeight.Black,
                            fontSize = cornerRankSp,
                            lineHeight = cornerRankSp,
                            letterSpacing = if (card.rank == Rank.TEN) (-1.8).sp else (-0.4).sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Canvas(modifier = Modifier.size(cornerPipSize)) {
                            drawSuitVector(
                                suit = card.suit,
                                cx = size.width * 0.5f,
                                cy = size.height * 0.5f,
                                r = size.minDimension * 0.44f,
                                color = suitColor,
                                path = cornerSuitPath
                            )
                        }
                    }
                }

                // Single Large Centered Suit Icon — Zero Counted Pip Grid Clutter
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width * 0.5f
                    val cy = size.height * 0.52f
                    val emblemR = minOf(size.width, size.height) * 0.34f
                    if (isAce) {
                        val ringR = emblemR * 1.24f
                        drawCircle(
                            color = DeckColors.GoldDark.copy(alpha = 0.55f),
                            radius = ringR,
                            center = Offset(cx, cy),
                            style = Stroke(width = 1.6f)
                        )
                    }
                    if (isCourt) {
                        // Compact subtle gold crown mark above the center suit icon
                        val cw = emblemR * 0.86f
                        val ch = emblemR * 0.44f
                        val topY = cy - emblemR * 1.02f - ch
                        val crown = Path().apply {
                            moveTo(cx - cw * 0.5f, topY + ch)
                            lineTo(cx - cw * 0.45f, topY + ch * 0.25f)
                            lineTo(cx - cw * 0.18f, topY + ch * 0.62f)
                            lineTo(cx, topY)
                            lineTo(cx + cw * 0.18f, topY + ch * 0.62f)
                            lineTo(cx + cw * 0.45f, topY + ch * 0.25f)
                            lineTo(cx + cw * 0.5f, topY + ch)
                            close()
                        }
                        drawPath(crown, color = Color(0xFFD4A843))
                        drawPath(crown, color = Color(0xFF8A6518), style = Stroke(width = 0.9f))
                    }
                    drawSuitVector(
                        suit = card.suit,
                        cx = cx,
                        cy = cy,
                        r = emblemR,
                        color = suitColor,
                        path = centerSuitPath
                    )
                }
                }

                // Bottom-Right Inverted Enlarged Corner Index + Vector Suit Pip
                if (!compactSolitaireStack && cardW >= 42.dp) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .rotate(180f)
                            .padding(start = 1.5.dp, top = 0.5.dp)
                    ) {
                        Text(
                            card.rank.label,
                            color = suitColor,
                            fontWeight = FontWeight.Black,
                            fontSize = cornerRankSp,
                            lineHeight = cornerRankSp,
                            letterSpacing = if (card.rank == Rank.TEN) (-1.8).sp else (-0.4).sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Canvas(modifier = Modifier.size(cornerPipSize)) {
                            drawSuitVector(
                                suit = card.suit,
                                cx = size.width * 0.5f,
                                cy = size.height * 0.5f,
                                r = size.minDimension * 0.44f,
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
