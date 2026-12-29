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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Chatai (Shared 8×8 Teen Patti Board):
 * - 1 shared 8×8 grid (64 cells) fitting all 52 cards with room to expand.
 * - Supports BOTH tap-to-select + tap-slot AND smooth drag-and-drop onto any adjacent open slot.
 * - Subtle valid-slot guide highlights + live hover target preview while dragging.
 * - Animated combo beam sweep across scoring lines + bold pop-up flash banner.
 * - Grounded parlor room backdrop + chaired/blended rival seating behind the top rail.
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

    // Per-cell score pop + multi-line combo flash animation state
    var scorePopCell by remember(effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }
    var scorePopLabel by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var scorePopEpoch by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    val popProgress = remember { Animatable(1f) }
    LaunchedEffect(scorePopEpoch) {
        if (scorePopEpoch == 0) return@LaunchedEffect
        popProgress.snapTo(0f)
        popProgress.animateTo(1f, animationSpec = tween(durationMillis = 1250))
    }

    var comboFlashCells by remember(effectivePlayers, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var comboFlashHits by remember(effectivePlayers, dealEpoch) { mutableStateOf<List<NewGamesEngines.ChataiComboHit>>(emptyList()) }
    var comboFlashTitle by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashSub by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashPoints by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashAccent by remember(effectivePlayers, dealEpoch) { mutableStateOf(DeckColors.GoldAccent) }
    var comboFlashEpoch by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    val comboProgress = remember { Animatable(1f) }
    LaunchedEffect(comboFlashEpoch) {
        if (comboFlashEpoch == 0) return@LaunchedEffect
        comboProgress.snapTo(0f)
        comboProgress.animateTo(1f, animationSpec = tween(durationMillis = 1750, easing = LinearEasing))
    }

    // Subtle pulse for open adjacent drop slots when it's the player's turn
    val slotPulseTransition = rememberInfiniteTransition(label = "chataiSlotPulse")
    val slotPulse by slotPulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chataiSlotAlpha"
    )

    // Drag-and-drop state (coexists cleanly with tap-select + tap-slot)
    var rootWindowOffset by remember { mutableStateOf(Offset.Zero) }
    val cellBoundsMap = remember(effectivePlayers, dealEpoch) { mutableStateMapOf<Int, Rect>() }
    val handCenterMap = remember(effectivePlayers, dealEpoch) { mutableStateMapOf<Int, Offset>() }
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

    fun triggerSeatReact(seat: Int, mood: ToonMood, text: String) {
        seatMoods = seatMoods.mapIndexed { i, prev -> if (i == seat) mood else prev }
        seatSpeech = seatSpeech.mapIndexed { i, prev -> if (i == seat) text else prev }
        reactEpoch += 1
    }

    LaunchedEffect(reactEpoch, matchComplete) {
        if (reactEpoch == 0 || matchComplete != null) return@LaunchedEffect
        delay(2100)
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
        // 1. Direct containment wins immediately
        cellBoundsMap.entries.firstOrNull { (cellIdx, rect) ->
            cellIdx in validSet && rect.contains(probe)
        }?.let { return it.key }
        // 2. Generous magnetic snap to nearest valid slot edge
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

        // Slide card from player hand / rival seat into the target 8×8 slot
        cardFlights.launch(
            fromKey = if (seat == 0) "chatai_hand" else "chatai_seat_$seat",
            toKey = "chatai_cell_$cellIdx",
            card = card,
            startFaceUp = seat == 0,
            endFaceUp = true,
            cardWidthDp = 38f
        )

        if (eval.totalPoints > 0) {
            val tagStr = eval.hits.joinToString("+") { it.shortTag }
            scorePopCell = cellIdx
            scorePopLabel = if (eval.multiplier > 1) "+${eval.totalPoints} ×${eval.multiplier}" else "+${eval.totalPoints} $tagStr"
            scorePopEpoch += 1

            // Full combo line sweep + pop-up flash banner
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
                bestHit != null -> "${bestHit.combo.uppercase()}!"
                else -> "COMBO!"
            }
            val actor = if (seat == 0) "You" else seatName(seat)
            val detail = eval.hits.joinToString(" · ") { "${it.axis} ${it.shortTag}" }
            comboFlashCells = eval.hits.flatMap { it.cells }.toSet()
            comboFlashHits = eval.hits
            comboFlashTitle = title
            comboFlashSub = "$actor · $detail"
            comboFlashPoints = if (eval.multiplier > 1) "+${eval.totalPoints} (×${eval.multiplier})" else "+${eval.totalPoints}"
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
                triggerSeatReact(
                    0,
                    ToonMood.HAPPY,
                    if (eval.hits.size > 1) "${eval.hits.size}× Combo! +${eval.totalPoints}" else "+${eval.totalPoints} pts!"
                )
                statusText = "You: $hitSummary"
            } else {
                triggerSeatReact(0, ToonMood.THINK, "Nice spot")
                statusText = "You placed ${card.rank.label}${card.suit.symbol}"
            }
        } else {
            if (eval.totalPoints > 0) {
                triggerSeatReact(seat, ToonMood.HAPPY, "+${eval.totalPoints} pts!")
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

    // Bot turn automation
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
        delay(680L)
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
                        handCenterMap[idx] = coords.boundsInWindow().center
                    }
                }
                .graphicsLayer {
                    alpha = if (isDraggingThis) 0.28f else 1f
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
                            dragWindowPos = localOrigin + startOffset
                            dragHoverCell = findTargetValidCell(localOrigin + startOffset, latestValidCells)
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
            clipTopSeatsToRail = !isLandscape,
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
                    horizontalArrangement = Arrangement.spacedBy(if (effectivePlayers >= 4) 6.dp else 14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    for (seat in 1 until effectivePlayers) {
                        val av = rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.BYTE }
                        val isSeatTurn = activeSeat == seat && matchComplete == null
                        val showChair = !isLandscape || effectivePlayers > 2
                        RivalSeatPod(
                            avatar = av,
                            displayName = seatName(seat),
                            statLabel = "${scores.getOrElse(seat) { 0 }} pts",
                            cardCount = hands.getOrElse(seat) { emptyList() }.size,
                            mood = seatMoods.getOrElse(seat) { ToonMood.IDLE },
                            isTurn = isSeatTurn,
                            speech = seatSpeech.getOrElse(seat) { null },
                            avatarSize = when {
                                isLandscape -> 58.dp
                                effectivePlayers >= 4 -> 58.dp
                                effectivePlayers == 3 -> 64.dp
                                else -> 72.dp
                            },
                            compactHorizontal = effectivePlayers >= 3,
                            allowTapEmote = true,
                            roomBlendEnabled = true,
                            anchorNameplateTight = true,
                            showChairBack = showChair,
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
                    // Portrait phone: sleek non-overlapping stacked player bar + spacious draggable 4-card hand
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
            // Inlaid wood-and-brass 8×8 Chatai board with glowing adjacent slots + animated combo beams
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                val spacing = 2.5.dp
                val pad = 6.dp
                val maxW = ((maxWidth - spacing * 7 - pad * 2 - 12.dp) / 8f)
                val maxH = ((maxHeight - spacing * 7 - pad * 2 - 12.dp) / 8f)
                val tileW = maxW.coerceIn(22.dp, 46.dp)
                val tileH = minOf(maxH, tileW * 1.22f).coerceIn(20.dp, 50.dp)
                val rankSp = (tileH.value * 0.35f).coerceIn(9f, 14f).sp
                val suitSp = (tileH.value * 0.31f).coerceIn(9f, 13f).sp
                val cp = comboProgress.value
                val showComboAnim = cp < 1f && comboFlashHits.isNotEmpty()
                val activePreviewCard = draggingCard ?: selectedCard

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF041C12).copy(alpha = 0.80f),
                    border = BorderStroke(1.3.dp, DeckColors.GoldAccent.copy(alpha = 0.52f)),
                    shadowElevation = 6.dp
                ) {
                    Box(modifier = Modifier.padding(pad)) {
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
                                            1f + 0.13f * sin((cp * 2f).coerceAtMost(1f) * PI).toFloat()
                                        } else 1f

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
                                                        scorePopCell == idx && popProgress.value < 1f -> 12f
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
                                                            isHovered -> Color(0xFF10B981).copy(alpha = 0.42f)
                                                            isValid -> Color(0xFF0E4732).copy(alpha = if (draggingCard != null) 0.56f else 0.42f)
                                                            else -> Color.Black.copy(alpha = 0.28f)
                                                        }
                                                    )
                                                    .border(
                                                        width = when {
                                                            isHovered -> 2.2.dp
                                                            isComboCard -> 2.1.dp
                                                            isLast -> 1.6.dp
                                                            isValid -> if (draggingCard != null) 1.3.dp else 1.0.dp
                                                            else -> 0.7.dp
                                                        },
                                                        color = when {
                                                            isHovered -> DeckColors.GoldAccent
                                                            isComboCard -> comboFlashAccent.copy(alpha = (1f - cp * 0.45f).coerceIn(0.25f, 1f))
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
                                                        modifier = Modifier.alpha(0.85f)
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

                                            // Floating score pop badge over the cell that just scored
                                            if (scorePopCell == idx && popProgress.value < 1f && scorePopLabel.isNotBlank()) {
                                                val p = popProgress.value
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFF0D4430),
                                                    border = BorderStroke(1.2.dp, DeckColors.GoldAccent),
                                                    modifier = Modifier
                                                        .offset(y = (-18f - 30f * p).dp)
                                                        .alpha((1f - p * p).coerceIn(0f, 1f))
                                                ) {
                                                    Text(
                                                        text = scorePopLabel,
                                                        color = DeckColors.GoldAccent,
                                                        fontSize = 9.5.sp,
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

                        // Glowing combo line sweep connecting the exact 3 cards in each scored combo
                        if (showComboAnim) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val stepX = (tileW + spacing).toPx()
                                val stepY = (tileH + spacing).toPx()
                                val halfW = tileW.toPx() * 0.5f
                                val halfH = tileH.toPx() * 0.5f
                                val fade = (1f - cp * cp).coerceIn(0f, 1f)
                                val sweep = (cp * 3.8f).coerceIn(0.15f, 1f)
                                comboFlashHits.forEach { hit ->
                                    if (hit.cells.size >= 2) {
                                        val first = hit.cells.first()
                                        val last = hit.cells.last()
                                        val sX = (first % NewGamesEngines.CHATAI_BOARD_SIZE) * stepX + halfW
                                        val sY = (first / NewGamesEngines.CHATAI_BOARD_SIZE) * stepY + halfH
                                        val eX = (last % NewGamesEngines.CHATAI_BOARD_SIZE) * stepX + halfW
                                        val eY = (last / NewGamesEngines.CHATAI_BOARD_SIZE) * stepY + halfH
                                        val curEnd = Offset(sX + (eX - sX) * sweep, sY + (eY - sY) * sweep)
                                        drawLine(
                                            color = comboFlashAccent.copy(alpha = fade * 0.42f),
                                            start = Offset(sX, sY),
                                            end = curEnd,
                                            strokeWidth = 10.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                        drawLine(
                                            color = Color.White.copy(alpha = fade * 0.85f),
                                            start = Offset(sX, sY),
                                            end = curEnd,
                                            strokeWidth = 3.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bold non-blocking Combo Flash Pop-up Banner floating over the top of the board
        if (comboProgress.value < 1f && comboFlashTitle.isNotBlank()) {
            val p = comboProgress.value
            val popAlpha = when {
                p < 0.12f -> p / 0.12f
                p > 0.72f -> ((1f - p) / 0.28f).coerceIn(0f, 1f)
                else -> 1f
            }
            val popScale = when {
                p < 0.10f -> 0.78f + (p / 0.10f) * 0.28f
                p < 0.20f -> 1.06f - ((p - 0.10f) / 0.10f) * 0.06f
                else -> 1f
            }
            val driftY = if (p > 0.72f) -((p - 0.72f) / 0.28f) * 20f else 0f
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = if (isLandscape) 48.dp else 118.dp, start = 20.dp, end = 20.dp)
                    .zIndex(32f)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0A281B).copy(alpha = 0.94f),
                    border = BorderStroke(1.8.dp, comboFlashAccent),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = popAlpha
                            scaleX = popScale
                            scaleY = popScale
                            translationY = driftY
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        comboFlashAccent.copy(alpha = 0.20f),
                                        Color.Transparent,
                                        comboFlashAccent.copy(alpha = 0.16f)
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "★ $comboFlashTitle",
                                color = comboFlashAccent,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                maxLines = 1
                            )
                            Text(
                                text = comboFlashSub,
                                color = Color(0xFFFFF8E6).copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = comboFlashAccent,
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

        // Lifted floating preview card while dragging onto the Chatai 8×8 grid
        val activeDrag = draggingCard
        if (activeDrag != null) {
            val previewW = if (isLandscape) 46.dp else 56.dp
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
                        scaleX = 1.12f
                        scaleY = 1.12f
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
