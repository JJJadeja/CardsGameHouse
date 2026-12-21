package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.engine.NewGamesEngines
import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.DeckFactory
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.model.orientationTag
import com.deckhouse.cardtable.model.ruleInfo
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay

/**
 * Chatai (Shared 7×7 Teen Patti Board):
 * - 1 shared 7×7 grid (49 cells) fitting 1 standard 52-card deck.
 * - Startup: 9 face-up cards in the center 3×3 block + 4 cards in hand per player (2–4P).
 * - Turn: Select 1 card from hand, tap any empty cell touching an existing card,
 *   score ALL 3-card Teen Patti lines (row, col, diagonals) passing through that card,
 *   and draw 1 card back up to 4.
 * - Multi-Combo: Sum mode or ×N multiplier toggle.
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
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp || widthSizeClass != WindowWidthSizeClass.Compact || effectivePlayers >= 3
    val haptics = LocalHapticFeedback.current

    var dealEpoch by remember(effectivePlayers) { mutableIntStateOf(0) }
    var comboMultiplier by remember { mutableStateOf(false) }

    val initDeck = remember(effectivePlayers, dealEpoch) { DeckFactory.standardShuffled() }
    val centerSet = remember { NewGamesEngines.chataiCenterCells().toSet() }

    var board by remember(effectivePlayers, dealEpoch) {
        val list = MutableList<PlayingCard?>(NewGamesEngines.CHATAI_CELL_COUNT) { null }
        val centers = NewGamesEngines.chataiCenterCells()
        centers.forEachIndexed { idx, cellIdx ->
            list[cellIdx] = initDeck.getOrNull(idx)
        }
        mutableStateOf(list.toList())
    }
    var hands by remember(effectivePlayers, dealEpoch) {
        var cursor = 9
        val deal = List(effectivePlayers) {
            val h = initDeck.subList(cursor, (cursor + NewGamesEngines.CHATAI_HAND_SIZE).coerceAtMost(initDeck.size)).toList()
            cursor += NewGamesEngines.CHATAI_HAND_SIZE
            h
        }
        mutableStateOf(deal)
    }
    var drawPile by remember(effectivePlayers, dealEpoch) {
        val start = (9 + effectivePlayers * NewGamesEngines.CHATAI_HAND_SIZE).coerceAtMost(initDeck.size)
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
    var highlightedComboCells by remember(effectivePlayers, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var banner by remember(effectivePlayers, dealEpoch) {
        mutableStateOf("Pick 1 card from your hand, then tap a glowing slot next to the center 3×3!")
    }
    var matchComplete by remember(effectivePlayers, dealEpoch) { mutableStateOf<Boolean?>(null) }
    var rulesOpen by remember { mutableStateOf(false) }

    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val playerAvatar = saveState.selectedCharacter
    val rivalAvatars = remember(playerAvatar) { prioritizedRivals(playerAvatar) }
    var playerMood by remember(dealEpoch) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(dealEpoch) { mutableStateOf<String?>(null) }
    var reactEpoch by remember { mutableIntStateOf(0) }

    fun seatName(seat: Int): String = if (seat == 0) {
        saveState.playerName.substringBefore(" ")
    } else {
        rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.FELIX }.displayName
    }

    fun triggerReact(mood: ToonMood, text: String) {
        playerMood = mood
        playerSpeech = text
        reactEpoch += 1
    }

    LaunchedEffect(reactEpoch, matchComplete) {
        if (reactEpoch == 0 || matchComplete != null) return@LaunchedEffect
        delay(2200)
        playerMood = if (activeSeat == 0) ToonMood.THINK else ToonMood.IDLE
        playerSpeech = null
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

        val comboCells = eval.hits.flatMap { it.cells }.toSet()
        board = nextBoard
        hands = nextHands
        drawPile = nextDraw
        scores = nextScores
        lastPlacedCell = cellIdx
        highlightedComboCells = comboCells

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
            if (eval.multiplier > 1) "$parts (×${eval.multiplier} = +${eval.totalPoints}!)" else "$parts (+${eval.totalPoints})"
        } else ""

        if (seat == 0) {
            selectedHandIdx = 0
            if (eval.totalPoints > 0) {
                triggerReact(
                    ToonMood.HAPPY,
                    if (eval.hits.size > 1) "${eval.hits.size}× Combo! +${eval.totalPoints}" else "+${eval.totalPoints} pts!"
                )
                banner = "You scored $hitSummary"
            } else {
                triggerReact(ToonMood.THINK, "Setting up a line...")
                banner = "Placed ${card.rank.label}${card.suit.symbol} · ${nextBoard.count { it != null }}/49 filled"
            }
        } else {
            banner = if (eval.totalPoints > 0) {
                "${seatName(seat)}: $hitSummary"
            } else {
                "${seatName(seat)} placed ${card.rank.label}${card.suit.symbol}"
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
            triggerReact(
                if (won) ToonMood.HAPPY else ToonMood.SHOCK,
                if (won) "Chatai Winner! $myPts pts!" else "Final score: $myPts pts"
            )
            banner = if (won) "Victory! $myPts vs $bestOpp pts!" else "Round finished: $myPts vs $bestOpp pts"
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
            IconButton(onClick = onExitLobby, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Chatai (7×7 Board) · ${effectivePlayers}P · $filledCount/49",
                    color = DeckColors.GoldAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SuitRichText(
                    text = banner,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 9.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (comboMultiplier) Color(0xFF14532D) else Color.Black.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, if (comboMultiplier) DeckColors.EmeraldHighlight else DeckColors.GoldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.clickable { comboMultiplier = !comboMultiplier }
                ) {
                    Text(
                        if (comboMultiplier) "Combo ×N" else "Sum",
                        color = if (comboMultiplier) DeckColors.EmeraldHighlight else DeckColors.GoldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                listOf(2, 3, 4).forEach { seats ->
                    val sel = seats == effectivePlayers
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (sel) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.clickable { onSelectPlayerCount(seats) }
                    ) {
                        Text(
                            "${seats}P",
                            color = if (sel) DeckColors.InkDark else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
                IconButton(onClick = { dealEpoch += 1 }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "New Deal", tint = DeckColors.GoldAccent, modifier = Modifier.size(16.dp))
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.clickable { rulesOpen = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(12.dp))
                        Text("Rules", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                    }
                }
            }
        },
        topSeatsContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                for (seat in 1 until effectivePlayers) {
                    val isSeatTurn = activeSeat == seat && matchComplete == null
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = Color.Black.copy(alpha = 0.36f),
                        border = BorderStroke(
                            1.dp,
                            if (isSeatTurn) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                seatName(seat),
                                color = if (isSeatTurn) DeckColors.GoldAccent else Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Text(
                                "${scores.getOrElse(seat) { 0 }}p",
                                color = DeckColors.EmeraldHighlight,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                "${hands.getOrElse(seat) { emptyList() }.size}🂠",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 8.5.sp
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFF062015).copy(alpha = 0.85f),
                    border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.45f))
                ) {
                    Text(
                        "Deck: ${drawPile.size}",
                        color = DeckColors.GoldAccent,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        },
        playerSeatContent = {
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = playerMood,
                isTurn = activeSeat == 0 && matchComplete == null,
                speech = playerSpeech,
                avatarSize = if (isLandscape) 60.dp else 68.dp,
                subTag = "${scores.firstOrNull() ?: 0}p",
                onTapCharacter = {
                    triggerReact(ToonMood.THINK, "Chain multi-combos!")
                }
            )
        },
        bottomDockContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (activeSeat == 0 && matchComplete == null && selectedCard != null) {
                        "Selected ${selectedCard.rank.label}${selectedCard.suit.symbol} · Tap a glowing slot on the 7×7 board"
                    } else if (matchComplete == null) {
                        "${seatName(activeSeat)} is placing a card..."
                    } else {
                        "Board complete · Your score: ${scores.firstOrNull() ?: 0} pts"
                    },
                    color = if (activeSeat == 0) DeckColors.GoldAccent else Color.White.copy(alpha = 0.8f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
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
                                    if (saveState.hapticsEnabled) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                        ) {
                            OriginalPlayingCardView(
                                card = card,
                                isPlayable = activeSeat == 0 && matchComplete == null,
                                isCompactTrick = true,
                                cardWidth = if (isLandscape) 40.dp else 49.dp
                            )
                        }
                    }
                }
            }
        }
    ) {
        // Shared 7×7 Chatai Board sized dynamically to fit cleanly inside the felt viewport
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            val spacing = 2.dp
            val maxW = ((maxWidth - spacing * 6 - 14.dp) / 7f)
            val maxH = ((maxHeight - spacing * 6 - 14.dp) / 7f)
            val tileW = maxW.coerceIn(24.dp, 46.dp)
            val tileH = minOf(maxH, tileW * 1.18f).coerceIn(22.dp, 50.dp)
            val rankSp = (tileH.value * 0.34f).coerceIn(9.5f, 14f).sp
            val suitSp = (tileH.value * 0.32f).coerceIn(9.5f, 13.5f).sp

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF062115).copy(alpha = 0.85f),
                border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.4f))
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
                                val preview = if (isValid && selectedCard != null) {
                                    NewGamesEngines.scoreChataiPlacement(board, idx, selectedCard, comboMultiplier)
                                } else null
                                val hintPts = preview?.totalPoints ?: 0
                                val isLast = idx == lastPlacedCell
                                val isCombo = idx in highlightedComboCells

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(width = tileW, height = tileH)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            when {
                                                card != null && isCombo -> Color(0xFFFFF3C4)
                                                card != null -> DeckColors.IvoryCard
                                                hintPts > 0 -> DeckColors.GoldAccent.copy(alpha = 0.30f)
                                                isValid -> Color(0xFF14532D).copy(alpha = 0.72f)
                                                else -> Color.Black.copy(alpha = 0.24f)
                                            }
                                        )
                                        .border(
                                            width = when {
                                                isCombo || isLast -> 1.8.dp
                                                hintPts > 0 -> 1.5.dp
                                                isValid -> 1.dp
                                                isCenter -> 0.8.dp
                                                else -> 0.6.dp
                                            },
                                            color = when {
                                                isCombo -> DeckColors.EmeraldHighlight
                                                isLast -> DeckColors.GoldAccent
                                                hintPts > 0 -> DeckColors.GoldAccent
                                                isValid -> Color(0xFF86EFAC).copy(alpha = 0.65f)
                                                isCenter -> DeckColors.GoldAccent.copy(alpha = 0.35f)
                                                else -> Color.White.copy(alpha = 0.12f)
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
                                    } else if (hintPts > 0) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "+$hintPts",
                                                color = DeckColors.GoldAccent,
                                                fontSize = (tileH.value * 0.27f).coerceIn(8f, 11f).sp,
                                                fontWeight = FontWeight.Black,
                                                lineHeight = 11.sp
                                            )
                                            if ((preview?.hits?.size ?: 0) > 1) {
                                                Text(
                                                    text = "${preview?.hits?.size}×",
                                                    color = DeckColors.EmeraldHighlight,
                                                    fontSize = 7.sp,
                                                    fontWeight = FontWeight.Black,
                                                    lineHeight = 7.sp
                                                )
                                            }
                                        }
                                    } else if (isValid) {
                                        Text(
                                            text = "·",
                                            color = Color(0xFF86EFAC).copy(alpha = 0.85f),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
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
            title = if (won) "Chatai 7×7 Victory!" else "Chatai Round Complete",
            detail = "Final score: $myPts pts · Best rival: $bestOpp pts${if (comboMultiplier) " · Combo ×N" else " · Sum Mode"}",
            showdownHands = showdown,
            onPlayAgain = { dealEpoch += 1 },
            onLobby = onExitLobby
        )
    }
}
