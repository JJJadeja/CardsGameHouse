package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.engine.*
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay
import kotlin.math.abs

fun GameMode.isRummySheddingMode(): Boolean = when (this) {
    GameMode.INDIAN_RUMMY,
    GameMode.GIN_RUMMY,
    GameMode.MARRIAGE_21,
    GameMode.SATTE_PE_SATTA,
    GameMode.PRESIDENT,
    GameMode.CRAZY_8S,
    GameMode.UNO,
    GameMode.THIRTY_ONE -> true
    else -> false
}

@Composable
fun RummySheddingPanel(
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
    val rivalAvatars = remember(playerAvatar) { prioritizedRivals(playerAvatar) }

    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    var rulesOpen by remember { mutableStateOf(false) }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var arrangeStyleIdx by remember(gameMode) { mutableIntStateOf(0) }
    val availableStyles = remember(gameMode) { gameMode.availableArrangeStyles() }
    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var rivalActionTag by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Int, String>?>(null) }
    var transferEvent by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<String, Boolean>?>(null) }

    val dealDeck = remember(gameMode, effectivePlayers, dealEpoch) {
        DeckFactory.deckForMode(gameMode, effectivePlayers)
    }

    // Standard playing-card hands (non-UNO)
    var hands by remember(dealDeck) {
        val init: List<List<PlayingCard>> = when (gameMode) {
            GameMode.INDIAN_RUMMY -> List(effectivePlayers) { s -> dealDeck.subList(s * 13, (s + 1) * 13) }
            GameMode.GIN_RUMMY -> List(2) { s -> dealDeck.subList(s * 10, (s + 1) * 10) }
            GameMode.MARRIAGE_21 -> List(effectivePlayers) { s -> dealDeck.subList(s * 21, (s + 1) * 21) }
            GameMode.SATTE_PE_SATTA, GameMode.PRESIDENT -> List(effectivePlayers) { s ->
                dealDeck.filterIndexed { idx, _ -> idx % effectivePlayers == s }
            }
            GameMode.CRAZY_8S -> List(effectivePlayers) { s -> dealDeck.subList(s * 7, (s + 1) * 7) }
            GameMode.THIRTY_ONE -> List(effectivePlayers) { s -> dealDeck.subList(s * 3, (s + 1) * 3) }
            GameMode.UNO -> List(effectivePlayers) { emptyList() }
            else -> emptyList()
        }
        mutableStateOf<List<List<PlayingCard>>>(init)
    }
    var stock by remember(dealDeck) {
        val used = when (gameMode) {
            GameMode.INDIAN_RUMMY -> effectivePlayers * 13 + 1
            GameMode.GIN_RUMMY -> 21
            GameMode.MARRIAGE_21 -> effectivePlayers * 21 + 1
            GameMode.CRAZY_8S -> effectivePlayers * 7 + 1
            GameMode.THIRTY_ONE -> effectivePlayers * 3 + 1
            else -> dealDeck.size
        }
        mutableStateOf<List<PlayingCard>>(if (used < dealDeck.size) dealDeck.drop(used) else emptyList())
    }
    var discardPile by remember(dealDeck) {
        val firstIdx = when (gameMode) {
            GameMode.INDIAN_RUMMY -> effectivePlayers * 13
            GameMode.GIN_RUMMY -> 20
            GameMode.MARRIAGE_21 -> effectivePlayers * 21
            GameMode.CRAZY_8S -> effectivePlayers * 7
            GameMode.THIRTY_ONE -> effectivePlayers * 3
            else -> -1
        }
        mutableStateOf<List<PlayingCard>>(if (firstIdx in dealDeck.indices) listOf(dealDeck[firstIdx]) else emptyList())
    }
    val cutJokerCard = remember(dealDeck, gameMode) {
        when (gameMode) {
            GameMode.INDIAN_RUMMY -> dealDeck.getOrNull(effectivePlayers * 13 + 1)
            GameMode.MARRIAGE_21 -> dealDeck.getOrNull(effectivePlayers * 21 + 1)
            else -> null
        }
    }

    // Rummy / 31 turn sub-phase ("draw", "discard", or "declare")
    var drawDiscardPhase by remember(gameMode, dealEpoch) { mutableStateOf("draw") }
    var awaitingPlayerDeclare by remember(gameMode, dealEpoch) { mutableStateOf(false) }
    var draggingKey by remember(gameMode, dealEpoch) { mutableStateOf<String?>(null) }
    var dragMode by remember(gameMode, dealEpoch) { mutableStateOf("") }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var selectedArrangeKey by remember(gameMode, dealEpoch) { mutableStateOf<String?>(null) }
    var thirtyOneKnockedBy by remember(gameMode, dealEpoch) { mutableStateOf<Int?>(null) }
    var thirtyOneFinalLeft by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }

    // Satte Pe Satta suit ranges (7 down to 1, 7 up to 13)
    var satteBoard by remember(gameMode, dealEpoch) { mutableStateOf<Map<Suit, Pair<Int, Int>>>(emptyMap()) }

    // President state
    var presidentPile by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var presidentGroupSize by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }
    var presidentLastActor by remember(gameMode, dealEpoch) { mutableIntStateOf(-1) }
    var presidentPassed by remember(gameMode, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedIndices by remember(gameMode, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }

    // Crazy 8s state
    var crazySuit by remember(gameMode, dealEpoch) { mutableStateOf(discardPile.lastOrNull()?.suit ?: Suit.HEARTS) }
    var crazyDir by remember(gameMode, dealEpoch) { mutableIntStateOf(1) }
    var awaitingSuitPick by remember(gameMode, dealEpoch) { mutableStateOf(false) }

    // UNO dedicated 108-card state
    val unoInitBundle = remember(gameMode, effectivePlayers, dealEpoch) {
        if (gameMode == GameMode.UNO) {
            val uDeck = RummySheddingEngine.buildUnoDeck()
            val uHands = List(effectivePlayers) { s -> uDeck.subList(s * 7, (s + 1) * 7) }
            val startIdx = (effectivePlayers * 7 until uDeck.size).firstOrNull { uDeck[it].color != UnoColor.WILD } ?: (effectivePlayers * 7)
            val startCard = uDeck[startIdx]
            val restStock = uDeck.filterIndexed { idx, _ -> idx >= effectivePlayers * 7 && idx != startIdx }
            Triple(uHands, listOf(startCard), restStock)
        } else Triple(emptyList(), emptyList(), emptyList())
    }
    var unoHands by remember(unoInitBundle) { mutableStateOf(unoInitBundle.first) }
    var unoDiscard by remember(unoInitBundle) { mutableStateOf(unoInitBundle.second) }
    var unoStock by remember(unoInitBundle) { mutableStateOf(unoInitBundle.third) }
    var unoActiveColor by remember(unoInitBundle) { mutableStateOf(unoInitBundle.second.lastOrNull()?.color ?: UnoColor.RED) }
    var unoDir by remember(unoInitBundle) { mutableIntStateOf(1) }
    var unoShouted by remember(unoInitBundle) { mutableStateOf(false) }
    var awaitingUnoColor by remember(unoInitBundle) { mutableStateOf(false) }

    val initialSeat = remember(dealDeck, gameMode) {
        if (gameMode == GameMode.SATTE_PE_SATTA) {
            hands.indexOfFirst { h -> h.any { it.suit == Suit.HEARTS && it.rank == Rank.SEVEN } }.coerceAtLeast(0)
        } else 0
    }
    var activeSeat by remember(dealDeck, gameMode) { mutableIntStateOf(initialSeat) }
    var banner by remember(dealDeck, gameMode) {
        val msg = when (gameMode) {
            GameMode.INDIAN_RUMMY -> "13 Cards · Cut Joker: ${cutJokerCard?.rank?.label ?: "J"}! Draw Stock or Discard."
            GameMode.GIN_RUMMY -> "10 Cards · Draw Stock or Discard, Knock ≤ 10 or Gin!"
            GameMode.MARRIAGE_21 -> "21 Cards · Tiplu: ${cutJokerCard?.rank?.label ?: "J"}${cutJokerCard?.suit?.symbol ?: "♠"}! Build 3 Pure/Tunnellas."
            GameMode.SATTE_PE_SATTA -> if (initialSeat == 0) "You hold 7♥ — play 7♥ to start!" else "Seat $initialSeat starts with 7♥"
            GameMode.PRESIDENT -> "Climb Singles/Pairs/Trips (2 is highest & burns!)."
            GameMode.CRAZY_8S -> "Match ${crazySuit.symbol} or rank (${discardPile.lastOrNull()?.rank?.label ?: ""}), or play Wild 8!"
            GameMode.UNO -> "UNO 108-Deck · Match Color or Number! Tap SHOUT UNO at 2 cards!"
            GameMode.THIRTY_ONE -> "Build 31 in one Suit! Draw & Discard or Knock."
            else -> gameMode.title
        }
        mutableStateOf(msg)
    }

    fun finishMatch(won: Boolean, text: String) {
        if (summaryInfo == null) {
            summaryInfo = won to text
            playerMood = if (won) ToonMood.HAPPY else ToonMood.SHOCK
            playerSpeech = if (won) playerAvatar.happyLine else playerAvatar.shockLine
            onMatchFinished(won)
        }
    }

    fun seatLabel(idx: Int): String = if (idx == 0) saveState.playerName else rivalAvatars[(idx - 1) % rivalAvatars.size].displayName

    fun replenishStockIfEmpty() {
        if (stock.isEmpty() && discardPile.size > 1) {
            val top = discardPile.last()
            stock = discardPile.dropLast(1).shuffled()
            discardPile = listOf(top)
        }
    }

    fun replenishUnoIfEmpty() {
        if (unoStock.isEmpty() && unoDiscard.size > 1) {
            val top = unoDiscard.last()
            unoStock = unoDiscard.dropLast(1).shuffled()
            unoDiscard = listOf(top)
        }
    }

    // Bot Loop
    LaunchedEffect(activeSeat, drawDiscardPhase, summaryInfo, awaitingSuitPick, awaitingUnoColor, awaitingPlayerDeclare, dealEpoch) {
        if (activeSeat == 0 || summaryInfo != null || awaitingSuitPick || awaitingUnoColor || awaitingPlayerDeclare) return@LaunchedEffect
        val actingSeat = activeSeat
        val actorName = seatLabel(actingSeat).substringBefore(" ")
        delay(540L)
        when (gameMode) {
            GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21 -> {
                val h = hands[actingSeat].toMutableList()
                val topDiscard = discardPile.lastOrNull()
                val wildRank = cutJokerCard?.rank
                val tookDiscard = if (topDiscard != null && wildRank != null && topDiscard.rank == wildRank) {
                    discardPile = discardPile.dropLast(1)
                    h.add(topDiscard)
                    true
                } else {
                    replenishStockIfEmpty()
                    if (stock.isNotEmpty()) {
                        h.add(stock.first())
                        stock = stock.drop(1)
                    }
                    false
                }
                // Beat 1: Show clearly whether the rival drew from stock or picked the open discard
                hands = hands.mapIndexed { i, x -> if (i == actingSeat) h.toList() else x }
                val drawText = if (tookDiscard && topDiscard != null) {
                    "Took ${topDiscard.rank.label}${topDiscard.suit.symbol}"
                } else {
                    "Drew Stock"
                }
                rivalActionTag = actingSeat to drawText
                transferEvent = (if (tookDiscard && topDiscard != null) "$actorName took ${topDiscard.rank.label}${topDiscard.suit.symbol}" else "$actorName drew from Stock") to true
                banner = "$actorName $drawText..."
                delay(560L)

                if (gameMode == GameMode.INDIAN_RUMMY) {
                    val eval = RummySheddingEngine.evaluateIndianRummy(h, wildRank ?: Rank.JACK)
                    if (eval.canDeclareIndian) {
                        rivalActionTag = actingSeat to "DECLARED!"
                        transferEvent = null
                        finishMatch(false, "${seatLabel(actingSeat)} declared valid Indian Rummy Show!")
                        return@LaunchedEffect
                    }
                } else if (gameMode == GameMode.GIN_RUMMY) {
                    val (dw, _) = RummySheddingEngine.evaluateGinRummy(h.dropLast(1))
                    if (dw <= 6 && h.size >= 11) {
                        val dropIdx = RummySheddingEngine.chooseWorstDiscard(h, null)
                        val rem = h.filterIndexed { i, _ -> i != dropIdx }
                        val finalDw = RummySheddingEngine.evaluateGinRummy(rem).first
                        if (finalDw <= 8) {
                            val myDw = RummySheddingEngine.evaluateGinRummy(hands[0]).first
                            val won = myDw < finalDw
                            rivalActionTag = actingSeat to "KNOCK ($finalDw)!"
                            transferEvent = null
                            finishMatch(won, "${seatLabel(actingSeat)} knocked ($finalDw dw) vs your $myDw dw!")
                            return@LaunchedEffect
                        }
                    }
                } else if (gameMode == GameMode.MARRIAGE_21) {
                    val tiplu = cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK)
                    val m = RummySheddingEngine.evaluateMarriage21(h.dropLast(1), tiplu)
                    if (m.validAllMelds) {
                        rivalActionTag = actingSeat to "MARRIAGE!"
                        transferEvent = null
                        finishMatch(false, "${seatLabel(actingSeat)} declared 21-Card Marriage (${m.maalPoints} Maal)!")
                        return@LaunchedEffect
                    }
                }
                // Beat 2: Discard and highlight the dropped card
                val dropIdx = RummySheddingEngine.chooseWorstDiscard(h, if (gameMode == GameMode.GIN_RUMMY) null else wildRank)
                val dropped = h.removeAt(dropIdx)
                discardPile = discardPile + dropped
                hands = hands.mapIndexed { i, x -> if (i == actingSeat) h.toList() else x }
                val cardStr = "${dropped.rank.label}${dropped.suit.symbol}"
                rivalActionTag = actingSeat to "Dropped $cardStr"
                transferEvent = "$actorName dropped $cardStr" to false
                banner = "$actorName dropped $cardStr"
                delay(480L)
                transferEvent = null
                activeSeat = (actingSeat + 1) % effectivePlayers
                if (activeSeat == 0) drawDiscardPhase = "draw"
            }

            GameMode.SATTE_PE_SATTA -> {
                val h = hands[activeSeat]
                val legal = RummySheddingEngine.satteLegalCards(h, satteBoard)
                if (legal.isNotEmpty()) {
                    val play = legal.first()
                    val b = satteBoard.toMutableMap()
                    val cur = b[play.suit]
                    b[play.suit] = if (cur == null) 7 to 7 else minOf(cur.first, play.rank.power) to maxOf(cur.second, play.rank.power)
                    satteBoard = b
                    val rem = h.filterNot { it == play }
                    hands = hands.mapIndexed { i, x -> if (i == activeSeat) rem else x }
                    banner = "${seatLabel(activeSeat)} placed ${play.rank.label}${play.suit.symbol}"
                    rivalActionTag = actingSeat to "Played ${play.rank.label}${play.suit.symbol}"
                    if (rem.isEmpty()) {
                        finishMatch(false, "${seatLabel(activeSeat)} emptied their hand in Satte Pe Satta!")
                        return@LaunchedEffect
                    }
                } else {
                    banner = "${seatLabel(activeSeat)} has no chain play · Pass"
                    rivalActionTag = actingSeat to "Pass"
                }
                activeSeat = (activeSeat + 1) % effectivePlayers
            }

            GameMode.PRESIDENT -> {
                val h = hands[activeSeat]
                val topRankPower = presidentPile.lastOrNull()?.let { RummySheddingEngine.presidentPower(it.rank) } ?: 0
                val neededCount = if (presidentPile.isEmpty()) 1 else presidentGroupSize
                val groups = h.groupBy { it.rank }.entries
                    .filter { it.value.size >= neededCount && RummySheddingEngine.presidentPower(it.key) > topRankPower }
                    .sortedBy { RummySheddingEngine.presidentPower(it.key) }
                val choice = groups.firstOrNull()?.value?.take(neededCount)
                if (choice != null) {
                    val rem = h.toMutableList().apply { choice.forEach { remove(it) } }
                    hands = hands.mapIndexed { i, x -> if (i == activeSeat) rem else x }
                    presidentLastActor = activeSeat
                    presidentPassed = emptySet()
                    if (choice[0].rank == Rank.TWO) {
                        presidentPile = emptyList()
                        presidentGroupSize = 0
                        banner = "${seatLabel(activeSeat)} burned the pile with 2!"
                        rivalActionTag = actingSeat to "Burned 2!"
                        if (rem.isEmpty()) {
                            finishMatch(false, "${seatLabel(activeSeat)} became President!")
                            return@LaunchedEffect
                        }
                    } else {
                        presidentPile = choice
                        presidentGroupSize = choice.size
                        banner = "${seatLabel(activeSeat)} played ${choice.size}× ${choice[0].rank.label}"
                        rivalActionTag = actingSeat to "Played ${choice.size}× ${choice[0].rank.label}"
                        if (rem.isEmpty()) {
                            finishMatch(false, "${seatLabel(activeSeat)} cleared all cards to win President!")
                            return@LaunchedEffect
                        }
                        activeSeat = (activeSeat + 1) % effectivePlayers
                    }
                } else {
                    val newPassed = presidentPassed + activeSeat
                    presidentPassed = newPassed
                    banner = "${seatLabel(activeSeat)} passed"
                    rivalActionTag = actingSeat to "Pass"
                    var nextSeat = (activeSeat + 1) % effectivePlayers
                    if (presidentLastActor >= 0 && nextSeat == presidentLastActor) {
                        presidentPile = emptyList()
                        presidentGroupSize = 0
                        presidentPassed = emptySet()
                        banner = "Everyone passed · ${seatLabel(nextSeat)} clears pile & leads!"
                    }
                    activeSeat = nextSeat
                }
            }

            GameMode.CRAZY_8S -> {
                val h = hands[activeSeat]
                val top = discardPile.last()
                val match = h.firstOrNull { it.suit == crazySuit || it.rank == top.rank || it.rank == Rank.EIGHT }
                if (match != null) {
                    val rem = h.filterNot { it == match }
                    hands = hands.mapIndexed { i, x -> if (i == activeSeat) rem else x }
                    discardPile = discardPile + match
                    crazySuit = if (match.rank == Rank.EIGHT) {
                        rem.groupingBy { it.suit }.eachCount().maxByOrNull { it.value }?.key ?: Suit.SPADES
                    } else match.suit
                    if (rem.isEmpty()) {
                        finishMatch(false, "${seatLabel(activeSeat)} shed their last card in Crazy 8s!")
                        return@LaunchedEffect
                    }
                    var step = crazyDir
                    if (match.rank == Rank.QUEEN && effectivePlayers > 2) crazyDir *= -1
                    else if (match.rank == Rank.JACK) step *= 2
                    val nextSeat = ((activeSeat + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                    if (match.rank == Rank.TWO) {
                        repeat(2) {
                            replenishStockIfEmpty()
                            if (stock.isNotEmpty()) {
                                val drawn = stock.first(); stock = stock.drop(1)
                                hands = hands.mapIndexed { i, x -> if (i == nextSeat) x + drawn else x }
                            }
                        }
                    }
                    banner = "${seatLabel(activeSeat)} played ${match.rank.label}${match.suit.symbol} (Suit ${crazySuit.symbol})"
                    rivalActionTag = actingSeat to "Played ${match.rank.label}${match.suit.symbol}"
                    activeSeat = nextSeat
                } else {
                    replenishStockIfEmpty()
                    if (stock.isNotEmpty()) {
                        val drawn = stock.first(); stock = stock.drop(1)
                        hands = hands.mapIndexed { i, x -> if (i == activeSeat) x + drawn else x }
                    }
                    banner = "${seatLabel(activeSeat)} drew 1 card"
                    rivalActionTag = actingSeat to "Drew 1"
                    activeSeat = ((activeSeat + crazyDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                }
            }

            GameMode.UNO -> {
                val h = unoHands[activeSeat]
                val top = unoDiscard.last()
                val playable = h.firstOrNull { RummySheddingEngine.canPlayUno(it, top, unoActiveColor) }
                if (playable != null) {
                    val rem = h.filterNot { it.id == playable.id }
                    unoHands = unoHands.mapIndexed { i, x -> if (i == activeSeat) rem else x }
                    unoDiscard = unoDiscard + playable
                    unoActiveColor = if (playable.color == UnoColor.WILD) {
                        rem.filter { it.color != UnoColor.WILD }.groupingBy { it.color }.eachCount().maxByOrNull { it.value }?.key ?: UnoColor.RED
                    } else playable.color
                    if (rem.isEmpty()) {
                        finishMatch(false, "${seatLabel(activeSeat)} won UNO!")
                        return@LaunchedEffect
                    }
                    var step = unoDir
                    when (playable.value) {
                        UnoValue.REVERSE -> if (effectivePlayers == 2) step *= 2 else { unoDir *= -1; step = unoDir }
                        UnoValue.SKIP -> step *= 2
                        UnoValue.DRAW_TWO -> {
                            val victim = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                            repeat(2) {
                                replenishUnoIfEmpty()
                                if (unoStock.isNotEmpty()) {
                                    val c = unoStock.first(); unoStock = unoStock.drop(1)
                                    unoHands = unoHands.mapIndexed { i, x -> if (i == victim) x + c else x }
                                }
                            }
                            step *= 2
                        }
                        UnoValue.WILD_FOUR -> {
                            val victim = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                            repeat(4) {
                                replenishUnoIfEmpty()
                                if (unoStock.isNotEmpty()) {
                                    val c = unoStock.first(); unoStock = unoStock.drop(1)
                                    unoHands = unoHands.mapIndexed { i, x -> if (i == victim) x + c else x }
                                }
                            }
                            step *= 2
                        }
                        else -> {}
                    }
                    banner = "${seatLabel(activeSeat)} played ${unoActiveColor.label} ${playable.value.shortLabel}${if (rem.size == 1) " · UNO!" else ""}"
                    rivalActionTag = actingSeat to if (rem.size == 1) "UNO!" else "Played ${playable.value.shortLabel}"
                    activeSeat = ((activeSeat + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                } else {
                    replenishUnoIfEmpty()
                    if (unoStock.isNotEmpty()) {
                        val c = unoStock.first(); unoStock = unoStock.drop(1)
                        unoHands = unoHands.mapIndexed { i, x -> if (i == activeSeat) x + c else x }
                    }
                    banner = "${seatLabel(activeSeat)} drew 1 card"
                    rivalActionTag = actingSeat to "Drew 1"
                    activeSeat = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                }
            }

            GameMode.THIRTY_ONE -> {
                val h = hands[activeSeat].toMutableList()
                val curTotal = RummySheddingEngine.thirtyOneBestTotal(h)
                if (thirtyOneKnockedBy == null && curTotal >= 25.0) {
                    thirtyOneKnockedBy = activeSeat
                    thirtyOneFinalLeft = effectivePlayers - 1
                    banner = "${seatLabel(activeSeat)} KNOCKED! 1 final round!"
                    activeSeat = (activeSeat + 1) % effectivePlayers
                } else {
                    replenishStockIfEmpty()
                    val topD = discardPile.lastOrNull()
                    if (topD != null && h.any { it.suit == topD.suit }) {
                        discardPile = discardPile.dropLast(1)
                        h.add(topD)
                    } else if (stock.isNotEmpty()) {
                        h.add(stock.first()); stock = stock.drop(1)
                    }
                    // Drop card yielding highest 31 score among 3 remaining
                    var bestDrop = 0
                    var bestScore = -1.0
                    for (i in h.indices) {
                        val sc = RummySheddingEngine.thirtyOneBestTotal(h.filterIndexed { idx, _ -> idx != i })
                        if (sc > bestScore) { bestScore = sc; bestDrop = i }
                    }
                    val dropped = h.removeAt(bestDrop)
                    discardPile = discardPile + dropped
                    hands = hands.mapIndexed { i, x -> if (i == activeSeat) h else x }
                    banner = "${seatLabel(activeSeat)} swapped & discarded ${dropped.rank.label}${dropped.suit.symbol}"
                    if (thirtyOneKnockedBy != null) {
                        thirtyOneFinalLeft -= 1
                        if (thirtyOneFinalLeft <= 0) {
                            val scores = hands.mapIndexed { s, x -> s to RummySheddingEngine.thirtyOneBestTotal(x) }
                            val winSeat = scores.maxByOrNull { it.second }?.first ?: 0
                            finishMatch(winSeat == 0, "Showdown: " + scores.joinToString(" · ") { "${seatLabel(it.first)} ${it.second}" })
                            return@LaunchedEffect
                        }
                    }
                    activeSeat = (activeSeat + 1) % effectivePlayers
                    if (activeSeat == 0) drawDiscardPhase = "draw"
                }
            }
            else -> {}
        }
    }

    val playerHand = hands.getOrElse(0) { emptyList() }
    val handKeys = remember(playerHand) { stableCardKeys(playerHand) }

    val rummyEval = remember(playerHand, gameMode, cutJokerCard) {
        when (gameMode) {
            GameMode.INDIAN_RUMMY -> RummySheddingEngine.evaluateIndianRummy(playerHand, cutJokerCard?.rank ?: Rank.JACK)
            else -> null
        }
    }
    val ginEval = remember(playerHand, gameMode) {
        if (gameMode == GameMode.GIN_RUMMY) RummySheddingEngine.evaluateGinRummy(playerHand) else null
    }
    val marriageEval = remember(playerHand, gameMode, cutJokerCard) {
        if (gameMode == GameMode.MARRIAGE_21) {
            RummySheddingEngine.evaluateMarriage21(playerHand, cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK))
        } else null
    }

    val seatPartition = remember(effectivePlayers, isLandscape) {
        partitionRivalSeats(effectivePlayers, isLandscape)
    }
    val rivalPodSize = when {
        !isLandscape -> 82.dp
        seatPartition.topSeats.size >= 2 -> 68.dp
        else -> 76.dp
    }

    @Composable
    fun RummySeatWidget(seat: Int, speechAlign: Alignment.Horizontal = Alignment.CenterHorizontally, compact: Boolean = false) {
        val cnt = if (gameMode == GameMode.UNO) unoHands.getOrElse(seat) { emptyList() }.size else hands.getOrElse(seat) { emptyList() }.size
        val seatAvatar = rivalAvatars[(seat - 1) % rivalAvatars.size]
        val isSeatTurn = activeSeat == seat && summaryInfo == null
        val seatSpeech = rivalActionTag?.takeIf { it.first == seat }?.second
            ?: if (isSeatTurn) "Playing..." else null
        RivalSeatPod(
            avatar = seatAvatar,
            displayName = seatAvatar.displayName,
            statLabel = "${cnt}c",
            cardCount = cnt,
            mood = if (isSeatTurn) ToonMood.THINK else ToonMood.IDLE,
            isTurn = isSeatTurn,
            speech = seatSpeech,
            avatarSize = if (compact) rivalPodSize else 76.dp,
            compactHorizontal = compact,
            speechAlignment = speechAlign,
            allowTapEmote = true
        )
    }

    BackHandler(onBack = onExitLobby)

    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape,
        headerContent = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onExitLobby, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(17.dp))
                }
                Column {
                    Text(gameMode.title, color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    SuitRichText(text = banner, color = Color.White.copy(alpha = 0.86f), fontSize = 9.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (gameMode.allowedSeatCounts().size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(0.6f, fill = false).horizontalScroll(rememberScrollState())
                ) {
                    gameMode.allowedSeatCounts().forEach { cnt ->
                        ParlorHeaderChip(
                            label = "${cnt}P",
                            primary = cnt == effectivePlayers,
                            onClick = { onSelectPlayerCount(cnt) }
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                ParlorHeaderChip(label = "Rules", onClick = { rulesOpen = true })
                ParlorHeaderChip(label = "Lobby", accentColor = Color.White.copy(alpha = 0.65f), textColor = Color.White, onClick = onExitLobby)
            }
        },
        topSeatsContent = if (seatPartition.topSeats.isNotEmpty()) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (seatPartition.topSeats.size == 1) Arrangement.Center else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    seatPartition.topSeats.forEach { seat ->
                        RummySeatWidget(seat = seat, compact = isLandscape && seatPartition.topSeats.size >= 2)
                    }
                }
            }
        } else null,
        leftSeatContent = seatPartition.leftSeat?.let { lSeat ->
            { RummySeatWidget(seat = lSeat, speechAlign = Alignment.Start) }
        },
        rightSeatContent = seatPartition.rightSeat?.let { rSeat ->
            { RummySeatWidget(seat = rSeat, speechAlign = Alignment.End) }
        },
        playerSeatContent = {
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = playerMood,
                isTurn = activeSeat == 0 && summaryInfo == null,
                speech = playerSpeech,
                avatarSize = if (isLandscape) 78.dp else 86.dp
            )
        },
        bottomDockContent = {
            if (gameMode == GameMode.UNO) {
                val myUno = unoHands.getOrElse(0) { emptyList() }
                val top = unoDiscard.last()
                fun playUnoCard(idx: Int, uc: UnoCard) {
                    val rem = myUno.filterIndexed { i, _ -> i != idx }.toMutableList()
                    if (rem.size == 1 && !unoShouted) {
                        repeat(2) {
                            replenishUnoIfEmpty()
                            if (unoStock.isNotEmpty()) { rem.add(unoStock.first()); unoStock = unoStock.drop(1) }
                        }
                        banner = "Forgot UNO! +2 Penalty!"
                    }
                    unoHands = unoHands.mapIndexed { i, h -> if (i == 0) rem else h }
                    unoDiscard = unoDiscard + uc
                    if (rem.isEmpty()) { finishMatch(true, "You emptied your UNO hand!"); return }
                    if (uc.color == UnoColor.WILD) {
                        awaitingUnoColor = true
                    } else {
                        unoActiveColor = uc.color
                        var step = unoDir
                        when (uc.value) {
                            UnoValue.REVERSE -> if (effectivePlayers == 2) step *= 2 else { unoDir *= -1; step = unoDir }
                            UnoValue.SKIP -> step *= 2
                            UnoValue.DRAW_TWO -> {
                                val victim = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                repeat(2) {
                                    replenishUnoIfEmpty()
                                    if (unoStock.isNotEmpty()) {
                                        val c = unoStock.first(); unoStock = unoStock.drop(1)
                                        unoHands = unoHands.mapIndexed { i, x -> if (i == victim) x + c else x }
                                    }
                                }
                                step *= 2
                            }
                            else -> {}
                        }
                        activeSeat = ((0 + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    itemsIndexed(myUno, key = { _, c -> c.id }) { idx, uc ->
                        val legal = activeSeat == 0 && !awaitingUnoColor && RummySheddingEngine.canPlayUno(uc, top, unoActiveColor)
                        var unoDragY by remember(uc.id) { mutableFloatStateOf(0f) }
                        val latestLegal by rememberUpdatedState(legal)
                        val latestIdx by rememberUpdatedState(idx)
                        val latestCard by rememberUpdatedState(uc)
                        Box(
                            modifier = Modifier
                                .graphicsLayer { translationY = unoDragY }
                                .pointerInput(uc.id) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            if (latestLegal && unoDragY < -50f) playUnoCard(latestIdx, latestCard)
                                            unoDragY = 0f
                                        },
                                        onDragCancel = { unoDragY = 0f },
                                        onVerticalDrag = { _, dy ->
                                            unoDragY = (unoDragY + dy).coerceIn(-120f, 16f)
                                        }
                                    )
                                }
                                .clickable(enabled = legal) { playUnoCard(idx, uc) }
                        ) {
                            UnoCardView(card = uc, playable = legal, isCompact = isLandscape)
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        availableStyles.forEachIndexed { idx, style ->
                            val cur = idx == (arrangeStyleIdx % availableStyles.size)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (cur) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f),
                                modifier = Modifier.clickable {
                                    arrangeStyleIdx = idx
                                    selectedArrangeKey = null
                                    val (sorted, msg) = CardArrangeEngine.arrange(playerHand, style, gameMode)
                                    hands = hands.mapIndexed { i, h -> if (i == 0) sorted else h }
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
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = "Drag ←→ Arrange · ↑ Play/Discard",
                                color = Color.White.copy(alpha = 0.72f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    val satteLegal = if (gameMode == GameMode.SATTE_PE_SATTA) RummySheddingEngine.satteLegalCards(playerHand, satteBoard) else emptyList()
                    val crazyTop = discardPile.lastOrNull()
                    val handScrollState = rememberScrollState()
                    val density = LocalDensity.current
                    val viewConfig = LocalViewConfiguration.current
                    val cardW = if (isLandscape) 44.dp else 60.dp
                    val stepPx = with(density) { (cardW - 12.dp).toPx() }.coerceAtLeast(24f)

                    val latestHands by rememberUpdatedState(hands)
                    val latestHand by rememberUpdatedState(playerHand)
                    val latestHandKeys by rememberUpdatedState(handKeys)
                    val latestActiveSeat by rememberUpdatedState(activeSeat)
                    val latestPhase by rememberUpdatedState(drawDiscardPhase)
                    val latestSatteLegal by rememberUpdatedState(satteLegal)
                    val latestCrazySuit by rememberUpdatedState(crazySuit)
                    val latestCrazyTop by rememberUpdatedState(crazyTop)
                    val latestAwaitingSuitPick by rememberUpdatedState(awaitingSuitPick)
                    val latestSelectedArrangeKey by rememberUpdatedState(selectedArrangeKey)

                    fun swapPlayerCards(idxA: Int, idxB: Int) {
                        val cur = latestHands.getOrElse(0) { emptyList() }
                        if (idxA !in cur.indices || idxB !in cur.indices || idxA == idxB) return
                        val mutable = cur.toMutableList()
                        val tmp = mutable[idxA]
                        mutable[idxA] = mutable[idxB]
                        mutable[idxB] = tmp
                        hands = latestHands.mapIndexed { i, h -> if (i == 0) mutable else h }
                        if (gameMode == GameMode.PRESIDENT) selectedIndices = emptySet()
                    }

                    fun playOrDiscardAt(idx: Int, fromDragUp: Boolean) {
                        val curHand = latestHand
                        val card = curHand.getOrNull(idx) ?: return
                        if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedArrangeKey = null
                        when (gameMode) {
                            GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21, GameMode.THIRTY_ONE -> {
                                if (latestActiveSeat == 0 && latestPhase == "discard") {
                                    val rem = curHand.filterIndexed { ci, _ -> ci != idx }
                                    hands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                    discardPile = discardPile + card

                                    if (gameMode == GameMode.INDIAN_RUMMY) {
                                        val afterEval = RummySheddingEngine.evaluateIndianRummy(rem, cutJokerCard?.rank ?: Rank.JACK)
                                        if (afterEval.canDeclareIndian) {
                                            awaitingPlayerDeclare = true
                                            drawDiscardPhase = "declare"
                                            playerMood = ToonMood.HAPPY
                                            playerSpeech = playerAvatar.happyLine
                                            banner = "Discarded ${card.rank.label}${card.suit.symbol} — 13-card valid hand! Tap Declare & Show!"
                                            return
                                        }
                                    } else if (gameMode == GameMode.MARRIAGE_21) {
                                        val tiplu = cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK)
                                        val afterM = RummySheddingEngine.evaluateMarriage21(rem, tiplu)
                                        if (afterM.validAllMelds) {
                                            awaitingPlayerDeclare = true
                                            drawDiscardPhase = "declare"
                                            playerMood = ToonMood.HAPPY
                                            playerSpeech = playerAvatar.happyLine
                                            banner = "Discarded ${card.rank.label}${card.suit.symbol} — 21-card Marriage ready! Tap Declare!"
                                            return
                                        }
                                    } else if (gameMode == GameMode.GIN_RUMMY) {
                                        val afterDw = RummySheddingEngine.evaluateGinRummy(rem).first
                                        if (afterDw == 0) {
                                            awaitingPlayerDeclare = true
                                            drawDiscardPhase = "declare"
                                            playerMood = ToonMood.HAPPY
                                            playerSpeech = playerAvatar.happyLine
                                            banner = "Discarded ${card.rank.label}${card.suit.symbol} — 0 Deadwood GIN! Tap CALL GIN!"
                                            return
                                        }
                                    }

                                    drawDiscardPhase = "draw"
                                    banner = "Discarded ${card.rank.label}${card.suit.symbol}"
                                    if (gameMode == GameMode.THIRTY_ONE && thirtyOneKnockedBy != null) {
                                        thirtyOneFinalLeft -= 1
                                        if (thirtyOneFinalLeft <= 0) {
                                            val scores = hands.mapIndexed { s, x -> s to RummySheddingEngine.thirtyOneBestTotal(x) }
                                            val winSeat = scores.maxByOrNull { it.second }?.first ?: 0
                                            finishMatch(winSeat == 0, "Showdown: " + scores.joinToString(" · ") { "${seatLabel(it.first)} ${it.second}" })
                                            return
                                        }
                                    }
                                    activeSeat = 1 % effectivePlayers
                                } else if (latestActiveSeat == 0 && latestPhase == "declare") {
                                    banner = "Valid hand ready! Tap Declare & Show above or Pass Turn."
                                } else if (fromDragUp) {
                                    banner = if (latestActiveSeat == 0) "Draw from Stock or Open Discard first!" else "Wait for your turn to discard — drag ←→ to arrange!"
                                } else {
                                    // Tap during draw phase or rival turn selects/swaps cards so user can manually group melds
                                    val tappedKey = latestHandKeys.getOrNull(idx)
                                    val prevKey = latestSelectedArrangeKey
                                    if (tappedKey != null) {
                                        if (prevKey == null) {
                                            selectedArrangeKey = tappedKey
                                            banner = if (latestActiveSeat == 0) "Selected ${card.rank.label}${card.suit.symbol} (tap another card to swap, or Draw)" else "Selected ${card.rank.label}${card.suit.symbol} to swap"
                                        } else if (prevKey == tappedKey) {
                                            selectedArrangeKey = null
                                        } else {
                                            val prevIdx = latestHandKeys.indexOf(prevKey)
                                            if (prevIdx >= 0) {
                                                swapPlayerCards(prevIdx, idx)
                                                banner = "Swapped cards in hand!"
                                            }
                                            selectedArrangeKey = null
                                        }
                                    }
                                }
                            }
                            GameMode.SATTE_PE_SATTA -> {
                                val canPlay = latestActiveSeat == 0 && card in latestSatteLegal
                                if (canPlay) {
                                    val b = satteBoard.toMutableMap()
                                    val cur = b[card.suit]
                                    b[card.suit] = if (cur == null) 7 to 7 else minOf(cur.first, card.rank.power) to maxOf(cur.second, card.rank.power)
                                    satteBoard = b
                                    val rem = curHand.filterIndexed { ci, _ -> ci != idx }
                                    hands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                    if (rem.isEmpty()) finishMatch(true, "You cleared all cards in Satte Pe Satta!")
                                    else activeSeat = 1 % effectivePlayers
                                } else if (latestActiveSeat == 0) {
                                    banner = "${card.rank.label}${card.suit.symbol} can't extend chains yet!"
                                }
                            }
                            GameMode.PRESIDENT -> if (latestActiveSeat == 0 && !fromDragUp) {
                                selectedIndices = if (idx in selectedIndices) selectedIndices - idx else selectedIndices + idx
                            }
                            GameMode.CRAZY_8S -> {
                                val top = latestCrazyTop
                                val canPlay = latestActiveSeat == 0 && !latestAwaitingSuitPick && top != null &&
                                    (card.suit == latestCrazySuit || card.rank == top.rank || card.rank == Rank.EIGHT)
                                if (canPlay) {
                                    val rem = curHand.filterIndexed { ci, _ -> ci != idx }
                                    hands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                    discardPile = discardPile + card
                                    if (rem.isEmpty()) { finishMatch(true, "You cleared your Crazy 8s hand!"); return }
                                    if (card.rank == Rank.EIGHT) {
                                        awaitingSuitPick = true
                                    } else {
                                        crazySuit = card.suit
                                        var step = crazyDir
                                        if (card.rank == Rank.QUEEN && effectivePlayers > 2) crazyDir *= -1
                                        else if (card.rank == Rank.JACK) step *= 2
                                        val nextSeat = ((0 + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        if (card.rank == Rank.TWO) {
                                            repeat(2) {
                                                replenishStockIfEmpty()
                                                if (stock.isNotEmpty()) {
                                                    val c = stock.first(); stock = stock.drop(1)
                                                    hands = hands.mapIndexed { i, x -> if (i == nextSeat) x + c else x }
                                                }
                                            }
                                        }
                                        activeSeat = nextSeat
                                    }
                                } else if (latestActiveSeat == 0 && !latestAwaitingSuitPick) {
                                    banner = "Match ${latestCrazySuit.symbol} or ${top?.rank?.label ?: ""}, or draw!"
                                }
                            }
                            else -> {}
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-12).dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(handScrollState)
                            .padding(top = 12.dp, bottom = 2.dp)
                    ) {
                        playerHand.forEachIndexed { idx, card ->
                            val cardKey = handKeys.getOrElse(idx) { idx.toString() }
                            key(cardKey) {
                                val isSel = idx in selectedIndices || selectedArrangeKey == cardKey
                                val isDragged = draggingKey == cardKey
                                val playable = when (gameMode) {
                                    GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21, GameMode.THIRTY_ONE ->
                                        activeSeat == 0 && drawDiscardPhase == "discard"
                                    GameMode.SATTE_PE_SATTA -> activeSeat == 0 && card in satteLegal
                                    GameMode.PRESIDENT -> activeSeat == 0
                                    GameMode.CRAZY_8S -> activeSeat == 0 && !awaitingSuitPick && crazyTop != null &&
                                        (card.suit == crazySuit || card.rank == crazyTop.rank || card.rank == Rank.EIGHT)
                                    else -> false
                                }
                                Box(
                                    modifier = Modifier
                                        .zIndex(if (isDragged) 20f else if (isSel) 5f else idx.toFloat() * 0.01f)
                                        .graphicsLayer {
                                            translationX = if (isDragged) dragOffsetX else 0f
                                            translationY = if (isDragged) dragOffsetY else if (isSel) -16f else 0f
                                            val sc = if (isDragged) 1.07f else 1f
                                            scaleX = sc
                                            scaleY = sc
                                        }
                                        .pointerInput(cardKey) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val downTime = System.currentTimeMillis()
                                                var totalDx = 0f
                                                var totalDy = 0f
                                                var decidedMode = ""
                                                val touchSlop = viewConfig.touchSlop * 0.7f
                                                try {
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                        if (!change.pressed) {
                                                            when (decidedMode) {
                                                                "vertical" -> {
                                                                    if (dragOffsetY < -40f) {
                                                                        val curIdx = latestHandKeys.indexOf(cardKey)
                                                                        if (curIdx >= 0) playOrDiscardAt(curIdx, fromDragUp = true)
                                                                    }
                                                                }
                                                                "reorder" -> {
                                                                    if (dragOffsetY < -60f) {
                                                                        val curIdx = latestHandKeys.indexOf(cardKey)
                                                                        if (curIdx >= 0) playOrDiscardAt(curIdx, fromDragUp = true)
                                                                    }
                                                                }
                                                                "" -> {
                                                                    val curIdx = latestHandKeys.indexOf(cardKey)
                                                                    if (curIdx >= 0) playOrDiscardAt(curIdx, fromDragUp = false)
                                                                }
                                                            }
                                                            break
                                                        }
                                                        val delta = change.positionChange()
                                                        totalDx += delta.x
                                                        totalDy += delta.y
                                                        val elapsed = System.currentTimeMillis() - downTime

                                                        if (decidedMode == "") {
                                                            val fitsNoScroll = handScrollState.maxValue == 0
                                                            if (totalDy < -touchSlop && abs(totalDy) > abs(totalDx)) {
                                                                decidedMode = "vertical"
                                                                draggingKey = cardKey
                                                                dragMode = "vertical"
                                                                dragOffsetX = 0f
                                                                dragOffsetY = totalDy.coerceIn(-120f, 20f)
                                                                change.consume()
                                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            } else if ((fitsNoScroll && abs(totalDx) > touchSlop) || (elapsed >= 135L && abs(totalDx) > touchSlop)) {
                                                                decidedMode = "reorder"
                                                                draggingKey = cardKey
                                                                dragMode = "reorder"
                                                                dragOffsetX = totalDx
                                                                dragOffsetY = 0f
                                                                change.consume()
                                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            } else if (!fitsNoScroll && elapsed < 135L && abs(totalDx) > touchSlop * 1.4f && abs(totalDx) > abs(totalDy)) {
                                                                // Let horizontalScroll handle quick flick scrolling across wide portrait hands
                                                                decidedMode = "scroll"
                                                                break
                                                            }
                                                        } else if (decidedMode == "vertical") {
                                                            change.consume()
                                                            dragOffsetX = (dragOffsetX + delta.x).coerceIn(-90f, 90f)
                                                            dragOffsetY = (dragOffsetY + delta.y).coerceIn(-120f, 20f)
                                                        } else if (decidedMode == "reorder") {
                                                            change.consume()
                                                            dragOffsetX += delta.x
                                                            dragOffsetY = (dragOffsetY + delta.y).coerceIn(-115f, 20f)
                                                            var curIdx = latestHandKeys.indexOf(cardKey)
                                                            while (curIdx >= 0 && curIdx < latestHand.lastIndex && dragOffsetX > stepPx * 0.62f) {
                                                                swapPlayerCards(curIdx, curIdx + 1)
                                                                curIdx += 1
                                                                dragOffsetX -= stepPx
                                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                            while (curIdx > 0 && dragOffsetX < -stepPx * 0.62f) {
                                                                swapPlayerCards(curIdx, curIdx - 1)
                                                                curIdx -= 1
                                                                dragOffsetX += stepPx
                                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            }
                                                        }
                                                    }
                                                } finally {
                                                    if (draggingKey == cardKey) {
                                                        draggingKey = null
                                                        dragMode = ""
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    OriginalPlayingCardView(card = card, isPlayable = playable || isSel || isDragged, cardWidth = cardW)
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        // Framed Center Felt Workspace
        val centerCardW = if (isLandscape) 38.dp else 56.dp
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
                when (gameMode) {
                    GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21, GameMode.THIRTY_ONE -> {
                        val pilesContent: @Composable () -> Unit = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Stock
                                val canDrawNow = activeSeat == 0 && drawDiscardPhase == "draw"
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = canDrawNow) {
                                    replenishStockIfEmpty()
                                    if (stock.isNotEmpty()) {
                                        val c = stock.first(); stock = stock.drop(1)
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                        drawDiscardPhase = "discard"
                                        playerSpeech = "Drew ${c.rank.label}${c.suit.symbol}"
                                        banner = "Drew ${c.rank.label}${c.suit.symbol} — drag ↑ or tap a card to Discard!"
                                    }
                                }) {
                                    Box(
                                        modifier = if (canDrawNow) {
                                            Modifier.border(1.8.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp)).padding(1.dp)
                                        } else Modifier
                                    ) {
                                        FaceDownCardView(cardBack = saveState.cardBack, cardWidth = centerCardW)
                                    }
                                    Text(
                                        if (canDrawNow) "DRAW (${stock.size})" else "Stock (${stock.size})",
                                        color = if (canDrawNow) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.72f),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                // Open Discard
                                val isDraggingUpToDiscard = draggingKey != null && dragOffsetY < -30f && activeSeat == 0 && drawDiscardPhase == "discard"
                                val canPickDiscard = canDrawNow && discardPile.isNotEmpty()
                                val needDiscardNow = activeSeat == 0 && drawDiscardPhase == "discard"
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = canPickDiscard) {
                                    val c = discardPile.last(); discardPile = discardPile.dropLast(1)
                                    hands = hands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                    drawDiscardPhase = "discard"
                                    playerSpeech = "Took ${c.rank.label}${c.suit.symbol}"
                                    banner = "Picked ${c.rank.label}${c.suit.symbol} — drag ↑ or tap a card to Discard!"
                                }) {
                                    val topD = discardPile.lastOrNull()
                                    Box(
                                        modifier = Modifier.then(
                                            when {
                                                isDraggingUpToDiscard -> Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp)).padding(1.dp)
                                                canPickDiscard -> Modifier.border(1.8.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp)).padding(1.dp)
                                                needDiscardNow -> Modifier.border(1.4.dp, DeckColors.GoldAccent.copy(alpha = 0.75f), RoundedCornerShape(8.dp)).padding(1.dp)
                                                else -> Modifier
                                            }
                                        )
                                    ) {
                                        if (topD != null) OriginalPlayingCardView(card = topD, isPlayable = canDrawNow || isDraggingUpToDiscard, isCompactTrick = true, cardWidth = centerCardW)
                                        else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = centerCardW)
                                    }
                                    Text(
                                        text = when {
                                            isDraggingUpToDiscard -> "↑ Drop Here"
                                            canPickDiscard -> "TAKE"
                                            needDiscardNow -> "DISCARD ↑"
                                            else -> "Discard"
                                        },
                                        color = when {
                                            isDraggingUpToDiscard || needDiscardNow -> DeckColors.GoldAccent
                                            canPickDiscard -> DeckColors.EmeraldHighlight
                                            else -> Color.White.copy(alpha = 0.72f)
                                        },
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                if (cutJokerCard != null) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        OriginalPlayingCardView(card = cutJokerCard, isPlayable = false, isCompactTrick = true, cardWidth = centerCardW)
                                        Text(if (gameMode == GameMode.MARRIAGE_21) "Tiplu" else "Joker", color = DeckColors.GoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        val actBtnHeight = if (isLandscape) 32.dp else 38.dp
                        val actPad = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                        val actionButtonsContent: @Composable () -> Unit = {
                            if (gameMode == GameMode.INDIAN_RUMMY) {
                                Button(
                                    onClick = {
                                        selectedArrangeKey = null
                                        val org = rummyEval?.organizedCards ?: playerHand
                                        hands = hands.mapIndexed { i, h -> if (i == 0) org else h }
                                        val drop = rummyEval?.recommendedDeclareDrop
                                        banner = if (rummyEval?.canDeclareIndian == true && drop != null && playerHand.size == 14) {
                                            "Auto-grouped! Valid Show ready (drops ${drop.rank.label}${drop.suit.symbol}) — tap Declare!"
                                        } else {
                                            "Auto-grouped Pure & Impure Melds!"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent.copy(alpha = 0.28f)),
                                    contentPadding = actPad,
                                    modifier = Modifier.height(actBtnHeight)
                                ) { Text("Auto-Group Melds", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }

                                val canDeclareNow = rummyEval?.canDeclareIndian == true && (activeSeat == 0 || awaitingPlayerDeclare)
                                Button(
                                    onClick = {
                                        val ev = rummyEval
                                        if (ev != null && ev.canDeclareIndian && (activeSeat == 0 || awaitingPlayerDeclare)) {
                                            if (playerHand.size == 14) {
                                                val dropCard = ev.recommendedDeclareDrop ?: playerHand.last()
                                                val dropIdx = playerHand.indexOfFirst { it.id == dropCard.id }.let { if (it >= 0) it else playerHand.lastIndex }
                                                val final13 = playerHand.filterIndexed { i, _ -> i != dropIdx }
                                                hands = hands.mapIndexed { i, h -> if (i == 0) final13 else h }
                                                discardPile = discardPile + dropCard
                                            }
                                            awaitingPlayerDeclare = false
                                            finishMatch(true, "Valid Indian Rummy Show! Pure Seq ${ev.pureSeqCount}, Impure ${ev.impureSeqCount}, 0 Deadwood!")
                                        } else if (activeSeat != 0) {
                                            banner = "Wait for your turn to Declare & Show!"
                                        } else if (ev != null) {
                                            val missing = buildList {
                                                if (ev.pureSeqCount < 1) add("1 Pure Seq (${ev.pureSeqCount}/1)")
                                                val seqs = ev.pureSeqCount + ev.impureSeqCount
                                                if (seqs < 2) add("2+ Seqs ($seqs/2)")
                                                if (ev.deadwood > 0) add("0 Deadwood (${ev.deadwood} pts left)")
                                            }.joinToString(" · ")
                                            banner = "Not ready to Declare: Need $missing"
                                            playerSpeech = "Need $missing!"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (canDeclareNow) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.14f)
                                    ),
                                    contentPadding = actPad,
                                    modifier = Modifier.height(actBtnHeight)
                                ) {
                                    Text(
                                        text = if (canDeclareNow) "Declare & Show!" else "Declare & Show",
                                        color = if (canDeclareNow) Color.White else Color.White.copy(alpha = 0.72f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                if (awaitingPlayerDeclare) {
                                    OutlinedButton(
                                        onClick = {
                                            awaitingPlayerDeclare = false
                                            drawDiscardPhase = "draw"
                                            activeSeat = 1 % effectivePlayers
                                            banner = "Continued turn · Bots playing"
                                        },
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                        contentPadding = actPad,
                                        modifier = Modifier.height(actBtnHeight)
                                    ) { Text("Continue", color = Color.White, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                                }
                            }
                            if (gameMode == GameMode.GIN_RUMMY) {
                                val (dw10, ginCan) = remember(ginEval, playerHand) {
                                    if (playerHand.size == 11) {
                                        var bestDw = 999
                                        for (d in playerHand.indices) {
                                            val dDw = RummySheddingEngine.evaluateGinRummy(playerHand.filterIndexed { i, _ -> i != d }).first
                                            if (dDw < bestDw) bestDw = dDw
                                        }
                                        bestDw to (bestDw <= 10)
                                    } else {
                                        val dDw = ginEval?.first ?: 99
                                        dDw to (dDw <= 10)
                                    }
                                }
                                val canGinNow = ginCan && (activeSeat == 0 || awaitingPlayerDeclare) && (drawDiscardPhase == "draw" || drawDiscardPhase == "declare" || playerHand.size == 11)
                                Button(
                                    onClick = {
                                        if (canGinNow) {
                                            if (playerHand.size == 11) {
                                                var dropIdx = 0
                                                var bestDw = 999
                                                for (d in playerHand.indices) {
                                                    val dDw = RummySheddingEngine.evaluateGinRummy(playerHand.filterIndexed { i, _ -> i != d }).first
                                                    if (dDw < bestDw) { bestDw = dDw; dropIdx = d }
                                                }
                                                val dropCard = playerHand[dropIdx]
                                                val rem = playerHand.filterIndexed { i, _ -> i != dropIdx }
                                                hands = hands.mapIndexed { i, h -> if (i == 0) rem else h }
                                                discardPile = discardPile + dropCard
                                            }
                                            awaitingPlayerDeclare = false
                                            val oppDw = RummySheddingEngine.evaluateGinRummy(hands[1]).first
                                            val won = dw10 == 0 || dw10 < oppDw
                                            finishMatch(won, if (dw10 == 0) "GIN! 0 Deadwood vs rival $oppDw!" else "Knock ($dw10 dw) vs rival $oppDw dw!")
                                        } else {
                                            banner = if (activeSeat != 0) "Wait for your turn to Knock or Call Gin!" else "Need Deadwood ≤ 10 to Knock (currently $dw10)"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (canGinNow) DeckColors.GoldAccent else Color.White.copy(alpha = 0.14f)
                                    ),
                                    contentPadding = actPad,
                                    modifier = Modifier.height(actBtnHeight)
                                ) {
                                    Text(
                                        if (dw10 == 0) "CALL GIN!" else "Knock ($dw10 dw)",
                                        color = if (canGinNow) DeckColors.InkDark else Color.White.copy(alpha = 0.72f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (gameMode == GameMode.MARRIAGE_21) {
                                val canMarriageNow = marriageEval?.validAllMelds == true && (activeSeat == 0 || awaitingPlayerDeclare)
                                Button(
                                    onClick = {
                                        val m = marriageEval
                                        if (m != null && canMarriageNow) {
                                            if (playerHand.size == 22) {
                                                val dropCard = m.recommendedDeclareDrop ?: playerHand.last()
                                                val dropIdx = playerHand.indexOfFirst { it.id == dropCard.id }.let { if (it >= 0) it else playerHand.lastIndex }
                                                hands = hands.mapIndexed { i, h -> if (i == 0) playerHand.filterIndexed { idx, _ -> idx != dropIdx } else h }
                                                discardPile = discardPile + dropCard
                                            }
                                            awaitingPlayerDeclare = false
                                            finishMatch(true, "Declared 21-Card Marriage! Maal Bonus: ${m.maalPoints}")
                                        } else if (m != null) {
                                            banner = "Need 3 Pure/Tunnellas (${m.pureSeqAndTunnellaCount}/3) & 0 Deadwood (${m.deadwood} pts left)"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (canMarriageNow) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.14f)
                                    ),
                                    contentPadding = actPad,
                                    modifier = Modifier.height(actBtnHeight)
                                ) {
                                    Text(
                                        if (canMarriageNow) "Declare Marriage!" else "Declare Marriage",
                                        color = if (canMarriageNow) Color.White else Color.White.copy(alpha = 0.72f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (gameMode == GameMode.THIRTY_ONE) {
                                Button(
                                    enabled = activeSeat == 0 && drawDiscardPhase == "draw" && thirtyOneKnockedBy == null,
                                    onClick = {
                                        thirtyOneKnockedBy = 0
                                        thirtyOneFinalLeft = effectivePlayers - 1
                                        banner = "You KNOCKED! Rivals get 1 final turn."
                                        activeSeat = 1 % effectivePlayers
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                    contentPadding = actPad,
                                    modifier = Modifier.height(actBtnHeight)
                                ) { Text("Knock", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 8.dp),
                            modifier = Modifier.padding(top = if (isLandscape) 5.dp else 6.dp, bottom = 2.dp)
                        ) {
                            // Live Status Banner
                            Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.45f), border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f))) {
                                val text = when (gameMode) {
                                    GameMode.INDIAN_RUMMY -> {
                                        val ev = rummyEval!!
                                        "Wild ${cutJokerCard?.rank?.label ?: "J"} · Pure ${ev.pureSeqCount}/1 · Seqs ${ev.pureSeqCount + ev.impureSeqCount}/2 · Deadwood ${ev.deadwood}"
                                    }
                                    GameMode.GIN_RUMMY -> "Deadwood: ${ginEval?.first ?: 0} pts (${ginEval?.second?.size ?: 0} Melds) · Knock ≤ 10"
                                    GameMode.MARRIAGE_21 -> {
                                        val m = marriageEval!!
                                        "Tiplu ${cutJokerCard?.rank?.label ?: "J"}${cutJokerCard?.suit?.symbol ?: "♠"} · Pure/Tunnella ${m.pureSeqAndTunnellaCount}/3 · Maal ${m.maalPoints} · DW ${m.deadwood}"
                                    }
                                    GameMode.THIRTY_ONE -> "Suit Best: ${RummySheddingEngine.thirtyOneBestTotal(playerHand)} / 31${if (thirtyOneKnockedBy != null) " · KNOCKED!" else ""}"
                                    else -> ""
                                }
                                Text(text, color = DeckColors.GoldAccent, fontSize = if (isLandscape) 10.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp))
                            }

                            if (isLandscape) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    pilesContent()
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        actionButtonsContent()
                                    }
                                }
                            } else {
                                pilesContent()
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    actionButtonsContent()
                                }
                            }
                        }
                    }

                    GameMode.SATTE_PE_SATTA -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Suit.entries.forEach { s ->
                                    val bounds = satteBoard[s]
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Black.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, if (bounds != null) DeckColors.GoldAccent else Color.White.copy(alpha = 0.25f))
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                            Text("${s.symbol} ${s.label}", color = if (s.isRed) Color(0xFFFCA5A5) else Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                            if (bounds == null) {
                                                Text("Needs 7${s.symbol}", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                                            } else {
                                                val lo = Rank.entries.first { it.power == bounds.first }.label
                                                val hi = Rank.entries.first { it.power == bounds.second }.label
                                                Text("$lo ↔ 7 ↔ $hi", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            if (activeSeat == 0 && RummySheddingEngine.satteLegalCards(playerHand, satteBoard).isEmpty()) {
                                Button(onClick = {
                                    banner = "No legal Satte chain · Passed turn"
                                    activeSeat = 1 % effectivePlayers
                                }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.RoseLoss)) {
                                    Text("No Legal Card · Pass", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    GameMode.PRESIDENT -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (presidentPile.isEmpty()) {
                                    Text("Open Lead — Select 1, 2, or 3 matching cards!", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                } else {
                                    presidentPile.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = false, isCompactTrick = true, cardWidth = centerCardW) }
                                }
                            }
                            if (activeSeat == 0) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val chosen = selectedIndices.sorted().mapNotNull { playerHand.getOrNull(it) }
                                    val validSet = chosen.isNotEmpty() && chosen.all { it.rank == chosen[0].rank } &&
                                        (presidentPile.isEmpty() || (chosen.size == presidentGroupSize &&
                                            RummySheddingEngine.presidentPower(chosen[0].rank) > RummySheddingEngine.presidentPower(presidentPile[0].rank)))
                                    Button(
                                        enabled = validSet,
                                        onClick = {
                                            val rem = playerHand.filterIndexed { i, _ -> i !in selectedIndices }
                                            hands = hands.mapIndexed { i, h -> if (i == 0) rem else h }
                                            selectedIndices = emptySet()
                                            presidentLastActor = 0
                                            presidentPassed = emptySet()
                                            if (chosen[0].rank == Rank.TWO) {
                                                presidentPile = emptyList(); presidentGroupSize = 0
                                                banner = "You burned the pile with 2!"
                                                if (rem.isEmpty()) finishMatch(true, "You emptied your hand to become President!")
                                            } else {
                                                presidentPile = chosen; presidentGroupSize = chosen.size
                                                banner = "You played ${chosen.size}× ${chosen[0].rank.label}"
                                                if (rem.isEmpty()) finishMatch(true, "You emptied your hand to become President!")
                                                else activeSeat = 1 % effectivePlayers
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                    ) { Text("Play Selected (${chosen.size})", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                                    if (presidentPile.isNotEmpty()) {
                                        OutlinedButton(onClick = {
                                            presidentPassed = presidentPassed + 0
                                            banner = "You passed"
                                            var nextSeat = 1 % effectivePlayers
                                            if (presidentLastActor == nextSeat) {
                                                presidentPile = emptyList(); presidentGroupSize = 0; presidentPassed = emptySet()
                                            }
                                            activeSeat = nextSeat
                                        }) { Text("Pass", color = Color.White, fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.CRAZY_8S -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = activeSeat == 0 && !awaitingSuitPick) {
                                    replenishStockIfEmpty()
                                    if (stock.isNotEmpty()) {
                                        val c = stock.first(); stock = stock.drop(1)
                                        hands = hands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                        banner = "You drew 1 card"
                                        activeSeat = ((0 + crazyDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                    }
                                }) {
                                    FaceDownCardView(cardBack = saveState.cardBack, cardWidth = centerCardW)
                                    Text("Draw (${stock.size})", color = DeckColors.GoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    discardPile.lastOrNull()?.let { OriginalPlayingCardView(card = it, isPlayable = false, isCompactTrick = true, cardWidth = centerCardW) }
                                    Text("Active Suit: ${crazySuit.symbol}", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (awaitingSuitPick) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Suit.entries.forEach { s ->
                                        Button(onClick = {
                                            crazySuit = s
                                            awaitingSuitPick = false
                                            banner = "Wild 8 set suit to ${s.symbol}!"
                                            activeSeat = ((0 + crazyDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                            Text("${s.symbol} ${s.label}", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.UNO -> {
                        val myUno = unoHands.getOrElse(0) { emptyList() }
                        val top = unoDiscard.last()
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = activeSeat == 0 && !awaitingUnoColor) {
                                    replenishUnoIfEmpty()
                                    if (unoStock.isNotEmpty()) {
                                        val c = unoStock.first(); unoStock = unoStock.drop(1)
                                        unoHands = unoHands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                        unoShouted = false
                                        banner = "Drew 1 UNO card"
                                        activeSeat = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                    }
                                }) {
                                    FaceDownCardView(cardBack = saveState.cardBack, cardWidth = centerCardW)
                                    Text("Draw (${unoStock.size})", color = DeckColors.GoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                UnoCardView(card = top, playable = false, isCompact = isLandscape)
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(unoActiveColor.hex)) {
                                    Text(unoActiveColor.label, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                }
                            }
                            if (myUno.size in 1..2 && !unoShouted) {
                                Button(onClick = { unoShouted = true; banner = "UNO SHOUTED!" }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))) {
                                    Text("SHOUT UNO!", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                            if (awaitingUnoColor) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(UnoColor.RED, UnoColor.YELLOW, UnoColor.GREEN, UnoColor.BLUE).forEach { uc ->
                                        Button(onClick = {
                                            unoActiveColor = uc
                                            awaitingUnoColor = false
                                            val topCard = unoDiscard.last()
                                            var step = unoDir
                                            if (topCard.value == UnoValue.WILD_FOUR) {
                                                val victim = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                                repeat(4) {
                                                    replenishUnoIfEmpty()
                                                    if (unoStock.isNotEmpty()) {
                                                        val c = unoStock.first(); unoStock = unoStock.drop(1)
                                                        unoHands = unoHands.mapIndexed { i, x -> if (i == victim) x + c else x }
                                                    }
                                                }
                                                step *= 2
                                            }
                                            activeSeat = ((0 + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        }, colors = ButtonDefaults.buttonColors(containerColor = Color(uc.hex))) {
                                            Text(uc.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {}
            }
            SeatTransferPill(
                text = transferEvent?.first,
                isTake = transferEvent?.second ?: true,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp)
            )
        }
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
                onPlayAgain = { dealEpoch += 1 },
                onLobby = onExitLobby
            )
        }
}

@Composable
private fun UnoCardView(card: UnoCard, playable: Boolean, isCompact: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(card.color.hex),
        border = BorderStroke(if (playable) 2.2.dp else 1.2.dp, if (playable) DeckColors.GoldAccent else Color.White),
        modifier = Modifier.size(width = if (isCompact) 44.dp else 52.dp, height = if (isCompact) 64.dp else 74.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            Text(card.value.shortLabel, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = if (isCompact) 10.sp else 11.sp, modifier = Modifier.align(Alignment.TopStart))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.22f),
                modifier = Modifier.size(if (isCompact) 28.dp else 34.dp).align(Alignment.Center)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(card.value.shortLabel, color = Color.White, fontWeight = FontWeight.Black, fontSize = if (isCompact) 13.sp else 15.sp)
                }
            }
            Text(card.value.shortLabel, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = if (isCompact) 10.sp else 11.sp, modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}
