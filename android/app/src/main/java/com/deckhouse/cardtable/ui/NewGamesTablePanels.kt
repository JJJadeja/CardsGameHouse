package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.data.CardSoundEngine
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.engine.*
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay

fun GameMode.isNewStandaloneMode(): Boolean = when (this) {
    GameMode.KAALI_TEERI,
    GameMode.SEEP,
    GameMode.SEVEN_UP_DOWN,
    GameMode.PALACE,
    GameMode.BIG_TWO,
    GameMode.YANIV,
    GameMode.CRIBBAGE,
    GameMode.CONTRACT_RUMMY,
    GameMode.CANASTA,
    GameMode.BID_WHIST,
    GameMode.MINI_BRIDGE,
    GameMode.THREE_CARD_POKER,
    GameMode.OMAHA,
    GameMode.THOSO -> true
    else -> false
}

@Composable
fun NewGamesTablePanel(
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
    val effectivePlayers = gameMode.effectivePlayers(requestedPlayers)
    val landscapeOnly = gameMode.isLandscapeOnly(requestedPlayers)
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        widthSizeClass != WindowWidthSizeClass.Compact ||
        landscapeOnly
    val haptics = LocalHapticFeedback.current
    val botEngine = remember { AdaptiveBotEngine() }

    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    var rulesOpen by remember { mutableStateOf(false) }
    var heldRule by remember { mutableStateOf<String?>(null) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf("Ready to deal") }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingSummary by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<PendingNgSummary?>(null) }
    var summaryShowdown by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<ShowdownSeatHand>>(emptyList()) }
    var summaryBoard by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    val isTeamMode = gameMode in setOf(GameMode.BID_WHIST, GameMode.MINI_BRIDGE, GameMode.CANASTA) ||
        (gameMode == GameMode.SEEP && effectivePlayers == 4)
    var arrangeStyleIdx by remember(gameMode) { mutableIntStateOf(0) }
    val availableStyles = remember(gameMode) { gameMode.availableArrangeStyles() }
    val playerAvatar = saveState.selectedCharacter
    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var rivalActionTag by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Int, String>?>(null) }
    val rivalAvatars = remember(playerAvatar, gameMode) { prioritizedRivals(playerAvatar, gameMode) }
    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val juice = rememberTableJuiceController()
    val flightCardW = if (isLandscape) 38f else 52f
    LaunchedEffect(gameMode, effectivePlayers, dealEpoch) {
        cardFlights.clear()
        juice.clear()
    }
    LaunchedEffect(pendingSummary, dealEpoch) {
        val pending = pendingSummary ?: return@LaunchedEffect
        delay(if (pending.won) 1050L else 720L)
        summaryShowdown = pending.showdown
        summaryBoard = pending.board
        summaryInfo = pending.won to pending.detail
        pendingSummary = null
    }
    fun finishMatch(
        won: Boolean,
        detail: String,
        showdown: List<ShowdownSeatHand> = emptyList(),
        board: List<PlayingCard> = emptyList(),
        immediate: Boolean = false,
        playOutcomeSound: Boolean = true
    ) {
        if (summaryInfo != null || pendingSummary != null) return
        playerMood = if (won) ToonMood.HAPPY else ToonMood.SHOCK
        playerSpeech = playerMood.lineFor(playerAvatar)
        if (playOutcomeSound) CardSoundEngine.playMatchOutcome(saveState.soundEnabled, won)
        onMatchFinished(won)
        if (immediate) {
            summaryShowdown = showdown
            summaryBoard = board
            summaryInfo = won to detail
        } else {
            pendingSummary = PendingNgSummary(won, detail, showdown, board)
        }
    }

    LaunchedEffect(heldRule) {
        if (heldRule != null) {
            delay(2200L)
            heldRule = null
        }
    }

    // Selection tracked by hand index so 2-deck games never collide on duplicate card IDs
    var selectedIndices by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }

    val initialDeck = remember(gameMode, effectivePlayers, dealEpoch) {
        DeckFactory.deckForMode(gameMode, effectivePlayers)
    }

    // Common Multi-Seat State
    var hands by remember(gameMode, effectivePlayers, dealEpoch) {
        val initHands: List<List<PlayingCard>> = when (gameMode) {
            GameMode.KAALI_TEERI -> {
                val per = initialDeck.size / effectivePlayers
                List(effectivePlayers) { s -> initialDeck.subList(s * per, (s + 1) * per) }
            }
            GameMode.BID_WHIST -> List(4) { s -> initialDeck.subList(s * 12, (s + 1) * 12) }
            GameMode.MINI_BRIDGE, GameMode.BIG_TWO -> List(4) { s -> initialDeck.subList(s * 13, (s + 1) * 13) }
            GameMode.SEEP -> List(if (effectivePlayers == 2) 2 else 4) { s -> initialDeck.subList(4 + s * 12, 4 + (s + 1) * 12) }
            GameMode.PALACE -> List(effectivePlayers) { s -> initialDeck.subList(s * 9 + 6, s * 9 + 9) }
            GameMode.YANIV -> List(effectivePlayers) { s -> initialDeck.subList(s * 5, (s + 1) * 5) }
            GameMode.CRIBBAGE -> listOf(initialDeck.subList(0, 6), initialDeck.subList(6, 12))
            GameMode.CONTRACT_RUMMY -> List(effectivePlayers) { s -> initialDeck.subList(s * 10, (s + 1) * 10) }
            GameMode.CANASTA -> List(4) { s -> initialDeck.subList(s * 11, (s + 1) * 11) }
            GameMode.OMAHA -> List(effectivePlayers) { s -> initialDeck.subList(s * 4, (s + 1) * 4) }
            GameMode.THOSO -> List(effectivePlayers) { emptyList() }
            else -> emptyList()
        }
        mutableStateOf<List<List<PlayingCard>>>(initHands)
    }

    var stockPile by remember(gameMode, effectivePlayers, dealEpoch) {
        val used = when (gameMode) {
            GameMode.PALACE -> effectivePlayers * 9
            GameMode.YANIV -> effectivePlayers * 5 + 1
            GameMode.CONTRACT_RUMMY -> effectivePlayers * 10 + 1
            GameMode.CANASTA -> 45
            GameMode.OMAHA -> effectivePlayers * 4
            GameMode.SEVEN_UP_DOWN, GameMode.THOSO -> initialDeck.size
            else -> 0
        }
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.SEVEN_UP_DOWN || gameMode == GameMode.THOSO) initialDeck else initialDeck.drop(used))
    }

    // Trick family state (Kaali Teeri, Bid Whist, Mini-Bridge)
    var phase by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf(
            when (gameMode) {
                GameMode.KAALI_TEERI, GameMode.BID_WHIST, GameMode.MINI_BRIDGE -> "setup"
                else -> "play"
            }
        )
    }
    var currentTrick by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<TrickPlay>>(emptyList()) }
    LaunchedEffect(currentTrick.size) {
        if (currentTrick.isNotEmpty()) {
            CardSoundEngine.playCardSnap(saveState.soundEnabled)
        }
    }
    var tricksWon by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers.coerceAtLeast(4)) { 0 }) }
    var teamPts by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(0 to 0) }
    var activeSeat by remember(gameMode, effectivePlayers, dealEpoch) {
        val start = if (gameMode == GameMode.BIG_TWO) {
            hands.indexOfFirst { h -> h.any { it.suit == Suit.DIAMONDS && it.rank == Rank.THREE } }.coerceAtLeast(0)
        } else 0
        mutableIntStateOf(start)
    }
    var trumpSuit by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Suit?>(Suit.SPADES) }
    var playedIds by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<String>>(emptySet()) }
    var flashResult by remember(gameMode, dealEpoch) { mutableStateOf<TableFlashResult?>(null) }
    LaunchedEffect(flashResult?.nonce) {
        val current = flashResult ?: return@LaunchedEffect
        delay(2400L)
        if (flashResult?.nonce == current.nonce) {
            flashResult = null
        }
    }

    // Kaali Teeri
    var ktBid by remember(dealEpoch, gameMode) { mutableIntStateOf(160) }
    var ktPartnerSuit by remember(dealEpoch, gameMode) { mutableStateOf(Suit.HEARTS) }
    var ktPartnerRank by remember(dealEpoch, gameMode) { mutableStateOf(Rank.ACE) }
    var ktPartnerSeat by remember(dealEpoch, gameMode) { mutableStateOf<Int?>(null) }
    var ktSpadeThreeSeat by remember(dealEpoch, gameMode) { mutableStateOf<Int?>(null) }
    var ktSeatPts by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf(List(effectivePlayers) { 0 }) }

    // Bid Whist & Mini-Bridge
    var bwBid by remember(dealEpoch, gameMode) { mutableIntStateOf(3) }
    var bwDirection by remember(dealEpoch, gameMode) { mutableStateOf("uptown") }
    var bwKitty by remember(dealEpoch, gameMode) {
        mutableStateOf<List<PlayingCard>>(
            if (gameMode == GameMode.BID_WHIST) initialDeck.drop(48).take(4)
            else emptyList()
        )
    }
    var mbBid by remember(dealEpoch, gameMode) { mutableIntStateOf(2) }
    var mbDummyOpen by remember(dealEpoch, gameMode) { mutableStateOf(false) }

    // Seep
    var seepFloor by remember(dealEpoch, gameMode, effectivePlayers) {
        val list: List<SeepFloorPile> = if (gameMode == GameMode.SEEP) {
            initialDeck.take(4).mapIndexed { i, c ->
                SeepFloorPile("fl-$i-${c.id}", listOf(c), NewGamesEngines.seepValue(c.rank))
            }
        } else emptyList()
        mutableStateOf<List<SeepFloorPile>>(list)
    }
    var seepSelectedFloorIds by remember(dealEpoch, gameMode) { mutableStateOf<Set<String>>(emptySet()) }
    var seepSweeps by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    var seepOppSweeps by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    var lastSeepCapturer by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    var seepCardCounts by remember(dealEpoch, gameMode) { mutableStateOf(0 to 0) }

    // 7 Up - 7 Down & 3-Card Poker & Omaha
    var betAmount by remember(gameMode) { mutableIntStateOf(50) }
    var casinoChips by remember(gameMode) { mutableIntStateOf(2450) }
    var casinoLastDelta by remember(gameMode) { mutableStateOf("Ready") }
    var sudLastCard by remember(dealEpoch, gameMode) { mutableStateOf<PlayingCard?>(null) }
    var sudStreak by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    var tcpPairPlus by remember(gameMode) { mutableIntStateOf(25) }
    var tcpPhase by remember(dealEpoch, gameMode) { mutableStateOf("bet") }
    var tcpFolded by remember(dealEpoch, gameMode) { mutableStateOf(false) }
    var tcpPlayer by remember(dealEpoch, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var tcpDealer by remember(dealEpoch, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var dealerMood by remember(dealEpoch, gameMode) { mutableStateOf(ToonMood.IDLE) }
    var dealerSpeech by remember(dealEpoch, gameMode) { mutableStateOf<String?>(null) }
    LaunchedEffect(dealerSpeech, dealerMood) {
        if (dealerSpeech == null && dealerMood == ToonMood.IDLE) return@LaunchedEffect
        delay(2200L)
        dealerMood = ToonMood.IDLE
        dealerSpeech = null
    }
    var omahaBoard by remember(dealEpoch, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var omahaStreet by remember(dealEpoch, gameMode) { mutableStateOf("preflop") }
    var omahaPot by remember(dealEpoch, gameMode) { mutableIntStateOf(effectivePlayers * 25) }

    // Palace & Big Two & Yaniv & Cribbage & Rummy/Canasta
    var palUp by remember(dealEpoch, gameMode, effectivePlayers) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.PALACE) List(effectivePlayers) { s -> initialDeck.subList(s * 9 + 3, s * 9 + 6) }
            else emptyList()
        )
    }
    var palBlind by remember(dealEpoch, gameMode, effectivePlayers) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.PALACE) List(effectivePlayers) { s -> initialDeck.subList(s * 9, s * 9 + 3) }
            else emptyList()
        )
    }
    var centerPile by remember(dealEpoch, gameMode, effectivePlayers) {
        val initDiscard: List<PlayingCard> = when (gameMode) {
            GameMode.YANIV -> listOf(initialDeck[effectivePlayers * 5])
            GameMode.CONTRACT_RUMMY -> listOf(initialDeck[effectivePlayers * 10])
            GameMode.CANASTA -> listOf(initialDeck[44])
            else -> emptyList()
        }
        mutableStateOf<List<PlayingCard>>(initDiscard)
    }
    var btTablePlay by remember(dealEpoch, gameMode) { mutableStateOf<Triple<Int, List<PlayingCard>, BigTwoCombo>?>(null) }
    var btPasses by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    var btFirstPlayDone by remember(dealEpoch, gameMode) { mutableStateOf(false) }
    var ynStep by remember(dealEpoch, gameMode) { mutableStateOf("discard") }
    var ynPrevDiscard by remember(dealEpoch, gameMode) { mutableStateOf<PlayingCard?>(null) }
    var crbCrib by remember(dealEpoch, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var crbStarter by remember(dealEpoch, gameMode) {
        mutableStateOf<PlayingCard?>(if (gameMode == GameMode.CRIBBAGE) initialDeck[12] else null)
    }
    var crbSavedHands by remember(dealEpoch, gameMode) { mutableStateOf<Pair<List<PlayingCard>, List<PlayingCard>>>(emptyList<PlayingCard>() to emptyList()) }
    var crbPegSum by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    var crbPhase by remember(dealEpoch, gameMode) { mutableStateOf("crib") }
    var crbScores by remember(gameMode) { mutableStateOf(0 to 0) }
    var crbDealerSeat by remember(gameMode) { mutableIntStateOf(0) }
    var rmMelds by remember(dealEpoch, gameMode) { mutableStateOf<List<RummyMeldGroup>>(emptyList()) }
    var rmStep by remember(dealEpoch, gameMode) { mutableStateOf("draw") }

    // Gujarati Thoso (2-Phase Open Stack -> Hidden Bhabhi)
    var thosoOption2 by remember(gameMode) { mutableStateOf(false) }
    var thosoPhase by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf("draft") }
    var thosoStacks by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<List<List<PlayingCard>>>(List(effectivePlayers) { emptyList() }) }
    var thosoDrawn by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<PlayingCard?>(null) }
    var thosoChain by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf(false) }
    var thosoOut by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<List<Int>>(emptyList()) }
    var thosoOpeningTrick by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf(true) }
    var thosoTrickSeats by remember(dealEpoch, gameMode, effectivePlayers) { mutableIntStateOf(effectivePlayers) }
    var thosoPending by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<PendingThosoResolution?>(null) }
    var thosoClearedIds by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Set<String>>(emptySet()) }
    var thosoClearedCounts by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var knownVoidSuits by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Map<Int, Set<Suit>>>(emptyMap()) }
    var trickHoldWinSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }
    var palLastSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }
    var rmLastSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }
    var crbLastSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }

    val seatCount = hands.size.coerceAtLeast(1)

    fun seatLabelFor(seat: Int): String = if (seat == 0) {
        saveState.playerName.substringBefore(" ")
    } else {
        rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.BYTE }.displayName.substringBefore(" ")
    }

    fun seatTeamRole(seat: Int): Pair<String, Boolean>? = when {
        gameMode == GameMode.KAALI_TEERI && seat == 0 -> "BIDDER" to true
        gameMode == GameMode.KAALI_TEERI && ktPartnerSeat == seat -> "ALLY" to true
        gameMode == GameMode.KAALI_TEERI && ktPartnerSeat != null -> "RIVAL" to false
        else -> teamSeatRole(seat, seatCount, isTeamMode)
    }

    fun finishSeepIfDone(
        nextHands: List<List<PlayingCard>>,
        curFloor: List<SeepFloorPile>,
        curPts: Pair<Int, Int>,
        curCounts: Pair<Int, Int>,
        lastCap: Int,
        curSweeps: Int
    ): Boolean {
        if (!nextHands.all { it.isEmpty() }) return false
        val remCards = curFloor.flatMap { it.cards }
        val remPts = remCards.sumOf { NewGamesEngines.seepPoints(it) }
        val fPts = if (lastCap % 2 == 0) (curPts.first + remPts) to curPts.second else curPts.first to (curPts.second + remPts)
        val fCnt = if (lastCap % 2 == 0) (curCounts.first + remCards.size) to curCounts.second else curCounts.first to (curCounts.second + remCards.size)
        teamPts = fPts
        seepCardCounts = fCnt
        seepFloor = emptyList()
        val won = fPts.first >= fPts.second
        juice.trigger(
            ribbon = if (won) "SEEP WIN!" else "SEEP OVER",
            badge = "${fPts.first} vs ${fPts.second}",
            actor = if (won) saveState.playerName.substringBefore(" ").uppercase() else "RIVALS",
            points = maxOf(fPts.first, fPts.second).coerceAtLeast(1),
            accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
            isPlayer = won,
            tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
            fromKey = "arena",
            toKey = if (won) "seat_0" else null,
            soundEnabled = saveState.soundEnabled,
            showScorePill = false
        )
        finishMatch(won, "Score ${fPts.first} vs ${fPts.second} · Cards ${fCnt.first}–${fCnt.second} · Sweeps $curSweeps", playOutcomeSound = false)
        return true
    }

    fun finishYanivCall(callerSeat: Int) {
        val sums = hands.map { h -> h.sumOf { NewGamesEngines.yanivValue(it) } }
        val callerSum = sums[callerSeat]
        val minOther = sums.indices.filter { it != callerSeat }.minOfOrNull { sums[it] } ?: Int.MAX_VALUE
        val assafSeats = if (minOther <= callerSum) sums.indices.filter { it != callerSeat && sums[it] <= callerSum }.toSet() else emptySet()
        val isAssaf = assafSeats.isNotEmpty()
        val won = if (callerSeat == 0) !isAssaf else sums[0] <= callerSum
        val showdown = sums.indices.sortedBy { sums[it] }.map { s ->
            ShowdownSeatHand(
                name = seatLabelFor(s),
                cards = hands[s].sortedBy { it.rank.power },
                scoreLabel = "${sums[s]} pts",
                isWinner = if (isAssaf) s in assafSeats else s == callerSeat,
                subtitle = when {
                    s == callerSeat -> "Called Yaniv"
                    s in assafSeats -> "ASSAF!"
                    else -> null
                }
            )
        }
        val detail = if (isAssaf) {
            "ASSAF! ${seatLabelFor(callerSeat)} called $callerSum · beaten by ${assafSeats.joinToString { seatLabelFor(it) }}"
        } else {
            "YANIV! ${seatLabelFor(callerSeat)} won with $callerSum pts"
        }
        juice.trigger(
            ribbon = if (isAssaf) "ASSAF!" else "YANIV!",
            badge = "$callerSum PTS",
            actor = seatLabelFor(callerSeat).substringBefore(" ").uppercase(),
            points = callerSum.coerceAtLeast(1),
            accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
            isPlayer = won,
            tier = if (isAssaf || won) JuiceTier.SLAM else JuiceTier.HEAVY,
            fromKey = "arena",
            toKey = if (isAssaf) "seat_${assafSeats.first()}" else "seat_$callerSeat",
            soundEnabled = saveState.soundEnabled,
            showScorePill = false
        )
        finishMatch(won, detail, showdown, playOutcomeSound = false)
    }

    fun finishRummyCanastaRound(finalHands: List<List<PlayingCard>>) {
        if (gameMode == GameMode.CANASTA) {
            fun teamMeldScore(team: Int): Int {
                val mine = rmMelds.filter { it.owner % 2 == team }
                val cardPts = mine.sumOf { m -> m.cards.sumOf { NewGamesEngines.canastaCardPoints(it) } }
                val bonus: Int = mine.sumOf { m ->
                    val pts: Int = when {
                        m.cards.size >= 7 && m.cards.none { it.rank == Rank.TWO } -> 500
                        m.cards.size >= 7 -> 300
                        else -> 0
                    }
                    pts
                }
                return cardPts + bonus
            }
            val t0Penalty = finalHands.indices.filter { it % 2 == 0 }.sumOf { s -> finalHands[s].sumOf { NewGamesEngines.canastaCardPoints(it) } }
            val t1Penalty = finalHands.indices.filter { it % 2 == 1 }.sumOf { s -> finalHands[s].sumOf { NewGamesEngines.canastaCardPoints(it) } }
            val t0 = teamMeldScore(0) - t0Penalty
            val t1 = teamMeldScore(1) - t1Penalty
            val won = t0 >= t1
            val showdown = finalHands.indices.map { s ->
                val pen = finalHands[s].sumOf { NewGamesEngines.canastaCardPoints(it) }
                val teamMelds = rmMelds.filter { it.owner % 2 == s % 2 }
                val canastas = teamMelds.count { it.cards.size >= 7 }
                val teamTag = if (s % 2 == 0) "Your Team" else "Rivals"
                val sub = if (canastas > 0) "$teamTag · $canastas Canasta${if (canastas > 1) "s" else ""}" else "$teamTag · ${teamMelds.size} melds"
                ShowdownSeatHand(
                    name = seatLabelFor(s),
                    cards = finalHands[s].sortedBy { it.rank.power },
                    scoreLabel = "-$pen pts",
                    isWinner = if (won) s % 2 == 0 else s % 2 == 1,
                    subtitle = sub
                )
            }
            val hasNaturalCanasta = rmMelds.any { it.owner % 2 == 0 && it.cards.size >= 7 && it.cards.none { c -> c.rank == Rank.TWO } }
            juice.trigger(
                ribbon = if (hasNaturalCanasta) "NATURAL!" else if (won) "VICTORY!" else "ROUND OVER",
                badge = if (hasNaturalCanasta) "500" else if (won) "WIN" else null,
                actor = if (won) "YOUR TEAM" else "RIVALS",
                points = t0.coerceAtLeast(1),
                accent = if (won) DeckColors.GoldAccent else Color(0xFFF59E0B),
                isPlayer = won,
                tier = if (won || hasNaturalCanasta) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = if (won) "seat_0" else "seat_1",
                soundEnabled = saveState.soundEnabled,
                pillTextOverride = "$t0 PT"
            )
            finishMatch(won, "Canasta: Your Team $t0 vs Rivals $t1 (${rmMelds.size} melds)", showdown, playOutcomeSound = false)
        } else {
            val deadwoods = finalHands.map { h -> h.sumOf { RummySheddingEngine.cardDeadwoodPoints(it, null) } }
            val minDw = deadwoods.minOrNull() ?: 0
            val won = deadwoods.firstOrNull() == minDw
            val showdown = deadwoods.indices.sortedBy { deadwoods[it] }.map { s ->
                ShowdownSeatHand(
                    name = seatLabelFor(s),
                    cards = finalHands[s].sortedBy { it.rank.power },
                    scoreLabel = "${deadwoods[s]} dw",
                    isWinner = deadwoods[s] == minDw,
                    subtitle = if (finalHands[s].isEmpty()) "Out!" else null
                )
            }
            juice.trigger(
                ribbon = if (won) "OUT & WIN!" else "ROUND OVER",
                badge = if (won) "WIN" else null,
                actor = if (won) "YOU" else seatLabelFor(deadwoods.indexOfFirst { it == minDw }.coerceAtLeast(0)).substringBefore(" ").uppercase(),
                points = (deadwoods.firstOrNull() ?: 0).coerceAtLeast(1),
                accent = if (won) Color(0xFF34D399) else Color(0xFFF59E0B),
                isPlayer = won,
                tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = "seat_0",
                soundEnabled = saveState.soundEnabled,
                pillTextOverride = "${deadwoods.firstOrNull() ?: 0} DW"
            )
            finishMatch(won, "Your Deadwood ${deadwoods.firstOrNull() ?: 0} · Lowest $minDw", showdown, playOutcomeSound = false)
        }
    }

    fun enterThosoPhase2(stacksSnapshot: List<List<PlayingCard>>) {
        val hidden = stacksSnapshot.map { it.toList() }
        val zeroes = hidden.mapIndexedNotNull { idx, h -> if (h.isEmpty()) idx else null }
        hands = hidden
        thosoOut = zeroes
        currentTrick = emptyList()
        thosoDrawn = null
        thosoChain = false
        val remainingActive = hidden.count { it.isNotEmpty() }
        if (remainingActive <= 1 || 0 in zeroes) {
            val won = 0 in zeroes
            juice.trigger(
                ribbon = if (won) "THOSO WIN!" else "PHASE 1 DONE",
                actor = saveState.playerName.substringBefore(" ").uppercase(),
                points = 1,
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.SLAM else JuiceTier.MEDIUM,
                fromKey = "arena",
                toKey = if (won) "seat_0" else null,
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            finishMatch(won, if (won) "0 Cards Remaining — 1st Place Thoso Winner!" else "Phase 1 Complete!", playOutcomeSound = false)
            return
        }
        val aceSeat = hidden.indexOfFirst { h -> h.any { it.suit == Suit.SPADES && it.rank == Rank.ACE } }
        val starter = if (aceSeat >= 0) aceSeat else hidden.indexOfFirst { it.isNotEmpty() }.coerceAtLeast(0)
        thosoOpeningTrick = aceSeat >= 0
        thosoTrickSeats = remainingActive
        activeSeat = starter
        thosoPhase = "bhabhi"
        CardSoundEngine.playTrumpChime(saveState.soundEnabled)
        banner = if (aceSeat >= 0) {
            "Phase 2 Hidden Bhabhi · ${if (starter == 0) "You lead ♠A!" else "${seatLabelFor(starter)} leads ♠A!"}"
        } else {
            "Phase 2 Hidden Bhabhi · ${if (starter == 0) "Your lead!" else "${seatLabelFor(starter)} leads!"}"
        }
    }

    fun playThosoBhabhiCard(seat: Int, card: PlayingCard) {
        if (thosoPhase != "bhabhi" || summaryInfo != null || pendingSummary != null || thosoPending != null || activeSeat != seat) return
        val fresh = currentTrick.isEmpty()
        val exp = if (fresh) hands.count { it.isNotEmpty() } else thosoTrickSeats
        if (fresh) thosoTrickSeats = exp
        val leadSuit = currentTrick.firstOrNull()?.card?.suit
        val nextH = hands.mapIndexed { i, h -> if (i == seat) h - card else h }
        val nextP = currentTrick + TrickPlay(seat, card)
        if (thosoOpeningTrick && card.suit == Suit.SPADES && card.rank == Rank.ACE) thosoOpeningTrick = false

        fun nextActive(from: Int, list: List<List<PlayingCard>>): Int {
            for (step in 1..list.size) {
                val idx = (from + step) % list.size
                if (list[idx].isNotEmpty()) return idx
            }
            return from
        }

        if (leadSuit != null && card.suit != leadSuit) {
            val receiver = nextP.filter { it.card.suit == leadSuit }.maxBy { it.card.rank.power }.seatIndex
            val pickupSuits = nextP.map { it.card.suit }.toSet()
            val updatedVoids = knownVoidSuits.toMutableMap()
            updatedVoids[seat] = updatedVoids[seat].orEmpty() + leadSuit
            updatedVoids[receiver] = updatedVoids[receiver].orEmpty() - pickupSuits
            knownVoidSuits = updatedVoids
            val gathered = nextH.mapIndexed { i, h -> if (i == receiver) h + nextP.map { it.card } else h }
            val safeExistingOut = thosoOut.filter { it != receiver && gathered.getOrElse(it) { emptyList() }.isEmpty() }
            val nextOut = (safeExistingOut + gathered.mapIndexedNotNull { i, h -> if (h.isEmpty() && i !in safeExistingOut) i else null })
            val isOver = gathered.count { it.isNotEmpty() } <= 1
            val matchWon = if (isOver) (gathered[0].isEmpty() || 0 in nextOut) else null
            val nextLeader = if (gathered[receiver].isNotEmpty()) receiver else nextActive(receiver, gathered)
            hands = nextH
            currentTrick = nextP
            CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
            if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            thosoPending = PendingThosoResolution(
                nextHands = gathered,
                nextOut = nextOut,
                isThoso = true,
                targetSeat = nextLeader,
                pickupSeat = receiver,
                pickupCount = nextP.size,
                matchWon = matchWon
            )
            banner = "THOSO! ${seatLabelFor(receiver)} picking up ${nextP.size} cards..."
            return
        }

        if (nextP.size >= exp) {
            val highSeat = nextP.filter { leadSuit == null || it.card.suit == leadSuit }.maxBy { it.card.rank.power }.seatIndex
            val nextOut = (thosoOut + nextH.mapIndexedNotNull { i, h -> if (h.isEmpty() && i !in thosoOut) i else null })
            val isOver = nextH.count { it.isNotEmpty() } <= 1
            val matchWon = if (isOver) (nextH[0].isEmpty() || 0 in nextOut) else null
            val nextLeader = if (nextH[highSeat].isNotEmpty()) highSeat else nextActive(highSeat, nextH)
            hands = nextH
            currentTrick = nextP
            thosoPending = PendingThosoResolution(
                nextHands = nextH,
                nextOut = nextOut,
                isThoso = false,
                targetSeat = nextLeader,
                pickupSeat = highSeat,
                pickupCount = nextP.size,
                matchWon = matchWon
            )
            banner = "High card ${seatLabelFor(highSeat)} · Clearing trick..."
            return
        }

        val nextOut = (thosoOut + nextH.mapIndexedNotNull { i, h -> if (h.isEmpty() && i !in thosoOut) i else null })
        hands = nextH; thosoOut = nextOut; currentTrick = nextP
        rivalActionTag = if (seat != 0) seat to "Played ${card.rank.label}${card.suit.symbol}" else null
        banner = "${seatLabelFor(seat)} played ${card.rank.label}${card.suit.symbol}"
        if (nextH.count { it.isNotEmpty() } <= 1) {
            val won = nextH[0].isEmpty() || 0 in nextOut
            val loser = nextH.indexOfFirst { it.isNotEmpty() }
            val show = if (loser >= 0) listOf(ShowdownSeatHand(seatLabelFor(loser), nextH[loser], "${nextH[loser].size} cards", isWinner = false, subtitle = "Thoso")) else emptyList()
            juice.trigger(
                ribbon = if (won) "SAFE!" else "THOSO!",
                actor = if (loser >= 0) seatLabelFor(loser).substringBefore(" ").uppercase() else "TABLE",
                points = 1,
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = if (loser >= 0) "seat_$loser" else null,
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            finishMatch(won, if (won) "Got Away Safe in Thoso!" else "Stuck with the Thoso Hand!", show, playOutcomeSound = false)
        } else {
            activeSeat = nextActive(seat, nextH)
        }
    }

    LaunchedEffect(thosoPending, dealEpoch) {
        val pending = thosoPending ?: return@LaunchedEffect
        delay(1550)
        cardFlights.launchTrickSweep(
            plays = currentTrick.map { it.seatIndex to it.card },
            winnerSeat = if (pending.isThoso) pending.pickupSeat else pending.targetSeat,
            cardWidthDp = flightCardW,
            isPickup = pending.isThoso
        )
        if (pending.isThoso) CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
        else CardSoundEngine.playCardFlip(saveState.soundEnabled)
        val clearedNow = if (!pending.isThoso) currentTrick.map { it.card.id } else emptyList()
        hands = pending.nextHands
        thosoOut = pending.nextOut
        if (clearedNow.isNotEmpty()) {
            thosoClearedIds = thosoClearedIds + clearedNow
            val nextCounts = thosoClearedCounts.toMutableMap()
            clearedNow.forEach { id -> nextCounts[id] = (nextCounts[id] ?: 0) + 1 }
            thosoClearedCounts = nextCounts
        }
        currentTrick = emptyList()
        thosoPending = null
        if (pending.matchWon != null) {
            val loser = pending.nextHands.indexOfFirst { it.isNotEmpty() }
            val show = if (loser >= 0) listOf(ShowdownSeatHand(seatLabelFor(loser), pending.nextHands[loser], "${pending.nextHands[loser].size} cards", isWinner = false, subtitle = "Thoso")) else emptyList()
            juice.trigger(
                ribbon = if (pending.matchWon) "SAFE!" else "THOSO!",
                actor = if (loser >= 0) seatLabelFor(loser).substringBefore(" ").uppercase() else "TABLE",
                points = 1,
                accent = if (pending.matchWon) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = pending.matchWon,
                tier = if (pending.matchWon) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = if (loser >= 0) "seat_$loser" else null,
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            finishMatch(pending.matchWon, if (pending.matchWon) "Got Away Safe in Thoso!" else "Stuck with the Thoso Hand!", show, playOutcomeSound = false)
        } else {
            if (pending.isThoso) {
                juice.trigger(
                    ribbon = "THOSO!",
                    badge = "+${pending.pickupCount} CARDS",
                    actor = seatLabelFor(pending.pickupSeat).substringBefore(" ").uppercase(),
                    points = pending.pickupCount,
                    accent = if (pending.pickupSeat == 0) DeckColors.RoseLoss else DeckColors.GoldAccent,
                    isPlayer = pending.pickupSeat != 0,
                    tier = JuiceTier.HEAVY,
                    fromKey = "arena",
                    toKey = "seat_${pending.pickupSeat}",
                    soundEnabled = saveState.soundEnabled,
                    playSound = false,
                    showScorePill = false
                )
            }
            activeSeat = pending.targetSeat
            banner = if (pending.isThoso) {
                "THOSO! ${seatLabelFor(pending.pickupSeat)} picked up ${pending.pickupCount} cards!"
            } else {
                "Clean trick cleared · ${if (pending.targetSeat == 0) "Your lead" else "${seatLabelFor(pending.targetSeat)} leads"}"
            }
        }
    }

    // Bot automation loops per mode family
    var botTurnTick by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    LaunchedEffect(gameMode, dealEpoch, phase, activeSeat, currentTrick.size, crbPhase, thosoPhase, summaryInfo, pendingSummary, thosoPending, botTurnTick) {
        if (summaryInfo != null || pendingSummary != null || thosoPending != null) return@LaunchedEffect

        // Gujarati Thoso bot automation (Phase 1 Draft & Phase 2 Hidden Bhabhi)
        if (gameMode == GameMode.THOSO && activeSeat != 0) {
            delay(1100)
            if (thosoPhase == "draft") {
                if (stockPile.isEmpty()) {
                    enterThosoPhase2(thosoStacks)
                    return@LaunchedEffect
                }
                val seat = activeSeat
                val card = stockPile.first()
                stockPile = stockPile.drop(1)
                val nextStacks = thosoStacks.map { it.toMutableList() }
                val matches = (0 until seatCount).filter { s ->
                    s != seat && nextStacks[s].isNotEmpty() && NewGamesEngines.canStackThoso(card, nextStacks[s].last(), thosoOption2)
                }
                if (matches.isEmpty()) {
                    nextStacks[seat].add(card)
                    CardSoundEngine.playCardFlip(saveState.soundEnabled)
                    rivalActionTag = seat to "Drew ${card.rank.label}${card.suit.symbol}"
                    banner = "${seatLabelFor(seat)} drew ${card.rank.label}${card.suit.symbol} -> kept on stack"
                } else {
                    val target = if (matches.any { nextStacks[it].size <= 2 } || stockPile.size > 10) {
                        matches.minBy { nextStacks[it].size }
                    } else {
                        matches.maxBy { nextStacks[it].size }
                    }
                    nextStacks[target].add(card)
                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                    var chains = 0
                    while (nextStacks[seat].isNotEmpty()) {
                        val top = nextStacks[seat].last()
                        val cm = (0 until seatCount).filter { s ->
                            s != seat && nextStacks[s].isNotEmpty() && NewGamesEngines.canStackThoso(top, nextStacks[s].last(), thosoOption2)
                        }
                        if (cm.isEmpty()) break
                        nextStacks[seat].removeAt(nextStacks[seat].lastIndex)
                        val ct = if (cm.any { nextStacks[it].size <= 2 } || stockPile.size > 10) {
                            cm.minBy { nextStacks[it].size }
                        } else {
                            cm.maxBy { nextStacks[it].size }
                        }
                        nextStacks[ct].add(top)
                        chains += 1
                    }
                    val targetLabel = if (target == 0) "You" else seatLabelFor(target)
                    rivalActionTag = seat to "Passed ${card.rank.label}→$targetLabel"
                    banner = "${seatLabelFor(seat)} passed ${card.rank.label}${card.suit.symbol} to $targetLabel${if (chains > 0) " (+$chains chain)" else ""}"
                }
                thosoStacks = nextStacks
                if (stockPile.isEmpty()) enterThosoPhase2(nextStacks) else activeSeat = (seat + 1) % seatCount
            } else if (thosoPhase == "bhabhi") {
                val bh = hands.getOrElse(activeSeat) { emptyList() }
                if (bh.isNotEmpty()) {
                    val activeSeatsList = hands.indices.filter { hands[it].isNotEmpty() }
                    val pick = botEngine.chooseBhabhiCard(
                        hand = bh,
                        currentTrick = currentTrick,
                        mySeat = activeSeat,
                        clearedIds = thosoClearedIds,
                        knownVoidSuits = knownVoidSuits,
                        activeTrickSeats = activeSeatsList,
                        handSizes = hands.map { it.size },
                        difficulty = difficulty,
                        isOpeningTrick = thosoOpeningTrick && currentTrick.isEmpty(),
                        deckCount = if (seatCount <= 4) 1 else 2,
                        clearedCounts = thosoClearedCounts
                    )
                    playThosoBhabhiCard(activeSeat, pick)
                }
            }
            return@LaunchedEffect
        }

        // Trick-Taking bots (Kaali Teeri, Bid Whist, Mini-Bridge)
        if ((gameMode == GameMode.KAALI_TEERI || gameMode == GameMode.BID_WHIST || gameMode == GameMode.MINI_BRIDGE) && phase == "play") {
            val total = if (gameMode == GameMode.KAALI_TEERI) seatCount else 4
            if (currentTrick.size >= total) {
                val effTrump = if (gameMode == GameMode.BID_WHIST && bwDirection == "notrump") null else trumpSuit
                val winSeat = NewGamesEngines.resolveCustomTrickWinner(currentTrick, effTrump, gameMode == GameMode.BID_WHIST && bwDirection == "downtown")
                trickHoldWinSeat = winSeat
                rivalActionTag = if (winSeat != 0) winSeat to "Won trick!" else null
                banner = if (winSeat == 0) "You take this trick!" else "${seatLabelFor(winSeat)} takes this trick"
                delay(1600)
                trickHoldWinSeat = null
                val nextTricks = tricksWon.mapIndexed { i, v -> if (i == winSeat) v + 1 else v }
                tricksWon = nextTricks
                var finalTeamPts = teamPts
                if (gameMode == GameMode.KAALI_TEERI) {
                    if (currentTrick.any { it.card.suit == Suit.SPADES && it.card.rank == Rank.THREE }) {
                        ktSpadeThreeSeat = winSeat
                    }
                    val pts = currentTrick.sumOf { NewGamesEngines.kaaliTeeriPoints(it.card) }
                    val nextKtPts = ktSeatPts.mapIndexed { i, v -> if (i == winSeat) v + pts else v }
                    ktSeatPts = nextKtPts
                    val bidderPts = nextKtPts.getOrElse(0) { 0 } + (ktPartnerSeat?.let { if (it != 0) nextKtPts.getOrElse(it) { 0 } else 0 } ?: 0)
                    finalTeamPts = bidderPts to (nextKtPts.sum() - bidderPts)
                    teamPts = finalTeamPts
                }
                CardSoundEngine.playCardFlip(saveState.soundEnabled)
                cardFlights.launchTrickSweep(
                    plays = currentTrick.map { it.seatIndex to it.card },
                    winnerSeat = winSeat,
                    cardWidthDp = flightCardW
                )
                currentTrick = emptyList()
                if (hands.all { it.isEmpty() }) {
                    val won = when (gameMode) {
                        GameMode.KAALI_TEERI -> finalTeamPts.first >= ktBid
                        GameMode.BID_WHIST -> nextTricks[0] + nextTricks[2] >= 6 + bwBid
                        else -> nextTricks[0] + nextTricks[2] >= 6 + mbBid
                    }
                    val detail = when (gameMode) {
                        GameMode.KAALI_TEERI -> "Bidder Team ${finalTeamPts.first} pts vs Target $ktBid (Defenders ${finalTeamPts.second})"
                        GameMode.BID_WHIST -> "Partnership won ${nextTricks[0] + nextTricks[2]}/12 tricks"
                        else -> "South + Dummy North won ${nextTricks[0] + nextTricks[2]}/13 tricks"
                    }
                    juice.trigger(
                        ribbon = if (won) "${gameMode.title.uppercase()}!" else "MATCH OVER",
                        actor = if (won) saveState.playerName.substringBefore(" ").uppercase() else "RIVALS",
                        points = 1,
                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                        isPlayer = won,
                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                        fromKey = "arena",
                        toKey = if (won) "seat_0" else null,
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(won, detail, playOutcomeSound = false)
                } else {
                    if (gameMode == GameMode.KAALI_TEERI && currentTrick.sumOf { NewGamesEngines.kaaliTeeriPoints(it.card) } >= 20) {
                        val pts = currentTrick.sumOf { NewGamesEngines.kaaliTeeriPoints(it.card) }
                        juice.trigger(
                            ribbon = "BIG TRICK!",
                            badge = "+$pts PTS",
                            actor = seatLabelFor(winSeat).substringBefore(" ").uppercase(),
                            points = pts,
                            accent = if (winSeat == 0 || winSeat == ktPartnerSeat) DeckColors.GoldAccent else DeckColors.RoseLoss,
                            isPlayer = winSeat == 0 || winSeat == ktPartnerSeat,
                            tier = JuiceTier.MEDIUM,
                            fromKey = "arena",
                            toKey = "seat_$winSeat",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                    }
                    activeSeat = winSeat
                    banner = if (winSeat == 0) "You won trick · Your lead" else "${seatLabelFor(winSeat)} won trick"
                }
                return@LaunchedEffect
            }
            val humanControls = activeSeat == 0 || (gameMode == GameMode.MINI_BRIDGE && activeSeat == 2)
            if (!humanControls) {
                delay(1100)
                val botHand = hands.getOrElse(activeSeat) { emptyList() }
                if (botHand.isNotEmpty()) {
                    val effBotTrump = if (gameMode == GameMode.BID_WHIST && bwDirection == "notrump") null else trumpSuit
                    val leadSuitNow = currentTrick.firstOrNull()?.card?.suit
                    val chosen = botEngine.chooseTrickCard(
                        botHand,
                        currentTrick,
                        effBotTrump,
                        playedIds,
                        difficulty,
                        mySeat = activeSeat,
                        teamMode = gameMode != GameMode.KAALI_TEERI,
                        knownVoidSuits = knownVoidSuits,
                        trickSize = total
                    )
                    if (leadSuitNow != null && chosen.suit != leadSuitNow) {
                        knownVoidSuits = knownVoidSuits + (activeSeat to (knownVoidSuits[activeSeat].orEmpty() + leadSuitNow))
                    }
                    if (gameMode == GameMode.KAALI_TEERI && chosen.suit == ktPartnerSuit && chosen.rank == ktPartnerRank) {
                        ktPartnerSeat = activeSeat
                        val bidderPts = ktSeatPts.getOrElse(0) { 0 } + ktSeatPts.getOrElse(activeSeat) { 0 }
                        teamPts = bidderPts to (ktSeatPts.sum() - bidderPts)
                        juice.trigger(
                            ribbon = "PARTNER!",
                            badge = seatLabelFor(activeSeat).substringBefore(" ").uppercase(),
                            actor = "ALLY",
                            points = 1,
                            accent = DeckColors.GoldAccent,
                            isPlayer = true,
                            tier = JuiceTier.HEAVY,
                            fromKey = "seat_$activeSeat",
                            toKey = "seat_0",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                    }
                    if (gameMode == GameMode.MINI_BRIDGE && !mbDummyOpen) mbDummyOpen = true
                    hands = hands.mapIndexed { i, h -> if (i == activeSeat) h - chosen else h }
                    currentTrick = currentTrick + TrickPlay(activeSeat, chosen)
                    playedIds = playedIds + chosen.id
                    rivalActionTag = activeSeat to "Played ${chosen.rank.label}${chosen.suit.symbol}"
                    banner = "${seatLabelFor(activeSeat)} played ${chosen.rank.label}${chosen.suit.symbol}"
                    activeSeat = (activeSeat + 1) % total
                } else {
                    activeSeat = (activeSeat + 1) % total
                }
            }
        }

        // Seep bot turn
        if (gameMode == GameMode.SEEP && activeSeat != 0) {
            delay(1100)
            val botHand = hands.getOrElse(activeSeat) { emptyList() }
            if (botHand.isNotEmpty()) {
                var capCard: PlayingCard? = null
                var capPile: SeepFloorPile? = null
                for (c in botHand) {
                    val v = NewGamesEngines.seepValue(c.rank)
                    val hit = seepFloor.firstOrNull { it.value == v }
                    if (hit != null) { capCard = c; capPile = hit; break }
                }
                val nextHands = if (capCard != null) hands.mapIndexed { i, h -> if (i == activeSeat) h - capCard else h } else hands.mapIndexed { i, h -> if (i == activeSeat) h.drop(1) else h }
                var nextFloor = seepFloor
                var nextPts = teamPts
                var nextCounts = seepCardCounts
                var nextCap = lastSeepCapturer
                if (capCard != null && capPile != null) {
                    hands = nextHands
                    cardFlights.launchSeatPlay(activeSeat, "center", card = capCard, cardWidthDp = flightCardW)
                    delay(250L)
                    cardFlights.launchDrawToSeat("center", activeSeat, card = capPile.cards.firstOrNull(), startFaceUp = true, cardWidthDp = flightCardW)
                    nextFloor = seepFloor.filterNot { it.id == capPile.id }
                    val sweep = if (nextFloor.isEmpty()) 50 else 0
                    if (sweep > 0) {
                        if (activeSeat % 2 == 0) seepSweeps += 1 else seepOppSweeps += 1
                    }
                    val capturedCards = capPile.cards + capCard
                    val pts = capturedCards.sumOf { NewGamesEngines.seepPoints(it) } + sweep
                    nextPts = if (activeSeat % 2 == 0) (teamPts.first + pts) to teamPts.second else teamPts.first to (teamPts.second + pts)
                    nextCounts = if (activeSeat % 2 == 0) (seepCardCounts.first + capturedCards.size) to seepCardCounts.second else seepCardCounts.first to (seepCardCounts.second + capturedCards.size)
                    nextCap = activeSeat
                    lastSeepCapturer = nextCap
                    teamPts = nextPts
                    seepCardCounts = nextCounts
                    CardSoundEngine.playCardFlip(saveState.soundEnabled)
                    seepFloor = nextFloor
                    rivalActionTag = activeSeat to "Captured +$pts"
                    banner = "${seatLabelFor(activeSeat)} captured (+$pts pts)"
                } else {
                    val thrown = botHand.first()
                    hands = nextHands
                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                    cardFlights.launchSeatPlay(activeSeat, "center", card = thrown, cardWidthDp = flightCardW)
                    delay(250L)
                    nextFloor = seepFloor + SeepFloorPile("fl-${System.nanoTime()}", listOf(thrown), NewGamesEngines.seepValue(thrown.rank))
                    seepFloor = nextFloor
                    rivalActionTag = activeSeat to "Dropped ${thrown.rank.label}${thrown.suit.symbol}"
                    banner = "${seatLabelFor(activeSeat)} threw ${thrown.rank.label}${thrown.suit.symbol}"
                }
                if (!finishSeepIfDone(nextHands, nextFloor, nextPts, nextCounts, nextCap, seepSweeps)) {
                    activeSeat = (activeSeat + 1) % seatCount
                }
            } else {
                activeSeat = (activeSeat + 1) % seatCount
            }
        }

        // Palace bot turn
        if (gameMode == GameMode.PALACE && activeSeat != 0) {
            delay(1100)
            val hand = hands.getOrElse(activeSeat) { emptyList() }
            val up = palUp.getOrElse(activeSeat) { emptyList() }
            val blind = palBlind.getOrElse(activeSeat) { emptyList() }
            val layer = when {
                hand.isNotEmpty() -> "hand"
                up.isNotEmpty() -> "up"
                else -> "blind"
            }
            val pool = when (layer) { "hand" -> hand; "up" -> up; else -> blind }
            val legal = if (layer == "blind") pool.take(1) else pool.filter { NewGamesEngines.isPalaceLegal(it, centerPile) }
            if (legal.isEmpty()) {
                CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                cardFlights.launchDrawToSeat("discard", activeSeat, card = centerPile.lastOrNull(), startFaceUp = true, cardWidthDp = flightCardW)
                delay(240L)
                hands = hands.mapIndexed { i, h -> if (i == activeSeat) h + centerPile else h }
                centerPile = emptyList()
                palLastSeat = null
                rivalActionTag = activeSeat to "Took pile!"
                banner = "${seatLabelFor(activeSeat)} picked up the pile"
                activeSeat = (activeSeat + 1) % seatCount
            } else {
                val chosen = legal.minByOrNull { NewGamesEngines.palaceRankValue(it.rank) }!!
                if (layer == "blind" && !NewGamesEngines.isPalaceLegal(chosen, centerPile)) {
                    CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                    cardFlights.launchDrawToSeat("discard", activeSeat, card = centerPile.lastOrNull(), startFaceUp = true, cardWidthDp = flightCardW)
                    palBlind = palBlind.mapIndexed { i, b -> if (i == activeSeat) b - chosen else b }
                    hands = hands.mapIndexed { i, h -> if (i == activeSeat) h + centerPile + chosen else h }
                    centerPile = emptyList()
                    palLastSeat = null
                    rivalActionTag = activeSeat to "Took pile!"
                    banner = "${seatLabelFor(activeSeat)} missed blind & picked up"
                    activeSeat = (activeSeat + 1) % seatCount
                } else {
                    if (chosen.rank == Rank.TEN) CardSoundEngine.playTrumpChime(saveState.soundEnabled)
                    else CardSoundEngine.playCardSnap(saveState.soundEnabled)
                    cardFlights.launchSeatPlay(activeSeat, "discard", card = chosen, cardWidthDp = flightCardW)
                    delay(260L)
                    centerPile = if (chosen.rank == Rank.TEN) emptyList() else centerPile + chosen
                    palLastSeat = if (chosen.rank == Rank.TEN) null else activeSeat
                    rivalActionTag = activeSeat to if (chosen.rank == Rank.TEN) "Bombed 10!" else "Played ${chosen.rank.label}${chosen.suit.symbol}"
                    banner = if (chosen.rank == Rank.TEN) "${seatLabelFor(activeSeat)} bombed pile with 10!" else "${seatLabelFor(activeSeat)} played ${chosen.rank.label}${chosen.suit.symbol}"
                    var nextH = if (layer == "hand") hand - chosen else hand
                    var nextSt = stockPile
                    while (layer == "hand" && nextH.size < 3 && nextSt.isNotEmpty()) {
                        nextH = nextH + nextSt.first(); nextSt = nextSt.drop(1)
                    }
                    stockPile = nextSt
                    hands = hands.mapIndexed { i, h -> if (i == activeSeat) nextH else h }
                    if (layer == "up") palUp = palUp.mapIndexed { i, u -> if (i == activeSeat) u - chosen else u }
                    if (layer == "blind") palBlind = palBlind.mapIndexed { i, b -> if (i == activeSeat) b - chosen else b }
                    if (hands[activeSeat].isEmpty() && palUp[activeSeat].isEmpty() && palBlind[activeSeat].isEmpty()) {
                        juice.trigger(
                            ribbon = "PALACE OVER",
                            actor = seatLabelFor(activeSeat).substringBefore(" ").uppercase(),
                            points = 1,
                            accent = DeckColors.RoseLoss,
                            isPlayer = false,
                            tier = JuiceTier.HEAVY,
                            fromKey = "arena",
                            toKey = "seat_$activeSeat",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        finishMatch(false, "${seatLabelFor(activeSeat)} cleared Palace first!", playOutcomeSound = false)
                    } else {
                        if (chosen.rank == Rank.TEN) {
                            juice.trigger(
                                ribbon = "BOMB 10!",
                                actor = seatLabelFor(activeSeat).substringBefore(" ").uppercase(),
                                points = 1,
                                accent = DeckColors.GoldAccent,
                                isPlayer = false,
                                tier = JuiceTier.HEAVY,
                                fromKey = "arena",
                                soundEnabled = saveState.soundEnabled,
                                playSound = false,
                                showScorePill = false
                            )
                        }
                        val step = when (chosen.rank) { Rank.TEN -> 0; Rank.EIGHT -> 2; else -> 1 }
                        if (step == 0) botTurnTick += 1
                        else activeSeat = (activeSeat + step) % seatCount
                    }
                }
            }
        }

        // Big Two bot turn
        if (gameMode == GameMode.BIG_TWO && activeSeat != 0) {
            delay(1100)
            val hand = hands.getOrElse(activeSeat) { emptyList() }.sortedBy { NewGamesEngines.bigTwoSinglePower(it) }
            val activeCombo = btTablePlay?.third
            val mustThreeD = !btFirstPlayDone && hand.any { it.suit == Suit.DIAMONDS && it.rank == Rank.THREE }
            val candidates = mutableListOf<Pair<List<PlayingCard>, BigTwoCombo>>()
            val targetSize = activeCombo?.size
            if (targetSize == null || targetSize == 1) {
                hand.forEach { c ->
                    NewGamesEngines.evaluateBigTwo(listOf(c))?.let { candidates.add(listOf(c) to it) }
                }
            }
            if (targetSize == 2 || targetSize == 3) {
                hand.groupBy { it.rank }.values.filter { it.size >= targetSize }.forEach { grp ->
                    val s = grp.sortedBy { NewGamesEngines.bigTwoSinglePower(it) }
                    val low = s.take(targetSize)
                    val high = s.takeLast(targetSize)
                    NewGamesEngines.evaluateBigTwo(low)?.let { candidates.add(low to it) }
                    if (high != low) NewGamesEngines.evaluateBigTwo(high)?.let { candidates.add(high to it) }
                }
            }
            val chosenPair = candidates
                .filter { (cards, combo) ->
                    (!mustThreeD || cards.any { it.suit == Suit.DIAMONDS && it.rank == Rank.THREE }) &&
                        NewGamesEngines.beatsBigTwo(combo, activeCombo)
                }
                .minByOrNull { (_, combo) -> combo.tier * 10_000 + combo.keyPower }
            if (chosenPair != null) {
                val (chosenCards, cObj) = chosenPair
                val nextH = hand.toMutableList().apply { chosenCards.forEach { remove(it) } }
                hands = hands.mapIndexed { i, h -> if (i == activeSeat) nextH else h }
                chosenCards.forEachIndexed { idx, c ->
                    cardFlights.launch(fromKey = "seat_$activeSeat", toKey = "center", card = c, startFaceUp = false, endFaceUp = true, delayMs = idx * 45, cardWidthDp = flightCardW)
                }
                delay(250L)
                btTablePlay = Triple(activeSeat, chosenCards, cObj)
                btFirstPlayDone = true
                btPasses = 0
                val labelStr = chosenCards.joinToString(" ") { "${it.rank.label}${it.suit.symbol}" }
                rivalActionTag = activeSeat to "Played $labelStr"
                banner = "${seatLabelFor(activeSeat)} played $labelStr (${cObj.label})"
                if (nextH.isEmpty()) {
                    juice.trigger(
                        ribbon = "BIG TWO OVER",
                        actor = seatLabelFor(activeSeat).substringBefore(" ").uppercase(),
                        points = 1,
                        accent = DeckColors.RoseLoss,
                        isPlayer = false,
                        tier = JuiceTier.HEAVY,
                        fromKey = "arena",
                        toKey = "seat_$activeSeat",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(false, "${seatLabelFor(activeSeat)} won Big Two!", playOutcomeSound = false)
                } else {
                    if (chosenCards.size >= 2) {
                        juice.trigger(
                            ribbon = cObj.label.uppercase(),
                            actor = seatLabelFor(activeSeat).substringBefore(" ").uppercase(),
                            points = chosenCards.size,
                            accent = DeckColors.GoldAccent,
                            isPlayer = false,
                            tier = if (chosenCards.size >= 5) JuiceTier.HEAVY else JuiceTier.LIGHT,
                            fromKey = "arena",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                    }
                    activeSeat = (activeSeat + 1) % 4
                }
            } else {
                val np = btPasses + 1
                rivalActionTag = activeSeat to "Passed"
                banner = "${seatLabelFor(activeSeat)} passed"
                if (np >= 3 && btTablePlay != null) {
                    val ctrl = btTablePlay!!.first
                    btTablePlay = null
                    btPasses = 0
                    activeSeat = ctrl
                } else {
                    btPasses = np
                    activeSeat = (activeSeat + 1) % 4
                }
            }
        }

        // Yaniv bot turn
        if (gameMode == GameMode.YANIV && activeSeat != 0) {
            delay(1100)
            val hand = hands.getOrElse(activeSeat) { emptyList() }
            val sum = hand.sumOf { NewGamesEngines.yanivValue(it) }
            if (sum <= 7) {
                finishYanivCall(activeSeat)
                return@LaunchedEffect
            }
            val drop = hand.maxByOrNull { NewGamesEngines.yanivValue(it) } ?: hand.first()
            hands = hands.mapIndexed { i, h -> if (i == activeSeat) h - drop else h }
            rivalActionTag = activeSeat to "Dropped ${drop.rank.label}${drop.suit.symbol}"
            cardFlights.launchSeatPlay(activeSeat, "discard", card = drop, cardWidthDp = flightCardW, glowColor = Color(0xFFFB7185))
            delay(270L)
            ynPrevDiscard = centerPile.lastOrNull()
            centerPile = centerPile + drop
            rmLastSeat = activeSeat
            delay(220L)
            val drawn = stockPile.firstOrNull()
            if (drawn != null) {
                stockPile = stockPile.drop(1)
                cardFlights.launchDrawToSeat("stock", activeSeat, cardWidthDp = flightCardW)
                delay(250L)
            }
            banner = "${seatLabelFor(activeSeat)} discarded ${drop.rank.label}${drop.suit.symbol}"
            hands = hands.mapIndexed { i, h -> if (i == activeSeat) h + listOfNotNull(drawn) else h }
            activeSeat = (activeSeat + 1) % seatCount
        }

        // Cribbage bot pegging
        if (gameMode == GameMode.CRIBBAGE && crbPhase == "pegging" && activeSeat != 0) {
            delay(1100)
            val botHand = hands.getOrElse(1) { emptyList() }
            val legal = botHand.firstOrNull { crbPegSum + NewGamesEngines.cribPip(it.rank) <= 31 }
            if (legal != null) {
                val nextSeq = centerPile + legal
                val nextSum = crbPegSum + NewGamesEngines.cribPip(legal.rank)
                val (pts, note) = NewGamesEngines.scoreCribbagePeg(nextSeq, nextSum)
                val nextScores = crbScores.first to (crbScores.second + pts)
                crbScores = nextScores
                hands = listOf(hands[0], botHand - legal)
                cardFlights.launchSeatPlay(1, "center", card = legal, cardWidthDp = flightCardW)
                delay(230L)
                centerPile = if (nextSum == 31) emptyList() else nextSeq
                crbLastSeat = if (nextSum == 31) null else 1
                crbPegSum = if (nextSum == 31) 0 else nextSum
                rivalActionTag = 1 to "Pegged ${legal.rank.label}${legal.suit.symbol}"
                banner = "${seatLabelFor(1)} pegged ${legal.rank.label}${legal.suit.symbol} ($nextSum) $note"
                if (nextScores.second >= 121) {
                    juice.trigger(
                        ribbon = "121 PEG WIN",
                        actor = seatLabelFor(1).substringBefore(" ").uppercase(),
                        points = nextScores.second,
                        accent = DeckColors.RoseLoss,
                        isPlayer = false,
                        tier = JuiceTier.HEAVY,
                        fromKey = "arena",
                        toKey = "seat_1",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(false, "Rival reached 121 pegs (${nextScores.first}–${nextScores.second})", playOutcomeSound = false)
                    return@LaunchedEffect
                }
            } else {
                val goScores = (crbScores.first + 1) to crbScores.second
                crbScores = goScores
                centerPile = emptyList()
                crbLastSeat = null
                crbPegSum = 0
                banner = "Go (+1) · Count reset to 0"
                if (goScores.first >= 121) {
                    juice.trigger(
                        ribbon = "121 VICTORY!",
                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                        points = goScores.first,
                        accent = DeckColors.GoldAccent,
                        isPlayer = true,
                        tier = JuiceTier.SLAM,
                        fromKey = "arena",
                        toKey = "seat_0",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(true, "Cribbage 121 Victory (${goScores.first}–${goScores.second})!", playOutcomeSound = false)
                    return@LaunchedEffect
                }
            }
            if (hands[0].isEmpty() && hands[1].isEmpty() && crbStarter != null) {
                val starter = crbStarter!!
                val pPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.first, starter)
                val bPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.second, starter)
                val cPts = NewGamesEngines.scoreCribbageHand(crbCrib, starter)
                val finalS = if (crbDealerSeat == 0) {
                    (crbScores.first + pPts + cPts) to (crbScores.second + bPts)
                } else {
                    (crbScores.first + pPts) to (crbScores.second + bPts + cPts)
                }
                crbScores = finalS
                val cribOwner = if (crbDealerSeat == 0) "Your" else "Rival"
                if (finalS.first >= 121 || finalS.second >= 121) {
                    val won = finalS.first >= finalS.second
                    val show = listOf(
                        ShowdownSeatHand(saveState.playerName.substringBefore(" "), crbSavedHands.first, "+$pPts (${finalS.first})", isWinner = won),
                        ShowdownSeatHand(seatLabelFor(1), crbSavedHands.second, "+$bPts (${finalS.second})", isWinner = !won),
                        ShowdownSeatHand("$cribOwner Crib", crbCrib, "+$cPts", isWinner = false)
                    )
                    juice.trigger(
                        ribbon = if (won) "121 VICTORY!" else "CRIBBAGE OVER",
                        actor = if (won) saveState.playerName.substringBefore(" ").uppercase() else seatLabelFor(1).substringBefore(" ").uppercase(),
                        points = maxOf(finalS.first, finalS.second),
                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                        isPlayer = won,
                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                        fromKey = "arena",
                        toKey = if (won) "seat_0" else "seat_1",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(won, "Final Cribbage: ${finalS.first} vs ${finalS.second}", show, board = listOf(starter), playOutcomeSound = false)
                } else {
                    crbPhase = "showdown"
                    banner = "Showdown You +$pPts · Rival +$bPts · $cribOwner Crib +$cPts"
                }
            } else {
                activeSeat = 0
            }
        }

        // Contract Rummy & Canasta bot turn
        if ((gameMode == GameMode.CONTRACT_RUMMY || gameMode == GameMode.CANASTA) && activeSeat != 0) {
            delay(460)
            val botSeat = activeSeat
            val botTeam = botSeat % 2
            val hand = hands.getOrElse(botSeat) { emptyList() }
            val topDiscard = centerPile.lastOrNull()
            val teamMeldsNow = rmMelds.filter { it.owner % 2 == botTeam }
            val canTakePile = gameMode == GameMode.CANASTA && topDiscard != null &&
                NewGamesEngines.canPickCanastaDiscard(hand, topDiscard, centerPile, teamMeldsNow) &&
                centerPile.size <= 12
            var workHand: List<PlayingCard>
            if (canTakePile && topDiscard != null) {
                val takeCount = centerPile.size
                val taken = centerPile
                centerPile = emptyList()
                rivalActionTag = botSeat to "Took Pile ($takeCount)"
                banner = "${seatLabelFor(botSeat)} took the discard pile ($takeCount cards)!"
                CardSoundEngine.playCardFlip(saveState.soundEnabled)
                cardFlights.launchDrawToSeat("discard", botSeat, card = topDiscard, startFaceUp = true, cardWidthDp = flightCardW)
                delay(280)
                workHand = hand + taken
                hands = hands.mapIndexed { i, h -> if (i == botSeat) workHand else h }
            } else {
                val drawn = stockPile.firstOrNull()
                rivalActionTag = botSeat to "Drew Stock"
                if (drawn != null) {
                    stockPile = stockPile.drop(1)
                    CardSoundEngine.playCardFlip(saveState.soundEnabled)
                    cardFlights.launchDrawToSeat("stock", botSeat, cardWidthDp = flightCardW)
                }
                delay(280)
                workHand = hand + listOfNotNull(drawn)
                hands = hands.mapIndexed { i, h -> if (i == botSeat) workHand else h }
            }
            delay(280)

            // Helper to remove one matching copy per card safely (2-deck safe)
            fun removeOnePerCard(src: List<PlayingCard>, rem: List<PlayingCard>): List<PlayingCard> {
                val m = src.toMutableList()
                for (rc in rem) {
                    val idx = m.indexOf(rc)
                    if (idx >= 0) m.removeAt(idx)
                }
                return m
            }

            if (gameMode == GameMode.CANASTA) {
                var updatedMelds = rmMelds.toMutableList()
                var botMeldCount = 0
                // 1. Extend any existing team melds with matching natural cards (leaving >=1 card to discard)
                for (mi in updatedMelds.indices) {
                    val mg = updatedMelds[mi]
                    if (mg.owner % 2 != botTeam) continue
                    val ext = NewGamesEngines.findCanastaExtension(workHand, mg)
                    if (ext.isNotEmpty() && workHand.size - ext.size >= 1) {
                        val merged = mg.cards + ext
                        val wasCanasta = mg.cards.size >= 7
                        val isCanasta = merged.size >= 7
                        val isNatural = isCanasta && merged.none { it.rank == Rank.TWO }
                        val lbl = if (isNatural) "Natural Canasta" else if (isCanasta) "Canasta" else "Meld"
                        updatedMelds[mi] = mg.copy(cards = merged, label = lbl)
                        workHand = removeOnePerCard(workHand, ext)
                        botMeldCount += ext.size
                        val rLbl = NewGamesEngines.canastaMeldRank(mg)?.label ?: ""
                        if (!wasCanasta && isCanasta) {
                            juice.trigger(
                                ribbon = if (isNatural) "NATURAL!" else "CANASTA!",
                                badge = if (isNatural) "500" else "300",
                                actor = seatLabelFor(botSeat).uppercase(),
                                points = if (isNatural) 500 else 300,
                                accent = DeckColors.GoldAccent,
                                isPlayer = botTeam == 0,
                                tier = JuiceTier.SLAM,
                                fromKey = "arena",
                                toKey = "seat_$botSeat",
                                soundEnabled = saveState.soundEnabled,
                                pillTextOverride = if (isNatural) "+500" else "+300"
                            )
                        } else {
                            rivalActionTag = botSeat to "+${ext.size} ${rLbl}s"
                        }
                    }
                }
                // 2. Lay down any new valid 3+ melds
                var loops = 0
                while (loops < 3 && workHand.size >= 4) {
                    val meldCards = NewGamesEngines.findCanastaMeldCards(workHand) ?: break
                    if (workHand.size - meldCards.size < 1) break
                    val isCanasta = meldCards.size >= 7
                    val isNatural = isCanasta && meldCards.none { it.rank == Rank.TWO }
                    val lbl = if (isNatural) "Natural Canasta" else if (isCanasta) "Canasta" else "Meld"
                    updatedMelds.add(RummyMeldGroup(botSeat, meldCards, lbl))
                    workHand = removeOnePerCard(workHand, meldCards)
                    botMeldCount += meldCards.size
                    val rLbl = meldCards.firstOrNull { it.rank != Rank.TWO }?.rank?.label ?: ""
                    rivalActionTag = botSeat to "Melded ${meldCards.size}×$rLbl"
                    juice.trigger(
                        ribbon = when {
                            isNatural -> "NATURAL!"
                            isCanasta -> "CANASTA!"
                            else -> "MELD!"
                        },
                        badge = if (isNatural) "500" else if (isCanasta) "300" else null,
                        actor = seatLabelFor(botSeat).uppercase(),
                        points = if (isNatural) 500 else if (isCanasta) 300 else meldCards.size * 10,
                        accent = if (isCanasta) DeckColors.GoldAccent else if (botTeam == 0) Color(0xFF34D399) else Color(0xFFF59E0B),
                        isPlayer = botTeam == 0,
                        tier = if (isCanasta) JuiceTier.SLAM else JuiceTier.LIGHT,
                        fromKey = "arena",
                        toKey = "seat_$botSeat",
                        soundEnabled = saveState.soundEnabled,
                        pillTextOverride = "${meldCards.size}×$rLbl"
                    )
                    loops += 1
                }
                if (botMeldCount > 0) {
                    rmMelds = updatedMelds
                    hands = hands.mapIndexed { i, h -> if (i == botSeat) workHand else h }
                    delay(320)
                }
            }

            val drop = if (gameMode == GameMode.CANASTA) {
                workHand
                    .filter { c -> c.rank != Rank.TWO && !(c.rank == Rank.THREE && c.suit.isRed) && workHand.count { it.rank == c.rank } == 1 }
                    .maxByOrNull { NewGamesEngines.canastaCardPoints(it) }
                    ?: workHand.filter { it.rank != Rank.TWO }.minByOrNull { c -> workHand.count { it.rank == c.rank } }
                    ?: workHand.lastOrNull()
            } else {
                workHand
                    .filter { c -> workHand.count { it.rank == c.rank } == 1 }
                    .maxByOrNull { RummySheddingEngine.cardDeadwoodPoints(it, null) }
                    ?: workHand.lastOrNull()
            }
            val finalH = if (drop != null) removeOnePerCard(workHand, listOf(drop)) else workHand
            hands = hands.mapIndexed { i, h -> if (i == botSeat) finalH else h }
            if (drop != null) {
                CardSoundEngine.playCardSnap(saveState.soundEnabled)
                rivalActionTag = botSeat to "Dropped ${drop.rank.label}${drop.suit.symbol}"
                banner = "${seatLabelFor(botSeat)} discarded ${drop.rank.label}${drop.suit.symbol}"
                cardFlights.launchSeatPlay(botSeat, "discard", card = drop, cardWidthDp = flightCardW, glowColor = Color(0xFFFB7185))
                delay(280)
                centerPile = centerPile + drop
                rmLastSeat = botSeat
                delay(240)
            }
            if (finalH.isEmpty() || stockPile.isEmpty()) {
                finishRummyCanastaRound(hands.mapIndexed { i, h -> if (i == botSeat) finalH else h })
            } else {
                activeSeat = (botSeat + 1) % seatCount
            }
        }
    }

    val playerHand = hands.firstOrNull().orEmpty()
    val handKeys = remember(playerHand) { stableCardKeys(playerHand) }

    BackHandler(enabled = rulesOpen || heldRule != null || summaryInfo != null) {
        when {
            rulesOpen -> rulesOpen = false
            heldRule != null -> heldRule = null
            summaryInfo != null -> onExitLobby()
        }
    }

    val showHouseDealer = gameMode == GameMode.THREE_CARD_POKER || gameMode == GameMode.SEVEN_UP_DOWN
    val hasOuterRivals = seatCount > 1 && gameMode != GameMode.SEVEN_UP_DOWN && gameMode != GameMode.THREE_CARD_POKER
    val rivalPartition = remember(hasOuterRivals, seatCount, isLandscape) {
        if (hasOuterRivals) partitionRivalSeats(seatCount, isLandscape)
        else RivalSeatPartition(null, emptyList(), null)
    }

    @Composable
    fun NewGameSeatWidget(seatIdx: Int, speechAlign: Alignment.Horizontal) {
        val rAvatar = rivalAvatars.getOrElse(seatIdx - 1) { CharacterAvatar.BYTE }
        val rCount = if (gameMode == GameMode.THOSO && thosoPhase == "draft") {
            thosoStacks.getOrElse(seatIdx) { emptyList() }.size
        } else {
            hands.getOrNull(seatIdx)?.size ?: 0
        }
        val rTurn = activeSeat == seatIdx && summaryInfo == null && pendingSummary == null
        val role = seatTeamRole(seatIdx)
        val statText = when {
            gameMode == GameMode.THOSO && thosoPhase == "draft" -> "${rCount} st"
            gameMode == GameMode.OMAHA -> "4 Hole"
            gameMode == GameMode.BID_WHIST || gameMode == GameMode.MINI_BRIDGE -> "${tricksWon.getOrElse(seatIdx) { 0 }}T"
            gameMode == GameMode.KAALI_TEERI -> "${ktSeatPts.getOrElse(seatIdx) { 0 }}p"
            gameMode == GameMode.CRIBBAGE -> "${crbScores.second}/121"
            else -> "${rCount}c"
        }
        val seatSpeech = rivalActionTag?.takeIf { it.first == seatIdx }?.second
            ?: if (rTurn) "Playing..." else null
        val isSideSeat = speechAlign == Alignment.Start || speechAlign == Alignment.End
        val showChair = isLandscape && (isSideSeat || rivalPartition.topSeats.size > 1)
        val leanBias = when (speechAlign) {
            Alignment.Start -> -1f
            Alignment.End -> 1f
            else -> 0f
        }
        RivalSeatPod(
            avatar = rAvatar,
            displayName = rAvatar.displayName,
            statLabel = statText,
            cardCount = rCount,
            mood = if (rTurn) ToonMood.THINK else ToonMood.IDLE,
            isTurn = rTurn,
            speech = seatSpeech,
            avatarSize = if (isLandscape) 68.dp else 80.dp,
            compactHorizontal = isLandscape && rivalPartition.topSeats.size >= 2,
            speechAlignment = speechAlign,
            allowTapEmote = true,
            teamBadge = role?.first,
            teamIsAlly = role?.second,
            roomBlendEnabled = isLandscape,
            anchorNameplateTight = isLandscape,
            showChairBack = showChair,
            chairLeanBias = leanBias,
            modifier = Modifier.cardFlightAnchor("seat_$seatIdx").tableJuiceAnchor(juice, "seat_$seatIdx")
        )
    }

    val topDealerAvatar = rivalAvatars.firstOrNull() ?: CharacterAvatar.BYTE
    val isDealerHeroMode = gameMode == GameMode.THREE_CARD_POKER || gameMode == GameMode.SEVEN_UP_DOWN

    Box(modifier = Modifier.fillMaxSize().tableJuiceRoot(juice)) {
    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        roomTheme = saveState.roomTheme,
        isLandscape = isLandscape,
        flightController = cardFlights,
        tableStyle = gameMode.portraitTableStyle(),
        feltBadgeText = when (gameMode) {
            GameMode.THREE_CARD_POKER -> "Dealer Qualifies Q+"
            GameMode.SEVEN_UP_DOWN -> "Lucky 7 Pays 4×"
            else -> null
        },
        topRailNameplate = if (isDealerHeroMode) {
            {
                BrassRailNameplate(
                    name = "${topDealerAvatar.displayName.substringBefore(" ")} · Dealer",
                    badgeText = if (gameMode == GameMode.THREE_CARD_POKER) "Q+ Qual" else "House"
                )
            }
        } else null,
        headerContent = {
            IconButton(
                onClick = onExitLobby,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Lobby",
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                val isCasinoHero = isDealerHeroMode
                Text(
                    text = if (isLandscape && !isCasinoHero) "${gameMode.title} · ${gameMode.orientationTag(requestedPlayers)}" else gameMode.title,
                    color = DeckColors.GoldAccent,
                    fontFamily = if (isCasinoHero) FontFamily.Serif else FontFamily.Default,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isCasinoHero) 14.5.sp else 12.5.sp,
                    letterSpacing = if (isCasinoHero) 0.5.sp else 0.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SuitRichText(
                    text = if (isCasinoHero) "${saveState.roomTheme.displayTitle()} · ${if (gameMode == GameMode.THREE_CARD_POKER) "Q+ Qualifies" else "Lucky 7 Pays 4×"}" else banner,
                    color = Color.White.copy(alpha = 0.84f),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ParlorTableMenuButton(
                seatCounts = if (gameMode.maxPlayers > gameMode.minPlayers) gameMode.allowedSeatCounts() else emptyList(),
                selectedSeatCount = effectivePlayers,
                onSelectSeatCount = { onSelectPlayerCount(it) },
                onHostWifi = if (gameMode.isMultiplayer) onHostWifi else null,
                onJoinWifi = if (gameMode.isMultiplayer) onJoinWifi else null,
                onNewDeal = { dealEpoch += 1 },
                onOpenRules = { rulesOpen = true },
                onExitLobby = onExitLobby
            )
        },
        topAlertContent = heldRule?.let { note ->
            {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF2B0E14).copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent)
                ) {
                    SuitRichText(
                        text = note,
                        color = DeckColors.GoldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
        },
        leftSeatContent = rivalPartition.leftSeat?.let { s ->
            { NewGameSeatWidget(s, Alignment.Start) }
        },
        topSeatsContent = when {
            showHouseDealer -> {
                {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        RivalSeatPod(
                            avatar = topDealerAvatar,
                            displayName = "${topDealerAvatar.displayName.substringBefore(" ")} · Dealer",
                            statLabel = if (gameMode == GameMode.THREE_CARD_POKER) "Q+ Qual" else "House",
                            cardCount = 0,
                            mood = dealerMood,
                            isTurn = false,
                            speech = dealerSpeech,
                            avatarSize = if (isLandscape) 124.dp else 118.dp,
                            compactHorizontal = false,
                            allowTapEmote = true,
                            hideMiniCardBadge = true,
                            hideThinkingDots = true,
                            roomBlendEnabled = true,
                            anchorNameplateTight = true,
                            preserveFullName = true,
                            hideNameplate = isDealerHeroMode,
                            speechBesideAvatar = true,
                            allowLandscapeHeroSize = isLandscape,
                            modifier = Modifier.tableJuiceAnchor(juice, "seat_dealer")
                        )
                    }
                }
            }
            rivalPartition.topSeats.isNotEmpty() -> {
                {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        rivalPartition.topSeats.forEach { s ->
                            NewGameSeatWidget(s, Alignment.CenterHorizontally)
                        }
                    }
                }
            }
            else -> null
        },
        rightSeatContent = rivalPartition.rightSeat?.let { s ->
            { NewGameSeatWidget(s, Alignment.End) }
        },
        playerSeatContent = {
            val myRole = seatTeamRole(0)
            val mySubTag = when {
                gameMode == GameMode.BID_WHIST || gameMode == GameMode.MINI_BRIDGE -> "${tricksWon.getOrElse(0) { 0 }}T"
                gameMode == GameMode.KAALI_TEERI -> "${ktSeatPts.getOrElse(0) { 0 }}p"
                gameMode == GameMode.CRIBBAGE -> "${crbScores.first}/121"
                else -> null
            }
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = when {
                    summaryInfo?.first == true -> ToonMood.HAPPY
                    summaryInfo?.first == false -> ToonMood.SHOCK
                    activeSeat == 0 -> playerMood
                    else -> ToonMood.IDLE
                },
                isTurn = activeSeat == 0 && summaryInfo == null && pendingSummary == null,
                speech = if (activeSeat == 0) playerSpeech else null,
                avatarSize = if (isLandscape) 78.dp else 86.dp,
                subTag = mySubTag,
                teamBadge = myRole?.first,
                teamIsAlly = myRole?.second,
                onTapCharacter = {
                    val next = ToonMood.entries[(ToonMood.entries.indexOf(playerMood) + 1) % ToonMood.entries.size]
                    playerMood = next
                    playerSpeech = next.lineFor(playerAvatar)
                },
                modifier = Modifier.cardFlightAnchor("seat_0").tableJuiceAnchor(juice, "seat_0")
            )
        },
        bottomDockContent = {
            if (gameMode != GameMode.SEVEN_UP_DOWN && gameMode != GameMode.THREE_CARD_POKER && !(gameMode == GameMode.THOSO && thosoPhase == "draft")) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${playerHand.size} cards · ${if (activeSeat == 0) "Your Turn" else seatLabelFor(activeSeat)}",
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            availableStyles.forEachIndexed { idx, style ->
                                val cur = idx == (arrangeStyleIdx % availableStyles.size)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (cur) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f),
                                    modifier = Modifier.height(23.dp).clickable {
                                        arrangeStyleIdx = idx
                                        val (sorted, msg) = CardArrangeEngine.arrange(playerHand, style, gameMode)
                                        hands = hands.mapIndexed { i, h -> if (i == 0) sorted else h }
                                        selectedIndices = emptySet(); banner = msg
                                    }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)) {
                                        Icon(Icons.Filled.Sort, null, tint = if (cur) DeckColors.InkDark else DeckColors.GoldAccent, modifier = Modifier.size(11.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(style.buttonLabel, color = if (cur) DeckColors.InkDark else DeckColors.GoldAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val handCardW = if (isLandscape) 48.dp else 60.dp
                        val handGap = adaptiveHandCardSpacing(maxWidth, handCardW, playerHand.size, preferredGap = 5.dp, minGap = (-8).dp)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(handGap),
                            contentPadding = PaddingValues(top = 16.dp, bottom = 4.dp),
                            modifier = Modifier.fillMaxWidth().cardFlightAnchor("player_hand")
                        ) {
                            itemsIndexed(playerHand, key = { idx, _ -> handKeys.getOrElse(idx) { idx.toString() } }) { idx, card ->
                            val cardKey = handKeys.getOrElse(idx) { idx.toString() }
                            val sel = idx in selectedIndices
                            var dragY by remember(cardKey) { mutableFloatStateOf(0f) }
                            val liftY by animateFloatAsState(
                                targetValue = if (sel) -18f else 0f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                                label = "panel_card_sel"
                            )
                            val slideEnabled = activeSeat == 0 && gameMode in setOf(
                                GameMode.KAALI_TEERI, GameMode.BID_WHIST, GameMode.MINI_BRIDGE,
                                GameMode.PALACE, GameMode.CRIBBAGE, GameMode.THOSO,
                                GameMode.SEEP, GameMode.BIG_TWO, GameMode.YANIV,
                                GameMode.CONTRACT_RUMMY, GameMode.CANASTA
                            )
                            val onCardTap: () -> Unit = {
                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val isTrick = gameMode == GameMode.KAALI_TEERI || gameMode == GameMode.BID_WHIST || gameMode == GameMode.MINI_BRIDGE
                                val trickTotal = if (gameMode == GameMode.KAALI_TEERI) seatCount else 4
                                if (isTrick && phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && currentTrick.size < trickTotal) {
                                    val lead = currentTrick.firstOrNull()?.card?.suit
                                    if (card in botEngine.legalTrickCards(playerHand, lead)) {
                                        if (lead != null && card.suit != lead) {
                                            knownVoidSuits = knownVoidSuits + (0 to (knownVoidSuits[0].orEmpty() + lead))
                                        }
                                        if (gameMode == GameMode.KAALI_TEERI && card.suit == ktPartnerSuit && card.rank == ktPartnerRank) ktPartnerSeat = 0
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h - card else h }
                                        currentTrick = currentTrick + TrickPlay(0, card); playedIds = playedIds + card.id
                                        activeSeat = 1
                                    } else {
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                        heldRule = "Follow led suit (${lead?.symbol ?: ""})!"
                                    }
                                } else if (gameMode == GameMode.PALACE && activeSeat == 0 && idx in playerHand.indices) {
                                    if (NewGamesEngines.isPalaceLegal(card, centerPile)) {
                                        if (card.rank == Rank.TEN) CardSoundEngine.playTrumpChime(saveState.soundEnabled)
                                        else CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                        cardFlights.launchSeatPlay(0, "discard", card = card, cardWidthDp = flightCardW)
                                        centerPile = if (card.rank == Rank.TEN) emptyList() else centerPile + card
                                        palLastSeat = if (card.rank == Rank.TEN) null else 0
                                        var nh = playerHand.filterIndexed { i, _ -> i != idx }
                                        var st = stockPile
                                        while (nh.size < 3 && st.isNotEmpty()) { nh = nh + st.first(); st = st.drop(1) }
                                        stockPile = st
                                        hands = hands.mapIndexed { i, h -> if (i == 0) nh else h }
                                        if (nh.isEmpty() && palUp[0].isEmpty() && palBlind[0].isEmpty()) {
                                            juice.trigger(
                                                ribbon = "PALACE WIN!",
                                                actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                points = 1,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.SLAM,
                                                fromKey = "arena",
                                                toKey = "seat_0",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                            finishMatch(true, "Palace Cleared!", playOutcomeSound = false)
                                        } else {
                                            if (card.rank == Rank.TEN) {
                                                juice.trigger(
                                                    ribbon = "BOMB 10!",
                                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                    points = 1,
                                                    accent = DeckColors.GoldAccent,
                                                    isPlayer = true,
                                                    tier = JuiceTier.HEAVY,
                                                    fromKey = "arena",
                                                    soundEnabled = saveState.soundEnabled,
                                                    playSound = false,
                                                    showScorePill = false
                                                )
                                            }
                                            activeSeat = (if (card.rank == Rank.TEN) 0 else if (card.rank == Rank.EIGHT) 2 else 1) % seatCount
                                        }
                                    } else {
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                        banner = "Need ≥ ${centerPile.lastOrNull()?.rank?.label ?: ""} (or 2/10), or tap Pick Up!"
                                    }
                                } else if (gameMode == GameMode.CRIBBAGE && crbPhase == "pegging" && activeSeat == 0 && idx in playerHand.indices) {
                                    if (crbPegSum + NewGamesEngines.cribPip(card.rank) <= 31) {
                                        CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                        val nextSeq = centerPile + card
                                        val nextSum = crbPegSum + NewGamesEngines.cribPip(card.rank)
                                        val (pts, note) = NewGamesEngines.scoreCribbagePeg(nextSeq, nextSum)
                                        val nextPHand = playerHand.filterIndexed { i, _ -> i != idx }
                                        val bonusLast = if (nextPHand.isEmpty() && hands[1].isEmpty() && nextSum < 31) 1 else 0
                                        val nextScores = (crbScores.first + pts + bonusLast) to crbScores.second
                                        crbScores = nextScores
                                        hands = listOf(nextPHand, hands[1])
                                        centerPile = if (nextSum == 31) emptyList() else nextSeq
                                        crbLastSeat = if (nextSum == 31) null else 0
                                        crbPegSum = if (nextSum == 31) 0 else nextSum
                                        banner = "Pegged ${card.rank.label}${card.suit.symbol} ($nextSum) $note"
                                        if (nextScores.first >= 121) {
                                            juice.trigger(
                                                ribbon = "121 VICTORY!",
                                                actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                points = nextScores.first,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.SLAM,
                                                fromKey = "arena",
                                                toKey = "seat_0",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                            finishMatch(true, "Cribbage 121 Victory (${nextScores.first}–${nextScores.second})!", playOutcomeSound = false)
                                        } else if (nextPHand.isEmpty() && hands[1].isEmpty() && crbStarter != null) {
                                            val starter = crbStarter!!
                                            val pPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.first, starter)
                                            val bPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.second, starter)
                                            val cPts = NewGamesEngines.scoreCribbageHand(crbCrib, starter)
                                            val finalS = if (crbDealerSeat == 0) {
                                                (nextScores.first + pPts + cPts) to (nextScores.second + bPts)
                                            } else {
                                                (nextScores.first + pPts) to (nextScores.second + bPts + cPts)
                                            }
                                            crbScores = finalS
                                            val cribOwner = if (crbDealerSeat == 0) "Your" else "Rival"
                                            if (finalS.first >= 121 || finalS.second >= 121) {
                                                val won = finalS.first >= finalS.second
                                                val show = listOf(
                                                    ShowdownSeatHand(saveState.playerName.substringBefore(" "), crbSavedHands.first, "+$pPts (${finalS.first})", isWinner = won),
                                                    ShowdownSeatHand(seatLabelFor(1), crbSavedHands.second, "+$bPts (${finalS.second})", isWinner = !won),
                                                    ShowdownSeatHand("$cribOwner Crib", crbCrib, "+$cPts", isWinner = false)
                                                )
                                                juice.trigger(
                                                    ribbon = if (won) "121 VICTORY!" else "CRIBBAGE OVER",
                                                    actor = if (won) saveState.playerName.substringBefore(" ").uppercase() else seatLabelFor(1).substringBefore(" ").uppercase(),
                                                    points = maxOf(finalS.first, finalS.second),
                                                    accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                                                    isPlayer = won,
                                                    tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                    fromKey = "arena",
                                                    toKey = if (won) "seat_0" else "seat_1",
                                                    soundEnabled = saveState.soundEnabled,
                                                    showScorePill = false
                                                )
                                                finishMatch(won, "Final Cribbage: ${finalS.first} vs ${finalS.second}", show, board = listOf(starter), playOutcomeSound = false)
                                            } else {
                                                crbPhase = "showdown"
                                                banner = "Showdown You +$pPts · Rival +$bPts · $cribOwner Crib +$cPts"
                                            }
                                        } else {
                                            if (pts >= 2) {
                                                juice.trigger(
                                                    ribbon = "+$pts PEG!",
                                                    badge = if (nextSum == 15 || nextSum == 31) "$nextSum!" else null,
                                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                    points = pts,
                                                    accent = DeckColors.EmeraldHighlight,
                                                    isPlayer = true,
                                                    tier = if (nextSum == 31) JuiceTier.MEDIUM else JuiceTier.LIGHT,
                                                    fromKey = "arena",
                                                    toKey = "seat_0",
                                                    soundEnabled = saveState.soundEnabled,
                                                    showScorePill = false
                                                )
                                            }
                                            activeSeat = 1
                                        }
                                    } else {
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                        banner = "Exceeds 31 — pick a smaller card or Say Go!"
                                    }
                                } else if (gameMode == GameMode.THOSO && thosoPhase == "bhabhi" && activeSeat == 0 && thosoPending == null) {
                                    val mustAce = thosoOpeningTrick && currentTrick.isEmpty() && playerHand.any { it.suit == Suit.SPADES && it.rank == Rank.ACE }
                                    val lead = currentTrick.firstOrNull()?.card?.suit
                                    val hasLead = lead != null && playerHand.any { it.suit == lead }
                                    val ok = if (mustAce) card.suit == Suit.SPADES && card.rank == Rank.ACE else (!hasLead || card.suit == lead)
                                    if (ok) playThosoBhabhiCard(0, card)
                                    else {
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                        heldRule = if (mustAce) "Lead Ace of Spades (♠A) first!" else "Follow led suit (${lead?.symbol ?: ""})!"
                                    }
                                } else {
                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                    selectedIndices = if (sel) selectedIndices - idx else selectedIndices + idx
                                }
                            }
                            val onCardSlideUp: () -> Unit = {
                                if (idx in playerHand.indices && activeSeat == 0) {
                                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                    if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    when (gameMode) {
                                        GameMode.CONTRACT_RUMMY, GameMode.CANASTA -> {
                                            if (rmStep == "act") {
                                                val drop = playerHand[idx]
                                                val nextH = playerHand.filterIndexed { i, _ -> i != idx }
                                                val nextHands = hands.mapIndexed { i, h -> if (i == 0) nextH else h }
                                                cardFlights.launchSeatPlay(0, "discard", card = drop, cardWidthDp = flightCardW)
                                                centerPile = centerPile + drop
                                                rmLastSeat = 0
                                                hands = nextHands
                                                selectedIndices = emptySet(); rmStep = "draw"
                                                if (nextH.isEmpty()) finishRummyCanastaRound(nextHands)
                                                else activeSeat = 1 % seatCount
                                            } else if (rmStep == "draw") {
                                                banner = "Draw from Stock or Discard first!"
                                            }
                                        }
                                        GameMode.YANIV -> {
                                            if (ynStep == "discard") {
                                                val cand = if (idx in selectedIndices) selectedIndices else setOf(idx)
                                                val picked = cand.sorted().mapNotNull { playerHand.getOrNull(it) }
                                                if (picked.isNotEmpty() && NewGamesEngines.isValidYanivDiscard(picked)) {
                                                    cardFlights.launchSeatPlay(0, "discard", card = picked.last(), cardWidthDp = flightCardW)
                                                    ynPrevDiscard = centerPile.lastOrNull()
                                                    centerPile = centerPile + picked
                                                    hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { ci, _ -> ci !in cand } else h }
                                                    selectedIndices = emptySet(); ynStep = "draw"
                                                } else {
                                                    banner = "Pick Single, Set, or 3+ Run"
                                                }
                                            } else {
                                                banner = "Draw from Stock or Discard first!"
                                            }
                                        }
                                        GameMode.BIG_TWO -> {
                                            val cand = if (idx in selectedIndices) selectedIndices else setOf(idx)
                                            val picked = cand.sorted().mapNotNull { playerHand.getOrNull(it) }
                                            val combo = if (picked.isNotEmpty()) NewGamesEngines.evaluateBigTwo(picked) else null
                                            val mustThreeD = !btFirstPlayDone && playerHand.any { it.suit == Suit.DIAMONDS && it.rank == Rank.THREE }
                                            if (mustThreeD && picked.none { it.suit == Suit.DIAMONDS && it.rank == Rank.THREE }) {
                                                heldRule = "Opening play must include 3♦\uFE0E!"
                                            } else if (combo != null && NewGamesEngines.beatsBigTwo(combo, btTablePlay?.third)) {
                                                val nextH = playerHand.filterIndexed { ci, _ -> ci !in cand }
                                                hands = hands.mapIndexed { i, h -> if (i == 0) nextH else h }
                                                picked.forEachIndexed { pi, c ->
                                                    cardFlights.launch(fromKey = "seat_0", toKey = "center", card = c, startFaceUp = true, endFaceUp = true, delayMs = pi * 45, cardWidthDp = flightCardW)
                                                }
                                                btTablePlay = Triple(0, picked, combo); btFirstPlayDone = true; btPasses = 0; selectedIndices = emptySet()
                                                if (nextH.isEmpty()) finishMatch(true, "Big Two Champion!")
                                                else activeSeat = 1
                                            } else {
                                                banner = "Invalid or too low combo!"
                                            }
                                        }
                                        GameMode.SEEP -> {
                                            val c = playerHand[idx]
                                            if (seepSelectedFloorIds.isNotEmpty()) {
                                                val tv = NewGamesEngines.seepValue(c.rank)
                                                val targets = seepFloor.filter { it.id in seepSelectedFloorIds }
                                                if (targets.isNotEmpty() && (targets.all { it.value == tv } || targets.sumOf { it.value } == tv)) {
                                                    val nextF = seepFloor.filterNot { it.id in seepSelectedFloorIds }
                                                    val sweep = if (nextF.isEmpty()) 50 else 0
                                                    val nextSweeps = if (sweep > 0) seepSweeps + 1 else seepSweeps
                                                    seepSweeps = nextSweeps
                                                    val captured = targets.flatMap { it.cards } + c
                                                    val pts = captured.sumOf { NewGamesEngines.seepPoints(it) } + sweep
                                                    val nextPts = (teamPts.first + pts) to teamPts.second
                                                    val nextCnt = (seepCardCounts.first + captured.size) to seepCardCounts.second
                                                    val nextHands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { ci, _ -> ci != idx } else h }
                                                    cardFlights.launchSeatPlay(0, "center", card = c, cardWidthDp = flightCardW)
                                                    teamPts = nextPts
                                                    seepCardCounts = nextCnt
                                                    lastSeepCapturer = 0
                                                    seepFloor = nextF
                                                    hands = nextHands
                                                    selectedIndices = emptySet(); seepSelectedFloorIds = emptySet()
                                                    if (!finishSeepIfDone(nextHands, nextF, nextPts, nextCnt, 0, nextSweeps)) {
                                                        activeSeat = 1 % seatCount
                                                    }
                                                } else {
                                                    banner = "Sum must equal ${tv}!"
                                                }
                                            } else {
                                                val nextF = seepFloor + SeepFloorPile("fl-${System.nanoTime()}", listOf(c), NewGamesEngines.seepValue(c.rank))
                                                val nextHands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { ci, _ -> ci != idx } else h }
                                                cardFlights.launchSeatPlay(0, "center", card = c, cardWidthDp = flightCardW)
                                                seepFloor = nextF
                                                hands = nextHands
                                                selectedIndices = emptySet(); seepSelectedFloorIds = emptySet()
                                                if (!finishSeepIfDone(nextHands, nextF, teamPts, seepCardCounts, lastSeepCapturer, seepSweeps)) {
                                                    activeSeat = 1 % seatCount
                                                }
                                            }
                                        }
                                        else -> onCardTap()
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .zIndex(if (sel || dragY < -4f) 8f else 0f)
                                    .animateItem()
                                    .graphicsLayer { translationY = liftY + dragY }
                                    .slideUpCardGesture(
                                        key = cardKey,
                                        enabled = slideEnabled,
                                        onDragYChange = { dragY = it },
                                        onSlideUp = onCardSlideUp
                                    )
                                    .clickable(onClick = onCardTap)
                                    .then(if (sel) Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp)) else Modifier)
                            ) {
                                OriginalPlayingCardView(card = card, isPlayable = true, cardWidth = handCardW)
                            }
                        }
                        }
                    }
                }
            } else if (gameMode == GameMode.THREE_CARD_POKER) {
                CasinoConsoleBar(
                    bankrollText = "₹${formatCasinoChips(casinoChips)}",
                    stakeText = when {
                        tcpPhase == "decision" -> "Ante $betAmount + Play"
                        tcpPhase == "showdown" && !tcpFolded -> "Ante $betAmount + Play $betAmount"
                        else -> "Ante $betAmount"
                    },
                    statusLabel = "Last Hand",
                    statusValue = casinoLastDelta
                )
            } else if (gameMode == GameMode.SEVEN_UP_DOWN) {
                CasinoConsoleBar(
                    bankrollText = "₹${formatCasinoChips(casinoChips)}",
                    stakeText = "Stake $betAmount",
                    statusLabel = if (sudStreak > 0) "Streak ${sudStreak}×" else "Last Hand",
                    statusValue = casinoLastDelta
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0A2218).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Draft Phase · Tap Deck on felt to draw & pass chains",
                        color = DeckColors.GoldAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }
    ) {
        // Center Framed Felt Surface Content
        val feltCardW = if (isLandscape) 40.dp else 52.dp
        val useCompassArena = ((gameMode == GameMode.KAALI_TEERI || gameMode == GameMode.BID_WHIST || gameMode == GameMode.MINI_BRIDGE) &&
            phase == "play" && !(gameMode == GameMode.MINI_BRIDGE && mbDummyOpen)) ||
            (gameMode == GameMode.THOSO && thosoPhase == "bhabhi")
        Box(
            modifier = if (useCompassArena) Modifier.fillMaxSize() else Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            when (gameMode) {
                        GameMode.SEVEN_UP_DOWN -> {
                            val sudCardW = if (isLandscape) feltCardW + 4.dp else feltCardW + 10.dp
                            val onSudGuess: (String) -> Unit = { kind ->
                                val deck = if (stockPile.isEmpty()) DeckFactory.standardShuffled() else stockPile
                                val c = deck.first(); stockPile = deck.drop(1); sudLastCard = c
                                val v = if (c.rank == Rank.ACE) 1 else c.rank.power
                                val hit = (kind == "down" && v < 7) || (kind == "seven" && v == 7) || (kind == "up" && v > 7)
                                sudStreak = if (hit) sudStreak + 1 else 0
                                val mult = if (kind == "seven") 4 else 2
                                val delta = if (hit) betAmount * mult else -betAmount
                                casinoChips = (casinoChips + delta).coerceAtLeast(0)
                                casinoLastDelta = if (delta >= 0) "+$delta" else "$delta"
                                CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                banner = "Flipped ${c.rank.label}${c.suit.symbol} · ${if (hit) "WON!" else "Missed"}"
                                dealerMood = if (hit) ToonMood.SHOCK else ToonMood.HAPPY
                                dealerSpeech = if (hit) (if (kind == "seven") "Lucky 7!" else "Nice call") else "House wins"
                                juice.trigger(
                                    ribbon = when {
                                        hit && kind == "seven" -> "LUCKY 7!"
                                        hit && kind == "up" -> "7 UP!"
                                        hit -> "7 DOWN!"
                                        else -> "MISSED"
                                    },
                                    badge = when {
                                        hit && kind == "seven" -> "4× PAY"
                                        hit && sudStreak >= 2 -> "STREAK $sudStreak"
                                        hit -> "2× PAY"
                                        else -> "${c.rank.label}${c.suit.symbol}"
                                    },
                                    actor = if (hit) saveState.playerName.substringBefore(" ").uppercase() else "DEALER",
                                    points = kotlin.math.abs(delta),
                                    accent = when {
                                        hit && kind == "seven" -> DeckColors.GoldAccent
                                        hit -> DeckColors.EmeraldHighlight
                                        else -> DeckColors.RoseLoss
                                    },
                                    isPlayer = hit,
                                    tier = when {
                                        hit && kind == "seven" -> JuiceTier.SLAM
                                        hit && sudStreak >= 3 -> JuiceTier.HEAVY
                                        hit -> JuiceTier.MEDIUM
                                        else -> JuiceTier.LIGHT
                                    },
                                    fromKey = "arena",
                                    toKey = if (hit) "seat_0" else "seat_dealer",
                                    soundEnabled = saveState.soundEnabled,
                                    pillTextOverride = if (hit) "+₹${betAmount * mult}" else "-₹$betAmount"
                                )
                                flashResult = if (hit) {
                                    TableFlashResult(
                                        title = if (kind == "seven") "LUCKY 7! +${betAmount * mult}" else "YOU WIN! +${betAmount * mult}",
                                        detail = "Card ${c.rank.label}${c.suit.symbol} · Streak $sudStreak",
                                        kind = FlashResultKind.WIN
                                    )
                                } else {
                                    TableFlashResult(
                                        title = "MISSED · -$betAmount",
                                        detail = "Card ${c.rank.label}${c.suit.symbol}",
                                        kind = FlashResultKind.LOSS
                                    )
                                }
                                onMatchFinished(hit)
                            }
                            if (isLandscape) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tableJuiceAnchor(juice, "arena")
                                        .tableJuiceShake(juice),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                FeltHandLabel(title = "Deck", accent = Color(0xFFE7E2D5))
                                                Box(modifier = Modifier.feltCardContactShadow()) {
                                                    FaceDownCardView(cardBack = saveState.cardBack, cardWidth = 52.dp)
                                                }
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                FeltHandLabel(title = "Result", accent = DeckColors.GoldAccent)
                                                if (sudLastCard != null) {
                                                    Box(modifier = Modifier.feltCardContactShadow()) {
                                                        SmoothTrickCard(card = sudLastCard!!, cardWidth = 52.dp)
                                                    }
                                                } else {
                                                    FeltCardSlotPlaceholder(cardWidth = 52.dp)
                                                }
                                            }
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier.widthIn(max = 376.dp)
                                        ) {
                                            FeltHandLabel(title = "Select Stake", accent = DeckColors.GoldAccent)
                                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                listOf(25, 50, 100, 250).forEach { amt ->
                                                    ClayPokerChipButton(
                                                        amount = amt,
                                                        selected = betAmount == amt,
                                                        compact = true,
                                                        onClick = {
                                                            betAmount = amt
                                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                                        }
                                                    )
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                                listOf(
                                                    Triple("down", "7 Down", CasinoButtonStyle.DARK),
                                                    Triple("seven", "Lucky 7 (4×)", CasinoButtonStyle.GOLD),
                                                    Triple("up", "7 Up", CasinoButtonStyle.EMERALD)
                                                ).forEach { (kind, label, btnStyle) ->
                                                    CasinoActionButton(
                                                        label = label,
                                                        style = btnStyle,
                                                        height = 33.dp,
                                                        modifier = Modifier.weight(if (kind == "seven") 1.38f else 0.95f),
                                                        onClick = { onSudGuess(kind) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    FlashResultSlot(result = flashResult, slotHeight = 32.dp, compact = true)
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tableJuiceAnchor(juice, "arena")
                                        .tableJuiceShake(juice)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            FeltHandLabel(title = "Deck", accent = Color(0xFFE7E2D5))
                                            Box(
                                                modifier = Modifier
                                                    .feltCardContactShadow()
                                                    .graphicsLayer {
                                                        cameraDistance = 12f * density
                                                        rotationX = 14f
                                                    }
                                            ) {
                                                FaceDownCardView(cardBack = saveState.cardBack, cardWidth = sudCardW)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            FeltHandLabel(title = "Result", accent = DeckColors.GoldAccent)
                                            if (sudLastCard != null) {
                                                Box(modifier = Modifier.feltCardContactShadow()) {
                                                    SmoothTrickCard(card = sudLastCard!!, cardWidth = sudCardW)
                                                }
                                            } else {
                                                FeltCardSlotPlaceholder(cardWidth = sudCardW)
                                            }
                                        }
                                    }
                                    FlashResultSlot(result = flashResult, slotHeight = 52.dp)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        FeltHandLabel(title = "Select Stake", accent = DeckColors.GoldAccent)
                                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                            listOf(25, 50, 100, 250).forEach { amt ->
                                                ClayPokerChipButton(
                                                    amount = amt,
                                                    selected = betAmount == amt,
                                                    onClick = {
                                                        betAmount = amt
                                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
                                    ) {
                                        listOf(
                                            Triple("down", "7 Down", CasinoButtonStyle.DARK),
                                            Triple("seven", "Lucky 7 (4×)", CasinoButtonStyle.GOLD),
                                            Triple("up", "7 Up", CasinoButtonStyle.EMERALD)
                                        ).forEach { (kind, label, btnStyle) ->
                                            CasinoActionButton(
                                                label = label,
                                                style = btnStyle,
                                                height = 36.dp,
                                                modifier = Modifier.weight(if (kind == "seven") 1.32f else 0.95f),
                                                onClick = { onSudGuess(kind) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        GameMode.THREE_CARD_POKER -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tableJuiceAnchor(juice, "arena")
                                .tableJuiceShake(juice)
                        ) {
                            val dealerRankLabel = if (tcpPhase == "showdown") NewGamesEngines.evaluateThreeCard(tcpDealer).label else null
                            val playerRankLabel = if (tcpPhase != "bet") NewGamesEngines.evaluateThreeCard(tcpPlayer).label else null

                            if (isLandscape) {
                                val tcpLandCardW = 46.dp
                                Row(horizontalArrangement = Arrangement.spacedBy(34.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FeltHandLabel(title = "Dealer", rankTag = dealerRankLabel, accent = Color.White.copy(alpha = 0.88f))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = if (tcpPhase != "bet") Modifier.feltCardContactShadow() else Modifier
                                        ) {
                                            if (tcpPhase == "bet") {
                                                repeat(3) { FeltCardSlotPlaceholder(cardWidth = tcpLandCardW) }
                                            } else {
                                                tcpDealer.forEach { c ->
                                                    if (tcpPhase == "showdown") SmoothTrickCard(card = c, isCompactTrick = true, cardWidth = tcpLandCardW)
                                                    else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = tcpLandCardW)
                                                }
                                            }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FeltHandLabel(title = "Your Hand", rankTag = playerRankLabel, accent = DeckColors.GoldAccent)
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = if (tcpPhase != "bet") Modifier.feltCardContactShadow() else Modifier
                                        ) {
                                            if (tcpPhase == "bet") {
                                                repeat(3) { FeltCardSlotPlaceholder(cardWidth = tcpLandCardW) }
                                            } else {
                                                tcpPlayer.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = tcpPhase == "decision", isCompactTrick = true, cardWidth = tcpLandCardW) }
                                            }
                                        }
                                    }
                                }
                                FlashResultSlot(result = flashResult, slotHeight = 32.dp, compact = true)
                            } else {
                                // 1. Dealer Hand anchored near far rail with fixed slot height & radial contact shadow
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltHandLabel(title = "Dealer", rankTag = dealerRankLabel, accent = Color(0xFFE7E2D5))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .then(if (tcpPhase != "bet") Modifier.feltCardContactShadow() else Modifier)
                                            .graphicsLayer {
                                                cameraDistance = 12f * density
                                                rotationX = 18f
                                            }
                                    ) {
                                        if (tcpPhase == "bet") {
                                            repeat(3) { FeltCardSlotPlaceholder(cardWidth = feltCardW) }
                                        } else {
                                            tcpDealer.forEach { c ->
                                                if (tcpPhase == "showdown") SmoothTrickCard(card = c, isCompactTrick = true, cardWidth = feltCardW)
                                                else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = feltCardW)
                                            }
                                        }
                                    }
                                }
                                // 2. Fixed-height crest popup slot — ZERO layout shift across all phases
                                FlashResultSlot(result = flashResult, slotHeight = 52.dp)
                                // 3. Player Hand upright & slightly larger closest to your eyes
                                val playerCardW = feltCardW + 4.dp
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltHandLabel(title = "Your Hand", rankTag = playerRankLabel, accent = DeckColors.GoldAccent)
                                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                        if (tcpPhase == "bet") {
                                            repeat(3) { FeltCardSlotPlaceholder(cardWidth = playerCardW) }
                                        } else {
                                            tcpPlayer.forEach { c ->
                                                OriginalPlayingCardView(
                                                    card = c,
                                                    isPlayable = tcpPhase == "decision",
                                                    isCompactTrick = true,
                                                    cardWidth = playerCardW
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Betting Zone + Action Buttons (side-by-side single row in landscape for zero rail clipping!)
                            val tcpChipsOrRings: @Composable () -> Unit = {
                                if (tcpPhase == "bet") {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        listOf(25, 50, 100).forEach { a ->
                                            ClayPokerChipButton(
                                                amount = a,
                                                selected = betAmount == a,
                                                compact = isLandscape,
                                                onClick = {
                                                    betAmount = a
                                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 22.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BettingRingZone(
                                            label = "Ante",
                                            chipAmount = betAmount,
                                            active = true,
                                            ringSize = if (isLandscape) 44.dp else 54.dp,
                                            compact = isLandscape
                                        )
                                        when {
                                            tcpPhase == "decision" -> BettingRingZone(
                                                label = "Play",
                                                chipAmount = null,
                                                active = true,
                                                emptyCenterText = "+$betAmount",
                                                ringSize = if (isLandscape) 44.dp else 54.dp,
                                                compact = isLandscape
                                            )
                                            tcpFolded -> BettingRingZone(
                                                label = "Fold",
                                                chipAmount = null,
                                                active = false,
                                                emptyCenterText = "—",
                                                ringSize = if (isLandscape) 44.dp else 54.dp,
                                                compact = isLandscape
                                            )
                                            else -> BettingRingZone(
                                                label = "Play",
                                                chipAmount = betAmount,
                                                active = true,
                                                ringSize = if (isLandscape) 44.dp else 54.dp,
                                                compact = isLandscape
                                            )
                                        }
                                    }
                                }
                            }
                            if (!isLandscape) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxWidth().height(72.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (tcpPhase == "bet") {
                                            FeltHandLabel(title = "Select Ante", accent = DeckColors.GoldAccent)
                                        }
                                        tcpChipsOrRings()
                                    }
                                }
                            }

                            // 5. Action Buttons anchored cleanly above the bottom console bar
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 18.dp else 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLandscape) {
                                    tcpChipsOrRings()
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (tcpPhase != "decision") {
                                    CasinoActionButton(
                                        label = "Deal 3 Cards",
                                        style = CasinoButtonStyle.GOLD,
                                        height = if (isLandscape) 34.dp else 36.dp,
                                        onClick = {
                                            val d = DeckFactory.standardShuffled()
                                            tcpPlayer = d.take(3); tcpDealer = d.drop(3).take(3)
                                            tcpFolded = false
                                            tcpPhase = "decision"
                                            flashResult = null
                                            dealerMood = ToonMood.IDLE
                                            dealerSpeech = null
                                            repeat(3) { i -> CardSoundEngine.playCardDeal(saveState.soundEnabled, i) }
                                            banner = "3 Cards dealt! Play or Fold?"
                                        }
                                    )
                                } else {
                                    CasinoActionButton(
                                        label = "Play (+$betAmount)",
                                        style = CasinoButtonStyle.EMERALD,
                                        height = 36.dp,
                                        onClick = {
                                            tcpFolded = false
                                            tcpPhase = "showdown"
                                            val pe = NewGamesEngines.evaluateThreeCard(tcpPlayer)
                                            val de = NewGamesEngines.evaluateThreeCard(tcpDealer)
                                            val qual = de.tier >= 2 || tcpDealer.maxOf { it.rank.power } >= 12
                                            val isTie = qual && pe.score == de.score
                                            val won = !qual || pe.score > de.score
                                            val delta = when {
                                                !qual -> betAmount
                                                isTie -> 0
                                                won -> betAmount * 2
                                                else -> -betAmount * 2
                                            }
                                            fun handDetail(cards: List<PlayingCard>, baseLabel: String): String {
                                                val high = cards.maxByOrNull { it.rank.power }?.rank?.label.orEmpty()
                                                return when {
                                                    baseLabel.equals("High Card", ignoreCase = true) -> "$high-High"
                                                    baseLabel.equals("Pair", ignoreCase = true) -> {
                                                        val pairLbl = cards.groupBy { it.rank.label }.entries
                                                            .firstOrNull { it.value.size >= 2 }?.key ?: high
                                                        "Pair ($pairLbl)"
                                                    }
                                                    else -> baseLabel
                                                }
                                            }
                                            val pDetail = handDetail(tcpPlayer, pe.label)
                                            val dDetail = handDetail(tcpDealer, de.label)
                                            casinoChips = (casinoChips + delta).coerceAtLeast(0)
                                            casinoLastDelta = when {
                                                delta > 0 -> "+$delta"
                                                delta < 0 -> "$delta"
                                                else -> "0"
                                            }
                                            when {
                                                !qual -> {
                                                    CardSoundEngine.playPushChime(saveState.soundEnabled)
                                                    juice.trigger(
                                                        ribbon = "NO QUALIFY",
                                                        actor = "TABLE",
                                                        points = betAmount,
                                                        accent = DeckColors.GoldAccent,
                                                        isPlayer = true,
                                                        tier = JuiceTier.LIGHT,
                                                        fromKey = "arena",
                                                        soundEnabled = saveState.soundEnabled,
                                                        playSound = false,
                                                        showScorePill = false,
                                                        pillTextOverride = "+₹$betAmount"
                                                    )
                                                }
                                                isTie -> {
                                                    CardSoundEngine.playPushChime(saveState.soundEnabled)
                                                    juice.trigger(
                                                        ribbon = "PUSH",
                                                        actor = "TABLE",
                                                        points = 1,
                                                        accent = DeckColors.GoldAccent,
                                                        isPlayer = true,
                                                        tier = JuiceTier.LIGHT,
                                                        fromKey = "arena",
                                                        soundEnabled = saveState.soundEnabled,
                                                        playSound = false,
                                                        showScorePill = false
                                                    )
                                                }
                                                won -> {
                                                    juice.trigger(
                                                        ribbon = if (pe.tier >= 2) "${pe.label.uppercase()}!" else "YOU WIN!",
                                                        badge = if (pe.tier >= 2) pDetail else null,
                                                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                        points = betAmount * 2,
                                                        accent = DeckColors.GoldAccent,
                                                        isPlayer = true,
                                                        tier = if (pe.tier >= 2) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                        fromKey = "arena",
                                                        toKey = "seat_0",
                                                        soundEnabled = saveState.soundEnabled,
                                                        pillTextOverride = "+₹${betAmount * 2}"
                                                    )
                                                }
                                                else -> {
                                                    juice.trigger(
                                                        ribbon = "DEALER WINS",
                                                        badge = dDetail,
                                                        actor = "DEALER",
                                                        points = betAmount * 2,
                                                        accent = DeckColors.RoseLoss,
                                                        isPlayer = false,
                                                        tier = JuiceTier.MEDIUM,
                                                        fromKey = "arena",
                                                        toKey = "seat_dealer",
                                                        soundEnabled = saveState.soundEnabled,
                                                        pillTextOverride = "-₹${betAmount * 2}"
                                                    )
                                                }
                                            }
                                            dealerMood = when {
                                                !qual || isTie -> ToonMood.IDLE
                                                won -> ToonMood.SHOCK
                                                else -> ToonMood.HAPPY
                                            }
                                            dealerSpeech = when {
                                                !qual -> "No qualify"
                                                isTie -> "Tie hand"
                                                won -> "Nice hand!"
                                                else -> "House wins"
                                            }
                                            banner = when {
                                                !qual -> "Dealer failed to qualify · Ante Paid!"
                                                isTie -> "Tie · Bets Returned"
                                                won -> "$pDetail beat $dDetail!"
                                                else -> "$dDetail won"
                                            }
                                            flashResult = when {
                                                !qual -> TableFlashResult(
                                                    title = "NO QUALIFY · +$betAmount",
                                                    detail = "Ante paid · Play returned",
                                                    kind = FlashResultKind.PUSH
                                                )
                                                isTie -> TableFlashResult(
                                                    title = "PUSH · 0",
                                                    detail = "$pDetail ties $dDetail",
                                                    kind = FlashResultKind.PUSH
                                                )
                                                won -> TableFlashResult(
                                                    title = "YOU WIN! +${betAmount * 2}",
                                                    detail = "$pDetail beats $dDetail",
                                                    kind = FlashResultKind.WIN
                                                )
                                                else -> TableFlashResult(
                                                    title = "DEALER WINS · -${betAmount * 2}",
                                                    detail = "$dDetail beats $pDetail",
                                                    kind = FlashResultKind.LOSS
                                                )
                                            }
                                            onMatchFinished(won)
                                        }
                                    )
                                    CasinoActionButton(
                                        label = "Fold",
                                        style = CasinoButtonStyle.DARK,
                                        height = 36.dp,
                                        onClick = {
                                            tcpFolded = true
                                            tcpPhase = "showdown"
                                            casinoChips = (casinoChips - betAmount).coerceAtLeast(0)
                                            casinoLastDelta = "-$betAmount"
                                            dealerMood = ToonMood.HAPPY
                                            dealerSpeech = "Good fold?"
                                            CardSoundEngine.playMatchOutcome(saveState.soundEnabled, false)
                                            juice.trigger(
                                                ribbon = "FOLDED",
                                                actor = "DEALER",
                                                points = betAmount,
                                                accent = DeckColors.RoseLoss,
                                                isPlayer = false,
                                                tier = JuiceTier.LIGHT,
                                                fromKey = "arena",
                                                soundEnabled = saveState.soundEnabled,
                                                playSound = false,
                                                showScorePill = false
                                            )
                                            banner = "Folded Ante."
                                            flashResult = TableFlashResult(
                                                title = "FOLDED · -$betAmount",
                                                detail = "Ante forfeited to house",
                                                kind = FlashResultKind.LOSS
                                            )
                                            onMatchFinished(false)
                                        }
                                    )
                                }
                                }
                            }
                        }

                        GameMode.OMAHA -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .tableJuiceAnchor(juice, "arena")
                                .tableJuiceShake(juice)
                        ) {
                            val best = NewGamesEngines.evaluateOmahaStrict(playerHand, omahaBoard)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .background(DeckColors.GoldAccent, CircleShape)
                                        .border(1.dp, DeckColors.InkDark, CircleShape)
                                ) {
                                    Text("D", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                }
                                Text(
                                    "Pot $omahaPot · ${best.label}",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (omahaBoard.isEmpty()) Text("Pre-Flop · Tap Check or Bet to deal Flop", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                else omahaBoard.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = true, isCompactTrick = true) }
                            }
                            if (omahaStreet != "showdown") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        when (omahaStreet) {
                                            "preflop" -> { omahaBoard = stockPile.take(3); omahaStreet = "flop" }
                                            "flop" -> { omahaBoard = stockPile.take(4); omahaStreet = "turn" }
                                            "turn" -> { omahaBoard = stockPile.take(5); omahaStreet = "river" }
                                            else -> {
                                                omahaStreet = "showdown"
                                                val b5 = stockPile.take(5)
                                                omahaBoard = b5
                                                val scored = hands.mapIndexed { s, h -> s to NewGamesEngines.evaluateOmahaStrict(h, b5) }
                                                    .sortedByDescending { it.second.score }
                                                val (winSeat, winEv) = scored.first()
                                                val won = winSeat == 0
                                                val show = scored.map { (s, ev) ->
                                                    ShowdownSeatHand(seatLabelFor(s), hands[s], ev.label, isWinner = s == winSeat)
                                                }
                                                juice.trigger(
                                                    ribbon = if (won) "${winEv.label.uppercase()}!" else winEv.label.uppercase(),
                                                    badge = "SHOWDOWN",
                                                    actor = seatLabelFor(winSeat).substringBefore(" ").uppercase(),
                                                    points = omahaPot,
                                                    accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                                                    isPlayer = won,
                                                    tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                    fromKey = "arena",
                                                    toKey = "seat_$winSeat",
                                                    soundEnabled = saveState.soundEnabled,
                                                    pillTextOverride = if (won) "+₹$omahaPot" else "POT ₹$omahaPot"
                                                )
                                                finishMatch(
                                                    won,
                                                    "${seatLabelFor(winSeat)} won Pot $omahaPot with ${winEv.label}!",
                                                    show,
                                                    board = b5,
                                                    playOutcomeSound = false
                                                )
                                            }
                                        }
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                        Text(if (omahaStreet == "river") "Showdown" else "Check / Next Street", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(onClick = { omahaPot += 50 }) { Text("Bet +50", color = Color.White, fontSize = 11.sp) }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    hands.drop(1).forEachIndexed { idx, h ->
                                        val s = idx + 1
                                        val ev = NewGamesEngines.evaluateOmahaStrict(h, omahaBoard)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Black.copy(alpha = 0.42f),
                                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.35f))
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                                Text("${seatLabelFor(s)} · ${ev.label}", color = DeckColors.GoldAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                                    h.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = false, isCompactTrick = true, cardWidth = if (isLandscape) 26.dp else 32.dp) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        GameMode.SEEP -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FeltScoreStrip(
                                left = "US ${teamPts.first} pts · ${seepCardCounts.first} cards",
                                center = "Sweeps ${seepSweeps}–${seepOppSweeps}",
                                right = "OPP ${teamPts.second} pts · ${seepCardCounts.second} cards"
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(seepFloor) { _, grp ->
                                    val sel = grp.id in seepSelectedFloorIds
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) DeckColors.GoldAccent.copy(alpha = 0.3f) else Color.Black.copy(alpha = 0.35f),
                                        border = BorderStroke(1.5.dp, if (sel) DeckColors.GoldAccent else Color.White.copy(alpha = 0.25f)),
                                        modifier = Modifier.clickable {
                                            seepSelectedFloorIds = if (sel) seepSelectedFloorIds - grp.id else seepSelectedFloorIds + grp.id
                                        }
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(4.dp)) {
                                            OriginalPlayingCardView(card = grp.cards.first(), isPlayable = sel, isCompactTrick = true, cardWidth = feltCardW)
                                            Text(if (grp.isHouse) "H-${grp.value}" else "Val ${grp.value}", color = DeckColors.GoldAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                            if (activeSeat == 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        enabled = selectedIndices.size == 1 && seepSelectedFloorIds.isNotEmpty(),
                                        onClick = {
                                            val handIdx = selectedIndices.first()
                                            val c = playerHand[handIdx]
                                            val tv = NewGamesEngines.seepValue(c.rank)
                                            val targets = seepFloor.filter { it.id in seepSelectedFloorIds }
                                            if (targets.all { it.value == tv } || targets.sumOf { it.value } == tv) {
                                                val nextF = seepFloor.filterNot { it.id in seepSelectedFloorIds }
                                                val sweep = if (nextF.isEmpty()) 50 else 0
                                                val nextSweeps = if (sweep > 0) seepSweeps + 1 else seepSweeps
                                                seepSweeps = nextSweeps
                                                val captured = targets.flatMap { it.cards } + c
                                                val pts = captured.sumOf { NewGamesEngines.seepPoints(it) } + sweep
                                                val nextPts = (teamPts.first + pts) to teamPts.second
                                                val nextCnt = (seepCardCounts.first + captured.size) to seepCardCounts.second
                                                val nextHands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx != handIdx } else h }
                                                cardFlights.launchSeatPlay(0, "center", card = c, cardWidthDp = flightCardW)
                                                teamPts = nextPts
                                                seepCardCounts = nextCnt
                                                lastSeepCapturer = 0
                                                seepFloor = nextF
                                                hands = nextHands
                                                selectedIndices = emptySet(); seepSelectedFloorIds = emptySet()
                                                if (!finishSeepIfDone(nextHands, nextF, nextPts, nextCnt, 0, nextSweeps)) {
                                                    activeSeat = 1 % seatCount
                                                }
                                            } else {
                                                banner = "Sum must equal ${tv}!"
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                    ) { Text("Capture", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    OutlinedButton(
                                        enabled = selectedIndices.size == 1,
                                        onClick = {
                                            val handIdx = selectedIndices.first()
                                            val c = playerHand[handIdx]
                                            val nextF = seepFloor + SeepFloorPile("fl-${System.nanoTime()}", listOf(c), NewGamesEngines.seepValue(c.rank))
                                            val nextHands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx != handIdx } else h }
                                            cardFlights.launchSeatPlay(0, "center", card = c, cardWidthDp = flightCardW)
                                            seepFloor = nextF
                                            hands = nextHands
                                            selectedIndices = emptySet(); seepSelectedFloorIds = emptySet()
                                            if (!finishSeepIfDone(nextHands, nextF, teamPts, seepCardCounts, lastSeepCapturer, seepSweeps)) {
                                                activeSeat = 1 % seatCount
                                            }
                                        }
                                    ) { Text("Throw", color = Color.White, fontSize = 10.sp) }
                                }
                            }
                        }

                        GameMode.KAALI_TEERI, GameMode.BID_WHIST, GameMode.MINI_BRIDGE -> {
                            if (phase == "setup") {
                                val bwDirLabel = when (bwDirection) {
                                    "uptown" -> "Uptown"
                                    "downtown" -> "Downtown"
                                    else -> "No Trump"
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp)) {
                                    SuitRichText(
                                        text = when (gameMode) {
                                            GameMode.KAALI_TEERI -> "Bid $ktBid · Trump ${trumpSuit?.symbol ?: "♠"} · Partner ${ktPartnerRank.label}${ktPartnerSuit.symbol}"
                                            GameMode.BID_WHIST -> "Bid ${6 + bwBid} · $bwDirLabel · Trump ${if (bwDirection == "notrump") "NT" else trumpSuit?.symbol ?: "NT"}"
                                            else -> "Contract ${6 + mbBid} Tricks · Trump ${trumpSuit?.symbol ?: "NT"}"
                                        },
                                        color = DeckColors.GoldAccent,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Suit.entries.forEach { s ->
                                            val sel = trumpSuit == s
                                            OutlinedButton(
                                                onClick = { trumpSuit = s },
                                                border = BorderStroke(1.dp, if (sel) DeckColors.GoldAccent else Color.White.copy(alpha = 0.35f)),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                                modifier = Modifier.height(27.dp)
                                            ) {
                                                SuitRichText(s.symbol, color = if (sel) DeckColors.GoldAccent else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (gameMode == GameMode.KAALI_TEERI) {
                                            listOf(150, 170, 200).forEach { b ->
                                                val sel = ktBid == b
                                                OutlinedButton(
                                                    onClick = { ktBid = b },
                                                    border = BorderStroke(1.dp, if (sel) DeckColors.GoldAccent else Color.White.copy(alpha = 0.35f)),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                                    modifier = Modifier.height(27.dp)
                                                ) {
                                                    Text("$b", color = if (sel) DeckColors.GoldAccent else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        } else if (gameMode == GameMode.BID_WHIST) {
                                            listOf("uptown" to "Uptown", "downtown" to "Downtown", "notrump" to "No Trump").forEach { (dir, label) ->
                                                val sel = bwDirection == dir
                                                OutlinedButton(
                                                    onClick = { bwDirection = dir },
                                                    border = BorderStroke(1.dp, if (sel) DeckColors.GoldAccent else Color.White.copy(alpha = 0.35f)),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                                    modifier = Modifier.height(27.dp)
                                                ) {
                                                    Text(label, color = if (sel) DeckColors.GoldAccent else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                                }
                                            }
                                        }
                                    }
                                    if (gameMode == GameMode.KAALI_TEERI) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Partner:", color = Color.White.copy(alpha = 0.8f), fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                                            listOf(Rank.ACE, Rank.KING, Rank.QUEEN, Rank.THREE).forEach { r ->
                                                val sel = ktPartnerRank == r
                                                OutlinedButton(
                                                    onClick = { ktPartnerRank = r },
                                                    border = BorderStroke(1.dp, if (sel) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.3f)),
                                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 1.dp),
                                                    modifier = Modifier.height(25.dp)
                                                ) {
                                                    Text(r.label, color = if (sel) DeckColors.EmeraldHighlight else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            Suit.entries.forEach { s ->
                                                val sel = ktPartnerSuit == s
                                                OutlinedButton(
                                                    onClick = { ktPartnerSuit = s },
                                                    border = BorderStroke(1.dp, if (sel) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.3f)),
                                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 1.dp),
                                                    modifier = Modifier.height(25.dp)
                                                ) {
                                                    SuitRichText(s.symbol, color = if (sel) DeckColors.EmeraldHighlight else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (gameMode == GameMode.BID_WHIST) {
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h + bwKitty else h }
                                                phase = "kitty"
                                                banner = "Select 4 discards in hand to bury Kitty"
                                            } else {
                                                phase = "play"
                                                activeSeat = if (gameMode == GameMode.MINI_BRIDGE) 1 else 0
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) { Text(if (gameMode == GameMode.BID_WHIST) "Claim 4-Card Kitty" else "Lock Contract & Play", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold) }
                                }
                            } else if (phase == "kitty") {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Tap 4 cards below to bury (${selectedIndices.size}/4)", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Button(
                                        enabled = selectedIndices.size == 4,
                                        onClick = {
                                            hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx !in selectedIndices } else h }
                                            selectedIndices = emptySet(); phase = "play"; activeSeat = 0
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) { Text("Bury 4 Cards & Lead", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold) }
                                }
                            } else if (useCompassArena) {
                                val trickSeatsTotal = if (gameMode == GameMode.KAALI_TEERI) seatCount else 4
                                val ktSpadeTag = ktSpadeThreeSeat?.let { "3♠: ${seatLabelFor(it)}" } ?: "3♠ Live"
                                val ktPartnerTag = ktPartnerSeat?.let { seatLabelFor(it) } ?: "Call ${ktPartnerRank.label}${ktPartnerSuit.symbol}"
                                val stripLeft = when (gameMode) {
                                    GameMode.KAALI_TEERI -> "BID ${teamPts.first}/$ktBid pts"
                                    else -> "US ${tricksWon[0] + tricksWon[2]} tricks"
                                }
                                val stripCenter = when (gameMode) {
                                    GameMode.KAALI_TEERI -> "Trump ${trumpSuit?.symbol ?: "♠"} · $ktSpadeTag · $ktPartnerTag"
                                    GameMode.BID_WHIST -> "Goal ${6 + bwBid} · ${if (bwDirection == "notrump") "NT" else trumpSuit?.symbol ?: "NT"}"
                                    else -> "Goal ${6 + mbBid} · ${trumpSuit?.symbol ?: "NT"}"
                                }
                                val stripRight = when (gameMode) {
                                    GameMode.KAALI_TEERI -> "DEF ${teamPts.second} pts"
                                    else -> "OPP ${tricksWon[1] + tricksWon[3]} tricks"
                                }
                                Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                                    FeltScoreStrip(left = stripLeft, center = stripCenter, right = stripRight, modifier = Modifier.padding(bottom = 2.dp))
                                    CompassTrickArena(
                                        plays = currentTrick.map { it.seatIndex to it.card },
                                        totalPlayers = trickSeatsTotal,
                                        isLandscape = isLandscape,
                                        seatLabel = { seatLabelFor(it) },
                                        winningSeat = trickHoldWinSeat,
                                        emptyPrompt = if (activeSeat == 0) "Tap a card to lead" else "Waiting for ${seatLabelFor(activeSeat)}...",
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltScoreStrip(
                                        left = "US ${tricksWon[0] + tricksWon[2]} tricks",
                                        center = "Goal ${6 + mbBid} · ${trumpSuit?.symbol ?: "NT"}",
                                        right = "OPP ${tricksWon[1] + tricksWon[3]} tricks"
                                    )
                                    if (gameMode == GameMode.MINI_BRIDGE && mbDummyOpen) {
                                        val dummy = hands.getOrElse(2) { emptyList() }
                                        Text("Dummy North (${dummy.size})${if (activeSeat == 2) " — Tap Dummy Card!" else ""}", color = DeckColors.EmeraldHighlight, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                            val dummyCardW = if (isLandscape) 32.dp else 44.dp
                                            val dummyGap = adaptiveHandCardSpacing(maxWidth, dummyCardW, dummy.size, preferredGap = 3.dp, minGap = (-6).dp)
                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(dummyGap)) {
                                                itemsIndexed(dummy) { _, c ->
                                                    val lead = currentTrick.firstOrNull()?.card?.suit
                                                    val legal = activeSeat == 2 && trickHoldWinSeat == null && currentTrick.size < 4 && c in botEngine.legalTrickCards(dummy, lead)
                                                    Box(modifier = Modifier.clickable(enabled = legal) {
                                                        hands = hands.mapIndexed { i, h -> if (i == 2) h - c else h }
                                                        currentTrick = currentTrick + TrickPlay(2, c)
                                                        playedIds = playedIds + c.id
                                                        activeSeat = 3
                                                    }) {
                                                        OriginalPlayingCardView(card = c, isPlayable = legal, isCompactTrick = true, cardWidth = dummyCardW)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    val trickSeatsTotal = if (gameMode == GameMode.KAALI_TEERI) seatCount else 4
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp)
                                    ) {
                                        currentTrick.forEachIndexed { idx, p ->
                                            val (dx, dy) = directionalEntryOffset(p.seatIndex, trickSeatsTotal)
                                            val isWin = trickHoldWinSeat == p.seatIndex
                                            val isLast = idx == currentTrick.lastIndex
                                            SmoothTrickCard(
                                                card = p.card,
                                                isCompactTrick = true,
                                                seatLabel = seatLabelFor(p.seatIndex),
                                                entryOffsetX = dx,
                                                entryOffsetY = dy,
                                                isLatest = isLast || isWin,
                                                cardWidth = if (isLandscape) 34.dp else 46.dp,
                                                badgeLabel = if (isWin) "WIN" else if (isLast) "NEW" else null
                                            )
                                        }
                                        if (currentTrick.isEmpty()) Text(if (activeSeat == 0 || activeSeat == 2) "Your lead" else "Waiting for ${seatLabelFor(activeSeat)}...", color = Color.White.copy(alpha = 0.7f), fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }

                        GameMode.PALACE -> {
                            val onPalacePickUp: () -> Unit = {
                                if (activeSeat == 0 && centerPile.isNotEmpty()) {
                                    hands = hands.mapIndexed { i, h -> if (i == 0) h + centerPile else h }
                                    centerPile = emptyList(); palLastSeat = null; activeSeat = 1 % seatCount
                                    banner = "Picked up the pile!"
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                AnimatedStockPile(count = stockPile.size, cardBack = saveState.cardBack, cardWidth = feltCardW)
                                val topCenterCard = centerPile.lastOrNull()
                                if (topCenterCard != null) {
                                    val (px, py) = directionalEntryOffset(palLastSeat ?: 0, seatCount)
                                    Box(modifier = Modifier.clickable(enabled = activeSeat == 0, onClick = onPalacePickUp)) {
                                        SmoothTrickCard(
                                            card = topCenterCard,
                                            isCompactTrick = true,
                                            seatLabel = palLastSeat?.let { seatLabelFor(it) },
                                            entryOffsetX = px,
                                            entryOffsetY = py,
                                            isLatest = palLastSeat != null,
                                            cardWidth = feltCardW,
                                            modifier = Modifier.cardFlightAnchor("discard")
                                        )
                                    }
                                } else {
                                    Text("Empty Pile", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, modifier = Modifier.cardFlightAnchor("discard"))
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (palUp.firstOrNull().orEmpty().isNotEmpty()) "Armor:" else "Blind:", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
                                val myUp = palUp.firstOrNull().orEmpty()
                                val myBlind = palBlind.firstOrNull().orEmpty()
                                if (myUp.isNotEmpty()) {
                                    myUp.forEach { c ->
                                        val open = activeSeat == 0 && playerHand.isEmpty() && stockPile.isEmpty()
                                        Box(modifier = Modifier.clickable(enabled = open) {
                                            if (NewGamesEngines.isPalaceLegal(c, centerPile)) {
                                                cardFlights.launchSeatPlay(0, "discard", card = c, cardWidthDp = flightCardW)
                                                centerPile = if (c.rank == Rank.TEN) emptyList() else centerPile + c
                                                palLastSeat = if (c.rank == Rank.TEN) null else 0
                                                val nextUp = myUp - c
                                                palUp = palUp.mapIndexed { i, u -> if (i == 0) nextUp else u }
                                                if (nextUp.isEmpty() && palBlind[0].isEmpty()) {
                                                    finishMatch(true, "Palace Cleared!")
                                                } else {
                                                    activeSeat = (if (c.rank == Rank.TEN) 0 else if (c.rank == Rank.EIGHT) 2 else 1) % seatCount
                                                }
                                            } else {
                                                banner = "Need ≥ ${centerPile.lastOrNull()?.rank?.label ?: ""} (or 2/10), or tap Pick Up!"
                                            }
                                        }) { OriginalPlayingCardView(card = c, isPlayable = open, isCompactTrick = true) }
                                    }
                                } else {
                                    myBlind.forEach { c ->
                                        val openBlind = activeSeat == 0 && playerHand.isEmpty() && stockPile.isEmpty() && myUp.isEmpty()
                                        Box(modifier = Modifier.clickable(enabled = openBlind) {
                                            val nextBlind = myBlind - c
                                            palBlind = palBlind.mapIndexed { i, b -> if (i == 0) nextBlind else b }
                                            cardFlights.launchSeatPlay(0, "discard", card = c, cardWidthDp = flightCardW)
                                            if (NewGamesEngines.isPalaceLegal(c, centerPile)) {
                                                centerPile = if (c.rank == Rank.TEN) emptyList() else centerPile + c
                                                palLastSeat = if (c.rank == Rank.TEN) null else 0
                                                if (nextBlind.isEmpty()) {
                                                    finishMatch(true, "Palace Cleared!")
                                                } else {
                                                    activeSeat = (if (c.rank == Rank.TEN) 0 else if (c.rank == Rank.EIGHT) 2 else 1) % seatCount
                                                }
                                            } else {
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h + centerPile + c else h }
                                                centerPile = emptyList()
                                                palLastSeat = null
                                                banner = "Blind ${c.rank.label}${c.suit.symbol} didn't beat pile — picked up!"
                                                activeSeat = 1 % seatCount
                                            }
                                        }) { FaceDownCardView(isSmall = true, cardBack = saveState.cardBack) }
                                    }
                                }
                                if (activeSeat == 0 && centerPile.isNotEmpty()) {
                                    OutlinedButton(onClick = onPalacePickUp) { Text("Pick Up (${centerPile.size})", color = Color.White, fontSize = 10.sp) }
                                }
                            }
                            }
                        }

                        GameMode.BIG_TWO -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 3.dp else 8.dp),
                            modifier = Modifier.padding(vertical = if (isLandscape) 2.dp else 4.dp)
                        ) {
                            val activeBt = btTablePlay
                            val btCardW = if (isLandscape) 34.dp else feltCardW
                            if (activeBt != null) {
                                Text(
                                    "Played by ${seatLabelFor(activeBt.first)} · ${activeBt.third.label}",
                                    color = DeckColors.GoldAccent,
                                    fontSize = if (isLandscape) 9.5.sp else 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(top = if (isLandscape) 2.dp else 6.dp)
                            ) {
                                if (activeBt != null) {
                                    val (bx, by) = directionalEntryOffset(activeBt.first, 4)
                                    activeBt.second.forEachIndexed { idx, cardItem ->
                                        SmoothTrickCard(
                                            card = cardItem,
                                            isCompactTrick = true,
                                            seatLabel = if (idx == activeBt.second.lastIndex) seatLabelFor(activeBt.first) else null,
                                            entryOffsetX = bx,
                                            entryOffsetY = by,
                                            isLatest = idx == activeBt.second.lastIndex,
                                            cardWidth = btCardW
                                        )
                                    }
                                } else {
                                    Text("Open Table · Play 1–5 Cards", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                }
                            }
                            if (activeSeat == 0) {
                                val btnHeight = if (isLandscape) 30.dp else 36.dp
                                val btnPad = PaddingValues(horizontal = 14.dp, vertical = 2.dp)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = selectedIndices.isNotEmpty(),
                                        onClick = {
                                            val picked = selectedIndices.sorted().map { playerHand[it] }
                                            val combo = NewGamesEngines.evaluateBigTwo(picked)
                                            val mustThreeD = !btFirstPlayDone && playerHand.any { it.suit == Suit.DIAMONDS && it.rank == Rank.THREE }
                                            if (mustThreeD && picked.none { it.suit == Suit.DIAMONDS && it.rank == Rank.THREE }) {
                                                heldRule = "Opening play must include 3♦\uFE0E!"
                                            } else if (combo != null && NewGamesEngines.beatsBigTwo(combo, btTablePlay?.third)) {
                                                val nextH = playerHand.filterIndexed { idx, _ -> idx !in selectedIndices }
                                                hands = hands.mapIndexed { i, h -> if (i == 0) nextH else h }
                                                picked.forEachIndexed { idx, c ->
                                                    cardFlights.launch(fromKey = "seat_0", toKey = "center", card = c, startFaceUp = true, endFaceUp = true, delayMs = idx * 45, cardWidthDp = flightCardW)
                                                }
                                                btTablePlay = Triple(0, picked, combo); btFirstPlayDone = true; btPasses = 0; selectedIndices = emptySet()
                                                if (nextH.isEmpty()) finishMatch(true, "Big Two Champion!")
                                                else activeSeat = 1
                                            } else banner = "Invalid or too low combo!"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        contentPadding = btnPad,
                                        modifier = Modifier.height(btnHeight)
                                    ) { Text("Play (${selectedIndices.size})", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    if (btTablePlay != null && btTablePlay?.first != 0) {
                                        OutlinedButton(
                                            onClick = {
                                                selectedIndices = emptySet()
                                                val np = btPasses + 1
                                                if (np >= 3) { activeSeat = btTablePlay!!.first; btTablePlay = null; btPasses = 0 }
                                                else { btPasses = np; activeSeat = 1 }
                                            },
                                            contentPadding = btnPad,
                                            modifier = Modifier.height(btnHeight)
                                        ) { Text("Pass", color = Color.White, fontSize = 11.sp) }
                                    }
                                }
                            }
                        }

                        GameMode.YANIV -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val mySum = playerHand.sumOf { NewGamesEngines.yanivValue(it) }
                            Text("Hand Sum: $mySum pts (≤7 Calls Yaniv!)", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && ynStep == "draw") {
                                    if (stockPile.isEmpty() && centerPile.size > 1) {
                                        stockPile = centerPile.dropLast(1).shuffled()
                                        centerPile = listOf(centerPile.last())
                                    }
                                    val c = stockPile.firstOrNull()
                                    if (c != null) {
                                        stockPile = stockPile.drop(1)
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                        cardFlights.launchDrawToSeat("stock", 0, card = c, cardWidthDp = flightCardW)
                                    }
                                    ynStep = "discard"; activeSeat = 1 % seatCount
                                }) { AnimatedStockPile(count = stockPile.size, cardBack = saveState.cardBack, cardWidth = feltCardW, highlight = activeSeat == 0 && ynStep == "draw") }
                                ynPrevDiscard?.let { prev ->
                                    Box(modifier = Modifier.cardFlightAnchor("discard").clickable(enabled = activeSeat == 0 && ynStep == "draw") {
                                        val rmIdx = centerPile.indexOfLast { it.id == prev.id }
                                        if (rmIdx >= 0) centerPile = centerPile.toMutableList().apply { removeAt(rmIdx) }
                                        ynPrevDiscard = null
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + prev else h }
                                        cardFlights.launchDrawToSeat("discard", 0, card = prev, startFaceUp = true, cardWidthDp = flightCardW)
                                        ynStep = "discard"; activeSeat = 1 % seatCount
                                    }) { OriginalPlayingCardView(card = prev, isPlayable = ynStep == "draw", isCompactTrick = true) }
                                }
                            }
                            if (activeSeat == 0 && ynStep == "discard") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = selectedIndices.isNotEmpty(),
                                        onClick = {
                                            val picked = selectedIndices.sorted().map { playerHand[it] }
                                            if (NewGamesEngines.isValidYanivDiscard(picked)) {
                                                cardFlights.launchSeatPlay(0, "discard", card = picked.last(), cardWidthDp = flightCardW)
                                                ynPrevDiscard = centerPile.lastOrNull()
                                                centerPile = centerPile + picked
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx !in selectedIndices } else h }
                                                selectedIndices = emptySet(); ynStep = "draw"
                                            } else banner = "Pick Single, Set, or 3+ Run"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                    ) { Text("Discard (${selectedIndices.size})", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    if (mySum <= 7) {
                                        Button(onClick = { finishYanivCall(0) }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight)) {
                                            Text("Call YANIV!", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        GameMode.CRIBBAGE -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 7.dp)) {
                            val dealerLabel = if (crbDealerSeat == 0) "Your Crib" else "Rival's Crib"
                            FeltScoreStrip(
                                left = "YOU ${crbScores.first}/121 pts",
                                center = "$dealerLabel · Peg $crbPegSum/31",
                                right = "RIVAL ${crbScores.second}/121 pts"
                            )
                            if (crbPhase != "showdown") {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp)
                                ) {
                                    if (crbPhase == "pegging" && crbStarter != null) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            OriginalPlayingCardView(card = crbStarter!!, isPlayable = false, isCompactTrick = true, cardWidth = if (isLandscape) 34.dp else 42.dp)
                                            Text("Cut", color = DeckColors.GoldAccent, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    centerPile.forEachIndexed { idx, pegged ->
                                        val isLastPeg = idx == centerPile.lastIndex
                                        val (cx, cy) = directionalEntryOffset(crbLastSeat ?: 0, 2)
                                        if (isLastPeg) {
                                            SmoothTrickCard(
                                                card = pegged,
                                                isCompactTrick = true,
                                                cardWidth = feltCardW,
                                                seatLabel = crbLastSeat?.let { "${seatLabelFor(it)} · Latest" },
                                                entryOffsetX = cx,
                                                entryOffsetY = cy,
                                                isLatest = true
                                            )
                                        } else {
                                            OriginalPlayingCardView(card = pegged, isPlayable = true, isCompactTrick = true, cardWidth = feltCardW)
                                        }
                                    }
                                }
                            }
                            if (crbPhase == "crib") {
                                Button(
                                    enabled = selectedIndices.size == 2,
                                    onClick = {
                                        val cribP = selectedIndices.sorted().map { playerHand[it] }
                                        val keepP = playerHand.filterIndexed { idx, _ -> idx !in selectedIndices }
                                        val dropB = hands[1].sortedByDescending { NewGamesEngines.cribPip(it.rank) }.take(2)
                                        val keepB = hands[1] - dropB.toSet()
                                        hands = listOf(keepP, keepB); crbCrib = cribP + dropB; crbSavedHands = keepP to keepB
                                        selectedIndices = emptySet(); crbPhase = "pegging"; activeSeat = 1 - crbDealerSeat
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                ) { Text("Send 2 to Crib (${selectedIndices.size}/2)", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            } else if (crbPhase == "pegging" && activeSeat == 0 && playerHand.all { crbPegSum + NewGamesEngines.cribPip(it.rank) > 31 }) {
                                OutlinedButton(onClick = {
                                    val goS = crbScores.first to (crbScores.second + 1)
                                    crbScores = goS
                                    centerPile = emptyList()
                                    crbPegSum = 0
                                    banner = "Go (+1 to Rival) · Count reset to 0"
                                    if (goS.second >= 121) finishMatch(false, "Rival reached 121 pegs (${goS.first}–${goS.second})")
                                    else activeSeat = 1
                                }) { Text("Say Go", color = Color.White, fontSize = 11.sp) }
                            } else if (crbPhase == "showdown" && crbStarter != null) {
                                val st = crbStarter!!
                                val pPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.first, st)
                                val bPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.second, st)
                                val cPts = NewGamesEngines.scoreCribbageHand(crbCrib, st)
                                val miniW = if (isLandscape) 26.dp else 34.dp
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Starter", color = DeckColors.GoldAccent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                        OriginalPlayingCardView(card = st, isPlayable = false, isCompactTrick = true, cardWidth = miniW)
                                    }
                                    listOf(
                                        Triple("You (+$pPts)", crbSavedHands.first, DeckColors.EmeraldHighlight),
                                        Triple("Rival (+$bPts)", crbSavedHands.second, Color(0xFFFCA5A5)),
                                        Triple("$dealerLabel (+$cPts)", crbCrib, DeckColors.GoldAccent)
                                    ).forEach { (lbl, cards, col) ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(lbl, color = col, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                                cards.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = false, isCompactTrick = true, cardWidth = miniW) }
                                            }
                                        }
                                    }
                                }
                                Button(
                                    onClick = { crbDealerSeat = 1 - crbDealerSeat; dealEpoch += 1 },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Next Cribbage Hand", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        GameMode.THOSO -> Column(
                            modifier = if (thosoPhase == "bhabhi") Modifier.fillMaxSize() else Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val canFlipOpt = thosoPhase == "draft" && thosoDrawn == null && !thosoChain && stockPile.size == (if (seatCount <= 4) 52 else 104)
                            if (thosoPhase == "draft") {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        enabled = canFlipOpt,
                                        onClick = {
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            thosoOption2 = false
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Text("Opt 1 (+1·A→K/2)", color = if (!thosoOption2) DeckColors.GoldAccent else Color.White, fontSize = 10.sp)
                                    }
                                    OutlinedButton(
                                        enabled = canFlipOpt,
                                        onClick = {
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            thosoOption2 = true
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Text("Opt 2 (±1·A↔K/2)", color = if (thosoOption2) DeckColors.GoldAccent else Color.White, fontSize = 10.sp)
                                    }
                                }
                            }
                            if (thosoPhase == "draft") {
                                val passCard = thosoDrawn ?: if (thosoChain) thosoStacks[0].lastOrNull() else null
                                val thosoCardW = if (isLandscape) 40.dp else 48.dp
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    (1 until seatCount).forEach { seat ->
                                        val st = thosoStacks.getOrElse(seat) { emptyList() }
                                        val top = st.lastOrNull()
                                        val isMatch = passCard != null && top != null && NewGamesEngines.canStackThoso(passCard, top, thosoOption2)
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isMatch) Color(0xFF065F46) else Color.Black.copy(alpha = 0.35f),
                                            border = BorderStroke(1.5.dp, if (isMatch) DeckColors.GoldAccent else Color.White.copy(alpha = 0.15f)),
                                            modifier = Modifier.clickable(enabled = isMatch) {
                                                val cardToPass = passCard ?: return@clickable
                                                CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val nextStacks = thosoStacks.map { it.toMutableList() }
                                                if (thosoDrawn != null) {
                                                    nextStacks[seat].add(cardToPass)
                                                    thosoDrawn = null
                                                } else if (nextStacks[0].isNotEmpty()) {
                                                    nextStacks[0].removeAt(nextStacks[0].lastIndex)
                                                    nextStacks[seat].add(cardToPass)
                                                }
                                                thosoStacks = nextStacks
                                                val nextTop = nextStacks[0].lastOrNull()
                                                val moreChain = nextTop != null && (1 until seatCount).any { s ->
                                                    nextStacks[s].isNotEmpty() && NewGamesEngines.canStackThoso(nextTop, nextStacks[s].last(), thosoOption2)
                                                }
                                                if (moreChain) {
                                                    thosoChain = true
                                                    banner = "Chain! Pass your top ${nextTop.rank.label}${nextTop.suit.symbol} or End Turn"
                                                } else {
                                                    thosoChain = false
                                                    banner = "You passed ${cardToPass.rank.label}${cardToPass.suit.symbol} to ${seatLabelFor(seat)}"
                                                    if (stockPile.isEmpty()) enterThosoPhase2(nextStacks) else activeSeat = 1 % seatCount
                                                }
                                            }
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(5.dp)) {
                                                Text("${seatLabelFor(seat)} (${st.size})", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                if (top != null) OriginalPlayingCardView(card = top, isPlayable = isMatch, isCompactTrick = true, cardWidth = thosoCardW)
                                                else Text("Empty", color = Color.White.copy(alpha = 0.5f), fontSize = 9.sp)
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && thosoDrawn == null && !thosoChain && stockPile.isNotEmpty()) {
                                        val c = stockPile.first()
                                        stockPile = stockPile.drop(1)
                                        val anyMatch = (1 until seatCount).any { s ->
                                            thosoStacks[s].isNotEmpty() && NewGamesEngines.canStackThoso(c, thosoStacks[s].last(), thosoOption2)
                                        }
                                        if (!anyMatch) {
                                            CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                            val nextStacks = thosoStacks.mapIndexed { i, st -> if (i == 0) st + c else st }
                                            thosoStacks = nextStacks
                                            banner = "You drew ${c.rank.label}${c.suit.symbol} -> kept on your stack"
                                            if (stockPile.isEmpty()) enterThosoPhase2(nextStacks) else activeSeat = 1 % seatCount
                                        } else {
                                            CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                            thosoDrawn = c
                                            banner = "Drew ${c.rank.label}${c.suit.symbol} · Tap matching Seat above!"
                                        }
                                    }) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = thosoCardW)
                                            Text("Deck ${stockPile.size}", color = DeckColors.GoldAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    thosoDrawn?.let { dc -> OriginalPlayingCardView(card = dc, isPlayable = true, isCompactTrick = true, cardWidth = thosoCardW) }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Your Stack (${thosoStacks.firstOrNull()?.size ?: 0})", color = Color.White, fontSize = 9.sp)
                                        thosoStacks.firstOrNull()?.lastOrNull()?.let { OriginalPlayingCardView(card = it, isPlayable = thosoChain, isCompactTrick = true, cardWidth = thosoCardW) }
                                    }
                                    if (thosoChain) {
                                        OutlinedButton(onClick = {
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            thosoChain = false
                                            banner = "Ended chain turn"
                                            if (stockPile.isEmpty()) enterThosoPhase2(thosoStacks) else activeSeat = 1 % seatCount
                                        }) { Text("End Turn", color = Color.White, fontSize = 10.sp) }
                                    }
                                }
                            } else {
                                val thosoPendingSnap = thosoPending
                                val mustLeadAceNow = thosoOpeningTrick && currentTrick.isEmpty() &&
                                    playerHand.any { it.suit == Suit.SPADES && it.rank == Rank.ACE }
                                val leadPrompt = when {
                                    activeSeat == 0 && mustLeadAceNow -> "Your lead — Play ♠A first"
                                    activeSeat == 0 -> "Your lead — Tap or Slide Up"
                                    else -> "${seatLabelFor(activeSeat)} leads..."
                                }
                                FeltScoreStrip(
                                    left = "YOU ${hands.firstOrNull()?.size ?: 0} cards",
                                    center = "Safe ${thosoOut.size}/$seatCount",
                                    right = "Active ${hands.count { it.isNotEmpty() }}"
                                )
                                CompassTrickArena(
                                    plays = currentTrick.map { it.seatIndex to it.card },
                                    totalPlayers = seatCount,
                                    isLandscape = isLandscape,
                                    seatLabel = { seatLabelFor(it) },
                                    winningSeat = if (thosoPendingSnap?.isThoso == false) thosoPendingSnap.pickupSeat else null,
                                    pickupSeat = if (thosoPendingSnap?.isThoso == true) thosoPendingSnap.pickupSeat else null,
                                    emptyPrompt = leadPrompt,
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )
                            }
                        }

                        else -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .tableJuiceAnchor(juice, "arena")
                                .tableJuiceShake(juice)
                        ) {
                            val isCanastaMode = gameMode == GameMode.CANASTA
                            val usMelds = rmMelds.filter { it.owner % 2 == 0 }
                            val oppMelds = rmMelds.filter { it.owner % 2 == 1 }
                            if (isCanastaMode) {
                                fun teamLivePts(list: List<RummyMeldGroup>): Int = list.sumOf { m ->
                                    val cPts = m.cards.sumOf { NewGamesEngines.canastaCardPoints(it) }
                                    val bonus = when {
                                        m.cards.size >= 7 && m.cards.none { it.rank == Rank.TWO } -> 500
                                        m.cards.size >= 7 -> 300
                                        else -> 0
                                    }
                                    cPts + bonus
                                }
                                FeltScoreStrip(
                                    left = "US ${teamLivePts(usMelds)} pts · ${usMelds.size} melds",
                                    center = "Stock ${stockPile.size}",
                                    right = "OPP ${teamLivePts(oppMelds)} pts · ${oppMelds.size} melds"
                                )
                            } else {
                                val myDw = playerHand.sumOf { RummySheddingEngine.cardDeadwoodPoints(it, null) }
                                FeltScoreStrip(
                                    left = "Deadwood $myDw pts",
                                    center = "Melds ${rmMelds.size}",
                                    right = "Stock ${stockPile.size}"
                                )
                            }
                            val topDiscardCard = centerPile.lastOrNull()
                            val isPileFrozen = isCanastaMode && NewGamesEngines.canastaIsFrozen(centerPile)
                            val canTakeCanastaPile = isCanastaMode && topDiscardCard != null &&
                                NewGamesEngines.canPickCanastaDiscard(playerHand, topDiscardCard, centerPile, usMelds)
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && rmStep == "draw") {
                                        if (stockPile.isEmpty() && centerPile.size > 1) {
                                            stockPile = centerPile.dropLast(1).shuffled()
                                            centerPile = listOf(centerPile.last())
                                        }
                                        val c = stockPile.firstOrNull()
                                        if (c != null) {
                                            stockPile = stockPile.drop(1)
                                            hands = hands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                            cardFlights.launchDrawToSeat("stock", 0, card = c, cardWidthDp = flightCardW)
                                            banner = "Drew ${c.rank.label}${c.suit.symbol} — Meld 3+ matching ranks or Discard 1."
                                        }
                                        rmStep = "act"
                                    }) { AnimatedStockPile(count = stockPile.size, cardBack = saveState.cardBack, cardWidth = feltCardW, highlight = activeSeat == 0 && rmStep == "draw") }
                                    AnimatedPileCountText(
                                        text = if (activeSeat == 0 && rmStep == "draw") "DRAW (${stockPile.size})" else "Stock (${stockPile.size})",
                                        color = if (activeSeat == 0 && rmStep == "draw") DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.72f)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && ((rmStep == "draw" && centerPile.isNotEmpty()) || rmStep == "act")) {
                                        if (rmStep == "act") {
                                            if (selectedIndices.size == 1) {
                                                val dropIdx = selectedIndices.first()
                                                val drop = playerHand.getOrNull(dropIdx) ?: return@clickable
                                                val nextH = playerHand.filterIndexed { idx, _ -> idx != dropIdx }
                                                val nextHands = hands.mapIndexed { i, h -> if (i == 0) nextH else h }
                                                cardFlights.launchSeatPlay(0, "discard", card = drop, cardWidthDp = flightCardW)
                                                centerPile = centerPile + drop
                                                rmLastSeat = 0
                                                hands = nextHands
                                                selectedIndices = emptySet(); rmStep = "draw"
                                                if (nextH.isEmpty()) finishRummyCanastaRound(nextHands)
                                                else activeSeat = 1 % seatCount
                                            } else {
                                                banner = "Select 1 card to discard, or drag a card up!"
                                            }
                                            return@clickable
                                        }
                                        val top = centerPile.lastOrNull() ?: return@clickable
                                        if (isCanastaMode && !canTakeCanastaPile) {
                                            CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                            banner = when {
                                                top.rank == Rank.TWO || top.rank == Rank.THREE ->
                                                    "Cannot pick up a ${top.rank.label} from the discard pile — draw from Stock!"
                                                isPileFrozen ->
                                                    "Pile is FROZEN by a wild 2! Need 2 natural ${top.rank.label}s to take all ${centerPile.size}."
                                                else ->
                                                    "Need 2+ ${top.rank.label}s (or a pair + wild 2 / team meld) to take all ${centerPile.size}!"
                                            }
                                            return@clickable
                                        }
                                        val take = if (isCanastaMode) centerPile else listOf(top)
                                        val tookCount = take.size
                                        centerPile = if (isCanastaMode) emptyList() else centerPile.dropLast(1)
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + take else h }
                                        cardFlights.launchDrawToSeat("discard", 0, card = top, startFaceUp = true, cardWidthDp = flightCardW)
                                        if (isCanastaMode) {
                                            banner = "Took entire pile ($tookCount cards)! Now meld ${top.rank.label}s & build 7-card Canastas."
                                        }
                                        rmStep = "act"
                                    }) {
                                        AnimatedDiscardPile(
                                            topCard = topDiscardCard,
                                            underCard = centerPile.getOrNull(centerPile.lastIndex - 1),
                                            pileSize = centerPile.size,
                                            cardBack = saveState.cardBack,
                                            cardWidth = feltCardW,
                                            highlightColor = when {
                                                activeSeat == 0 && rmStep == "act" -> DeckColors.GoldAccent
                                                activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() && (!isCanastaMode || canTakeCanastaPile) -> DeckColors.EmeraldHighlight
                                                activeSeat == 0 && rmStep == "draw" && isPileFrozen -> Color(0xFFFB7185)
                                                else -> null
                                            }
                                        )
                                    }
                                    val discardLabel = when {
                                        activeSeat == 0 && rmStep == "act" -> "DISCARD ↑"
                                        isCanastaMode && activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() && isPileFrozen && canTakeCanastaPile -> "TAKE ALL (${centerPile.size})*"
                                        isCanastaMode && activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() && canTakeCanastaPile -> "TAKE ALL (${centerPile.size})"
                                        isCanastaMode && activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() && isPileFrozen -> "FROZEN (${centerPile.size})"
                                        isCanastaMode && activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() -> "NEED MELD (${centerPile.size})"
                                        centerPile.isNotEmpty() -> "Discard (${centerPile.size})"
                                        else -> "Discard"
                                    }
                                    val discardLabelColor = when {
                                        activeSeat == 0 && rmStep == "act" -> DeckColors.GoldAccent
                                        isCanastaMode && activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() && canTakeCanastaPile -> DeckColors.EmeraldHighlight
                                        isCanastaMode && activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() && isPileFrozen -> Color(0xFFFB7185)
                                        activeSeat == 0 && rmStep == "draw" && centerPile.isNotEmpty() && !isCanastaMode -> DeckColors.EmeraldHighlight
                                        else -> Color.White.copy(alpha = 0.72f)
                                    }
                                    AnimatedPileCountText(text = discardLabel, color = discardLabelColor)
                                }
                            }
                            if (isCanastaMode && rmMelds.isNotEmpty()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 8.dp)
                                ) {
                                    (usMelds + oppMelds).forEach { mg ->
                                        val isUs = mg.owner % 2 == 0
                                        val mRank = NewGamesEngines.canastaMeldRank(mg)
                                        val isCan = mg.cards.size >= 7
                                        val isNat = isCan && mg.cards.none { it.rank == Rank.TWO }
                                        val canExtend = isUs && activeSeat == 0 && rmStep == "act" &&
                                            mRank != null && playerHand.any { it.rank == mRank } &&
                                            playerHand.size > playerHand.count { it.rank == mRank }
                                        val chipBorder = when {
                                            canExtend -> DeckColors.GoldAccent
                                            isUs -> DeckColors.EmeraldHighlight.copy(alpha = 0.75f)
                                            else -> Color(0xFFFB7185).copy(alpha = 0.65f)
                                        }
                                        val suffix = if (isNat) "★" else if (isCan) "*" else ""
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isUs) Color(0xFF0A2E21).copy(alpha = 0.9f) else Color(0xFF3A121C).copy(alpha = 0.9f),
                                            border = BorderStroke(if (canExtend) 1.3.dp else 0.8.dp, chipBorder),
                                            modifier = Modifier.clickable(enabled = canExtend) {
                                                val matchCards = playerHand.filter { it.rank == mRank }
                                                val meldIdx = rmMelds.indexOfFirst { it === mg }
                                                if (meldIdx >= 0 && matchCards.isNotEmpty()) {
                                                    val merged = mg.cards + matchCards
                                                    val wasCan = mg.cards.size >= 7
                                                    val nowCan = merged.size >= 7
                                                    val nowNat = nowCan && merged.none { it.rank == Rank.TWO }
                                                    val newLbl = if (nowNat) "Natural Canasta" else if (nowCan) "Canasta" else "Meld"
                                                    rmMelds = rmMelds.mapIndexed { i, m -> if (i == meldIdx) m.copy(cards = merged, label = newLbl) else m }
                                                    hands = hands.mapIndexed { i, h -> if (i == 0) h.filterNot { it.rank == mRank } else h }
                                                    selectedIndices = emptySet()
                                                    banner = "Added ${matchCards.size}×${mRank?.label} to team meld (${merged.size} total)!"
                                                    if (!wasCan && nowCan) {
                                                        juice.trigger(
                                                            ribbon = if (nowNat) "NATURAL!" else "CANASTA!",
                                                            badge = if (nowNat) "500" else "300",
                                                            actor = "YOUR TEAM",
                                                            points = if (nowNat) 500 else 300,
                                                            accent = DeckColors.GoldAccent,
                                                            isPlayer = true,
                                                            tier = JuiceTier.SLAM,
                                                            fromKey = "arena",
                                                            toKey = "seat_0",
                                                            soundEnabled = saveState.soundEnabled,
                                                            pillTextOverride = if (nowNat) "+500" else "+300"
                                                        )
                                                    } else {
                                                        CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                                    }
                                                }
                                            }
                                        ) {
                                            Text(
                                                text = "${if (isUs) "US" else "OPP"} ${mRank?.label ?: "?"}×${mg.cards.size}$suffix${if (canExtend) " +" else ""}",
                                                color = if (isCan) DeckColors.GoldAccent else Color.White,
                                                fontSize = 8.8.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (activeSeat == 0 && rmStep == "act") {
                                val selectedCards = selectedIndices.sorted().mapNotNull { playerHand.getOrNull(it) }
                                val extendTargetIdx = if (isCanastaMode && selectedCards.isNotEmpty() && selectedCards.all { it.rank != Rank.TWO && it.rank != Rank.THREE } && selectedCards.map { it.rank }.distinct().size == 1) {
                                    rmMelds.indexOfFirst { it.owner % 2 == 0 && NewGamesEngines.canastaMeldRank(it) == selectedCards[0].rank }
                                } else -1
                                val canMeldBtn = selectedIndices.size >= 3 || extendTargetIdx >= 0
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = canMeldBtn,
                                        onClick = {
                                            val picked = selectedIndices.sorted().map { playerHand[it] }
                                            if (extendTargetIdx >= 0) {
                                                val mg = rmMelds[extendTargetIdx]
                                                val merged = mg.cards + picked
                                                val wasCan = mg.cards.size >= 7
                                                val isCanasta = merged.size >= 7
                                                val isNatural = isCanasta && merged.none { it.rank == Rank.TWO }
                                                rmMelds = rmMelds.mapIndexed { i, m ->
                                                    if (i == extendTargetIdx) m.copy(
                                                        cards = merged,
                                                        label = if (isNatural) "Natural Canasta" else if (isCanasta) "Canasta" else "Meld"
                                                    ) else m
                                                }
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx !in selectedIndices } else h }
                                                selectedIndices = emptySet()
                                                val addPts = picked.sumOf { NewGamesEngines.canastaCardPoints(it) } + (if (!wasCan && isNatural) 500 else if (!wasCan && isCanasta) 300 else 0)
                                                juice.trigger(
                                                    ribbon = if (!wasCan && isNatural) "NATURAL!" else if (!wasCan && isCanasta) "CANASTA!" else "EXTENDED!",
                                                    badge = if (!wasCan && isNatural) "500" else if (!wasCan && isCanasta) "300" else null,
                                                    actor = "YOU",
                                                    points = addPts.coerceAtLeast(1),
                                                    accent = if (!wasCan && isCanasta) DeckColors.GoldAccent else Color(0xFF34D399),
                                                    isPlayer = true,
                                                    tier = if (!wasCan && isCanasta) JuiceTier.SLAM else JuiceTier.LIGHT,
                                                    fromKey = "arena",
                                                    toKey = "seat_0",
                                                    soundEnabled = saveState.soundEnabled,
                                                    pillTextOverride = "+$addPts PT"
                                                )
                                                return@Button
                                            }
                                            val ok = if (isCanastaMode) NewGamesEngines.isValidCanastaMeld(picked) else NewGamesEngines.isValidRummyMeld(picked, 3)
                                            if (ok) {
                                                val isCanasta = isCanastaMode && picked.size >= 7
                                                val isNatural = isCanasta && picked.none { it.rank == Rank.TWO }
                                                rmMelds = rmMelds + RummyMeldGroup(0, picked, if (isNatural) "Natural Canasta" else if (isCanasta) "Canasta" else "Meld")
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx !in selectedIndices } else h }
                                                selectedIndices = emptySet()
                                                val meldPts = if (isCanastaMode) {
                                                    picked.sumOf { NewGamesEngines.canastaCardPoints(it) } + (if (isNatural) 500 else if (isCanasta) 300 else 0)
                                                } else picked.size * 10
                                                juice.trigger(
                                                    ribbon = when {
                                                        isNatural -> "NATURAL!"
                                                        isCanasta -> "CANASTA!"
                                                        else -> "MELD!"
                                                    },
                                                    badge = if (isNatural) "500" else if (isCanasta) "300" else null,
                                                    actor = "YOU",
                                                    points = meldPts.coerceAtLeast(1),
                                                    accent = if (isCanasta) DeckColors.GoldAccent else Color(0xFF34D399),
                                                    isPlayer = true,
                                                    tier = if (isCanasta) JuiceTier.SLAM else JuiceTier.MEDIUM,
                                                    fromKey = "arena",
                                                    toKey = "seat_0",
                                                    soundEnabled = saveState.soundEnabled,
                                                    pillTextOverride = if (isCanastaMode) "+$meldPts PT" else "${picked.size} CARDS"
                                                )
                                            } else {
                                                CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                                banner = "Invalid meld combination!"
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight)
                                    ) {
                                        Text(
                                            if (extendTargetIdx >= 0) "Add to Meld (${selectedIndices.size})" else "Meld (${selectedIndices.size})",
                                            color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Button(
                                        enabled = selectedIndices.size == 1,
                                        onClick = {
                                            val dropIdx = selectedIndices.first()
                                            val drop = playerHand[dropIdx]
                                            val nextH = playerHand.filterIndexed { idx, _ -> idx != dropIdx }
                                            cardFlights.launchSeatPlay(0, "discard", card = drop, cardWidthDp = flightCardW)
                                            centerPile = centerPile + drop
                                            rmLastSeat = 0
                                            hands = hands.mapIndexed { i, h -> if (i == 0) nextH else h }
                                            selectedIndices = emptySet(); rmStep = "draw"
                                            if (nextH.isEmpty()) finishRummyCanastaRound(hands.mapIndexed { i, h -> if (i == 0) nextH else h })
                                            else activeSeat = 1 % seatCount
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                    ) { Text("Discard (1)", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
            }
        }
    }

    TableJuiceOverlay(
        controller = juice,
        safeTopDp = if (isLandscape) 64.dp else 135.dp
    )
    }

    if (rulesOpen) {
        ParlorRulesDialog(
            title = "${gameMode.title} · Rules",
            guide = gameMode.ruleInfo(),
            onDismiss = { rulesOpen = false }
        )
    }

    summaryInfo?.let { (won, detail) ->
        ParlorResultDialog(
            won = won,
            title = if (won) "${gameMode.title} Victory!" else "${gameMode.title} Complete",
            detail = detail,
            showdownHands = summaryShowdown,
            communityCards = summaryBoard,
            onPlayAgain = {
                if (gameMode == GameMode.CRIBBAGE) {
                    crbScores = 0 to 0
                    crbDealerSeat = 0
                }
                dealEpoch += 1
            },
            onLobby = onExitLobby
        )
    }
}

private data class PendingNgSummary(
    val won: Boolean,
    val detail: String,
    val showdown: List<ShowdownSeatHand>,
    val board: List<PlayingCard>
)

private data class PendingThosoResolution(
    val nextHands: List<List<PlayingCard>>,
    val nextOut: List<Int>,
    val isThoso: Boolean,
    val targetSeat: Int,
    val pickupSeat: Int,
    val pickupCount: Int,
    val matchWon: Boolean?
)
