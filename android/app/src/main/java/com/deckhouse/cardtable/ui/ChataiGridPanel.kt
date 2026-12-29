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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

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

    // Sequential Board Spotlight state (Option 2: lights up each REAL combo line one-by-one, zero duplicate cards!)
    var comboFlashHits by remember(effectivePlayers, dealEpoch) { mutableStateOf<List<NewGamesEngines.ChataiComboHit>>(emptyList()) }
    var comboFlashSeat by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(-1) }
    var comboFlashActor by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var comboFlashMultiplier by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(1) }
    var comboFlashBonusPts by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var comboFlashOldScore by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var comboFlashNewScore by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var comboFlashTotalDelta by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var comboFlashDurationMs by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(1150) }
    var comboFlashEpoch by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var lastMoveScoredCombo by remember(effectivePlayers, dealEpoch) { mutableStateOf(false) }
    val comboProgress = remember { Animatable(1f) }
    LaunchedEffect(comboFlashEpoch) {
        if (comboFlashEpoch == 0) return@LaunchedEffect
        comboProgress.snapTo(0f)
        comboProgress.animateTo(1f, animationSpec = tween(durationMillis = comboFlashDurationMs, easing = LinearEasing))
    }

    val totalComboBeats = comboFlashHits.size + (if (comboFlashBonusPts > 0) 1 else 0)
    val cpGlobal = comboProgress.value
    val isComboPlaying = cpGlobal < 1f && totalComboBeats > 0
    val rawBeatFloat = if (isComboPlaying) cpGlobal * totalComboBeats else 0f
    val activeBeatIdx = if (isComboPlaying) rawBeatFloat.toInt().coerceIn(0, totalComboBeats - 1) else -1
    val activeBeatHp = if (isComboPlaying) (rawBeatFloat - activeBeatIdx).coerceIn(0f, 1f) else 1f
    val isFinaleBeat = isComboPlaying && comboFlashBonusPts > 0 && activeBeatIdx == comboFlashHits.size
    val activeHit = if (isComboPlaying && !isFinaleBeat) comboFlashHits.getOrNull(activeBeatIdx) else null
    val activeBeatHits = when {
        !isComboPlaying -> emptyList()
        isFinaleBeat -> comboFlashHits
        activeHit != null -> listOf(activeHit)
        else -> emptyList()
    }
    val activeBeatCells = remember(activeBeatHits) { activeBeatHits.flatMap { it.cells }.toSet() }
    val activeBeatAccent = when {
        isFinaleBeat -> Color(0xFFFFB703)
        (activeHit?.points ?: 0) >= 100 -> Color(0xFFFFB703) // Trio — Royal Gold
        (activeHit?.points ?: 0) >= 60 -> Color(0xFF34D399)  // Pure Sequence — Emerald-Gold
        (activeHit?.points ?: 0) >= 40 -> Color(0xFFFBBF24)  // Sequence — Amber
        (activeHit?.points ?: 0) >= 20 -> Color(0xFF38BDF8)  // Color — Sky-Gold
        else -> Color(0xFFFDE68A)                            // Double — Warm Ivory-Gold
    }
    val activeBeatPts = if (isFinaleBeat) comboFlashBonusPts else (activeHit?.points ?: 0)
    val activeBeatRibbon = when {
        isFinaleBeat -> "COMBO"
        activeHit?.shortTag == "TRIO" -> "TRIO"
        activeHit?.shortTag == "PURE" -> "PURE SEQ"
        activeHit?.shortTag == "SEQ" -> "SEQUENCE"
        activeHit?.shortTag == "CLR" -> "COLOR"
        activeHit?.shortTag == "DBL" -> "DOUBLE"
        else -> "COMBO"
    }
    // Incremental score roll-up synchronized to each hit's comet impact (activeBeatHp >= 0.73)
    val scorerDisplayScore = if (isComboPlaying && comboFlashTotalDelta > 0) {
        val completedHitsPts = (0 until activeBeatIdx.coerceAtMost(comboFlashHits.size)).sumOf { comboFlashHits[it].points }
        val baseBefore = comboFlashOldScore + completedHitsPts
        val rollT = ((activeBeatHp - 0.73f) / 0.22f).coerceIn(0f, 1f)
        (baseBefore + activeBeatPts * rollT).roundToInt()
    } else {
        comboFlashNewScore
    }
    val beatJustImpacted = isComboPlaying && activeBeatHp >= 0.73f

    // Precompute active line grid coords & centroid for zero-jank felt ripple wave
    val activeBeatCoords = remember(activeBeatCells) {
        activeBeatCells.map { (it / NewGamesEngines.CHATAI_BOARD_SIZE) to (it % NewGamesEngines.CHATAI_BOARD_SIZE) }
    }
    val activeBeatCenterGrid = remember(activeBeatCoords) {
        if (activeBeatCoords.isEmpty()) 3.5f to 3.5f
        else {
            val avgR = activeBeatCoords.sumOf { it.first }.toFloat() / activeBeatCoords.size
            val avgC = activeBeatCoords.sumOf { it.second }.toFloat() / activeBeatCoords.size
            avgR to avgC
        }
    }

    // Smooth non-combo spotlight dim across the entire sequence (no strobing between beats)
    val spotlightDim = if (isComboPlaying) {
        when {
            cpGlobal < 0.06f -> (cpGlobal / 0.06f).coerceIn(0f, 1f)
            cpGlobal > 0.90f -> ((1f - cpGlobal) / 0.10f).coerceIn(0f, 1f)
            else -> 1f
        }
    } else 0f

    // Tiered impact strength: Double (clean, no shake) → Color/Seq (crisp bump) → Pure/Trio/Finale (table kick)
    val shakeAmpDp = when {
        !isComboPlaying -> 0f
        isFinaleBeat -> 8.5f
        activeBeatPts >= 100 -> 7.5f
        activeBeatPts >= 60 -> 5.0f
        activeBeatPts >= 20 -> 2.8f
        else -> 0f
    }
    val rippleAmpDp = when {
        !isComboPlaying -> 0f
        isFinaleBeat -> 4.8f
        activeBeatPts >= 100 -> 4.2f
        activeBeatPts >= 60 -> 3.2f
        activeBeatPts >= 20 -> 2.0f
        else -> 0f
    }
    val isHeavyBeat = isFinaleBeat || activeBeatPts >= 60

    // Stage 1 / 2 / 3 beat-synced audio & haptics (strictly once per beat phase)
    val hitCueKey = if (isComboPlaying && activeBeatPts > 0) activeBeatIdx else -1
    val whooshCueKey = if (isComboPlaying && activeBeatPts > 0 && activeBeatHp >= 0.39f) activeBeatIdx else -1
    val impactCueKey = if (isComboPlaying && activeBeatPts > 0 && activeBeatHp >= 0.72f) activeBeatIdx else -1

    LaunchedEffect(comboFlashEpoch, hitCueKey) {
        if (comboFlashEpoch == 0 || hitCueKey < 0) return@LaunchedEffect
        CardSoundEngine.playComboBeatHit(saveState.soundEnabled, activeBeatPts, hitCueKey, isFinaleBeat)
        if (saveState.hapticsEnabled) {
            haptics.performHapticFeedback(
                if (isHeavyBeat) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
    }
    LaunchedEffect(comboFlashEpoch, whooshCueKey) {
        if (comboFlashEpoch == 0 || whooshCueKey < 0) return@LaunchedEffect
        CardSoundEngine.playComboWhoosh(saveState.soundEnabled, whooshCueKey)
    }
    LaunchedEffect(comboFlashEpoch, impactCueKey) {
        if (comboFlashEpoch == 0 || impactCueKey < 0) return@LaunchedEffect
        CardSoundEngine.playComboImpact(saveState.soundEnabled, isHeavyBeat, impactCueKey)
        if (saveState.hapticsEnabled && isHeavyBeat) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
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

    // Drag-and-drop & combo burst target tracking
    var rootWindowOffset by remember { mutableStateOf(Offset.Zero) }
    var boardCenterWindow by remember { mutableStateOf(Offset.Zero) }
    val cellBoundsMap = remember(effectivePlayers, dealEpoch) { mutableStateMapOf<Int, Rect>() }
    val scorePillCenterMap = remember(effectivePlayers, dealEpoch) { mutableStateMapOf<Int, Offset>() }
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
        val oldTotal = scores.getOrElse(seat) { 0 }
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

        lastMoveScoredCombo = eval.totalPoints > 0
        if (eval.totalPoints > 0) {
            // Sort lowest → highest so multi-combos build excitement up to the biggest hit!
            val orderedHits = eval.hits.sortedBy { it.points }
            val baseSum = orderedHits.sumOf { it.points }
            val bonusPts = (eval.totalPoints - baseSum).coerceAtLeast(0)
            val beats = orderedHits.size + (if (bonusPts > 0) 1 else 0)
            comboFlashHits = orderedHits
            comboFlashSeat = seat
            comboFlashActor = if (seat == 0) "YOU" else seatName(seat).uppercase()
            comboFlashMultiplier = eval.multiplier
            comboFlashBonusPts = bonusPts
            comboFlashOldScore = oldTotal
            comboFlashNewScore = newTotal
            comboFlashTotalDelta = eval.totalPoints
            comboFlashDurationMs = (beats * 1160).coerceIn(1160, 4800)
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

        // Crisp card placement snap (beat-synced combo audio plays via LaunchedEffect on hit/whoosh/impact)
        CardSoundEngine.playCardSnap(saveState.soundEnabled)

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
        if (lastMoveScoredCombo) {
            // Wait until the Animatable resets to 0f and plays through every sequential combo beat
            delay(120L)
            while (comboProgress.value < 0.97f && matchComplete == null) {
                delay(70L)
            }
            delay(220L)
        } else {
            delay(680L)
        }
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
                        val shownRivalScore = if (isComboPlaying && comboFlashSeat == seat && comboFlashTotalDelta > 0) {
                            scorerDisplayScore
                        } else {
                            scores.getOrElse(seat) { 0 }
                        }
                        RivalSeatPod(
                            avatar = av,
                            displayName = seatName(seat),
                            statLabel = "$shownRivalScore pts",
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
                            modifier = Modifier
                                .cardFlightAnchor("chatai_seat_$seat")
                                .onGloballyPositioned { coords ->
                                    if (isLandscape && coords.isAttached) {
                                        scorePillCenterMap[seat] = coords.boundsInWindow().center
                                    }
                                }
                        )
                    }
                }
            },
            playerSeatContent = if (isLandscape) {
                {
                        val myLandscapeScore = if (isComboPlaying && comboFlashSeat == 0 && comboFlashTotalDelta > 0) {
                            scorerDisplayScore
                        } else {
                            scores.firstOrNull() ?: 0
                        }
                        PlayerTableSeat(
                            avatar = playerAvatar,
                            playerName = saveState.playerName,
                            mood = seatMoods.firstOrNull() ?: ToonMood.IDLE,
                            isTurn = activeSeat == 0 && matchComplete == null,
                            speech = seatSpeech.firstOrNull(),
                            avatarSize = 62.dp,
                            subTag = "${myLandscapeScore}p",
                        onTapCharacter = {
                            triggerSeatReact(0, ToonMood.THINK, "Read the grid!")
                        },
                        modifier = Modifier.onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                scorePillCenterMap[0] = coords.boundsInWindow().center
                            }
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
                                    val myDisplayScore = if (isComboPlaying && comboFlashSeat == 0 && comboFlashTotalDelta > 0) {
                                        scorerDisplayScore
                                    } else {
                                        scores.firstOrNull() ?: 0
                                    }
                                    Text(
                                        text = "${seatName(0)} · $myDisplayScore pts",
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
                            val isScorer = isComboPlaying && comboFlashSeat == s
                            val justImpacted = isScorer && beatJustImpacted
                            val pillPulse = if (justImpacted) {
                                1f + 0.22f * sin(((activeBeatHp - 0.73f) / 0.27f).coerceIn(0f, 1f) * PI).toFloat()
                            } else 1f
                            val shownScore = if (isScorer && comboFlashTotalDelta > 0) scorerDisplayScore else sc
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (justImpacted) activeBeatAccent.copy(alpha = 0.36f)
                                else if (isScorer) activeBeatAccent.copy(alpha = 0.16f)
                                else Color.Black.copy(alpha = 0.44f),
                                border = BorderStroke(
                                    width = if (justImpacted || isTurnSeat) 1.3.dp else 0.7.dp,
                                    color = when {
                                        justImpacted -> DeckColors.GoldAccent
                                        isScorer -> activeBeatAccent
                                        isTurnSeat -> DeckColors.GoldAccent.copy(alpha = 0.85f)
                                        else -> Color.White.copy(alpha = 0.16f)
                                    }
                                ),
                                modifier = Modifier
                                    .onGloballyPositioned { coords ->
                                        if (coords.isAttached) {
                                            scorePillCenterMap[s] = coords.boundsInWindow().center
                                        }
                                    }
                                    .graphicsLayer {
                                        scaleX = pillPulse
                                        scaleY = pillPulse
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = if (s == 0) "YOU" else seatName(s),
                                        color = if (isTurnSeat || justImpacted) DeckColors.GoldAccent else Color(0xFFE7DEC9),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "$shownScore",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    if (justImpacted && activeBeatPts > 0) {
                                        Text(
                                            text = if (isFinaleBeat) "+$activeBeatPts ×$comboFlashMultiplier" else "+$activeBeatPts",
                                            color = DeckColors.GoldAccent,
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

                    // Tiered damped table kick on hit start + subtle micro-jolt when Trio/Finale comet lands
                    val boardShakeEnv = if (shakeAmpDp > 0f && activeBeatHp < 0.44f) {
                        val t = activeBeatHp / 0.44f
                        exp(-t * 4.8f) * shakeAmpDp
                    } else 0f
                    val impactJoltEnv = if (isHeavyBeat && activeBeatHp in 0.72f..0.90f) {
                        val t = (activeBeatHp - 0.72f) / 0.18f
                        exp(-t * 5.2f) * 2.2f
                    } else 0f
                    val boardShakeX = with(density) {
                        (boardShakeEnv * sin(activeBeatHp * 48f) + impactJoltEnv * sin((activeBeatHp - 0.72f) * 52f)).dp.toPx()
                    }
                    val boardShakeY = with(density) {
                        (boardShakeEnv * 0.62f * cos(activeBeatHp * 40f) + impactJoltEnv * 0.7f * cos((activeBeatHp - 0.72f) * 44f)).dp.toPx()
                    }
                    val boardShakeRot = if (isHeavyBeat && boardShakeEnv > 0f) {
                        (boardShakeEnv / 8.5f) * 0.85f * sin(activeBeatHp * 36f)
                    } else 0f

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF041C12).copy(alpha = 0.80f),
                        border = BorderStroke(1.3.dp, DeckColors.GoldAccent.copy(alpha = 0.56f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    boardCenterWindow = coords.boundsInWindow().center
                                }
                            }
                            .graphicsLayer {
                                translationX = boardShakeX
                                translationY = boardShakeY
                                rotationZ = boardShakeRot
                            }
                    ) {
                        Box(modifier = Modifier.padding(pad)) {
                            // 1) UNDERLAY: Glowing combo halo capsule ONLY on the active hit's 3 real cards!
                            if (activeBeatHits.isNotEmpty()) {
                                Canvas(modifier = Modifier.matchParentSize()) {
                                    val stepX = (tileW + spacing).toPx()
                                    val stepY = (tileH + spacing).toPx()
                                    val wPx = tileW.toPx()
                                    val hPx = tileH.toPx()
                                    val fade = when {
                                        activeBeatHp < 0.12f -> activeBeatHp / 0.12f
                                        activeBeatHp > 0.72f -> ((1f - activeBeatHp) / 0.28f).coerceIn(0f, 1f)
                                        else -> 1f
                                    }
                                    val glowExpand = 3.dp.toPx()
                                    activeBeatHits.forEach { hit ->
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
                                                    color = activeBeatAccent.copy(alpha = fade * 0.40f),
                                                    topLeft = Offset(left, top),
                                                    size = Size(right - left, bottom - top),
                                                    cornerRadius = CornerRadius(9.dp.toPx())
                                                )
                                                drawRoundRect(
                                                    color = activeBeatAccent.copy(alpha = fade * 0.96f),
                                                    topLeft = Offset(left, top),
                                                    size = Size(right - left, bottom - top),
                                                    cornerRadius = CornerRadius(9.dp.toPx()),
                                                    style = Stroke(width = 2.8.dp.toPx())
                                                )
                                            } else {
                                                val sX = c1 * stepX + wPx * 0.5f
                                                val sY = r1 * stepY + hPx * 0.5f
                                                val eX = c2 * stepX + wPx * 0.5f
                                                val eY = r2 * stepY + hPx * 0.5f
                                                drawLine(
                                                    color = activeBeatAccent.copy(alpha = fade * 0.58f),
                                                    start = Offset(sX, sY),
                                                    end = Offset(eX, eY),
                                                    strokeWidth = (min(wPx, hPx) * 0.90f),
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
                                            val isComboCard = isComboPlaying && idx in activeBeatCells
                                            val comboPopScale = if (isComboCard) {
                                                1f + 0.13f * sin((activeBeatHp * 2.2f).coerceAtMost(1f) * PI).toFloat()
                                            } else 1f

                                            // Felt wave ripple pushing neighboring resting cards outward from the winning line
                                            var rippleDxPx = 0f
                                            var rippleDyPx = 0f
                                            var rippleScale = 1f
                                            if (card != null && !isComboCard && rippleAmpDp > 0f && activeBeatCoords.isNotEmpty()) {
                                                var minDist = 99f
                                                for ((cr, cc) in activeBeatCoords) {
                                                    val dr = (r - cr).toFloat()
                                                    val dc = (c - cc).toFloat()
                                                    val d = sqrt(dr * dr + dc * dc)
                                                    if (d < minDist) minDist = d
                                                }
                                                val waveFront = activeBeatHp * 6.5f
                                                val waveDelta = waveFront - minDist
                                                if (waveDelta in 0f..1.75f && minDist > 0.05f) {
                                                    val waveShape = sin((waveDelta / 1.75f) * PI).toFloat()
                                                    val atten = exp(-minDist * 0.42f)
                                                    val pushPx = with(density) { (rippleAmpDp * waveShape * atten).dp.toPx() }
                                                    val vr = r - activeBeatCenterGrid.first
                                                    val vc = c - activeBeatCenterGrid.second
                                                    val vLen = sqrt(vr * vr + vc * vc).coerceAtLeast(0.5f)
                                                    rippleDxPx = (vc / vLen) * pushPx
                                                    rippleDyPx = (vr / vLen) * pushPx
                                                    rippleScale = 1f + 0.036f * waveShape * atten
                                                }
                                            }
                                            // Spotlight dim on non-combo tiles so the glowing winning line commands focus
                                            val tileAlpha = if (isComboPlaying && !isComboCard && !isHovered) {
                                                1f - 0.34f * spotlightDim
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
                                                            isComboCard -> 9f
                                                            isHovered -> 7f
                                                            rippleScale > 1.005f -> 2f
                                                            else -> 0f
                                                        }
                                                    )
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .graphicsLayer {
                                                            alpha = tileAlpha
                                                            translationX = rippleDxPx
                                                            translationY = rippleDyPx
                                                            scaleX = if (isHovered) 1.07f else if (isComboCard) comboPopScale else rippleScale
                                                            scaleY = if (isHovered) 1.07f else if (isComboCard) comboPopScale else rippleScale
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
                                                                isComboCard -> 2.4.dp
                                                                isLast -> 1.6.dp
                                                                isValid -> if (draggingCard != null) 1.3.dp else 1.0.dp
                                                                else -> 0.7.dp
                                                            },
                                                            color = when {
                                                                isHovered -> DeckColors.GoldAccent
                                                                isComboCard -> activeBeatAccent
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

        // Sequential Board Spotlight Overlay (zero duplicate cards — aims directly at each REAL scoring line!)
        if (isComboPlaying && activeBeatPts > 0) {
            val activeCenters = activeBeatCells.mapNotNull { cellBoundsMap[it]?.center }
            val lineCenterWin = if (activeCenters.isNotEmpty()) {
                Offset(
                    x = activeCenters.sumOf { it.x.toDouble() }.toFloat() / activeCenters.size,
                    y = activeCenters.sumOf { it.y.toDouble() }.toFloat() / activeCenters.size
                )
            } else if (boardCenterWindow != Offset.Zero) {
                boardCenterWindow
            } else {
                Offset(with(density) { (cfg.screenWidthDp * 0.5f).dp.toPx() }, with(density) { (cfg.screenHeightDp * 0.48f).dp.toPx() })
            }
            val lineCenterLocal = lineCenterWin - rootWindowOffset
            val targetWin = scorePillCenterMap[comboFlashSeat]
            val targetLocal = if (targetWin != null) {
                targetWin - rootWindowOffset
            } else {
                Offset(lineCenterLocal.x, with(density) { 120.dp.toPx() })
            }
            val stepLabel = if (comboFlashHits.size >= 2 && !isFinaleBeat) {
                "${activeBeatIdx + 1}/${comboFlashHits.size}"
            } else null
            ComboBurstOverlay(
                progress = activeBeatHp,
                ribbonTitle = activeBeatRibbon,
                starBadgeText = if (isFinaleBeat) "×$comboFlashMultiplier" else null,
                actorLabel = comboFlashActor,
                pointsEarned = activeBeatPts,
                accentColor = activeBeatAccent,
                isPlayerScore = comboFlashSeat == 0,
                centerOffset = lineCenterLocal,
                targetOffset = targetLocal,
                safeTopY = with(density) { (if (isLandscape) 64.dp else 188.dp).toPx() },
                isMultiplierFinale = isFinaleBeat,
                stepBadge = stepLabel,
                modifier = Modifier.zIndex(38f)
            )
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
