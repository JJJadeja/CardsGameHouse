package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.engine.AdaptiveBotEngine
import com.deckhouse.cardtable.engine.TrickPlay
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay

@Composable
fun CardTableScreen(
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
    if (gameMode.isNewStandaloneMode()) {
        NewGamesTablePanel(
            widthSizeClass = widthSizeClass,
            gameMode = gameMode,
            requestedPlayers = requestedPlayers,
            onSelectPlayerCount = onSelectPlayerCount,
            difficulty = difficulty,
            saveState = saveState,
            onHostWifi = onHostWifi,
            onJoinWifi = onJoinWifi,
            onMatchFinished = onMatchFinished,
            onExitLobby = onExitLobby
        )
        return
    }

    val effectivePlayers = gameMode.effectivePlayers(requestedPlayers)
    val landscapeOnly = gameMode.isLandscapeOnly(requestedPlayers)
    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE ||
        widthSizeClass != WindowWidthSizeClass.Compact ||
        landscapeOnly

    val haptics = LocalHapticFeedback.current
    val botEngine = remember { AdaptiveBotEngine() }

    val cardsPerPlayer = remember(gameMode, effectivePlayers) {
        val deckSize = DeckFactory.deckForMode(gameMode, effectivePlayers).size
        if (effectivePlayers <= 1) 13 else (deckSize / effectivePlayers).coerceAtMost(17)
    }

    var chokdiHideMode by remember(gameMode) { mutableStateOf(true) }
    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }

    val dealBundle = remember(gameMode, effectivePlayers, dealEpoch) {
        val deck = DeckFactory.deckForMode(gameMode, effectivePlayers)
        when (gameMode) {
            GameMode.CHATAAY -> {
                val initHands = List(effectivePlayers) { seat ->
                    deck.subList(seat * 4, (seat + 1) * 4)
                }
                val initMat = deck.subList(effectivePlayers * 4, effectivePlayers * 4 + 4)
                val initStock = deck.drop(effectivePlayers * 4 + 4)
                Triple(initHands, initMat, initStock)
            }
            GameMode.BHABHI -> {
                val initHands = List(effectivePlayers) { seat ->
                    deck.filterIndexed { idx, _ -> idx % effectivePlayers == seat }
                }
                Triple(initHands, emptyList<PlayingCard>(), emptyList<PlayingCard>())
            }
            else -> {
                val initHands = List(effectivePlayers) { seat ->
                    deck.subList(seat * cardsPerPlayer, (seat + 1) * cardsPerPlayer)
                }
                Triple(initHands, emptyList<PlayingCard>(), emptyList<PlayingCard>())
            }
        }
    }

    val initialBhabhiLeader = remember(dealBundle, gameMode) {
        if (gameMode == GameMode.BHABHI) {
            dealBundle.first.indexOfFirst { h ->
                h.any { it.suit == Suit.SPADES && it.rank == Rank.ACE }
            }.coerceAtLeast(0)
        } else 0
    }

    var hands by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(dealBundle.first) }
    var chataayMat by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(dealBundle.second) }
    var chataayStock by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(dealBundle.third) }
    var chataayScores by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers) { 0 }) }
    var chataayPasses by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var selectedChataayHandIds by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<String>>(emptySet()) }
    var selectedChataayMatIds by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<String>>(emptySet()) }

    var bhabhiTrickSeats by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf((0 until effectivePlayers).toList())
    }
    var bhabhiOutOrder by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<List<Int>>(emptyList())
    }
    var bhabhiLoserSeat by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<Int?>(null)
    }

    var currentTrick by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<TrickPlay>>(emptyList()) }
    var tricksWon by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers) { 0 }) }
    var playedIds by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<String>>(emptySet()) }
    var activeSeat by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(initialBhabhiLeader) }
    var chokdiTrump by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Suit?>(null) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch) {
        val modeNote = when {
            gameMode == GameMode.CHOKDI || gameMode == GameMode.MINDI ->
                if (chokdiHideMode) "Hide Mode · 2nd identical card big" else "Cut Mode · First void sets Hukam"
            gameMode == GameMode.BHABHI ->
                if (initialBhabhiLeader == 0) "You hold ♠A — lead ♠A first!" else "Seat $initialBhabhiLeader holds ♠A"
            gameMode == GameMode.CHATAAY ->
                "Pick 1–2 Hand + 1–2 Mat cards to form Combos"
            else -> gameMode.orientationTag(requestedPlayers)
        }
        mutableStateOf("${gameMode.title} · $modeNote")
    }
    var heldCardRule by remember { mutableStateOf<String?>(null) }
    var rulesOpen by remember { mutableStateOf(false) }
    var chokdiSatyuBy by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }
    var chokdiBaavanyuBy by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }
    var matchComplete by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Boolean?>(null) }
    var waitingHidePick by remember(gameMode, effectivePlayers, dealEpoch, chokdiHideMode) {
        mutableStateOf((gameMode == GameMode.CHOKDI || gameMode == GameMode.MINDI) && chokdiHideMode)
    }
    var hiddenCardSetup by remember(gameMode, effectivePlayers, dealEpoch, chokdiHideMode) {
        mutableStateOf<PlayingCard?>(null)
    }
    var hideRevealOwnerSeat by remember(gameMode, effectivePlayers, dealEpoch, chokdiHideMode) {
        mutableStateOf<Int?>(null)
    }

    var arrangeStyleIdx by remember(gameMode) { mutableIntStateOf(0) }
    val availableArrangeStyles = remember(gameMode) { gameMode.availableArrangeStyles() }

    // Pure Environment-Driven 4-Mood Character Reactions (IDLE, THINK, HAPPY, SHOCK — Zero Taps)
    val playerAvatar = saveState.selectedCharacter
    var playerMood by remember(gameMode, effectivePlayers, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, effectivePlayers, playerAvatar) { mutableStateOf(playerAvatar.idleLine) }
    var rivalSpeech by remember(gameMode, effectivePlayers) { mutableStateOf<String?>(null) }
    var activeRivalSeat by remember(gameMode, effectivePlayers) { mutableIntStateOf(1) }
    var rivalMoodOverrides by remember(gameMode, effectivePlayers) { mutableStateOf<Map<Int, ToonMood>>(emptyMap()) }
    var reactEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }

    fun triggerCharacterReact(
        mood: ToonMood,
        speech: String? = null,
        rivalText: String? = null,
        rivalSeatIndex: Int? = null,
        rivalMood: ToonMood? = null
    ) {
        playerMood = mood
        playerSpeech = speech ?: mood.lineFor(playerAvatar)
        if (rivalText != null) rivalSpeech = rivalText
        if (rivalSeatIndex != null) activeRivalSeat = rivalSeatIndex
        if (rivalSeatIndex != null && rivalMood != null) {
            rivalMoodOverrides = rivalMoodOverrides + (rivalSeatIndex to rivalMood)
        }
        reactEpoch += 1
    }

    LaunchedEffect(reactEpoch, matchComplete) {
        if (reactEpoch == 0 || matchComplete != null) return@LaunchedEffect
        delay(2200)
        playerMood = if (activeSeat == 0) ToonMood.THINK else ToonMood.IDLE
        playerSpeech = if (activeSeat == 0) playerAvatar.thinkLine else playerAvatar.idleLine
        rivalSpeech = null
        rivalMoodOverrides = emptyMap()
    }

    // Automatic turn hesitation trigger (if player pauses > 3.4s on their turn)
    LaunchedEffect(activeSeat, matchComplete, reactEpoch) {
        if (matchComplete != null || activeSeat != 0) return@LaunchedEffect
        delay(3400)
        playerMood = ToonMood.THINK
        playerSpeech = playerAvatar.thinkLine
    }

    val isHideCutMode = gameMode == GameMode.CHOKDI || gameMode == GameMode.MINDI
    val trumpSuit = if (isHideCutMode) (chokdiTrump ?: Suit.SPADES) else Suit.SPADES
    val secondCardBig = isHideCutMode && effectivePlayers >= 6
    val rivalAvatars = remember(playerAvatar) {
        CharacterAvatar.entries.filter { it != playerAvatar } + playerAvatar
    }
    val rivalSeatNames = remember(effectivePlayers) {
        when (effectivePlayers) {
            1 -> emptyList()
            2 -> listOf("Rival Top")
            3 -> listOf("Rival NW", "Rival NE")
            4 -> listOf("Rival W", "Partner N", "Rival E")
            5 -> listOf("Rival W", "Rival NW", "Rival NE", "Rival E")
            6 -> listOf("Rival W", "Partner NW", "Rival N", "Partner NE", "Rival E")
            else -> listOf("Rival 1", "Partner 2", "Rival 3", "Partner 4", "Rival 5", "Partner 6", "Rival 7")
        }
    }

    fun findNextNonEmptySeat(fromSeat: Int, handList: List<List<PlayingCard>>): Int {
        for (step in 1..handList.size) {
            val cand = (fromSeat + step) % handList.size
            if (handList[cand].isNotEmpty()) return cand
        }
        return 0
    }

    fun nextBhabhiTrickSeat(afterSeat: Int, trickSeats: List<Int>, playedInTrick: List<TrickPlay>): Int? {
        val pos = trickSeats.indexOf(afterSeat)
        if (pos < 0) return trickSeats.firstOrNull { s -> playedInTrick.none { it.seatIndex == s } }
        for (offset in 1..trickSeats.size) {
            val cand = trickSeats[(pos + offset) % trickSeats.size]
            if (playedInTrick.none { it.seatIndex == cand }) return cand
        }
        return null
    }

    fun applyBhabhiPlay(seat: Int, chosen: PlayingCard) {
        val nextTrick = currentTrick + TrickPlay(seat, chosen)
        val nextPlayedIds = playedIds + chosen.id
        var nextHands = hands.mapIndexed { idx, h -> if (idx == seat) h - chosen else h }
        var nextOutOrder = bhabhiOutOrder
        if (nextHands[seat].isEmpty() && seat !in nextOutOrder) {
            nextOutOrder = nextOutOrder + seat
        }

        val lead = nextTrick.first().card.suit
        val isThulla = nextTrick.size > 1 && chosen.suit != lead
        if (isThulla) {
            val leadPlays = nextTrick.filter { it.card.suit == lead }
            val victimSeat = leadPlays.maxByOrNull { it.card.rank.power }?.seatIndex ?: nextTrick.first().seatIndex
            val pickupCards = nextTrick.map { it.card }
            nextHands = nextHands.mapIndexed { idx, h -> if (idx == victimSeat) h + pickupCards else h }
            nextOutOrder = nextOutOrder.filter { it != victimSeat }
            hands = nextHands
            bhabhiOutOrder = nextOutOrder
            playedIds = nextPlayedIds
            currentTrick = emptyList()
            val activeList = nextHands.indices.filter { nextHands[it].isNotEmpty() }
            if (activeList.size <= 1) {
                val loser = activeList.firstOrNull() ?: victimSeat
                bhabhiLoserSeat = loser
                val won = loser != 0
                matchComplete = won
                triggerCharacterReact(
                    if (won) ToonMood.HAPPY else ToonMood.SHOCK,
                    if (won) "Safe! Seat $loser is Bhabhi!" else "Oh no! Caught as Bhabhi!"
                )
                onMatchFinished(won)
                return
            }
            bhabhiTrickSeats = activeList
            activeSeat = victimSeat
            banner = "THULLA! Seat $victimSeat picked up ${pickupCards.size} cards!"
            triggerCharacterReact(
                if (victimSeat == 0) ToonMood.SHOCK else ToonMood.HAPPY,
                if (victimSeat == 0) "Thulla! Picked up ${pickupCards.size}!" else "Thulla on Seat $victimSeat!"
            )
            return
        }

        hands = nextHands
        bhabhiOutOrder = nextOutOrder
        playedIds = nextPlayedIds

        if (nextTrick.size >= bhabhiTrickSeats.size) {
            val winnerPlay = nextTrick.filter { it.card.suit == lead }.maxByOrNull { it.card.rank.power }
            val winSeat = winnerPlay?.seatIndex ?: nextTrick.first().seatIndex
            currentTrick = emptyList()
            val activeList = nextHands.indices.filter { nextHands[it].isNotEmpty() }
            if (activeList.size <= 1) {
                val loser = activeList.firstOrNull() ?: 0
                bhabhiLoserSeat = loser
                val won = loser != 0
                matchComplete = won
                triggerCharacterReact(
                    if (won) ToonMood.HAPPY else ToonMood.SHOCK,
                    if (won) "Escaped! Seat $loser is Bhabhi!" else "Left holding last cards!"
                )
                onMatchFinished(won)
                return
            }
            val nextLead = if (nextHands[winSeat].isNotEmpty()) winSeat else findNextNonEmptySeat(winSeat, nextHands)
            bhabhiTrickSeats = activeList
            activeSeat = nextLead
            banner = if (nextHands[0].isEmpty()) {
                "Safe (#${nextOutOrder.indexOf(0) + 1})! Spectating remaining seats..."
            } else if (nextLead == 0) {
                "Trick cleared · Your lead!"
            } else {
                "Trick cleared · Seat $nextLead leads"
            }
            return
        }

        currentTrick = nextTrick
        val nextSeatInTrick = nextBhabhiTrickSeat(seat, bhabhiTrickSeats, nextTrick)
        if (nextSeatInTrick != null) {
            activeSeat = nextSeatInTrick
        }
        banner = if (nextHands[0].isEmpty()) {
            "Safe (#${nextOutOrder.indexOf(0) + 1})! Spectating remaining seats..."
        } else {
            "Seat $seat played ${chosen.rank.label}${chosen.suit.symbol}"
        }
    }

    fun applyChataayMove(seat: Int, chosenHand: List<PlayingCard>, chosenMat: List<PlayingCard>, label: String, pts: Int) {
        var remainingStock = chataayStock
        var nextMat = chataayMat - chosenMat.toSet()
        while (nextMat.size < 4 && remainingStock.isNotEmpty()) {
            nextMat = nextMat + remainingStock.first()
            remainingStock = remainingStock.drop(1)
        }
        var nextSeatHand = hands[seat] - chosenHand.toSet()
        while (nextSeatHand.size < 4 && remainingStock.isNotEmpty()) {
            nextSeatHand = nextSeatHand + remainingStock.first()
            remainingStock = remainingStock.drop(1)
        }
        val nextHands = hands.mapIndexed { idx, h -> if (idx == seat) nextSeatHand else h }
        val nextScores = chataayScores.mapIndexed { idx, s -> if (idx == seat) s + pts else s }

        hands = nextHands
        chataayMat = nextMat
        chataayStock = remainingStock
        chataayScores = nextScores
        chataayPasses = 0
        if (seat == 0) {
            selectedChataayHandIds = emptySet()
            selectedChataayMatIds = emptySet()
        }

        if (remainingStock.isEmpty() && nextHands.all { it.isEmpty() }) {
            val topScore = nextScores.maxOrNull() ?: 0
            val won = (nextScores.firstOrNull() ?: 0) >= topScore
            matchComplete = won
            triggerCharacterReact(if (won) ToonMood.HAPPY else ToonMood.SHOCK, "$label (+$pts)!")
            onMatchFinished(won)
            return
        }

        val nextTurn = findNextNonEmptySeat(seat, nextHands)
        if (nextHands.all { it.isEmpty() }) {
            val topScore = nextScores.maxOrNull() ?: 0
            val won = (nextScores.firstOrNull() ?: 0) >= topScore
            matchComplete = won
            onMatchFinished(won)
            return
        }
        activeSeat = nextTurn
        banner = if (seat == 0) "Claimed $label (+$pts pts)!" else "Seat $seat claimed $label (+$pts pts)"
        triggerCharacterReact(
            if (seat == 0) ToonMood.HAPPY else ToonMood.THINK,
            if (seat == 0) "$label +$pts!" else "Seat $seat +$pts!"
        )
    }

    fun applyChataayRefreshPass(seat: Int) {
        var remainingStock = chataayStock
        var nextMat = chataayMat
        if (remainingStock.isNotEmpty()) {
            val replaceCount = minOf(4, remainingStock.size)
            nextMat = remainingStock.take(replaceCount)
            remainingStock = remainingStock.drop(replaceCount)
        }
        val nextPasses = chataayPasses + 1
        chataayMat = nextMat
        chataayStock = remainingStock
        chataayPasses = nextPasses
        if (seat == 0) {
            selectedChataayHandIds = emptySet()
            selectedChataayMatIds = emptySet()
        }
        if (nextPasses >= effectivePlayers && remainingStock.isEmpty()) {
            val topScore = chataayScores.maxOrNull() ?: 0
            val won = (chataayScores.firstOrNull() ?: 0) >= topScore
            matchComplete = won
            onMatchFinished(won)
            return
        }
        activeSeat = findNextNonEmptySeat(seat, hands)
        banner = if (seat == 0) "Refreshed Chataay mat & passed." else "Seat $seat refreshed mat & passed."
    }

    // Chataay & Bhabhi dedicated turn loops
    LaunchedEffect(gameMode, activeSeat, matchComplete, dealEpoch, chataayMat, chataayStock, currentTrick.size, hands) {
        if (matchComplete != null) return@LaunchedEffect
        if (gameMode == GameMode.CHATAAY && activeSeat != 0) {
            delay(620)
            val botHand = hands.getOrElse(activeSeat) { emptyList() }
            if (botHand.isEmpty()) {
                activeSeat = findNextNonEmptySeat(activeSeat, hands)
            } else {
                val best = ChataayEngine.findBestMove(botHand, chataayMat)
                if (best != null) {
                    applyChataayMove(activeSeat, best.first, best.second, best.third.label, best.third.points)
                } else {
                    applyChataayRefreshPass(activeSeat)
                }
            }
        } else if (gameMode == GameMode.BHABHI) {
            if (activeSeat == 0 && hands.getOrNull(0).orEmpty().isNotEmpty()) return@LaunchedEffect
            delay(540)
            if (activeSeat == 0 && hands.getOrNull(0).orEmpty().isEmpty()) {
                val nxt = nextBhabhiTrickSeat(0, bhabhiTrickSeats, currentTrick)
                    ?: findNextNonEmptySeat(0, hands)
                activeSeat = nxt
                return@LaunchedEffect
            }
            val botHand = hands.getOrElse(activeSeat) { emptyList() }
            if (botHand.isEmpty()) {
                val nxt = nextBhabhiTrickSeat(activeSeat, bhabhiTrickSeats, currentTrick)
                    ?: findNextNonEmptySeat(activeSeat, hands)
                activeSeat = nxt
                return@LaunchedEffect
            }
            val lead = currentTrick.firstOrNull()?.card?.suit
            val aceSpades = botHand.firstOrNull { it.suit == Suit.SPADES && it.rank == Rank.ACE }
            val chosen = if (playedIds.isEmpty() && currentTrick.isEmpty() && aceSpades != null) {
                aceSpades
            } else if (lead != null) {
                val suited = botHand.filter { it.suit == lead }
                if (suited.isNotEmpty()) suited.minByOrNull { it.rank.power }!!
                else botHand.maxByOrNull { it.rank.power }!!
            } else {
                botHand.minByOrNull { it.rank.power }!!
            }
            applyBhabhiPlay(activeSeat, chosen)
        }
    }

    LaunchedEffect(activeSeat, currentTrick.size, matchComplete, effectivePlayers, dealEpoch, waitingHidePick) {
        if (matchComplete != null || waitingHidePick || gameMode == GameMode.CHATAAY || gameMode == GameMode.BHABHI) return@LaunchedEffect

        if (currentTrick.size >= effectivePlayers) {
            delay(720)
            val resolvedTrump = if (isHideCutMode && chokdiTrump == null) {
                currentTrick.first().card.suit
            } else {
                trumpSuit
            }
            val winner = botEngine.winningSeat(currentTrick, resolvedTrump, secondCardBig)
            val nextTricks = tricksWon.toMutableList()
            if (winner in nextTricks.indices) {
                nextTricks[winner] = nextTricks[winner] + 1
            }
            tricksWon = nextTricks
            currentTrick = emptyList()

            val totalTricksPlayed = nextTricks.sum()
            val yourTeamTricks = (0 until effectivePlayers step 2).sumOf { nextTricks[it] }
            val oppTeamTricks = (1 until effectivePlayers step 2).sumOf { nextTricks[it] }

            var nextSatyuBy = chokdiSatyuBy
            if (gameMode == GameMode.CHOKDI && totalTricksPlayed == 7) {
                if (yourTeamTricks == 7 && oppTeamTricks == 0) {
                    nextSatyuBy = 0
                    chokdiSatyuBy = 0
                } else if (oppTeamTricks == 7 && yourTeamTricks == 0) {
                    nextSatyuBy = 1
                    chokdiSatyuBy = 1
                }
            }

            if (totalTricksPlayed >= cardsPerPlayer) {
                val won = if (gameMode == GameMode.CHOKDI) {
                    when {
                        yourTeamTricks == cardsPerPlayer -> {
                            chokdiBaavanyuBy = 0
                            true
                        }
                        oppTeamTricks == cardsPerPlayer -> {
                            chokdiBaavanyuBy = 1
                            false
                        }
                        nextSatyuBy == 0 -> true
                        nextSatyuBy == 1 -> false
                        else -> yourTeamTricks >= oppTeamTricks
                    }
                } else if (isHideCutMode || effectivePlayers == 4) {
                    yourTeamTricks >= oppTeamTricks
                } else {
                    val bestOpp = nextTricks.filterIndexed { idx, _ -> idx != 0 }.maxOrNull() ?: 0
                    nextTricks[0] >= bestOpp
                }
                matchComplete = won
                val endSpeech = when {
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 0 -> "Baavanyu! Swept all tricks!"
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 1 -> "Swept for Baavanyu!"
                    gameMode == GameMode.CHOKDI && nextSatyuBy == 0 -> "Satyu Victory! 7 straight!"
                    won -> playerAvatar.happyLine
                    else -> playerAvatar.shockLine
                }
                triggerCharacterReact(
                    mood = if (won) ToonMood.HAPPY else ToonMood.SHOCK,
                    speech = endSpeech,
                    rivalText = if (won) "Well played!" else "We took it!",
                    rivalSeatIndex = 1,
                    rivalMood = if (won) ToonMood.SHOCK else ToonMood.HAPPY
                )
                onMatchFinished(won)
            } else {
                activeSeat = winner
                val playerWon = winner == 0 || ((isHideCutMode || effectivePlayers == 4) && winner % 2 == 0)
                val targetRival = if (winner == 0) 1 else winner
                val rivalAv = rivalAvatars.getOrElse((targetRival - 1).coerceAtLeast(0)) { CharacterAvatar.FELIX }
                if (gameMode == GameMode.CHOKDI && totalTricksPlayed == 7 && nextSatyuBy == 0) {
                    banner = "Satyu (7–0)! Claim Satyu or sweep all $cardsPerPlayer for Baavanyu!"
                    triggerCharacterReact(
                        mood = ToonMood.HAPPY,
                        speech = "Satyu! First 7 straight!",
                        rivalText = "7–0! Going for Baavanyu?",
                        rivalSeatIndex = 1,
                        rivalMood = ToonMood.SHOCK
                    )
                } else if (gameMode == GameMode.CHOKDI && totalTricksPlayed == 7 && nextSatyuBy == 1) {
                    banner = "Rival Satyu (0–7)! Stop their Baavanyu sweep!"
                    triggerCharacterReact(
                        mood = ToonMood.SHOCK,
                        speech = "Rival Satyu (0–7)!",
                        rivalText = "Chasing Baavanyu!",
                        rivalSeatIndex = targetRival,
                        rivalMood = ToonMood.HAPPY
                    )
                } else {
                    banner = if (winner == 0) "You won the trick · Your lead" else "Seat $winner won trick"
                    triggerCharacterReact(
                        mood = if (playerWon) ToonMood.HAPPY else ToonMood.SHOCK,
                        speech = if (playerWon) playerAvatar.happyLine else playerAvatar.shockLine,
                        rivalText = if (winner == 0) rivalAv.shockLine else rivalAv.happyLine,
                        rivalSeatIndex = targetRival,
                        rivalMood = if (playerWon) ToonMood.SHOCK else ToonMood.HAPPY
                    )
                }
            }
            return@LaunchedEffect
        }

        if (effectivePlayers > 1 && activeSeat != 0) {
            delay(560)
            val botHand = hands.getOrElse(activeSeat) { emptyList() }
            if (botHand.isNotEmpty()) {
                val firstLead = currentTrick.firstOrNull()?.card?.suit
                val isBotVoid = firstLead != null && botHand.none { it.suit == firstLead }
                if (isHideCutMode && chokdiHideMode && chokdiTrump == null && isBotVoid && hideRevealOwnerSeat == null) {
                    hideRevealOwnerSeat = activeSeat
                }

                var returnedHidden: PlayingCard? = null
                if (isHideCutMode && chokdiHideMode && chokdiTrump == null && isBotVoid && hideRevealOwnerSeat == activeSeat && hiddenCardSetup != null) {
                    val curWinnerSeat = if (currentTrick.isNotEmpty()) {
                        botEngine.winningSeat(currentTrick, firstLead!!, secondCardBig)
                    } else null
                    val partnerWinning = curWinnerSeat != null && (curWinnerSeat % 2 == activeSeat % 2)
                    if (!partnerWinning && botHand.size <= 7) {
                        val revealed = hiddenCardSetup!!
                        chokdiTrump = revealed.suit
                        returnedHidden = revealed
                        hiddenCardSetup = null
                    }
                }

                val botEffectiveTrump = if (isHideCutMode && chokdiTrump == null) {
                    firstLead ?: Suit.SPADES
                } else {
                    trumpSuit
                }
                val chosen = botEngine.chooseTrickCard(botHand, currentTrick, botEffectiveTrump, playedIds, difficulty)
                if (isHideCutMode && !chokdiHideMode && chokdiTrump == null && firstLead != null && chosen.suit != firstLead) {
                    chokdiTrump = chosen.suit
                }
                val isClosingTrick = currentTrick.size + 1 >= effectivePlayers
                hands = hands.mapIndexed { idx, h ->
                    when {
                        idx == activeSeat -> h - chosen
                        idx == 0 && returnedHidden != null -> h + returnedHidden
                        else -> h
                    }
                }
                if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null && isClosingTrick && hands.firstOrNull()?.isEmpty() == true) {
                    val revealed = hiddenCardSetup!!
                    chokdiTrump = revealed.suit
                    hiddenCardSetup = null
                    hands = hands.mapIndexed { idx, h -> if (idx == 0) listOf(revealed) else h }
                }
                currentTrick = currentTrick + TrickPlay(activeSeat, chosen)
                playedIds = playedIds + chosen.id
                banner = when {
                    returnedHidden != null ->
                        "Seat $activeSeat revealed Hukam: ${returnedHidden.rank.label}${returnedHidden.suit.symbol}"
                    isHideCutMode && chokdiHideMode && chokdiTrump == null && isBotVoid ->
                        "Seat $activeSeat kept Hukam hidden & emptied ${chosen.suit.symbol}"
                    else ->
                        "Seat $activeSeat played ${chosen.rank.label}${chosen.suit.symbol}"
                }
                if (chosen.rank.power >= Rank.KING.power || (chokdiTrump != null && chosen.suit == chokdiTrump)) {
                    val rivalAv = rivalAvatars.getOrElse(activeSeat - 1) { CharacterAvatar.BYTE }
                    triggerCharacterReact(
                        mood = ToonMood.SHOCK,
                        speech = if (returnedHidden != null) "Hukam ${returnedHidden.suit.symbol} revealed!" else "Whoa, ${chosen.rank.label}${chosen.suit.symbol}!",
                        rivalText = rivalAv.happyLine,
                        rivalSeatIndex = activeSeat,
                        rivalMood = ToonMood.HAPPY
                    )
                } else {
                    activeRivalSeat = activeSeat
                }
                activeSeat = (activeSeat + 1) % effectivePlayers
            } else {
                activeSeat = (activeSeat + 1) % effectivePlayers
            }
        }
    }

    val playerHand = hands.firstOrNull().orEmpty()
    val leadSuit = currentTrick.firstOrNull()?.card?.suit
    val legalIds = remember(playerHand, leadSuit, gameMode, playedIds, currentTrick.size) {
        if (gameMode == GameMode.BHABHI) {
            if (playedIds.isEmpty() && currentTrick.isEmpty()) {
                val aceSpade = playerHand.firstOrNull { it.suit == Suit.SPADES && it.rank == Rank.ACE }
                if (aceSpade != null) setOf(aceSpade.id) else playerHand.map { it.id }.toSet()
            } else {
                botEngine.legalTrickCards(playerHand, leadSuit).map { it.id }.toSet()
            }
        } else if (gameMode == GameMode.CHATAAY) {
            playerHand.map { it.id }.toSet()
        } else {
            botEngine.legalTrickCards(playerHand, leadSuit).map { it.id }.toSet()
        }
    }
    val chataaySelectedHandCards = remember(playerHand, selectedChataayHandIds) {
        playerHand.filter { it.id in selectedChataayHandIds }
    }
    val chataaySelectedMatCards = remember(chataayMat, selectedChataayMatIds) {
        chataayMat.filter { it.id in selectedChataayMatIds }
    }
    val chataayEval = remember(chataaySelectedHandCards, chataaySelectedMatCards) {
        ChataayEngine.evaluate(chataaySelectedHandCards, chataaySelectedMatCards)
    }

    // Partition rival seats around the table perimeter (West / North Arc / East)
    val leftRailSeat: Int? = if (isLandscape && effectivePlayers >= 4) 1 else null
    val rightRailSeat: Int? = if (isLandscape && effectivePlayers >= 4) effectivePlayers - 1 else null
    val topRimSeats: List<Int> = when {
        effectivePlayers <= 1 -> emptyList()
        !isLandscape || effectivePlayers <= 3 -> (1 until effectivePlayers).toList()
        else -> (2 until (effectivePlayers - 1)).toList()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(DeckColors.WoodHighlight, DeckColors.WoodMahogany, DeckColors.WoodDeep)
                )
            )
            .padding(if (isLandscape) 10.dp else 7.dp)
    ) {
        // Wood bezel grain & brass rail studs
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            var gx = 18f
            while (gx < w) {
                drawLine(
                    color = Color(0xFFFFE0A6).copy(alpha = 0.035f),
                    start = Offset(gx, 0f),
                    end = Offset(gx + 16f, h),
                    strokeWidth = 2f
                )
                gx += 34f
            }
            val studOffset = 10f
            listOf(
                Offset(studOffset, studOffset),
                Offset(w - studOffset, studOffset),
                Offset(studOffset, h - studOffset),
                Offset(w - studOffset, h - studOffset)
            ).forEach { c ->
                drawCircle(DeckColors.GoldDark, radius = 4.2f, center = c)
                drawCircle(DeckColors.GoldAccent, radius = 2.4f, center = c - Offset(0.6f, 0.6f))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(26.dp))
                .border(1.8.dp, DeckColors.GoldAccent.copy(alpha = 0.58f), RoundedCornerShape(26.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(DeckColors.FeltGlowCenter, Color(saveState.feltTheme.hex), DeckColors.DeepBg)
                    )
                )
        ) {
            // Felt weave texture + oval stadium gold pinstripe racetrack + lamp vignette
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height

                // Diagonal felt cloth weave
                var wx = -h
                while (wx < w + h) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.025f),
                        start = Offset(wx, 0f),
                        end = Offset(wx + h, h),
                        strokeWidth = 1.2f
                    )
                    wx += 22f
                }

                // Recessed oval card-table racetrack border
                val insetX = w * 0.065f
                val insetY = h * 0.13f
                val trackW = (w - insetX * 2f).coerceAtLeast(40f)
                val trackH = (h - insetY * 2f).coerceAtLeast(40f)
                val corner = (minOf(trackW, trackH) * 0.45f)

                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.24f),
                    topLeft = Offset(insetX - 2f, insetY - 2f),
                    size = Size(trackW + 4f, trackH + 4f),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 8f)
                )
                drawRoundRect(
                    color = DeckColors.GoldAccent.copy(alpha = 0.34f),
                    topLeft = Offset(insetX, insetY),
                    size = Size(trackW, trackH),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 2.2f)
                )
                drawRoundRect(
                    color = DeckColors.GoldAccent.copy(alpha = 0.14f),
                    topLeft = Offset(insetX + 7f, insetY + 7f),
                    size = Size((trackW - 14f).coerceAtLeast(20f), (trackH - 14f).coerceAtLeast(20f)),
                    cornerRadius = CornerRadius((corner - 6f).coerceAtLeast(8f), (corner - 6f).coerceAtLeast(8f)),
                    style = Stroke(width = 1.1f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isLandscape) 10.dp else 8.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Table HUD + Seat Switcher & Orientation Lock Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${gameMode.title} · ${if (landscapeOnly) "Landscape (${effectivePlayers}P)" else "Portrait (${if (effectivePlayers == 1) "Solo" else "2P"})"}",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            banner,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        if (isHideCutMode) {
                            listOf(true to "Hide", false to "Cut").forEach { (isHide, label) ->
                                val selected = chokdiHideMode == isHide
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier.clickable {
                                        if (chokdiHideMode != isHide) {
                                            chokdiHideMode = isHide
                                            dealEpoch += 1
                                        }
                                    }
                                ) {
                                    Text(
                                        label,
                                        color = if (selected) DeckColors.InkDark else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        if (gameMode == GameMode.CHOKDI && chokdiSatyuBy == 0 && matchComplete == null) {
                            Button(
                                onClick = {
                                    matchComplete = true
                                    triggerCharacterReact(
                                        mood = ToonMood.HAPPY,
                                        speech = "Satyu claimed! 7 straight!",
                                        rivalText = "Clean 7–0!",
                                        rivalSeatIndex = 1,
                                        rivalMood = ToonMood.SHOCK
                                    )
                                    onMatchFinished(true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text("Claim Satyu", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (gameMode.maxPlayers > gameMode.minPlayers) {
                            gameMode.allowedSeatCounts().forEach { seats ->
                                val selected = seats == effectivePlayers
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier.clickable { onSelectPlayerCount(seats) }
                                ) {
                                    Text(
                                        "${seats}P",
                                        color = if (selected) DeckColors.InkDark else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                        if (gameMode.isMultiplayer) {
                            Button(
                                onClick = onHostWifi,
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text("Host", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onJoinWifi,
                                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.65f)),
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text("Join", color = DeckColors.GoldAccent, fontSize = 10.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = { rulesOpen = true },
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text("Rules", color = DeckColors.GoldAccent, fontSize = 10.sp)
                        }
                        OutlinedButton(
                            onClick = onExitLobby,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text("Lobby", color = Color.White, fontSize = 10.sp)
                        }
                    }
                }

                // Top Rim Seats (North / Top-Left / Top-Right depending on seat count)
                if (topRimSeats.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = if (topRimSeats.size == 1) Arrangement.Center else Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        topRimSeats.forEach { seatIdx ->
                            PerimeterSeatSlot(
                                seatIndex = seatIdx,
                                gameMode = gameMode,
                                rivalAvatars = rivalAvatars,
                                activeSeat = activeSeat,
                                matchComplete = matchComplete,
                                rivalMoodOverrides = rivalMoodOverrides,
                                hands = hands,
                                chataayScores = chataayScores,
                                rivalSpeech = rivalSpeech,
                                activeRivalSeat = activeRivalSeat,
                                compactHorizontal = isLandscape && topRimSeats.size <= 2,
                                avatarSizeDp = if (effectivePlayers >= 6) 32 else 38
                            )
                        }
                    }
                }

                heldCardRule?.let { hint ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        Text(hint, color = DeckColors.GoldAccent, fontSize = 10.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                }

                // Middle Perimeter Band: Left Rail Seat + Center Oval Trick Drop Zone + Right Rail Seat
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (leftRailSeat != null) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.widthIn(min = 76.dp, max = 94.dp)
                        ) {
                            PerimeterSeatSlot(
                                seatIndex = leftRailSeat,
                                gameMode = gameMode,
                                rivalAvatars = rivalAvatars,
                                activeSeat = activeSeat,
                                matchComplete = matchComplete,
                                rivalMoodOverrides = rivalMoodOverrides,
                                hands = hands,
                                chataayScores = chataayScores,
                                rivalSpeech = rivalSpeech,
                                activeRivalSeat = activeRivalSeat,
                                compactHorizontal = false,
                                avatarSizeDp = if (effectivePlayers >= 6) 34 else 40
                            )
                        }
                    }

                    // Center Oval Table Drop Zone
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (gameMode == GameMode.CHATAAY) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Chataay Mat · Stock ${chataayStock.size} · Your Score ${chataayScores.firstOrNull() ?: 0} pts",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    chataayMat.forEach { matCard ->
                                        val isMatSel = matCard.id in selectedChataayMatIds
                                        Box(
                                            modifier = Modifier
                                                .graphicsLayer {
                                                    translationY = if (isMatSel) -10f else 0f
                                                }
                                                .border(
                                                    width = if (isMatSel) 2.dp else 0.dp,
                                                    color = if (isMatSel) DeckColors.GoldAccent else Color.Transparent,
                                                    shape = RoundedCornerShape(11.dp)
                                                )
                                                .clickable(enabled = activeSeat == 0 && matchComplete == null) {
                                                    selectedChataayMatIds = if (isMatSel) {
                                                        selectedChataayMatIds - matCard.id
                                                    } else if (selectedChataayMatIds.size < 2) {
                                                        selectedChataayMatIds + matCard.id
                                                    } else {
                                                        selectedChataayMatIds.drop(1).toSet() + matCard.id
                                                    }
                                                }
                                        ) {
                                            OriginalPlayingCardView(card = matCard, isPlayable = isMatSel, isCompactTrick = true)
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            if (activeSeat == 0 && chataayEval.valid) {
                                                applyChataayMove(
                                                    0,
                                                    chataaySelectedHandCards,
                                                    chataaySelectedMatCards,
                                                    chataayEval.label,
                                                    chataayEval.points
                                                )
                                            }
                                        },
                                        enabled = activeSeat == 0 && chataayEval.valid && matchComplete == null,
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            if (chataayEval.valid) "Claim ${chataayEval.label} (+${chataayEval.points})" else chataayEval.label,
                                            color = DeckColors.InkDark,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { if (activeSeat == 0 && matchComplete == null) applyChataayRefreshPass(0) },
                                        enabled = activeSeat == 0 && matchComplete == null,
                                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Refresh Mat & Pass", color = Color.White, fontSize = 10.sp)
                                    }
                                }
                            }
                        } else if (gameMode == GameMode.BHABHI && playerHand.isEmpty() && matchComplete == null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF064E3B).copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, DeckColors.EmeraldHighlight)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    val place = (bhabhiOutOrder.indexOf(0) + 1).coerceAtLeast(1)
                                    Text(
                                        "Safe (#$place)! Spectating remaining players...",
                                        color = DeckColors.EmeraldHighlight,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Button(
                                        onClick = {
                                            val remaining = hands.indices.filter { hands[it].isNotEmpty() }
                                            val loser = remaining.maxByOrNull { hands[it].size } ?: 1
                                            bhabhiLoserSeat = loser
                                            val won = loser != 0
                                            matchComplete = won
                                            triggerCharacterReact(if (won) ToonMood.HAPPY else ToonMood.SHOCK, "Seat $loser is Bhabhi!")
                                            onMatchFinished(won)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("⚡ Fast-Forward Remaining", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else if (waitingHidePick) {
                            val first5 = playerHand.take(5)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    "First 5 cards are face-down. Tap 1 blindly to hide as Hukam — nobody knows what is hidden!",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    first5.forEach { hiddenCandidate ->
                                        Box(
                                            modifier = Modifier.clickable {
                                                hiddenCardSetup = hiddenCandidate
                                                hands = hands.mapIndexed { idx, h ->
                                                    if (idx == 0) h - hiddenCandidate else h
                                                }
                                                waitingHidePick = false
                                                banner = "Hukam hidden blindly face-down! Nobody knows the suit until cut."
                                                triggerCharacterReact(ToonMood.THINK, "Hidden Hukam locked blindly!")
                                            }
                                        ) {
                                            FaceDownCardView()
                                        }
                                    }
                                }
                            }
                        } else if (currentTrick.isEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        FaceDownCardView(isSmall = true)
                                        Text("Hidden Hukam", color = DeckColors.GoldAccent, fontSize = 9.sp)
                                    }
                                }
                                Text(
                                    if (activeSeat == 0) "Your lead · Tap or Slide Up card" else "Waiting for Seat $activeSeat...",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 12.sp
                                )
                            }
                        } else {
                            val playerVoidInLead =
                                isHideCutMode &&
                                chokdiHideMode &&
                                chokdiTrump == null &&
                                activeSeat == 0 &&
                                leadSuit != null &&
                                playerHand.none { it.suit == leadSuit } &&
                                hiddenCardSetup != null
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (playerVoidInLead) {
                                    if (hideRevealOwnerSeat == null || hideRevealOwnerSeat == 0) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = {
                                                    val revealed = hiddenCardSetup!!
                                                    hideRevealOwnerSeat = 0
                                                    chokdiTrump = revealed.suit
                                                    hiddenCardSetup = null
                                                    hands = hands.mapIndexed { idx, h -> if (idx == 0) h + revealed else h }
                                                    banner = "Hidden Hukam revealed: ${revealed.rank.label}${revealed.suit.symbol}!"
                                                    triggerCharacterReact(ToonMood.HAPPY, "Hukam ${revealed.suit.symbol} revealed!")
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("Reveal Hukam", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text(
                                                "or discard another color",
                                                color = Color.White.copy(alpha = 0.78f),
                                                fontSize = 10.sp
                                            )
                                        }
                                    } else {
                                        Text(
                                            "Seat $hideRevealOwnerSeat holds reveal permission — discard any suit.",
                                            color = DeckColors.GoldAccent,
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                // Compass-aligned trick pile centered inside the oval
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)
                                        ) {
                                            FaceDownCardView(isSmall = true)
                                            Text("Hukam", color = DeckColors.GoldAccent, fontSize = 8.5.sp)
                                        }
                                    }

                                    // Staggered compass cards: positioned toward the seat that played them
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(if (currentTrick.size >= 4) (-4).dp else 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        currentTrick.forEachIndexed { idx, play ->
                                            val seatPosOffsetY = when {
                                                play.seatIndex == 0 -> 10.dp
                                                play.seatIndex == leftRailSeat || play.seatIndex == rightRailSeat -> 0.dp
                                                play.seatIndex in topRimSeats -> (-10).dp
                                                else -> if (idx % 2 == 0) (-4).dp else 4.dp
                                            }
                                            val tiltDeg = when {
                                                play.seatIndex == 0 -> -2.5f
                                                play.seatIndex == leftRailSeat -> -6.5f
                                                play.seatIndex == rightRailSeat -> 6.5f
                                                else -> ((idx - (currentTrick.size - 1) / 2f) * 3.5f).coerceIn(-6f, 6f)
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .offset(y = seatPosOffsetY)
                                                    .rotate(tiltDeg)
                                            ) {
                                                OriginalPlayingCardView(
                                                    card = play.card,
                                                    isPlayable = true,
                                                    isCompactTrick = isLandscape
                                                )
                                                Text(
                                                    text = if (play.seatIndex == 0) "You" else rivalAvatars.getOrElse(play.seatIndex - 1) { CharacterAvatar.FELIX }.displayName.substringBefore(" "),
                                                    color = Color.White.copy(alpha = 0.78f),
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (rightRailSeat != null) {
                        Box(
                            contentAlignment = Alignment.CenterEnd,
                            modifier = Modifier.widthIn(min = 76.dp, max = 94.dp)
                        ) {
                            PerimeterSeatSlot(
                                seatIndex = rightRailSeat,
                                gameMode = gameMode,
                                rivalAvatars = rivalAvatars,
                                activeSeat = activeSeat,
                                matchComplete = matchComplete,
                                rivalMoodOverrides = rivalMoodOverrides,
                                hands = hands,
                                chataayScores = chataayScores,
                                rivalSpeech = rivalSpeech,
                                activeRivalSeat = activeRivalSeat,
                                compactHorizontal = false,
                                avatarSizeDp = if (effectivePlayers >= 6) 34 else 40
                            )
                        }
                    }
                }

                // Bottom Region: Sleek Compact Bottom-Left Player Rail Dock + Wide Curved Hand Fan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact non-crowding Bottom-Left Player Medallion (with floating speech toast)
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier.width(if (isLandscape) 88.dp else 72.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DeckColors.IvoryCard.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, DeckColors.GoldAccent),
                                shadowElevation = 4.dp
                            ) {
                                Text(
                                    playerSpeech,
                                    color = DeckColors.InkDark,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    lineHeight = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            ToonCharacterHead(
                                avatar = playerAvatar,
                                mood = playerMood,
                                isTurn = activeSeat == 0 && matchComplete == null,
                                accentColor = Color(playerAvatar.accentHex),
                                size = if (isLandscape) 42.dp else 36.dp
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (activeSeat == 0 && matchComplete == null) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.6f),
                                border = BorderStroke(0.8.dp, DeckColors.GoldAccent.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    saveState.playerName,
                                    color = if (activeSeat == 0 && matchComplete == null) DeckColors.InkDark else DeckColors.GoldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }

                    // Player Hand Column (Game-Aware Arrange Toolbar + Wide Arched Card Fan)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (!waitingHidePick) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${playerHand.size} cards · ${if (activeSeat == 0) "Your Turn" else "Seat $activeSeat"}",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    availableArrangeStyles.forEachIndexed { idx, style ->
                                        val isCurrent = idx == (arrangeStyleIdx % availableArrangeStyles.size)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isCurrent) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.48f),
                                            border = BorderStroke(
                                                1.dp,
                                                DeckColors.GoldAccent.copy(alpha = if (isCurrent) 0.9f else 0.45f)
                                            ),
                                            modifier = Modifier.clickable {
                                                arrangeStyleIdx = idx
                                                val (sortedHand, msg) = CardArrangeEngine.arrange(
                                                    hand = playerHand,
                                                    style = style,
                                                    mode = gameMode
                                                )
                                                hands = hands.mapIndexed { seat, h -> if (seat == 0) sortedHand else h }
                                                banner = msg
                                                if (saveState.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                triggerCharacterReact(ToonMood.THINK, style.bannerNote)
                                            }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Sort,
                                                    contentDescription = null,
                                                    tint = if (isCurrent) DeckColors.InkDark else DeckColors.GoldAccent,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = style.buttonLabel,
                                                    color = if (isCurrent) DeckColors.InkDark else DeckColors.GoldAccent,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Player Hand Fan with Arched Fan Curve, Touch, Slide-Up, and Touch-and-Hold
                        if (waitingHidePick) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Pick 1 of the 5 face-down cards above first to lock Hidden Hukam.",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 11.sp
                                )
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy((-14).dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                itemsIndexed(playerHand, key = { idx, c -> "${c.id}-$idx" }) { idx, card ->
                                    val isChataaySelected = gameMode == GameMode.CHATAAY && card.id in selectedChataayHandIds
                                    val canPlay = activeSeat == 0 && matchComplete == null && (
                                        gameMode == GameMode.CHATAAY ||
                                        (gameMode == GameMode.BHABHI && card.id in legalIds) ||
                                        (currentTrick.size < effectivePlayers && card.id in legalIds)
                                    )
                                    val mid = (playerHand.size - 1) / 2f
                                    val fanTilt = ((idx - mid) * 0.9f).coerceIn(-5.5f, 5.5f)
                                    val playAction = {
                                        if (gameMode == GameMode.CHATAAY) {
                                            if (activeSeat == 0 && matchComplete == null) {
                                                if (saveState.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                selectedChataayHandIds = if (isChataaySelected) {
                                                    selectedChataayHandIds - card.id
                                                } else if (selectedChataayHandIds.size < 2) {
                                                    selectedChataayHandIds + card.id
                                                } else {
                                                    selectedChataayHandIds.drop(1).toSet() + card.id
                                                }
                                            }
                                        } else if (gameMode == GameMode.BHABHI) {
                                            if (canPlay) {
                                                if (saveState.hapticsEnabled) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                heldCardRule = null
                                                applyBhabhiPlay(0, card)
                                            } else {
                                                triggerCharacterReact(ToonMood.SHOCK, "Must follow ${leadSuit?.symbol ?: "♠A"}!")
                                            }
                                        } else if (canPlay) {
                                            if (saveState.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            heldCardRule = null
                                            val isPlayerVoidCut = isHideCutMode && chokdiTrump == null && leadSuit != null && card.suit != leadSuit
                                            if (isPlayerVoidCut) {
                                                if (!chokdiHideMode) {
                                                    chokdiTrump = card.suit
                                                } else if (hideRevealOwnerSeat == null) {
                                                    hideRevealOwnerSeat = 0
                                                }
                                            }
                                            val isClosingTrick = currentTrick.size + 1 >= effectivePlayers
                                            var nextSeat0 = playerHand - card
                                            if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null && isClosingTrick && nextSeat0.isEmpty()) {
                                                val revealed = hiddenCardSetup!!
                                                chokdiTrump = revealed.suit
                                                nextSeat0 = listOf(revealed)
                                                hiddenCardSetup = null
                                            }
                                            hands = hands.mapIndexed { seat, h -> if (seat == 0) nextSeat0 else h }
                                            currentTrick = currentTrick + TrickPlay(0, card)
                                            playedIds = playedIds + card.id
                                            triggerCharacterReact(
                                                if (card.rank.power >= Rank.KING.power) ToonMood.HAPPY else ToonMood.THINK,
                                                "Played ${card.rank.label}${card.suit.symbol}."
                                            )
                                            activeSeat = if (effectivePlayers <= 1) 0 else 1
                                        } else {
                                            triggerCharacterReact(ToonMood.SHOCK, "Must follow ${leadSuit?.symbol ?: "turn"}!")
                                        }
                                    }
                                    GesturePlayingCard(
                                        index = idx,
                                        fanRotation = fanTilt,
                                        card = card,
                                        isPlayable = if (gameMode == GameMode.CHATAAY) isChataaySelected || canPlay else canPlay,
                                        onTap = playAction,
                                        onSlideUp = playAction,
                                        onLongHold = {
                                            if (saveState.hapticsEnabled) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            val trumpNote = when {
                                                isHideCutMode && chokdiTrump == null -> "Hukam: Hidden"
                                                card.suit == trumpSuit -> "Trump (${trumpSuit.symbol})"
                                                else -> "Standard Suit"
                                            }
                                            val legalNote = if (canPlay) "Legal to play" else "Locked: follow led suit"
                                            heldCardRule = "${card.rank.label}${card.suit.symbol} · $trumpNote · $legalNote"
                                            triggerCharacterReact(ToonMood.THINK, "Inspecting ${card.rank.label}${card.suit.symbol}...")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (rulesOpen) {
                val guide = gameMode.ruleInfo()
                AlertDialog(
                    onDismissRequest = { rulesOpen = false },
                    title = { Text("${gameMode.title} · Rules & Info") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "${gameMode.orientationTag(requestedPlayers)} · ${gameMode.subtitle}",
                                color = DeckColors.GoldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "From: ${guide.origin}",
                                color = DeckColors.EmeraldHighlight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(guide.goal, fontSize = 12.sp)
                            Text("Deck & Scoring: ${guide.deckAndScoring}", fontSize = 11.sp)
                            guide.rules.forEachIndexed { idx, r ->
                                Text("${idx + 1}. $r", fontSize = 11.sp)
                            }
                            Text("Controls: ${guide.touchHint}", fontSize = 11.sp)
                        }
                    },
                    confirmButton = {
                        Button(onClick = { rulesOpen = false }) { Text("Back to Table") }
                    }
                )
            }

            matchComplete?.let { won ->
                val yourTeamTotal = (0 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                val oppTeamTotal = (1 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                val dialogTitle = when {
                    gameMode == GameMode.CHATAAY -> if (won) "Chataay Victory!" else "Chataay Complete"
                    gameMode == GameMode.BHABHI -> if (won) "Safe! Escaped Bhabhi" else "Caught as Bhabhi!"
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 0 -> "Baavanyu! ($cardsPerPlayer–0 Sweep)"
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 1 -> "Rival Baavanyu!"
                    gameMode == GameMode.CHOKDI && chokdiSatyuBy == 0 -> "Satyu Victory! (7–0)"
                    gameMode == GameMode.CHOKDI && chokdiSatyuBy == 1 -> "Rival Satyu (0–7)"
                    won -> "Match Victory"
                    else -> "Match Complete"
                }
                val dialogBody = when (gameMode) {
                    GameMode.CHATAAY -> chataayScores.mapIndexed { i, sc -> if (i == 0) "You: $sc pts" else "Seat $i: $sc pts" }.joinToString(" · ")
                    GameMode.BHABHI -> "Seat ${bhabhiLoserSeat ?: 0} was left holding the final cards as Bhabhi!"
                    GameMode.CHOKDI -> "Team tricks: $yourTeamTotal · Rivals: $oppTeamTotal / $cardsPerPlayer"
                    else -> "Tricks won by you: ${tricksWon.firstOrNull() ?: 0} / $cardsPerPlayer"
                }
                AlertDialog(
                    onDismissRequest = onExitLobby,
                    title = { Text(dialogTitle) },
                    text = { Text(dialogBody) },
                    confirmButton = {
                        Button(onClick = { dealEpoch += 1 }) { Text("Play Again") }
                    },
                    dismissButton = {
                        TextButton(onClick = onExitLobby) { Text("Back to Lobby") }
                    }
                )
            }
        }
    }
}

@Composable
private fun PerimeterSeatSlot(
    seatIndex: Int,
    gameMode: GameMode,
    rivalAvatars: List<CharacterAvatar>,
    activeSeat: Int,
    matchComplete: Boolean?,
    rivalMoodOverrides: Map<Int, ToonMood>,
    hands: List<List<PlayingCard>>,
    chataayScores: List<Int>,
    rivalSpeech: String?,
    activeRivalSeat: Int,
    compactHorizontal: Boolean,
    avatarSizeDp: Int
) {
    val rivalAvatar = rivalAvatars.getOrElse(seatIndex - 1) { CharacterAvatar.FELIX }
    val isSeatTurn = activeSeat == seatIndex && matchComplete == null
    val resolvedRivalMood = rivalMoodOverrides[seatIndex]
        ?: if (isSeatTurn) ToonMood.THINK else ToonMood.IDLE
    val cardCount = hands.getOrNull(seatIndex)?.size ?: 0
    val statText = when {
        gameMode == GameMode.CHATAAY -> "${chataayScores.getOrElse(seatIndex) { 0 }} pts"
        gameMode == GameMode.BHABHI && cardCount == 0 -> "Safe ✓"
        else -> "${cardCount}c"
    }
    val speechText = if (rivalSpeech != null && activeRivalSeat == seatIndex) rivalSpeech else null
    RivalSeatPod(
        avatar = rivalAvatar,
        displayName = rivalAvatar.displayName,
        statLabel = statText,
        cardCount = cardCount,
        mood = resolvedRivalMood,
        isTurn = isSeatTurn,
        speech = speechText,
        avatarSize = avatarSizeDp.dp,
        compactHorizontal = compactHorizontal
    )
}

@Composable
private fun GesturePlayingCard(
    index: Int,
    fanRotation: Float = 0f,
    card: PlayingCard,
    isPlayable: Boolean,
    onTap: () -> Unit,
    onSlideUp: () -> Unit,
    onLongHold: () -> Unit
) {
    val dealOffsetY = remember(card.id) { Animatable(-180f) }
    val alpha = remember(card.id) { Animatable(0f) }
    var dragY by remember(card.id) { mutableFloatStateOf(0f) }

    LaunchedEffect(card.id) {
        delay(index * 24L)
        alpha.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
        dealOffsetY.animateTo(
            0f,
            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
        )
    }

    val arcLift = kotlin.math.abs(fanRotation) * 1.1f

    Box(
        modifier = Modifier
            .graphicsLayer {
                translationY = dealOffsetY.value + dragY + arcLift + if (isPlayable) -11f else 0f
                rotationZ = if (dragY < -10f) 0f else fanRotation
                this.alpha = alpha.value * if (isPlayable) 1f else 0.58f
            }
            .pointerInput(card.id, isPlayable) {
                detectTapGestures(
                    onTap = { if (isPlayable) onTap() },
                    onLongPress = { onLongHold() }
                )
            }
            .pointerInput(card.id, isPlayable) {
                if (!isPlayable) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragY < -85f) onSlideUp()
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragY = (dragY + dragAmount).coerceIn(-160f, 24f)
                    }
                )
            }
    ) {
        OriginalPlayingCardView(card = card, isPlayable = isPlayable)
    }
}

@Composable
private fun CourtCardCanvas(
    rank: Rank,
    suitSymbol: String,
    suitColor: Color,
    isRed: Boolean
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val tunicColor = if (isRed) Color(0xFFB91C1C) else Color(0xFF1E3A8A)
            val gold = Color(0xFFD4A843)
            val goldHi = Color(0xFFFDE68A)

            // Subtle royal diagonal sash background
            val sashPath = Path().apply {
                moveTo(0f, h * 0.68f)
                lineTo(w, h * 0.24f)
                lineTo(w, h * 0.42f)
                lineTo(0f, h * 0.86f)
                close()
            }
            drawPath(sashPath, tunicColor.copy(alpha = 0.14f))

            // Corner filigree ticks inside court frame
            val tick = 5f
            drawLine(gold, Offset(2f, 2f), Offset(2f + tick, 2f), strokeWidth = 1.4f)
            drawLine(gold, Offset(2f, 2f), Offset(2f, 2f + tick), strokeWidth = 1.4f)
            drawLine(gold, Offset(w - 2f, h - 2f), Offset(w - 2f - tick, h - 2f), strokeWidth = 1.4f)
            drawLine(gold, Offset(w - 2f, h - 2f), Offset(w - 2f, h - 2f - tick), strokeWidth = 1.4f)

            // Top Royal Emblem (King Crown / Queen Tiara / Jack Crest)
            when (rank) {
                Rank.KING -> {
                    val crown = Path().apply {
                        moveTo(w * 0.22f, h * 0.30f)
                        lineTo(w * 0.25f, h * 0.14f)
                        lineTo(w * 0.38f, h * 0.22f)
                        lineTo(w * 0.50f, h * 0.10f)
                        lineTo(w * 0.62f, h * 0.22f)
                        lineTo(w * 0.75f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.30f)
                        close()
                    }
                    drawPath(crown, gold)
                    drawPath(crown, suitColor.copy(alpha = 0.75f), style = Stroke(1.3f, join = StrokeJoin.Round))
                    drawCircle(suitColor, radius = 2.4f, center = Offset(w * 0.50f, h * 0.10f))
                    drawCircle(goldHi, radius = 2.0f, center = Offset(w * 0.50f, h * 0.23f))
                }
                Rank.QUEEN -> {
                    val tiara = Path().apply {
                        moveTo(w * 0.24f, h * 0.29f)
                        lineTo(w * 0.30f, h * 0.17f)
                        lineTo(w * 0.42f, h * 0.22f)
                        lineTo(w * 0.50f, h * 0.11f)
                        lineTo(w * 0.58f, h * 0.22f)
                        lineTo(w * 0.70f, h * 0.17f)
                        lineTo(w * 0.76f, h * 0.29f)
                        close()
                    }
                    drawPath(tiara, goldHi)
                    drawPath(tiara, suitColor.copy(alpha = 0.7f), style = Stroke(1.2f, join = StrokeJoin.Round))
                    drawCircle(tunicColor, radius = 2.2f, center = Offset(w * 0.50f, h * 0.11f))
                    drawCircle(tunicColor, radius = 1.7f, center = Offset(w * 0.30f, h * 0.17f))
                    drawCircle(tunicColor, radius = 1.7f, center = Offset(w * 0.70f, h * 0.17f))
                }
                else -> {
                    // Jack heraldic shield & plume
                    val shield = Path().apply {
                        moveTo(w * 0.32f, h * 0.13f)
                        lineTo(w * 0.68f, h * 0.13f)
                        lineTo(w * 0.65f, h * 0.25f)
                        lineTo(w * 0.50f, h * 0.31f)
                        lineTo(w * 0.35f, h * 0.25f)
                        close()
                    }
                    drawPath(shield, tunicColor.copy(alpha = 0.85f))
                    drawPath(shield, gold, style = Stroke(1.5f, join = StrokeJoin.Round))
                }
            }

            // Inverted bottom filigree diamond emblem
            val bDiam = Path().apply {
                moveTo(w * 0.50f, h * 0.71f)
                lineTo(w * 0.64f, h * 0.80f)
                lineTo(w * 0.50f, h * 0.89f)
                lineTo(w * 0.36f, h * 0.80f)
                close()
            }
            drawPath(bDiam, gold.copy(alpha = 0.82f))
            drawPath(bDiam, suitColor.copy(alpha = 0.6f), style = Stroke(1.1f))
        }

        Surface(
            shape = RoundedCornerShape(5.dp),
            color = Color.White.copy(alpha = 0.82f),
            border = BorderStroke(0.8.dp, DeckColors.GoldDark.copy(alpha = 0.55f))
        ) {
            Text(
                text = "${rank.label}$suitSymbol",
                color = suitColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
internal fun OriginalPlayingCardView(
    card: PlayingCard,
    isPlayable: Boolean,
    isCompactTrick: Boolean = false
) {
    val suitColor = if (card.suit.isRed) DeckColors.SuitRed else Color(0xFF0F172A)
    val cardW = if (isCompactTrick) 58.dp else 74.dp
    val cardH = if (isCompactTrick) 88.dp else 112.dp
    val innerH = if (isCompactTrick) 85.dp else 108.dp

    Box(modifier = Modifier.size(width = cardW, height = cardH)) {
        // 3D cardstock bottom thickness edge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 3.5.dp)
                .background(DeckColors.CardBevelEdge, RoundedCornerShape(10.dp))
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = DeckColors.IvoryCard,
            border = BorderStroke(
                if (isPlayable) 1.5.dp else 1.dp,
                if (isPlayable) DeckColors.GoldAccent else Color(0xFFCBD5E1)
            ),
            shadowElevation = if (isPlayable) 10.dp else 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(innerH)
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.72f),
                                Color.Transparent,
                                Color(0xFFD6CBB4).copy(alpha = 0.24f)
                            )
                        )
                    )
                    .padding(horizontal = if (isCompactTrick) 3.dp else 4.dp, vertical = 3.dp)
            ) {
                // High-contrast Jumbo Top-Left Index (clear in overlapped hand peel strip)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(
                        card.rank.label,
                        color = suitColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isCompactTrick) 12.sp else 14.sp,
                        lineHeight = if (isCompactTrick) 12.sp else 14.sp
                    )
                    Text(
                        card.suit.symbol,
                        color = suitColor,
                        fontSize = if (isCompactTrick) 10.sp else 11.5.sp,
                        lineHeight = if (isCompactTrick) 10.sp else 11.5.sp
                    )
                }

                // Inner gold-accented center window
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (isCompactTrick) 11.dp else 15.dp,
                            vertical = if (isCompactTrick) 9.dp else 11.dp
                        )
                        .border(
                            0.9.dp,
                            DeckColors.GoldDark.copy(alpha = if (card.rank == Rank.ACE || card.rank.power >= Rank.JACK.power) 0.55f else 0.30f),
                            RoundedCornerShape(5.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when (card.rank) {
                        Rank.ACE -> {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val r = minOf(size.width, size.height) * 0.40f
                                    drawCircle(
                                        color = DeckColors.GoldDark.copy(alpha = 0.32f),
                                        radius = r,
                                        style = Stroke(1.6f)
                                    )
                                    drawCircle(
                                        color = suitColor.copy(alpha = 0.14f),
                                        radius = r * 0.78f
                                    )
                                }
                                Text(
                                    card.suit.symbol,
                                    color = suitColor,
                                    fontSize = if (isCompactTrick) 23.sp else 30.sp
                                )
                            }
                        }
                        Rank.JACK, Rank.QUEEN, Rank.KING -> {
                            if (isCompactTrick) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("♛", color = DeckColors.GoldDark, fontSize = 12.sp)
                                    Text(
                                        "${card.rank.label}${card.suit.symbol}",
                                        color = suitColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                }
                            } else {
                                CourtCardCanvas(
                                    rank = card.rank,
                                    suitSymbol = card.suit.symbol,
                                    suitColor = suitColor,
                                    isRed = card.suit.isRed
                                )
                            }
                        }
                        else -> ComposePipGrid(
                            rank = card.rank,
                            symbol = card.suit.symbol,
                            color = suitColor,
                            isCompactTrick = isCompactTrick
                        )
                    }
                }

                // Bottom-Right Inverted Index
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.BottomEnd).rotate(180f)
                ) {
                    Text(
                        card.rank.label,
                        color = suitColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isCompactTrick) 12.sp else 14.sp,
                        lineHeight = if (isCompactTrick) 12.sp else 14.sp
                    )
                    Text(
                        card.suit.symbol,
                        color = suitColor,
                        fontSize = if (isCompactTrick) 10.sp else 11.5.sp,
                        lineHeight = if (isCompactTrick) 10.sp else 11.5.sp
                    )
                }
            }
        }
    }
}

@Composable
internal fun FaceDownCardView(isSmall: Boolean = false) {
    val w = if (isSmall) 48.dp else 64.dp
    val h = if (isSmall) 70.dp else 94.dp
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0B462B),
        border = BorderStroke(1.5.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
        shadowElevation = 6.dp,
        modifier = Modifier.size(width = w, height = h)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.65f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = size.width
                val ch = size.height
                val goldLine = DeckColors.GoldAccent.copy(alpha = 0.30f)
                val step = 12f
                var i = -ch
                while (i < cw + ch) {
                    drawLine(goldLine, Offset(i, 0f), Offset(i + ch, ch), strokeWidth = 1f)
                    drawLine(goldLine, Offset(i + ch, 0f), Offset(i, ch), strokeWidth = 1f)
                    i += step
                }
                drawCircle(
                    color = Color(0xFF062C1B),
                    radius = minOf(cw, ch) * 0.25f
                )
                drawCircle(
                    color = DeckColors.GoldAccent.copy(alpha = 0.8f),
                    radius = minOf(cw, ch) * 0.25f,
                    style = Stroke(1.4f)
                )
            }
            Text(
                "♠",
                color = DeckColors.GoldAccent,
                fontSize = if (isSmall) 13.sp else 17.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun suitCountForRank(rank: Rank): Int = when (rank) {
    Rank.TWO -> 2
    Rank.THREE -> 3
    Rank.FOUR -> 4
    Rank.FIVE -> 5
    Rank.SIX -> 6
    Rank.SEVEN -> 7
    Rank.EIGHT -> 8
    Rank.NINE -> 9
    Rank.TEN -> 10
    else -> 1
}

private fun pipCoordinates(count: Int): List<Triple<Float, Float, Boolean>> = when (count) {
    2 -> listOf(Triple(0.5f, 0.2f, false), Triple(0.5f, 0.8f, true))
    3 -> listOf(Triple(0.5f, 0.18f, false), Triple(0.5f, 0.5f, false), Triple(0.5f, 0.82f, true))
    4 -> listOf(
        Triple(0.28f, 0.2f, false), Triple(0.72f, 0.2f, false),
        Triple(0.28f, 0.8f, true), Triple(0.72f, 0.8f, true)
    )
    5 -> listOf(
        Triple(0.28f, 0.2f, false), Triple(0.72f, 0.2f, false),
        Triple(0.5f, 0.5f, false),
        Triple(0.28f, 0.8f, true), Triple(0.72f, 0.8f, true)
    )
    6 -> listOf(
        Triple(0.28f, 0.18f, false), Triple(0.72f, 0.18f, false),
        Triple(0.28f, 0.5f, false), Triple(0.72f, 0.5f, false),
        Triple(0.28f, 0.82f, true), Triple(0.72f, 0.82f, true)
    )
    7 -> listOf(
        Triple(0.28f, 0.18f, false), Triple(0.72f, 0.18f, false),
        Triple(0.5f, 0.34f, false),
        Triple(0.28f, 0.5f, false), Triple(0.72f, 0.5f, false),
        Triple(0.28f, 0.82f, true), Triple(0.72f, 0.82f, true)
    )
    8 -> listOf(
        Triple(0.28f, 0.18f, false), Triple(0.72f, 0.18f, false),
        Triple(0.5f, 0.34f, false),
        Triple(0.28f, 0.5f, false), Triple(0.72f, 0.5f, false),
        Triple(0.5f, 0.66f, true),
        Triple(0.28f, 0.82f, true), Triple(0.72f, 0.82f, true)
    )
    9 -> listOf(
        Triple(0.28f, 0.16f, false), Triple(0.72f, 0.16f, false),
        Triple(0.28f, 0.38f, false), Triple(0.72f, 0.38f, false),
        Triple(0.5f, 0.5f, false),
        Triple(0.28f, 0.62f, true), Triple(0.72f, 0.62f, true),
        Triple(0.28f, 0.84f, true), Triple(0.72f, 0.84f, true)
    )
    10 -> listOf(
        Triple(0.28f, 0.16f, false), Triple(0.72f, 0.16f, false),
        Triple(0.5f, 0.27f, false),
        Triple(0.28f, 0.38f, false), Triple(0.72f, 0.38f, false),
        Triple(0.28f, 0.62f, true), Triple(0.72f, 0.62f, true),
        Triple(0.5f, 0.73f, true),
        Triple(0.28f, 0.84f, true), Triple(0.72f, 0.84f, true)
    )
    else -> listOf(Triple(0.5f, 0.5f, false))
}

@Composable
private fun ComposePipGrid(
    rank: Rank,
    symbol: String,
    color: Color,
    isCompactTrick: Boolean = false
) {
    val count = suitCountForRank(rank)
    val coords = pipCoordinates(count)
    val pipBox = if (isCompactTrick) 11.dp else 14.dp
    val halfBox = if (isCompactTrick) 5.5.dp else 7.dp
    val fontSizeSp = when {
        isCompactTrick && count <= 5 -> 9.sp
        isCompactTrick -> 7.5.sp
        count <= 5 -> 12.sp
        else -> 10.sp
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(2.dp)) {
        val w = maxWidth
        val h = maxHeight
        coords.forEach { (xf, yf, inverted) ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = (w * xf) - halfBox, y = (h * yf) - halfBox)
                    .size(pipBox)
            ) {
                Text(
                    text = symbol,
                    color = color,
                    fontSize = fontSizeSp,
                    lineHeight = fontSizeSp,
                    modifier = if (inverted) Modifier.rotate(180f) else Modifier
                )
            }
        }
    }
}
