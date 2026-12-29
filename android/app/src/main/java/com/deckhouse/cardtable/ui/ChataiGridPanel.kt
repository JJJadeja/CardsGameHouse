package com.deckhouse.cardtable.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.data.CardSoundEngine
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.engine.NewGamesEngines
import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.DeckFactory
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Chatai (Shared 8×8 Teen Patti Board):
 * - 1 shared 8×8 grid (64 cells) fitting all 52 cards with room to expand.
 * - Supports BOTH tap-to-select + tap-slot AND smooth drag-and-drop onto any adjacent open slot.
 * - Full unclipped rival seating (chair, bust, card fan, and nameplate) right behind the wooden rail.
 * - Live compact scoreboard strip showing every player's score + recent "+pts" delta.
 * - Crisp non-occluding combo halo BEHIND/AROUND scoring cards + per-hit point pills + clear pop-up banner.
 */
@Composable
fun ChataiGridPanel(
    widthSizeClass: WindowWidthSizeClass,
    gameMode: GameMode,
    requestedPlayers: Int?,
    onSelectPlayerCount: (Int?) -> Unit,
    difficulty: BotDifficulty,
    saveState: LocalSaveState,
    onHostWifi: () -> Unit,
    onJoinWifi: () -> Unit,
    onMatchFinished: (Boolean) -> Unit,
    onExitLobby: () -> Unit
) {
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val effectivePlayers = (requestedPlayers ?: gameMode.defaultPlayers).coerceIn(gameMode.minPlayers, gameMode.maxPlayers)
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp || widthSizeClass != WindowWidthSizeClass.Compact
    val haptics = LocalHapticFeedback.current

    var dealEpoch by remember(effectivePlayers) { mutableIntStateOf(0) }
    var comboMultiplier by remember { mutableStateOf(false) }
    var rulesOpen by remember { mutableStateOf(false) }

    val initDeck = remember(effectivePlayers, dealEpoch) { DeckFactory.standardShuffled() }
    val centerCells = remember(effectivePlayers) { NewGamesEngines.chataiCenterCells(effectivePlayers) }
    val centerSet = remember(centerCells) { centerCells.toSet() }

    var board by remember(effectivePlayers, dealEpoch) {
        val list = MutableList<PlayingCard?>(NewGamesEngines.CHATAI_CELL_COUNT) { null }
        centerCells.forEachIndexed { idx, cellIdx ->
            list[cellIdx] = initDeck.getOrNull(idx)
        }
        mutableStateOf(list.toList())
    }
    var hands by remember(effectivePlayers, dealEpoch) {
        var cursor = centerCells.size
        val deal = List(effectivePlayers) {
            val h = initDeck.subList(cursor, (cursor + NewGamesEngines.CHATAI_HAND_SIZE).coerceAtMost(initDeck.size)).toList()
            cursor += NewGamesEngines.CHATAI_HAND_SIZE
            h
        }
        mutableStateOf(deal)
    }
    var drawPile by remember(effectivePlayers, dealEpoch) {
        val start = (centerCells.size + effectivePlayers * NewGamesEngines.CHATAI_HAND_SIZE).coerceAtMost(initDeck.size)
        mutableStateOf(initDeck.subList(start, initDeck.size).toList())
    }
    var scores by remember(effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers) { 0 }) }
    var bestPlayCards by remember(effectivePlayers, dealEpoch) {
        mutableStateOf(List<List<PlayingCard>>(effectivePlayers) { emptyList() })
    }
    var bestPlayLabel by remember(effectivePlayers, dealEpoch) {
        mutableStateOf(List(effectivePlayers) { "—" })
    }
    var selectedHandIdx by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var activeSeat by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var lastPlacedCell by remember(effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }

    // Per-hit combo animation + detailed score breakdown banner
    var comboFlashCells by remember(effectivePlayers, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var comboFlashHits by remember(effectivePlayers, dealEpoch) { mutableStateOf<List<NewGamesEngines.ChataiComboHit>>(emptyList()) }
    var comboFlashSeat by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(-1) }
    var comboFlashActor by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashTitle by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashBreakdown by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashPoints by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashAccent by remember(effectivePlayers, dealEpoch) { mutableStateOf(DeckColors.GoldAccent) }
    var comboFlashEpoch by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    val comboProgress = remember { Animatable(1f) }
    LaunchedEffect(comboFlashEpoch) {
        if (comboFlashEpoch == 0) return@LaunchedEffect
        comboProgress.snapTo(0f)
        comboProgress.animateTo(1f, animationSpec = tween(durationMillis = 2350, easing = LinearEasing))
    }

    // Subtle pulse for open adjacent drop slots when it's the player's turn
    val slotPulseTransition = rememberInfiniteTransition(label = "chataiSlotPulse")
    val slotPulse by slotPulseTransition.animateFloat(
        initialValue = 0.36f,
        targetValue = 0.80f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chataiSlotAlpha"
    )

    // Drag-and-drop state (coexists cleanly with tap-select + tap-slot)
    var rootWindowOffset by remember { mutableStateOf(Offset.Zero) }
    val cellBoundsMap = remember(effectivePlayers, dealEpoch) { mutableStateMapOf<Int, Rect>() }
    var draggingCardIdx by remember(effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }
    var draggingCard by remember(effectivePlayers, dealEpoch) { mutableStateOf<PlayingCard?>(null) }
    var dragWindowPos by remember { mutableStateOf(Offset.Zero) }
    var dragHoverCell by remember(effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }
    val dragLiftPx = with(density) { 46.dp.toPx() }
    val dragSnapRadiusPx = with(density) { 30.dp.toPx() }

    var statusText by remember(effectivePlayers, dealEpoch) {
        mutableStateOf("Tap or drag a card to any glowing slot")
    }
    var matchComplete by remember(effectivePlayers, dealEpoch) { mutableStateOf<Boolean?>(null) }

    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val playerAvatar = saveState.selectedCharacter
    val rivalAvatars = remember(playerAvatar) { prioritizedRivals(playerAvatar, GameMode.CHATAI_GRID) }
    var seatMoods by remember(effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers) { ToonMood.IDLE }) }
    var seatSpeech by remember(effectivePlayers, dealEpoch) { mutableStateOf(List<String?>(effectivePlayers) { null }) }
    var reactEpoch by remember { mutableIntStateOf(0) }

    fun seatName(seat: Int): String = if (seat == 0) {
        saveState.playerName.substringBefore(" ")
    } else {
        rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.BYTE }.displayName
    }

    fun triggerSeatReact(seat: Int, mood: ToonMood, text: String? = null) {
        seatMoods = seatMoods.mapIndexed { i, prev -> if (i == seat) mood else prev }
        seatSpeech = seatSpeech.mapIndexed { i, prev -> if (i == seat) text else prev }
        reactEpoch += 1
    }

    LaunchedEffect(reactEpoch, matchComplete) {
        if (reactEpoch == 0 || matchComplete != null) return@LaunchedEffect
        delay(2200)
        seatMoods = List(effectivePlayers) { i -> if (i == activeSeat) ToonMood.THINK else ToonMood.IDLE }
        seatSpeech = List(effectivePlayers) { null }
    }

    val playerHand = hands.firstOrNull() ?: emptyList()
    val safeSelectedIdx = if (selectedHandIdx in playerHand.indices) selectedHandIdx else 0
    val selectedCard = if (activeSeat == 0 && matchComplete == null) playerHand.getOrNull(safeSelectedIdx) else null
    val validCells = remember(board) { NewGamesEngines.chataiValidCells(board) }
    val filledCount = remember(board) { board.count { it != null } }

    fun findTargetValidCell(windowPoint: Offset, validSet: Set<Int>): Int? {
        val probe = Offset(windowPoint.x, windowPoint.y - dragLiftPx)
        cellBoundsMap.entries.firstOrNull { (cellIdx, rect) ->
            cellIdx in validSet && rect.contains(probe)
        }?.let { return it.key }
        var bestCell: Int? = null
        var bestDist = dragSnapRadiusPx
        for ((cellIdx, rect) in cellBoundsMap) {
            if (cellIdx !in validSet) continue
            val d = hypot(rect.center.x - probe.x, rect.center.y - probe.y)
            if (d < bestDist) {
                bestDist = d
                bestCell = cellIdx
            }
        }
        return bestCell
    }

    fun placeMove(seat: Int, handIdx: Int, cellIdx: Int) {
        if (matchComplete != null) return
        val seatHand = hands.getOrElse(seat) { return }
        val card = seatHand.getOrNull(handIdx) ?: return
        if (cellIdx !in 0 until NewGamesEngines.CHATAI_CELL_COUNT || board[cellIdx] != null) return

        val eval = NewGamesEngines.scoreChataiPlacement(board, cellIdx, card, comboMultiplier)
        val nextBoard = board.toMutableList().apply { this[cellIdx] = card }.toList()
        val nextScores = scores.mapIndexed { i, sc -> if (i == seat) sc + eval.totalPoints else sc }
        val newTotal = nextScores.getOrElse(seat) { 0 }

        var nextDraw = drawPile
        val remainingHand = seatHand.toMutableList().apply { removeAt(handIdx) }
        if (nextDraw.isNotEmpty() && remainingHand.size < NewGamesEngines.CHATAI_HAND_SIZE) {
            remainingHand.add(nextDraw.first())
            nextDraw = nextDraw.drop(1)
        }
        val nextHands = hands.mapIndexed { i, h -> if (i == seat) remainingHand.toList() else h }

        board = nextBoard
        hands = nextHands
        drawPile = nextDraw
        scores = nextScores
        lastPlacedCell = cellIdx

        cardFlights.launch(
            fromKey = if (seat == 0) "chatai_hand" else "chatai_seat_$seat",
            toKey = "chatai_cell_$cellIdx",
            card = card,
            startFaceUp = seat == 0,
            endFaceUp = true,
            cardWidthDp = 38f
        )

        if (eval.totalPoints > 0) {
            val bestHit = eval.hits.maxByOrNull { it.points }
            val topPts = bestHit?.points ?: 0
            val tierAccent = when {
                topPts >= 100 -> Color(0xFFFFB703) // Trio — Royal Gold
                topPts >= 60 -> Color(0xFF34D399)  // Pure Sequence — Emerald-Gold
                topPts >= 40 -> Color(0xFFFBBF24)  // Sequence — Amber
                topPts >= 20 -> Color(0xFF38BDF8)  // Color — Sky-Gold
                else -> Color(0xFFFDE68A)          // Double — Warm Ivory-Gold
            }
            val title = when {
                eval.hits.size >= 3 -> "TRIPLE COMBO!"
                eval.hits.size == 2 -> "DOUBLE COMBO!"
                bestHit != null -> bestHit.combo.uppercase()
                else -> "COMBO!"
            }
            val actor = if (seat == 0) "YOU" else seatName(seat).uppercase()
            val breakdown = if (eval.hits.size == 1) {
                val h = eval.hits.first()
                val cardsStr = h.cells.mapNotNull { nextBoard[it] }.joinToString(" ") { "${it.rank.label}${it.suit.symbol}" }
                "$cardsStr · ${h.axis} +${h.points} → Total $newTotal pts"
            } else {
                val parts = eval.hits.joinToString(" + ") { "${it.shortTag} ${it.points}" }
                val multNote = if (eval.multiplier > 1) " ×${eval.multiplier}" else ""
                "$parts$multNote = +${eval.totalPoints} → Total $newTotal pts"
            }
            comboFlashCells = eval.hits.flatMap { it.cells }.toSet()
            comboFlashHits = eval.hits
            comboFlashSeat = seat
            comboFlashActor = actor
            comboFlashTitle = title
            comboFlashBreakdown = breakdown
            comboFlashPoints = if (eval.multiplier > 1) "+${eval.totalPoints} ×${eval.multiplier}" else "+${eval.totalPoints}"
            comboFlashAccent = tierAccent
            comboFlashEpoch += 1
        }

        if (eval.hits.isNotEmpty()) {
            val bestHit = eval.hits.maxByOrNull { it.points }
            if (bestHit != null) {
                val curBestPts = NewGamesEngines.evaluateChataiLine(bestPlayCards.getOrElse(seat) { emptyList() }).third
                if (bestHit.points >= curBestPts) {
                    bestPlayCards = bestPlayCards.mapIndexed { i, prev ->
                        if (i == seat) bestHit.cells.mapNotNull { nextBoard[it] } else prev
                    }
                    bestPlayLabel = bestPlayLabel.mapIndexed { i, prev ->
                        if (i == seat) bestHit.combo else prev
                    }
                }
            }
        }

        val hitSummary = if (eval.hits.isNotEmpty()) {
            val parts = eval.hits.joinToString(" + ") { "${it.shortTag} ${it.points}" }
            if (eval.multiplier > 1) "$parts (×${eval.multiplier} = +${eval.totalPoints})" else "$parts (+${eval.totalPoints})"
        } else ""

        if (eval.totalPoints > 0) {
            CardSoundEngine.playTrumpChime(saveState.soundEnabled)
            if (saveState.hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } else {
            CardSoundEngine.playCardSnap(saveState.soundEnabled)
        }

        if (seat == 0) {
            selectedHandIdx = 0
            if (eval.totalPoints > 0) {
                triggerSeatReact(0, ToonMood.HAPPY, "+${eval.totalPoints} pts!")
                statusText = "You: $hitSummary"
            } else {
                triggerSeatReact(0, ToonMood.THINK, "Nice spot")
                statusText = "You placed ${card.rank.label}${card.suit.symbol}"
            }
        } else {
            // Keep rival reaction expression visible without a bubble overlapping the top header
            if (eval.totalPoints > 0) {
                triggerSeatReact(seat, ToonMood.HAPPY, null)
                statusText = "${seatName(seat)}: $hitSummary"
            } else {
                statusText = "${seatName(seat)} placed ${card.rank.label}${card.suit.symbol}"
            }
        }

        val nextValid = NewGamesEngines.chataiValidCells(nextBoard)
        val boardFull = nextBoard.all { it != null } || nextValid.isEmpty()
        val anyCardsLeft = nextHands.any { it.isNotEmpty() }

        if (boardFull || !anyCardsLeft) {
            val myPts = nextScores.firstOrNull() ?: 0
            val bestOpp = nextScores.drop(1).maxOrNull() ?: 0
            val won = myPts >= bestOpp
            matchComplete = won
            triggerSeatReact(
                0,
                if (won) ToonMood.HAPPY else ToonMood.SHOCK,
                if (won) "Winner! $myPts pts" else "Finished $myPts pts"
            )
            statusText = if (won) "Victory · $myPts vs $bestOpp" else "Round complete · $myPts vs $bestOpp"
            CardSoundEngine.playMatchOutcome(saveState.soundEnabled, won)
            onMatchFinished(won)
        } else {
            var nextSeat = (seat + 1) % effectivePlayers
            var tries = 0
            while (tries < effectivePlayers && nextHands[nextSeat].isEmpty()) {
                nextSeat = (nextSeat + 1) % effectivePlayers
                tries += 1
            }
            activeSeat = nextSeat
        }
    }

    val latestPlaceMove by rememberUpdatedState(::placeMove)
    val latestValidCells by rememberUpdatedState(validCells)

    // Bot turn automation (waits slightly longer after a combo so player can admire the score animation)
    LaunchedEffect(activeSeat, filledCount, matchComplete, effectivePlayers, dealEpoch, comboMultiplier) {
        if (matchComplete != null || activeSeat == 0) return@LaunchedEffect
        val botHand = hands.getOrElse(activeSeat) { emptyList() }
        if (botHand.isEmpty()) {
            var nextSeat = (activeSeat + 1) % effectivePlayers
            var tries = 0
            while (tries < effectivePlayers && hands.getOrElse(nextSeat) { emptyList() }.isEmpty()) {
                nextSeat = (nextSeat + 1) % effectivePlayers
                tries += 1
            }
            if (nextSeat != activeSeat) activeSeat = nextSeat
            return@LaunchedEffect
        }
        delay(if (comboProgress.value < 0.75f) 1150L else 680L)
        val move = NewGamesEngines.chooseChataiBotMove(board, botHand, comboMultiplier, difficulty)
        if (move != null) {
            placeMove(activeSeat, move.handIndex, move.cellIndex)
        }
    }

    @Composable
    fun DraggableHandCard(idx: Int, card: PlayingCard, cardW: androidx.compose.ui.unit.Dp, selLiftDp: androidx.compose.ui.unit.Dp) {
        val isPlayerTurn = activeSeat == 0 && matchComplete == null
        val isSel = isPlayerTurn && idx == safeSelectedIdx
        val isDraggingThis = draggingCardIdx == idx
        var localOrigin by remember(idx, card.id) { mutableStateOf(Offset.Zero) }
        Box(
            modifier = Modifier
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        localOrigin = coords.positionInWindow()
                    }
                }
                .graphicsLayer {
                    alpha = if (isDraggingThis) 0.25f else 1f
                    translationY = if (isSel && !isDraggingThis) with(density) { (-selLiftDp).toPx() } else 0f
                }
                .border(
                    width = if (isSel) 2.2.dp else 0.dp,
                    color = if (isSel) DeckColors.GoldAccent else Color.Transparent,
                    shape = RoundedCornerShape(9.dp)
                )
                .pointerInput(idx, card.id, isPlayerTurn) {
                    if (!isPlayerTurn) return@pointerInput
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            selectedHandIdx = idx
                            draggingCardIdx = idx
                            draggingCard = card
                            val startPos = localOrigin + startOffset
                            dragWindowPos = startPos
                            dragHoverCell = findTargetValidCell(startPos, latestValidCells)
                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                            if (saveState.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val nextPos = dragWindowPos + dragAmount
                            dragWindowPos = nextPos
                            val nextHover = findTargetValidCell(nextPos, latestValidCells)
                            if (nextHover != dragHoverCell && nextHover != null && saveState.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            dragHoverCell = nextHover
                        },
                        onDragEnd = {
                            val target = dragHoverCell
                            val dIdx = draggingCardIdx
                            draggingCardIdx = null
                            draggingCard = null
                            dragHoverCell = null
                            if (target != null && dIdx != null) {
                                latestPlaceMove(0, dIdx, target)
                            }
                        },
                        onDragCancel = {
                            draggingCardIdx = null
                            draggingCard = null
                            dragHoverCell = null
                        }
                    )
                }
                .clickable(enabled = isPlayerTurn) {
                    selectedHandIdx = idx
                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                    if (saveState.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
        ) {
            OriginalPlayingCardView(
                card = card,
                isPlayable = isPlayerTurn,
                isCompactTrick = true,
                cardWidth = cardW
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    rootWindowOffset = coords.positionInWindow()
                }
            }
    ) {
        HoyleParlorTableLayout(
            feltTheme = saveState.feltTheme,
            roomTheme = saveState.roomTheme,
            isLandscape = isLandscape,
            showPortraitRoomBackdrop = true,
            clipTopSeatsToRail = false,
            topRailInsetOverride = if (!isLandscape) {
                when {
                    effectivePlayers >= 4 -> 92.dp
                    effectivePlayers == 3 -> 100.dp
                    else -> 110.dp
                }
            } else null,
            flightController = cardFlights,
            headerContent = {
                IconButton(onClick = onExitLobby, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Chatai 8×8 · ${effectivePlayers}P",
                        color = DeckColors.GoldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    SuitRichText(
                        text = "$filledCount/52 · Deck ${drawPile.size} · ${if (comboMultiplier) "×N" else "Sum"} · $statusText",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ParlorTableMenuButton(
                    seatCounts = listOf(2, 3, 4),
                    selectedSeatCount = effectivePlayers,
                    onSelectSeatCount = { onSelectPlayerCount(it) },
                    extraActions = listOf(
                        ParlorMenuAction(
                            label = if (comboMultiplier) "Scoring: Combo ×N" else "Scoring: Sum",
                            checked = comboMultiplier,
                            onClick = { comboMultiplier = !comboMultiplier }
                        )
                    ),
                    onHostWifi = onHostWifi,
                    onJoinWifi = onJoinWifi,
                    onNewDeal = { dealEpoch += 1 },
                    onOpenRules = { rulesOpen = true },
                    onExitLobby = onExitLobby
                )
            },
            topSeatsContent = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (effectivePlayers >= 4) 6.dp else 16.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (!isLandscape) 4.dp else 0.dp)
                ) {
                    for (seat in 1 until effectivePlayers) {
                        val av = rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.BYTE }
                        val isSeatTurn = activeSeat == seat && matchComplete == null
                        val showChair = !isLandscape || effectivePlayers > 2
                        val seatAvatarSize = when {
                            isLandscape -> 58.dp
                            effectivePlayers >= 4 -> 60.dp
                            effectivePlayers == 3 -> 70.dp
                            else -> 80.dp
                        }
                        RivalSeatPod(
                            avatar = av,
                            displayName = seatName(seat),
                            statLabel = "${scores.getOrElse(seat) { 0 }} pts",
                            cardCount = hands.getOrElse(seat) { emptyList() }.size,
                            mood = seatMoods.getOrElse(seat) { ToonMood.IDLE },
                            isTurn = isSeatTurn,
                            speech = if (!isLandscape) null else seatSpeech.getOrElse(seat) { null },
                            avatarSize = seatAvatarSize,
                            compactHorizontal = effectivePlayers >= 3,
                            allowTapEmote = true,
                            roomBlendEnabled = true,
                            anchorNameplateTight = true,
                            showChairBack = showChair,
                            allowLandscapeHeroSize = true,
                            modifier = Modifier.cardFlightAnchor("chatai_seat_$seat")
                        )
                    }
                }
            },
            playerSeatContent = if (isLandscape) {
                {
                    PlayerTableSeat(
                        avatar = playerAvatar,
                        playerName = saveState.playerName,
                        mood = seatMoods.firstOrNull() ?: ToonMood.IDLE,
                        isTurn = activeSeat == 0 && matchComplete == null,
                        speech = seatSpeech.firstOrNull(),
                        avatarSize = 62.dp,
                        subTag = "${scores.firstOrNull() ?: 0}p",
                        onTapCharacter = {
                            triggerSeatReact(0, ToonMood.THINK, "Read the grid!")
                        }
                    )
                }
            } else null,
            bottomDockContent = {
                if (isLandscape) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .cardFlightAnchor("chatai_hand")
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        playerHand.forEachIndexed { idx, card ->
                            DraggableHandCard(idx = idx, card = card, cardW = 42.dp, selLiftDp = 6.dp)
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.56f),
                            border = BorderStroke(
                                1.1.dp,
                                if (activeSeat == 0 && matchComplete == null) DeckColors.GoldAccent.copy(alpha = 0.85f)
                                else Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .clickable { triggerSeatReact(0, ToonMood.THINK, "Read the grid!") }
                            ) {
                                ToonCharacterHead(
                                    avatar = playerAvatar,
                                    mood = seatMoods.firstOrNull() ?: ToonMood.IDLE,
                                    isTurn = activeSeat == 0 && matchComplete == null,
                                    accentColor = DeckColors.GoldAccent,
                                    size = 38.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${seatName(0)} · ${scores.firstOrNull() ?: 0} pts",
                                        color = if (activeSeat == 0 && matchComplete == null) DeckColors.GoldAccent else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = seatSpeech.firstOrNull() ?: if (activeSeat == 0 && matchComplete == null && (draggingCard != null || selectedCard != null)) {
                                            val active = draggingCard ?: selectedCard!!
                                            if (draggingCard != null) {
                                                "Drop ${active.rank.label}${active.suit.symbol} onto a golden slot"
                                            } else {
                                                "Tap a slot or drag ${active.rank.label}${active.suit.symbol} onto the board"
                                            }
                                        } else if (matchComplete == null) {
                                            "${seatName(activeSeat)}'s turn..."
                                        } else {
                                            "Round complete"
                                        },
                                        color = Color.White.copy(alpha = 0.84f),
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${playerHand.size} left",
                                    color = DeckColors.EmeraldHighlight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val gap = 10.dp
                            val handCardW = ((maxWidth - gap * 3 - 8.dp) / 4f).coerceIn(48.dp, 64.dp)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.Bottom,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cardFlightAnchor("chatai_hand")
                                    .padding(top = 6.dp, bottom = 2.dp)
                            ) {
                                playerHand.forEachIndexed { idx, card ->
                                    DraggableHandCard(idx = idx, card = card, cardW = handCardW, selLiftDp = 6.dp)
                                }
                            }
                        }
                    }
                }
            }
        ) {
            val cp = comboProgress.value
            val showComboAnim = cp < 1f && comboFlashHits.isNotEmpty()
            val activePreviewCard = draggingCard ?: selectedCard

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                // Live compact scoreboard pill strip right above the 8×8 grid
                if (!isLandscape) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 4.dp)
                    ) {
                        for (s in 0 until effectivePlayers) {
                            val sc = scores.getOrElse(s) { 0 }
                            val isTurnSeat = activeSeat == s && matchComplete == null
                            val justScored = showComboAnim && comboFlashSeat == s
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (justScored) comboFlashAccent.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.44f),
                                border = BorderStroke(
                                    width = if (justScored || isTurnSeat) 1.1.dp else 0.7.dp,
                                    color = when {
                                        justScored -> comboFlashAccent
                                        isTurnSeat -> DeckColors.GoldAccent.copy(alpha = 0.85f)
                                        else -> Color.White.copy(alpha = 0.16f)
                                    }
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (s == 0) "YOU" else seatName(s),
                                        color = if (isTurnSeat) DeckColors.GoldAccent else Color(0xFFE7DEC9),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$sc",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    if (justScored && comboFlashPoints.isNotBlank()) {
                                        Text(
                                            text = comboFlashPoints,
                                            color = comboFlashAccent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Inlaid wood-and-brass 8×8 Chatai board with glowing combo capsules (BEHIND card faces)
                BoxWithConstraints(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val spacing = 2.5.dp
                    val pad = 6.dp
                    val maxW = ((maxWidth - spacing * 7 - pad * 2 - 8.dp) / 8f)
                    val maxH = ((maxHeight - spacing * 7 - pad * 2 - 8.dp) / 8f)
                    val tileW = maxW.coerceIn(22.dp, 48.dp)
                    val tileH = minOf(maxH, tileW * 1.24f).coerceIn(20.dp, 52.dp)
                    val rankSp = (tileH.value * 0.36f).coerceIn(9f, 14.5f).sp
                    val suitSp = (tileH.value * 0.32f).coerceIn(9f, 13.5f).sp

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF041C12).copy(alpha = 0.80f),
                        border = BorderStroke(1.3.dp, DeckColors.GoldAccent.copy(alpha = 0.56f)),
                        shadowElevation = 6.dp
                    ) {
                        Box(modifier = Modifier.padding(pad)) {
                            // 1) UNDERLAY: Glowing combo halo band connecting scoring cards without covering numbers!
                            if (showComboAnim) {
                                Canvas(modifier = Modifier.matchParentSize()) {
                                    val stepX = (tileW + spacing).toPx()
                                    val stepY = (tileH + spacing).toPx()
                                    val wPx = tileW.toPx()
                                    val hPx = tileH.toPx()
                                    val fade = when {
                                        cp < 0.12f -> cp / 0.12f
                                        cp > 0.72f -> ((1f - cp) / 0.28f).coerceIn(0f, 1f)
                                        else -> 1f
                                    }
                                    val glowExpand = 3.dp.toPx()
                                    comboFlashHits.forEach { hit ->
                                        if (hit.cells.size >= 2) {
                                            val first = hit.cells.first()
                                            val last = hit.cells.last()
                                            val r1 = first / NewGamesEngines.CHATAI_BOARD_SIZE
                                            val c1 = first % NewGamesEngines.CHATAI_BOARD_SIZE
                                            val r2 = last / NewGamesEngines.CHATAI_BOARD_SIZE
                                            val c2 = last % NewGamesEngines.CHATAI_BOARD_SIZE
                                            if (r1 == r2 || c1 == c2) {
                                                val left = min(c1, c2) * stepX - glowExpand
                                                val top = min(r1, r2) * stepY - glowExpand
                                                val right = max(c1, c2) * stepX + wPx + glowExpand
                                                val bottom = max(r1, r2) * stepY + hPx + glowExpand
                                                drawRoundRect(
                                                    color = comboFlashAccent.copy(alpha = fade * 0.34f),
                                                    topLeft = Offset(left, top),
                                                    size = Size(right - left, bottom - top),
                                                    cornerRadius = CornerRadius(9.dp.toPx())
                                                )
                                                drawRoundRect(
                                                    color = comboFlashAccent.copy(alpha = fade * 0.95f),
                                                    topLeft = Offset(left, top),
                                                    size = Size(right - left, bottom - top),
                                                    cornerRadius = CornerRadius(9.dp.toPx()),
                                                    style = Stroke(width = 2.6.dp.toPx())
                                                )
                                            } else {
                                                val sX = c1 * stepX + wPx * 0.5f
                                                val sY = r1 * stepY + hPx * 0.5f
                                                val eX = c2 * stepX + wPx * 0.5f
                                                val eY = r2 * stepY + hPx * 0.5f
                                                drawLine(
                                                    color = comboFlashAccent.copy(alpha = fade * 0.50f),
                                                    start = Offset(sX, sY),
                                                    end = Offset(eX, eY),
                                                    strokeWidth = (min(wPx, hPx) * 0.85f),
                                                    cap = StrokeCap.Round
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2) GRID: Cards & glowing adjacent valid slots
                            Column(
                                verticalArrangement = Arrangement.spacedBy(spacing),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                for (r in 0 until NewGamesEngines.CHATAI_BOARD_SIZE) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                                        for (c in 0 until NewGamesEngines.CHATAI_BOARD_SIZE) {
                                            val idx = r * NewGamesEngines.CHATAI_BOARD_SIZE + c
                                            val card = board[idx]
                                            val isCenter = idx in centerSet
                                            val isPlayerReady = activeSeat == 0 && matchComplete == null && activePreviewCard != null
                                            val isValid = idx in validCells && isPlayerReady
                                            val isHovered = dragHoverCell == idx && isValid
                                            val isLast = idx == lastPlacedCell
                                            val isComboCard = showComboAnim && idx in comboFlashCells
                                            val comboPopScale = if (isComboCard) {
                                                1f + 0.11f * sin((cp * 2f).coerceAtMost(1f) * PI).toFloat()
                                            } else 1f
                                            val hitBadgesForCell = if (showComboAnim) {
                                                comboFlashHits.filter { it.cells.getOrNull(it.cells.size / 2) == idx }
                                            } else emptyList()

                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(width = tileW, height = tileH)
                                                    .onGloballyPositioned { coords ->
                                                        if (coords.isAttached) {
                                                            cellBoundsMap[idx] = coords.boundsInWindow()
                                                        }
                                                    }
                                                    .cardFlightAnchor("chatai_cell_$idx")
                                                    .zIndex(
                                                        when {
                                                            hitBadgesForCell.isNotEmpty() -> 14f
                                                            isComboCard -> 8f
                                                            isHovered -> 7f
                                                            else -> 0f
                                                        }
                                                    )
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .graphicsLayer {
                                                            scaleX = if (isHovered) 1.07f else comboPopScale
                                                            scaleY = if (isHovered) 1.07f else comboPopScale
                                                        }
                                                        .clip(RoundedCornerShape(5.dp))
                                                        .background(
                                                            when {
                                                                card != null && isComboCard -> Color(0xFFFFFBEB)
                                                                card != null -> DeckColors.IvoryCard
                                                                isHovered -> Color(0xFF10B981).copy(alpha = 0.44f)
                                                                isValid -> Color(0xFF0E4732).copy(alpha = if (draggingCard != null) 0.56f else 0.42f)
                                                                else -> Color.Black.copy(alpha = 0.28f)
                                                            }
                                                        )
                                                        .border(
                                                            width = when {
                                                                isHovered -> 2.2.dp
                                                                isComboCard -> 2.2.dp
                                                                isLast -> 1.6.dp
                                                                isValid -> if (draggingCard != null) 1.3.dp else 1.0.dp
                                                                else -> 0.7.dp
                                                            },
                                                            color = when {
                                                                isHovered -> DeckColors.GoldAccent
                                                                isComboCard -> comboFlashAccent
                                                                isLast -> DeckColors.GoldAccent
                                                                card != null && isCenter -> DeckColors.GoldAccent.copy(alpha = 0.52f)
                                                                card != null -> Color(0xFFC8BCA4)
                                                                isValid -> DeckColors.GoldAccent.copy(alpha = if (draggingCard != null) (slotPulse * 1.1f).coerceAtMost(0.95f) else (slotPulse * 0.65f))
                                                                else -> Color.White.copy(alpha = 0.11f)
                                                            },
                                                            shape = RoundedCornerShape(5.dp)
                                                        )
                                                        .clickable(enabled = isValid) {
                                                            if (saveState.hapticsEnabled) {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                            placeMove(0, safeSelectedIdx, idx)
                                                        }
                                                ) {
                                                    if (card != null) {
                                                        val suitColor = if (card.suit.isRed) Color(0xFFB91C1C) else Color(0xFF0F172A)
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Text(
                                                                text = card.rank.label,
                                                                color = suitColor,
                                                                fontSize = rankSp,
                                                                fontWeight = FontWeight.Black,
                                                                lineHeight = rankSp
                                                            )
                                                            Text(
                                                                text = card.suit.symbol,
                                                                color = suitColor,
                                                                fontSize = suitSp,
                                                                lineHeight = suitSp
                                                            )
                                                        }
                                                    } else if (isHovered && draggingCard != null) {
                                                        val pCard = draggingCard!!
                                                        val pColor = if (pCard.suit.isRed) Color(0xFFFECACA) else Color(0xFFD1FAE5)
                                                        Column(
                                                            horizontalAlignment = Alignment.CenterHorizontally,
                                                            modifier = Modifier.alpha(0.88f)
                                                        ) {
                                                            Text(
                                                                text = pCard.rank.label,
                                                                color = pColor,
                                                                fontSize = rankSp,
                                                                fontWeight = FontWeight.Black,
                                                                lineHeight = rankSp
                                                            )
                                                            Text(
                                                                text = pCard.suit.symbol,
                                                                color = pColor,
                                                                fontSize = suitSp,
                                                                lineHeight = suitSp
                                                            )
                                                        }
                                                    } else if (isValid) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(4.dp)
                                                                .clip(RoundedCornerShape(2.dp))
                                                                .background(DeckColors.GoldAccent.copy(alpha = (slotPulse * 0.72f).coerceIn(0.2f, 0.75f)))
                                                        )
                                                    }
                                                }

                                                // Crisp per-hit floating score pill centered over EACH individual combo line
                                                if (hitBadgesForCell.isNotEmpty()) {
                                                    val badgeAlpha = when {
                                                        cp < 0.12f -> cp / 0.12f
                                                        cp > 0.72f -> ((1f - cp) / 0.28f).coerceIn(0f, 1f)
                                                        else -> 1f
                                                    }
                                                    val riseDp = -22f - 18f * cp
                                                    hitBadgesForCell.forEachIndexed { bi, hit ->
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = Color(0xFF0A281B),
                                                            border = BorderStroke(1.3.dp, comboFlashAccent),
                                                            shadowElevation = 6.dp,
                                                            modifier = Modifier
                                                                .offset(y = (riseDp - bi * 18f).dp)
                                                                .alpha(badgeAlpha)
                                                        ) {
                                                            Text(
                                                                text = "+${hit.points} ${hit.shortTag}",
                                                                color = comboFlashAccent,
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Black,
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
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
                    }

                    // 3) Clear non-blocking Combo Flash Banner floating cleanly INSIDE the board area (never over Exmen or header!)
                    if (showComboAnim && comboFlashTitle.isNotBlank()) {
                        val popAlpha = when {
                            cp < 0.10f -> cp / 0.10f
                            cp > 0.76f -> ((1f - cp) / 0.24f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        val popScale = when {
                            cp < 0.09f -> 0.80f + (cp / 0.09f) * 0.26f
                            cp < 0.18f -> 1.06f - ((cp - 0.09f) / 0.09f) * 0.06f
                            else -> 1f
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFF092418).copy(alpha = 0.96f),
                            border = BorderStroke(1.8.dp, comboFlashAccent),
                            shadowElevation = 14.dp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp, start = 12.dp, end = 12.dp)
                                .graphicsLayer {
                                    alpha = popAlpha
                                    scaleX = popScale
                                    scaleY = popScale
                                }
                                .zIndex(32f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                comboFlashAccent.copy(alpha = 0.22f),
                                                Color.Transparent,
                                                comboFlashAccent.copy(alpha = 0.18f)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.Start,
                                    modifier = Modifier.weight(1f, fill = false)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = if (comboFlashSeat == 0) Color(0xFF0D6E4A) else Color(0xFF5A2A1A)
                                        ) {
                                            Text(
                                                text = comboFlashActor,
                                                color = Color.White,
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Black,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                            )
                                        }
                                        Text(
                                            text = "★ $comboFlashTitle",
                                            color = comboFlashAccent,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.6.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = comboFlashBreakdown,
                                        color = Color(0xFFFFF8E6).copy(alpha = 0.94f),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Start
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = comboFlashAccent
                                ) {
                                    Text(
                                        text = comboFlashPoints,
                                        color = DeckColors.InkDark,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Lifted floating preview card while dragging onto the Chatai 8×8 grid
        val activeDrag = draggingCard
        if (activeDrag != null) {
            val previewW = if (isLandscape) 44.dp else 52.dp
            val previewH = previewW * 1.38f
            val halfWPx = with(density) { previewW.toPx() * 0.5f }
            val halfHPx = with(density) { previewH.toPx() * 0.5f }
            Box(
                modifier = Modifier
                    .zIndex(45f)
                    .offset {
                        IntOffset(
                            (dragWindowPos.x - rootWindowOffset.x - halfWPx).roundToInt(),
                            (dragWindowPos.y - rootWindowOffset.y - dragLiftPx - halfHPx).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = 1.08f
                        scaleY = 1.08f
                    }
                    .shadow(14.dp, RoundedCornerShape(9.dp))
                    .border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(9.dp))
            ) {
                OriginalPlayingCardView(
                    card = activeDrag,
                    isPlayable = true,
                    isCompactTrick = true,
                    cardWidth = previewW
                )
            }
        }
    }

    if (rulesOpen) {
        ParlorRulesDialog(
            title = gameMode.title,
            subtitleLine = "${gameMode.orientationTag(requestedPlayers)} · ${gameMode.subtitle}",
            guide = gameMode.ruleInfo(),
            onDismiss = { rulesOpen = false }
        )
    }

    matchComplete?.let { won ->
        val topScore = scores.maxOrNull() ?: 0
        val showdown = List(effectivePlayers) { seat ->
            val sc = scores.getOrElse(seat) { 0 }
            ShowdownSeatHand(
                name = seatName(seat),
                cards = bestPlayCards.getOrElse(seat) { emptyList() },
                scoreLabel = "$sc pts${bestPlayLabel.getOrElse(seat) { "—" }.takeIf { it != "—" }?.let { " · Best: $it" } ?: ""}",
                isWinner = sc == topScore
            )
        }
        val myPts = scores.firstOrNull() ?: 0
        val bestOpp = scores.drop(1).maxOrNull() ?: 0
        ParlorResultDialog(
            won = won,
            title = if (won) "Chatai 8×8 Victory!" else "Chatai Round Complete",
            detail = "Final score: $myPts pts · Best rival: $bestOpp pts${if (comboMultiplier) " · Combo ×N" else " · Sum Mode"}",
            showdownHands = showdown,
            onPlayAgain = { dealEpoch += 1 },
            onLobby = onExitLobby
        )
    }
}
