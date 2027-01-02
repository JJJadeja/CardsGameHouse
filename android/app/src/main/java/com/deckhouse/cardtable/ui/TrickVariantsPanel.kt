package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.deckhouse.cardtable.engine.TrickPlay
import com.deckhouse.cardtable.engine.TrickVariantsEngine
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay

fun GameMode.isTrickVariantMode(): Boolean = when (this) {
    GameMode.KACHUFUL,
    GameMode.TEEN_DO_PAANCH,
    GameMode.COURT_PIECE,
    GameMode.TWENTY_NINE,
    GameMode.TWENTY_EIGHT,
    GameMode.FIFTY_SIX,
    GameMode.SAAT_AATH,
    GameMode.EUCHRE,
    GameMode.CALL_BREAK,
    GameMode.SPADES,
    GameMode.HEARTS,
    GameMode.HAZARI -> true
    else -> false
}

@Composable
fun TrickVariantsPanel(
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
    val playerAvatar = saveState.selectedCharacter
    val rivalAvatars = remember(playerAvatar, gameMode) { prioritizedRivals(playerAvatar, gameMode) }

    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    var kachufulRound by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var roundSeed by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound) { mutableIntStateOf(0) }
    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val juice = rememberTableJuiceController()
    LaunchedEffect(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        cardFlights.clear()
        juice.clear()
    }
    var rulesOpen by remember { mutableStateOf(false) }
    var heldRule by remember { mutableStateOf<String?>(null) }
    var pendingSummary by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<Triple<Boolean, String, List<ShowdownSeatHand>>?>(null)
    }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var summaryShowdown by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<ShowdownSeatHand>>(emptyList()) }
    var matchReported by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(false) }
    LaunchedEffect(pendingSummary, dealEpoch) {
        val pending = pendingSummary ?: return@LaunchedEffect
        delay(if (pending.first) 950L else 680L)
        summaryShowdown = pending.third
        summaryInfo = pending.first to pending.second
        pendingSummary = null
    }
    fun finishMatch(
        won: Boolean,
        detail: String,
        showdown: List<ShowdownSeatHand> = emptyList(),
        immediate: Boolean = false
    ) {
        if (summaryInfo != null || pendingSummary != null) return
        if (!matchReported) {
            matchReported = true
            CardSoundEngine.playMatchOutcome(saveState.soundEnabled, won)
            onMatchFinished(won)
        }
        if (immediate) {
            summaryShowdown = showdown
            summaryInfo = won to detail
        } else {
            pendingSummary = Triple(won, detail, showdown)
        }
    }
    val isTeamMode = gameMode in setOf(
        GameMode.SPADES,
        GameMode.COURT_PIECE,
        GameMode.EUCHRE,
        GameMode.TWENTY_NINE,
        GameMode.TWENTY_EIGHT,
        GameMode.FIFTY_SIX
    )
    var arrangeStyleIdx by remember(gameMode) { mutableIntStateOf(0) }
    val availableStyles = remember(gameMode) { gameMode.availableArrangeStyles() }

    val kachufulRounds = remember(effectivePlayers) { TrickVariantsEngine.kachufulRoundSequence(effectivePlayers) }

    val dealData = remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        val deck = DeckFactory.deckForMode(gameMode, effectivePlayers)
        val perPlayer = when (gameMode) {
            GameMode.KACHUFUL -> kachufulRounds[kachufulRound]
            GameMode.TEEN_DO_PAANCH -> 10
            GameMode.SAAT_AATH -> 15
            GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT -> 8
            GameMode.FIFTY_SIX -> deck.size / effectivePlayers
            GameMode.EUCHRE -> 5
            else -> 13
        }
        val handsInit = List(effectivePlayers) { s -> deck.subList(s * perPlayer, (s + 1) * perPlayer) }
        val kitty = if (gameMode == GameMode.EUCHRE) deck.getOrNull(20) else null
        handsInit to kitty
    }

    var hands by remember(dealData) { mutableStateOf(dealData.first) }
    val euchreKitty = dealData.second
    var phase by remember(gameMode, dealEpoch, kachufulRound, roundSeed) {
        val startPhase = when (gameMode) {
            GameMode.KACHUFUL,
            GameMode.CALL_BREAK,
            GameMode.SPADES,
            GameMode.TEEN_DO_PAANCH,
            GameMode.COURT_PIECE,
            GameMode.SAAT_AATH,
            GameMode.TWENTY_NINE,
            GameMode.TWENTY_EIGHT,
            GameMode.FIFTY_SIX,
            GameMode.EUCHRE -> "setup"
            GameMode.HAZARI -> "hazari_arrange"
            else -> "play"
        }
        mutableStateOf(startPhase)
    }

    var trumpSuit by remember(gameMode, dealEpoch, kachufulRound, roundSeed) {
        val initTrump: Suit? = when (gameMode) {
            GameMode.KACHUFUL -> TrickVariantsEngine.kachufulTrumpForRound(kachufulRound)
            GameMode.HEARTS -> null
            GameMode.EUCHRE -> euchreKitty?.suit ?: Suit.SPADES
            else -> Suit.SPADES
        }
        mutableStateOf(initTrump)
    }
    var hiddenTrumpRevealed by remember(gameMode, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf(gameMode != GameMode.TWENTY_EIGHT)
    }
    var trumpRevealInfo by remember(gameMode, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf<Pair<Suit, String>?>(null)
    }
    LaunchedEffect(trumpRevealInfo) {
        if (trumpRevealInfo != null) {
            delay(2800L)
            trumpRevealInfo = null
        }
    }
    var bids by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        val initBid = when (gameMode) {
            GameMode.KACHUFUL -> 1.coerceAtMost(kachufulRounds[kachufulRound])
            GameMode.CALL_BREAK -> 3
            GameMode.SPADES -> 3
            GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT -> 17
            GameMode.FIFTY_SIX -> 30
            else -> 0
        }
        val bidTrump = if (gameMode == GameMode.KACHUFUL) TrickVariantsEngine.kachufulTrumpForRound(kachufulRound) else Suit.SPADES
        mutableStateOf(
            List(effectivePlayers) { i ->
                when {
                    i == 0 -> initBid
                    gameMode in setOf(GameMode.KACHUFUL, GameMode.CALL_BREAK, GameMode.SPADES) ->
                        TrickVariantsEngine.estimateTrickBid(dealData.first[i], gameMode, bidTrump)
                    else -> initBid.coerceAtLeast(1)
                }
            }
        )
    }
    var cumulativeScores by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf(List(effectivePlayers) { 0 })
    }
    var tricksWon by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf(List(effectivePlayers) { 0 })
    }
    var cardPoints by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf(List(effectivePlayers) { 0 })
    }
    var heartsBroken by remember(gameMode, dealEpoch, kachufulRound, roundSeed) { mutableStateOf(false) }
    var spadesBroken by remember(gameMode, dealEpoch, kachufulRound, roundSeed) { mutableStateOf(false) }
    var queenSpadesSeat by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) { mutableStateOf<Int?>(null) }
    var currentTrick by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf<List<TrickPlay>>(emptyList())
    }
    var knownVoidSuits by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf<Map<Int, Set<Suit>>>(emptyMap())
    }
    var playedCardIds by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf<Set<String>>(emptySet())
    }
    LaunchedEffect(currentTrick.size) {
        if (currentTrick.isNotEmpty()) {
            CardSoundEngine.playCardSnap(saveState.soundEnabled)
        }
    }
    val initialHeartsLeader = remember(dealData, gameMode) {
        if (gameMode == GameMode.HEARTS) {
            dealData.first.indexOfFirst { h -> h.any { it.suit == Suit.CLUBS && it.rank == Rank.TWO } }.coerceAtLeast(0)
        } else 0
    }
    var activeSeat by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableIntStateOf(initialHeartsLeader)
    }
    var trickHoldWinSeat by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf<Int?>(null)
    }
    var roundScoringPending by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf(false)
    }
    var hazariSwapFirst by remember(gameMode, dealEpoch) { mutableStateOf<Int?>(null) }
    var hazariResults by remember(gameMode, dealEpoch) { mutableStateOf<List<String>>(emptyList()) }
    var hazariGroupWinners by remember(gameMode, dealEpoch) { mutableStateOf<List<Int>>(emptyList()) }
    var hazariGroupPts by remember(gameMode, dealEpoch) { mutableStateOf<List<Int>>(emptyList()) }
    var hazariGroupLabels by remember(gameMode, dealEpoch) { mutableStateOf<List<String>>(emptyList()) }
    var hazariSeatTotals by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers) { 0 }) }
    var hazariPendingSummary by remember(gameMode, dealEpoch) { mutableStateOf<Triple<Boolean, String, List<ShowdownSeatHand>>?>(null) }
    var kachufulLastRoundSummary by remember(gameMode, dealEpoch) { mutableStateOf<String?>(null) }
    var kachufulRoundHistory by remember(gameMode, dealEpoch) { mutableStateOf<List<String>>(emptyList()) }

    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var lastBotAction by remember(gameMode, dealEpoch, kachufulRound, roundSeed) { mutableStateOf<Pair<Int, String>?>(null) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf(
            when (gameMode) {
                GameMode.HEARTS -> if (initialHeartsLeader == 0) "You hold ♣2 — lead ♣2! Avoid ♥ & ♠Q." else "Avoid ♥ (1 pt) & ♠Q (13 pts) · ♣2 leads first."
                GameMode.HAZARI -> "Arrange 13 cards into 3+3+3+4 groups, then Compare!"
                GameMode.EUCHRE -> "Order Up ${euchreKitty?.suit?.symbol ?: "♠"} or choose Trump!"
                GameMode.TWENTY_EIGHT -> "Bid points & hide secret Trump until a player cuts!"
                GameMode.COURT_PIECE -> "Check first 5 cards & pick Rang (Trump) — First to 7 tricks!"
                else -> "Lock your Bid / Trump to begin!"
            }
        )
    }

    fun seatLabelFor(seat: Int): String = if (seat == 0) {
        saveState.playerName.substringBefore(" ")
    } else {
        rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.BYTE }.displayName.substringBefore(" ")
    }

    // Dedicated round-scoring effect so clearing currentTrick cannot cancel the sweep delay before finishMatch()
    LaunchedEffect(roundScoringPending, gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        if (!roundScoringPending || summaryInfo != null || pendingSummary != null) return@LaunchedEffect
        val finalTricks = tricksWon
        val finalPts = cardPoints
        delay(420L)
        if (summaryInfo != null || pendingSummary != null) return@LaunchedEffect
        when (gameMode) {
            GameMode.KACHUFUL -> {
                val roundAdded = finalTricks.mapIndexed { idx, wonCount ->
                    if (wonCount == bids[idx]) 10 + bids[idx] else 0
                }
                val nextCum = cumulativeScores.mapIndexed { idx, old -> old + roundAdded[idx] }
                cumulativeScores = nextCum
                val rNum = kachufulRound + 1
                val roundTrumpTag = trumpSuit?.symbol ?: "NT"
                val roundLine = "R$rNum ($roundTrumpTag): " + roundAdded.indices.joinToString(" · ") { i ->
                    val addStr = if (roundAdded[i] > 0) "+${roundAdded[i]}" else "0"
                    "${seatLabelFor(i)} ${finalTricks[i]}/${bids[i]} ($addStr)"
                }
                val nextHistory = kachufulRoundHistory + roundLine
                kachufulLastRoundSummary = roundLine
                kachufulRoundHistory = nextHistory
                if (kachufulRound < kachufulRounds.lastIndex) {
                    val roundBest = roundAdded.maxOrNull() ?: 0
                    val roundWinners = if (roundBest > 0) {
                        roundAdded.indices.filter { roundAdded[it] == roundBest }.joinToString(" & ") { seatLabelFor(it) }
                    } else "No exact bids"
                    juice.trigger(
                        ribbon = if (roundAdded[0] > 0) "HIT BID!" else "ROUND $rNum",
                        badge = if (roundAdded[0] > 0) "+${roundAdded[0]} PT" else "0 PT",
                        actor = seatLabelFor(0).uppercase(),
                        points = roundAdded[0],
                        accent = if (roundAdded[0] > 0) DeckColors.EmeraldHighlight else DeckColors.GoldAccent,
                        isPlayer = roundAdded[0] > 0,
                        tier = JuiceTier.MEDIUM,
                        fromKey = "arena",
                        toKey = "seat_0",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    kachufulRound += 1
                    roundSeed += 1
                    banner = "R$rNum done ($roundWinners) · Next: ${kachufulRounds[kachufulRound]} cards"
                } else {
                    val top = nextCum.maxOrNull() ?: 0
                    val winnerIndices = nextCum.indices.filter { nextCum[it] == top }
                    val winnerNames = winnerIndices.joinToString(" & ") { seatLabelFor(it) }
                    val won = nextCum[0] == top
                    val sortedSeats = nextCum.indices.sortedByDescending { nextCum[it] }
                    val showdownRows = sortedSeats.mapIndexed { rankIdx, s ->
                        val addStr = if (roundAdded[s] > 0) "+${roundAdded[s]}" else "0"
                        val placeTag = "#${rankIdx + 1} ${seatLabelFor(s)}"
                        ShowdownSeatHand(
                            name = placeTag,
                            cards = emptyList(),
                            scoreLabel = "${nextCum[s]} pts",
                            isWinner = nextCum[s] == top,
                            subtitle = "Final R$rNum: ${finalTricks[s]}/${bids[s]} ($addStr)"
                        )
                    }
                    val detailText = buildString {
                        append(
                            if (winnerIndices.size > 1) "Tie Winner: $winnerNames ($top pts)"
                            else "Winner: $winnerNames ($top pts)"
                        )
                        append("\nYour Total: ${nextCum[0]} pts")
                        if (nextHistory.isNotEmpty()) {
                            append("\n")
                            append(nextHistory.takeLast(5).joinToString("\n"))
                        }
                    }
                    finishMatch(won, detailText, showdown = showdownRows)
                }
            }
            GameMode.HEARTS -> {
                val moonShooter = finalPts.indexOfFirst { it == 26 }
                val adjusted = if (moonShooter >= 0) {
                    finalPts.mapIndexed { i, _ -> if (i == moonShooter) 0 else 26 }
                } else finalPts
                val minP = adjusted.minOrNull() ?: 0
                val won = adjusted[0] == minP
                val moonNote = if (moonShooter >= 0) " (${seatLabelFor(moonShooter)} shot the Moon!)" else ""
                if (moonShooter >= 0) {
                    juice.trigger(
                        ribbon = "MOON SHOT!",
                        badge = "26",
                        actor = seatLabelFor(moonShooter).uppercase(),
                        points = 26,
                        accent = DeckColors.GoldAccent,
                        isPlayer = moonShooter == 0,
                        tier = JuiceTier.SLAM,
                        fromKey = "arena",
                        toKey = "seat_$moonShooter",
                        soundEnabled = saveState.soundEnabled,
                        pillTextOverride = "MOON!"
                    )
                }
                finishMatch(won, "Hearts Penalty: " + adjusted.mapIndexed { i, p -> "${seatLabelFor(i)} $p" }.joinToString(" · ") + moonNote)
            }
            GameMode.SPADES -> {
                fun teamSpadesScore(sA: Int, sB: Int): Triple<Int, Int, Int> {
                    val bA = bids.getOrElse(sA) { 0 }
                    val bB = bids.getOrElse(sB) { 0 }
                    val tA = finalTricks.getOrElse(sA) { 0 }
                    val tB = finalTricks.getOrElse(sB) { 0 }
                    var pts = 0
                    var contractBid = 0
                    var contractTricks = 0
                    if (bA == 0) pts += if (tA == 0) 100 else -100 else { contractBid += bA; contractTricks += tA }
                    if (bB == 0) pts += if (tB == 0) 100 else -100 else { contractBid += bB; contractTricks += tB }
                    if (contractBid > 0) {
                        pts += if (contractTricks >= contractBid) contractBid * 10 + (contractTricks - contractBid) else -contractBid * 10
                    }
                    return Triple(tA + tB, bA + bB, pts)
                }
                val (yourT, yourB, yourPts) = teamSpadesScore(0, 2)
                val (oppT, oppB, oppPts) = teamSpadesScore(1, 3)
                val won = yourPts >= oppPts
                finishMatch(won, "Your Team: $yourT/$yourB ($yourPts pts) · Rivals: $oppT/$oppB ($oppPts pts)")
            }
            GameMode.CALL_BREAK -> {
                val tenths = finalTricks.mapIndexed { i, t ->
                    val b = bids.getOrElse(i) { 1 }.coerceAtLeast(1)
                    if (t >= b) b * 10 + (t - b) else -b * 10
                }
                fun fmt(v: Int): String = "${if (v < 0) "-" else ""}${kotlin.math.abs(v) / 10}.${kotlin.math.abs(v) % 10}"
                val best = tenths.maxOrNull() ?: 0
                val won = tenths[0] >= best
                val line = finalTricks.indices.joinToString(" · ") { i -> "${seatLabelFor(i)} ${finalTricks[i]}/${bids[i]} (${fmt(tenths[i])})" }
                finishMatch(won, "Call Break: $line")
            }
            GameMode.COURT_PIECE, GameMode.EUCHRE -> {
                val yourTeam = (0 until effectivePlayers step 2).sumOf { finalTricks[it] }
                val oppTeam = (1 until effectivePlayers step 2).sumOf { finalTricks[it] }
                val won = if (gameMode == GameMode.EUCHRE) yourTeam >= 3 else (yourTeam >= 7 || yourTeam > oppTeam)
                finishMatch(won, "Team Tricks: $yourTeam vs Rivals $oppTeam")
            }
            GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> {
                val yourPts = (0 until effectivePlayers step 2).sumOf { finalPts[it] }
                val oppPts = (1 until effectivePlayers step 2).sumOf { finalPts[it] }
                val won = yourPts >= bids[0]
                finishMatch(won, "Team Card Points: $yourPts vs Bid ${bids[0]} (Rivals $oppPts)")
            }
            GameMode.TEEN_DO_PAANCH -> {
                val surplus = finalTricks[0] - 5
                val won = surplus >= (finalTricks[1] - 3) && surplus >= (finalTricks[2] - 2)
                finishMatch(won, "3-2-5 Tricks: You ${finalTricks[0]}/5 · ${seatLabelFor(1)} ${finalTricks[1]}/3 · ${seatLabelFor(2)} ${finalTricks[2]}/2")
            }
            GameMode.SAAT_AATH -> {
                val won = finalTricks[0] >= 8
                finishMatch(won, "Saat-Aath: You won ${finalTricks[0]}/15 tricks (Target 8)")
            }
            else -> {
                val won = finalTricks[0] >= bids[0] && finalTricks[0] == (finalTricks.maxOrNull() ?: 0)
                finishMatch(won, "You won ${finalTricks[0]} tricks (Bid ${bids[0]})")
            }
        }
    }

    // Main trick play & resolution loop
    LaunchedEffect(activeSeat, currentTrick.size, phase, summaryInfo, pendingSummary, roundScoringPending, dealEpoch, kachufulRound, roundSeed) {
        if (phase != "play" || summaryInfo != null || pendingSummary != null || roundScoringPending) return@LaunchedEffect

        if (currentTrick.size >= effectivePlayers) {
            val effectiveTrump = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) null else trumpSuit
            val winSeat = TrickVariantsEngine.winningSeat(currentTrick, gameMode, effectiveTrump)
            trickHoldWinSeat = winSeat
            banner = "${seatLabelFor(winSeat)} takes the trick!"
            val previewHasQs = gameMode == GameMode.HEARTS &&
                currentTrick.any { it.card.suit == Suit.SPADES && it.card.rank == Rank.QUEEN }
            val previewPts = when (gameMode) {
                GameMode.HEARTS -> currentTrick.sumOf { p ->
                    (if (p.card.suit == Suit.HEARTS) 1 else 0) +
                        (if (p.card.suit == Suit.SPADES && p.card.rank == Rank.QUEEN) 13 else 0)
                }
                GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX ->
                    currentTrick.sumOf { TrickVariantsEngine.twentyNinePoints(it.card) }
                else -> 0
            }
            if (winSeat == 0) {
                playerMood = ToonMood.HAPPY
                playerSpeech = "Won trick!"
                lastBotAction = null
            } else {
                lastBotAction = winSeat to "Won trick!"
            }
            when {
                previewHasQs -> juice.trigger(
                    ribbon = "♠Q DUMP!",
                    badge = "13",
                    actor = seatLabelFor(winSeat).uppercase(),
                    points = previewPts,
                    accent = Color(0xFFEF4444),
                    isPlayer = winSeat == 0,
                    tier = JuiceTier.SLAM,
                    fromKey = "arena",
                    toKey = "seat_$winSeat",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = "+$previewPts PT"
                )
                gameMode == GameMode.HEARTS && previewPts >= 2 -> juice.trigger(
                    ribbon = "HEARTS!",
                    actor = seatLabelFor(winSeat).uppercase(),
                    points = previewPts,
                    accent = Color(0xFFF43F5E),
                    isPlayer = winSeat == 0,
                    tier = JuiceTier.MEDIUM,
                    fromKey = "arena",
                    toKey = "seat_$winSeat",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = "+$previewPts ♥"
                )
                gameMode in setOf(GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX) && previewPts >= 3 -> juice.trigger(
                    ribbon = if (previewPts >= 5) "BIG TRICK!" else "POINTS!",
                    actor = seatLabelFor(winSeat).uppercase(),
                    points = previewPts,
                    accent = DeckColors.GoldAccent,
                    isPlayer = winSeat == 0,
                    tier = if (previewPts >= 5) JuiceTier.HEAVY else JuiceTier.MEDIUM,
                    fromKey = "arena",
                    toKey = "seat_$winSeat",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = "+$previewPts PT"
                )
                winSeat == 0 -> juice.trigger(
                    ribbon = "TRICK WON",
                    actor = "YOU",
                    points = 1,
                    accent = Color(0xFF34D399),
                    isPlayer = true,
                    tier = JuiceTier.LIGHT,
                    fromKey = "arena",
                    toKey = "seat_0",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = "+1 W"
                )
                else -> CardSoundEngine.playCardFlip(saveState.soundEnabled)
            }
            delay(if (previewHasQs || previewPts >= 5) 1380 else 1250)
            trickHoldWinSeat = null

            val nextTricks = tricksWon.mapIndexed { i, t -> if (i == winSeat) t + 1 else t }
            tricksWon = nextTricks

            val trickPts = when (gameMode) {
                GameMode.HEARTS -> {
                    if (currentTrick.any { it.card.suit == Suit.SPADES && it.card.rank == Rank.QUEEN }) {
                        queenSpadesSeat = winSeat
                    }
                    currentTrick.sumOf { p ->
                        (if (p.card.suit == Suit.HEARTS) 1 else 0) +
                            (if (p.card.suit == Suit.SPADES && p.card.rank == Rank.QUEEN) 13 else 0)
                    }
                }
                GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX ->
                    currentTrick.sumOf { TrickVariantsEngine.twentyNinePoints(it.card) } +
                        if (gameMode == GameMode.TWENTY_NINE && hands.all { it.isEmpty() }) 1 else 0
                else -> 0
            }
            cardFlights.launchTrickSweep(
                plays = currentTrick.map { it.seatIndex to it.card },
                winnerSeat = winSeat,
                cardWidthDp = if (isLandscape) 38f else 50f
            )
            val nextPts = cardPoints.mapIndexed { i, p -> if (i == winSeat) p + trickPts else p }
            cardPoints = nextPts
            currentTrick = emptyList()

            val courtPieceDone = gameMode == GameMode.COURT_PIECE &&
                ((0 until effectivePlayers step 2).sumOf { nextTricks[it] } >= 7 ||
                    (1 until effectivePlayers step 2).sumOf { nextTricks[it] } >= 7)

            if (hands.all { it.isEmpty() } || courtPieceDone) {
                lastBotAction = null
                roundScoringPending = true
            } else {
                activeSeat = winSeat
                banner = "${seatLabelFor(winSeat)} leads next"
            }
            return@LaunchedEffect
        }

        if (activeSeat != 0) {
            delay(950)
            val botHand = hands.getOrElse(activeSeat) { emptyList() }
            if (botHand.isNotEmpty()) {
                val actingSeat = activeSeat
                val preEffTrump = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) null else trumpSuit
                val rawLead = currentTrick.firstOrNull()?.let { TrickVariantsEngine.effectiveSuit(it.card, gameMode, preEffTrump) }
                val revealedNow = gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed && rawLead != null && botHand.none { it.suit == rawLead }
                if (revealedNow) {
                    hiddenTrumpRevealed = true
                    trumpSuit?.let { s ->
                        trumpRevealInfo = s to seatLabelFor(actingSeat)
                        juice.trigger(
                            ribbon = "TRUMP ${s.symbol}!",
                            badge = s.symbol,
                            actor = seatLabelFor(actingSeat).uppercase(),
                            points = 1,
                            accent = DeckColors.GoldAccent,
                            isPlayer = false,
                            tier = JuiceTier.HEAVY,
                            fromKey = "arena",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        banner = "${seatLabelFor(actingSeat)} revealed Hidden Trump ${s.symbol}!"
                        delay(950L)
                    }
                }
                val effTrump = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) null else trumpSuit
                val lead = currentTrick.firstOrNull()?.let { TrickVariantsEngine.effectiveSuit(it.card, gameMode, effTrump) }
                val isFirstTrick = tricksWon.sum() == 0
                val botLegal = when (gameMode) {
                    GameMode.HEARTS -> TrickVariantsEngine.legalHeartsCards(botHand, lead, heartsBroken, isFirstTrick)
                    GameMode.SPADES -> TrickVariantsEngine.legalSpadesCards(botHand, lead, spadesBroken)
                    GameMode.CALL_BREAK -> TrickVariantsEngine.legalCallBreakCards(botHand, currentTrick, Suit.SPADES)
                    else -> null
                }
                val chosen = TrickVariantsEngine.chooseBotCard(
                    hand = botHand,
                    currentTrick = currentTrick,
                    mode = gameMode,
                    trump = effTrump,
                    difficulty = difficulty,
                    mySeat = actingSeat,
                    isTeamMode = isTeamMode,
                    legalOverride = botLegal,
                    knownVoidSuits = knownVoidSuits,
                    playedIds = playedCardIds,
                    playerCount = effectivePlayers
                )
                if (lead != null && TrickVariantsEngine.effectiveSuit(chosen, gameMode, effTrump) != lead) {
                    knownVoidSuits = knownVoidSuits + (actingSeat to (knownVoidSuits[actingSeat].orEmpty() + lead))
                }
                playedCardIds = playedCardIds + chosen.id
                if (chosen.suit == Suit.HEARTS) heartsBroken = true
                if (chosen.suit == Suit.SPADES) spadesBroken = true
                if (revealedNow) {
                    banner = "${seatLabelFor(actingSeat)} revealed Hidden Trump ${trumpSuit?.symbol}!"
                    lastBotAction = actingSeat to "Trump ${trumpSuit?.symbol}!"
                } else {
                    val isTrumpCut = effTrump != null && lead != null && lead != effTrump && chosen.suit == effTrump
                    banner = "${seatLabelFor(actingSeat)} played ${chosen.rank.label}${chosen.suit.symbol}"
                    lastBotAction = actingSeat to (if (isTrumpCut) "Cut ${chosen.rank.label}${chosen.suit.symbol}!" else "Played ${chosen.rank.label}${chosen.suit.symbol}")
                    if (isTrumpCut) {
                        juice.trigger(
                            ribbon = "TRUMP CUT!",
                            actor = seatLabelFor(actingSeat).uppercase(),
                            points = 1,
                            accent = DeckColors.GoldAccent,
                            isPlayer = false,
                            tier = JuiceTier.MEDIUM,
                            fromKey = "arena",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                    }
                }
                hands = hands.mapIndexed { i, h -> if (i == actingSeat) h - chosen else h }
                currentTrick = currentTrick + TrickPlay(actingSeat, chosen)
                activeSeat = (actingSeat + 1) % effectivePlayers
            } else {
                activeSeat = (activeSeat + 1) % effectivePlayers
            }
        }
    }

    val playerHand = hands.firstOrNull().orEmpty()
    val handKeys = remember(playerHand) { stableCardKeys(playerHand) }
    val effTrump = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) null else trumpSuit
    val leadSuit = currentTrick.firstOrNull()?.let { TrickVariantsEngine.effectiveSuit(it.card, gameMode, effTrump) }
    val isFirstTrick = tricksWon.sum() == 0
    val legalList = if (phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && !roundScoringPending && summaryInfo == null && pendingSummary == null && currentTrick.size < effectivePlayers) {
        when (gameMode) {
            GameMode.HEARTS -> TrickVariantsEngine.legalHeartsCards(playerHand, leadSuit, heartsBroken, isFirstTrick)
            GameMode.SPADES -> TrickVariantsEngine.legalSpadesCards(playerHand, leadSuit, spadesBroken)
            GameMode.CALL_BREAK -> TrickVariantsEngine.legalCallBreakCards(playerHand, currentTrick, Suit.SPADES)
            else -> TrickVariantsEngine.legalCards(playerHand, leadSuit, gameMode, effTrump)
        }
    } else emptyList()

    val seatPartition = remember(effectivePlayers, isLandscape) {
        partitionRivalSeats(effectivePlayers, isLandscape)
    }
    val rivalPodSize = when {
        !isLandscape -> 82.dp
        seatPartition.topSeats.size >= 2 -> 68.dp
        else -> 76.dp
    }

    @Composable
    fun TrickSeatWidget(s: Int, speechAlign: Alignment.Horizontal = Alignment.CenterHorizontally, compact: Boolean = false) {
        val rAvatar = rivalAvatars.getOrElse(s - 1) { CharacterAvatar.BYTE }
        val rCount = hands.getOrNull(s)?.size ?: 0
        val rTurn = phase == "play" && activeSeat == s && summaryInfo == null && pendingSummary == null
        val role = teamSeatRole(s, effectivePlayers, isTeamMode)
        val stat = when (gameMode) {
            GameMode.HEARTS -> "${cardPoints[s]}pt${if (queenSpadesSeat == s) " ♠Q" else ""}"
            GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> "${cardPoints[s]}p"
            GameMode.KACHUFUL, GameMode.CALL_BREAK, GameMode.SPADES -> "${tricksWon[s]}/${if (gameMode == GameMode.SPADES && bids[s] == 0) "Nil" else bids[s]}"
            else -> "${tricksWon[s]}w"
        }
        val botSpeech = lastBotAction?.takeIf { it.first == s }?.second
            ?: if (rTurn && trickHoldWinSeat == null) "Playing..." else null
        val isSideSeat = speechAlign == Alignment.Start || speechAlign == Alignment.End
        val showChair = isLandscape && (isSideSeat || seatPartition.topSeats.size > 1)
        val leanBias = when (speechAlign) {
            Alignment.Start -> -1f
            Alignment.End -> 1f
            else -> 0f
        }
        RivalSeatPod(
            avatar = rAvatar,
            displayName = rAvatar.displayName,
            statLabel = stat,
            cardCount = rCount,
            mood = if (trickHoldWinSeat == s) ToonMood.HAPPY else if (rTurn) ToonMood.THINK else ToonMood.IDLE,
            isTurn = rTurn,
            speech = botSpeech,
            avatarSize = if (compact) rivalPodSize else 76.dp,
            compactHorizontal = compact,
            speechAlignment = speechAlign,
            allowTapEmote = true,
            teamBadge = role?.first,
            teamIsAlly = role?.second,
            roomBlendEnabled = isLandscape,
            anchorNameplateTight = isLandscape,
            showChairBack = showChair,
            chairLeanBias = leanBias,
            modifier = Modifier.cardFlightAnchor("seat_$s").tableJuiceAnchor(juice, "seat_$s")
        )
    }

    BackHandler(enabled = rulesOpen || heldRule != null || summaryInfo != null) {
        when {
            rulesOpen -> rulesOpen = false
            heldRule != null -> heldRule = null
            summaryInfo != null -> onExitLobby()
        }
    }

    Box(modifier = Modifier.fillMaxSize().tableJuiceRoot(juice)) {
    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape,
        flightController = cardFlights,
        tableStyle = gameMode.portraitTableStyle(),
        headerContent = {
            IconButton(onClick = onExitLobby, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Lobby", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                val trumpLabel = when {
                    gameMode == GameMode.HEARTS -> "No Trump"
                    gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed -> "Hidden Trump"
                    trumpSuit == null -> "No Trump"
                    else -> "Trump ${trumpSuit!!.symbol}"
                }
                SuitRichText(
                    text = "${gameMode.title} · $trumpLabel",
                    color = DeckColors.GoldAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SuitRichText(
                    text = banner,
                    color = Color.White.copy(alpha = 0.86f),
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
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1A0D07).copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent),
                    shadowElevation = 4.dp
                ) {
                    SuitRichText(
                        text = note,
                        color = DeckColors.GoldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        topSeatsContent = if (seatPartition.topSeats.isNotEmpty()) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (seatPartition.topSeats.size == 1) Arrangement.Center else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    seatPartition.topSeats.forEach { s ->
                        TrickSeatWidget(s = s, compact = isLandscape && seatPartition.topSeats.size >= 2)
                    }
                }
            }
        } else null,
        leftSeatContent = seatPartition.leftSeat?.let { lSeat ->
            { TrickSeatWidget(s = lSeat, speechAlign = Alignment.Start) }
        },
        rightSeatContent = seatPartition.rightSeat?.let { rSeat ->
            { TrickSeatWidget(s = rSeat, speechAlign = Alignment.End) }
        },
        playerSeatContent = {
            val myRole = teamSeatRole(0, effectivePlayers, isTeamMode)
            val myPlateSub = when (gameMode) {
                GameMode.HEARTS -> "${cardPoints[0]}pt${if (queenSpadesSeat == 0) " ♠Q" else ""}"
                GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> "${cardPoints[0]}p"
                GameMode.KACHUFUL, GameMode.CALL_BREAK, GameMode.SPADES -> "${tricksWon[0]}/${if (gameMode == GameMode.SPADES && bids[0] == 0) "Nil" else bids[0]}"
                GameMode.HAZARI -> null
                else -> "${tricksWon[0]}w"
            }
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = playerMood,
                isTurn = activeSeat == 0 && summaryInfo == null && pendingSummary == null && phase == "play",
                speech = playerSpeech,
                avatarSize = if (isLandscape) 78.dp else 86.dp,
                subTag = myPlateSub,
                teamBadge = myRole?.first,
                teamIsAlly = myRole?.second,
                modifier = Modifier.cardFlightAnchor("seat_0").tableJuiceAnchor(juice, "seat_0")
            )
        },
        bottomDockContent = {
            val visibleHand = if (phase == "setup" && gameMode in setOf(GameMode.TEEN_DO_PAANCH, GameMode.COURT_PIECE, GameMode.SAAT_AATH)) {
                playerHand.take(5)
            } else playerHand

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val myStat = when (gameMode) {
                        GameMode.HEARTS -> "${cardPoints[0]} pts"
                        GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> "${cardPoints[0]} pts (Bid ${bids[0]})"
                        GameMode.HAZARI -> "Group: 3 | 3 | 3 | 4"
                        else -> "${visibleHand.size}c · Won ${tricksWon[0]}"
                    }
                    Text(myStat, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    if (gameMode != GameMode.HAZARI) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            availableStyles.forEachIndexed { idx, style ->
                                val cur = idx == (arrangeStyleIdx % availableStyles.size)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (cur) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f),
                                    modifier = Modifier.clickable {
                                        arrangeStyleIdx = idx
                                        val (sorted, msg) = CardArrangeEngine.arrange(playerHand, style, gameMode)
                                        hands = hands.mapIndexed { i, h -> if (i == 0) sorted else h }
                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                        banner = msg
                                    }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)) {
                                        Icon(Icons.Filled.Sort, null, tint = if (cur) DeckColors.InkDark else DeckColors.GoldAccent, modifier = Modifier.size(11.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text(style.buttonLabel, color = if (cur) DeckColors.InkDark else DeckColors.GoldAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val handCardW = if (isLandscape) 48.dp else 60.dp
                    val handGap = adaptiveHandCardSpacing(maxWidth, handCardW, visibleHand.size, preferredGap = 5.dp, minGap = (-8).dp)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(handGap),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(visibleHand, key = { idx, _ -> handKeys.getOrElse(idx) { idx.toString() } }) { idx, card ->
                        val cardKey = handKeys.getOrElse(idx) { idx.toString() }
                        val isHazariSel = gameMode == GameMode.HAZARI && hazariSwapFirst == idx
                        val isLegal = (phase == "hazari_arrange") || (card in legalList)
                        val groupDividerPad = if (gameMode == GameMode.HAZARI && idx in listOf(3, 6, 9)) 16.dp else 0.dp
                        var dragY by remember(cardKey) { mutableFloatStateOf(0f) }
                        val onCardAction: () -> Unit = {
                            if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (phase == "hazari_arrange") {
                                val prev = hazariSwapFirst
                                if (prev == null) {
                                    hazariSwapFirst = idx
                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                } else if (prev == idx) {
                                    hazariSwapFirst = null
                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                } else if (prev in playerHand.indices && idx in playerHand.indices) {
                                    val swapped = playerHand.toMutableList()
                                    val tmp = swapped[prev]; swapped[prev] = swapped[idx]; swapped[idx] = tmp
                                    hands = hands.mapIndexed { i, h -> if (i == 0) swapped else h }
                                    hazariSwapFirst = null
                                    CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                }
                            } else if (phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && !roundScoringPending && summaryInfo == null && pendingSummary == null && currentTrick.size < effectivePlayers && idx in playerHand.indices) {
                                if (card in legalList) {
                                    heldRule = null
                                    if (card.suit == Suit.HEARTS) heartsBroken = true
                                    if (card.suit == Suit.SPADES) spadesBroken = true
                                    if (leadSuit != null && TrickVariantsEngine.effectiveSuit(card, gameMode, effTrump) != leadSuit) {
                                        knownVoidSuits = knownVoidSuits + (0 to (knownVoidSuits[0].orEmpty() + leadSuit))
                                    }
                                    val playerCut = effTrump != null && leadSuit != null && leadSuit != effTrump && card.suit == effTrump
                                    playedCardIds = playedCardIds + card.id
                                    hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { ci, _ -> ci != idx } else h }
                                    currentTrick = currentTrick + TrickPlay(0, card)
                                    banner = if (playerCut) "You cut with ${card.rank.label}${card.suit.symbol}!" else "You played ${card.rank.label}${card.suit.symbol}"
                                    playerMood = if (playerCut) ToonMood.HAPPY else ToonMood.THINK
                                    playerSpeech = if (playerCut) "Cut ${card.suit.symbol}!" else "Played ${card.rank.label}${card.suit.symbol}"
                                    if (playerCut) {
                                        juice.trigger(
                                            ribbon = "TRUMP CUT!",
                                            actor = "YOU",
                                            points = 1,
                                            accent = DeckColors.GoldAccent,
                                            isPlayer = true,
                                            tier = JuiceTier.MEDIUM,
                                            fromKey = "arena",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                    }
                                    activeSeat = 1 % effectivePlayers
                                } else {
                                    CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                    heldRule = when {
                                        gameMode == GameMode.HEARTS && isFirstTrick && leadSuit == null -> "Lead ♣2 to start trick 1!"
                                        gameMode == GameMode.HEARTS && leadSuit == null && !heartsBroken -> "Hearts cannot be led until broken!"
                                        gameMode == GameMode.HEARTS && isFirstTrick && (card.suit == Suit.HEARTS || (card.suit == Suit.SPADES && card.rank == Rank.QUEEN)) -> "No ♥ or ♠Q penalty cards on trick 1!"
                                        gameMode == GameMode.SPADES && leadSuit == null && !spadesBroken -> "Spades cannot be led until broken!"
                                        gameMode == GameMode.CALL_BREAK -> "Must follow suit & beat the current high card (or trump)!"
                                        else -> "Must follow ${leadSuit?.symbol ?: "led suit"}!"
                                    }
                                }
                            }
                        }
                        val isMutedCard = phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && !isLegal
                        Box(
                            modifier = Modifier
                                .zIndex(if (isHazariSel || dragY < -4f) 8f else 0f)
                                .padding(start = groupDividerPad)
                                .graphicsLayer {
                                    translationY = (if (isHazariSel) -16f else 0f) + dragY
                                }
                                .slideUpCardGesture(
                                    key = cardKey,
                                    enabled = phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && !roundScoringPending && summaryInfo == null && pendingSummary == null && currentTrick.size < effectivePlayers,
                                    onDragYChange = { dragY = it },
                                    onSlideUp = onCardAction
                                )
                                .clickable(onClick = onCardAction)
                                .then(if (isHazariSel) Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp)) else Modifier)
                        ) {
                            OriginalPlayingCardView(card = card, isPlayable = isLegal || isHazariSel, cardWidth = handCardW, isMuted = isMutedCard)
                        }
                    }
                    }
                }
            }
        }
    ) {
        // Framed Center Felt Workspace (play phase stays bounded so CompassTrickArena scales without clipping)
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when (phase) {
                    "setup" -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 2.dp)
                    ) {
                        if (gameMode == GameMode.KACHUFUL) {
                            val leaderIdx = cumulativeScores.indices.maxByOrNull { cumulativeScores[it] } ?: 0
                            val leaderPts = cumulativeScores.getOrElse(leaderIdx) { 0 }
                            val leadTag = if (leaderPts > 0) " · Lead: ${seatLabelFor(leaderIdx)} $leaderPts" else ""
                            Text(
                                "Round ${kachufulRound + 1}/5 (${kachufulRounds[kachufulRound]} cards) · You ${cumulativeScores[0]} pts$leadTag · Trump ${trumpSuit?.symbol ?: "NT"}",
                                color = DeckColors.GoldAccent,
                                fontSize = if (isLandscape) 10.sp else 10.8.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            kachufulLastRoundSummary?.let { lastSummary ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF0A261B).copy(alpha = 0.88f),
                                    border = BorderStroke(0.8.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = lastSummary,
                                        color = Color(0xFFD1FAE5),
                                        fontSize = if (isLandscape) 8.8.sp else 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        } else if (gameMode == GameMode.EUCHRE && euchreKitty != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Turn-Up Kitty:", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                OriginalPlayingCardView(card = euchreKitty, isPlayable = true, isCompactTrick = true, cardWidth = if (isLandscape) 44.dp else 52.dp)
                            }
                        } else {
                            Text(
                                "${gameMode.title} Setup · ${if (gameMode == GameMode.COURT_PIECE || gameMode == GameMode.TEEN_DO_PAANCH || gameMode == GameMode.SAAT_AATH) "First 5 cards previewed" else "Choose Bid & Trump"}",
                                color = DeckColors.GoldAccent,
                                fontSize = if (isLandscape) 10.5.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Trump picker when mode allows choosing trump
                        if (gameMode in setOf(
                                GameMode.TEEN_DO_PAANCH,
                                GameMode.COURT_PIECE,
                                GameMode.SAAT_AATH,
                                GameMode.TWENTY_NINE,
                                GameMode.TWENTY_EIGHT,
                                GameMode.FIFTY_SIX,
                                GameMode.EUCHRE
                            )
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                Suit.entries.forEach { s ->
                                    val sel = trumpSuit == s
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (sel) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                                        modifier = Modifier.clickable {
                                            trumpSuit = s
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                        }
                                    ) {
                                        SuitRichText(
                                            text = "${s.symbol} ${s.label}",
                                            color = if (sel) DeckColors.InkDark else Color.White,
                                            darkBg = !sel,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = if (isLandscape) 3.dp else 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        val hasBidPicker = gameMode in setOf(
                            GameMode.KACHUFUL,
                            GameMode.CALL_BREAK,
                            GameMode.SPADES,
                            GameMode.TWENTY_NINE,
                            GameMode.TWENTY_EIGHT,
                            GameMode.FIFTY_SIX
                        )
                        val bidOptions = when (gameMode) {
                            GameMode.KACHUFUL -> (0..kachufulRounds[kachufulRound]).toList()
                            GameMode.CALL_BREAK -> (1..8).toList()
                            GameMode.SPADES -> (0..7).toList()
                            GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT -> listOf(16, 17, 18, 20, 22)
                            GameMode.FIFTY_SIX -> listOf(28, 32, 36, 40)
                            else -> listOf(2, 3, 4, 5, 6, 7)
                        }

                        if (isLandscape && hasBidPicker) {
                            // Single compact row in Landscape so Bid pills + Lock & Deal CTA are never clipped!
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())
                                ) {
                                    Text("Bid:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    bidOptions.forEach { b ->
                                        val sel = bids[0] == b
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (sel) DeckColors.EmeraldHighlight else Color.Black.copy(alpha = 0.45f),
                                            border = BorderStroke(1.dp, if (sel) DeckColors.EmeraldHighlight else DeckColors.GoldAccent.copy(alpha = 0.35f)),
                                            modifier = Modifier.clickable {
                                                bids = bids.mapIndexed { idx, cur -> if (idx == 0) b else cur }
                                                CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            }
                                        ) {
                                            Text(if (gameMode == GameMode.SPADES && b == 0) "Nil" else "$b", color = if (sel) DeckColors.InkDark else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        phase = "play"
                                        activeSeat = 0
                                        repeat(3) { i -> CardSoundEngine.playCardDeal(saveState.soundEnabled, i) }
                                        banner = "Contract locked! Lead your opening card."
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text("Lock & Deal", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, softWrap = false)
                                }
                            }
                        } else {
                            if (hasBidPicker) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    Text("Bid:", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    bidOptions.forEach { b ->
                                        val sel = bids[0] == b
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (sel) DeckColors.EmeraldHighlight else Color.Black.copy(alpha = 0.4f),
                                            modifier = Modifier.clickable {
                                                bids = bids.mapIndexed { idx, cur -> if (idx == 0) b else cur }
                                                CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            }
                                        ) {
                                            Text(if (gameMode == GameMode.SPADES && b == 0) "Nil" else "$b", color = if (sel) DeckColors.InkDark else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    phase = "play"
                                    activeSeat = 0
                                    repeat(3) { i -> CardSoundEngine.playCardDeal(saveState.soundEnabled, i) }
                                    banner = "Contract locked! Lead your opening card."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                modifier = Modifier.height(if (isLandscape) 34.dp else 40.dp)
                            ) {
                                Text("Lock & Deal Full Table", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                            }
                        }
                    }

                    "hazari_arrange" -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        val g1 = TrickVariantsEngine.evaluateHazariSubHand(playerHand.take(3))
                        val g2 = TrickVariantsEngine.evaluateHazariSubHand(playerHand.drop(3).take(3))
                        val g3 = TrickVariantsEngine.evaluateHazariSubHand(playerHand.drop(6).take(3))
                        val g4 = TrickVariantsEngine.evaluateHazariSubHand(playerHand.drop(9).take(4))
                        Text("Tap 2 cards below to swap positions · Build 3 + 3 + 3 + 4", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("G1 (3): ${g1.label}", "G2 (3): ${g2.label}", "G3 (3): ${g3.label}", "G4 (4): ${g4.label}").forEach { lbl ->
                                Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.45f), border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.4f))) {
                                    Text(lbl, color = Color.White, fontSize = 9.5.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                hands = hands.mapIndexed { i, h -> if (i == 0) TrickVariantsEngine.autoArrangeHazari(h) else h }
                                hazariSwapFirst = null
                                CardSoundEngine.playChipClick(saveState.soundEnabled)
                                banner = "Auto-arranged strongest 3+3+3+4 groups!"
                            }) { Text("Auto-Arrange Best", color = DeckColors.GoldAccent, fontSize = 11.sp) }
                            Button(
                                onClick = {
                                    val botArranged = hands.mapIndexed { i, h ->
                                        if (i == 0) h else TrickVariantsEngine.autoArrangeHazari(h)
                                    }
                                    hands = botArranged
                                    val sliceRanges = listOf(0 until 3, 3 until 6, 6 until 9, 9 until 13)
                                    val seatTotals = MutableList(effectivePlayers) { 0 }
                                    val logLines = mutableListOf<String>()
                                    val gWinners = mutableListOf<Int>()
                                    val gPts = mutableListOf<Int>()
                                    val gLabels = mutableListOf<String>()
                                    sliceRanges.forEachIndexed { gi, range ->
                                        val evals = botArranged.map { h -> TrickVariantsEngine.evaluateHazariSubHand(h.slice(range)) }
                                        val winner = evals.indices.maxByOrNull { evals[it].tieScore } ?: 0
                                        val groupPts = evals.sumOf { it.cardPoints }
                                        seatTotals[winner] += groupPts
                                        gWinners.add(winner)
                                        gPts.add(groupPts)
                                        gLabels.add(evals[winner].label)
                                        logLines.add("G${gi + 1}: ${seatLabelFor(winner)} +$groupPts (${evals[winner].label})")
                                    }
                                    hazariResults = logLines
                                    hazariGroupWinners = gWinners
                                    hazariGroupPts = gPts
                                    hazariGroupLabels = gLabels
                                    hazariSeatTotals = seatTotals.toList()
                                    val topPts = seatTotals.maxOrNull() ?: 0
                                    val winnerNames = seatTotals.indices.filter { seatTotals[it] == topPts }.joinToString(" & ") { seatLabelFor(it) }
                                    val won = seatTotals[0] == topPts
                                    val showdownRows = seatTotals.indices
                                        .sortedByDescending { seatTotals[it] }
                                        .mapIndexed { rankIdx, s ->
                                            val h = botArranged[s]
                                            val wonGroupsList = gWinners.indices.filter { gWinners[it] == s }.map { "G${it + 1}" }
                                            val grouped = sliceRanges.mapIndexed { gi, range ->
                                                val ev = TrickVariantsEngine.evaluateHazariSubHand(h.slice(range))
                                                val star = if (gWinners[gi] == s) " ★" else ""
                                                "G${gi + 1} ${ev.label}$star" to h.slice(range)
                                            }
                                            ShowdownSeatHand(
                                                name = "#${rankIdx + 1} ${seatLabelFor(s)}",
                                                cards = emptyList(),
                                                scoreLabel = "${seatTotals[s]} pts",
                                                isWinner = seatTotals[s] == topPts,
                                                subtitle = if (wonGroupsList.isNotEmpty()) "Won ${wonGroupsList.joinToString(", ")}" else "No groups won",
                                                cardGroups = grouped
                                            )
                                        }
                                    val detailText = "Winner: $winnerNames ($topPts pts) · You: ${seatTotals[0]} pts\n${logLines.joinToString(" · ")}"
                                    hazariPendingSummary = Triple(won, detailText, showdownRows)
                                    phase = "hazari_done"
                                    banner = "Winner: $winnerNames ($topPts pts)! Check group breakdown below."
                                    if (!matchReported) {
                                        matchReported = true
                                        juice.trigger(
                                            ribbon = if (won) "VICTORY!" else "SHOWDOWN",
                                            badge = if (won) "WIN" else null,
                                            actor = if (won) "YOU" else winnerNames.uppercase(),
                                            points = seatTotals[0].coerceAtLeast(1),
                                            accent = if (won) DeckColors.GoldAccent else Color(0xFFF59E0B),
                                            isPlayer = won,
                                            tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                                            fromKey = "arena",
                                            toKey = "seat_0",
                                            soundEnabled = saveState.soundEnabled,
                                            pillTextOverride = "${seatTotals[0]} PT"
                                        )
                                        onMatchFinished(won)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                            ) { Text("Compare Showdown", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        }
                    }

                    "hazari_done" -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 6.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        val topPts = hazariSeatTotals.maxOrNull() ?: 0
                        val sliceRanges = listOf(0 until 3, 3 until 6, 6 until 9, 9 until 13)
                        val winnerNames = hazariSeatTotals.indices.filter { hazariSeatTotals[it] == topPts }.joinToString(" & ") { seatLabelFor(it) }
                        val rankedSeats = hazariSeatTotals.indices.sortedByDescending { hazariSeatTotals[it] }

                        // Header Winner Banner
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF1F1607).copy(alpha = 0.94f),
                            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "★ WINNER: $winnerNames",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$topPts PTS",
                                    color = Color(0xFFFFF8E6),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        // 4-Group Scoreboard Tiles (G1, G2, G3, G4)
                        if (hazariGroupWinners.size == 4) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                for (gi in 0 until 4) {
                                    val gWin = hazariGroupWinners[gi]
                                    val gPt = hazariGroupPts.getOrElse(gi) { 0 }
                                    val gLbl = hazariGroupLabels.getOrElse(gi) { "" }
                                    val isPlayerGrp = gWin == 0
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isPlayerGrp) Color(0xFF0A2E20).copy(alpha = 0.92f) else Color(0xFF12181B).copy(alpha = 0.88f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isPlayerGrp) DeckColors.EmeraldHighlight.copy(alpha = 0.85f) else DeckColors.GoldAccent.copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(1.dp),
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = "G${gi + 1} · +$gPt",
                                                color = DeckColors.GoldAccent,
                                                fontSize = 8.4.sp,
                                                fontWeight = FontWeight.Black,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = seatLabelFor(gWin),
                                                color = if (isPlayerGrp) Color(0xFFA7F3D0) else Color.White,
                                                fontSize = 8.6.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = gLbl,
                                                color = Color.White.copy(alpha = 0.72f),
                                                fontSize = 7.4.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Ranked Player Standings Card with Framed 3+3+3+4 Groups
                        rankedSeats.forEachIndexed { rankIdx, s ->
                            val h = hands.getOrNull(s).orEmpty()
                            val isWin = hazariSeatTotals[s] == topPts
                            val wonGroups = hazariGroupWinners.indices.filter { hazariGroupWinners[it] == s }.map { "G${it + 1}" }
                            val rowBg = when {
                                isWin -> Color(0xFF281C08).copy(alpha = 0.94f)
                                s == 0 -> Color(0xFF0A281E).copy(alpha = 0.90f)
                                else -> Color.Black.copy(alpha = 0.48f)
                            }
                            val rowBorder = when {
                                isWin -> DeckColors.GoldAccent.copy(alpha = 0.9f)
                                s == 0 -> DeckColors.EmeraldHighlight.copy(alpha = 0.55f)
                                else -> Color.White.copy(alpha = 0.16f)
                            }
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = rowBg,
                                border = BorderStroke(if (isWin) 1.2.dp else 0.8.dp, rowBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = if (isWin) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "#${rankIdx + 1}",
                                                    color = if (isWin) DeckColors.InkDark else Color.White,
                                                    fontSize = 8.4.sp,
                                                    fontWeight = FontWeight.Black,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = seatLabelFor(s),
                                                color = if (isWin) DeckColors.GoldAccent else Color.White,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = if (wonGroups.isNotEmpty()) "Won ${wonGroups.joinToString(", ")}" else "0 groups",
                                                color = if (wonGroups.isNotEmpty()) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.55f),
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            text = "${hazariSeatTotals[s]} pts",
                                            color = if (isWin) DeckColors.GoldAccent else Color(0xFFFFF8E6),
                                            fontSize = 9.8.sp,
                                            fontWeight = FontWeight.Black
                                        )
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        sliceRanges.forEachIndexed { gi, range ->
                                            val grpCards = if (h.size >= range.last + 1) h.slice(range) else emptyList()
                                            val wonThisGrp = hazariGroupWinners.getOrNull(gi) == s
                                            val grpLabel = if (grpCards.isNotEmpty()) TrickVariantsEngine.evaluateHazariSubHand(grpCards).label else ""
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (wonThisGrp) DeckColors.GoldAccent.copy(alpha = 0.16f)
                                                        else Color.Black.copy(alpha = 0.25f)
                                                    )
                                                    .border(
                                                        width = if (wonThisGrp) 1.dp else 0.5.dp,
                                                        color = if (wonThisGrp) DeckColors.GoldAccent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f),
                                                        shape = RoundedCornerShape(6.dp)
                                                    )
                                                    .padding(horizontal = 3.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "G${gi + 1}${if (wonThisGrp) " ★" else ""} $grpLabel",
                                                    color = if (wonThisGrp) DeckColors.GoldAccent else Color.White.copy(alpha = 0.72f),
                                                    fontSize = 6.9.sp,
                                                    fontWeight = if (wonThisGrp) FontWeight.Black else FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy((-3).dp)) {
                                                    grpCards.forEach { c ->
                                                        OriginalPlayingCardView(
                                                            card = c,
                                                            isPlayable = wonThisGrp,
                                                            isCompactTrick = true,
                                                            cardWidth = if (isLandscape) 26.dp else 30.dp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                            OutlinedButton(
                                onClick = {
                                    hazariPendingSummary?.let { (w, d, rows) ->
                                        summaryShowdown = rows
                                        summaryInfo = w to d
                                    }
                                },
                                border = BorderStroke(1.dp, DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("Full Result", color = DeckColors.GoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                            Button(
                                onClick = { dealEpoch += 1 },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("Play Again", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Black) }
                        }
                    }

                    else -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val yourTeamT = (0 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                        val oppTeamT = (1 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                        val yourTeamP = (0 until effectivePlayers step 2).sumOf { cardPoints.getOrElse(it) { 0 } }
                        val oppTeamP = (1 until effectivePlayers step 2).sumOf { cardPoints.getOrElse(it) { 0 } }
                        val stripTriple: Triple<String, String?, String?>? = when (gameMode) {
                            GameMode.HEARTS -> {
                                val yourHearts = (cardPoints[0] - if (queenSpadesSeat == 0) 13 else 0).coerceAtLeast(0)
                                val ptsOut = cardPoints.sum()
                                Triple(
                                    "YOU ${cardPoints[0]} pts (${yourHearts}♥)",
                                    "${if (heartsBroken) "♥ Broken" else "♥ Locked"} · $ptsOut/26",
                                    queenSpadesSeat?.let { "Q♠: ${seatLabelFor(it)}" } ?: "Q♠ Live"
                                )
                            }
                            GameMode.SPADES -> Triple(
                                "US $yourTeamT/${bids[0] + bids.getOrElse(2) { 0 }} tricks",
                                if (spadesBroken) "♠ Broken" else "♠ Locked",
                                "OPP $oppTeamT/${bids.getOrElse(1) { 0 } + bids.getOrElse(3) { 0 }}"
                            )
                            GameMode.COURT_PIECE -> Triple("US $yourTeamT/7 tricks", "Rang ${trumpSuit?.symbol ?: "♠"}", "OPP $oppTeamT/7")
                            GameMode.EUCHRE -> Triple("US $yourTeamT/5 tricks", "Trump ${trumpSuit?.symbol ?: "♠"} · Win 3", "OPP $oppTeamT/5")
                            GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> {
                                val maxPts = when (gameMode) {
                                    GameMode.FIFTY_SIX -> 56
                                    GameMode.TWENTY_NINE -> 29
                                    else -> 28
                                }
                                val remPts = (maxPts - yourTeamP - oppTeamP).coerceAtLeast(0)
                                val trumpTag = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) "Trump Hidden" else "Trump ${trumpSuit?.symbol ?: "♠"}"
                                Triple(
                                    "US $yourTeamP/${bids[0]} pts",
                                    "$trumpTag · $remPts left",
                                    "OPP $oppTeamP pts"
                                )
                            }
                            GameMode.KACHUFUL -> {
                                val leadIdx = cumulativeScores.indices.maxByOrNull { cumulativeScores[it] } ?: 0
                                val leadPts = cumulativeScores.getOrElse(leadIdx) { 0 }
                                Triple(
                                    "R${kachufulRound + 1}/5 · ${tricksWon[0]}/${bids[0]}",
                                    "Trump ${trumpSuit?.symbol ?: "NT"} · You ${cumulativeScores[0]}",
                                    if (leadPts > 0) "Lead: ${seatLabelFor(leadIdx)} $leadPts" else "Score 0 pts"
                                )
                            }
                            GameMode.CALL_BREAK -> Triple(
                                "YOU ${tricksWon[0]}/${bids[0]} tricks",
                                "♠ Trump",
                                "Played ${tricksWon.sum()}/13"
                            )
                            GameMode.TEEN_DO_PAANCH -> Triple(
                                "YOU ${tricksWon[0]}/5 tricks",
                                "Trump ${trumpSuit?.symbol ?: "♠"}",
                                "${seatLabelFor(1)} ${tricksWon[1]}/3 · ${seatLabelFor(2)} ${tricksWon[2]}/2"
                            )
                            GameMode.SAAT_AATH -> Triple(
                                "YOU ${tricksWon[0]}/8 tricks",
                                "Trump ${trumpSuit?.symbol ?: "♠"}",
                                "${seatLabelFor(1)} ${tricksWon.getOrElse(1) { 0 }}/7"
                            )
                            else -> null
                        }
                        if (stripTriple != null) {
                            FeltScoreStrip(
                                left = stripTriple.first,
                                center = stripTriple.second,
                                right = stripTriple.third,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed && activeSeat == 0 && leadSuit != null && playerHand.none { it.suit == leadSuit }) {
                            Button(
                                onClick = {
                                    hiddenTrumpRevealed = true
                                    trumpSuit?.let { s ->
                                        trumpRevealInfo = s to "You"
                                        juice.trigger(
                                            ribbon = "TRUMP ${s.symbol}!",
                                            badge = s.symbol,
                                            actor = "YOU",
                                            points = 1,
                                            accent = DeckColors.GoldAccent,
                                            isPlayer = true,
                                            tier = JuiceTier.HEAVY,
                                            fromKey = "arena",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                    }
                                    banner = "Hidden Trump Revealed: ${trumpSuit?.symbol}!"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text("Reveal Hidden Trump", color = DeckColors.InkDark, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        CompassTrickArena(
                            plays = currentTrick.map { it.seatIndex to it.card },
                            totalPlayers = effectivePlayers,
                            isLandscape = isLandscape,
                            seatLabel = { seatLabelFor(it) },
                            winningSeat = trickHoldWinSeat,
                            emptyPrompt = when {
                                hands.all { it.isEmpty() } || roundScoringPending || summaryInfo != null -> "Scoring round..."
                                activeSeat == 0 -> "Your lead · Tap any card below"
                                else -> "${seatLabelFor(activeSeat)} is leading..."
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .tableJuiceAnchor(juice, "arena")
                                .tableJuiceShake(juice)
                        )
                    }
            }
        }
    }

    trumpRevealInfo?.let { (revSuit, revBy) ->
        HiddenCardRevealOverlay(
            card = null,
            suit = revSuit,
            eyebrow = "HIDDEN TRUMP REVEALED",
            headline = "${revSuit.symbol} · ${revSuit.label} is Trump!",
            subtitle = "Revealed by $revBy",
            cardBack = saveState.cardBack,
            isLandscape = isLandscape,
            onDismiss = { trumpRevealInfo = null }
        )
    }

    TableJuiceOverlay(
        controller = juice,
        safeTopDp = if (isLandscape) 150.dp else 185.dp,
        belowOffsetDp = if (isLandscape) 66.dp else 72.dp
    )
    }

        if (rulesOpen) {
            ParlorRulesDialog(
                title = gameMode.title,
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
                onPlayAgain = { dealEpoch += 1 },
                onLobby = onExitLobby
            )
        }
}
