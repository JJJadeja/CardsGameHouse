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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var arrangeStyleIdx by remember(gameMode) { mutableIntStateOf(0) }
    val availableStyles = remember(gameMode) { gameMode.availableArrangeStyles() }
    val playerAvatar = saveState.selectedCharacter
    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var rivalActionTag by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Int, String>?>(null) }
    val rivalAvatars = remember(playerAvatar) { prioritizedRivals(playerAvatar) }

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

    // Kaali Teeri
    var ktBid by remember(dealEpoch, gameMode) { mutableIntStateOf(160) }
    var ktPartnerSuit by remember(dealEpoch, gameMode) { mutableStateOf(Suit.HEARTS) }
    var ktPartnerRank by remember(dealEpoch, gameMode) { mutableStateOf(Rank.ACE) }
    var ktPartnerSeat by remember(dealEpoch, gameMode) { mutableStateOf<Int?>(null) }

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

    // 7 Up - 7 Down & 3-Card Poker & Omaha
    var betAmount by remember(gameMode) { mutableIntStateOf(50) }
    var sudLastCard by remember(dealEpoch, gameMode) { mutableStateOf<PlayingCard?>(null) }
    var sudStreak by remember(dealEpoch, gameMode) { mutableIntStateOf(0) }
    var tcpPairPlus by remember(gameMode) { mutableIntStateOf(25) }
    var tcpPhase by remember(dealEpoch, gameMode) { mutableStateOf("bet") }
    var tcpPlayer by remember(dealEpoch, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var tcpDealer by remember(dealEpoch, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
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
    var trickHoldWinSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }
    var palLastSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }
    var rmLastSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }
    var crbLastSeat by remember(dealEpoch, gameMode, effectivePlayers) { mutableStateOf<Int?>(null) }

    val seatCount = hands.size.coerceAtLeast(1)

    fun seatLabelFor(seat: Int): String = if (seat == 0) {
        saveState.playerName.substringBefore(" ")
    } else {
        rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.FELIX }.displayName.substringBefore(" ")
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
            summaryInfo = won to if (won) "0 Cards Remaining — 1st Place Thoso Winner!" else "Phase 1 Complete!"
            onMatchFinished(won)
            return
        }
        val aceSeat = hidden.indexOfFirst { h -> h.any { it.suit == Suit.SPADES && it.rank == Rank.ACE } }
        val starter = if (aceSeat >= 0) aceSeat else hidden.indexOfFirst { it.isNotEmpty() }.coerceAtLeast(0)
        thosoOpeningTrick = aceSeat >= 0
        thosoTrickSeats = remainingActive
        activeSeat = starter
        thosoPhase = "bhabhi"
        banner = "Phase 2 Hidden Bhabhi · ${if (starter == 0) "You lead ♠A!" else "${seatLabelFor(starter)} leads ♠A!"}"
    }

    fun playThosoBhabhiCard(seat: Int, card: PlayingCard) {
        if (thosoPhase != "bhabhi" || summaryInfo != null || thosoPending != null || activeSeat != seat) return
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
            val gathered = nextH.mapIndexed { i, h -> if (i == receiver) h + nextP.map { it.card } else h }
            val nextOut = (thosoOut + gathered.mapIndexedNotNull { i, h -> if (h.isEmpty() && i !in thosoOut) i else null })
            val isOver = gathered.count { it.isNotEmpty() } <= 1
            val matchWon = if (isOver) (gathered[0].isEmpty() || 0 in nextOut) else null
            val nextLeader = if (gathered[receiver].isNotEmpty()) receiver else nextActive(receiver, gathered)
            hands = nextH
            currentTrick = nextP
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
            val highSeat = nextP.maxBy { it.card.rank.power }.seatIndex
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
            summaryInfo = won to if (won) "Got Away Safe in Thoso!" else "Stuck with the Thoso Hand!"
            onMatchFinished(won)
        } else {
            activeSeat = nextActive(seat, nextH)
        }
    }

    LaunchedEffect(thosoPending, dealEpoch) {
        val pending = thosoPending ?: return@LaunchedEffect
        delay(1550)
        hands = pending.nextHands
        thosoOut = pending.nextOut
        currentTrick = emptyList()
        thosoPending = null
        if (pending.matchWon != null) {
            summaryInfo = pending.matchWon to if (pending.matchWon) "Got Away Safe in Thoso!" else "Stuck with the Thoso Hand!"
            onMatchFinished(pending.matchWon)
        } else {
            activeSeat = pending.targetSeat
            banner = if (pending.isThoso) {
                "THOSO! ${seatLabelFor(pending.pickupSeat)} picked up ${pending.pickupCount} cards!"
            } else {
                "Clean trick cleared · ${if (pending.targetSeat == 0) "Your lead" else "${seatLabelFor(pending.targetSeat)} leads"}"
            }
        }
    }

    // Bot automation loops per mode family
    val totalHandCards = remember(hands) { hands.sumOf { it.size } }
    val totalThosoCards = remember(thosoStacks) { thosoStacks.sumOf { it.size } }
    LaunchedEffect(gameMode, phase, activeSeat, currentTrick.size, summaryInfo, totalHandCards, seepFloor.size, centerPile.size, btTablePlay, btPasses, crbPhase, crbPegSum, thosoPhase, totalThosoCards, stockPile.size, thosoPending) {
        if (summaryInfo != null || thosoPending != null) return@LaunchedEffect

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
                    rivalActionTag = seat to "Drew ${card.rank.label}${card.suit.symbol}"
                    banner = "${seatLabelFor(seat)} drew ${card.rank.label}${card.suit.symbol} -> kept on stack"
                } else {
                    val target = matches.minBy { nextStacks[it].size }
                    nextStacks[target].add(card)
                    var chains = 0
                    while (nextStacks[seat].isNotEmpty()) {
                        val top = nextStacks[seat].last()
                        val cm = (0 until seatCount).filter { s ->
                            s != seat && nextStacks[s].isNotEmpty() && NewGamesEngines.canStackThoso(top, nextStacks[s].last(), thosoOption2)
                        }
                        if (cm.isEmpty()) break
                        nextStacks[seat].removeAt(nextStacks[seat].lastIndex)
                        nextStacks[cm.minBy { nextStacks[it].size }].add(top)
                        chains += 1
                    }
                    rivalActionTag = seat to "Passed ${card.rank.label}"
                    banner = "${seatLabelFor(seat)} passed ${card.rank.label} to ${if (target == 0) "You" else seatLabelFor(target)}${if (chains > 0) " (+$chains chain)" else ""}"
                }
                thosoStacks = nextStacks
                if (stockPile.isEmpty()) enterThosoPhase2(nextStacks) else activeSeat = (seat + 1) % seatCount
            } else if (thosoPhase == "bhabhi") {
                val bh = hands.getOrElse(activeSeat) { emptyList() }
                if (bh.isNotEmpty()) {
                    val aceSp = if (thosoOpeningTrick && currentTrick.isEmpty()) bh.firstOrNull { it.suit == Suit.SPADES && it.rank == Rank.ACE } else null
                    val lead = currentTrick.firstOrNull()?.card?.suit
                    val pick = aceSp ?: run {
                        val matching: List<PlayingCard> = if (lead != null) bh.filter { it.suit == lead } else emptyList()
                        if (matching.isNotEmpty()) matching.minBy { it.rank.power }
                        else if (lead == null) bh.minBy { it.rank.power }
                        else bh.maxBy { it.rank.power }
                    }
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
                tricksWon = tricksWon.mapIndexed { i, v -> if (i == winSeat) v + 1 else v }
                if (gameMode == GameMode.KAALI_TEERI) {
                    val pts = currentTrick.sumOf { NewGamesEngines.kaaliTeeriPoints(it.card) }
                    val bidderSide = winSeat == 0 || (ktPartnerSeat != null && winSeat == ktPartnerSeat)
                    teamPts = if (bidderSide) (teamPts.first + pts) to teamPts.second else teamPts.first to (teamPts.second + pts)
                }
                currentTrick = emptyList()
                if (hands.all { it.isEmpty() }) {
                    val won = when (gameMode) {
                        GameMode.KAALI_TEERI -> teamPts.first >= ktBid
                        GameMode.BID_WHIST -> tricksWon[0] + tricksWon[2] >= 6 + bwBid
                        else -> tricksWon[0] + tricksWon[2] >= 6 + mbBid
                    }
                    val detail = when (gameMode) {
                        GameMode.KAALI_TEERI -> "Bidder Team ${teamPts.first} pts vs Target $ktBid"
                        GameMode.BID_WHIST -> "Partnership won ${tricksWon[0] + tricksWon[2]}/12 tricks"
                        else -> "South + Dummy North won ${tricksWon[0] + tricksWon[2]}/13 tricks"
                    }
                    summaryInfo = won to detail
                    onMatchFinished(won)
                } else {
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
                    val chosen = botEngine.chooseTrickCard(botHand, currentTrick, trumpSuit ?: Suit.SPADES, playedIds, difficulty)
                    if (gameMode == GameMode.KAALI_TEERI && chosen.suit == ktPartnerSuit && chosen.rank == ktPartnerRank) {
                        ktPartnerSeat = activeSeat
                    }
                    if (gameMode == GameMode.MINI_BRIDGE && !mbDummyOpen) mbDummyOpen = true
                    hands = hands.mapIndexed { i, h -> if (i == activeSeat) h - chosen else h }
                    currentTrick = currentTrick + TrickPlay(activeSeat, chosen)
                    playedIds = playedIds + chosen.id
                    rivalActionTag = activeSeat to "Played ${chosen.rank.label}${chosen.suit.symbol}"
                    banner = "${seatLabelFor(activeSeat)} played ${chosen.rank.label}${chosen.suit.symbol}"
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
                if (capCard != null && capPile != null) {
                    val nextFloor = seepFloor.filterNot { it.id == capPile.id }
                    val sweep = if (nextFloor.isEmpty()) 50 else 0
                    val pts = (capPile.cards + capCard).sumOf { NewGamesEngines.seepPoints(it) } + sweep
                    teamPts = if (activeSeat % 2 == 0) (teamPts.first + pts) to teamPts.second else teamPts.first to (teamPts.second + pts)
                    seepFloor = nextFloor
                    hands = hands.mapIndexed { i, h -> if (i == activeSeat) h - capCard else h }
                    rivalActionTag = activeSeat to "Captured +$pts"
                    banner = "${seatLabelFor(activeSeat)} captured (+$pts pts)"
                } else {
                    val thrown = botHand.first()
                    seepFloor = seepFloor + SeepFloorPile("fl-${System.nanoTime()}", listOf(thrown), NewGamesEngines.seepValue(thrown.rank))
                    hands = hands.mapIndexed { i, h -> if (i == activeSeat) h - thrown else h }
                    rivalActionTag = activeSeat to "Dropped ${thrown.rank.label}${thrown.suit.symbol}"
                    banner = "${seatLabelFor(activeSeat)} threw ${thrown.rank.label}${thrown.suit.symbol}"
                }
                if (hands.all { it.isEmpty() }) {
                    val won = teamPts.first >= teamPts.second
                    summaryInfo = won to "Score ${teamPts.first} vs ${teamPts.second} · Sweeps: $seepSweeps"
                    onMatchFinished(won)
                } else {
                    activeSeat = (activeSeat + 1) % seatCount
                }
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
                hands = hands.mapIndexed { i, h -> if (i == activeSeat) h + centerPile else h }
                centerPile = emptyList()
                palLastSeat = null
                rivalActionTag = activeSeat to "Took pile!"
                banner = "${seatLabelFor(activeSeat)} picked up the pile"
                activeSeat = (activeSeat + 1) % seatCount
            } else {
                val chosen = legal.minByOrNull { NewGamesEngines.palaceRankValue(it.rank) }!!
                if (layer == "blind" && !NewGamesEngines.isPalaceLegal(chosen, centerPile)) {
                    palBlind = palBlind.mapIndexed { i, b -> if (i == activeSeat) b - chosen else b }
                    hands = hands.mapIndexed { i, h -> if (i == activeSeat) h + centerPile + chosen else h }
                    centerPile = emptyList()
                    palLastSeat = null
                    rivalActionTag = activeSeat to "Took pile!"
                    banner = "${seatLabelFor(activeSeat)} missed blind & picked up"
                    activeSeat = (activeSeat + 1) % seatCount
                } else {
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
                        summaryInfo = false to "${seatLabelFor(activeSeat)} cleared Palace first!"
                        onMatchFinished(false)
                    } else {
                        val step = when (chosen.rank) { Rank.TEN -> 0; Rank.EIGHT -> 2; else -> 1 }
                        activeSeat = (activeSeat + step) % seatCount
                    }
                }
            }
        }

        // Big Two bot turn
        if (gameMode == GameMode.BIG_TWO && activeSeat != 0) {
            delay(1100)
            val hand = hands.getOrElse(activeSeat) { emptyList() }.sortedBy { NewGamesEngines.bigTwoSinglePower(it) }
            val activeCombo = btTablePlay?.third
            val chosen = if (activeCombo == null || activeCombo.size == 1) {
                hand.firstOrNull { NewGamesEngines.beatsBigTwo(NewGamesEngines.evaluateBigTwo(listOf(it))!!, activeCombo) }
            } else null
            if (chosen != null) {
                val cObj = NewGamesEngines.evaluateBigTwo(listOf(chosen))!!
                val nextH = hand - chosen
                hands = hands.mapIndexed { i, h -> if (i == activeSeat) nextH else h }
                btTablePlay = Triple(activeSeat, listOf(chosen), cObj)
                btPasses = 0
                rivalActionTag = activeSeat to "Played ${chosen.rank.label}${chosen.suit.symbol}"
                banner = "${seatLabelFor(activeSeat)} played ${chosen.rank.label}${chosen.suit.symbol} (${cObj.label})"
                if (nextH.isEmpty()) {
                    summaryInfo = false to "${seatLabelFor(activeSeat)} won Big Two!"
                    onMatchFinished(false)
                } else {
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
                val sums = hands.map { h -> h.sumOf { NewGamesEngines.yanivValue(it) } }
                val won = sums[0] <= sum
                summaryInfo = won to "Yaniv Call ($sum) · Scores: ${sums.joinToString("/")}"
                onMatchFinished(won)
                return@LaunchedEffect
            }
            val drop = hand.maxByOrNull { NewGamesEngines.yanivValue(it) } ?: hand.first()
            val drawn = stockPile.firstOrNull()
            if (drawn != null) stockPile = stockPile.drop(1)
            ynPrevDiscard = centerPile.lastOrNull()
            centerPile = centerPile + drop
            rmLastSeat = activeSeat
            rivalActionTag = activeSeat to "Dropped ${drop.rank.label}${drop.suit.symbol}"
            banner = "${seatLabelFor(activeSeat)} discarded ${drop.rank.label}${drop.suit.symbol}"
            hands = hands.mapIndexed { i, h -> if (i == activeSeat) (h - drop) + listOfNotNull(drawn) else h }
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
                centerPile = if (nextSum == 31) emptyList() else nextSeq
                crbLastSeat = if (nextSum == 31) null else 1
                crbPegSum = if (nextSum == 31) 0 else nextSum
                rivalActionTag = 1 to "Pegged ${legal.rank.label}${legal.suit.symbol}"
                banner = "${seatLabelFor(1)} pegged ${legal.rank.label}${legal.suit.symbol} ($nextSum) $note"
                if (nextScores.second >= 121) {
                    summaryInfo = false to "Rival reached 121 pegs (${nextScores.first}–${nextScores.second})"
                    onMatchFinished(false)
                    return@LaunchedEffect
                }
            } else {
                crbScores = (crbScores.first + 1) to crbScores.second
                centerPile = emptyList()
                crbLastSeat = null
                crbPegSum = 0
                banner = "Go (+1) · Count reset to 0"
            }
            if (hands[0].isEmpty() && hands[1].isEmpty() && crbStarter != null) {
                val pPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.first, crbStarter!!)
                val bPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.second, crbStarter!!)
                val cPts = NewGamesEngines.scoreCribbageHand(crbCrib, crbStarter!!)
                val finalS = (crbScores.first + pPts + cPts) to (crbScores.second + bPts)
                crbScores = finalS
                if (finalS.first >= 121 || finalS.second >= 121) {
                    val won = finalS.first >= finalS.second
                    summaryInfo = won to "Final Cribbage: ${finalS.first} vs ${finalS.second}"
                    onMatchFinished(won)
                } else {
                    crbPhase = "showdown"
                    banner = "Showdown Hand +$pPts · Crib +$cPts · Total ${finalS.first}–${finalS.second}"
                }
            } else {
                activeSeat = 0
            }
        }

        // Contract Rummy & Canasta bot turn
        if ((gameMode == GameMode.CONTRACT_RUMMY || gameMode == GameMode.CANASTA) && activeSeat != 0) {
            rivalActionTag = activeSeat to "Drew Stock"
            delay(1100)
            val hand = hands.getOrElse(activeSeat) { emptyList() }
            val drawn = stockPile.firstOrNull()
            if (drawn != null) stockPile = stockPile.drop(1)
            val nextH = hand + listOfNotNull(drawn)
            val drop = nextH.lastOrNull()
            val finalH = if (drop != null) nextH.dropLast(1) else nextH
            if (drop != null) {
                centerPile = centerPile + drop
                rmLastSeat = activeSeat
                rivalActionTag = activeSeat to "Dropped ${drop.rank.label}${drop.suit.symbol}"
                banner = "${seatLabelFor(activeSeat)} discarded ${drop.rank.label}${drop.suit.symbol}"
            }
            hands = hands.mapIndexed { i, h -> if (i == activeSeat) finalH else h }
            if (finalH.isEmpty() || stockPile.isEmpty()) {
                val won = rmMelds.count { it.owner % 2 == 0 } >= rmMelds.count { it.owner % 2 == 1 }
                summaryInfo = won to "Round Complete · Melds ${rmMelds.size}"
                onMatchFinished(won)
            } else {
                activeSeat = (activeSeat + 1) % seatCount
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

    val showHouseDealer = gameMode == GameMode.THREE_CARD_POKER
    val hasOuterRivals = seatCount > 1 && gameMode != GameMode.SEVEN_UP_DOWN && gameMode != GameMode.THREE_CARD_POKER
    val rivalPartition = remember(hasOuterRivals, seatCount, isLandscape) {
        if (hasOuterRivals) partitionRivalSeats(seatCount, isLandscape)
        else RivalSeatPartition(null, emptyList(), null)
    }

    @Composable
    fun NewGameSeatWidget(seatIdx: Int, speechAlign: Alignment.Horizontal) {
        val rAvatar = rivalAvatars.getOrElse(seatIdx - 1) { CharacterAvatar.FELIX }
        val rCount = if (gameMode == GameMode.THOSO && thosoPhase == "draft") {
            thosoStacks.getOrElse(seatIdx) { emptyList() }.size
        } else {
            hands.getOrNull(seatIdx)?.size ?: 0
        }
        val rTurn = activeSeat == seatIdx && summaryInfo == null
        val statText = when {
            gameMode == GameMode.THOSO && thosoPhase == "draft" -> "${rCount} st"
            gameMode == GameMode.OMAHA -> "4 Hole"
            else -> "${rCount}c"
        }
        val seatSpeech = rivalActionTag?.takeIf { it.first == seatIdx }?.second
            ?: if (rTurn) "Playing..." else null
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
            allowTapEmote = true
        )
    }

    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape,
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
                SuitRichText(
                    text = if (isLandscape) "${gameMode.title} · ${gameMode.orientationTag(requestedPlayers)}" else gameMode.title,
                    color = DeckColors.GoldAccent,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 12.5.sp,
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())
            ) {
                if (gameMode.maxPlayers > gameMode.minPlayers) {
                    gameMode.allowedSeatCounts().forEach { s ->
                        ParlorHeaderChip(
                            label = "${s}P",
                            primary = s == effectivePlayers,
                            onClick = { onSelectPlayerCount(s) }
                        )
                    }
                }
                if (gameMode.isMultiplayer) {
                    ParlorHeaderChip(label = "Host", primary = true, onClick = onHostWifi)
                    ParlorHeaderChip(label = "Join", onClick = onJoinWifi)
                }
                ParlorHeaderChip(label = "Rules", onClick = { rulesOpen = true })
                ParlorHeaderChip(
                    label = "Lobby",
                    accentColor = Color.White.copy(alpha = 0.45f),
                    textColor = Color.White,
                    onClick = onExitLobby
                )
            }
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
                    val dealerAvatar = rivalAvatars.firstOrNull() ?: CharacterAvatar.ACE_MAVERICK
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        RivalSeatPod(
                            avatar = dealerAvatar,
                            displayName = "${dealerAvatar.displayName.substringBefore(" ")} (Dealer)",
                            statLabel = "Q+ Qual",
                            cardCount = if (tcpPhase == "decision") 3 else 0,
                            mood = if (tcpPhase == "decision") ToonMood.THINK else ToonMood.IDLE,
                            isTurn = false,
                            speech = null,
                            avatarSize = if (isLandscape) 78.dp else 88.dp,
                            compactHorizontal = false,
                            allowTapEmote = true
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
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = when {
                    summaryInfo?.first == true -> ToonMood.HAPPY
                    summaryInfo?.first == false -> ToonMood.SHOCK
                    activeSeat == 0 -> playerMood
                    else -> ToonMood.IDLE
                },
                isTurn = activeSeat == 0 && summaryInfo == null,
                speech = if (activeSeat == 0) playerSpeech else null,
                avatarSize = if (isLandscape) 78.dp else 86.dp,
                onTapCharacter = {
                    val next = ToonMood.entries[(ToonMood.entries.indexOf(playerMood) + 1) % ToonMood.entries.size]
                    playerMood = next
                    playerSpeech = next.lineFor(playerAvatar)
                }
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
                    LazyRow(horizontalArrangement = Arrangement.spacedBy((-12).dp), modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(playerHand, key = { idx, _ -> handKeys.getOrElse(idx) { idx.toString() } }) { idx, card ->
                            val sel = idx in selectedIndices
                            val liftY by animateFloatAsState(
                                targetValue = if (sel) -16f else 0f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                                label = "panel_card_sel"
                            )
                            Box(
                                modifier = Modifier
                                    .animateItem()
                                    .graphicsLayer { translationY = liftY }
                                    .clickable {
                                        if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val isTrick = gameMode == GameMode.KAALI_TEERI || gameMode == GameMode.BID_WHIST || gameMode == GameMode.MINI_BRIDGE
                                        val trickTotal = if (gameMode == GameMode.KAALI_TEERI) seatCount else 4
                                        if (isTrick && phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && currentTrick.size < trickTotal) {
                                            val lead = currentTrick.firstOrNull()?.card?.suit
                                            if (card in botEngine.legalTrickCards(playerHand, lead)) {
                                                if (gameMode == GameMode.KAALI_TEERI && card.suit == ktPartnerSuit && card.rank == ktPartnerRank) ktPartnerSeat = 0
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h - card else h }
                                                currentTrick = currentTrick + TrickPlay(0, card); playedIds = playedIds + card.id
                                                activeSeat = 1
                                            } else heldRule = "Follow led suit (${lead?.symbol ?: ""})!"
                                        } else if (gameMode == GameMode.PALACE && activeSeat == 0) {
                                            if (NewGamesEngines.isPalaceLegal(card, centerPile)) {
                                                centerPile = if (card.rank == Rank.TEN) emptyList() else centerPile + card
                                                palLastSeat = if (card.rank == Rank.TEN) null else 0
                                                var nh = playerHand.filterIndexed { i, _ -> i != idx }
                                                var st = stockPile
                                                while (nh.size < 3 && st.isNotEmpty()) { nh = nh + st.first(); st = st.drop(1) }
                                                stockPile = st
                                                hands = hands.mapIndexed { i, h -> if (i == 0) nh else h }
                                                if (nh.isEmpty() && palUp[0].isEmpty() && palBlind[0].isEmpty()) {
                                                    summaryInfo = true to "Palace Cleared!"; onMatchFinished(true)
                                                } else activeSeat = (if (card.rank == Rank.TEN) 0 else if (card.rank == Rank.EIGHT) 2 else 1) % seatCount
                                            }
                                        } else if (gameMode == GameMode.CRIBBAGE && crbPhase == "pegging" && activeSeat == 0) {
                                            if (crbPegSum + NewGamesEngines.cribPip(card.rank) <= 31) {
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
                                                    summaryInfo = true to "Cribbage 121 Victory!"
                                                    onMatchFinished(true)
                                                } else if (nextPHand.isEmpty() && hands[1].isEmpty() && crbStarter != null) {
                                                    val pPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.first, crbStarter!!)
                                                    val bPts = NewGamesEngines.scoreCribbageHand(crbSavedHands.second, crbStarter!!)
                                                    val cPts = NewGamesEngines.scoreCribbageHand(crbCrib, crbStarter!!)
                                                    val finalS = (nextScores.first + pPts + cPts) to (nextScores.second + bPts)
                                                    crbScores = finalS
                                                    if (finalS.first >= 121 || finalS.second >= 121) {
                                                        val won = finalS.first >= finalS.second
                                                        summaryInfo = won to "Final Cribbage: ${finalS.first} vs ${finalS.second}"
                                                        onMatchFinished(won)
                                                    } else {
                                                        crbPhase = "showdown"
                                                        banner = "Showdown Hand +$pPts · Crib +$cPts · Total ${finalS.first}–${finalS.second}"
                                                    }
                                                } else {
                                                    activeSeat = 1
                                                }
                                            }
                                        } else if (gameMode == GameMode.THOSO && thosoPhase == "bhabhi" && activeSeat == 0 && thosoPending == null) {
                                            val mustAce = thosoOpeningTrick && currentTrick.isEmpty() && playerHand.any { it.suit == Suit.SPADES && it.rank == Rank.ACE }
                                            val lead = currentTrick.firstOrNull()?.card?.suit
                                            val hasLead = lead != null && playerHand.any { it.suit == lead }
                                            val ok = if (mustAce) card.suit == Suit.SPADES && card.rank == Rank.ACE else (!hasLead || card.suit == lead)
                                            if (ok) playThosoBhabhiCard(0, card)
                                            else heldRule = if (mustAce) "Lead Ace of Spades (♠A) first!" else "Follow led suit (${lead?.symbol ?: ""})!"
                                        } else {
                                            selectedIndices = if (sel) selectedIndices - idx else selectedIndices + idx
                                        }
                                    }
                            ) {
                                OriginalPlayingCardView(card = card, isPlayable = true, cardWidth = if (isLandscape) 48.dp else 60.dp)
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF0A2218).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when (gameMode) {
                            GameMode.SEVEN_UP_DOWN -> "${playerAvatar.displayName} · Stake $betAmount Chips · Streak $sudStreak"
                            GameMode.THREE_CARD_POKER -> "${playerAvatar.displayName} · Ante $betAmount Chips · Q+ Qualifies"
                            else -> "Draft Phase · Tap Deck on felt to draw & pass chains"
                        },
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
                        GameMode.SEVEN_UP_DOWN -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(25, 50, 100, 250).forEach { amt ->
                                    Button(
                                        onClick = { betAmount = amt },
                                        colors = ButtonDefaults.buttonColors(containerColor = if (betAmount == amt) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) { Text("$amt", color = if (betAmount == amt) DeckColors.InkDark else Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                FaceDownCardView(cardBack = saveState.cardBack, cardWidth = feltCardW)
                                sudLastCard?.let { SmoothTrickCard(card = it, cardWidth = feltCardW) }
                            }
                            Text("Streak: $sudStreak", color = DeckColors.GoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                            ) {
                                listOf("down" to "7 Down (<7)", "seven" to "Lucky 7 (4x)", "up" to "7 Up (>7)").forEach { (kind, label) ->
                                    Button(
                                        onClick = {
                                            val deck = if (stockPile.isEmpty()) DeckFactory.standardShuffled() else stockPile
                                            val c = deck.first(); stockPile = deck.drop(1); sudLastCard = c
                                            val v = if (c.rank == Rank.ACE) 1 else c.rank.power
                                            val hit = (kind == "down" && v < 7) || (kind == "seven" && v == 7) || (kind == "up" && v > 7)
                                            sudStreak = if (hit) sudStreak + 1 else 0
                                            banner = "Flipped ${c.rank.label}${c.suit.symbol} · ${if (hit) "WON!" else "Missed"}"
                                            onMatchFinished(hit)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = if (kind == "seven") DeckColors.GoldAccent else DeckColors.FeltSurface),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.weight(1f).height(if (isLandscape) 30.dp else 36.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (kind == "seven") DeckColors.InkDark else Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        GameMode.THREE_CARD_POKER -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(25, 50, 100).forEach { a ->
                                    OutlinedButton(
                                        onClick = { if (tcpPhase != "decision") betAmount = a },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Text("Ante $a", color = if (betAmount == a) DeckColors.GoldAccent else Color.White, fontSize = 10.sp)
                                    }
                                }
                            }
                            if (tcpPhase != "bet") {
                                if (isLandscape) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("Dealer (${if (tcpPhase == "showdown") NewGamesEngines.evaluateThreeCard(tcpDealer).label else "Q+ Qual"})", color = Color.White, fontSize = 9.5.sp)
                                            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                                tcpDealer.forEach { c ->
                                                    if (tcpPhase == "showdown") SmoothTrickCard(card = c, isCompactTrick = true, cardWidth = feltCardW)
                                                    else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = feltCardW)
                                                }
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text("You (${NewGamesEngines.evaluateThreeCard(tcpPlayer).label})", color = DeckColors.GoldAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                                tcpPlayer.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = true, isCompactTrick = true, cardWidth = feltCardW) }
                                            }
                                        }
                                    }
                                } else {
                                    Text("Dealer (${if (tcpPhase == "showdown") NewGamesEngines.evaluateThreeCard(tcpDealer).label else "Q+ Qualifies"})", color = Color.White, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        tcpDealer.forEach { c ->
                                            if (tcpPhase == "showdown") SmoothTrickCard(card = c, isCompactTrick = true, cardWidth = feltCardW)
                                            else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = feltCardW)
                                        }
                                    }
                                    Text("Your Hand (${NewGamesEngines.evaluateThreeCard(tcpPlayer).label})", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        tcpPlayer.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = true, isCompactTrick = true, cardWidth = feltCardW) }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (tcpPhase != "decision") {
                                    Button(
                                        onClick = {
                                            val d = DeckFactory.standardShuffled()
                                            tcpPlayer = d.take(3); tcpDealer = d.drop(3).take(3); tcpPhase = "decision"
                                            banner = "3 Cards dealt! Play or Fold?"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Deal 3 Cards", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            tcpPhase = "showdown"
                                            val pe = NewGamesEngines.evaluateThreeCard(tcpPlayer)
                                            val de = NewGamesEngines.evaluateThreeCard(tcpDealer)
                                            val qual = de.tier >= 2 || tcpDealer.maxOf { it.rank.power } >= 12
                                            val won = !qual || pe.score >= de.score
                                            banner = if (!qual) "Dealer failed to qualify · Ante Paid!" else if (won) "${pe.label} beat ${de.label}!" else "${de.label} won"
                                            onMatchFinished(won)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Play (+$betAmount)", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { tcpPhase = "showdown"; banner = "Folded Ante."; onMatchFinished(false) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("Fold", color = Color.White, fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }

                        GameMode.OMAHA -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                                val pBest = NewGamesEngines.evaluateOmahaStrict(playerHand, b5)
                                                val topOpp = hands.drop(1).maxOf { NewGamesEngines.evaluateOmahaStrict(it, b5).score }
                                                val won = pBest.score >= topOpp
                                                summaryInfo = won to "Your Strict 2+3 Hand: ${pBest.label}"
                                                onMatchFinished(won)
                                            }
                                        }
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                        Text(if (omahaStreet == "river") "Showdown" else "Check / Next Street", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(onClick = { omahaPot += 50 }) { Text("Bet +50", color = Color.White, fontSize = 11.sp) }
                                }
                            }
                        }

                        GameMode.SEEP -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Team Score ${teamPts.first} – ${teamPts.second} · Floor Cards", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                            OriginalPlayingCardView(card = grp.cards.first(), isPlayable = sel, isCompactTrick = true)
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
                                                if (sweep > 0) seepSweeps += 1
                                                val pts = (targets.flatMap { it.cards } + c).sumOf { NewGamesEngines.seepPoints(it) } + sweep
                                                teamPts = (teamPts.first + pts) to teamPts.second
                                                seepFloor = nextF
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx != handIdx } else h }
                                                selectedIndices = emptySet(); seepSelectedFloorIds = emptySet()
                                                activeSeat = 1 % seatCount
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
                                            seepFloor = seepFloor + SeepFloorPile("fl-${System.nanoTime()}", listOf(c), NewGamesEngines.seepValue(c.rank))
                                            hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx != handIdx } else h }
                                            selectedIndices = emptySet(); seepSelectedFloorIds = emptySet()
                                            activeSeat = 1 % seatCount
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
                                CompassTrickArena(
                                    plays = currentTrick.map { it.seatIndex to it.card },
                                    totalPlayers = trickSeatsTotal,
                                    isLandscape = isLandscape,
                                    seatLabel = { seatLabelFor(it) },
                                    winningSeat = trickHoldWinSeat,
                                    emptyPrompt = if (activeSeat == 0) "Tap a card to lead" else "Waiting for ${seatLabelFor(activeSeat)}...",
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (gameMode == GameMode.MINI_BRIDGE && mbDummyOpen) {
                                        val dummy = hands.getOrElse(2) { emptyList() }
                                        Text("Dummy North (${dummy.size})${if (activeSeat == 2) " — Tap Dummy Card!" else ""}", color = DeckColors.EmeraldHighlight, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                                            itemsIndexed(dummy) { _, c ->
                                                val lead = currentTrick.firstOrNull()?.card?.suit
                                                val legal = activeSeat == 2 && trickHoldWinSeat == null && currentTrick.size < 4 && c in botEngine.legalTrickCards(dummy, lead)
                                                Box(modifier = Modifier.clickable(enabled = legal) {
                                                    hands = hands.mapIndexed { i, h -> if (i == 2) h - c else h }
                                                    currentTrick = currentTrick + TrickPlay(2, c)
                                                    playedIds = playedIds + c.id
                                                    activeSeat = 3
                                                }) {
                                                    OriginalPlayingCardView(card = c, isPlayable = legal, isCompactTrick = true, cardWidth = if (isLandscape) 36.dp else 48.dp)
                                                }
                                            }
                                        }
                                    }
                                    val trickSeatsTotal = if (gameMode == GameMode.KAALI_TEERI) seatCount else 4
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                                cardWidth = feltCardW,
                                                badgeLabel = if (isWin) "WIN" else if (isLast) "NEW" else null
                                            )
                                        }
                                        if (currentTrick.isEmpty()) Text(if (activeSeat == 0 || activeSeat == 2) "Your lead" else "Waiting for ${seatLabelFor(activeSeat)}...", color = Color.White.copy(alpha = 0.7f), fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }

                        GameMode.PALACE -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = feltCardW)
                                val topCenterCard = centerPile.lastOrNull()
                                if (topCenterCard != null) {
                                    val (px, py) = directionalEntryOffset(palLastSeat ?: 0, seatCount)
                                    SmoothTrickCard(
                                        card = topCenterCard,
                                        isCompactTrick = true,
                                        seatLabel = palLastSeat?.let { seatLabelFor(it) },
                                        entryOffsetX = px,
                                        entryOffsetY = py,
                                        isLatest = palLastSeat != null,
                                        cardWidth = feltCardW
                                    )
                                } else {
                                    Text("Empty Pile", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (palUp.firstOrNull().orEmpty().isNotEmpty()) "Armor:" else "Blind:", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
                                val myUp = palUp.firstOrNull().orEmpty()
                                val myBlind = palBlind.firstOrNull().orEmpty()
                                if (myUp.isNotEmpty()) {
                                    myUp.forEach { c ->
                                        val open = activeSeat == 0 && playerHand.isEmpty() && stockPile.isEmpty()
                                        Box(modifier = Modifier.clickable(enabled = open && NewGamesEngines.isPalaceLegal(c, centerPile)) {
                                            centerPile = if (c.rank == Rank.TEN) emptyList() else centerPile + c
                                            palLastSeat = if (c.rank == Rank.TEN) null else 0
                                            palUp = palUp.mapIndexed { i, u -> if (i == 0) u - c else u }
                                            activeSeat = (if (c.rank == Rank.TEN) 0 else if (c.rank == Rank.EIGHT) 2 else 1) % seatCount
                                        }) { OriginalPlayingCardView(card = c, isPlayable = open, isCompactTrick = true) }
                                    }
                                } else {
                                    myBlind.forEach { c ->
                                        val openBlind = activeSeat == 0 && playerHand.isEmpty() && stockPile.isEmpty() && myUp.isEmpty()
                                        Box(modifier = Modifier.clickable(enabled = openBlind) {
                                            palBlind = palBlind.mapIndexed { i, b -> if (i == 0) b - c else b }
                                            if (NewGamesEngines.isPalaceLegal(c, centerPile)) {
                                                centerPile = if (c.rank == Rank.TEN) emptyList() else centerPile + c
                                                palLastSeat = if (c.rank == Rank.TEN) null else 0
                                                if (palBlind[0].isEmpty()) {
                                                    summaryInfo = true to "Palace Cleared!"
                                                    onMatchFinished(true)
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
                                    OutlinedButton(onClick = {
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + centerPile else h }
                                        centerPile = emptyList(); palLastSeat = null; activeSeat = 1 % seatCount
                                    }) { Text("Pick Up (${centerPile.size})", color = Color.White, fontSize = 10.sp) }
                                }
                            }
                        }

                        GameMode.BIG_TWO -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val activeBt = btTablePlay
                            if (activeBt != null) {
                                Text(
                                    "Played by ${seatLabelFor(activeBt.first)} · ${activeBt.third.label}",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                            cardWidth = feltCardW
                                        )
                                    }
                                } else {
                                    Text("Open Table · Play 1–5 Cards", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                                }
                            }
                            if (activeSeat == 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = selectedIndices.isNotEmpty(),
                                        onClick = {
                                            val picked = selectedIndices.sorted().map { playerHand[it] }
                                            val combo = NewGamesEngines.evaluateBigTwo(picked)
                                            if (combo != null && NewGamesEngines.beatsBigTwo(combo, btTablePlay?.third)) {
                                                val nextH = playerHand.filterIndexed { idx, _ -> idx !in selectedIndices }
                                                hands = hands.mapIndexed { i, h -> if (i == 0) nextH else h }
                                                btTablePlay = Triple(0, picked, combo); btPasses = 0; selectedIndices = emptySet()
                                                if (nextH.isEmpty()) { summaryInfo = true to "Big Two Champion!"; onMatchFinished(true) }
                                                else activeSeat = 1
                                            } else banner = "Invalid or too low combo!"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                    ) { Text("Play (${selectedIndices.size})", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                    if (btTablePlay != null && btTablePlay?.first != 0) {
                                        OutlinedButton(onClick = {
                                            selectedIndices = emptySet()
                                            val np = btPasses + 1
                                            if (np >= 3) { activeSeat = btTablePlay!!.first; btTablePlay = null; btPasses = 0 }
                                            else { btPasses = np; activeSeat = 1 }
                                        }) { Text("Pass", color = Color.White, fontSize = 11.sp) }
                                    }
                                }
                            }
                        }

                        GameMode.YANIV -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val mySum = playerHand.sumOf { NewGamesEngines.yanivValue(it) }
                            Text("Hand Sum: $mySum pts (≤7 Calls Yaniv!)", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && ynStep == "draw") {
                                    val c = stockPile.firstOrNull()
                                    if (c != null) { stockPile = stockPile.drop(1); hands = hands.mapIndexed { i, h -> if (i == 0) h + c else h } }
                                    ynStep = "discard"; activeSeat = 1 % seatCount
                                }) { FaceDownCardView(isSmall = true, cardBack = saveState.cardBack) }
                                ynPrevDiscard?.let { prev ->
                                    Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && ynStep == "draw") {
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + prev else h }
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
                                                ynPrevDiscard = centerPile.lastOrNull()
                                                centerPile = centerPile + picked
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx !in selectedIndices } else h }
                                                selectedIndices = emptySet(); ynStep = "draw"
                                            } else banner = "Pick Single, Set, or 3+ Run"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                    ) { Text("Discard (${selectedIndices.size})", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    if (mySum <= 7) {
                                        Button(onClick = {
                                            val sums = hands.map { h -> h.sumOf { NewGamesEngines.yanivValue(it) } }
                                            val won = sums.drop(1).all { it > mySum }
                                            summaryInfo = won to (if (won) "YANIV! ($mySum)" else "ASSAF! Rival matched ≤$mySum")
                                            onMatchFinished(won)
                                        }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight)) {
                                            Text("Call YANIV!", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        GameMode.CRIBBAGE -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Pegs: You ${crbScores.first}/121 vs Rival ${crbScores.second}/121 · Count $crbPegSum/31", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                centerPile.forEachIndexed { idx, pegged ->
                                    val isLastPeg = idx == centerPile.lastIndex
                                    val (cx, cy) = directionalEntryOffset(crbLastSeat ?: 0, 2)
                                    if (isLastPeg) {
                                        SmoothTrickCard(
                                            card = pegged,
                                            isCompactTrick = true,
                                            seatLabel = crbLastSeat?.let { "${seatLabelFor(it)} · Latest" },
                                            entryOffsetX = cx,
                                            entryOffsetY = cy,
                                            isLatest = true
                                        )
                                    } else {
                                        OriginalPlayingCardView(card = pegged, isPlayable = true, isCompactTrick = true)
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
                                        selectedIndices = emptySet(); crbPhase = "pegging"; activeSeat = 1
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                ) { Text("Send 2 to Crib (${selectedIndices.size}/2)", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            } else if (crbPhase == "pegging" && activeSeat == 0 && playerHand.all { crbPegSum + NewGamesEngines.cribPip(it.rank) > 31 }) {
                                OutlinedButton(onClick = {
                                    crbScores = crbScores.first to (crbScores.second + 1)
                                    centerPile = emptyList()
                                    crbPegSum = 0
                                    banner = "Go (+1 to Rival) · Count reset to 0"
                                    activeSeat = 1
                                }) { Text("Say Go", color = Color.White, fontSize = 11.sp) }
                            } else if (crbPhase == "showdown") {
                                Button(onClick = { dealEpoch += 1 }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                    Text("Next Cribbage Hand", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                        onClick = { thosoOption2 = false },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Text("Opt 1 (+1·A→2)", color = if (!thosoOption2) DeckColors.GoldAccent else Color.White, fontSize = 10.sp)
                                    }
                                    OutlinedButton(
                                        enabled = canFlipOpt,
                                        onClick = { thosoOption2 = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                        modifier = Modifier.height(26.dp)
                                    ) {
                                        Text("Opt 2 (±1·A→K/2)", color = if (thosoOption2) DeckColors.GoldAccent else Color.White, fontSize = 10.sp)
                                    }
                                }
                            }
                            if (thosoPhase == "draft") {
                                val passCard = thosoDrawn ?: if (thosoChain) thosoStacks[0].lastOrNull() else null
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
                                                val nextStacks = thosoStacks.map { it.toMutableList() }
                                                if (thosoDrawn != null) {
                                                    nextStacks[seat].add(cardToPass)
                                                    thosoDrawn = null
                                                } else {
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
                                                    banner = "Chain! Pass your top ${nextTop.rank.label} or End Turn"
                                                } else {
                                                    thosoChain = false
                                                    if (stockPile.isEmpty()) enterThosoPhase2(nextStacks) else activeSeat = 1 % seatCount
                                                }
                                            }
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                                                Text("${seatLabelFor(seat)} (${st.size})", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                if (top != null) OriginalPlayingCardView(card = top, isPlayable = isMatch, isCompactTrick = true)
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
                                            val nextStacks = thosoStacks.mapIndexed { i, st -> if (i == 0) st + c else st }
                                            thosoStacks = nextStacks
                                            if (stockPile.isEmpty()) enterThosoPhase2(nextStacks) else activeSeat = 1 % seatCount
                                        } else {
                                            thosoDrawn = c
                                            banner = "Drew ${c.rank.label}${c.suit.symbol} · Tap matching Seat above!"
                                        }
                                    }) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            FaceDownCardView(isSmall = true, cardBack = saveState.cardBack)
                                            Text("Deck ${stockPile.size}", color = DeckColors.GoldAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    thosoDrawn?.let { dc -> OriginalPlayingCardView(card = dc, isPlayable = true, isCompactTrick = true) }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("Your Stack (${thosoStacks.firstOrNull()?.size ?: 0})", color = Color.White, fontSize = 9.sp)
                                        thosoStacks.firstOrNull()?.lastOrNull()?.let { OriginalPlayingCardView(card = it, isPlayable = thosoChain, isCompactTrick = true) }
                                    }
                                    if (thosoChain) {
                                        OutlinedButton(onClick = {
                                            thosoChain = false
                                            if (stockPile.isEmpty()) enterThosoPhase2(thosoStacks) else activeSeat = 1 % seatCount
                                        }) { Text("End Turn", color = Color.White, fontSize = 10.sp) }
                                    }
                                }
                            } else {
                                val thosoPendingSnap = thosoPending
                                CompassTrickArena(
                                    plays = currentTrick.map { it.seatIndex to it.card },
                                    totalPlayers = seatCount,
                                    isLandscape = isLandscape,
                                    seatLabel = { seatLabelFor(it) },
                                    winningSeat = if (thosoPendingSnap?.isThoso == false) thosoPendingSnap.pickupSeat else null,
                                    pickupSeat = if (thosoPendingSnap?.isThoso == true) thosoPendingSnap.pickupSeat else null,
                                    emptyPrompt = if (activeSeat == 0) "Your lead (♠A starts)" else "${seatLabelFor(activeSeat)} leads...",
                                    modifier = Modifier.weight(1f).fillMaxWidth()
                                )
                            }
                        }

                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Melds: ${rmMelds.size} · Stock: ${stockPile.size}", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && rmStep == "draw") {
                                    val c = stockPile.firstOrNull()
                                    if (c != null) { stockPile = stockPile.drop(1); hands = hands.mapIndexed { i, h -> if (i == 0) h + c else h } }
                                    rmStep = "act"
                                }) { FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = feltCardW) }
                                centerPile.lastOrNull()?.let { top ->
                                    val (rx, ry) = directionalEntryOffset(rmLastSeat ?: 0, seatCount)
                                    Box(modifier = Modifier.clickable(enabled = activeSeat == 0 && rmStep == "draw") {
                                        val take = if (gameMode == GameMode.CANASTA) centerPile else listOf(top)
                                        centerPile = if (gameMode == GameMode.CANASTA) emptyList() else centerPile.dropLast(1)
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + take else h }
                                        rmStep = "act"
                                    }) {
                                        SmoothTrickCard(
                                            card = top,
                                            isCompactTrick = true,
                                            seatLabel = rmLastSeat?.let { seatLabelFor(it) },
                                            entryOffsetX = rx,
                                            entryOffsetY = ry,
                                            isLatest = rmLastSeat != null,
                                            cardWidth = feltCardW
                                        )
                                    }
                                }
                            }
                            if (activeSeat == 0 && rmStep == "act") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = selectedIndices.size >= 3,
                                        onClick = {
                                            val picked = selectedIndices.sorted().map { playerHand[it] }
                                            val ok = if (gameMode == GameMode.CANASTA) NewGamesEngines.isValidCanastaMeld(picked) else NewGamesEngines.isValidRummyMeld(picked, 3)
                                            if (ok) {
                                                rmMelds = rmMelds + RummyMeldGroup(0, picked, "Meld")
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { idx, _ -> idx !in selectedIndices } else h }
                                                selectedIndices = emptySet()
                                            } else banner = "Invalid meld combination!"
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight)
                                    ) { Text("Meld (${selectedIndices.size})", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    Button(
                                        enabled = selectedIndices.size == 1,
                                        onClick = {
                                            val dropIdx = selectedIndices.first()
                                            val drop = playerHand[dropIdx]
                                            val nextH = playerHand.filterIndexed { idx, _ -> idx != dropIdx }
                                            centerPile = centerPile + drop
                                            rmLastSeat = 0
                                            hands = hands.mapIndexed { i, h -> if (i == 0) nextH else h }
                                            selectedIndices = emptySet(); rmStep = "draw"
                                            if (nextH.isEmpty()) { summaryInfo = true to "Cleared Hand First!"; onMatchFinished(true) }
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
            onPlayAgain = { dealEpoch += 1 },
            onLobby = onExitLobby
        )
    }
}

private data class PendingThosoResolution(
    val nextHands: List<List<PlayingCard>>,
    val nextOut: List<Int>,
    val isThoso: Boolean,
    val targetSeat: Int,
    val pickupSeat: Int,
    val pickupCount: Int,
    val matchWon: Boolean?
)
