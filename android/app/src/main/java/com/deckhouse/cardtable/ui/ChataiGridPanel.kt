package com.deckhouse.cardtable.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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

/**
 * Chatai (Shared 8×8 Teen Patti Board):
 * - 1 shared 8×8 grid (64 cells) fitting all 52 cards with room to expand.
 * - Startup: dead-center 2×2 (4 cards) for 2–3P, dead-center 2×4 (8 cards) for 4P + 4 cards in hand per player.
 * - Clean no-hint board: players spot combos with their own eyes.
 * - All controls live inside the top-right Menu drawer to keep the table clean.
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
    var scorePopCell by remember(effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }
    var scorePopLabel by remember(effectivePlayers, dealEpoch) { mutableStateOf("") }
    var scorePopEpoch by remember(effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    val popProgress = remember { Animatable(1f) }
    LaunchedEffect(scorePopEpoch) {
        if (scorePopEpoch == 0) return@LaunchedEffect
        popProgress.snapTo(0f)
        popProgress.animateTo(1f, animationSpec = tween(durationMillis = 1200))
    }
    var statusText by remember(effectivePlayers, dealEpoch) {
        mutableStateOf("Pick a card and place it next to the board")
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

        if (eval.totalPoints > 0) CardSoundEngine.playTrumpChime(saveState.soundEnabled)
        else CardSoundEngine.playCardSnap(saveState.soundEnabled)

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

    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape,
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
                        val isSel = activeSeat == 0 && idx == safeSelectedIdx && matchComplete == null
                        Box(
                            modifier = Modifier
                                .offset(y = if (isSel) (-6).dp else 0.dp)
                                .border(
                                    width = if (isSel) 2.dp else 0.dp,
                                    color = if (isSel) DeckColors.GoldAccent else Color.Transparent,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable(enabled = activeSeat == 0 && matchComplete == null) {
                                    selectedHandIdx = idx
                                    if (saveState.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                        ) {
                            OriginalPlayingCardView(
                                card = card,
                                isPlayable = activeSeat == 0 && matchComplete == null,
                                isCompactTrick = true,
                                cardWidth = 42.dp
                            )
                        }
                    }
                }
            } else {
                // Portrait phone: sleek non-overlapping stacked player bar + spacious 4-card hand
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(
                            1.dp,
                            if (activeSeat == 0 && matchComplete == null) DeckColors.GoldAccent.copy(alpha = 0.75f)
                            else Color.White.copy(alpha = 0.14f)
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
                                    text = seatSpeech.firstOrNull() ?: if (activeSeat == 0 && matchComplete == null && selectedCard != null) {
                                        "Selected ${selectedCard.rank.label}${selectedCard.suit.symbol} · tap an open slot"
                                    } else if (matchComplete == null) {
                                        "${seatName(activeSeat)}'s turn..."
                                    } else {
                                        "Round complete"
                                    },
                                    color = Color.White.copy(alpha = 0.78f),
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
                                val isSel = activeSeat == 0 && idx == safeSelectedIdx && matchComplete == null
                                Box(
                                    modifier = Modifier
                                        .offset(y = if (isSel) (-6).dp else 0.dp)
                                        .border(
                                            width = if (isSel) 2.2.dp else 0.dp,
                                            color = if (isSel) DeckColors.GoldAccent else Color.Transparent,
                                            shape = RoundedCornerShape(9.dp)
                                        )
                                        .clickable(enabled = activeSeat == 0 && matchComplete == null) {
                                            selectedHandIdx = idx
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            if (saveState.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                ) {
                                    OriginalPlayingCardView(
                                        card = card,
                                        isPlayable = activeSeat == 0 && matchComplete == null,
                                        isCompactTrick = true,
                                        cardWidth = handCardW
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        // Clean, hint-free shared 8×8 Chatai board
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            val spacing = 2.dp
            val maxW = ((maxWidth - spacing * 7 - 12.dp) / 8f)
            val maxH = ((maxHeight - spacing * 7 - 12.dp) / 8f)
            val tileW = maxW.coerceIn(22.dp, 46.dp)
            val tileH = minOf(maxH, tileW * 1.22f).coerceIn(20.dp, 50.dp)
            val rankSp = (tileH.value * 0.35f).coerceIn(9f, 14f).sp
            val suitSp = (tileH.value * 0.31f).coerceIn(9f, 13f).sp

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF062115).copy(alpha = 0.72f),
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.30f))
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(spacing),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(4.dp)
                ) {
                    for (r in 0 until NewGamesEngines.CHATAI_BOARD_SIZE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                            for (c in 0 until NewGamesEngines.CHATAI_BOARD_SIZE) {
                                val idx = r * NewGamesEngines.CHATAI_BOARD_SIZE + c
                                val card = board[idx]
                                val isCenter = idx in centerSet
                                val isValid = idx in validCells && selectedCard != null && activeSeat == 0 && matchComplete == null
                                val isLast = idx == lastPlacedCell

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = tileW, height = tileH)
                                        .cardFlightAnchor("chatai_cell_$idx")
                                        .zIndex(if (scorePopCell == idx && popProgress.value < 1f) 10f else 0f)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(
                                                when {
                                                    card != null -> DeckColors.IvoryCard
                                                    else -> Color.Black.copy(alpha = 0.22f)
                                                }
                                            )
                                            .border(
                                                width = if (isLast) 1.6.dp else 0.7.dp,
                                                color = when {
                                                    isLast -> DeckColors.GoldAccent
                                                    card != null && isCenter -> DeckColors.GoldAccent.copy(alpha = 0.45f)
                                                    card != null -> Color(0xFFC8BCA4)
                                                    isValid -> Color.White.copy(alpha = 0.22f)
                                                    else -> Color.White.copy(alpha = 0.10f)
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
                                        }
                                    }

                                    // Floating score pop badge over the cell that just scored
                                    if (scorePopCell == idx && popProgress.value < 1f && scorePopLabel.isNotBlank()) {
                                        val p = popProgress.value
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF0D4430),
                                            border = BorderStroke(1.dp, DeckColors.GoldAccent),
                                            modifier = Modifier
                                                .offset(y = (-18f - 28f * p).dp)
                                                .alpha((1f - p * p).coerceIn(0f, 1f))
                                        ) {
                                            Text(
                                                text = scorePopLabel,
                                                color = DeckColors.GoldAccent,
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
