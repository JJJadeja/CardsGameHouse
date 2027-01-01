package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.deckhouse.cardtable.data.CardSoundEngine
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.engine.*
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val rivalAvatars = remember(playerAvatar, gameMode) { prioritizedRivals(playerAvatar, gameMode) }

    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    var rulesOpen by remember { mutableStateOf(false) }
    var pendingSummary by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<Triple<Boolean, String, List<ShowdownSeatHand>>?>(null)
    }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var summaryShowdown by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<ShowdownSeatHand>>(emptyList()) }
    LaunchedEffect(pendingSummary, dealEpoch) {
        val pending = pendingSummary ?: return@LaunchedEffect
        delay(1150L)
        summaryShowdown = pending.third
        summaryInfo = pending.first to pending.second
        pendingSummary = null
    }
    var arrangeStyleIdx by remember(gameMode) { mutableIntStateOf(0) }
    val availableStyles = remember(gameMode) { gameMode.availableArrangeStyles() }
    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var rivalActionTag by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Int, String>?>(null) }
    var transferEvent by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(transferEvent) {
        val evt = transferEvent ?: return@LaunchedEffect
        if (evt.second) CardSoundEngine.playTrumpChime(saveState.soundEnabled)
        else CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
    }
    LaunchedEffect(rivalActionTag) {
        if (rivalActionTag != null) CardSoundEngine.playCardSnap(saveState.soundEnabled)
    }

    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val juice = rememberTableJuiceController()
    val flightCardW = if (isLandscape) 38f else 54f
    var newlyDrawnKey by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<String?>(null) }
    var arrangeEpoch by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var pendingDiscardSeq by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var hideDiscardTop by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(false) }

    LaunchedEffect(gameMode, effectivePlayers, dealEpoch) {
        cardFlights.clear()
        juice.clear()
    }
    LaunchedEffect(playerSpeech) {
        if (playerSpeech != null && summaryInfo == null) {
            delay(1950L)
            playerSpeech = null
        }
    }
    LaunchedEffect(newlyDrawnKey) {
        if (newlyDrawnKey != null) {
            delay(1750L)
            newlyDrawnKey = null
        }
    }
    LaunchedEffect(pendingDiscardSeq) {
        if (pendingDiscardSeq > 0) {
            delay(430L)
            hideDiscardTop = false
        }
    }
    LaunchedEffect(summaryInfo, pendingSummary, activeSeat, drawDiscardPhase) {
        if (summaryInfo != null || pendingSummary != null || (activeSeat != 0 && dragMode == "vertical")) {
            draggingKey = null
            dragMode = ""
            dragOffsetX = 0f
            dragOffsetY = 0f
            draggedCardSnapshot = null
            dragStartRootCenter = Offset.Zero
        }
    }

    fun launchPlayerDiscardFlight(card: PlayingCard, fromOffset: Offset? = null, targetKey: String = "discard", hideTop: Boolean = true) {
        val seq = if (hideTop) {
            pendingDiscardSeq += 1
            hideDiscardTop = true
            pendingDiscardSeq
        } else 0
        cardFlights.launchSeatPlay(
            fromSeat = 0,
            toKey = targetKey,
            card = card,
            faceUpAtEnd = true,
            fromRootOffset = fromOffset,
            cardWidthDp = flightCardW,
            glowColor = DeckColors.GoldAccent,
            onLanded = if (hideTop) {
                { if (pendingDiscardSeq == seq) hideDiscardTop = false }
            } else null
        )
    }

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
            GameMode.INDIAN_RUMMY -> effectivePlayers * 13 + 2
            GameMode.GIN_RUMMY -> 21
            GameMode.MARRIAGE_21 -> effectivePlayers * 21 + 2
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
    var openingDiscardUntouched by remember(dealDeck) { mutableStateOf(true) }
    var confirmDiscardKey by remember(gameMode, dealEpoch, drawDiscardPhase) { mutableStateOf<String?>(null) }
    var finishTargetBounds by remember(gameMode, dealEpoch) { mutableStateOf<Rect?>(null) }
    var discardTargetBounds by remember(gameMode, dealEpoch) { mutableStateOf<Rect?>(null) }
    var rootOffsetInWindow by remember { mutableStateOf(Offset.Zero) }
    var dragStartRootCenter by remember { mutableStateOf(Offset.Zero) }
    var draggedCardHalfSize by remember { mutableStateOf(Offset.Zero) }
    var draggedCardSnapshot by remember(gameMode, dealEpoch) { mutableStateOf<PlayingCard?>(null) }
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

    // UNO dedicated deck + optional twists state
    val unoTwists = saveState.unoTwists()
    val unoInitBundle = remember(gameMode, effectivePlayers, dealEpoch, unoTwists) {
        if (gameMode == GameMode.UNO) {
            val uDeck = RummySheddingEngine.buildUnoDeck(unoTwists)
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
    var awaitingUnoSwap by remember(unoInitBundle) { mutableStateOf(false) }
    var unoPendingStackAmt by remember(unoInitBundle) { mutableIntStateOf(0) }
    var unoPendingStackMin by remember(unoInitBundle) { mutableIntStateOf(0) }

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
            GameMode.UNO -> "Last Card 108-Deck · Match Color or Number! Tap LAST CARD at 2 cards!"
            GameMode.THIRTY_ONE -> "Build 31 in one Suit! Draw & Discard or Knock."
            else -> gameMode.title
        }
        mutableStateOf(msg)
    }

    fun finishMatch(
        won: Boolean,
        text: String,
        showdown: List<ShowdownSeatHand> = emptyList(),
        immediate: Boolean = false,
        playOutcomeSound: Boolean = true
    ) {
        if (summaryInfo == null && pendingSummary == null) {
            playerMood = if (won) ToonMood.HAPPY else ToonMood.SHOCK
            playerSpeech = if (won) playerAvatar.happyLine else playerAvatar.shockLine
            if (playOutcomeSound) CardSoundEngine.playMatchOutcome(saveState.soundEnabled, won)
            onMatchFinished(won)
            if (immediate || showdown.isEmpty()) {
                summaryShowdown = showdown
                summaryInfo = won to text
            } else {
                banner = "Showdown! Revealing all hands..."
                pendingSummary = Triple(won, text, showdown)
            }
        }
    }

    fun seatLabel(idx: Int): String = if (idx == 0) saveState.playerName else rivalAvatars[(idx - 1) % rivalAvatars.size].displayName

    fun thirtyOneShowdown(currentHands: List<List<PlayingCard>>, reason: String = "Showdown") {
        if (summaryInfo != null || pendingSummary != null) return
        val scores = currentHands.mapIndexed { s, x -> s to RummySheddingEngine.thirtyOneBestTotal(x) }
        val best = scores.maxOfOrNull { it.second } ?: 0.0
        val winners = scores.filter { it.second == best }
        val won = (scores.firstOrNull()?.second ?: 0.0) >= best
        val winnerNames = winners.joinToString(" & ") { seatLabel(it.first) }
        val bestStr = RummySheddingEngine.formatThirtyOneScore(best)
        val headline = if (winners.size > 1) "Tie! $winnerNames ($bestStr)" else "$winnerNames won ($bestStr)!"
        val scoreLine = scores.joinToString(" · ") { "${seatLabel(it.first)} ${RummySheddingEngine.formatThirtyOneScore(it.second)}" }
        val rows = scores.sortedByDescending { it.second }.map { (s, sc) ->
            val sortedCards = currentHands[s].sortedWith(compareBy<PlayingCard> { it.suit.ordinal }.thenByDescending { it.rank.power })
            ShowdownSeatHand(
                name = seatLabel(s),
                cards = sortedCards,
                scoreLabel = "${RummySheddingEngine.formatThirtyOneScore(sc)} / 31",
                isWinner = sc == best,
                subtitle = if (thirtyOneKnockedBy == s) "Knocked" else null
            )
        }
        val isBlitz = best >= 31.0 || reason.contains("31")
        val topSeat = winners.firstOrNull()?.first ?: 0
        juice.trigger(
            ribbon = if (isBlitz) "31 BLITZ!" else if (won) "WINNER!" else "SHOWDOWN",
            badge = if (isBlitz) "31" else null,
            actor = seatLabel(topSeat).substringBefore(" ").uppercase(),
            points = best.toInt().coerceAtLeast(1),
            accent = if (isBlitz || won) DeckColors.GoldAccent else Color(0xFFF59E0B),
            isPlayer = won,
            tier = if (isBlitz) JuiceTier.SLAM else if (won) JuiceTier.HEAVY else JuiceTier.MEDIUM,
            fromKey = "arena",
            toKey = "seat_$topSeat",
            soundEnabled = saveState.soundEnabled,
            pillTextOverride = "$bestStr/31"
        )
        finishMatch(won, "$reason · $headline\n$scoreLine", showdown = rows, playOutcomeSound = false)
    }

    fun rummyShowdownRows(currentHands: List<List<PlayingCard>>, winnerSeat: Int): List<ShowdownSeatHand> {
        val wild = cutJokerCard?.rank ?: Rank.JACK
        return currentHands.indices.sortedBy { if (it == winnerSeat) -1 else it }.map { s ->
            val ev = RummySheddingEngine.evaluateIndianRummy(currentHands[s], wild)
            val groups = buildList {
                addAll(ev.meldGroups)
                if (ev.looseCards.isNotEmpty()) {
                    add("Loose" to ev.looseCards.sortedWith(compareBy<PlayingCard> { it.suit.ordinal }.thenBy { it.rank.power }))
                }
            }
            ShowdownSeatHand(
                name = seatLabel(s),
                cards = currentHands[s].sortedWith(compareBy<PlayingCard> { it.suit.ordinal }.thenBy { it.rank.power }),
                scoreLabel = if (s == winnerSeat) "Valid Show · 0 DW" else "${ev.deadwood} Deadwood",
                isWinner = s == winnerSeat,
                subtitle = "Pure ${ev.pureSeqCount} · Seq ${ev.pureSeqCount + ev.impureSeqCount}",
                cardGroups = groups
            )
        }
    }

    fun marriageShowdownRows(currentHands: List<List<PlayingCard>>, winnerSeat: Int): List<ShowdownSeatHand> {
        val tiplu = cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK)
        return currentHands.indices.sortedBy { if (it == winnerSeat) -1 else it }.map { s ->
            val ev = RummySheddingEngine.evaluateMarriage21(currentHands[s], tiplu)
            val groups = buildList {
                addAll(ev.meldGroups)
                if (ev.looseCards.isNotEmpty()) {
                    add("Loose" to ev.looseCards.sortedWith(compareBy<PlayingCard> { it.suit.ordinal }.thenBy { it.rank.power }))
                }
            }
            ShowdownSeatHand(
                name = seatLabel(s),
                cards = currentHands[s].sortedWith(compareBy<PlayingCard> { it.suit.ordinal }.thenBy { it.rank.power }),
                scoreLabel = if (s == winnerSeat) "Marriage · ${ev.maalPoints} Maal" else "${ev.deadwood} DW · ${ev.maalPoints} Maal",
                isWinner = s == winnerSeat,
                subtitle = "Pure/Tun ${ev.pureSeqAndTunnellaCount}/3",
                cardGroups = groups
            )
        }
    }

    fun ginShowdownRows(myCards: List<PlayingCard>, oppCards: List<PlayingCard>, myDw: Int, oppDw: Int, won: Boolean, mySub: String?, oppSub: String?): List<ShowdownSeatHand> {
        return listOf(
            ShowdownSeatHand(
                name = seatLabel(0),
                cards = myCards.sortedWith(compareBy<PlayingCard> { it.suit.ordinal }.thenBy { it.rank.power }),
                scoreLabel = if (myDw == 0) "GIN (0 DW)" else "$myDw Deadwood",
                isWinner = won,
                subtitle = mySub
            ),
            ShowdownSeatHand(
                name = seatLabel(1),
                cards = oppCards.sortedWith(compareBy<PlayingCard> { it.suit.ordinal }.thenBy { it.rank.power }),
                scoreLabel = if (oppDw == 0) "GIN (0 DW)" else "$oppDw Deadwood",
                isWinner = !won,
                subtitle = oppSub
            )
        ).sortedByDescending { it.isWinner }
    }

    LaunchedEffect(dealEpoch, gameMode) {
        if (gameMode == GameMode.THIRTY_ONE && summaryInfo == null && pendingSummary == null) {
            if (hands.any { RummySheddingEngine.thirtyOneBestTotal(it) >= 31.0 }) {
                delay(450L)
                thirtyOneShowdown(hands, "Dealt 31 Blitz!")
            }
        }
    }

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

    // Clear stale rival speech pill once play returns to the user and settles
    LaunchedEffect(activeSeat, rivalActionTag) {
        if (activeSeat == 0 && rivalActionTag != null && summaryInfo == null && pendingSummary == null) {
            delay(1800L)
            if (activeSeat == 0) rivalActionTag = null
        }
    }

    // Bot Loop
    LaunchedEffect(activeSeat, drawDiscardPhase, summaryInfo, pendingSummary, awaitingSuitPick, awaitingUnoColor, awaitingUnoSwap, awaitingPlayerDeclare, dealEpoch) {
        if (activeSeat == 0 || summaryInfo != null || pendingSummary != null || awaitingSuitPick || awaitingUnoColor || awaitingUnoSwap || awaitingPlayerDeclare) return@LaunchedEffect
        val actingSeat = activeSeat
        val actorName = seatLabel(actingSeat).substringBefore(" ")
        val pacing = GamePacing.forMode(gameMode, saveState)
        delay(pacing.thinkMs)
        when (gameMode) {
            GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21 -> {
                val h = hands[actingSeat].toMutableList()
                val topDiscard = discardPile.lastOrNull()
                val wildRank = cutJokerCard?.rank
                val topIsLockedWild = topDiscard != null && wildRank != null &&
                    (gameMode == GameMode.INDIAN_RUMMY || gameMode == GameMode.MARRIAGE_21) &&
                    topDiscard.rank == wildRank && !openingDiscardUntouched
                val wantsDiscard = topDiscard != null && !topIsLockedWild && when (gameMode) {
                    GameMode.INDIAN_RUMMY -> {
                        val wr = wildRank ?: Rank.JACK
                        val curEv = RummySheddingEngine.evaluateIndianRummy(h, wr)
                        val withEv = RummySheddingEngine.evaluateIndianRummy(h + topDiscard, wr)
                        val curReq = curEv.pureSeqCount.coerceAtMost(1) * 2 + (curEv.pureSeqCount + curEv.impureSeqCount).coerceAtMost(2)
                        val withReq = withEv.pureSeqCount.coerceAtMost(1) * 2 + (withEv.pureSeqCount + withEv.impureSeqCount).coerceAtMost(2)
                        (withEv.canDeclareIndian && !curEv.canDeclareIndian) ||
                            withReq > curReq ||
                            (withReq == curReq && withEv.deadwood <= curEv.deadwood - 3)
                    }
                    GameMode.GIN_RUMMY -> {
                        val curDw = RummySheddingEngine.evaluateGinRummy(h).first
                        val cand = h + topDiscard
                        val dropI = RummySheddingEngine.chooseWorstDiscard(cand, null)
                        val nextDw = RummySheddingEngine.evaluateGinRummy(cand.filterIndexed { i, _ -> i != dropI }).first
                        nextDw <= curDw - 2
                    }
                    GameMode.MARRIAGE_21 -> {
                        val tiplu = cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK)
                        val curM = RummySheddingEngine.evaluateMarriage21(h, tiplu)
                        val withM = RummySheddingEngine.evaluateMarriage21(h + topDiscard, tiplu)
                        (withM.validAllMelds && !curM.validAllMelds) ||
                            withM.pureSeqAndTunnellaCount > curM.pureSeqAndTunnellaCount ||
                            (withM.pureSeqAndTunnellaCount == curM.pureSeqAndTunnellaCount && withM.deadwood <= curM.deadwood - 4)
                    }
                    else -> false
                }
                val tookDiscard = if (wantsDiscard && topDiscard != null) {
                    hideDiscardTop = false
                    openingDiscardUntouched = false
                    cardFlights.launchDrawToSeat(
                        fromKey = "discard",
                        toSeat = actingSeat,
                        card = topDiscard,
                        startFaceUp = true,
                        cardWidthDp = flightCardW
                    )
                    discardPile = discardPile.dropLast(1)
                    h.add(topDiscard)
                    true
                } else {
                    replenishStockIfEmpty()
                    if (stock.isNotEmpty()) {
                        cardFlights.launchDrawToSeat(
                            fromKey = "stock",
                            toSeat = actingSeat,
                            card = null,
                            startFaceUp = false,
                            cardWidthDp = flightCardW
                        )
                        h.add(stock.first())
                        stock = stock.drop(1)
                    }
                    false
                }
                // Beat 1: Show clearly whether the rival drew from stock or picked the open discard, syncing hand badge on landing
                val drawText = if (tookDiscard && topDiscard != null) {
                    "Took ${topDiscard.rank.label}${topDiscard.suit.symbol}"
                } else {
                    "Drew Stock"
                }
                rivalActionTag = actingSeat to drawText
                transferEvent = (if (tookDiscard && topDiscard != null) "$actorName took ${topDiscard.rank.label}${topDiscard.suit.symbol}" else "$actorName drew from Stock") to true
                banner = "$actorName $drawText..."
                delay(280L)
                hands = hands.mapIndexed { i, x -> if (i == actingSeat) h.toList() else x }
                delay(380L)

                if (gameMode == GameMode.INDIAN_RUMMY) {
                    val eval = RummySheddingEngine.evaluateIndianRummy(h, wildRank ?: Rank.JACK)
                    if (eval.canDeclareIndian) {
                        val finalBot = if (h.size == 14) {
                            val dc = eval.recommendedDeclareDrop ?: h.last()
                            val di = h.indexOfFirst { it.id == dc.id }.let { if (it >= 0) it else h.lastIndex }
                            discardPile = discardPile + dc
                            h.filterIndexed { i, _ -> i != di }
                        } else h.toList()
                        val finalHands = hands.mapIndexed { i, x -> if (i == actingSeat) finalBot else x }
                        hands = finalHands
                        rivalActionTag = actingSeat to "DECLARED!"
                        transferEvent = null
                        juice.trigger(
                            ribbon = "DECLARED!",
                            badge = "SHOW",
                            actor = actorName.uppercase(),
                            points = 1,
                            accent = Color(0xFFF59E0B),
                            isPlayer = false,
                            tier = JuiceTier.HEAVY,
                            fromKey = "arena",
                            toKey = "seat_$actingSeat",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        finishMatch(false, "${seatLabel(actingSeat)} declared valid Indian Rummy Show!", rummyShowdownRows(finalHands, actingSeat), playOutcomeSound = false)
                        return@LaunchedEffect
                    }
                } else if (gameMode == GameMode.GIN_RUMMY) {
                    val (dw, _) = RummySheddingEngine.evaluateGinRummy(h.dropLast(1))
                    if (dw <= 6 && h.size >= 11) {
                        val dropIdx = RummySheddingEngine.chooseWorstDiscard(h, null)
                        val dropCard = h[dropIdx]
                        val rem = h.filterIndexed { i, _ -> i != dropIdx }
                        val finalDw = RummySheddingEngine.evaluateGinRummy(rem).first
                        if (finalDw <= 8) {
                            val myCards = hands[0]
                            val myDw = RummySheddingEngine.evaluateGinRummy(myCards).first
                            val undercut = finalDw > 0 && myDw <= finalDw
                            val won = undercut
                            val finalHands = hands.mapIndexed { i, x -> if (i == actingSeat) rem else x }
                            hands = finalHands
                            discardPile = discardPile + dropCard
                            rivalActionTag = actingSeat to if (finalDw == 0) "GIN!" else "KNOCK ($finalDw)!"
                            transferEvent = null
                            val ptsGain = when {
                                finalDw == 0 -> 25 + myDw
                                undercut -> 25 + (finalDw - myDw)
                                else -> (myDw - finalDw).coerceAtLeast(1)
                            }
                            juice.trigger(
                                ribbon = when {
                                    finalDw == 0 -> "GIN!"
                                    undercut -> "UNDERCUT!"
                                    else -> "KNOCK!"
                                },
                                badge = if (finalDw == 0) "0 DW" else if (undercut) "+$ptsGain" else null,
                                actor = if (undercut) "YOU" else actorName.uppercase(),
                                points = ptsGain,
                                accent = if (undercut) Color(0xFF34D399) else if (finalDw == 0) Color(0xFFEF4444) else Color(0xFFF59E0B),
                                isPlayer = won,
                                tier = if (finalDw == 0 || undercut) JuiceTier.SLAM else JuiceTier.HEAVY,
                                fromKey = "arena",
                                toKey = if (won) "seat_0" else "seat_$actingSeat",
                                soundEnabled = saveState.soundEnabled,
                                pillTextOverride = "+$ptsGain PT"
                            )
                            val msg = when {
                                finalDw == 0 -> "${seatLabel(actingSeat)} hit GIN! (0 vs your $myDw dw · +${25 + myDw})"
                                undercut -> "UNDERCUT! Your $myDw dw beat ${seatLabel(actingSeat)}'s knock ($finalDw dw) (+${25 + (finalDw - myDw)})!"
                                else -> "${seatLabel(actingSeat)} knocked ($finalDw dw) vs your $myDw dw!"
                            }
                            finishMatch(
                                won,
                                msg,
                                ginShowdownRows(myCards, rem, myDw, finalDw, won, if (undercut) "UNDERCUT!" else null, if (finalDw == 0) "Called Gin" else "Knocked"),
                                playOutcomeSound = false
                            )
                            return@LaunchedEffect
                        }
                    }
                } else if (gameMode == GameMode.MARRIAGE_21) {
                    val tiplu = cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK)
                    val m = RummySheddingEngine.evaluateMarriage21(h, tiplu)
                    if (m.validAllMelds) {
                        val finalBot = if (h.size == 22) {
                            val dc = m.recommendedDeclareDrop ?: h.last()
                            val di = h.indexOfFirst { it.id == dc.id }.let { if (it >= 0) it else h.lastIndex }
                            discardPile = discardPile + dc
                            h.filterIndexed { i, _ -> i != di }
                        } else h.toList()
                        val finalHands = hands.mapIndexed { i, x -> if (i == actingSeat) finalBot else x }
                        hands = finalHands
                        rivalActionTag = actingSeat to "MARRIAGE!"
                        transferEvent = null
                        juice.trigger(
                            ribbon = "MARRIAGE!",
                            badge = "${m.maalPoints}M",
                            actor = actorName.uppercase(),
                            points = m.maalPoints.coerceAtLeast(1),
                            accent = Color(0xFFF59E0B),
                            isPlayer = false,
                            tier = JuiceTier.SLAM,
                            fromKey = "arena",
                            toKey = "seat_$actingSeat",
                            soundEnabled = saveState.soundEnabled,
                            pillTextOverride = "${m.maalPoints} MAAL"
                        )
                        finishMatch(false, "${seatLabel(actingSeat)} declared 21-Card Marriage (${m.maalPoints} Maal)!", marriageShowdownRows(finalHands, actingSeat), playOutcomeSound = false)
                        return@LaunchedEffect
                    }
                }
                // Beat 2: Flick the discarded card face-down -> face-up onto the discard pile, updating the pile right as it lands
                val dropIdx = RummySheddingEngine.chooseWorstDiscard(h, if (gameMode == GameMode.GIN_RUMMY) null else wildRank)
                val dropped = h.removeAt(dropIdx)
                hands = hands.mapIndexed { i, x -> if (i == actingSeat) h.toList() else x }
                val cardStr = "${dropped.rank.label}${dropped.suit.symbol}"
                rivalActionTag = actingSeat to "Dropped $cardStr"
                transferEvent = "$actorName dropped $cardStr" to false
                banner = "$actorName dropped $cardStr"
                cardFlights.launchSeatPlay(
                    fromSeat = actingSeat,
                    toKey = "discard",
                    card = dropped,
                    faceUpAtEnd = true,
                    cardWidthDp = flightCardW,
                    glowColor = Color(0xFFFB7185)
                )
                delay(295L)
                discardPile = discardPile + dropped
                openingDiscardUntouched = false
                delay(330L)
                transferEvent = null
                activeSeat = (actingSeat + 1) % effectivePlayers
                if (activeSeat == 0) drawDiscardPhase = "draw"
            }

            GameMode.SATTE_PE_SATTA -> {
                val h = hands[activeSeat]
                val legal = RummySheddingEngine.satteLegalCards(h, satteBoard)
                if (legal.isNotEmpty()) {
                    val play = legal.first()
                    val rem = h.filterNot { it == play }
                    hands = hands.mapIndexed { i, x -> if (i == activeSeat) rem else x }
                    rivalActionTag = actingSeat to "Played ${play.rank.label}${play.suit.symbol}"
                    cardFlights.launchSeatPlay(actingSeat, "center", card = play, cardWidthDp = flightCardW)
                    delay(280L)
                    val b = satteBoard.toMutableMap()
                    val cur = b[play.suit]
                    b[play.suit] = if (cur == null) 7 to 7 else minOf(cur.first, play.rank.power) to maxOf(cur.second, play.rank.power)
                    satteBoard = b
                    banner = "${seatLabel(activeSeat)} placed ${play.rank.label}${play.suit.symbol}"
                    if (rem.isEmpty()) {
                        juice.trigger(
                            ribbon = "OUT!",
                            badge = "SATTE PE SATTA",
                            actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                            points = 1,
                            accent = DeckColors.RoseLoss,
                            isPlayer = false,
                            tier = JuiceTier.HEAVY,
                            fromKey = "arena",
                            toKey = "seat_$activeSeat",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        finishMatch(false, "${seatLabel(activeSeat)} emptied their hand in Satte Pe Satta!", playOutcomeSound = false)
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
                    choice.forEachIndexed { idx, c ->
                        cardFlights.launch(
                            fromKey = "seat_$actingSeat",
                            toKey = "center",
                            card = c,
                            startFaceUp = false,
                            endFaceUp = true,
                            delayMs = idx * 45,
                            cardWidthDp = flightCardW
                        )
                    }
                    delay(290L)
                    presidentLastActor = activeSeat
                    presidentPassed = emptySet()
                    if (choice[0].rank == Rank.TWO) {
                        presidentPile = emptyList()
                        presidentGroupSize = 0
                        banner = "${seatLabel(activeSeat)} burned the pile with 2!"
                        rivalActionTag = actingSeat to "Burned 2!"
                        if (rem.isEmpty()) {
                            juice.trigger(
                                ribbon = "PRESIDENT!",
                                badge = "BURN 2 WIN",
                                actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                                points = 1,
                                accent = DeckColors.RoseLoss,
                                isPlayer = false,
                                tier = JuiceTier.HEAVY,
                                fromKey = "arena",
                                toKey = "seat_$activeSeat",
                                soundEnabled = saveState.soundEnabled,
                                showScorePill = false
                            )
                            finishMatch(false, "${seatLabel(activeSeat)} became President!", playOutcomeSound = false)
                            return@LaunchedEffect
                        } else {
                            juice.trigger(
                                ribbon = "BURN 2!",
                                actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                                points = choice.size,
                                accent = DeckColors.GoldAccent,
                                isPlayer = false,
                                tier = JuiceTier.HEAVY,
                                fromKey = "arena",
                                toKey = "seat_$activeSeat",
                                soundEnabled = saveState.soundEnabled,
                                showScorePill = false
                            )
                        }
                    } else {
                        presidentPile = choice
                        presidentGroupSize = choice.size
                        banner = "${seatLabel(activeSeat)} played ${choice.size}× ${choice[0].rank.label}"
                        rivalActionTag = actingSeat to "Played ${choice.size}× ${choice[0].rank.label}"
                        if (rem.isEmpty()) {
                            juice.trigger(
                                ribbon = "PRESIDENT!",
                                actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                                points = 1,
                                accent = DeckColors.RoseLoss,
                                isPlayer = false,
                                tier = JuiceTier.HEAVY,
                                fromKey = "arena",
                                toKey = "seat_$activeSeat",
                                soundEnabled = saveState.soundEnabled,
                                showScorePill = false
                            )
                            finishMatch(false, "${seatLabel(activeSeat)} cleared all cards to win President!", playOutcomeSound = false)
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
                    rivalActionTag = actingSeat to "Played ${match.rank.label}${match.suit.symbol}"
                    cardFlights.launchSeatPlay(actingSeat, "discard", card = match, cardWidthDp = flightCardW)
                    delay(290L)
                    discardPile = discardPile + match
                    crazySuit = if (match.rank == Rank.EIGHT) {
                        rem.groupingBy { it.suit }.eachCount().maxByOrNull { it.value }?.key ?: Suit.SPADES
                    } else match.suit
                    if (rem.isEmpty()) {
                        juice.trigger(
                            ribbon = "CRAZY 8s!",
                            actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                            points = 1,
                            accent = DeckColors.RoseLoss,
                            isPlayer = false,
                            tier = JuiceTier.HEAVY,
                            fromKey = "arena",
                            toKey = "seat_$activeSeat",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        finishMatch(false, "${seatLabel(activeSeat)} shed their last card in Crazy 8s!", playOutcomeSound = false)
                        return@LaunchedEffect
                    }
                    var step = crazyDir
                    if (match.rank == Rank.QUEEN && effectivePlayers > 2) crazyDir *= -1
                    else if (match.rank == Rank.JACK) step *= 2
                    val nextSeat = ((activeSeat + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                    if (match.rank == Rank.TWO) {
                        repeat(2) { drawIdx ->
                            replenishStockIfEmpty()
                            if (stock.isNotEmpty()) {
                                val drawn = stock.first(); stock = stock.drop(1)
                                cardFlights.launchDrawToSeat("stock", nextSeat, card = drawn, delayMs = drawIdx * 80, cardWidthDp = flightCardW)
                                hands = hands.mapIndexed { i, x -> if (i == nextSeat) x + drawn else x }
                            }
                        }
                        juice.trigger(
                            ribbon = "+2 DRAW!",
                            actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                            points = 2,
                            accent = if (nextSeat == 0) DeckColors.RoseLoss else DeckColors.GoldAccent,
                            isPlayer = nextSeat != 0,
                            tier = JuiceTier.MEDIUM,
                            fromKey = "arena",
                            toKey = "seat_$nextSeat",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                    }
                    banner = "${seatLabel(activeSeat)} played ${match.rank.label}${match.suit.symbol} (Suit ${crazySuit.symbol})"
                    activeSeat = nextSeat
                } else {
                    replenishStockIfEmpty()
                    if (stock.isNotEmpty()) {
                        val drawn = stock.first(); stock = stock.drop(1)
                        cardFlights.launchDrawToSeat("stock", actingSeat, cardWidthDp = flightCardW)
                        delay(260L)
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
                val stackMin = if (unoTwists.stacking) unoPendingStackMin else 0
                val legalList = h.filter { RummySheddingEngine.canPlayUno(it, top, unoActiveColor, stackMin) }
                val playable = if (stackMin > 0) {
                    legalList.minByOrNull { it.value.drawPenaltyPower() }
                } else {
                    legalList.firstOrNull { it.color != UnoColor.WILD } ?: legalList.firstOrNull()
                }
                if (playable != null) {
                    val rem = h.filterNot { it.id == playable.id }
                    unoHands = unoHands.mapIndexed { i, x -> if (i == activeSeat) rem else x }
                    cardFlights.launch(
                        fromKey = "seat_$actingSeat",
                        toKey = "discard",
                        startFaceUp = false,
                        endFaceUp = true,
                        solidTint = Color(playable.color.hex),
                        solidLabel = playable.value.shortLabel,
                        cardWidthDp = flightCardW,
                        glowColor = Color(playable.color.hex)
                    )
                    delay(290L)
                    unoDiscard = unoDiscard + playable
                    unoActiveColor = if (playable.color == UnoColor.WILD) {
                        rem.filter { it.color != UnoColor.WILD }.groupingBy { it.color }.eachCount().maxByOrNull { it.value }?.key ?: UnoColor.RED
                    } else playable.color
                    if (rem.isEmpty()) {
                        unoPendingStackAmt = 0
                        unoPendingStackMin = 0
                        juice.trigger(
                            ribbon = "LAST CARD!",
                            actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                            points = 1,
                            accent = DeckColors.RoseLoss,
                            isPlayer = false,
                            tier = JuiceTier.HEAVY,
                            fromKey = "arena",
                            toKey = "seat_$activeSeat",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        finishMatch(false, "${seatLabel(activeSeat)} won Last Card!", playOutcomeSound = false)
                        return@LaunchedEffect
                    }
                    var step = unoDir
                    var actionHoldMs = 0L
                    var effectNote = ""
                    var victimSeatTag: Pair<Int, String>? = null
                    val drawPow = playable.value.drawPenaltyPower()
                    when {
                        playable.value == UnoValue.REVERSE -> {
                            if (effectivePlayers == 2) {
                                step *= 2
                                effectNote = " · Reversed & skipped!"
                            } else {
                                unoDir *= -1
                                step = unoDir
                                effectNote = " · Direction reversed!"
                            }
                            actionHoldMs = pacing.skipHoldMs
                        }
                        playable.value == UnoValue.SKIP -> {
                            val skipped = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                            val skippedName = if (skipped == 0) "YOU" else seatLabel(skipped).substringBefore(" ")
                            effectNote = " · $skippedName skipped!"
                            if (skipped != 0) victimSeatTag = skipped to "Skipped!"
                            step *= 2
                            actionHoldMs = pacing.skipHoldMs
                        }
                        playable.value == UnoValue.SKIP_ALL -> {
                            step = 0
                            effectNote = " · Skipped everyone! Plays again!"
                            actionHoldMs = pacing.skipHoldMs
                            juice.trigger(
                                ribbon = "SKIP ALL!",
                                actor = actorName.uppercase(),
                                points = 1,
                                accent = Color(playable.color.hex),
                                isPlayer = false,
                                tier = JuiceTier.MEDIUM,
                                fromKey = "arena",
                                soundEnabled = saveState.soundEnabled,
                                showScorePill = false
                            )
                        }
                        drawPow > 0 -> {
                            if (unoTwists.stacking) {
                                unoPendingStackAmt += drawPow
                                unoPendingStackMin = drawPow
                                val nxt = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                val nxtName = if (nxt == 0) "YOU" else seatLabel(nxt).substringBefore(" ")
                                effectNote = " · Stack is now +$unoPendingStackAmt on $nxtName!"
                                victimSeatTag = actingSeat to "Stack +$unoPendingStackAmt!"
                                actionHoldMs = pacing.penaltyHoldMs
                                juice.trigger(
                                    ribbon = "STACK +$unoPendingStackAmt!",
                                    actor = actorName.uppercase(),
                                    points = unoPendingStackAmt,
                                    accent = if (nxt == 0) DeckColors.RoseLoss else DeckColors.GoldAccent,
                                    isPlayer = nxt != 0,
                                    tier = if (unoPendingStackAmt >= 4) JuiceTier.SLAM else JuiceTier.HEAVY,
                                    fromKey = "arena",
                                    toKey = "seat_$nxt",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            } else {
                                val victim = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                val victimName = if (victim == 0) "YOU" else seatLabel(victim).substringBefore(" ")
                                banner = "$actorName played ${unoActiveColor.label} +$drawPow → $victimName draws $drawPow!"
                                rivalActionTag = if (victim != 0) victim to "Drew +$drawPow!" else actingSeat to "Hit YOU +$drawPow!"
                                repeat(drawPow) { drawIdx ->
                                    replenishUnoIfEmpty()
                                    if (unoStock.isNotEmpty()) {
                                        val c = unoStock.first(); unoStock = unoStock.drop(1)
                                        cardFlights.launchDrawToSeat("stock", victim, delayMs = drawIdx * 130, cardWidthDp = flightCardW)
                                        unoHands = unoHands.mapIndexed { i, x -> if (i == victim) x + c else x }
                                    }
                                }
                                effectNote = " → $victimName drew +$drawPow!"
                                victimSeatTag = victim to "Drew +$drawPow!"
                                step *= 2
                                actionHoldMs = pacing.penaltyHoldMs
                                juice.trigger(
                                    ribbon = "DRAW +$drawPow!",
                                    actor = actorName.uppercase(),
                                    points = drawPow,
                                    accent = if (victim == 0) DeckColors.RoseLoss else Color(playable.color.hex),
                                    isPlayer = victim != 0,
                                    tier = if (drawPow >= 4) JuiceTier.SLAM else JuiceTier.HEAVY,
                                    fromKey = "arena",
                                    toKey = "seat_$victim",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            }
                        }
                        playable.value == UnoValue.SHUFFLE_ALL -> {
                            val pool = unoHands.flatten().shuffled()
                            val dealt = MutableList(effectivePlayers) { mutableListOf<UnoCard>() }
                            pool.forEachIndexed { i, c -> dealt[(activeSeat + i) % effectivePlayers].add(c) }
                            juice.trigger(
                                ribbon = "SHUFFLE ALL!",
                                actor = actorName.uppercase(),
                                points = 1,
                                accent = DeckColors.GoldAccent,
                                isPlayer = false,
                                tier = JuiceTier.SLAM,
                                fromKey = "arena",
                                soundEnabled = saveState.soundEnabled,
                                showScorePill = false
                            )
                            unoHands = dealt
                            effectNote = " · All hands shuffled & re-dealt!"
                            actionHoldMs = pacing.penaltyHoldMs
                        }
                        playable.value == UnoValue.SWAP_HANDS || (unoTwists.sevenZero && playable.value == UnoValue.SEVEN) -> {
                            val target = (0 until effectivePlayers)
                                .filter { it != activeSeat }
                                .minByOrNull { unoHands[it].size } ?: ((activeSeat + 1) % effectivePlayers)
                            val myNow = unoHands[activeSeat]
                            val tgNow = unoHands[target]
                            unoHands = unoHands.mapIndexed { i, x ->
                                when (i) {
                                    activeSeat -> tgNow
                                    target -> myNow
                                    else -> x
                                }
                            }
                            val tgName = if (target == 0) "YOU" else seatLabel(target).substringBefore(" ")
                            effectNote = " · Swapped hands with $tgName!"
                            victimSeatTag = target to "Swapped!"
                            actionHoldMs = pacing.penaltyHoldMs
                        }
                        unoTwists.sevenZero && playable.value == UnoValue.ZERO -> {
                            val rotated = MutableList(effectivePlayers) { emptyList<UnoCard>() }
                            for (s in 0 until effectivePlayers) {
                                val dst = ((s + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                rotated[dst] = unoHands[s]
                            }
                            unoHands = rotated
                            effectNote = " · 0 Twist! All hands rotated!"
                            actionHoldMs = pacing.penaltyHoldMs
                        }
                        else -> {
                            actionHoldMs = pacing.cardActionMs
                        }
                    }
                    banner = "$actorName played ${unoActiveColor.label} ${playable.value.shortLabel}$effectNote${if (rem.size == 1) " · LAST CARD!" else ""}"
                    rivalActionTag = victimSeatTag ?: (actingSeat to if (rem.size == 1) "LAST CARD!" else "Played ${playable.value.shortLabel}")
                    if (actionHoldMs > 0L) delay(actionHoldMs)
                    activeSeat = ((activeSeat + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                } else if (unoTwists.stacking && unoPendingStackAmt > 0) {
                    val amt = unoPendingStackAmt
                    repeat(amt) { drawIdx ->
                        replenishUnoIfEmpty()
                        if (unoStock.isNotEmpty()) {
                            val c = unoStock.first(); unoStock = unoStock.drop(1)
                            cardFlights.launchDrawToSeat("stock", actingSeat, delayMs = drawIdx * 110, cardWidthDp = flightCardW)
                            unoHands = unoHands.mapIndexed { i, x -> if (i == activeSeat) x + c else x }
                        }
                    }
                    unoPendingStackAmt = 0
                    unoPendingStackMin = 0
                    banner = "Stack penalty! $actorName drew +$amt cards!"
                    rivalActionTag = actingSeat to "Drew +$amt!"
                    delay(pacing.penaltyHoldMs)
                    activeSeat = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                } else {
                    replenishUnoIfEmpty()
                    if (unoStock.isNotEmpty()) {
                        val c = unoStock.first(); unoStock = unoStock.drop(1)
                        cardFlights.launchDrawToSeat("stock", actingSeat, cardWidthDp = flightCardW)
                        delay(320L)
                        unoHands = unoHands.mapIndexed { i, x -> if (i == activeSeat) x + c else x }
                    }
                    banner = "$actorName drew 1 card"
                    rivalActionTag = actingSeat to "Drew 1"
                    delay(pacing.cardActionMs)
                    activeSeat = ((activeSeat + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                }
            }

            GameMode.THIRTY_ONE -> {
                val h = hands.getOrElse(actingSeat) { emptyList() }.toMutableList()
                val curTotal = RummySheddingEngine.thirtyOneBestTotal(h)
                if (thirtyOneKnockedBy == null && curTotal >= 25.0) {
                    thirtyOneKnockedBy = actingSeat
                    thirtyOneFinalLeft = effectivePlayers - 1
                    rivalActionTag = actingSeat to "KNOCKED!"
                    banner = "${seatLabel(actingSeat)} KNOCKED! 1 final round!"
                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                    delay(480L)
                    val nextSeat = (actingSeat + 1) % effectivePlayers
                    activeSeat = nextSeat
                    if (nextSeat == 0) drawDiscardPhase = "draw"
                } else {
                    replenishStockIfEmpty()
                    val topD = discardPile.lastOrNull()
                    if (topD != null && h.any { it.suit == topD.suit }) {
                        cardFlights.launchDrawToSeat("discard", actingSeat, card = topD, startFaceUp = true, cardWidthDp = flightCardW)
                        discardPile = discardPile.dropLast(1)
                        h.add(topD)
                        rivalActionTag = actingSeat to "Took ${topD.rank.label}${topD.suit.symbol}"
                    } else if (stock.isNotEmpty()) {
                        cardFlights.launchDrawToSeat("stock", actingSeat, cardWidthDp = flightCardW)
                        h.add(stock.first()); stock = stock.drop(1)
                        rivalActionTag = actingSeat to "Drew Stock"
                    }
                    delay(280L)
                    hands = hands.mapIndexed { i, x -> if (i == actingSeat) h.toList() else x }
                    delay(320L)
                    if (h.isEmpty() || summaryInfo != null || pendingSummary != null) return@LaunchedEffect
                    // Drop card yielding highest 31 score among 3 remaining
                    var bestDrop = 0
                    var bestScore = -1.0
                    for (i in h.indices) {
                        val sc = RummySheddingEngine.thirtyOneBestTotal(h.filterIndexed { idx, _ -> idx != i })
                        if (sc > bestScore) { bestScore = sc; bestDrop = i }
                    }
                    val dropped = h.removeAt(bestDrop)
                    val nextHands = hands.mapIndexed { i, x -> if (i == actingSeat) h.toList() else x }
                    hands = nextHands
                    rivalActionTag = actingSeat to "Dropped ${dropped.rank.label}${dropped.suit.symbol}"
                    cardFlights.launchSeatPlay(actingSeat, "discard", card = dropped, cardWidthDp = flightCardW, glowColor = Color(0xFFFB7185))
                    delay(290L)
                    discardPile = discardPile + dropped
                    delay(240L)
                    banner = "${seatLabel(actingSeat)} swapped & discarded ${dropped.rank.label}${dropped.suit.symbol}"
                    if (bestScore >= 31.0) {
                        thirtyOneShowdown(nextHands, "${seatLabel(actingSeat)} hit 31 Blitz!")
                        return@LaunchedEffect
                    }
                    if (thirtyOneKnockedBy != null) {
                        thirtyOneFinalLeft -= 1
                        if (thirtyOneFinalLeft <= 0) {
                            thirtyOneShowdown(nextHands)
                            return@LaunchedEffect
                        }
                    }
                    val nextSeat = (actingSeat + 1) % effectivePlayers
                    activeSeat = nextSeat
                    if (nextSeat == 0) drawDiscardPhase = "draw"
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
    val recommendedDropCard: PlayingCard? = when {
        gameMode == GameMode.INDIAN_RUMMY && rummyEval?.canDeclareIndian == true && playerHand.size == 14 -> rummyEval.recommendedDeclareDrop
        gameMode == GameMode.MARRIAGE_21 && marriageEval?.validAllMelds == true && playerHand.size == 22 -> marriageEval.recommendedDeclareDrop
        else -> null
    }
    val recommendedDropIdx = if (recommendedDropCard != null) playerHand.indexOfFirst { it.id == recommendedDropCard.id } else -1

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
        val isSideSeat = speechAlign == Alignment.Start || speechAlign == Alignment.End
        val showChair = isLandscape && (isSideSeat || seatPartition.topSeats.size > 1)
        val leanBias = when (speechAlign) {
            Alignment.Start -> -1f
            Alignment.End -> 1f
            else -> 0f
        }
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
            allowTapEmote = true,
            roomBlendEnabled = isLandscape,
            anchorNameplateTight = isLandscape,
            showChairBack = showChair,
            chairLeanBias = leanBias,
            modifier = Modifier.cardFlightAnchor("seat_$seat").tableJuiceAnchor(juice, "seat_$seat")
        )
    }

    BackHandler(onBack = onExitLobby)

    val rootDensity = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .tableJuiceRoot(juice)
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    rootOffsetInWindow = coords.boundsInRoot().topLeft
                }
            }
    ) {
    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape,
        flightController = cardFlights,
        tableStyle = gameMode.portraitTableStyle(),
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
            ParlorTableMenuButton(
                seatCounts = if (gameMode.allowedSeatCounts().size > 1) gameMode.allowedSeatCounts() else emptyList(),
                selectedSeatCount = effectivePlayers,
                onSelectSeatCount = { onSelectPlayerCount(it) },
                onNewDeal = {
                    cardFlights.clear()
                    juice.clear()
                    dealEpoch += 1
                },
                onOpenRules = { rulesOpen = true },
                onExitLobby = onExitLobby
            )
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
                avatarSize = if (isLandscape) 78.dp else 86.dp,
                turnTimerSeconds = saveState.effectiveTurnTimerSeconds(gameMode),
                modifier = Modifier.cardFlightAnchor("seat_0").tableJuiceAnchor(juice, "seat_0")
            )
        },
        bottomDockContent = {
            if (gameMode == GameMode.UNO) {
                val myUno = unoHands.getOrElse(0) { emptyList() }
                val top = unoDiscard.last()
                fun playUnoCard(idx: Int, uc: UnoCard) {
                    val liveUno = unoHands.getOrElse(0) { emptyList() }
                    val liveIdx = liveUno.indexOfFirst { it.id == uc.id }.let { if (it >= 0) it else idx }
                    if (liveIdx !in liveUno.indices) return
                    val rem = liveUno.filterIndexed { i, _ -> i != liveIdx }.toMutableList()
                    cardFlights.launch(
                        fromKey = "player_hand",
                        toKey = "discard",
                        startFaceUp = true,
                        endFaceUp = true,
                        solidTint = Color(uc.color.hex),
                        solidLabel = uc.value.shortLabel,
                        cardWidthDp = flightCardW,
                        glowColor = Color(uc.color.hex)
                    )
                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                    if (rem.size == 1 && !unoShouted) {
                        repeat(2) { drawIdx ->
                            replenishUnoIfEmpty()
                            if (unoStock.isNotEmpty()) {
                                rem.add(unoStock.first()); unoStock = unoStock.drop(1)
                                cardFlights.launchDrawToSeat("stock", 0, delayMs = drawIdx * 75, cardWidthDp = flightCardW)
                                CardSoundEngine.playCardDeal(saveState.soundEnabled, drawIdx)
                            }
                        }
                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                        banner = "Forgot Last Card! +2 Penalty!"
                        juice.trigger(
                            ribbon = "+2 PENALTY!",
                            badge = "FORGOT CALL",
                            actor = "TABLE",
                            points = 2,
                            accent = DeckColors.RoseLoss,
                            isPlayer = false,
                            tier = JuiceTier.MEDIUM,
                            fromKey = "arena",
                            toKey = "seat_0",
                            soundEnabled = saveState.soundEnabled,
                            playSound = false,
                            showScorePill = false
                        )
                    }
                    unoHands = unoHands.mapIndexed { i, h -> if (i == 0) rem else h }
                    unoDiscard = unoDiscard + uc
                    if (rem.isEmpty()) {
                        unoPendingStackAmt = 0
                        unoPendingStackMin = 0
                        juice.trigger(
                            ribbon = "LAST CARD WIN!",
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
                        finishMatch(true, "You emptied your Last Card hand!", playOutcomeSound = false)
                        return
                    }
                    if (uc.color == UnoColor.WILD) {
                        awaitingUnoColor = true
                    } else {
                        unoActiveColor = uc.color
                        var step = unoDir
                        when {
                            uc.value == UnoValue.REVERSE -> if (effectivePlayers == 2) step *= 2 else { unoDir *= -1; step = unoDir }
                            uc.value == UnoValue.SKIP -> step *= 2
                            uc.value == UnoValue.SKIP_ALL -> {
                                step = 0
                                banner = "Skip Everyone! Play again!"
                                juice.trigger(
                                    ribbon = "SKIP ALL!",
                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                    points = 1,
                                    accent = Color(uc.color.hex),
                                    isPlayer = true,
                                    tier = JuiceTier.MEDIUM,
                                    fromKey = "arena",
                                    toKey = "seat_0",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            }
                            uc.value == UnoValue.DRAW_TWO -> {
                                if (unoTwists.stacking) {
                                    unoPendingStackAmt += 2
                                    unoPendingStackMin = 2
                                    banner = "Stack is now +$unoPendingStackAmt!"
                                    juice.trigger(
                                        ribbon = "STACK +$unoPendingStackAmt!",
                                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                                        points = unoPendingStackAmt,
                                        accent = DeckColors.GoldAccent,
                                        isPlayer = true,
                                        tier = if (unoPendingStackAmt >= 4) JuiceTier.SLAM else JuiceTier.HEAVY,
                                        fromKey = "arena",
                                        toKey = "seat_0",
                                        soundEnabled = saveState.soundEnabled,
                                        showScorePill = false
                                    )
                                } else {
                                    val victim = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                    repeat(2) { drawIdx ->
                                        replenishUnoIfEmpty()
                                        if (unoStock.isNotEmpty()) {
                                            val c = unoStock.first(); unoStock = unoStock.drop(1)
                                            cardFlights.launchDrawToSeat("stock", victim, delayMs = drawIdx * 75, cardWidthDp = flightCardW)
                                            unoHands = unoHands.mapIndexed { i, x -> if (i == victim) x + c else x }
                                        }
                                    }
                                    juice.trigger(
                                        ribbon = "DRAW +2!",
                                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                                        points = 2,
                                        accent = Color(uc.color.hex),
                                        isPlayer = true,
                                        tier = JuiceTier.HEAVY,
                                        fromKey = "arena",
                                        toKey = "seat_$victim",
                                        soundEnabled = saveState.soundEnabled,
                                        showScorePill = false
                                    )
                                    step *= 2
                                }
                            }
                            unoTwists.sevenZero && uc.value == UnoValue.SEVEN -> {
                                awaitingUnoSwap = true
                                banner = "7 Twist! Choose a player to swap hands with:"
                                return
                            }
                            unoTwists.sevenZero && uc.value == UnoValue.ZERO -> {
                                val rotated = MutableList(effectivePlayers) { emptyList<UnoCard>() }
                                for (s in 0 until effectivePlayers) {
                                    val dst = ((s + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                    rotated[dst] = unoHands[s]
                                }
                                unoHands = rotated
                                CardSoundEngine.playRunClear(saveState.soundEnabled)
                                banner = "0 Twist! All hands rotated!"
                                juice.trigger(
                                    ribbon = "ROTATE!",
                                    badge = "0 TWIST",
                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                    points = 1,
                                    accent = DeckColors.GoldAccent,
                                    isPlayer = true,
                                    tier = JuiceTier.HEAVY,
                                    fromKey = "arena",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            }
                            else -> {}
                        }
                        activeSeat = ((0 + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(top = 18.dp, bottom = 2.dp),
                    modifier = Modifier.fillMaxWidth().cardFlightAnchor("player_hand")
                ) {
                    itemsIndexed(myUno, key = { _, c -> c.id }) { idx, uc ->
                        val stackMin = if (unoTwists.stacking) unoPendingStackMin else 0
                        val legal = activeSeat == 0 && !awaitingUnoColor && !awaitingUnoSwap && RummySheddingEngine.canPlayUno(uc, top, unoActiveColor, stackMin)
                        var unoDragY by remember(uc.id) { mutableFloatStateOf(0f) }
                        val tryUnoCard: () -> Unit = {
                            if (legal) {
                                playUnoCard(idx, uc)
                            } else if (activeSeat == 0 && !awaitingUnoColor && !awaitingUnoSwap) {
                                CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                banner = if (stackMin > 0) {
                                    "Stacked +$unoPendingStackAmt! Play +$stackMin+ card or tap Draw!"
                                } else {
                                    "Match ${unoActiveColor.label} or ${top.value.shortLabel}, or tap Draw!"
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .zIndex(if (unoDragY < -4f) 8f else 0f)
                                .graphicsLayer { translationY = unoDragY }
                                .slideUpCardGesture(
                                    key = uc.id,
                                    enabled = activeSeat == 0 && !awaitingUnoColor && !awaitingUnoSwap,
                                    onDragYChange = { unoDragY = it },
                                    onSlideUp = tryUnoCard
                                )
                                .clickable(enabled = activeSeat == 0 && !awaitingUnoColor, onClick = tryUnoCard)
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
                                    arrangeEpoch += 1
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
                    val latestRummyEval by rememberUpdatedState(rummyEval)
                    val latestMarriageEval by rememberUpdatedState(marriageEval)
                    val latestConfirmDiscardKey by rememberUpdatedState(confirmDiscardKey)
                    val latestFinishBounds by rememberUpdatedState(finishTargetBounds)
                    val latestDiscardBounds by rememberUpdatedState(discardTargetBounds)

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

                    val cardRootCenters = remember(gameMode, dealEpoch) { HashMap<String, Offset>() }
                    val cardRootHalfSizes = remember(gameMode, dealEpoch) { HashMap<String, Offset>() }

                    fun playOrDiscardAt(idx: Int, fromDragUp: Boolean, dragShift: Offset = Offset.Zero, dropRootPos: Offset? = null) {
                        if (summaryInfo != null || pendingSummary != null) return
                        val curHand = latestHand
                        val card = curHand.getOrNull(idx) ?: return
                        val cardKeyForOrigin = latestHandKeys.getOrNull(idx)
                        val takeoffOrigin = dropRootPos ?: cardKeyForOrigin?.let { cardRootCenters[it]?.plus(dragShift) }
                        if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        selectedArrangeKey = null
                        val droppedOnFinish = dropRootPos != null && latestFinishBounds?.inflate(56f)?.contains(dropRootPos) == true
                        when (gameMode) {
                            GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21, GameMode.THIRTY_ONE -> {
                                if (latestActiveSeat == 0 && latestPhase == "discard") {
                                    val rem = curHand.filterIndexed { ci, _ -> ci != idx }
                                    val cardStr = "${card.rank.label}${card.suit.symbol}"
                                    if (droppedOnFinish) {
                                        when (gameMode) {
                                            GameMode.INDIAN_RUMMY -> {
                                                val afterEval = RummySheddingEngine.evaluateIndianRummy(rem, cutJokerCard?.rank ?: Rank.JACK)
                                                if (afterEval.canDeclareIndian) {
                                                    val finalHands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                                    hands = finalHands
                                                    launchPlayerDiscardFlight(card, fromOffset = takeoffOrigin, targetKey = "discard", hideTop = true)
                                                    discardPile = discardPile + card
                                                    openingDiscardUntouched = false
                                                    confirmDiscardKey = null
                                                    awaitingPlayerDeclare = false
                                                    juice.trigger(
                                                        ribbon = "VALID SHOW!",
                                                        badge = "0 DW",
                                                        actor = "YOU",
                                                        points = 1,
                                                        accent = Color(0xFF34D399),
                                                        isPlayer = true,
                                                        tier = JuiceTier.SLAM,
                                                        fromKey = "arena",
                                                        toKey = "seat_0",
                                                        soundEnabled = saveState.soundEnabled,
                                                        pillTextOverride = "SHOW!"
                                                    )
                                                    finishMatch(
                                                        true,
                                                        "Valid Indian Rummy Show! Dropped $cardStr · Pure Seq ${afterEval.pureSeqCount}, Impure ${afterEval.impureSeqCount}, 0 Deadwood!",
                                                        rummyShowdownRows(finalHands, 0),
                                                        playOutcomeSound = false
                                                    )
                                                } else {
                                                    val rec = latestRummyEval?.recommendedDeclareDrop
                                                    val hint = if (latestRummyEval?.canDeclareIndian == true && rec != null) {
                                                        "drop ${rec.rank.label}${rec.suit.symbol} to Declare!"
                                                    } else {
                                                        buildList {
                                                            if (afterEval.pureSeqCount < 1) add("1 Pure Seq")
                                                            if (afterEval.pureSeqCount + afterEval.impureSeqCount < 2) add("2+ Seqs")
                                                            if (afterEval.deadwood > 0) add("${afterEval.deadwood} Deadwood left")
                                                        }.joinToString(" · ").let { "need $it" }
                                                    }
                                                    banner = "Can't Declare dropping $cardStr — $hint"
                                                    playerSpeech = if (latestRummyEval?.canDeclareIndian == true && rec != null) "Drop ${rec.rank.label}${rec.suit.symbol}!" else "Not ready yet!"
                                                }
                                                return
                                            }
                                            GameMode.MARRIAGE_21 -> {
                                                val tiplu = cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK)
                                                val afterM = RummySheddingEngine.evaluateMarriage21(rem, tiplu)
                                                if (afterM.validAllMelds) {
                                                    val finalHands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                                    hands = finalHands
                                                    launchPlayerDiscardFlight(card, fromOffset = takeoffOrigin, targetKey = "discard", hideTop = true)
                                                    discardPile = discardPile + card
                                                    openingDiscardUntouched = false
                                                    confirmDiscardKey = null
                                                    awaitingPlayerDeclare = false
                                                    juice.trigger(
                                                        ribbon = "MARRIAGE!",
                                                        badge = "${afterM.maalPoints}M",
                                                        actor = "YOU",
                                                        points = afterM.maalPoints.coerceAtLeast(1),
                                                        accent = DeckColors.GoldAccent,
                                                        isPlayer = true,
                                                        tier = JuiceTier.SLAM,
                                                        fromKey = "arena",
                                                        toKey = "seat_0",
                                                        soundEnabled = saveState.soundEnabled,
                                                        pillTextOverride = "${afterM.maalPoints} MAAL"
                                                    )
                                                    finishMatch(
                                                        true,
                                                        "Declared 21-Card Marriage! Dropped $cardStr · Maal Bonus: ${afterM.maalPoints}",
                                                        marriageShowdownRows(finalHands, 0),
                                                        playOutcomeSound = false
                                                    )
                                                } else {
                                                    CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                                    val rec = latestMarriageEval?.recommendedDeclareDrop
                                                    banner = if (latestMarriageEval?.validAllMelds == true && rec != null) {
                                                        "Can't Declare dropping $cardStr — drop ${rec.rank.label}${rec.suit.symbol}!"
                                                    } else {
                                                        "Can't Declare dropping $cardStr — Pure/Tunnella ${afterM.pureSeqAndTunnellaCount}/3 · DW ${afterM.deadwood}"
                                                    }
                                                }
                                                return
                                            }
                                            GameMode.GIN_RUMMY -> {
                                                val afterDw = RummySheddingEngine.evaluateGinRummy(rem).first
                                                if (afterDw <= 10) {
                                                    val finalHands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                                    hands = finalHands
                                                    launchPlayerDiscardFlight(card, fromOffset = takeoffOrigin, targetKey = "discard", hideTop = true)
                                                    discardPile = discardPile + card
                                                    openingDiscardUntouched = false
                                                    confirmDiscardKey = null
                                                    awaitingPlayerDeclare = false
                                                    val oppCards = latestHands.getOrElse(1) { emptyList() }
                                                    val oppDw = RummySheddingEngine.evaluateGinRummy(oppCards).first
                                                    val undercut = afterDw > 0 && oppDw <= afterDw
                                                    val won = afterDw == 0 || afterDw < oppDw
                                                    val ptsGain = when {
                                                        afterDw == 0 -> 25 + oppDw
                                                        undercut -> 25 + (afterDw - oppDw)
                                                        else -> (oppDw - afterDw).coerceAtLeast(1)
                                                    }
                                                    juice.trigger(
                                                        ribbon = when {
                                                            afterDw == 0 -> "GIN!"
                                                            undercut -> "UNDERCUT!"
                                                            else -> "KNOCK WIN!"
                                                        },
                                                        badge = if (afterDw == 0) "0 DW" else if (undercut) "+$ptsGain" else null,
                                                        actor = if (won) "YOU" else seatLabel(1).substringBefore(" ").uppercase(),
                                                        points = ptsGain,
                                                        accent = if (undercut) Color(0xFFEF4444) else if (afterDw == 0) DeckColors.GoldAccent else Color(0xFF34D399),
                                                        isPlayer = won,
                                                        tier = if (afterDw == 0 || undercut) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                        fromKey = "arena",
                                                        toKey = if (won) "seat_0" else "seat_1",
                                                        soundEnabled = saveState.soundEnabled,
                                                        pillTextOverride = "+$ptsGain PT"
                                                    )
                                                    val msg = when {
                                                        afterDw == 0 -> "GIN! (+${25 + oppDw}) Dropped $cardStr · 0 vs rival $oppDw!"
                                                        undercut -> "UNDERCUT! Rival's $oppDw dw beat your knock ($afterDw dw) (+${25 + (afterDw - oppDw)})!"
                                                        else -> "Knock won! Your $afterDw dw vs rival $oppDw dw (+${oppDw - afterDw})!"
                                                    }
                                                    finishMatch(
                                                        won,
                                                        msg,
                                                        ginShowdownRows(rem, oppCards, afterDw, oppDw, won, if (afterDw == 0) "Called Gin" else "Knocked", if (undercut) "UNDERCUT!" else null),
                                                        playOutcomeSound = false
                                                    )
                                                } else {
                                                    banner = "Can't finish dropping $cardStr — $afterDw deadwood (need ≤ 10)"
                                                }
                                                return
                                            }
                                            else -> {}
                                        }
                                    }

                                    // Guard against accidentally tossing a Wild Joker or wasting a ready valid Show
                                    if (gameMode == GameMode.INDIAN_RUMMY) {
                                        val checkEval = RummySheddingEngine.evaluateIndianRummy(rem, cutJokerCard?.rank ?: Rank.JACK)
                                        val isWild = cutJokerCard != null && card.rank == cutJokerCard.rank
                                        val readyToDeclare = latestRummyEval?.canDeclareIndian == true && curHand.size == 14
                                        if (!checkEval.canDeclareIndian && (isWild || readyToDeclare) && cardKeyForOrigin != null && cardKeyForOrigin != latestConfirmDiscardKey) {
                                            confirmDiscardKey = cardKeyForOrigin
                                            val rec = latestRummyEval?.recommendedDeclareDrop
                                            banner = if (readyToDeclare && rec != null) {
                                                "Valid Show ready! Drop ${rec.rank.label}${rec.suit.symbol} to Declare, or drag/tap $cardStr again to discard."
                                            } else {
                                                "$cardStr is a Wild Joker! Drag/tap $cardStr again to discard anyway."
                                            }
                                            playerSpeech = if (readyToDeclare && rec != null) "Drop ${rec.rank.label}${rec.suit.symbol}!" else "Wild Joker!"
                                            return
                                        }
                                    } else if (gameMode == GameMode.MARRIAGE_21) {
                                        val tiplu = cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK)
                                        val checkM = RummySheddingEngine.evaluateMarriage21(rem, tiplu)
                                        val isWild = cutJokerCard != null && card.rank == cutJokerCard.rank
                                        val readyToDeclare = latestMarriageEval?.validAllMelds == true && curHand.size == 22
                                        if (!checkM.validAllMelds && (isWild || readyToDeclare) && cardKeyForOrigin != null && cardKeyForOrigin != latestConfirmDiscardKey) {
                                            confirmDiscardKey = cardKeyForOrigin
                                            val rec = latestMarriageEval?.recommendedDeclareDrop
                                            banner = if (readyToDeclare && rec != null) {
                                                "Marriage ready! Drop ${rec.rank.label}${rec.suit.symbol} to Declare, or drag/tap $cardStr again."
                                            } else {
                                                "$cardStr is a Wild card! Drag/tap $cardStr again to discard anyway."
                                            }
                                            return
                                        }
                                    }

                                    confirmDiscardKey = null
                                    openingDiscardUntouched = false
                                    hands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                    launchPlayerDiscardFlight(card, fromOffset = takeoffOrigin, targetKey = "discard", hideTop = true)
                                    discardPile = discardPile + card
                                    CardSoundEngine.playCardSnap(saveState.soundEnabled)

                                    if (gameMode == GameMode.INDIAN_RUMMY) {
                                        val afterEval = RummySheddingEngine.evaluateIndianRummy(rem, cutJokerCard?.rank ?: Rank.JACK)
                                        if (afterEval.canDeclareIndian) {
                                            awaitingPlayerDeclare = true
                                            drawDiscardPhase = "declare"
                                            playerMood = ToonMood.HAPPY
                                            playerSpeech = playerAvatar.happyLine
                                            banner = "Discarded ${card.rank.label}${card.suit.symbol} — 13-card valid hand! Tap Declare & Show!"
                                            juice.trigger(
                                                ribbon = "READY TO SHOW!",
                                                actor = "YOU",
                                                points = 1,
                                                accent = Color(0xFF34D399),
                                                isPlayer = true,
                                                tier = JuiceTier.LIGHT,
                                                fromKey = "arena",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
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
                                            juice.trigger(
                                                ribbon = "MARRIAGE READY!",
                                                actor = "YOU",
                                                points = 1,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.LIGHT,
                                                fromKey = "arena",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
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
                                            juice.trigger(
                                                ribbon = "GIN READY!",
                                                actor = "YOU",
                                                points = 1,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.MEDIUM,
                                                fromKey = "arena",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                            return
                                        }
                                    }

                                    drawDiscardPhase = "draw"
                                    playerSpeech = "Dropped ${card.rank.label}${card.suit.symbol}"
                                    banner = "Discarded ${card.rank.label}${card.suit.symbol}"
                                    if (gameMode == GameMode.THIRTY_ONE) {
                                        val curHands = hands.mapIndexed { i, x -> if (i == 0) rem else x }
                                        if (RummySheddingEngine.thirtyOneBestTotal(rem) >= 31.0) {
                                            thirtyOneShowdown(curHands, "Instant 31 Blitz!")
                                            return
                                        }
                                        if (thirtyOneKnockedBy != null) {
                                            thirtyOneFinalLeft -= 1
                                            if (thirtyOneFinalLeft <= 0) {
                                                thirtyOneShowdown(curHands)
                                                return
                                            }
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
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            banner = if (latestActiveSeat == 0) "Selected ${card.rank.label}${card.suit.symbol} (tap another card to swap, or Draw)" else "Selected ${card.rank.label}${card.suit.symbol} to swap"
                                        } else if (prevKey == tappedKey) {
                                            selectedArrangeKey = null
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                        } else {
                                            val prevIdx = latestHandKeys.indexOf(prevKey)
                                            if (prevIdx >= 0) {
                                                swapPlayerCards(prevIdx, idx)
                                                CardSoundEngine.playCardFlip(saveState.soundEnabled)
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
                                    launchPlayerDiscardFlight(card, fromOffset = takeoffOrigin, targetKey = "center", hideTop = false)
                                    val b = satteBoard.toMutableMap()
                                    val cur = b[card.suit]
                                    b[card.suit] = if (cur == null) 7 to 7 else minOf(cur.first, card.rank.power) to maxOf(cur.second, card.rank.power)
                                    satteBoard = b
                                    val rem = curHand.filterIndexed { ci, _ -> ci != idx }
                                    hands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                    playerSpeech = "Played ${card.rank.label}${card.suit.symbol}"
                                    if (rem.isEmpty()) {
                                        juice.trigger(
                                            ribbon = "SATTE WIN!",
                                            badge = "CLEARED ALL",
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
                                        finishMatch(true, "You cleared all cards in Satte Pe Satta!", playOutcomeSound = false)
                                    } else activeSeat = 1 % effectivePlayers
                                } else if (latestActiveSeat == 0) {
                                    CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                    banner = "${card.rank.label}${card.suit.symbol} can't extend chains yet!"
                                }
                            }
                            GameMode.PRESIDENT -> if (latestActiveSeat == 0) {
                                if (!fromDragUp) {
                                    selectedIndices = if (idx in selectedIndices) selectedIndices - idx else selectedIndices + idx
                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                } else {
                                    val candidateIndices = if (idx in selectedIndices) selectedIndices else setOf(idx)
                                    val chosen = candidateIndices.sorted().mapNotNull { curHand.getOrNull(it) }
                                    val validSet = chosen.isNotEmpty() && chosen.all { it.rank == chosen[0].rank } &&
                                        (presidentPile.isEmpty() || (chosen.size == presidentGroupSize &&
                                            RummySheddingEngine.presidentPower(chosen[0].rank) > RummySheddingEngine.presidentPower(presidentPile[0].rank)))
                                    if (validSet) {
                                        val rem = curHand.filterIndexed { i, _ -> i !in candidateIndices }
                                        hands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                        chosen.forEachIndexed { ci, c ->
                                            cardFlights.launch(
                                                fromKey = "player_hand",
                                                toKey = "center",
                                                card = c,
                                                startFaceUp = true,
                                                endFaceUp = true,
                                                delayMs = ci * 45,
                                                cardWidthDp = flightCardW
                                            )
                                        }
                                        selectedIndices = emptySet()
                                        presidentLastActor = 0
                                        presidentPassed = emptySet()
                                        if (chosen[0].rank == Rank.TWO) {
                                            presidentPile = emptyList(); presidentGroupSize = 0
                                            CardSoundEngine.playRunClear(saveState.soundEnabled)
                                            banner = "You burned the pile with 2!"
                                            juice.trigger(
                                                ribbon = if (rem.isEmpty()) "PRESIDENT!" else "BURN 2!",
                                                badge = if (rem.isEmpty()) "BURN WIN" else null,
                                                actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                points = chosen.size,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = if (rem.isEmpty()) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                fromKey = "arena",
                                                toKey = "seat_0",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                            if (rem.isEmpty()) finishMatch(true, "You emptied your hand to become President!", playOutcomeSound = false)
                                        } else {
                                            presidentPile = chosen; presidentGroupSize = chosen.size
                                            CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                            banner = "You played ${chosen.size}× ${chosen[0].rank.label}"
                                            if (rem.isEmpty()) {
                                                juice.trigger(
                                                    ribbon = "PRESIDENT!",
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
                                                finishMatch(true, "You emptied your hand to become President!", playOutcomeSound = false)
                                            } else activeSeat = 1 % effectivePlayers
                                        }
                                    } else {
                                        selectedIndices = if (idx in selectedIndices) selectedIndices - idx else selectedIndices + idx
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                        banner = if (presidentPile.isEmpty()) {
                                            "Select matching rank cards (1, 2, or 3) to lead!"
                                        } else {
                                            "Need ${presidentGroupSize}× higher than ${presidentPile[0].rank.label} (or Pass)!"
                                        }
                                    }
                                }
                            }
                            GameMode.CRAZY_8S -> {
                                val top = latestCrazyTop
                                val canPlay = latestActiveSeat == 0 && !latestAwaitingSuitPick && top != null &&
                                    (card.suit == latestCrazySuit || card.rank == top.rank || card.rank == Rank.EIGHT)
                                if (canPlay) {
                                    val rem = curHand.filterIndexed { ci, _ -> ci != idx }
                                    hands = latestHands.mapIndexed { i, h -> if (i == 0) rem else h }
                                    launchPlayerDiscardFlight(card, fromOffset = takeoffOrigin, targetKey = "discard", hideTop = true)
                                    discardPile = discardPile + card
                                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                    playerSpeech = "Played ${card.rank.label}${card.suit.symbol}"
                                    if (rem.isEmpty()) {
                                        juice.trigger(
                                            ribbon = "CRAZY 8s WIN!",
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
                                        finishMatch(true, "You cleared your Crazy 8s hand!", playOutcomeSound = false)
                                        return
                                    }
                                    if (card.rank == Rank.EIGHT) {
                                        awaitingSuitPick = true
                                    } else {
                                        crazySuit = card.suit
                                        var step = crazyDir
                                        if (card.rank == Rank.QUEEN && effectivePlayers > 2) crazyDir *= -1
                                        else if (card.rank == Rank.JACK) step *= 2
                                        val nextSeat = ((0 + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        if (card.rank == Rank.TWO) {
                                            repeat(2) { drawIdx ->
                                                replenishStockIfEmpty()
                                                if (stock.isNotEmpty()) {
                                                    val c = stock.first(); stock = stock.drop(1)
                                                    cardFlights.launchDrawToSeat("stock", nextSeat, delayMs = drawIdx * 80, cardWidthDp = flightCardW)
                                                    CardSoundEngine.playCardDeal(saveState.soundEnabled, drawIdx)
                                                    hands = hands.mapIndexed { i, x -> if (i == nextSeat) x + c else x }
                                                }
                                            }
                                            juice.trigger(
                                                ribbon = "+2 DRAW!",
                                                actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                points = 2,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.MEDIUM,
                                                fromKey = "arena",
                                                toKey = "seat_$nextSeat",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                        }
                                        activeSeat = nextSeat
                                    }
                                } else if (latestActiveSeat == 0 && !latestAwaitingSuitPick) {
                                    CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                    banner = "Match ${latestCrazySuit.symbol} or ${top?.rank?.label ?: ""}, or draw!"
                                }
                            }
                            else -> {}
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val handGap = adaptiveHandCardSpacing(maxWidth, cardW, playerHand.size, preferredGap = 4.dp, minGap = (-8).dp)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(handGap),
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier
                                .fillMaxWidth()
                                .cardFlightAnchor("player_hand")
                                .horizontalScroll(handScrollState)
                                .padding(top = 14.dp, bottom = 4.dp)
                        ) {
                        playerHand.forEachIndexed { idx, card ->
                            val cardKey = handKeys.getOrElse(idx) { idx.toString() }
                            key(cardKey) {
                                val isSel = idx in selectedIndices || selectedArrangeKey == cardKey
                                val isDragged = draggingKey == cardKey
                                val isNewDraw = newlyDrawnKey == cardKey
                                val isWildCard = (gameMode == GameMode.INDIAN_RUMMY || gameMode == GameMode.MARRIAGE_21) &&
                                    cutJokerCard != null && card.rank == cutJokerCard.rank
                                val isRecommendedDrop = idx == recommendedDropIdx && activeSeat == 0 && drawDiscardPhase == "discard"
                                val isConfirmDiscard = confirmDiscardKey == cardKey
                                val isFloatingDrag = isDragged && dragMode == "vertical"
                                val selLift by animateFloatAsState(
                                    targetValue = when {
                                        isSel -> -18f
                                        isConfirmDiscard -> -10f
                                        isRecommendedDrop -> -7f
                                        else -> 0f
                                    },
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                                    label = "rummy_sel_lift"
                                )
                                val rippleY = remember(cardKey) { Animatable(0f) }
                                LaunchedEffect(arrangeEpoch) {
                                    if (arrangeEpoch > 0) {
                                        delay((idx.coerceAtMost(24) * 14).toLong())
                                        rippleY.animateTo(-14f, tween(85, easing = FastOutSlowInEasing))
                                        rippleY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
                                    }
                                }
                                val drawAlpha = remember(cardKey) { Animatable(if (isNewDraw) 0f else 1f) }
                                val drawDropY = remember(cardKey) { Animatable(if (isNewDraw) -12f else 0f) }
                                val drawScale = remember(cardKey) { Animatable(if (isNewDraw) 0.86f else 1f) }
                                LaunchedEffect(isNewDraw) {
                                    if (isNewDraw) {
                                        drawAlpha.snapTo(0f)
                                        drawDropY.snapTo(-12f)
                                        drawScale.snapTo(0.86f)
                                        delay(160L)
                                        launch { drawAlpha.animateTo(1f, tween(120)) }
                                        launch { drawDropY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)) }
                                        drawScale.animateTo(1.06f, tween(85))
                                        drawScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                                    } else {
                                        drawAlpha.snapTo(1f)
                                        drawDropY.snapTo(0f)
                                        drawScale.snapTo(1f)
                                    }
                                }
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
                                        .zIndex(if (isDragged) 20f else if (isSel || isNewDraw || isRecommendedDrop || isConfirmDiscard) 6f else idx.toFloat() * 0.01f)
                                        .onGloballyPositioned { coords ->
                                            if (coords.isAttached) {
                                                val b = coords.boundsInRoot()
                                                if (b.width > 1f && b.height > 1f) {
                                                    cardRootCenters[cardKey] = b.center
                                                    cardRootHalfSizes[cardKey] = Offset(b.width * 0.5f, b.height * 0.5f)
                                                }
                                            }
                                        }
                                        .graphicsLayer {
                                            translationX = if (isDragged && !isFloatingDrag) dragOffsetX else 0f
                                            translationY = if (isDragged && !isFloatingDrag) dragOffsetY else selLift + rippleY.value + drawDropY.value
                                            rotationZ = if (isDragged && !isFloatingDrag) (dragOffsetX * 0.055f).coerceIn(-12f, 12f) else 0f
                                            val sc = (if (isDragged) 1.08f else 1f) * drawScale.value
                                            scaleX = sc
                                            scaleY = sc
                                            alpha = if (isFloatingDrag) 0f else drawAlpha.value
                                        }
                                        .pointerInput(cardKey) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val downTime = System.currentTimeMillis()
                                                var totalDx = 0f
                                                var totalDy = 0f
                                                var decidedMode = ""
                                                val touchSlop = viewConfig.touchSlop * 0.7f
                                                fun startVerticalLift(initDx: Float, initDy: Float) {
                                                    val curIdx = latestHandKeys.indexOf(cardKey)
                                                    dragStartRootCenter = cardRootCenters[cardKey] ?: Offset.Zero
                                                    draggedCardHalfSize = cardRootHalfSizes[cardKey] ?: Offset.Zero
                                                    draggedCardSnapshot = latestHand.getOrNull(curIdx)
                                                    dragOffsetX = initDx
                                                    dragOffsetY = initDy
                                                    draggingKey = cardKey
                                                    dragMode = "vertical"
                                                    decidedMode = "vertical"
                                                }
                                                try {
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                        if (!change.pressed) {
                                                            val releaseShift = Offset(dragOffsetX, dragOffsetY)
                                                            when (decidedMode) {
                                                                "vertical" -> {
                                                                    val dropPos = if (dragStartRootCenter != Offset.Zero) {
                                                                        dragStartRootCenter + releaseShift
                                                                    } else null
                                                                    val overTarget = dropPos != null && (
                                                                        latestFinishBounds?.inflate(56f)?.contains(dropPos) == true ||
                                                                            latestDiscardBounds?.inflate(48f)?.contains(dropPos) == true
                                                                        )
                                                                    if (dragOffsetY < -40f || overTarget) {
                                                                        val curIdx = latestHandKeys.indexOf(cardKey)
                                                                        if (curIdx >= 0) playOrDiscardAt(curIdx, fromDragUp = true, dragShift = releaseShift, dropRootPos = dropPos)
                                                                    }
                                                                }
                                                                "reorder" -> {
                                                                    val dropPos = cardRootCenters[cardKey]?.plus(releaseShift)
                                                                    if (dragOffsetY < -60f) {
                                                                        val curIdx = latestHandKeys.indexOf(cardKey)
                                                                        if (curIdx >= 0) playOrDiscardAt(curIdx, fromDragUp = true, dragShift = releaseShift, dropRootPos = dropPos)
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
                                                            val canLiftNow = latestActiveSeat == 0 && (
                                                                latestPhase == "discard" ||
                                                                    gameMode == GameMode.SATTE_PE_SATTA ||
                                                                    gameMode == GameMode.CRAZY_8S
                                                                )
                                                            val verticalSlope = if (canLiftNow) 0.72f else 1.0f
                                                            if (totalDy < -touchSlop && abs(totalDy) >= abs(totalDx) * verticalSlope) {
                                                                startVerticalLift(totalDx, totalDy)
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
                                                            dragOffsetX += delta.x
                                                            dragOffsetY = (dragOffsetY + delta.y).coerceAtMost(32f)
                                                        } else if (decidedMode == "reorder") {
                                                            change.consume()
                                                            dragOffsetX += delta.x
                                                            dragOffsetY = (dragOffsetY + delta.y).coerceAtMost(24f)
                                                            if (dragOffsetY < -68f) {
                                                                startVerticalLift(dragOffsetX, dragOffsetY)
                                                            } else {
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
                                                    }
                                                } finally {
                                                    if (draggingKey == cardKey) {
                                                        draggingKey = null
                                                        dragMode = ""
                                                        dragOffsetX = 0f
                                                        dragOffsetY = 0f
                                                        draggedCardSnapshot = null
                                                        dragStartRootCenter = Offset.Zero
                                                    }
                                                }
                                            }
                                        }
                                        .then(
                                            when {
                                                isConfirmDiscard -> Modifier.border(2.dp, Color(0xFFF59E0B), RoundedCornerShape(8.dp))
                                                isRecommendedDrop -> Modifier.border(2.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                                                isNewDraw -> Modifier.border(1.8.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                                                isWildCard -> Modifier.border(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                                                else -> Modifier
                                            }
                                        )
                                ) {
                                    OriginalPlayingCardView(card = card, isPlayable = playable || isSel || isDragged || isNewDraw, cardWidth = cardW)
                                    if (isWildCard) {
                                        Surface(
                                            shape = RoundedCornerShape(3.dp),
                                            color = Color(0xFFF59E0B),
                                            border = BorderStroke(0.7.dp, Color(0xFF451A03)),
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(start = 2.dp, bottom = 2.dp)
                                        ) {
                                            Text(
                                                text = if (gameMode == GameMode.MARRIAGE_21 && card.suit == cutJokerCard?.suit) "TIP" else "JKR",
                                                color = Color(0xFF1C1917),
                                                fontSize = 6.5.sp,
                                                fontWeight = FontWeight.Black,
                                                lineHeight = 7.sp,
                                                modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                                            )
                                        }
                                    }
                                    if (isConfirmDiscard || isRecommendedDrop) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (isConfirmDiscard) Color(0xFFF59E0B) else DeckColors.EmeraldHighlight,
                                            border = BorderStroke(0.8.dp, Color.Black.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .offset(x = 1.dp, y = (-11).dp)
                                        ) {
                                            Text(
                                                text = if (isConfirmDiscard) "AGAIN?" else "DROP",
                                                color = if (isConfirmDiscard) Color(0xFF1C1917) else Color.White,
                                                fontSize = 6.5.sp,
                                                fontWeight = FontWeight.Black,
                                                lineHeight = 7.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.8.dp)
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
    ) {
        // Framed Center Felt Workspace
        val centerCardW = if (isLandscape) 38.dp else 56.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .tableJuiceAnchor(juice, "arena")
                .tableJuiceShake(juice),
            contentAlignment = Alignment.Center
        ) {
                when (gameMode) {
                    GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21, GameMode.THIRTY_ONE -> {
                        val activeDragRootPos: Offset? = if (dragMode == "vertical" && draggingKey != null && dragStartRootCenter != Offset.Zero) {
                            dragStartRootCenter + Offset(dragOffsetX, dragOffsetY)
                        } else null
                        val isDraggingDiscardCard = activeSeat == 0 && drawDiscardPhase == "discard" && draggingKey != null && dragOffsetY < -30f
                        val isHoveringFinish = activeDragRootPos != null && activeSeat == 0 && drawDiscardPhase == "discard" &&
                            finishTargetBounds?.inflate(56f)?.contains(activeDragRootPos) == true

                        fun postDrawBanner(verb: String, drawn: PlayingCard, nextHand: List<PlayingCard>): String {
                            val cardStr = "${drawn.rank.label}${drawn.suit.symbol}"
                            if (gameMode == GameMode.INDIAN_RUMMY && nextHand.size == 14) {
                                val ev = RummySheddingEngine.evaluateIndianRummy(nextHand, cutJokerCard?.rank ?: Rank.JACK)
                                val rec = ev.recommendedDeclareDrop
                                if (ev.canDeclareIndian && rec != null) {
                                    return "Valid Show ready! Tap Declare or drag ${rec.rank.label}${rec.suit.symbol} onto Declare!"
                                }
                            } else if (gameMode == GameMode.MARRIAGE_21 && nextHand.size == 22) {
                                val m = RummySheddingEngine.evaluateMarriage21(nextHand, cutJokerCard ?: PlayingCard(Suit.SPADES, Rank.JACK))
                                val rec = m.recommendedDeclareDrop
                                if (m.validAllMelds && rec != null) {
                                    return "Marriage ready! Tap Declare or drag ${rec.rank.label}${rec.suit.symbol} onto Declare!"
                                }
                            }
                            return "$verb $cardStr — drag ↑ or tap a card to Discard!"
                        }

                        val pilesContent: @Composable () -> Unit = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Stock
                                val canDrawNow = activeSeat == 0 && drawDiscardPhase == "draw" && summaryInfo == null && pendingSummary == null
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.clickable(enabled = canDrawNow) {
                                        replenishStockIfEmpty()
                                        if (stock.isNotEmpty()) {
                                            val c = stock.first(); stock = stock.drop(1)
                                            val nextHand = hands.getOrElse(0) { emptyList() } + c
                                            newlyDrawnKey = stableCardKeys(nextHand).lastOrNull()
                                            hands = hands.mapIndexed { i, h -> if (i == 0) nextHand else h }
                                            cardFlights.launchDrawToSeat(
                                                fromKey = "stock",
                                                toSeat = 0,
                                                card = c,
                                                startFaceUp = false,
                                                cardWidthDp = flightCardW
                                            )
                                            confirmDiscardKey = null
                                            drawDiscardPhase = "discard"
                                            CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
                                            playerSpeech = "Drew ${c.rank.label}${c.suit.symbol}"
                                            banner = postDrawBanner("Drew", c, nextHand)
                                        }
                                    }
                                ) {
                                    AnimatedStockPile(
                                        count = stock.size,
                                        cardBack = saveState.cardBack,
                                        cardWidth = centerCardW,
                                        highlight = canDrawNow
                                    )
                                    AnimatedPileCountText(
                                        text = if (canDrawNow) "DRAW (${stock.size})" else "Stock (${stock.size})",
                                        color = if (canDrawNow) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.72f)
                                    )
                                }

                                // Open Discard
                                val isDraggingUpToDiscard = isDraggingDiscardCard && !isHoveringFinish
                                val topIsLockedWild = (gameMode == GameMode.INDIAN_RUMMY || gameMode == GameMode.MARRIAGE_21) &&
                                    cutJokerCard != null && discardPile.lastOrNull()?.rank == cutJokerCard.rank && !openingDiscardUntouched
                                val canPickDiscard = canDrawNow && discardPile.isNotEmpty() && !topIsLockedWild
                                val needDiscardNow = activeSeat == 0 && drawDiscardPhase == "discard" && summaryInfo == null && pendingSummary == null
                                val visDiscardSize = if (hideDiscardTop && discardPile.isNotEmpty()) discardPile.size - 1 else discardPile.size
                                val topD = discardPile.getOrNull(visDiscardSize - 1)
                                val underD = discardPile.getOrNull(visDiscardSize - 2)
                                val discardHighlight = when {
                                    isDraggingUpToDiscard -> DeckColors.GoldAccent
                                    canPickDiscard -> DeckColors.EmeraldHighlight
                                    needDiscardNow -> DeckColors.GoldAccent.copy(alpha = 0.85f)
                                    else -> null
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier
                                        .onGloballyPositioned { coords ->
                                            if (coords.isAttached) discardTargetBounds = coords.boundsInRoot()
                                        }
                                        .clickable(enabled = (canDrawNow && discardPile.isNotEmpty()) || needDiscardNow) {
                                            if (needDiscardNow) {
                                                CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                                banner = "Tap or drag a card up from your hand to discard!"
                                                return@clickable
                                            }
                                            if (topIsLockedWild) {
                                                CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                                banner = "Cannot pick a discarded Wild Joker — draw from Stock!"
                                                playerSpeech = "Wild is locked!"
                                                return@clickable
                                            }
                                            val c = discardPile.last(); discardPile = discardPile.dropLast(1)
                                            hideDiscardTop = false
                                            openingDiscardUntouched = false
                                            confirmDiscardKey = null
                                            val nextHand = hands.getOrElse(0) { emptyList() } + c
                                            newlyDrawnKey = stableCardKeys(nextHand).lastOrNull()
                                            hands = hands.mapIndexed { i, h -> if (i == 0) nextHand else h }
                                            cardFlights.launchDrawToSeat(
                                                fromKey = "discard",
                                                toSeat = 0,
                                                card = c,
                                                startFaceUp = true,
                                                cardWidthDp = flightCardW
                                            )
                                            drawDiscardPhase = "discard"
                                            CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                            playerSpeech = "Took ${c.rank.label}${c.suit.symbol}"
                                            banner = postDrawBanner("Picked", c, nextHand)
                                        }
                                ) {
                                    AnimatedDiscardPile(
                                        topCard = topD,
                                        underCard = underD,
                                        pileSize = visDiscardSize,
                                        cardBack = saveState.cardBack,
                                        cardWidth = centerCardW,
                                        highlightColor = discardHighlight,
                                        isDropTarget = isDraggingUpToDiscard
                                    )
                                    AnimatedPileCountText(
                                        text = when {
                                            isDraggingUpToDiscard -> "↑ Drop Here"
                                            canDrawNow && topIsLockedWild -> "WILD LOCKED"
                                            canPickDiscard -> "TAKE"
                                            needDiscardNow -> "DISCARD ↑"
                                            else -> "Discard"
                                        },
                                        color = when {
                                            isDraggingUpToDiscard || needDiscardNow -> DeckColors.GoldAccent
                                            canDrawNow && topIsLockedWild -> Color(0xFFF59E0B).copy(alpha = 0.85f)
                                            canPickDiscard -> DeckColors.EmeraldHighlight
                                            else -> Color.White.copy(alpha = 0.72f)
                                        }
                                    )
                                }

                                if (cutJokerCard != null) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                                        arrangeEpoch += 1
                                        val drop = rummyEval?.recommendedDeclareDrop
                                        banner = if (rummyEval?.canDeclareIndian == true && drop != null && playerHand.size == 14) {
                                            "Auto-grouped! Valid Show ready (drops ${drop.rank.label}${drop.suit.symbol}) — tap Declare!"
                                        } else {
                                            "Auto-grouped Pure & Impure Melds!"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E291D).copy(alpha = 0.94f)),
                                    border = BorderStroke(1.1.dp, DeckColors.GoldAccent),
                                    contentPadding = actPad,
                                    modifier = Modifier.height(actBtnHeight)
                                ) { Text("Auto-Group Melds", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }

                                val canDeclareNow = rummyEval?.canDeclareIndian == true && (activeSeat == 0 || awaitingPlayerDeclare)
                                Button(
                                    onClick = {
                                        val ev = rummyEval
                                        if (ev != null && ev.canDeclareIndian && (activeSeat == 0 || awaitingPlayerDeclare)) {
                                            var finalHands = hands
                                            if (playerHand.size == 14) {
                                                val dropCard = ev.recommendedDeclareDrop ?: playerHand.last()
                                                val dropIdx = playerHand.indexOfFirst { it.id == dropCard.id }.let { if (it >= 0) it else playerHand.lastIndex }
                                                val final13 = playerHand.filterIndexed { i, _ -> i != dropIdx }
                                                finalHands = hands.mapIndexed { i, h -> if (i == 0) final13 else h }
                                                hands = finalHands
                                                discardPile = discardPile + dropCard
                                                openingDiscardUntouched = false
                                            }
                                            awaitingPlayerDeclare = false
                                            juice.trigger(
                                                ribbon = "VALID SHOW!",
                                                badge = "0 DW",
                                                actor = "YOU",
                                                points = 1,
                                                accent = Color(0xFF34D399),
                                                isPlayer = true,
                                                tier = JuiceTier.SLAM,
                                                fromKey = "arena",
                                                toKey = "seat_0",
                                                soundEnabled = saveState.soundEnabled,
                                                pillTextOverride = "SHOW!"
                                            )
                                            finishMatch(
                                                true,
                                                "Valid Indian Rummy Show! Pure Seq ${ev.pureSeqCount}, Impure ${ev.impureSeqCount}, 0 Deadwood!",
                                                rummyShowdownRows(finalHands, 0),
                                                playOutcomeSound = false
                                            )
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
                                        containerColor = when {
                                            isHoveringFinish -> Color(0xFF059669)
                                            canDeclareNow -> DeckColors.EmeraldHighlight
                                            else -> Color(0xFF0A1F16).copy(alpha = 0.84f)
                                        }
                                    ),
                                    border = when {
                                        isHoveringFinish -> BorderStroke(2.dp, DeckColors.GoldAccent)
                                        canDeclareNow && isDraggingDiscardCard -> BorderStroke(1.8.dp, DeckColors.GoldAccent)
                                        canDeclareNow -> BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                                        isDraggingDiscardCard -> BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.7f))
                                        else -> BorderStroke(0.9.dp, Color.White.copy(alpha = 0.2f))
                                    },
                                    contentPadding = actPad,
                                    modifier = Modifier
                                        .height(actBtnHeight)
                                        .onGloballyPositioned { coords ->
                                            if (coords.isAttached) finishTargetBounds = coords.boundsInRoot()
                                        }
                                        .graphicsLayer {
                                            val s = if (isHoveringFinish) 1.06f else 1f
                                            scaleX = s
                                            scaleY = s
                                        }
                                ) {
                                    Text(
                                        text = when {
                                            isHoveringFinish -> "Drop to Declare!"
                                            canDeclareNow && playerHand.size == 14 && recommendedDropCard != null ->
                                                "Declare (Drop ${recommendedDropCard.rank.label}${recommendedDropCard.suit.symbol})"
                                            canDeclareNow -> "Declare & Show!"
                                            isDraggingDiscardCard -> "Drop to Declare"
                                            else -> "Declare & Show"
                                        },
                                        color = if (canDeclareNow || isHoveringFinish) Color.White else Color.White.copy(alpha = 0.78f),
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
                                            var finalMy = playerHand
                                            if (playerHand.size == 11) {
                                                var dropIdx = 0
                                                var bestDw = 999
                                                for (d in playerHand.indices) {
                                                    val dDw = RummySheddingEngine.evaluateGinRummy(playerHand.filterIndexed { i, _ -> i != d }).first
                                                    if (dDw < bestDw) { bestDw = dDw; dropIdx = d }
                                                }
                                                val dropCard = playerHand[dropIdx]
                                                val rem = playerHand.filterIndexed { i, _ -> i != dropIdx }
                                                finalMy = rem
                                                hands = hands.mapIndexed { i, h -> if (i == 0) rem else h }
                                                discardPile = discardPile + dropCard
                                            }
                                            awaitingPlayerDeclare = false
                                            val oppCards = hands[1]
                                            val oppDw = RummySheddingEngine.evaluateGinRummy(oppCards).first
                                            val undercut = dw10 > 0 && oppDw <= dw10
                                            val won = dw10 == 0 || dw10 < oppDw
                                            val ptsGain = when {
                                                dw10 == 0 -> 25 + oppDw
                                                undercut -> 25 + (dw10 - oppDw)
                                                else -> (oppDw - dw10).coerceAtLeast(1)
                                            }
                                            juice.trigger(
                                                ribbon = when {
                                                    dw10 == 0 -> "GIN!"
                                                    undercut -> "UNDERCUT!"
                                                    else -> "KNOCK WIN!"
                                                },
                                                badge = if (dw10 == 0) "0 DW" else if (undercut) "+$ptsGain" else null,
                                                actor = if (won) "YOU" else seatLabel(1).substringBefore(" ").uppercase(),
                                                points = ptsGain,
                                                accent = if (undercut) Color(0xFFEF4444) else if (dw10 == 0) DeckColors.GoldAccent else Color(0xFF34D399),
                                                isPlayer = won,
                                                tier = if (dw10 == 0 || undercut) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                fromKey = "arena",
                                                toKey = if (won) "seat_0" else "seat_1",
                                                soundEnabled = saveState.soundEnabled,
                                                pillTextOverride = "+$ptsGain PT"
                                            )
                                            val msg = when {
                                                dw10 == 0 -> "GIN! (+${25 + oppDw}) 0 Deadwood vs rival $oppDw!"
                                                undercut -> "UNDERCUT! Rival's $oppDw dw beat your knock ($dw10 dw) (+${25 + (dw10 - oppDw)})!"
                                                else -> "Knock won! Your $dw10 dw vs rival $oppDw dw (+${oppDw - dw10})!"
                                            }
                                            finishMatch(
                                                won,
                                                msg,
                                                ginShowdownRows(finalMy, oppCards, dw10, oppDw, won, if (dw10 == 0) "Called Gin" else "Knocked", if (undercut) "UNDERCUT!" else null),
                                                playOutcomeSound = false
                                            )
                                        } else {
                                            banner = if (activeSeat != 0) "Wait for your turn to Knock or Call Gin!" else "Need Deadwood ≤ 10 to Knock (currently $dw10)"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = when {
                                            isHoveringFinish -> DeckColors.GoldAccent
                                            canGinNow -> DeckColors.GoldAccent
                                            else -> Color(0xFF0A1F16).copy(alpha = 0.84f)
                                        }
                                    ),
                                    border = when {
                                        isHoveringFinish -> BorderStroke(2.dp, Color.White)
                                        isDraggingDiscardCard -> BorderStroke(1.3.dp, DeckColors.GoldAccent.copy(alpha = 0.8f))
                                        else -> BorderStroke(0.9.dp, Color.White.copy(alpha = 0.2f))
                                    },
                                    contentPadding = actPad,
                                    modifier = Modifier
                                        .height(actBtnHeight)
                                        .onGloballyPositioned { coords ->
                                            if (coords.isAttached) finishTargetBounds = coords.boundsInRoot()
                                        }
                                        .graphicsLayer {
                                            val s = if (isHoveringFinish) 1.06f else 1f
                                            scaleX = s
                                            scaleY = s
                                        }
                                ) {
                                    Text(
                                        when {
                                            isHoveringFinish -> "Drop to Finish!"
                                            dw10 == 0 -> "CALL GIN!"
                                            else -> "Knock ($dw10 dw)"
                                        },
                                        color = if (canGinNow || isHoveringFinish) DeckColors.InkDark else Color.White.copy(alpha = 0.78f),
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
                                            var finalHands = hands
                                            if (playerHand.size == 22) {
                                                val dropCard = m.recommendedDeclareDrop ?: playerHand.last()
                                                val dropIdx = playerHand.indexOfFirst { it.id == dropCard.id }.let { if (it >= 0) it else playerHand.lastIndex }
                                                finalHands = hands.mapIndexed { i, h -> if (i == 0) playerHand.filterIndexed { idx, _ -> idx != dropIdx } else h }
                                                hands = finalHands
                                                discardPile = discardPile + dropCard
                                            }
                                            awaitingPlayerDeclare = false
                                            juice.trigger(
                                                ribbon = "MARRIAGE!",
                                                badge = "${m.maalPoints}M",
                                                actor = "YOU",
                                                points = m.maalPoints.coerceAtLeast(1),
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.SLAM,
                                                fromKey = "arena",
                                                toKey = "seat_0",
                                                soundEnabled = saveState.soundEnabled,
                                                pillTextOverride = "${m.maalPoints} MAAL"
                                            )
                                            finishMatch(
                                                true,
                                                "Declared 21-Card Marriage! Maal Bonus: ${m.maalPoints}",
                                                marriageShowdownRows(finalHands, 0),
                                                playOutcomeSound = false
                                            )
                                        } else if (m != null) {
                                            banner = "Need 3 Pure/Tunnellas (${m.pureSeqAndTunnellaCount}/3) & 0 Deadwood (${m.deadwood} pts left)"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = when {
                                            isHoveringFinish -> Color(0xFF059669)
                                            canMarriageNow -> DeckColors.EmeraldHighlight
                                            else -> Color(0xFF0A1F16).copy(alpha = 0.84f)
                                        }
                                    ),
                                    border = when {
                                        isHoveringFinish -> BorderStroke(2.dp, DeckColors.GoldAccent)
                                        isDraggingDiscardCard -> BorderStroke(1.3.dp, DeckColors.GoldAccent.copy(alpha = 0.8f))
                                        else -> BorderStroke(0.9.dp, Color.White.copy(alpha = 0.2f))
                                    },
                                    contentPadding = actPad,
                                    modifier = Modifier
                                        .height(actBtnHeight)
                                        .onGloballyPositioned { coords ->
                                            if (coords.isAttached) finishTargetBounds = coords.boundsInRoot()
                                        }
                                        .graphicsLayer {
                                            val s = if (isHoveringFinish) 1.06f else 1f
                                            scaleX = s
                                            scaleY = s
                                        }
                                ) {
                                    Text(
                                        when {
                                            isHoveringFinish -> "Drop to Declare!"
                                            canMarriageNow && playerHand.size == 22 && recommendedDropCard != null ->
                                                "Declare (Drop ${recommendedDropCard.rank.label}${recommendedDropCard.suit.symbol})"
                                            canMarriageNow -> "Declare Marriage!"
                                            isDraggingDiscardCard -> "Drop to Declare"
                                            else -> "Declare Marriage"
                                        },
                                        color = if (canMarriageNow || isHoveringFinish) Color.White else Color.White.copy(alpha = 0.78f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            if (gameMode == GameMode.THIRTY_ONE) {
                                Button(
                                    enabled = activeSeat == 0 && drawDiscardPhase == "draw" && thirtyOneKnockedBy == null && summaryInfo == null && pendingSummary == null,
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
                                    GameMode.THIRTY_ONE -> if (pendingSummary != null) {
                                        "Showdown! Revealing all hands..."
                                    } else {
                                        "Suit Best: ${RummySheddingEngine.formatThirtyOneScore(RummySheddingEngine.thirtyOneBestTotal(playerHand))} / 31${thirtyOneKnockedBy?.let { " · ${seatLabel(it).substringBefore(" ")} KNOCKED!" } ?: ""}"
                                    }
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
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.cardFlightAnchor("center")
                        ) {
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
                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                    banner = "No legal Satte chain · Passed turn"
                                    activeSeat = 1 % effectivePlayers
                                }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.RoseLoss)) {
                                    Text("No Legal Card · Pass", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    GameMode.PRESIDENT -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp),
                            modifier = Modifier.cardFlightAnchor("center")
                        ) {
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
                                            chosen.forEachIndexed { idx, c ->
                                                cardFlights.launch(
                                                    fromKey = "player_hand",
                                                    toKey = "center",
                                                    card = c,
                                                    startFaceUp = true,
                                                    endFaceUp = true,
                                                    delayMs = idx * 45,
                                                    cardWidthDp = flightCardW
                                                )
                                            }
                                            selectedIndices = emptySet()
                                            presidentLastActor = 0
                                            presidentPassed = emptySet()
                                            if (chosen[0].rank == Rank.TWO) {
                                                presidentPile = emptyList(); presidentGroupSize = 0
                                                CardSoundEngine.playRunClear(saveState.soundEnabled)
                                                banner = "You burned the pile with 2!"
                                                juice.trigger(
                                                    ribbon = if (rem.isEmpty()) "PRESIDENT!" else "BURN 2!",
                                                    badge = if (rem.isEmpty()) "BURN WIN" else null,
                                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                    points = chosen.size,
                                                    accent = DeckColors.GoldAccent,
                                                    isPlayer = true,
                                                    tier = if (rem.isEmpty()) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                    fromKey = "arena",
                                                    toKey = "seat_0",
                                                    soundEnabled = saveState.soundEnabled,
                                                    showScorePill = false
                                                )
                                                if (rem.isEmpty()) finishMatch(true, "You emptied your hand to become President!", playOutcomeSound = false)
                                            } else {
                                                presidentPile = chosen; presidentGroupSize = chosen.size
                                                CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                                banner = "You played ${chosen.size}× ${chosen[0].rank.label}"
                                                if (rem.isEmpty()) {
                                                    juice.trigger(
                                                        ribbon = "PRESIDENT!",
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
                                                    finishMatch(true, "You emptied your hand to become President!", playOutcomeSound = false)
                                                } else activeSeat = 1 % effectivePlayers
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                                    ) { Text("Play Selected (${chosen.size})", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                                    if (presidentPile.isNotEmpty()) {
                                        OutlinedButton(onClick = {
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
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
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.clickable(enabled = activeSeat == 0 && !awaitingSuitPick) {
                                    replenishStockIfEmpty()
                                    if (stock.isNotEmpty()) {
                                        val c = stock.first(); stock = stock.drop(1)
                                        val nextHand = hands.getOrElse(0) { emptyList() } + c
                                        newlyDrawnKey = stableCardKeys(nextHand).lastOrNull()
                                        hands = hands.mapIndexed { i, h -> if (i == 0) nextHand else h }
                                        cardFlights.launchDrawToSeat("stock", 0, card = c, cardWidthDp = flightCardW)
                                        CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
                                        banner = "You drew 1 card"
                                        activeSeat = ((0 + crazyDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                    } else {
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                        banner = "Deck empty — turn passed"
                                        activeSeat = ((0 + crazyDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                    }
                                }) {
                                    AnimatedStockPile(count = stock.size, cardBack = saveState.cardBack, cardWidth = centerCardW, highlight = activeSeat == 0 && !awaitingSuitPick)
                                    AnimatedPileCountText("Draw (${stock.size})", color = DeckColors.GoldAccent, fontSize = 10.sp)
                                }
                                val c8VisSize = if (hideDiscardTop && discardPile.isNotEmpty()) discardPile.size - 1 else discardPile.size
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    AnimatedDiscardPile(
                                        topCard = discardPile.getOrNull(c8VisSize - 1),
                                        underCard = discardPile.getOrNull(c8VisSize - 2),
                                        pileSize = c8VisSize,
                                        cardBack = saveState.cardBack,
                                        cardWidth = centerCardW
                                    )
                                    Text("Active Suit: ${crazySuit.symbol}", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (awaitingSuitPick) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Suit.entries.forEach { s ->
                                        Button(onClick = {
                                            crazySuit = s
                                            awaitingSuitPick = false
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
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
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.clickable(enabled = activeSeat == 0 && !awaitingUnoColor && !awaitingUnoSwap) {
                                    if (unoTwists.stacking && unoPendingStackAmt > 0) {
                                        val amt = unoPendingStackAmt
                                        repeat(amt) { drawIdx ->
                                            replenishUnoIfEmpty()
                                            if (unoStock.isNotEmpty()) {
                                                val c = unoStock.first(); unoStock = unoStock.drop(1)
                                                unoHands = unoHands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                                cardFlights.launchDrawToSeat("stock", 0, delayMs = drawIdx * 75, cardWidthDp = flightCardW)
                                            }
                                        }
                                        unoPendingStackAmt = 0
                                        unoPendingStackMin = 0
                                        unoShouted = false
                                        CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
                                        banner = "Stack penalty! You drew +$amt cards!"
                                        activeSeat = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                    } else {
                                        replenishUnoIfEmpty()
                                        if (unoStock.isNotEmpty()) {
                                            val c = unoStock.first(); unoStock = unoStock.drop(1)
                                            unoHands = unoHands.mapIndexed { i, h -> if (i == 0) h + c else h }
                                            cardFlights.launchDrawToSeat("stock", 0, cardWidthDp = flightCardW)
                                            CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
                                            unoShouted = false
                                            banner = "Drew 1 card"
                                            activeSeat = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        } else {
                                            CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                            banner = "Deck empty — turn passed"
                                            activeSeat = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        }
                                    }
                                }) {
                                    AnimatedStockPile(count = unoStock.size, cardBack = saveState.cardBack, cardWidth = centerCardW, highlight = activeSeat == 0 && !awaitingUnoColor && !awaitingUnoSwap)
                                    AnimatedPileCountText(
                                        if (unoPendingStackAmt > 0 && activeSeat == 0) "Take +$unoPendingStackAmt" else "Draw (${unoStock.size})",
                                        color = if (unoPendingStackAmt > 0 && activeSeat == 0) Color(0xFFFF8A8A) else DeckColors.GoldAccent,
                                        fontSize = 10.sp
                                    )
                                }
                                Box(modifier = Modifier.cardFlightAnchor("discard")) {
                                    UnoCardView(card = top, playable = false, isCompact = isLandscape)
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(unoActiveColor.hex),
                                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.72f))
                                ) {
                                    Text(
                                        if (unoPendingStackAmt > 0) "${unoActiveColor.label} · +$unoPendingStackAmt" else unoActiveColor.label,
                                        color = Color(unoActiveColor.badgeTextHex),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            if (myUno.size in 1..2 && !unoShouted) {
                                Button(onClick = {
                                    unoShouted = true
                                    CardSoundEngine.playTrumpChime(saveState.soundEnabled)
                                    banner = "LAST CARD CALLED!"
                                    juice.trigger(
                                        ribbon = "LAST CARD!",
                                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                                        points = 1,
                                        accent = Color(0xFFD90429),
                                        isPlayer = true,
                                        tier = JuiceTier.MEDIUM,
                                        fromKey = "seat_0",
                                        soundEnabled = saveState.soundEnabled,
                                        playSound = false,
                                        showScorePill = false
                                    )
                                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD90429))) {
                                    Text("LAST CARD!", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                            if (awaitingUnoColor) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(UnoColor.RED, UnoColor.YELLOW, UnoColor.GREEN, UnoColor.BLUE).forEach { uc ->
                                        Button(onClick = {
                                            unoActiveColor = uc
                                            awaitingUnoColor = false
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            val topCard = unoDiscard.last()
                                            var step = unoDir
                                            val drawPow = topCard.value.drawPenaltyPower()
                                            when {
                                                drawPow > 0 -> {
                                                    if (unoTwists.stacking) {
                                                        unoPendingStackAmt += drawPow
                                                        unoPendingStackMin = drawPow
                                                        banner = "Stack is now +$unoPendingStackAmt!"
                                                        juice.trigger(
                                                            ribbon = "STACK +$unoPendingStackAmt!",
                                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                            points = unoPendingStackAmt,
                                                            accent = Color(uc.hex),
                                                            isPlayer = true,
                                                            tier = if (unoPendingStackAmt >= 4) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                            fromKey = "arena",
                                                            toKey = "seat_0",
                                                            soundEnabled = saveState.soundEnabled,
                                                            showScorePill = false
                                                        )
                                                    } else {
                                                        val victim = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                                        repeat(drawPow) {
                                                            replenishUnoIfEmpty()
                                                            if (unoStock.isNotEmpty()) {
                                                                val c = unoStock.first(); unoStock = unoStock.drop(1)
                                                                unoHands = unoHands.mapIndexed { i, x -> if (i == victim) x + c else x }
                                                            }
                                                        }
                                                        juice.trigger(
                                                            ribbon = "DRAW +$drawPow!",
                                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                            points = drawPow,
                                                            accent = Color(uc.hex),
                                                            isPlayer = true,
                                                            tier = if (drawPow >= 4) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                            fromKey = "arena",
                                                            toKey = "seat_$victim",
                                                            soundEnabled = saveState.soundEnabled,
                                                            showScorePill = false
                                                        )
                                                        step *= 2
                                                    }
                                                }
                                                topCard.value == UnoValue.SHUFFLE_ALL -> {
                                                    val pool = unoHands.flatten().shuffled()
                                                    val dealt = MutableList(effectivePlayers) { mutableListOf<UnoCard>() }
                                                    pool.forEachIndexed { i, c -> dealt[i % effectivePlayers].add(c) }
                                                    unoHands = dealt
                                                    banner = "All hands shuffled & re-dealt!"
                                                    juice.trigger(
                                                        ribbon = "SHUFFLE ALL!",
                                                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                        points = 1,
                                                        accent = DeckColors.GoldAccent,
                                                        isPlayer = true,
                                                        tier = JuiceTier.SLAM,
                                                        fromKey = "arena",
                                                        soundEnabled = saveState.soundEnabled,
                                                        showScorePill = false
                                                    )
                                                }
                                                topCard.value == UnoValue.SWAP_HANDS -> {
                                                    awaitingUnoSwap = true
                                                    banner = "Choose a player to swap hands with:"
                                                    return@Button
                                                }
                                            }
                                            activeSeat = ((0 + step) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        }, colors = ButtonDefaults.buttonColors(containerColor = Color(uc.hex)), border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.65f))) {
                                            Text(uc.label, color = Color(uc.badgeTextHex), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            if (awaitingUnoSwap) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    (1 until effectivePlayers).forEach { target ->
                                        Button(onClick = {
                                            val myNow = unoHands[0]
                                            val tgNow = unoHands[target]
                                            unoHands = unoHands.mapIndexed { i, x ->
                                                when (i) {
                                                    0 -> tgNow
                                                    target -> myNow
                                                    else -> x
                                                }
                                            }
                                            awaitingUnoSwap = false
                                            banner = "Swapped hands with ${seatLabel(target).substringBefore(" ")}!"
                                            activeSeat = ((0 + unoDir) % effectivePlayers + effectivePlayers) % effectivePlayers
                                        }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                            Text(
                                                "${seatLabel(target).substringBefore(" ")} (${unoHands.getOrNull(target)?.size ?: 0})",
                                                color = DeckColors.InkDark,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {}
            }
            // Show center transfer pill only in bottom felt strip when no rival seat tag is already labeling the action
            SeatTransferPill(
                text = if (isLandscape && rivalActionTag != null) null else transferEvent?.first,
                isTake = transferEvent?.second ?: true,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            )
        }
    }

    val floatingCard = draggedCardSnapshot
    if (dragMode == "vertical" && draggingKey != null && floatingCard != null && dragStartRootCenter != Offset.Zero) {
        val floatingCardW = if (isLandscape) 44.dp else 60.dp
        val halfW = if (draggedCardHalfSize.x > 1f) draggedCardHalfSize.x else with(rootDensity) { floatingCardW.toPx() } * 0.5f
        val halfH = if (draggedCardHalfSize.y > 1f) draggedCardHalfSize.y else with(rootDensity) { (floatingCardW * 1.46f).toPx() } * 0.5f
        val cx = dragStartRootCenter.x + dragOffsetX - rootOffsetInWindow.x
        val cy = dragStartRootCenter.y + dragOffsetY - rootOffsetInWindow.y
        val floatingIsWild = (gameMode == GameMode.INDIAN_RUMMY || gameMode == GameMode.MARRIAGE_21) &&
            cutJokerCard != null && floatingCard.rank == cutJokerCard.rank
        val hoveringFinishNow = activeSeat == 0 && drawDiscardPhase == "discard" &&
            finishTargetBounds?.inflate(56f)?.contains(dragStartRootCenter + Offset(dragOffsetX, dragOffsetY)) == true
        Box(
            modifier = Modifier
                .zIndex(30f)
                .offset { IntOffset((cx - halfW).roundToInt(), (cy - halfH).roundToInt()) }
                .graphicsLayer {
                    scaleX = 1.12f
                    scaleY = 1.12f
                    rotationZ = (dragOffsetX * 0.025f).coerceIn(-10f, 10f)
                }
                .then(
                    if (hoveringFinishNow) Modifier.border(2.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                    else Modifier
                )
        ) {
            OriginalPlayingCardView(card = floatingCard, isPlayable = true, cardWidth = floatingCardW)
            if (floatingIsWild) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = Color(0xFFF59E0B),
                    border = BorderStroke(0.7.dp, Color(0xFF451A03)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 2.dp, bottom = 2.dp)
                ) {
                    Text(
                        text = if (gameMode == GameMode.MARRIAGE_21 && floatingCard.suit == cutJokerCard?.suit) "TIP" else "JKR",
                        color = Color(0xFF1C1917),
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 7.sp,
                        modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 0.5.dp)
                    )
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
                onPlayAgain = {
                    cardFlights.clear()
                    juice.clear()
                    dealEpoch += 1
                },
                onLobby = onExitLobby
            )
        }
}

@Composable
private fun UnoCardView(card: UnoCard, playable: Boolean, isCompact: Boolean = false) {
    val cardW = if (isCompact) 48.dp else 56.dp
    val cardH = if (isCompact) 70.dp else 80.dp
    val cornerRadius = 11.dp
    val isWild = card.color == UnoColor.WILD
    val isYellow = card.color == UnoColor.YELLOW
    val outerBorder = when {
        playable -> DeckColors.GoldAccent
        isWild -> Color(0xFFF3CF6B)
        else -> Color(0xFFFDFBF4)
    }
    val cornerInk = if (isYellow) Color(0xFF1F1200) else Color.White
    val cornerShadow = Shadow(
        color = if (isYellow) Color.White.copy(alpha = 0.5f) else Color.Black.copy(alpha = 0.55f),
        offset = Offset(0f, 1.5f),
        blurRadius = 3f
    )
    val sym = card.value.shortLabel
    val gradient = Brush.linearGradient(
        colors = listOf(Color(card.color.lightHex), Color(card.color.hex), Color(card.color.deepHex)),
        start = Offset(0f, 0f),
        end = Offset(120f, 200f)
    )

    Box(
        modifier = Modifier
            .size(width = cardW, height = cardH)
            .graphicsLayer {
                translationY = if (playable) -6f else 0f
            }
            .shadow(
                elevation = if (playable) 10.dp else 4.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = if (playable) DeckColors.GoldAccent else Color.Black,
                spotColor = if (playable) DeckColors.GoldAccent else Color.Black
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(outerBorder)
            .padding(if (playable) 2.5.dp else 1.8.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(gradient)
    ) {
        // Subtle glossy lacquer sheen from top-left corner
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.30f),
                        Color.White.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width * 0.85f, size.height * 0.52f)
                )
            )
        }

        // Crisp inner hairline frame for royal foil feel
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .border(
                    width = 0.7.dp,
                    color = if (isWild) Color(0x99F3CF6B) else Color.White.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(7.dp)
                )
        )

        // Tilted crisp ivory oval medallion (classic vibrant UNO contrast)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = if (isCompact) 36.dp else 42.dp, height = if (isCompact) 48.dp else 56.dp)
                .graphicsLayer { rotationZ = -20f }
                .clip(RoundedCornerShape(999.dp))
                .background(if (isWild) Color(0xFF140F1D) else Color(0xFFFFFDF8))
                .border(
                    width = if (isWild) 1.6.dp else 1.1.dp,
                    color = if (isWild) Color(0xFFF3CF6B) else Color(card.color.deepHex).copy(alpha = 0.25f),
                    shape = RoundedCornerShape(999.dp)
                )
        ) {
            if (isWild) {
                // 4-color jewel quadrant emblem inside Wild / +4 oval
                Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
                    val w = size.width
                    val h = size.height
                    drawArc(Color(0xFFFF2E43), 180f, 90f, true, topLeft = Offset.Zero, size = Size(w, h))
                    drawArc(Color(0xFF1280FF), 270f, 90f, true, topLeft = Offset.Zero, size = Size(w, h))
                    drawArc(Color(0xFF12C967), 90f, 90f, true, topLeft = Offset.Zero, size = Size(w, h))
                    drawArc(Color(0xFFFFC814), 0f, 90f, true, topLeft = Offset.Zero, size = Size(w, h))
                }
                Text(
                    text = sym,
                    style = TextStyle(
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = if (sym.length >= 3) {
                            if (isCompact) 10.sp else 12.sp
                        } else if (isCompact) 14.sp else 17.sp,
                        shadow = Shadow(Color.Black.copy(alpha = 0.9f), Offset(0f, 2f), 5f)
                    ),
                    modifier = Modifier.graphicsLayer { rotationZ = 20f }
                )
            } else {
                Text(
                    text = sym,
                    style = TextStyle(
                        color = Color(card.color.inkHex),
                        fontWeight = FontWeight.Black,
                        fontSize = if (sym.length >= 3) {
                            if (isCompact) 10.sp else 12.sp
                        } else if (sym.length >= 2) {
                            if (isCompact) 14.sp else 17.sp
                        } else {
                            if (isCompact) 19.sp else 23.sp
                        },
                        shadow = Shadow(
                            color = Color(card.color.deepHex).copy(alpha = 0.24f),
                            offset = Offset(1f, 1.5f),
                            blurRadius = 2f
                        )
                    ),
                    modifier = Modifier.graphicsLayer { rotationZ = 20f }
                )
            }
        }

        // Bold corner indices (top-left & rotated bottom-right)
        Text(
            text = sym,
            style = TextStyle(
                color = cornerInk,
                fontWeight = FontWeight.Black,
                fontSize = if (isCompact) 10.sp else 11.sp,
                shadow = cornerShadow
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 4.dp, top = 2.dp)
        )
        Text(
            text = sym,
            style = TextStyle(
                color = cornerInk,
                fontWeight = FontWeight.Black,
                fontSize = if (isCompact) 10.sp else 11.sp,
                shadow = cornerShadow
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 4.dp, bottom = 2.dp)
                .graphicsLayer { rotationZ = 180f }
        )
    }
}
