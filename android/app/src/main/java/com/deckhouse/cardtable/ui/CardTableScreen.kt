package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.CardSoundEngine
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
    if (gameMode == GameMode.CHATAI_GRID) {
        ChataiGridPanel(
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
    if (gameMode.isTrickVariantMode()) {
        TrickVariantsPanel(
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
    if (gameMode.isRummySheddingMode()) {
        RummySheddingPanel(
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
    if (gameMode.isCasinoSolitaireMode()) {
        CasinoSolitairePanel(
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
    if (gameMode.isPartyReflexMode()) {
        PartyReflexPanel(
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
    val totalMindiTens = if (effectivePlayers >= 6) 8 else 4

    var chokdiHideMode by remember(gameMode) { mutableStateOf(true) }
    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val juice = rememberTableJuiceController()
    val flightCardW = if (isLandscape) 38f else 50f
    LaunchedEffect(gameMode, effectivePlayers, dealEpoch) {
        cardFlights.clear()
        juice.clear()
    }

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
    var chataayLastClaim by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<Triple<String, List<PlayingCard>, String>?>(null)
    }

    var bhabhiTrickSeats by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf((0 until effectivePlayers).toList())
    }
    var bhabhiOutOrder by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<List<Int>>(emptyList())
    }
    var bhabhiLoserSeat by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<Int?>(null)
    }
    var bhabhiPending by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<PendingBhabhiResolution?>(null)
    }
    var trickHoldWinSeat by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf<Int?>(null)
    }

    var currentTrick by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<TrickPlay>>(emptyList()) }
    var tricksWon by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers) { 0 }) }
    var yourTeamTens by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var oppTeamTens by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var bhabhiClearedCount by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var bhabhiClearedIds by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<String>>(emptySet()) }
    var knownVoidSuits by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Map<Int, Set<Suit>>>(emptyMap()) }
    var playedIds by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<String>>(emptySet()) }
    var activeSeat by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(initialBhabhiLeader) }
    var chokdiTrump by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Suit?>(null) }
    var revealedHukamCard by remember(gameMode, effectivePlayers, dealEpoch, chokdiHideMode) { mutableStateOf<PlayingCard?>(null) }
    var hukamRevealBanner by remember(gameMode, effectivePlayers, dealEpoch, chokdiHideMode) {
        mutableStateOf<Triple<PlayingCard, String, Boolean>?>(null)
    }
    LaunchedEffect(currentTrick.size) {
        if (currentTrick.isNotEmpty()) {
            CardSoundEngine.playCardSnap(saveState.soundEnabled)
        }
    }
    LaunchedEffect(hukamRevealBanner) {
        if (hukamRevealBanner != null) {
            CardSoundEngine.playTrumpChime(saveState.soundEnabled)
            delay(2300L)
            hukamRevealBanner = null
        }
    }
    var banner by remember(gameMode, effectivePlayers, dealEpoch) {
        val modeNote = when {
            gameMode == GameMode.CHOKDI || gameMode == GameMode.MINDI ->
                if (chokdiHideMode) {
                    if (effectivePlayers >= 6) "Hide Mode · 2nd identical card big" else "Hide Mode · Pick 1 blind Hukam"
                } else {
                    "Cut Mode · First void sets Hukam"
                }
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
    var pendingMatchWin by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Boolean?>(null) }
    var matchComplete by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Boolean?>(null) }
    var suppressNextOutcomeSound by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(false) }
    LaunchedEffect(matchComplete) {
        val won = matchComplete ?: return@LaunchedEffect
        if (!suppressNextOutcomeSound) CardSoundEngine.playMatchOutcome(saveState.soundEnabled, won)
        suppressNextOutcomeSound = false
    }
    LaunchedEffect(pendingMatchWin, dealEpoch) {
        val won = pendingMatchWin ?: return@LaunchedEffect
        delay(540L)
        matchComplete = won
    }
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
    var playerSpeech by remember(gameMode, effectivePlayers, playerAvatar) { mutableStateOf<String?>(null) }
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
        playerSpeech = speech ?: if (mood == ToonMood.IDLE) null else mood.lineFor(playerAvatar)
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
        playerSpeech = null
        rivalSpeech = null
        rivalMoodOverrides = emptyMap()
    }

    // Automatic turn hesitation trigger (if player pauses > 3.4s on their turn)
    LaunchedEffect(activeSeat, matchComplete, reactEpoch) {
        if (matchComplete != null || activeSeat != 0) return@LaunchedEffect
        delay(4200)
        playerMood = ToonMood.THINK
        playerSpeech = "Your move"
    }

    val isHideCutMode = gameMode == GameMode.CHOKDI || gameMode == GameMode.MINDI
    val trumpSuit = if (isHideCutMode) (chokdiTrump ?: Suit.SPADES) else Suit.SPADES
    val secondCardBig = isHideCutMode && effectivePlayers >= 6
    val rivalAvatars = remember(playerAvatar, gameMode) { prioritizedRivals(playerAvatar, gameMode) }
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

    fun seatDisplayLabel(seat: Int): String = if (seat == 0) {
        saveState.playerName.substringBefore(" ")
    } else {
        rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.BYTE }.displayName.substringBefore(" ")
    }

    fun applyBhabhiPlay(seat: Int, chosen: PlayingCard) {
        if (bhabhiPending != null || matchComplete != null) return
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
            val playedOnlyHands = nextHands
            val leadPlays = nextTrick.filter { it.card.suit == lead }
            val victimSeat = leadPlays.maxByOrNull { it.card.rank.power }?.seatIndex ?: nextTrick.first().seatIndex
            val pickupCards = nextTrick.map { it.card }
            val pickupSuits = pickupCards.map { it.suit }.toSet()
            val updatedVoids = knownVoidSuits.toMutableMap()
            updatedVoids[seat] = updatedVoids[seat].orEmpty() + lead
            updatedVoids[victimSeat] = updatedVoids[victimSeat].orEmpty() - pickupSuits
            knownVoidSuits = updatedVoids
            nextHands = nextHands.mapIndexed { idx, h -> if (idx == victimSeat) h + pickupCards else h }
            nextOutOrder = nextOutOrder.filter { it != victimSeat }
            // Keep cards on table out of victim's count until the sweep animation delivers them
            hands = playedOnlyHands
            playedIds = nextPlayedIds
            currentTrick = nextTrick
            val activeList = nextHands.indices.filter { nextHands[it].isNotEmpty() }
            val loser = if (activeList.size <= 1) (activeList.firstOrNull() ?: victimSeat) else null
            bhabhiPending = PendingBhabhiResolution(
                nextHands = nextHands,
                nextOutOrder = nextOutOrder,
                nextPlayedIds = nextPlayedIds,
                isThulla = true,
                targetSeat = victimSeat,
                pickupCount = pickupCards.size,
                loserSeat = loser
            )
            banner = "THULLA! ${seatDisplayLabel(victimSeat)} picking up ${pickupCards.size} cards..."
            CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
            triggerCharacterReact(
                if (victimSeat == 0) ToonMood.SHOCK else ToonMood.HAPPY,
                if (victimSeat == 0) "Thulla! Picked up ${pickupCards.size}!" else "Thulla on ${seatDisplayLabel(victimSeat)}!"
            )
            return
        }

        hands = nextHands
        bhabhiOutOrder = nextOutOrder
        playedIds = nextPlayedIds

        if (nextTrick.size >= bhabhiTrickSeats.size) {
            val winnerPlay = nextTrick.filter { it.card.suit == lead }.maxByOrNull { it.card.rank.power }
            val winSeat = winnerPlay?.seatIndex ?: nextTrick.first().seatIndex
            val activeList = nextHands.indices.filter { nextHands[it].isNotEmpty() }
            val loser = if (activeList.size <= 1) (activeList.firstOrNull() ?: 0) else null
            val nextLead = if (nextHands[winSeat].isNotEmpty()) winSeat else findNextNonEmptySeat(winSeat, nextHands)
            currentTrick = nextTrick
            bhabhiPending = PendingBhabhiResolution(
                nextHands = nextHands,
                nextOutOrder = nextOutOrder,
                nextPlayedIds = nextPlayedIds,
                isThulla = false,
                targetSeat = nextLead,
                pickupCount = nextTrick.size,
                loserSeat = loser
            )
            banner = if (winSeat == 0) "High card Yours · Clearing trick..." else "${seatDisplayLabel(winSeat)} played high · Clearing trick..."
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
            "${seatDisplayLabel(seat)} played ${chosen.rank.label}${chosen.suit.symbol}"
        }
    }

    LaunchedEffect(bhabhiPending, dealEpoch) {
        val res = bhabhiPending ?: return@LaunchedEffect
        delay(GamePacing.forMode(gameMode, saveState).penaltyHoldMs)
        val clearedNow = if (!res.isThulla) currentTrick.size else 0
        val clearedNowIds = if (!res.isThulla) currentTrick.map { it.card.id }.toSet() else emptySet()
        if (res.isThulla) CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
        else CardSoundEngine.playCardFlip(saveState.soundEnabled)
        cardFlights.launchTrickSweep(
            plays = currentTrick.map { it.seatIndex to it.card },
            winnerSeat = res.targetSeat,
            cardWidthDp = flightCardW,
            isPickup = res.isThulla
        )
        hands = res.nextHands
        bhabhiOutOrder = res.nextOutOrder
        playedIds = res.nextPlayedIds
        if (clearedNow > 0) {
            bhabhiClearedCount += clearedNow
            bhabhiClearedIds = bhabhiClearedIds + clearedNowIds
        }
        currentTrick = emptyList()
        bhabhiPending = null
        if (res.loserSeat != null) {
            bhabhiLoserSeat = res.loserSeat
            val won = res.loserSeat != 0
            suppressNextOutcomeSound = true
            pendingMatchWin = won
            juice.trigger(
                ribbon = if (won) "SAFE!" else "BHABHI!",
                actor = seatDisplayLabel(res.loserSeat).substringBefore(" ").uppercase(),
                points = 1,
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = "seat_${res.loserSeat}",
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            triggerCharacterReact(
                if (won) ToonMood.HAPPY else ToonMood.SHOCK,
                if (won) "Safe! ${seatDisplayLabel(res.loserSeat)} is Bhabhi!" else "Oh no! Caught as Bhabhi!"
            )
            onMatchFinished(won)
        } else {
            if (res.isThulla) {
                juice.trigger(
                    ribbon = "THULLA!",
                    badge = "+${res.pickupCount} CARDS",
                    actor = seatDisplayLabel(res.targetSeat).substringBefore(" ").uppercase(),
                    points = res.pickupCount,
                    accent = if (res.targetSeat == 0) DeckColors.RoseLoss else DeckColors.GoldAccent,
                    isPlayer = res.targetSeat != 0,
                    tier = JuiceTier.HEAVY,
                    fromKey = "arena",
                    toKey = "seat_${res.targetSeat}",
                    soundEnabled = saveState.soundEnabled,
                    playSound = false,
                    showScorePill = false
                )
            }
            val activeList = res.nextHands.indices.filter { res.nextHands[it].isNotEmpty() }
            bhabhiTrickSeats = activeList
            activeSeat = res.targetSeat
            banner = when {
                res.isThulla -> "THULLA! ${seatDisplayLabel(res.targetSeat)} picked up ${res.pickupCount} cards!"
                res.nextHands[0].isEmpty() -> "Safe (#${res.nextOutOrder.indexOf(0) + 1})! Spectating remaining seats..."
                res.targetSeat == 0 -> "Trick cleared · Your lead!"
                else -> "Trick cleared · ${seatDisplayLabel(res.targetSeat)} leads"
            }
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
        chataayLastClaim = Triple(
            if (seat == 0) "You" else seatDisplayLabel(seat),
            (chosenHand + chosenMat).sortedBy { it.rank.power },
            "$label (+$pts)"
        )
        if (seat == 0) {
            selectedChataayHandIds = emptySet()
            selectedChataayMatIds = emptySet()
        }

        if (remainingStock.isEmpty() && nextHands.all { it.isEmpty() }) {
            val topScore = nextScores.maxOrNull() ?: 0
            val won = (nextScores.firstOrNull() ?: 0) >= topScore
            suppressNextOutcomeSound = true
            matchComplete = won
            juice.trigger(
                ribbon = if (won) "CHATAAY WIN!" else "CHATAAY OVER",
                badge = "${nextScores.firstOrNull() ?: 0} PTS",
                actor = saveState.playerName.substringBefore(" ").uppercase(),
                points = topScore.coerceAtLeast(1),
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = if (won) "seat_0" else null,
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            triggerCharacterReact(if (won) ToonMood.HAPPY else ToonMood.SHOCK, "$label (+$pts)!")
            onMatchFinished(won)
            return
        }

        val nextTurn = findNextNonEmptySeat(seat, nextHands)
        if (nextHands.all { it.isEmpty() }) {
            val topScore = nextScores.maxOrNull() ?: 0
            val won = (nextScores.firstOrNull() ?: 0) >= topScore
            suppressNextOutcomeSound = true
            matchComplete = won
            juice.trigger(
                ribbon = if (won) "CHATAAY WIN!" else "CHATAAY OVER",
                badge = "${nextScores.firstOrNull() ?: 0} PTS",
                actor = saveState.playerName.substringBefore(" ").uppercase(),
                points = topScore.coerceAtLeast(1),
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = if (won) "seat_0" else null,
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            onMatchFinished(won)
            return
        }
        activeSeat = nextTurn
        juice.trigger(
            ribbon = label.uppercase(),
            badge = "+$pts PTS",
            actor = seatDisplayLabel(seat).substringBefore(" ").uppercase(),
            points = pts.coerceAtLeast(1),
            accent = if (seat == 0) DeckColors.GoldAccent else DeckColors.EmeraldHighlight,
            isPlayer = seat == 0,
            tier = when {
                pts >= 20 -> JuiceTier.HEAVY
                seat == 0 -> JuiceTier.MEDIUM
                else -> JuiceTier.LIGHT
            },
            fromKey = "arena",
            toKey = "seat_$seat",
            soundEnabled = saveState.soundEnabled,
            showScorePill = true,
            pillTextOverride = "+$pts"
        )
        banner = if (seat == 0) "Claimed $label (+$pts pts)!" else "${seatDisplayLabel(seat)} claimed $label (+$pts pts)"
        triggerCharacterReact(
            if (seat == 0) ToonMood.HAPPY else ToonMood.THINK,
            if (seat == 0) "$label +$pts!" else "${seatDisplayLabel(seat)} +$pts!"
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
        chataayLastClaim = null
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
        banner = if (seat == 0) "Refreshed Chataay mat & passed." else "${seatDisplayLabel(seat)} refreshed mat & passed."
    }

    // Chataay & Bhabhi dedicated turn loops
    LaunchedEffect(gameMode, activeSeat, matchComplete, pendingMatchWin, dealEpoch, chataayMat.size, chataayStock.size, currentTrick.size, bhabhiPending) {
        if (matchComplete != null || pendingMatchWin != null || bhabhiPending != null) return@LaunchedEffect
        if (gameMode == GameMode.CHATAAY && activeSeat != 0) {
            delay(GamePacing.forMode(gameMode, saveState).thinkMs)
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
            delay(GamePacing.forMode(gameMode, saveState).thinkMs)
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
            val chosen = botEngine.chooseBhabhiCard(
                hand = botHand,
                currentTrick = currentTrick,
                mySeat = activeSeat,
                clearedIds = bhabhiClearedIds,
                knownVoidSuits = knownVoidSuits,
                activeTrickSeats = bhabhiTrickSeats,
                handSizes = hands.map { it.size },
                difficulty = difficulty,
                isOpeningTrick = playedIds.isEmpty() && currentTrick.isEmpty()
            )
            applyBhabhiPlay(activeSeat, chosen)
        }
    }

    LaunchedEffect(activeSeat, currentTrick.size, matchComplete, pendingMatchWin, effectivePlayers, dealEpoch, waitingHidePick) {
        if (matchComplete != null || pendingMatchWin != null || waitingHidePick || gameMode == GameMode.CHATAAY || gameMode == GameMode.BHABHI) return@LaunchedEffect

        if (currentTrick.size >= effectivePlayers) {
            val resolvedTrump = if (isHideCutMode && chokdiTrump == null) {
                currentTrick.first().card.suit
            } else {
                trumpSuit
            }
            val previewWinner = botEngine.winningSeat(currentTrick, resolvedTrump, secondCardBig)
            trickHoldWinSeat = previewWinner
            banner = if (previewWinner == 0) "You take this trick!" else "${seatDisplayLabel(previewWinner)} takes this trick"
            delay(GamePacing.forMode(gameMode, saveState).penaltyHoldMs)
            val winner = previewWinner
            trickHoldWinSeat = null
            val nextTricks = tricksWon.toMutableList()
            if (winner in nextTricks.indices) {
                nextTricks[winner] = nextTricks[winner] + 1
            }
            val trickTens = if (gameMode == GameMode.MINDI) {
                currentTrick.map { it.card }.filter { it.rank == Rank.TEN }
            } else emptyList()
            val nextYourTens = if (trickTens.isNotEmpty() && winner % 2 == 0) yourTeamTens + trickTens else yourTeamTens
            val nextOppTens = if (trickTens.isNotEmpty() && winner % 2 != 0) oppTeamTens + trickTens else oppTeamTens
            if (trickTens.isNotEmpty()) {
                yourTeamTens = nextYourTens
                oppTeamTens = nextOppTens
            }
            cardFlights.launchTrickSweep(
                plays = currentTrick.map { it.seatIndex to it.card },
                winnerSeat = winner,
                cardWidthDp = flightCardW
            )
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
                val totalTensCaptured = nextYourTens.size + nextOppTens.size
                val won = when {
                    gameMode == GameMode.MINDI -> {
                        if (nextYourTens.size != nextOppTens.size) nextYourTens.size > nextOppTens.size
                        else yourTeamTricks >= oppTeamTricks
                    }
                    gameMode == GameMode.CHOKDI -> when {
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
                    isHideCutMode -> yourTeamTricks >= oppTeamTricks
                    else -> {
                        val bestOpp = nextTricks.filterIndexed { idx, _ -> idx != 0 }.maxOrNull() ?: 0
                        nextTricks[0] >= bestOpp
                    }
                }
                suppressNextOutcomeSound = true
                pendingMatchWin = won
                val endRibbon = when {
                    gameMode == GameMode.MINDI && totalTensCaptured > 0 && nextYourTens.size == totalTensCaptured -> "MINDI KOT!"
                    gameMode == GameMode.MINDI && totalTensCaptured > 0 && nextOppTens.size == totalTensCaptured -> "RIVAL KOT!"
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 0 -> "BAAVANYU!"
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 1 -> "RIVAL BAAVANYU"
                    gameMode == GameMode.CHOKDI && nextSatyuBy == 0 -> "SATYU 7–0!"
                    won -> "${gameMode.title.uppercase()}!"
                    else -> "MATCH OVER"
                }
                juice.trigger(
                    ribbon = endRibbon,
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
                val endSpeech = when {
                    gameMode == GameMode.MINDI && totalTensCaptured > 0 && nextYourTens.size == totalTensCaptured -> "Mindi Kot! All tens swept!"
                    gameMode == GameMode.MINDI && totalTensCaptured > 0 && nextOppTens.size == totalTensCaptured -> "Rivals scored Mindi Kot!"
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
                val playerWon = winner == 0 || (isHideCutMode && winner % 2 == 0)
                val partnerWon = isHideCutMode && winner != 0 && winner % 2 == 0
                val targetRival = if (winner == 0) 1 else winner
                val rivalAv = rivalAvatars.getOrElse((targetRival - 1).coerceAtLeast(0)) { CharacterAvatar.BYTE }
                if (gameMode == GameMode.CHOKDI && totalTricksPlayed == 7 && nextSatyuBy == 0) {
                    banner = "Satyu (7–0)! Claim Satyu or sweep all $cardsPerPlayer for Baavanyu!"
                    juice.trigger(
                        ribbon = "SATYU 7–0!",
                        actor = "YOUR TEAM",
                        points = 7,
                        accent = DeckColors.GoldAccent,
                        isPlayer = true,
                        tier = JuiceTier.SLAM,
                        fromKey = "arena",
                        toKey = "seat_0",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    triggerCharacterReact(
                        mood = ToonMood.HAPPY,
                        speech = "Satyu! First 7 straight!",
                        rivalText = "7–0! Going for Baavanyu?",
                        rivalSeatIndex = 1,
                        rivalMood = ToonMood.SHOCK
                    )
                } else if (gameMode == GameMode.CHOKDI && totalTricksPlayed == 7 && nextSatyuBy == 1) {
                    banner = "Rival Satyu (0–7)! Stop their Baavanyu sweep!"
                    juice.trigger(
                        ribbon = "RIVAL SATYU!",
                        actor = "RIVALS",
                        points = 7,
                        accent = DeckColors.RoseLoss,
                        isPlayer = false,
                        tier = JuiceTier.HEAVY,
                        fromKey = "arena",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    triggerCharacterReact(
                        mood = ToonMood.SHOCK,
                        speech = "Rival Satyu (0–7)!",
                        rivalText = "Chasing Baavanyu!",
                        rivalSeatIndex = targetRival,
                        rivalMood = ToonMood.HAPPY
                    )
                } else {
                    if (trickTens.isNotEmpty()) {
                        juice.trigger(
                            ribbon = if (trickTens.size >= 2) "MULTI MINDI!" else "MINDI 10!",
                            badge = "+${trickTens.size} TEN${if (trickTens.size > 1) "S" else ""}",
                            actor = seatDisplayLabel(winner).substringBefore(" ").uppercase(),
                            points = trickTens.size * 10,
                            accent = if (playerWon) DeckColors.GoldAccent else DeckColors.RoseLoss,
                            isPlayer = playerWon,
                            tier = if (playerWon) JuiceTier.HEAVY else JuiceTier.MEDIUM,
                            fromKey = "arena",
                            toKey = "seat_$winner",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                    } else if (playerWon) {
                        juice.trigger(
                            ribbon = if (partnerWon) "ALLY TRICK" else "TRICK!",
                            actor = seatDisplayLabel(winner).substringBefore(" ").uppercase(),
                            points = 1,
                            accent = DeckColors.EmeraldHighlight,
                            isPlayer = true,
                            tier = JuiceTier.LIGHT,
                            fromKey = "arena",
                            toKey = "seat_$winner",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                    }
                    val tensNote = if (trickTens.isNotEmpty()) {
                        val cardsStr = trickTens.joinToString(" ") { "10${it.suit.symbol}" }
                        " · +${trickTens.size} Mindi ($cardsStr)!"
                    } else ""
                    banner = when {
                        winner == 0 -> "You won the trick$tensNote · Your lead"
                        partnerWon -> "${seatDisplayLabel(winner)} (Partner) won trick$tensNote!"
                        else -> "${seatDisplayLabel(winner)} won trick$tensNote"
                    }
                    triggerCharacterReact(
                        mood = if (playerWon) ToonMood.HAPPY else ToonMood.SHOCK,
                        speech = when {
                            trickTens.isNotEmpty() && playerWon -> "Got Mindi! (${nextYourTens.size}/$totalMindiTens)"
                            trickTens.isNotEmpty() -> "Lost Mindi! (${nextYourTens.size}–${nextOppTens.size})"
                            partnerWon -> "Nice trick, ${seatDisplayLabel(winner)}!"
                            playerWon -> playerAvatar.happyLine
                            else -> playerAvatar.shockLine
                        },
                        rivalText = if (winner == 0) rivalAv.shockLine else rivalAv.happyLine,
                        rivalSeatIndex = targetRival,
                        rivalMood = if (winner == 0) ToonMood.SHOCK else ToonMood.HAPPY
                    )
                }
            }
            return@LaunchedEffect
        }

        if (effectivePlayers > 1 && activeSeat != 0) {
            delay(GamePacing.forMode(gameMode, saveState).thinkMs)
            val botHand = hands.getOrElse(activeSeat) { emptyList() }
            if (botHand.isNotEmpty()) {
                val firstLead = currentTrick.firstOrNull()?.card?.suit
                val isBotVoid = firstLead != null && botHand.none { it.suit == firstLead }
                var botJustRevealed = false
                if (isHideCutMode && chokdiHideMode && chokdiTrump == null && isBotVoid && hiddenCardSetup != null) {
                    val curWinnerSeat = if (currentTrick.isNotEmpty()) {
                        botEngine.winningSeat(currentTrick, firstLead!!, secondCardBig)
                    } else null
                    val partnerWinning = curWinnerSeat != null && (curWinnerSeat % 2 == activeSeat % 2)
                    val trickHasTen = gameMode == GameMode.MINDI && currentTrick.any { it.card.rank == Rank.TEN }
                    val canBotReveal = hideRevealOwnerSeat == null || hideRevealOwnerSeat == activeSeat
                    if (canBotReveal && !partnerWinning && (trickHasTen || botHand.size <= 7)) {
                        val revealed = hiddenCardSetup!!
                        hideRevealOwnerSeat = activeSeat
                        chokdiTrump = revealed.suit
                        revealedHukamCard = revealed
                        hiddenCardSetup = null
                        botJustRevealed = true
                        // Return the hidden card immediately without reshuffling existing hand order.
                        hands = hands.mapIndexed { idx, h ->
                            if (idx == 0) insertCardPreservingOrder(h, revealed) else h
                        }
                        hukamRevealBanner = Triple(revealed, seatDisplayLabel(activeSeat), true)
                        banner = "${seatDisplayLabel(activeSeat)} revealed Hidden Hukam: ${revealed.rank.label}${revealed.suit.symbol}!"
                        delay(1500L)
                    }
                }

                val botEffectiveTrump = if (isHideCutMode && chokdiTrump == null) {
                    null
                } else {
                    trumpSuit
                }
                val chosen = botEngine.chooseTrickCard(
                    hand = botHand,
                    currentTrick = currentTrick,
                    trumpSuit = botEffectiveTrump,
                    playedIds = playedIds,
                    difficulty = difficulty,
                    mySeat = activeSeat,
                    teamMode = isHideCutMode,
                    secondCardBig = secondCardBig,
                    prioritizeTens = gameMode == GameMode.MINDI,
                    knownVoidSuits = knownVoidSuits,
                    trickSize = effectivePlayers
                )
                if (firstLead != null && chosen.suit != firstLead) {
                    knownVoidSuits = knownVoidSuits + (activeSeat to (knownVoidSuits[activeSeat].orEmpty() + firstLead))
                }
                if (isHideCutMode && !chokdiHideMode && chokdiTrump == null && firstLead != null && chosen.suit != firstLead) {
                    chokdiTrump = chosen.suit
                    revealedHukamCard = chosen
                    hukamRevealBanner = Triple(chosen, "${seatDisplayLabel(activeSeat)} (Cut)", false)
                }
                val isClosingTrick = currentTrick.size + 1 >= effectivePlayers
                val revealedOnBotTurn = botJustRevealed && revealedHukamCard != null
                hands = hands.mapIndexed { idx, h ->
                    if (idx == activeSeat) h - chosen else h
                }
                if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null && isClosingTrick && hands.firstOrNull()?.isEmpty() == true) {
                    val revealed = hiddenCardSetup!!
                    chokdiTrump = revealed.suit
                    revealedHukamCard = revealed
                    hiddenCardSetup = null
                    hands = hands.mapIndexed { idx, h -> if (idx == 0) insertCardPreservingOrder(h, revealed) else h }
                    hukamRevealBanner = Triple(revealed, "Final Trick", true)
                }
                currentTrick = currentTrick + TrickPlay(activeSeat, chosen)
                playedIds = playedIds + chosen.id
                banner = when {
                    revealedOnBotTurn && revealedHukamCard != null ->
                        "${seatDisplayLabel(activeSeat)} played ${chosen.rank.label}${chosen.suit.symbol} · Hukam ${revealedHukamCard!!.suit.symbol}"
                    isHideCutMode && chokdiHideMode && chokdiTrump == null && isBotVoid ->
                        "${seatDisplayLabel(activeSeat)} kept Hukam hidden & emptied ${chosen.suit.symbol}"
                    else ->
                        "${seatDisplayLabel(activeSeat)} played ${chosen.rank.label}${chosen.suit.symbol}"
                }
                if (chosen.rank.power >= Rank.KING.power || (chokdiTrump != null && chosen.suit == chokdiTrump)) {
                    val rivalAv = rivalAvatars.getOrElse(activeSeat - 1) { CharacterAvatar.BYTE }
                    val isPartnerSeat = isHideCutMode && activeSeat % 2 == 0
                    triggerCharacterReact(
                        mood = if (isPartnerSeat) ToonMood.HAPPY else ToonMood.SHOCK,
                        speech = when {
                            revealedOnBotTurn && revealedHukamCard != null -> "Hukam ${revealedHukamCard!!.suit.symbol} revealed!"
                            isPartnerSeat -> "Nice play, ${seatDisplayLabel(activeSeat)}!"
                            else -> "Whoa, ${chosen.rank.label}${chosen.suit.symbol}!"
                        },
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

    val seatPartition = remember(effectivePlayers, isLandscape) {
        partitionRivalSeats(effectivePlayers, isLandscape)
    }
    val isCompactLargeTable = isLandscape && effectivePlayers >= 6
    val isEightPlayerTable = isLandscape && effectivePlayers >= 8
    val leftRailSeats = when {
        isEightPlayerTable -> listOf(2, 1)
        seatPartition.leftSeat != null -> listOf(seatPartition.leftSeat)
        else -> emptyList()
    }
    val rightRailSeats = when {
        isEightPlayerTable -> listOf(6, 7)
        seatPartition.rightSeat != null -> listOf(seatPartition.rightSeat)
        else -> emptyList()
    }
    val topRimSeats = if (isEightPlayerTable) listOf(3, 4, 5) else seatPartition.topSeats
    val perimeterSeatSize = when {
        !isLandscape -> 84
        isEightPlayerTable -> 48
        isCompactLargeTable -> 56
        topRimSeats.size >= 2 -> 72
        else -> 78
    }

    val handKeys = remember(playerHand) { stableCardKeys(playerHand) }

    BackHandler(enabled = rulesOpen || heldCardRule != null || matchComplete != null) {
        when {
            rulesOpen -> rulesOpen = false
            heldCardRule != null -> heldCardRule = null
            matchComplete != null -> onExitLobby()
        }
    }

    Box(modifier = Modifier.fillMaxSize().tableJuiceRoot(juice)) {
    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape,
        flightController = cardFlights,
        largeTablePlayers = effectivePlayers,
        headerContent = {
            IconButton(
                onClick = onExitLobby,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Lobby",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                SuitRichText(
                    text = "${gameMode.title} · ${if (landscapeOnly) "${effectivePlayers}P" else if (effectivePlayers == 1) "Solo" else "2P"}${if (isHideCutMode) " · ${if (chokdiTrump != null) "Hukam ${chokdiTrump!!.symbol}" else if (chokdiHideMode) "Hidden" else "Cut"}" else ""}",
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
            if (isLandscape && !waitingHidePick) {
                val yourTeamT = (0 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                val oppTeamT = (1 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                val hukamTag = if (chokdiTrump != null) "Hukam ${chokdiTrump!!.symbol}" else if (chokdiHideMode) "Hidden" else "Cut"
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .widthIn(max = 360.dp)
                ) {
                    when (gameMode) {
                        GameMode.MINDI -> MindiTensStrip(
                            yourTens = yourTeamTens,
                            oppTens = oppTeamTens,
                            yourTricks = yourTeamT,
                            oppTricks = oppTeamT,
                            trumpLabel = hukamTag,
                            totalTens = totalMindiTens
                        )
                        GameMode.CHOKDI -> {
                            val remainingT = (cardsPerPlayer - yourTeamT - oppTeamT).coerceAtLeast(0)
                            FeltScoreStrip(
                                left = "US $yourTeamT tricks",
                                center = "$hukamTag · $remainingT left",
                                right = "OPP $oppTeamT tricks"
                            )
                        }
                        GameMode.BHABHI -> FeltScoreStrip(
                            left = "Cleared $bhabhiClearedCount cards",
                            center = "Safe ${bhabhiOutOrder.size}/$effectivePlayers",
                            right = "Left ${hands.count { it.isNotEmpty() }}"
                        )
                        GameMode.CHATAAY -> {
                            val myPts = chataayScores.firstOrNull() ?: 0
                            val bestOpp = chataayScores.drop(1).maxOrNull() ?: 0
                            FeltScoreStrip(
                                left = "YOU $myPts pts",
                                center = "Stock ${chataayStock.size}",
                                right = "BEST OPP $bestOpp pts"
                            )
                        }
                        else -> {}
                    }
                }
            }
            if (gameMode == GameMode.CHOKDI && chokdiSatyuBy == 0 && matchComplete == null) {
                Button(
                    onClick = {
                        suppressNextOutcomeSound = true
                        matchComplete = true
                        juice.trigger(
                            ribbon = "SATYU!",
                            badge = "7–0 CLAIM",
                            actor = "YOUR TEAM",
                            points = 7,
                            accent = DeckColors.GoldAccent,
                            isPlayer = true,
                            tier = JuiceTier.SLAM,
                            fromKey = "arena",
                            toKey = "seat_0",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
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
            ParlorTableMenuButton(
                seatCounts = if (gameMode.maxPlayers > gameMode.minPlayers) gameMode.allowedSeatCounts() else emptyList(),
                selectedSeatCount = effectivePlayers,
                onSelectSeatCount = { onSelectPlayerCount(it) },
                extraActions = if (isHideCutMode) {
                    listOf(
                        ParlorMenuAction(
                            label = "Hukam: Hide (Bandh)",
                            checked = chokdiHideMode,
                            onClick = {
                                if (!chokdiHideMode) {
                                    chokdiHideMode = true
                                    dealEpoch += 1
                                }
                            }
                        ),
                        ParlorMenuAction(
                            label = "Hukam: Cut (Katte)",
                            checked = !chokdiHideMode,
                            onClick = {
                                if (chokdiHideMode) {
                                    chokdiHideMode = false
                                    dealEpoch += 1
                                }
                            }
                        )
                    )
                } else emptyList(),
                onHostWifi = if (gameMode.isMultiplayer) onHostWifi else null,
                onJoinWifi = if (gameMode.isMultiplayer) onJoinWifi else null,
                onNewDeal = { dealEpoch += 1 },
                onOpenRules = { rulesOpen = true },
                onExitLobby = onExitLobby
            )
        },
        topAlertContent = heldCardRule?.let { hint ->
            {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1A0D07).copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent),
                    shadowElevation = 4.dp
                ) {
                    SuitRichText(
                        text = hint,
                        color = DeckColors.GoldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        topSeatsContent = if (topRimSeats.isNotEmpty()) {
            {
                val curvedTopArc = isLandscape && topRimSeats.size == 3
                val topRowPadH = when {
                    isCompactLargeTable && isEightPlayerTable -> 86.dp
                    isCompactLargeTable -> 122.dp
                    curvedTopArc -> 34.dp
                    else -> 0.dp
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = topRowPadH),
                    horizontalArrangement = if (topRimSeats.size == 1) Arrangement.Center else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom
                ) {
                    val displayActiveSeat = if (bhabhiPending != null || trickHoldWinSeat != null) -1 else activeSeat
                    topRimSeats.forEachIndexed { topIdx, seatIdx ->
                        val role = teamSeatRole(seatIdx, effectivePlayers, isHideCutMode)
                        val seatAvatarDp = when {
                            isEightPlayerTable && topIdx == 1 -> 52
                            isEightPlayerTable -> 48
                            isCompactLargeTable && topIdx == 1 -> 58
                            isCompactLargeTable -> 54
                            curvedTopArc && topIdx == 1 -> 74
                            curvedTopArc -> 64
                            isLandscape && topRimSeats.size == 1 -> (perimeterSeatSize + 10).coerceAtMost(84)
                            else -> perimeterSeatSize
                        }
                        val seatArcOffsetY = when {
                            isCompactLargeTable && topIdx == 1 -> (-2).dp
                            isCompactLargeTable -> 7.dp
                            curvedTopArc && topIdx == 1 -> (-2).dp
                            curvedTopArc -> 10.dp
                            isLandscape && topRimSeats.size == 1 -> 6.dp
                            else -> 0.dp
                        }
                        val topLeanBias = when {
                            topRimSeats.size == 3 && topIdx == 0 -> -0.35f
                            topRimSeats.size == 3 && topIdx == 2 -> 0.35f
                            else -> 0f
                        }
                        // Keep the painted center throne on 1v1/4P close-up room; draw matching chairs on all wide 6P/8P seats
                        val showChair = isCompactLargeTable || (isLandscape && topRimSeats.size > 1)
                        Box(modifier = Modifier.offset(y = seatArcOffsetY)) {
                            PerimeterSeatSlot(
                                seatIndex = seatIdx,
                                gameMode = gameMode,
                                rivalAvatars = rivalAvatars,
                                activeSeat = displayActiveSeat,
                                matchComplete = matchComplete ?: pendingMatchWin,
                                rivalMoodOverrides = rivalMoodOverrides,
                                hands = hands,
                                chataayScores = chataayScores,
                                tricksWon = tricksWon,
                                rivalSpeech = rivalSpeech,
                                activeRivalSeat = activeRivalSeat,
                                compactHorizontal = isLandscape && topRimSeats.size >= 2,
                                avatarSizeDp = seatAvatarDp,
                                teamBadge = role?.first,
                                teamIsAlly = role?.second,
                                roomBlendEnabled = isLandscape,
                                anchorNameplateTight = isLandscape,
                                allowLandscapeHeroSize = isCompactLargeTable,
                                showChairBack = showChair,
                                chairLeanBias = topLeanBias,
                                juiceController = juice
                            )
                        }
                    }
                }
            }
        } else null,
        leftSeatContent = if (leftRailSeats.isNotEmpty()) {
            {
                val displayActiveSeat = if (bhabhiPending != null || trickHoldWinSeat != null) -1 else activeSeat
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isEightPlayerTable) 8.dp else 0.dp)
                ) {
                    leftRailSeats.forEach { lSeat ->
                        val role = teamSeatRole(lSeat, effectivePlayers, isHideCutMode)
                        PerimeterSeatSlot(
                            seatIndex = lSeat,
                            gameMode = gameMode,
                            rivalAvatars = rivalAvatars,
                            activeSeat = displayActiveSeat,
                            matchComplete = matchComplete ?: pendingMatchWin,
                            rivalMoodOverrides = rivalMoodOverrides,
                            hands = hands,
                            chataayScores = chataayScores,
                            tricksWon = tricksWon,
                            rivalSpeech = rivalSpeech,
                            activeRivalSeat = activeRivalSeat,
                            compactHorizontal = isEightPlayerTable,
                            avatarSizeDp = when {
                                isEightPlayerTable -> 48
                                isCompactLargeTable -> 66
                                else -> 76
                            },
                            speechAlignment = Alignment.Start,
                            teamBadge = role?.first,
                            teamIsAlly = role?.second,
                            roomBlendEnabled = isLandscape,
                            anchorNameplateTight = isLandscape,
                            allowLandscapeHeroSize = isCompactLargeTable,
                            showChairBack = isLandscape,
                            chairLeanBias = -1f,
                            juiceController = juice
                        )
                    }
                }
            }
        } else null,
        rightSeatContent = if (rightRailSeats.isNotEmpty()) {
            {
                val displayActiveSeat = if (bhabhiPending != null || trickHoldWinSeat != null) -1 else activeSeat
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isEightPlayerTable) 8.dp else 0.dp)
                ) {
                    rightRailSeats.forEach { rSeat ->
                        val role = teamSeatRole(rSeat, effectivePlayers, isHideCutMode)
                        PerimeterSeatSlot(
                            seatIndex = rSeat,
                            gameMode = gameMode,
                            rivalAvatars = rivalAvatars,
                            activeSeat = displayActiveSeat,
                            matchComplete = matchComplete ?: pendingMatchWin,
                            rivalMoodOverrides = rivalMoodOverrides,
                            hands = hands,
                            chataayScores = chataayScores,
                            tricksWon = tricksWon,
                            rivalSpeech = rivalSpeech,
                            activeRivalSeat = activeRivalSeat,
                            compactHorizontal = isEightPlayerTable,
                            avatarSizeDp = when {
                                isEightPlayerTable -> 48
                                isCompactLargeTable -> 66
                                else -> 76
                            },
                            speechAlignment = Alignment.End,
                            teamBadge = role?.first,
                            teamIsAlly = role?.second,
                            roomBlendEnabled = isLandscape,
                            anchorNameplateTight = isLandscape,
                            allowLandscapeHeroSize = isCompactLargeTable,
                            showChairBack = isLandscape,
                            chairLeanBias = 1f,
                            juiceController = juice
                        )
                    }
                }
            }
        } else null,
        playerSeatContent = {
            val myRole = teamSeatRole(0, effectivePlayers, isHideCutMode)
            val mySub = when {
                isHideCutMode -> "${tricksWon.firstOrNull() ?: 0}T"
                gameMode == GameMode.CHATAAY -> "${chataayScores.firstOrNull() ?: 0}p"
                else -> null
            }
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = playerMood,
                isTurn = activeSeat == 0 && bhabhiPending == null && trickHoldWinSeat == null && matchComplete == null && pendingMatchWin == null,
                speech = playerSpeech,
                avatarSize = if (isLandscape) 68.dp else 82.dp,
                subTag = mySub,
                teamBadge = myRole?.first,
                teamIsAlly = myRole?.second,
                cardCount = playerHand.size,
                turnTimerSeconds = saveState.effectiveTurnTimerSeconds(gameMode),
                onTapCharacter = {
                    val nextMood = ToonMood.entries[(ToonMood.entries.indexOf(playerMood) + 1) % ToonMood.entries.size]
                    triggerCharacterReact(nextMood, nextMood.lineFor(playerAvatar))
                },
                modifier = Modifier.cardFlightAnchor("seat_0").tableJuiceAnchor(juice, "seat_0")
            )
        },
        bottomDockContent = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val isBhabhiSpectating = gameMode == GameMode.BHABHI && playerHand.isEmpty() && matchComplete == null
                if (!waitingHidePick && !isBhabhiSpectating) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val turnStatusText = when {
                            bhabhiPending?.isThulla == true -> "THULLA! Picking up..."
                            bhabhiPending != null || trickHoldWinSeat != null -> "Clearing trick..."
                            activeSeat == 0 -> "Your Turn"
                            else -> "${seatDisplayLabel(activeSeat)}'s Turn"
                        }
                        val myStatSuffix = when {
                            isHideCutMode -> " · ${tricksWon.firstOrNull() ?: 0}T"
                            gameMode == GameMode.CHATAAY -> " · ${chataayScores.firstOrNull() ?: 0}p"
                            else -> ""
                        }
                        Text(
                            text = "${playerHand.size} cards · $turnStatusText$myStatSuffix",
                            color = if (activeSeat == 0 && bhabhiPending == null && trickHoldWinSeat == null) DeckColors.GoldAccent else Color.White.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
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
                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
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
                } else if (isBhabhiSpectating) {
                    val place = (bhabhiOutOrder.indexOf(0) + 1).coerceAtLeast(1)
                    val turnStatusText = when {
                        bhabhiPending?.isThulla == true -> "THULLA! Picking up..."
                        bhabhiPending != null || trickHoldWinSeat != null -> "Clearing trick..."
                        else -> "${seatDisplayLabel(activeSeat)}'s Turn"
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF064E3B).copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = if (isLandscape) 4.dp else 10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = if (isLandscape) 7.dp else 10.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Text(
                                    text = "Safe (#$place)! Spectating remaining players...",
                                    color = DeckColors.EmeraldHighlight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isLandscape) 11.sp else 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "0 cards · $turnStatusText",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 9.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    val remaining = hands.indices.filter { hands[it].isNotEmpty() }
                                    val loser = remaining.maxByOrNull { hands[it].size } ?: 1
                                    bhabhiLoserSeat = loser
                                    val won = loser != 0
                                    suppressNextOutcomeSound = true
                                    matchComplete = won
                                    juice.trigger(
                                        ribbon = if (won) "SAFE!" else "BHABHI!",
                                        actor = seatDisplayLabel(loser).substringBefore(" ").uppercase(),
                                        points = 1,
                                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                                        isPlayer = won,
                                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                                        fromKey = "arena",
                                        toKey = "seat_$loser",
                                        soundEnabled = saveState.soundEnabled,
                                        showScorePill = false
                                    )
                                    triggerCharacterReact(if (won) ToonMood.HAPPY else ToonMood.SHOCK, "${seatDisplayLabel(loser)} is Bhabhi!")
                                    onMatchFinished(won)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.height(if (isLandscape) 32.dp else 36.dp)
                            ) {
                                Text(
                                    "⚡ Fast-Forward Remaining",
                                    color = DeckColors.InkDark,
                                    fontSize = if (isLandscape) 10.sp else 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val handCardW = if (isLandscape) 48.dp else 60.dp
                        val handGap = adaptiveHandCardSpacing(
                            availableWidth = (maxWidth - 16.dp).coerceAtLeast(handCardW),
                            cardWidth = handCardW,
                            cardCount = playerHand.size,
                            preferredGap = if (isLandscape) 5.dp else 4.dp,
                            minGap = (-8).dp
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(handGap),
                            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(playerHand, key = { idx, _ -> handKeys.getOrElse(idx) { idx.toString() } }) { idx, card ->
                                val isChataaySelected = gameMode == GameMode.CHATAAY && card.id in selectedChataayHandIds
                                val canPlay = activeSeat == 0 && matchComplete == null && pendingMatchWin == null && bhabhiPending == null && trickHoldWinSeat == null && (
                                    gameMode == GameMode.CHATAAY ||
                                    (gameMode == GameMode.BHABHI && card.id in legalIds) ||
                                    (currentTrick.size < effectivePlayers && card.id in legalIds)
                                )
                                val mid = (playerHand.size - 1) / 2f
                                val fanTilt = if (handGap >= 0.dp) 0f else ((idx - mid) * 0.6f).coerceIn(-3.5f, 3.5f)
                            val playAction = {
                                if (gameMode == GameMode.CHATAAY) {
                                    if (activeSeat == 0 && matchComplete == null && pendingMatchWin == null) {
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
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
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
                                            revealedHukamCard = card
                                            hukamRevealBanner = Triple(card, "You (Cut)", false)
                                        } else if (hideRevealOwnerSeat == null) {
                                            hideRevealOwnerSeat = 0
                                        }
                                    }
                                    val isClosingTrick = currentTrick.size + 1 >= effectivePlayers
                                    var nextSeat0 = playerHand - card
                                    if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null && isClosingTrick && nextSeat0.isEmpty()) {
                                        val revealed = hiddenCardSetup!!
                                        chokdiTrump = revealed.suit
                                        revealedHukamCard = revealed
                                        nextSeat0 = listOf(revealed)
                                        hiddenCardSetup = null
                                        hukamRevealBanner = Triple(revealed, "Final Trick", true)
                                    }
                                    hands = hands.mapIndexed { seat, h -> if (seat == 0) nextSeat0 else h }
                                    if (leadSuit != null && card.suit != leadSuit) {
                                        knownVoidSuits = knownVoidSuits + (0 to (knownVoidSuits[0].orEmpty() + leadSuit))
                                    }
                                    currentTrick = currentTrick + TrickPlay(0, card)
                                    playedIds = playedIds + card.id
                                    triggerCharacterReact(
                                        if (card.rank.power >= Rank.KING.power) ToonMood.HAPPY else ToonMood.THINK,
                                        "Played ${card.rank.label}${card.suit.symbol}."
                                    )
                                    activeSeat = if (effectivePlayers <= 1) 0 else 1
                                } else {
                                    CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                    triggerCharacterReact(ToonMood.SHOCK, "Must follow ${leadSuit?.symbol ?: "turn"}!")
                                }
                            }
                            val isMyActiveTurn = activeSeat == 0 && matchComplete == null && pendingMatchWin == null && bhabhiPending == null && trickHoldWinSeat == null
                            val isMutedCard = isMyActiveTurn && !canPlay && !isChataaySelected
                            GesturePlayingCard(
                                modifier = Modifier.animateItem(),
                                cardKey = handKeys.getOrElse(idx) { card.id },
                                fanRotation = fanTilt,
                                card = card,
                                isPlayable = canPlay,
                                isMuted = isMutedCard,
                                isSelected = isChataaySelected,
                                cardWidth = handCardW,
                                enableSlideUp = gameMode != GameMode.CHATAAY,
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
    ) {
        // Framed Center Felt Table Drop Zone
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .tableJuiceAnchor(juice, "arena")
                .tableJuiceShake(juice)
        ) {
            if (!isLandscape && !waitingHidePick) {
                val yourTeamT = (0 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                val oppTeamT = (1 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
                val hukamTag = if (chokdiTrump != null) "Hukam ${chokdiTrump!!.symbol}" else if (chokdiHideMode) "Hidden" else "Cut"
                when (gameMode) {
                    GameMode.MINDI -> MindiTensStrip(
                        yourTens = yourTeamTens,
                        oppTens = oppTeamTens,
                        yourTricks = yourTeamT,
                        oppTricks = oppTeamT,
                        trumpLabel = hukamTag,
                        totalTens = totalMindiTens,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    GameMode.CHOKDI -> {
                        val remainingT = (cardsPerPlayer - yourTeamT - oppTeamT).coerceAtLeast(0)
                        FeltScoreStrip(
                            left = "US $yourTeamT tricks",
                            center = "$hukamTag · $remainingT left",
                            right = "OPP $oppTeamT tricks",
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    GameMode.BHABHI -> FeltScoreStrip(
                        left = "Cleared $bhabhiClearedCount cards",
                        center = "Safe ${bhabhiOutOrder.size}/$effectivePlayers",
                        right = "Left ${hands.count { it.isNotEmpty() }}",
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    GameMode.CHATAAY -> {
                        val myPts = chataayScores.firstOrNull() ?: 0
                        val bestOpp = chataayScores.drop(1).maxOrNull() ?: 0
                        FeltScoreStrip(
                            left = "YOU $myPts pts",
                            center = "Stock ${chataayStock.size}",
                            right = "BEST OPP $bestOpp pts",
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    else -> {}
                }
            }
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
                        if (gameMode == GameMode.CHATAAY) {
                            val matCardW = if (isLandscape) 38.dp else 52.dp
                            val claimReady = activeSeat == 0 && chataayEval.valid && matchComplete == null
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 3.dp else 6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    chataayMat.forEach { matCard ->
                                        val isMatSel = matCard.id in selectedChataayMatIds
                                        val matLiftPx = with(LocalDensity.current) { if (isMatSel) (-8).dp.toPx() else 0f }
                                        Box(
                                            modifier = Modifier
                                                .zIndex(if (isMatSel) 4f else 0f)
                                                .graphicsLayer {
                                                    translationY = matLiftPx
                                                    val s = if (isMatSel) 1.04f else 1f
                                                    scaleX = s
                                                    scaleY = s
                                                }
                                                .border(
                                                    width = if (isMatSel) 2.5.dp else 0.dp,
                                                    color = if (isMatSel) DeckColors.GoldAccent else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp)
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
                                            OriginalPlayingCardView(card = matCard, isPlayable = isMatSel, isCompactTrick = true, cardWidth = matCardW)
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
                                        enabled = claimReady,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = DeckColors.GoldAccent,
                                            contentColor = DeckColors.InkDark,
                                            disabledContainerColor = Color.Black.copy(alpha = 0.42f),
                                            disabledContentColor = Color.White.copy(alpha = 0.82f)
                                        ),
                                        border = if (!claimReady) BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)) else null,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                        modifier = Modifier.height(if (isLandscape) 30.dp else 36.dp)
                                    ) {
                                        val hCnt = chataaySelectedHandCards.size
                                        val mCnt = chataaySelectedMatCards.size
                                        val btnText = when {
                                            chataayEval.valid -> "Claim ${chataayEval.label} (+${chataayEval.points})"
                                            hCnt in 1..2 && mCnt == 0 -> "$hCnt Hand · Pick 1–2 Mat"
                                            mCnt in 1..2 && hCnt == 0 -> "$mCnt Mat · Pick 1–2 Hand"
                                            else -> chataayEval.label
                                        }
                                        Text(
                                            btnText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { if (activeSeat == 0 && matchComplete == null) applyChataayRefreshPass(0) },
                                        enabled = activeSeat == 0 && matchComplete == null,
                                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.height(if (isLandscape) 30.dp else 36.dp)
                                    ) {
                                        Text("Refresh Mat & Pass", color = Color.White, fontSize = 10.sp, maxLines = 1)
                                    }
                                }
                                chataayLastClaim?.let { (actor, usedCards, desc) ->
                                    val cardText = usedCards.joinToString(" ") { "${it.rank.label}${it.suit.symbol}" }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.Black.copy(alpha = 0.36f),
                                        border = BorderStroke(0.6.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.45f))
                                    ) {
                                        SuitRichText(
                                            text = "Last: $actor · $desc · $cardText",
                                            color = Color(0xFFD1FAE5),
                                            darkBg = true,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        } else if (waitingHidePick) {
                            val first5 = playerHand.take(5)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(true to "Hide (Bandh)", false to "Cut (Katte)").forEach { (isHide, label) ->
                                        val selected = chokdiHideMode == isHide
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f),
                                            border = BorderStroke(
                                                if (selected) 1.5.dp else 1.dp,
                                                DeckColors.GoldAccent.copy(alpha = if (selected) 1f else 0.45f)
                                            ),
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
                                                fontSize = 11.sp,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    "Tap 1 face-down card to hide as Hukam — tap it again to reveal once you run out of the led suit.",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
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
                                                CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                                banner = "Hukam hidden face-down! Run out of a suit to reveal it."
                                                triggerCharacterReact(ToonMood.THINK, "Hidden Hukam locked blindly!")
                                            }
                                        ) {
                                            FaceDownCardView(cardBack = saveState.cardBack)
                                        }
                                    }
                                }
                            }
                        } else {
                            val canPlayerReveal = hideRevealOwnerSeat == null || hideRevealOwnerSeat == 0
                            val playerVoidInLead =
                                isHideCutMode &&
                                chokdiHideMode &&
                                chokdiTrump == null &&
                                activeSeat == 0 &&
                                leadSuit != null &&
                                canPlayerReveal &&
                                playerHand.none { it.suit == leadSuit } &&
                                hiddenCardSetup != null
                            val revealHiddenAction = {
                                if (chokdiTrump == null) {
                                    hiddenCardSetup?.let { revealed ->
                                        hideRevealOwnerSeat = 0
                                        chokdiTrump = revealed.suit
                                        revealedHukamCard = revealed
                                        hiddenCardSetup = null
                                        hands = hands.mapIndexed { idx, h ->
                                            if (idx == 0) insertCardPreservingOrder(h, revealed) else h
                                        }
                                        hukamRevealBanner = Triple(revealed, "You", true)
                                        banner = "Hidden Hukam revealed: ${revealed.rank.label}${revealed.suit.symbol}!"
                                        triggerCharacterReact(ToonMood.HAPPY, "Hukam ${revealed.suit.symbol} revealed!")
                                    }
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (playerVoidInLead) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { revealHiddenAction() },
                                            colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                            modifier = Modifier.height(30.dp)
                                        ) {
                                            Text("Reveal Hukam", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
                                        }
                                        Text(
                                            "Out of ${leadSuit?.symbol ?: "suit"} · tap card or discard",
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                // Place Hukam card beside the trick arena so it never overlaps played cards
                                val hasHukamCard = isHideCutMode && ((chokdiHideMode && hiddenCardSetup != null) || revealedHukamCard != null)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(
                                            start = if (isCompactLargeTable) 20.dp else 4.dp,
                                            end = if (isCompactLargeTable) 12.dp else 4.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(if (hasHukamCard) 10.dp else 0.dp)
                                ) {
                                    if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier
                                                .padding(start = 2.dp)
                                                .then(
                                                    if (playerVoidInLead) {
                                                        Modifier
                                                            .border(1.8.dp, DeckColors.GoldAccent, RoundedCornerShape(9.dp))
                                                            .padding(2.dp)
                                                            .clickable { revealHiddenAction() }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                        ) {
                                            FaceDownCardView(
                                                isSmall = true,
                                                cardBack = saveState.cardBack,
                                                cardWidth = if (isCompactLargeTable) 30.dp else if (isLandscape) 34.dp else 44.dp
                                            )
                                            Text(
                                                if (playerVoidInLead) "Tap Reveal" else "Hidden",
                                                color = DeckColors.GoldAccent,
                                                fontSize = 7.8.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    } else if (isHideCutMode && chokdiTrump != null) {
                                        val activeSuit = chokdiTrump!!
                                        val remindCard = revealedHukamCard ?: PlayingCard(activeSuit, Rank.ACE)
                                        HukamSuitEmblem(
                                            suit = activeSuit,
                                            label = if (chokdiHideMode) "Hukam" else "Cut",
                                            width = if (isLandscape) 38.dp else 46.dp,
                                            onClick = {
                                                hukamRevealBanner = Triple(remindCard, "Current Hukam", false)
                                            },
                                            modifier = Modifier.padding(start = 2.dp)
                                        )
                                    }

                                    val highlightSeat = trickHoldWinSeat ?: bhabhiPending?.targetSeat
                                    CompassTrickArena(
                                        plays = currentTrick.map { it.seatIndex to it.card },
                                        totalPlayers = effectivePlayers,
                                        isLandscape = isLandscape,
                                        seatLabel = { seatDisplayLabel(it) },
                                        winningSeat = if (bhabhiPending?.isThulla == true) null else highlightSeat,
                                        pickupSeat = if (bhabhiPending?.isThulla == true) highlightSeat else null,
                                        emptyPrompt = if (activeSeat == 0) "Your lead · Tap or Slide Up card" else "${seatDisplayLabel(activeSeat)} is leading...",
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                }
                            }
                        }
        }
        }
    }

    hukamRevealBanner?.let { (revCard, revBy, returnedToHand) ->
        val isReminder = revBy == "Current Hukam"
        HiddenCardRevealOverlay(
            card = if (isReminder) null else revCard,
            suit = revCard.suit,
            eyebrow = if (isReminder) "ACTIVE HUKAM" else "HIDDEN HUKAM REVEALED",
            headline = if (isReminder) "${revCard.suit.symbol} · ${revCard.suit.label} is Hukam" else "${revCard.rank.label}${revCard.suit.symbol} · ${revCard.suit.label} is Hukam!",
            subtitle = when {
                isReminder -> "Trump suit for the rest of this round"
                returnedToHand -> "Revealed by $revBy · Returned to your hand"
                else -> "Revealed by $revBy"
            },
            cardBack = saveState.cardBack,
            isLandscape = isLandscape,
            onDismiss = { hukamRevealBanner = null }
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
            subtitleLine = "${gameMode.orientationTag(requestedPlayers)} · ${gameMode.subtitle}",
            guide = gameMode.ruleInfo(),
            onDismiss = { rulesOpen = false }
        )
    }

    matchComplete?.let { won ->
        val yourTeamTotal = (0 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
        val oppTeamTotal = (1 until effectivePlayers step 2).sumOf { tricksWon.getOrElse(it) { 0 } }
        val totalTensCaptured = yourTeamTens.size + oppTeamTens.size
        val dialogTitle = when {
            gameMode == GameMode.CHATAAY -> if (won) "Chataay Victory!" else "Chataay Complete"
            gameMode == GameMode.BHABHI -> if (won) "Safe! Escaped Bhabhi" else "Caught as Bhabhi!"
            gameMode == GameMode.MINDI && totalTensCaptured > 0 && yourTeamTens.size == totalTensCaptured -> "Mindi Kot! All Tens Swept!"
            gameMode == GameMode.MINDI && totalTensCaptured > 0 && oppTeamTens.size == totalTensCaptured -> "Rival Mindi Kot!"
            gameMode == GameMode.MINDI -> if (won) "Mindi Victory!" else "Mindi Complete"
            gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 0 -> "Baavanyu! ($cardsPerPlayer–0 Sweep)"
            gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 1 -> "Rival Baavanyu!"
            gameMode == GameMode.CHOKDI && chokdiSatyuBy == 0 -> "Satyu Victory! (7–0)"
            gameMode == GameMode.CHOKDI && chokdiSatyuBy == 1 -> "Rival Satyu (0–7)"
            won -> "Match Victory"
            else -> "Match Complete"
        }
        val dialogBody = when (gameMode) {
            GameMode.CHATAAY -> chataayScores.mapIndexed { i, sc -> "${if (i == 0) "You" else seatDisplayLabel(i)}: $sc pts" }.joinToString(" · ")
            GameMode.BHABHI -> "${seatDisplayLabel(bhabhiLoserSeat ?: 0)} was left holding the final cards as Bhabhi!"
            GameMode.MINDI -> "Mindi (10s): You ${yourTeamTens.size}/$totalMindiTens vs Rivals ${oppTeamTens.size}/$totalMindiTens · Tricks: $yourTeamTotal vs $oppTeamTotal"
            GameMode.CHOKDI -> "Team tricks: $yourTeamTotal · Rivals: $oppTeamTotal / $cardsPerPlayer"
            else -> "Tricks won by you: ${tricksWon.firstOrNull() ?: 0} / $cardsPerPlayer"
        }
        val resultShowdown = when (gameMode) {
            GameMode.MINDI -> listOf(
                ShowdownSeatHand(
                    name = "Your Team",
                    cards = yourTeamTens,
                    scoreLabel = "${yourTeamTens.size}/$totalMindiTens Mindi · $yourTeamTotal tricks",
                    isWinner = won
                ),
                ShowdownSeatHand(
                    name = "Rivals",
                    cards = oppTeamTens,
                    scoreLabel = "${oppTeamTens.size}/$totalMindiTens Mindi · $oppTeamTotal tricks",
                    isWinner = !won
                )
            ).filter { it.cards.isNotEmpty() }
            GameMode.BHABHI -> {
                val loser = bhabhiLoserSeat
                val rem = if (loser != null) hands.getOrNull(loser).orEmpty() else emptyList()
                if (loser != null && rem.isNotEmpty()) {
                    listOf(
                        ShowdownSeatHand(
                            name = seatDisplayLabel(loser),
                            cards = rem,
                            scoreLabel = "${rem.size} cards left",
                            isWinner = false,
                            subtitle = "Bhabhi"
                        )
                    )
                } else emptyList()
            }
            else -> emptyList()
        }
        ParlorResultDialog(
            won = won,
            title = dialogTitle,
            detail = dialogBody,
            showdownHands = resultShowdown,
            onPlayAgain = { dealEpoch += 1 },
            onLobby = onExitLobby
        )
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
    tricksWon: List<Int> = emptyList(),
    rivalSpeech: String?,
    activeRivalSeat: Int,
    compactHorizontal: Boolean,
    avatarSizeDp: Int,
    speechAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    teamBadge: String? = null,
    teamIsAlly: Boolean? = null,
    roomBlendEnabled: Boolean = false,
    anchorNameplateTight: Boolean = false,
    allowLandscapeHeroSize: Boolean = false,
    showChairBack: Boolean = false,
    chairLeanBias: Float = 0f,
    juiceController: TableJuiceController? = null
) {
    val rivalAvatar = rivalAvatars.getOrElse(seatIndex - 1) { CharacterAvatar.BYTE }
    val isSeatTurn = activeSeat == seatIndex && matchComplete == null
    val resolvedRivalMood = rivalMoodOverrides[seatIndex]
        ?: if (isSeatTurn) ToonMood.THINK else ToonMood.IDLE
    val cardCount = hands.getOrNull(seatIndex)?.size ?: 0
    val statText = when {
        gameMode == GameMode.CHATAAY -> "${chataayScores.getOrElse(seatIndex) { 0 }} pts"
        gameMode == GameMode.BHABHI && cardCount == 0 -> "Safe ✓"
        gameMode == GameMode.MINDI || gameMode == GameMode.CHOKDI -> "${tricksWon.getOrElse(seatIndex) { 0 }}T"
        else -> "${cardCount}c"
    }
    val speechText = if (rivalSpeech != null && activeRivalSeat == seatIndex) {
        rivalSpeech
    } else if (isSeatTurn) {
        "Playing..."
    } else {
        null
    }
    RivalSeatPod(
        avatar = rivalAvatar,
        displayName = rivalAvatar.displayName,
        statLabel = statText,
        cardCount = cardCount,
        mood = resolvedRivalMood,
        isTurn = isSeatTurn,
        speech = speechText,
        avatarSize = avatarSizeDp.dp,
        compactHorizontal = compactHorizontal,
        speechAlignment = speechAlignment,
        allowTapEmote = true,
        teamBadge = teamBadge,
        teamIsAlly = teamIsAlly,
        roomBlendEnabled = roomBlendEnabled,
        anchorNameplateTight = anchorNameplateTight,
        allowLandscapeHeroSize = allowLandscapeHeroSize,
        showChairBack = showChairBack,
        chairLeanBias = chairLeanBias,
        modifier = Modifier
            .cardFlightAnchor("seat_$seatIndex")
            .then(
                if (juiceController != null) Modifier.tableJuiceAnchor(juiceController, "seat_$seatIndex")
                else Modifier
            )
    )
}

@Composable
private fun GesturePlayingCard(
    modifier: Modifier = Modifier,
    cardKey: Any? = null,
    fanRotation: Float = 0f,
    card: PlayingCard,
    isPlayable: Boolean,
    isMuted: Boolean = false,
    isSelected: Boolean = false,
    cardWidth: Dp = 60.dp,
    enableSlideUp: Boolean = true,
    onTap: () -> Unit,
    onSlideUp: () -> Unit,
    onLongHold: () -> Unit
) {
    val stableKey = cardKey ?: card.id
    val density = LocalDensity.current
    var dragY by remember(stableKey) { mutableFloatStateOf(0f) }
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnSlideUp by rememberUpdatedState(onSlideUp)
    val latestOnLongHold by rememberUpdatedState(onLongHold)
    val latestPlayable by rememberUpdatedState(isPlayable)
    val arcLiftPx = with(density) { (kotlin.math.abs(fanRotation) * 0.4f).dp.toPx() }
    val selLiftPx = with(density) { (-12).dp.toPx() }
    val playLiftPx = with(density) { (-4).dp.toPx() }
    val targetLift by animateFloatAsState(
        targetValue = arcLiftPx + when {
            isSelected -> selLiftPx
            isPlayable -> playLiftPx
            else -> 0f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "card_lift"
    )
    val dragThresholdPx = with(density) { 36.dp.toPx() }
    val maxDragUpPx = with(density) { 78.dp.toPx() }
    Box(
        modifier = modifier
            .zIndex(if (dragY < -4f) 12f else if (isSelected) 6f else 0f)
            .graphicsLayer {
                translationY = targetLift + if (enableSlideUp) dragY else 0f
                rotationZ = if ((enableSlideUp && dragY < -10f) || isSelected) 0f else fanRotation
                val sc = if (isSelected) 1.05f else 1f
                scaleX = sc
                scaleY = sc
            }
            .then(
                if (isSelected) Modifier.border(2.6.dp, DeckColors.GoldAccent, RoundedCornerShape(10.dp))
                else Modifier
            )
            .pointerInput(stableKey) {
                detectTapGestures(
                    onTap = { latestOnTap() },
                    onLongPress = { latestOnLongHold() }
                )
            }
            .then(
                if (enableSlideUp) {
                    Modifier.pointerInput(stableKey) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                val fire = dragY < -dragThresholdPx
                                dragY = 0f
                                if (fire) latestOnSlideUp()
                            },
                            onDragCancel = { dragY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (latestPlayable || dragAmount < 0f) {
                                    dragY = (dragY + dragAmount).coerceIn(-maxDragUpPx, 16f)
                                }
                            }
                        )
                    }
                } else Modifier
            )
    ) {
        OriginalPlayingCardView(card = card, isPlayable = isPlayable || isSelected, cardWidth = cardWidth, isMuted = isMuted)
    }
}

private fun insertCardPreservingOrder(hand: List<PlayingCard>, card: PlayingCard): List<PlayingCard> {
    if (hand.any { it.id == card.id }) return hand
    val lastSameSuitIdx = hand.indexOfLast { it.suit == card.suit }
    if (lastSameSuitIdx < 0) return hand + card
    return hand.toMutableList().apply { add(lastSameSuitIdx + 1, card) }
}

private data class PendingBhabhiResolution(
    val nextHands: List<List<PlayingCard>>,
    val nextOutOrder: List<Int>,
    val nextPlayedIds: Set<String>,
    val isThulla: Boolean,
    val targetSeat: Int,
    val pickupCount: Int,
    val loserSeat: Int?
)
