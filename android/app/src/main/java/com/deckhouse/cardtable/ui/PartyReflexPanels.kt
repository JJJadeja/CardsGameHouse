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
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlin.random.Random

fun GameMode.isPartyReflexMode(): Boolean = when (this) {
    GameMode.ANDAR_BAHAR,
    GameMode.MANGATHA,
    GameMode.GULAM_CHOR,
    GameMode.OLD_MAID,
    GameMode.GO_FISH,
    GameMode.DONKEY,
    GameMode.SPOONS,
    GameMode.SPEED,
    GameMode.WAR,
    GameMode.SLAPJACK,
    GameMode.SNAP,
    GameMode.BLUFF -> true
    else -> false
}

@Composable
fun PartyReflexPanel(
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
    val playerAvatar = saveState.selectedCharacter
    val rivalAvatars = remember(playerAvatar, gameMode) { prioritizedRivals(playerAvatar, gameMode) }

    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    var rulesOpen by remember { mutableStateOf(false) }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingSummary by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var summaryShowdown by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<ShowdownSeatHand>>(emptyList()) }
    var rivalActionTag by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Int, String>?>(null) }
    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf("${gameMode.title} · Ready") }
    var chips by remember(gameMode) { mutableIntStateOf(1500) }
    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val juice = rememberTableJuiceController()
    val flightCardW = if (isLandscape) 40f else 52f
    LaunchedEffect(gameMode, effectivePlayers, dealEpoch) {
        cardFlights.clear()
        juice.clear()
    }

    val deck = remember(gameMode, effectivePlayers, dealEpoch) { DeckFactory.deckForMode(gameMode, effectivePlayers) }
    val pacing = remember(gameMode, saveState.tableSpeed, saveState.pauseOnAction, saveState.perGameSettings) {
        GamePacing.forMode(gameMode, saveState)
    }

    LaunchedEffect(pendingSummary, dealEpoch) {
        val pending = pendingSummary ?: return@LaunchedEffect
        delay(650L)
        summaryInfo = pending
    }

    fun finishMatch(
        won: Boolean,
        text: String,
        immediate: Boolean = false,
        showdown: List<ShowdownSeatHand> = emptyList(),
        playOutcomeSound: Boolean = true
    ) {
        if (summaryInfo == null && pendingSummary == null) {
            playerMood = if (won) ToonMood.HAPPY else ToonMood.SHOCK
            playerSpeech = if (won) playerAvatar.happyLine else playerAvatar.shockLine
            summaryShowdown = showdown
            if (playOutcomeSound) CardSoundEngine.playMatchOutcome(saveState.soundEnabled, won)
            onMatchFinished(won)
            if (immediate) {
                summaryInfo = won to text
            } else {
                pendingSummary = won to text
            }
        }
    }

    fun seatLabel(idx: Int): String = if (idx == 0) saveState.playerName else rivalAvatars[(idx - 1) % rivalAvatars.size].displayName
    fun shortSeat(idx: Int): String = if (idx == 0) "You" else seatLabel(idx).substringBefore(" ")

    // ── Andar Bahar / Mangatha State ──────────────────────────────────────────
    val abMiddle = remember(deck) { deck.first() }
    var abSide by remember(gameMode) { mutableStateOf("ANDAR") } // ANDAR/ULLAE vs BAHAR/VELIAE
    var abRank by remember(gameMode) { mutableStateOf(Rank.ACE) }
    var abStake by remember(gameMode) { mutableIntStateOf(100) }
    var abInside by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var abOutside by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var abNextIdx by remember(gameMode, dealEpoch) { mutableIntStateOf(if (gameMode == GameMode.ANDAR_BAHAR) 1 else 0) }
    var abLocked by remember(gameMode, dealEpoch) { mutableStateOf(false) }
    var abRoundOver by remember(gameMode, dealEpoch) { mutableStateOf(false) }
    var abFlashResult by remember(gameMode, dealEpoch) { mutableStateOf<TableFlashResult?>(null) }
    var abLastDelta by remember(gameMode) { mutableStateOf("Ready") }
    var abDealerMood by remember(gameMode, dealEpoch) { mutableStateOf(ToonMood.IDLE) }
    var abDealerSpeech by remember(gameMode, dealEpoch) { mutableStateOf<String?>(null) }
    LaunchedEffect(abDealerMood, abDealerSpeech) {
        if (abDealerSpeech == null && abDealerMood == ToonMood.IDLE) return@LaunchedEffect
        delay(2200L)
        abDealerMood = ToonMood.IDLE
        abDealerSpeech = null
    }
    var abTurnAndar by remember(gameMode, dealEpoch) {
        mutableStateOf(if (gameMode == GameMode.ANDAR_BAHAR) !abMiddle.suit.isRed else true)
    }

    val gfInitial = remember(deck, gameMode, effectivePlayers) {
        if (gameMode == GameMode.GO_FISH) {
            val extracted = List(effectivePlayers) { s ->
                PartyReflexEngine.extractFourBooks(deck.subList(s * 5, (s + 1) * 5))
            }
            extracted.map { it.first } to extracted.map { it.second }
        } else {
            emptyList<List<PlayingCard>>() to List(effectivePlayers) { emptyList<Rank>() }
        }
    }

    // ── Pair Dodging / Go Fish / Donkey / Spoons / Bluff Hands ─────────────────
    var hands by remember(deck, gameMode, effectivePlayers) {
        val init: List<List<PlayingCard>> = when (gameMode) {
            GameMode.GULAM_CHOR, GameMode.OLD_MAID -> List(effectivePlayers) { s ->
                PartyReflexEngine.dropPairs(deck.filterIndexed { idx, _ -> idx % effectivePlayers == s })
            }
            GameMode.GO_FISH -> gfInitial.first
            GameMode.DONKEY -> List(effectivePlayers) { s -> deck.subList(s * 4, (s + 1) * 4) }
            GameMode.SPOONS -> List(effectivePlayers) { s -> deck.subList(s * 4, (s + 1) * 4) }
            GameMode.BLUFF -> List(effectivePlayers) { s -> deck.filterIndexed { idx, _ -> idx % effectivePlayers == s } }
            GameMode.WAR -> List(2) { s -> deck.subList(s * 26, (s + 1) * 26) }
            GameMode.SPEED -> List(2) { s -> deck.subList(s * 5, (s + 1) * 5) }
            GameMode.SLAPJACK, GameMode.SNAP -> List(effectivePlayers) { s -> deck.filterIndexed { idx, _ -> idx % effectivePlayers == s } }
            else -> emptyList()
        }
        mutableStateOf(init)
    }

    var activeSeat by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }

    // Go Fish Ocean + Books
    var gfOcean by remember(deck, gameMode, effectivePlayers) {
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.GO_FISH) deck.drop(effectivePlayers * 5) else emptyList())
    }
    var gfBooks by remember(deck, gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<List<Rank>>>(gfInitial.second) }
    var gfAskRank by remember(gameMode, dealEpoch) { mutableStateOf<Rank?>(null) }
    var gfTurnNonce by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }

    // Gulam Chor / Old Maid reveal pacing, fair bot memory, & player hand-rotation feedback
    var pairDodgeReveal by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<PairDodgeReveal?>(null) }
    var pairDodgePendingNextSeat by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Int?>(null) }
    var pairDodgeLastPickedSlot by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    var pairDodgeUnshuffledInsert by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Map<Int, Int?>>(emptyMap()) }
    var pairDodgeHandFeedback by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<String?>(null) }

    LaunchedEffect(pairDodgeHandFeedback, dealEpoch) {
        if (pairDodgeHandFeedback == null) return@LaunchedEffect
        delay(1450L)
        pairDodgeHandFeedback = null
    }

    LaunchedEffect(pairDodgePendingNextSeat, dealEpoch) {
        val nextSeat = pairDodgePendingNextSeat ?: return@LaunchedEffect
        val rev = pairDodgeReveal
        val holdMs = when {
            rev?.matchedPair != null -> maxOf(1450L, pacing.penaltyHoldMs)
            rev?.involvesPlayer == true -> maxOf(1150L, pacing.cardActionMs + 500L)
            else -> maxOf(950L, pacing.cardActionMs + 300L)
        }
        delay(holdMs)
        pairDodgePendingNextSeat = null
        if (summaryInfo == null && pendingSummary == null) {
            activeSeat = nextSeat
        }
    }

    // Spoons Stock + Live grab
    var spoonsStock by remember(deck, gameMode, effectivePlayers) {
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.SPOONS) deck.drop(effectivePlayers * 4) else emptyList())
    }
    var spoonsAvailable by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf((effectivePlayers - 1).coerceAtLeast(1)) }
    var spoonsPassCards by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<PlayingCard?>>(List(effectivePlayers) { null }) }
    var donkeySlapResolved by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(false) }
    var donkeyLastPass by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<PlayingCard, PlayingCard>?>(null) }

    // Speed
    var speedPiles by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.SPEED) listOf(deck[10], deck[11]) else emptyList())
    }
    var speedReserves by remember(deck, gameMode) {
        mutableStateOf<List<List<PlayingCard>>>(if (gameMode == GameMode.SPEED) listOf(deck.subList(12, 32), deck.subList(32, 52)) else emptyList())
    }

    // War
    var warCenter by remember(gameMode, dealEpoch) { mutableStateOf<Pair<PlayingCard, PlayingCard>?>(null) }
    var warPot by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }

    // Slapjack / Snap center pile
    var reflexPile by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    LaunchedEffect(reflexPile.size) {
        if (reflexPile.isNotEmpty()) CardSoundEngine.playCardSnap(saveState.soundEnabled)
    }
    LaunchedEffect(abNextIdx) {
        if (gameMode == GameMode.ANDAR_BAHAR && abNextIdx > 1 || gameMode == GameMode.MANGATHA && abNextIdx > 0) {
            CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
        }
    }

    // Bluff state
    var bluffPile by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var bluffSelected by remember(gameMode, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var bluffClaimRank by remember(gameMode, dealEpoch) { mutableStateOf(Rank.ACE) }
    var bluffLastPlay by remember(gameMode, dealEpoch) { mutableStateOf<Triple<Int, Rank, List<PlayingCard>>?>(null) } // seat, claimedRank, actualCards
    var bluffReveal by remember(gameMode, dealEpoch) { mutableStateOf<Triple<List<PlayingCard>, Boolean, String>?>(null) }
    var bluffPendingCall by remember(gameMode, dealEpoch) { mutableStateOf<PendingBluffCall?>(null) }
    var bluffOutOrder by remember(gameMode, dealEpoch) { mutableStateOf<List<Int>>(emptyList()) }
    var bluffPendingFinalSeat by remember(gameMode, dealEpoch) { mutableStateOf<Int?>(null) }

    fun findNextActiveBluffSeat(from: Int, curHands: List<List<PlayingCard>>): Int {
        for (step in 1..effectivePlayers) {
            val cand = (from + step) % effectivePlayers
            if (curHands.getOrElse(cand) { emptyList() }.isNotEmpty()) return cand
        }
        return 0
    }

    fun finalizeBluffSafeSeat(safeSeat: Int, curHands: List<List<PlayingCard>>) {
        val nextOrder = if (safeSeat in bluffOutOrder) bluffOutOrder else bluffOutOrder + safeSeat
        bluffOutOrder = nextOrder
        bluffPendingFinalSeat = null
        bluffLastPlay = null
        bluffSelected = emptySet()

        val remainingSeats = (0 until effectivePlayers).filter { curHands.getOrElse(it) { emptyList() }.isNotEmpty() }
        if (remainingSeats.size <= 1) {
            val loserSeat = remainingSeats.firstOrNull()
            val playerWon = loserSeat != 0
            val orderText = nextOrder.mapIndexed { idx, s -> "#${idx + 1} ${shortSeat(s)}" }.joinToString(" · ")
            val showdownRows = buildList {
                nextOrder.forEachIndexed { idx, s ->
                    add(
                        ShowdownSeatHand(
                            name = seatLabel(s).substringBefore(" "),
                            cards = emptyList(),
                            scoreLabel = if (idx == 0) "1st Safe Out" else "#${idx + 1} Safe Out",
                            isWinner = idx == 0
                        )
                    )
                }
                if (loserSeat != null) {
                    val leftCards = curHands.getOrElse(loserSeat) { emptyList() }
                    add(
                        ShowdownSeatHand(
                            name = seatLabel(loserSeat).substringBefore(" "),
                            cards = leftCards,
                            scoreLabel = "Caught Bluffer · ${leftCards.size} left",
                            isWinner = false
                        )
                    )
                }
            }
            val detail = if (loserSeat != null) {
                val leftCount = curHands.getOrElse(loserSeat) { emptyList() }.size
                val who = if (loserSeat == 0) "You were" else "${seatLabel(loserSeat)} was"
                "$who caught last with $leftCount card(s)! Finish: $orderText"
            } else {
                "Finish order: $orderText"
            }
            val ribbonLabel = if (playerWon) "BLUFF OVER!" else "CAUGHT LAST!"
            juice.trigger(
                ribbon = ribbonLabel,
                actor = if (loserSeat != null) seatLabel(loserSeat).substringBefore(" ").uppercase() else "BLUFF",
                points = nextOrder.size,
                accent = if (playerWon) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = playerWon,
                tier = if (playerWon) JuiceTier.SLAM else JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = if (loserSeat != null) "seat_$loserSeat" else "seat_0",
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            banner = detail
            finishMatch(
                won = playerWon,
                text = detail,
                showdown = showdownRows,
                playOutcomeSound = true
            )
            return
        }

        val place = nextOrder.indexOf(safeSeat) + 1
        juice.trigger(
            ribbon = "SAFE #$place!",
            actor = seatLabel(safeSeat).substringBefore(" ").uppercase(),
            points = place,
            accent = DeckColors.EmeraldHighlight,
            isPlayer = safeSeat == 0,
            tier = JuiceTier.MEDIUM,
            fromKey = "arena",
            toKey = "seat_$safeSeat",
            soundEnabled = saveState.soundEnabled,
            showScorePill = false
        )
        banner = if (safeSeat == 0) {
            "You cleared #$place safely! Watching ${remainingSeats.size} players left..."
        } else {
            "${seatLabel(safeSeat)} cleared #$place! ${remainingSeats.size} players left."
        }
        activeSeat = findNextActiveBluffSeat(safeSeat, curHands)
    }

    LaunchedEffect(bluffPendingCall, dealEpoch) {
        val call = bluffPendingCall ?: return@LaunchedEffect
        delay(1400L)
        cardFlights.launchDrawToSeat("center", call.penaltySeat, card = bluffPile.lastOrNull(), startFaceUp = true, cardWidthDp = flightCardW)
        val updatedHands = hands.mapIndexed { i, x -> if (i == call.penaltySeat) x + bluffPile else x }
        hands = updatedHands
        bluffPile = emptyList()
        bluffLastPlay = null
        bluffReveal = null
        bluffSelected = emptySet()
        bluffPendingCall = null
        bluffPendingFinalSeat = null
        if (call.wasTruth && updatedHands.getOrElse(call.accusedSeat) { emptyList() }.isEmpty()) {
            finalizeBluffSafeSeat(call.accusedSeat, updatedHands)
            return@LaunchedEffect
        }
        activeSeat = if (updatedHands.getOrElse(call.nextSeat) { emptyList() }.isNotEmpty()) {
            call.nextSeat
        } else {
            findNextActiveBluffSeat(call.nextSeat, updatedHands)
        }
    }

    fun triggerBluffCall(accuser: Int, accused: Int, claimed: Rank, actual: List<PlayingCard>) {
        if (bluffPendingCall != null) return
        val truth = actual.all { it.rank == claimed }
        val pen = if (truth) accuser else accused
        val penName = seatLabel(pen).substringBefore(" ")
        val msg = if (truth) {
            "TRUTH! ${actual.size}× ${claimed.label} · $penName takes ${bluffPile.size}c"
        } else {
            "BLUFF CAUGHT! $penName takes ${bluffPile.size}c"
        }
        bluffPendingFinalSeat = null
        bluffReveal = Triple(actual, truth, msg)
        juice.trigger(
            ribbon = if (truth) "TRUTH!" else "BLUFF CAUGHT!",
            badge = "${bluffPile.size} CARDS",
            actor = seatLabel(accuser).substringBefore(" ").uppercase(),
            points = bluffPile.size,
            accent = when {
                !truth && pen != 0 -> DeckColors.EmeraldHighlight
                truth && pen != 0 -> DeckColors.GoldAccent
                else -> DeckColors.RoseLoss
            },
            isPlayer = pen != 0,
            tier = if (!truth && bluffPile.size >= 6) JuiceTier.SLAM else if (!truth) JuiceTier.HEAVY else JuiceTier.MEDIUM,
            fromKey = "arena",
            toKey = "seat_$pen",
            soundEnabled = saveState.soundEnabled,
            showScorePill = false
        )
        rivalActionTag = when {
            pen != 0 -> pen to "Takes pile!"
            accuser != 0 -> accuser to "BLUFF!"
            else -> accused to "Truth!"
        }
        banner = "${seatLabel(accuser)} called Bluff! $msg"
        bluffPendingCall = PendingBluffCall(
            penaltySeat = pen,
            nextSeat = if (truth) accused else accuser,
            accusedSeat = accused,
            wasTruth = truth
        )
    }

    LaunchedEffect(gameMode, bluffPendingFinalSeat, activeSeat, bluffPendingCall, summaryInfo, pendingSummary, dealEpoch) {
        if (gameMode != GameMode.BLUFF || summaryInfo != null || pendingSummary != null || bluffPendingCall != null) return@LaunchedEffect
        val pendingSeat = bluffPendingFinalSeat
        if (pendingSeat != null) {
            val last = bluffLastPlay ?: run {
                finalizeBluffSafeSeat(pendingSeat, hands)
                return@LaunchedEffect
            }
            val playerStillIn = hands.getOrElse(0) { emptyList() }.isNotEmpty()
            // Wait for human player to tap Call Bluff / Let Out when a bot plays their last card
            if (pendingSeat != 0 && playerStillIn) return@LaunchedEffect
            delay(if (pendingSeat == 0) 1300L else 1050L)
            val botChallenger = findNextActiveBluffSeat(pendingSeat, hands)
            val challengerHand = hands.getOrElse(botChallenger) { emptyList() }
            val myMatching = challengerHand.count { it.rank == last.second }
            val impossible = last.third.size + myMatching > 4
            val truthful = last.third.all { it.rank == last.second }
            val challengeChance = when {
                impossible -> 0.96f
                !truthful -> 0.72f
                else -> 0.24f
            }
            if (botChallenger != pendingSeat && challengerHand.isNotEmpty() && Random.nextFloat() < challengeChance) {
                triggerBluffCall(botChallenger, last.first, last.second, last.third)
            } else {
                finalizeBluffSafeSeat(pendingSeat, hands)
            }
            return@LaunchedEffect
        }
        // Once player 0 clears safely, skip seat 0 so remaining bots play until the last bluffer is caught
        if (activeSeat == 0 && hands.getOrElse(0) { emptyList() }.isEmpty() && hands.count { it.isNotEmpty() } >= 2) {
            delay(450L)
            activeSeat = findNextActiveBluffSeat(0, hands)
        }
    }

    fun nextGoFishSeat(from: Int, curHands: List<List<PlayingCard>>, oceanLeft: Int): Int {
        for (step in 1..effectivePlayers) {
            val s = (from + step) % effectivePlayers
            if (curHands.getOrElse(s) { emptyList() }.isNotEmpty()) return s
        }
        return if (oceanLeft > 0) (from + 1) % effectivePlayers else 0
    }

    LaunchedEffect(activeSeat, gameMode, hands, gfOcean.size, summaryInfo, pendingSummary, dealEpoch) {
        if (gameMode != GameMode.GO_FISH || activeSeat != 0 || summaryInfo != null || pendingSummary != null) return@LaunchedEffect
        if (hands.getOrNull(0)?.isEmpty() == true) {
            if (gfOcean.isNotEmpty()) {
                val drawn = gfOcean.first()
                gfOcean = gfOcean.drop(1)
                cardFlights.launchDrawToSeat("center", 0, card = drawn, startFaceUp = false, cardWidthDp = flightCardW)
                hands = hands.mapIndexed { i, h -> if (i == 0) listOf(drawn) else h }
                banner = "Hand empty — drew ${drawn.rank.label}${drawn.suit.symbol} from Ocean"
            } else if (hands.any { it.isNotEmpty() }) {
                activeSeat = nextGoFishSeat(0, hands, 0)
            } else {
                val win = gfBooks.indices.maxByOrNull { gfBooks[it].size } ?: 0
                val won = win == 0
                juice.trigger(
                    ribbon = if (won) "MOST BOOKS!" else "GAME OVER",
                    badge = "${gfBooks[win].size} BOOKS",
                    actor = seatLabel(win).substringBefore(" ").uppercase(),
                    points = gfBooks[win].size,
                    accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                    isPlayer = won,
                    tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                    fromKey = "arena",
                    toKey = "seat_$win",
                    soundEnabled = saveState.soundEnabled,
                    showScorePill = false
                )
                finishMatch(won, "${seatLabel(win)} won with ${gfBooks[win].size} books!", playOutcomeSound = false)
            }
        }
    }

    fun stepAndarBaharCard() {
        if (summaryInfo != null || pendingSummary != null || abRoundOver) return
        if (abNextIdx >= deck.size) {
            abRoundOver = true
            abLastDelta = "0"
            abDealerMood = ToonMood.IDLE
            abDealerSpeech = "Deck empty"
            abFlashResult = TableFlashResult(
                title = "PUSH · 0",
                detail = "Deck ended without match",
                kind = FlashResultKind.PUSH
            )
            CardSoundEngine.playPushChime(saveState.soundEnabled)
            return
        }
        val card = deck[abNextIdx++]
        val isAndar = abTurnAndar
        abTurnAndar = !abTurnAndar
        cardFlights.launch(
            fromKey = "ab_shoe",
            toKey = if (isAndar) "andar" else "bahar",
            card = card,
            startFaceUp = false,
            endFaceUp = true,
            cardWidthDp = flightCardW,
            durationMs = 230,
            glowColor = if (isAndar) Color(0xFF93C5FD) else Color(0xFFFCA5A5)
        )
        if (isAndar) abInside = abInside + card else abOutside = abOutside + card
        val targetRank = if (gameMode == GameMode.ANDAR_BAHAR) abMiddle.rank else abRank
        if (card.rank == targetRank) {
            val winSide = if (isAndar) "ANDAR" else "BAHAR"
            val won = abSide == winSide
            if (won) chips += abStake else chips = (chips - abStake).coerceAtLeast(0)
            val sideName = if (gameMode == GameMode.ANDAR_BAHAR) winSide else if (isAndar) "ULLAE" else "VELIAE"
            abRoundOver = true
            abLastDelta = if (won) "+$abStake" else "-$abStake"
            abDealerMood = if (won) ToonMood.SHOCK else ToonMood.HAPPY
            abDealerSpeech = if (won) "Nice pick!" else "House wins"
            abFlashResult = TableFlashResult(
                title = if (won) "$sideName WINS! +$abStake" else "$sideName WINS · -$abStake",
                detail = "${card.rank.label}${card.suit.symbol} matched on $sideName",
                kind = if (won) FlashResultKind.WIN else FlashResultKind.LOSS
            )
            banner = "${card.rank.label}${card.suit.symbol} landed on $sideName!"
            juice.trigger(
                ribbon = if (won) "$sideName!" else sideName,
                badge = "${card.rank.label}${card.suit.symbol} MATCH",
                actor = if (won) saveState.playerName.substringBefore(" ").uppercase() else "DEALER",
                points = abStake,
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.HEAVY else JuiceTier.LIGHT,
                fromKey = "arena",
                toKey = if (won) "seat_0" else "seat_dealer",
                soundEnabled = saveState.soundEnabled,
                pillTextOverride = if (won) "+₹$abStake" else "-₹$abStake"
            )
            onMatchFinished(won)
        }
    }

    // Auto-check Donkey / Spoons 4-of-a-kind + rival reflex slap/grab race
    val someoneHasFour = remember(hands, gameMode) {
        (gameMode == GameMode.DONKEY || gameMode == GameMode.SPOONS) && hands.any { PartyReflexEngine.hasFourOfAKind(it) }
    }

    fun buildDonkeyShowdown(winnerSeat: Int, loserSeat: Int): List<ShowdownSeatHand> {
        val isDonkey = gameMode == GameMode.DONKEY
        return (0 until effectivePlayers).map { s ->
            val h = hands.getOrElse(s) { emptyList() }
            val hasFour = PartyReflexEngine.hasFourOfAKind(h)
            val sub = when {
                s == winnerSeat && hasFour -> if (isDonkey) "First slap · 4-of-a-Kind" else "Grabbed Spoon · 4-of-a-Kind"
                s == winnerSeat -> if (isDonkey) "First slap" else "Grabbed Spoon"
                s == loserSeat -> if (isDonkey) "Donkey · Slowest" else "Missed Spoon"
                hasFour -> "4-of-a-Kind"
                else -> "Safe"
            }
            ShowdownSeatHand(
                name = shortSeat(s),
                cards = h,
                scoreLabel = if (hasFour) "4-of-a-Kind" else "${h.size} cards",
                isWinner = s == winnerSeat,
                subtitle = sub
            )
        }
    }

    fun resolveDonkeyOrSpoonsSlap(slapperSeat: Int) {
        if (donkeySlapResolved || summaryInfo != null || pendingSummary != null) return
        donkeySlapResolved = true
        val isDonkey = gameMode == GameMode.DONKEY
        val slapperWon = slapperSeat == 0
        val loserSeat = if (slapperWon) {
            val nonFourRivals = (1 until effectivePlayers).filter { !PartyReflexEngine.hasFourOfAKind(hands.getOrElse(it) { emptyList() }) }
            nonFourRivals.randomOrNull() ?: if (effectivePlayers > 1) Random.nextInt(1, effectivePlayers) else 0
        } else {
            0
        }
        rivalActionTag = if (slapperWon) {
            loserSeat to (if (isDonkey) "Donkey!" else "No spoon!")
        } else {
            slapperSeat to (if (isDonkey) "Slapped first!" else "Grabbed spoon!")
        }
        juice.trigger(
            ribbon = when {
                slapperWon && isDonkey -> "NOT DONKEY!"
                slapperWon -> "SPOON GRAB!"
                isDonkey -> "DONKEY!"
                else -> "TOO SLOW!"
            },
            actor = if (slapperWon) "YOU" else shortSeat(slapperSeat).uppercase(),
            points = 1,
            accent = if (slapperWon) DeckColors.GoldAccent else DeckColors.RoseLoss,
            isPlayer = slapperWon,
            tier = if (slapperWon) JuiceTier.SLAM else JuiceTier.HEAVY,
            fromKey = "arena",
            toKey = "seat_$slapperSeat",
            soundEnabled = saveState.soundEnabled,
            showScorePill = false
        )
        val detail = when {
            slapperWon && isDonkey -> "You slapped first — ${shortSeat(loserSeat)} is the Donkey!"
            slapperWon -> "You grabbed a Spoon first — ${shortSeat(loserSeat)} missed out!"
            isDonkey -> "${shortSeat(slapperSeat)} slapped first — you are the Donkey!"
            else -> "${shortSeat(slapperSeat)} grabbed the Spoon first — too slow!"
        }
        finishMatch(
            won = slapperWon,
            text = detail,
            showdown = buildDonkeyShowdown(slapperSeat, loserSeat),
            playOutcomeSound = false
        )
    }

    LaunchedEffect(someoneHasFour, gameMode, dealEpoch, summaryInfo, pendingSummary, donkeySlapResolved) {
        if (!someoneHasFour || donkeySlapResolved || summaryInfo != null || pendingSummary != null) return@LaunchedEffect
        val isDonkey = gameMode == GameMode.DONKEY
        playerMood = ToonMood.SHOCK
        CardSoundEngine.playTrumpChime(saveState.soundEnabled)
        banner = if (isDonkey) "4-of-a-Kind! SLAP NOW before rivals!" else "4-of-a-Kind! GRAB A SPOON now!"
        val reactionMs = when (difficulty) {
            BotDifficulty.CASUAL -> Random.nextLong(2600L, 3400L)
            BotDifficulty.TACTICAL -> Random.nextLong(1750L, 2400L)
            BotDifficulty.GRANDMASTER -> Random.nextLong(1150L, 1650L)
        }
        delay(reactionMs)
        if (!donkeySlapResolved && summaryInfo == null && pendingSummary == null && effectivePlayers > 1) {
            val botWithFour = (1 until effectivePlayers).firstOrNull { PartyReflexEngine.hasFourOfAKind(hands.getOrElse(it) { emptyList() }) }
            val fastBot = botWithFour ?: Random.nextInt(1, effectivePlayers)
            resolveDonkeyOrSpoonsSlap(fastBot)
        }
    }

    // Pair Dodging (Gulam Chor & Old Maid) bot loop
    LaunchedEffect(activeSeat, gameMode, summaryInfo, pendingSummary, dealEpoch, gfTurnNonce, bluffPendingCall, bluffPendingFinalSeat, pairDodgePendingNextSeat) {
        if (summaryInfo != null || pendingSummary != null || bluffPendingCall != null || bluffPendingFinalSeat != null || pairDodgePendingNextSeat != null || activeSeat == 0) return@LaunchedEffect
        when (gameMode) {
            GameMode.GULAM_CHOR, GameMode.OLD_MAID -> {
                delay(maxOf(850L, pacing.thinkMs))
                // Find previous non-empty neighbor to draw from
                var donor = (activeSeat - 1 + effectivePlayers) % effectivePlayers
                var checks = 0
                while (hands[donor].isEmpty() && checks < effectivePlayers) {
                    donor = (donor - 1 + effectivePlayers) % effectivePlayers
                    checks++
                }
                if (donor != activeSeat && hands[donor].isNotEmpty()) {
                    val donorHand = hands[donor]
                    val drawIdx = PartyReflexEngine.choosePairDodgeDrawIndex(
                        donorSize = donorHand.size,
                        difficulty = difficulty,
                        lastPickedIndex = pairDodgeLastPickedSlot[activeSeat],
                        donorUnshuffledInsertIndex = pairDodgeUnshuffledInsert[donor]
                    )
                    val drawn = donorHand[drawIdx]
                    pairDodgeLastPickedSlot = pairDodgeLastPickedSlot + (activeSeat to drawIdx)
                    // Reveal drawn card briefly only to the victim (player) so rivals' secret draws stay hidden
                    val victimIsPlayer = donor == 0
                    cardFlights.launch(
                        fromKey = "seat_$donor",
                        toKey = "seat_$activeSeat",
                        card = if (victimIsPlayer) drawn else null,
                        startFaceUp = victimIsPlayer,
                        endFaceUp = false,
                        cardWidthDp = flightCardW,
                        durationMs = 420
                    )
                    if (victimIsPlayer) {
                        CardSoundEngine.playCardFlip(saveState.soundEnabled)
                    }
                    val nextDonor = donorHand.filterIndexed { i, _ -> i != drawIdx }
                    val botBaseHand = hands[activeSeat]
                    val insertPos = if (difficulty == BotDifficulty.CASUAL) {
                        botBaseHand.size
                    } else {
                        Random.nextInt(botBaseHand.size + 1)
                    }
                    val withDrawn = botBaseHand.toMutableList().apply { add(insertPos, drawn) }
                    val dropResult = PartyReflexEngine.dropPairsDetailed(withDrawn, shuffleRemaining = false)
                    var nextReceiver = dropResult.remaining
                    val droppedPair = dropResult.droppedPairs.lastOrNull()
                    if (droppedPair != null) {
                        CardSoundEngine.playRunClear(saveState.soundEnabled)
                    }

                    // Fair human-like hand rotation/shuffle so rivals cannot memorize the thief card slot
                    val arrangeAction = PartyReflexEngine.chooseBotPostTurnArrangement(difficulty, nextReceiver.size)
                    val arrangeTag = when (arrangeAction) {
                        HandArrangementAction.SHUFFLE -> {
                            nextReceiver = PartyReflexEngine.shuffleHand(nextReceiver)
                            pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (activeSeat to null)
                            "Shuffled"
                        }
                        HandArrangementAction.ROTATE_LEFT -> {
                            nextReceiver = PartyReflexEngine.rotateHand(nextReceiver, 1)
                            pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (activeSeat to null)
                            "Rotated"
                        }
                        HandArrangementAction.ROTATE_RIGHT -> {
                            nextReceiver = PartyReflexEngine.rotateHand(nextReceiver, -1)
                            pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (activeSeat to null)
                            "Rotated"
                        }
                        null -> {
                            pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (
                                activeSeat to if (droppedPair == null) insertPos else null
                            )
                            null
                        }
                    }

                    // If donor lost a card, invalidate any stale insert-index tell inside donor's hand
                    pairDodgeUnshuffledInsert[donor]?.let { trackedIdx ->
                        val nextTracked = when {
                            drawIdx == trackedIdx -> null
                            drawIdx < trackedIdx -> trackedIdx - 1
                            else -> trackedIdx
                        }
                        pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (donor to nextTracked)
                    }

                    hands = hands.mapIndexed { i, h ->
                        when (i) { donor -> nextDonor; activeSeat -> nextReceiver; else -> h }
                    }
                    val actorName = shortSeat(activeSeat)
                    val donorText = if (victimIsPlayer) "your card" else shortSeat(donor)
                    val pairText = droppedPair?.let { "${it.first.rank.label}${it.first.suit.symbol} + ${it.second.rank.label}${it.second.suit.symbol}" }
                    val headline = when {
                        victimIsPlayer && droppedPair != null ->
                            "$actorName took your ${drawn.rank.label}${drawn.suit.symbol} & paired ${drawn.rank.label}s!"
                        victimIsPlayer ->
                            "$actorName took your ${drawn.rank.label}${drawn.suit.symbol} (kept)"
                        droppedPair != null ->
                            "$actorName drew from $donorText & cleared ${droppedPair.first.rank.label}s!"
                        else ->
                            "$actorName drew from $donorText (no pair)"
                    }
                    val tagBase = when {
                        victimIsPlayer -> "Took ${drawn.rank.label}${drawn.suit.symbol}"
                        droppedPair != null -> "Pair ${droppedPair.first.rank.label}s!"
                        else -> "Drew · $donorText"
                    }
                    rivalActionTag = activeSeat to (if (arrangeTag != null) "$tagBase · $arrangeTag" else tagBase)
                    banner = if (pairText != null) "$headline" else "$actorName drew from ${if (victimIsPlayer) "you" else shortSeat(donor)}"
                    pairDodgeReveal = PairDodgeReveal(
                        headline = headline,
                        sublabel = when {
                            arrangeTag != null -> "$actorName ${arrangeTag.lowercase()} their hand"
                            victimIsPlayer && droppedPair == null -> "Card left your hand"
                            droppedPair != null -> "Pair discarded face-up"
                            else -> "Drawn card kept hidden"
                        },
                        revealCard = if (victimIsPlayer) drawn else null,
                        matchedPair = droppedPair,
                        isSecret = !victimIsPlayer && droppedPair == null,
                        involvesPlayer = victimIsPlayer
                    )
                }
                val nonEmpty = hands.count { it.isNotEmpty() }
                if (nonEmpty <= 1) {
                    delay(maxOf(1100L, pacing.cardActionMs + 350L))
                    val loser = hands.indexOfFirst { it.isNotEmpty() }.coerceAtLeast(0)
                    val thief = if (gameMode == GameMode.GULAM_CHOR) "Gulam Chor ♠J" else "Old Maid ♠Q"
                    val won = loser != 0
                    juice.trigger(
                        ribbon = if (won) "SAFE!" else if (gameMode == GameMode.GULAM_CHOR) "GULAM CHOR!" else "OLD MAID!",
                        actor = shortSeat(loser).uppercase(),
                        points = 1,
                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                        isPlayer = won,
                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                        fromKey = "arena",
                        toKey = "seat_$loser",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(
                        won,
                        "${if (loser == 0) "You are" else "${shortSeat(loser)} is"} stuck with the $thief!",
                        showdown = listOf(ShowdownSeatHand(shortSeat(loser), hands[loser], thief, isWinner = false, subtitle = "Odd card")),
                        playOutcomeSound = false
                    )
                } else {
                    var next = (activeSeat + 1) % effectivePlayers
                    var guard = 0
                    while (hands[next].isEmpty() && guard < effectivePlayers) {
                        next = (next + 1) % effectivePlayers; guard++
                    }
                    pairDodgePendingNextSeat = next
                }
            }

            GameMode.GO_FISH -> {
                delay(720L)
                var h = hands[activeSeat]
                if (h.isEmpty() && gfOcean.isNotEmpty()) {
                    val drawn = gfOcean.first(); gfOcean = gfOcean.drop(1)
                    cardFlights.launchDrawToSeat("center", activeSeat, cardWidthDp = flightCardW)
                    hands = hands.mapIndexed { i, x -> if (i == activeSeat) listOf(drawn) else x }
                    rivalActionTag = activeSeat to "Drew Ocean"
                    gfTurnNonce += 1
                    return@LaunchedEffect
                }
                var extraTurn = false
                if (h.isNotEmpty()) {
                    val askRank = h.random().rank
                    val targets = (0 until effectivePlayers).filter { it != activeSeat && hands[it].isNotEmpty() }
                    val target = targets.randomOrNull()
                    if (target != null) {
                        val matching = hands[target].filter { it.rank == askRank }
                        if (matching.isNotEmpty()) {
                            matching.forEachIndexed { idx, c ->
                                cardFlights.launch(fromKey = "seat_$target", toKey = "seat_$activeSeat", card = c, startFaceUp = true, endFaceUp = true, delayMs = idx * 45, cardWidthDp = flightCardW)
                            }
                            val (newRec, newBooks) = PartyReflexEngine.extractFourBooks(h + matching)
                            val remTarget = hands[target].filterNot { it.rank == askRank }
                            hands = hands.mapIndexed { i, x -> when (i) { activeSeat -> newRec; target -> remTarget; else -> x } }
                            if (newBooks.isNotEmpty()) {
                                gfBooks = gfBooks.mapIndexed { i, b -> if (i == activeSeat) b + newBooks else b }
                                juice.trigger(
                                    ribbon = "BOOK!",
                                    badge = newBooks.joinToString(",") { it.label },
                                    actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                                    points = newBooks.size,
                                    accent = DeckColors.GoldAccent,
                                    isPlayer = false,
                                    tier = JuiceTier.HEAVY,
                                    fromKey = "arena",
                                    toKey = "seat_$activeSeat",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            }
                            rivalActionTag = activeSeat to "Took ${matching.size}× ${askRank.label}"
                            banner = "${seatLabel(activeSeat)} took ${matching.size}× ${askRank.label} from ${seatLabel(target)} — goes again!"
                            extraTurn = true
                        } else if (gfOcean.isNotEmpty()) {
                            val fished = gfOcean.first(); gfOcean = gfOcean.drop(1)
                            cardFlights.launchDrawToSeat("center", activeSeat, cardWidthDp = flightCardW)
                            val (newRec, newBooks) = PartyReflexEngine.extractFourBooks(h + fished)
                            hands = hands.mapIndexed { i, x -> if (i == activeSeat) newRec else x }
                            if (newBooks.isNotEmpty()) {
                                gfBooks = gfBooks.mapIndexed { i, b -> if (i == activeSeat) b + newBooks else b }
                                juice.trigger(
                                    ribbon = "BOOK!",
                                    badge = newBooks.joinToString(",") { it.label },
                                    actor = seatLabel(activeSeat).substringBefore(" ").uppercase(),
                                    points = newBooks.size,
                                    accent = DeckColors.GoldAccent,
                                    isPlayer = false,
                                    tier = JuiceTier.HEAVY,
                                    fromKey = "arena",
                                    toKey = "seat_$activeSeat",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            }
                            if (fished.rank == askRank) {
                                extraTurn = true
                                rivalActionTag = activeSeat to "Fished ${askRank.label}!"
                                banner = "${seatLabel(activeSeat)} fished ${askRank.label} — goes again!"
                            } else {
                                rivalActionTag = activeSeat to "Go Fish!"
                                banner = "${seatLabel(activeSeat)} asked ${seatLabel(target)} for ${askRank.label} → Go Fish!"
                            }
                        }
                    }
                }
                if (hands.all { it.isEmpty() } && gfOcean.isEmpty()) {
                    val winner = gfBooks.indices.maxByOrNull { gfBooks[it].size } ?: 0
                    val won = winner == 0
                    juice.trigger(
                        ribbon = if (won) "MOST BOOKS!" else "GAME OVER",
                        badge = "${gfBooks[winner].size} BOOKS",
                        actor = seatLabel(winner).substringBefore(" ").uppercase(),
                        points = gfBooks[winner].size,
                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                        isPlayer = won,
                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                        fromKey = "arena",
                        toKey = "seat_$winner",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(won, "${seatLabel(winner)} collected the most 4-books (${gfBooks[winner].size})!", playOutcomeSound = false)
                } else if (extraTurn && (hands[activeSeat].isNotEmpty() || gfOcean.isNotEmpty())) {
                    gfTurnNonce += 1
                } else {
                    activeSeat = nextGoFishSeat(activeSeat, hands, gfOcean.size)
                }
            }

            GameMode.BLUFF -> {
                delay(700L)
                val h = hands[activeSeat]
                if (h.isNotEmpty()) {
                    // Decide whether to challenge previous player's claim (impossible count = instant call!)
                    val prev = bluffLastPlay
                    if (prev != null) {
                        val myMatchingCount = h.count { it.rank == prev.second }
                        val impossibleClaim = prev.third.size + myMatchingCount > 4
                        val callChance = when {
                            impossibleClaim -> 0.96f
                            prev.third.size >= 4 -> 0.58f
                            prev.third.size == 3 -> 0.36f
                            else -> 0.18f
                        }
                        if (Random.nextFloat() < callChance) {
                            triggerBluffCall(activeSeat, prev.first, prev.second, prev.third)
                            return@LaunchedEffect
                        }
                    }
                    val claim = bluffLastPlay?.second ?: h.groupBy { it.rank }.maxByOrNull { it.value.size }?.key ?: h.random().rank
                    val sameRank = h.filter { it.rank == claim }.take(4)
                    val others = h.filter { it.rank != claim }
                    val played = if (sameRank.isNotEmpty()) {
                        // Occasionally slip in an extra bluff card alongside real ones for excitement (max 4 total)
                        if (sameRank.size < 4 && others.isNotEmpty() && Random.nextFloat() < 0.24f) {
                            (sameRank + others.take(1)).take(4)
                        } else {
                            sameRank
                        }
                    } else {
                        val bluffCount = when {
                            h.size >= 10 && Random.nextFloat() < 0.08f -> minOf(4, h.size)
                            h.size >= 7 && Random.nextFloat() < 0.16f -> minOf(3, h.size)
                            h.size >= 4 && Random.nextFloat() < 0.34f -> 2
                            else -> 1
                        }
                        h.shuffled().take(bluffCount.coerceIn(1, 4))
                    }
                    val rem = h.toMutableList().apply { played.forEach { remove(it) } }
                    hands = hands.mapIndexed { i, x -> if (i == activeSeat) rem else x }
                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                    played.forEachIndexed { idx, _ ->
                        cardFlights.launch(fromKey = "seat_$activeSeat", toKey = "center", startFaceUp = false, endFaceUp = false, delayMs = idx * 45, cardWidthDp = flightCardW)
                    }
                    bluffPile = bluffPile + played
                    bluffLastPlay = Triple(activeSeat, claim, played)
                    bluffClaimRank = claim
                    rivalActionTag = activeSeat to "${played.size}× ${claim.label}"
                    banner = "${seatLabel(activeSeat)} placed ${played.size}× ${claim.label} face-down"
                    if (rem.isEmpty()) {
                        bluffPendingFinalSeat = activeSeat
                        banner = "${seatLabel(activeSeat)} placed their FINAL ${played.size}× ${claim.label}! Call Bluff or Let Out?"
                        return@LaunchedEffect
                    }
                }
                activeSeat = findNextActiveBluffSeat(activeSeat, hands)
            }

            else -> {}
        }
    }

    // Real-Time / Reflex Bot Loops for Speed, Slapjack, Snap, Spoons
    LaunchedEffect(gameMode, dealEpoch, summaryInfo, pendingSummary) {
        if (summaryInfo != null || pendingSummary != null) return@LaunchedEffect
        if (gameMode == GameMode.SPEED) {
            while (summaryInfo == null && pendingSummary == null) {
                delay(1250L)
                val botH = hands[1].toMutableList()
                val p0 = speedPiles[0]; val p1 = speedPiles[1]
                val idx = botH.indexOfFirst { CasinoSolitaireEngine.isPlusMinusWrap(it.rank, p0.rank) || CasinoSolitaireEngine.isPlusMinusWrap(it.rank, p1.rank) }
                if (idx >= 0) {
                    val c = botH.removeAt(idx)
                    val target = if (CasinoSolitaireEngine.isPlusMinusWrap(c.rank, p0.rank)) 0 else 1
                    speedPiles = speedPiles.mapIndexed { i, p -> if (i == target) c else p }
                    if (botH.size < 5 && speedReserves[1].isNotEmpty()) {
                        botH.add(speedReserves[1].first())
                        speedReserves = listOf(speedReserves[0], speedReserves[1].drop(1))
                    }
                    hands = listOf(hands[0], botH)
                    rivalActionTag = 1 to "Played ${c.rank.label}${c.suit.symbol}"
                    if (botH.isEmpty() && speedReserves[1].isEmpty()) {
                        juice.trigger(
                            ribbon = "TOO SLOW!",
                            actor = seatLabel(1).substringBefore(" ").uppercase(),
                            points = 1,
                            accent = DeckColors.RoseLoss,
                            isPlayer = false,
                            tier = JuiceTier.HEAVY,
                            fromKey = "arena",
                            toKey = "seat_1",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        finishMatch(false, "${seatLabel(1)} finished all Speed cards first!", playOutcomeSound = false)
                    }
                }
            }
        } else if (gameMode == GameMode.SLAPJACK || gameMode == GameMode.SNAP) {
            while (summaryInfo == null && pendingSummary == null) {
                delay(950L)
                val seat = activeSeat
                val h = hands[seat]
                if (h.isNotEmpty()) {
                    val top = h.first()
                    hands = hands.mapIndexed { i, x -> if (i == seat) x.drop(1) else x }
                    cardFlights.launchSeatPlay(seat, "center", card = top, cardWidthDp = flightCardW)
                    reflexPile = reflexPile + top
                    banner = "${seatLabel(seat)} flipped ${top.rank.label}${top.suit.symbol}"
                    val triggered = if (gameMode == GameMode.SLAPJACK) top.rank == Rank.JACK
                    else reflexPile.size >= 2 && reflexPile[reflexPile.lastIndex].rank == reflexPile[reflexPile.lastIndex - 1].rank
                    if (triggered) {
                        banner = if (gameMode == GameMode.SLAPJACK) "JACK! SLAP NOW!" else "MATCH! SNAP NOW!"
                        delay(1100L) // Grace window for human tap
                        if (reflexPile.isNotEmpty() && summaryInfo == null && pendingSummary == null) {
                            val botIdx = (1 until effectivePlayers).random()
                            hands = hands.mapIndexed { i, x -> if (i == botIdx) x + reflexPile else x }
                            val scooped = reflexPile.size
                            reflexPile = emptyList()
                            rivalActionTag = botIdx to "Won pile!"
                            banner = "${seatLabel(botIdx)} slapped first & scooped the pile!"
                            juice.trigger(
                                ribbon = "SCOOPED!",
                                badge = "$scooped CARDS",
                                actor = seatLabel(botIdx).substringBefore(" ").uppercase(),
                                points = scooped,
                                accent = DeckColors.RoseLoss,
                                isPlayer = false,
                                tier = JuiceTier.MEDIUM,
                                fromKey = "arena",
                                toKey = "seat_$botIdx",
                                soundEnabled = saveState.soundEnabled,
                                showScorePill = false
                            )
                        }
                    }
                }
                val winners = hands.indices.filter { hands[it].isNotEmpty() }
                if (winners.size == 1) {
                    val won = winners[0] == 0
                    juice.trigger(
                        ribbon = if (won) "${gameMode.title.uppercase()} WIN!" else "GAME OVER",
                        actor = seatLabel(winners[0]).substringBefore(" ").uppercase(),
                        points = 1,
                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                        isPlayer = won,
                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                        fromKey = "arena",
                        toKey = "seat_${winners[0]}",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(won, "${seatLabel(winners[0])} won ${gameMode.title}!", playOutcomeSound = false)
                } else if (winners.isEmpty() && reflexPile.isNotEmpty()) {
                    val shuffled = reflexPile.shuffled()
                    hands = List(effectivePlayers) { s -> shuffled.filterIndexed { idx, _ -> idx % effectivePlayers == s } }
                    reflexPile = emptyList()
                    banner = "All hands empty — pile reshuffled!"
                }
                activeSeat = (activeSeat + 1) % effectivePlayers
            }
        }
    }

    val playerHand = hands.getOrElse(0) { emptyList() }
    val handKeys = remember(playerHand) { stableCardKeys(playerHand) }

    val isDealerPartyGame = gameMode == GameMode.ANDAR_BAHAR || gameMode == GameMode.MANGATHA
    val seatPartition = remember(gameMode, effectivePlayers, isLandscape) {
        if (isDealerPartyGame) RivalSeatPartition(null, emptyList(), null)
        else partitionRivalSeats(effectivePlayers, isLandscape)
    }
    val rivalPodSize = when {
        !isLandscape -> 82.dp
        seatPartition.topSeats.size >= 2 -> 68.dp
        else -> 76.dp
    }

    @Composable
    fun PartySeatWidget(s: Int, speechAlign: Alignment.Horizontal = Alignment.CenterHorizontally, compact: Boolean = false) {
        val seatAvatar = rivalAvatars[(s - 1) % rivalAvatars.size]
        val statText = when (gameMode) {
            GameMode.GO_FISH -> "${gfBooks[s].size}b"
            GameMode.SPEED -> "${speedReserves[1].size} res"
            else -> "${hands.getOrNull(s)?.size ?: 0}c"
        }
        val canActParty = summaryInfo == null && pendingSummary == null
        val seatTurn = when (gameMode) {
            GameMode.GO_FISH -> (activeSeat == s || (activeSeat == 0 && gfAskRank != null)) && canActParty
            GameMode.DONKEY, GameMode.SPOONS -> someoneHasFour && !donkeySlapResolved && PartyReflexEngine.hasFourOfAKind(hands.getOrNull(s).orEmpty()) && canActParty
            GameMode.SPEED -> canActParty
            GameMode.WAR -> false
            else -> activeSeat == s && canActParty
        }
        val seatMood = when {
            gameMode in setOf(GameMode.DONKEY, GameMode.SPOONS) -> if (someoneHasFour && !donkeySlapResolved) ToonMood.SHOCK else ToonMood.IDLE
            gameMode == GameMode.SPEED -> ToonMood.THINK
            seatTurn -> ToonMood.THINK
            else -> ToonMood.IDLE
        }
        val goFishClickable = gameMode == GameMode.GO_FISH && activeSeat == 0 && (hands.getOrNull(s)?.isNotEmpty() == true)
        Box(
            modifier = if (gameMode == GameMode.GO_FISH) {
                Modifier.clickable(enabled = goFishClickable) {
                    val rank = gfAskRank
                    if (rank == null) {
                        banner = "Tap a card in your hand first to pick a rank to ask!"
                        return@clickable
                    }
                    val matching = hands[s].filter { it.rank == rank }
                    if (matching.isNotEmpty()) {
                        matching.forEachIndexed { idx, c ->
                            cardFlights.launch(fromKey = "seat_$s", toKey = "seat_0", card = c, startFaceUp = true, endFaceUp = true, delayMs = idx * 45, cardWidthDp = flightCardW)
                        }
                        val (newSelf, books) = PartyReflexEngine.extractFourBooks(hands[0] + matching)
                        val remRival = hands[s].filterNot { it.rank == rank }
                        hands = hands.mapIndexed { i, h -> when (i) { 0 -> newSelf; s -> remRival; else -> h } }
                        if (books.isNotEmpty()) {
                            gfBooks = gfBooks.mapIndexed { i, b -> if (i == 0) b + books else b }
                            juice.trigger(
                                ribbon = "BOOK!",
                                badge = books.joinToString(",") { it.label },
                                actor = saveState.playerName.substringBefore(" ").uppercase(),
                                points = books.size,
                                accent = DeckColors.GoldAccent,
                                isPlayer = true,
                                tier = JuiceTier.HEAVY,
                                fromKey = "arena",
                                toKey = "seat_0",
                                soundEnabled = saveState.soundEnabled,
                                showScorePill = false
                            )
                        }
                        banner = "Score! Got ${matching.size}× ${rank.label} from ${seatLabel(s)} — Go again!"
                    } else {
                        var lucky = false
                        if (gfOcean.isNotEmpty()) {
                            val fished = gfOcean.first(); gfOcean = gfOcean.drop(1)
                            cardFlights.launchDrawToSeat("center", 0, card = fished, startFaceUp = false, cardWidthDp = flightCardW)
                            val (newSelf, books) = PartyReflexEngine.extractFourBooks(hands[0] + fished)
                            hands = hands.mapIndexed { i, h -> if (i == 0) newSelf else h }
                            if (books.isNotEmpty()) {
                                gfBooks = gfBooks.mapIndexed { i, b -> if (i == 0) b + books else b }
                                juice.trigger(
                                    ribbon = "BOOK!",
                                    badge = books.joinToString(",") { it.label },
                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                    points = books.size,
                                    accent = DeckColors.GoldAccent,
                                    isPlayer = true,
                                    tier = JuiceTier.HEAVY,
                                    fromKey = "arena",
                                    toKey = "seat_0",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            }
                            if (fished.rank == rank) {
                                lucky = true
                                banner = "Lucky fish ${fished.rank.label}${fished.suit.symbol} — Go again!"
                            } else {
                                banner = "Go Fish! Fished ${fished.rank.label}${fished.suit.symbol}"
                            }
                        }
                        if (!lucky) activeSeat = nextGoFishSeat(0, hands, gfOcean.size)
                    }
                    gfAskRank = null
                    if (hands.all { it.isEmpty() } && gfOcean.isEmpty()) {
                        val win = gfBooks.indices.maxByOrNull { gfBooks[it].size } ?: 0
                        val won = win == 0
                        juice.trigger(
                            ribbon = if (won) "MOST BOOKS!" else "GAME OVER",
                            badge = "${gfBooks[win].size} BOOKS",
                            actor = seatLabel(win).substringBefore(" ").uppercase(),
                            points = gfBooks[win].size,
                            accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                            isPlayer = won,
                            tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                            fromKey = "arena",
                            toKey = "seat_$win",
                            soundEnabled = saveState.soundEnabled,
                            showScorePill = false
                        )
                        finishMatch(won, "${seatLabel(win)} won with ${gfBooks[win].size} books!", playOutcomeSound = false)
                    }
                }
            } else {
                Modifier
            }
        ) {
            val seatSpeech = rivalActionTag?.takeIf { it.first == s }?.second
                ?: if (seatTurn && gameMode !in setOf(GameMode.DONKEY, GameMode.SPOONS, GameMode.SPEED)) "Playing..." else null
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
                statLabel = statText,
                cardCount = hands.getOrNull(s)?.size ?: 0,
                mood = seatMood,
                isTurn = seatTurn,
                speech = seatSpeech,
                avatarSize = if (compact) rivalPodSize else 80.dp,
                compactHorizontal = compact,
                speechAlignment = speechAlign,
                allowTapEmote = gameMode != GameMode.GO_FISH,
                roomBlendEnabled = isLandscape,
                anchorNameplateTight = isLandscape,
                showChairBack = showChair,
                chairLeanBias = leanBias,
                modifier = Modifier.cardFlightAnchor("seat_$s").tableJuiceAnchor(juice, "seat_$s")
            )
        }
    }

    val dealerAvatar = rivalAvatars[0]

    BackHandler(onBack = onExitLobby)

    Box(modifier = Modifier.fillMaxSize().tableJuiceRoot(juice)) {
    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        roomTheme = saveState.roomTheme,
        isLandscape = isLandscape,
        flightController = cardFlights,
        tableStyle = gameMode.portraitTableStyle(),
        feltBadgeText = when (gameMode) {
            GameMode.ANDAR_BAHAR -> "Inside · Outside"
            GameMode.MANGATHA -> "Ullae · Veliae"
            else -> null
        },
        topRailNameplate = if (isDealerPartyGame) {
            {
                BrassRailNameplate(
                    name = "${dealerAvatar.displayName.substringBefore(" ")} · Dealer",
                    badgeText = "${52 - abNextIdx} left"
                )
            }
        } else null,
        headerContent = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onExitLobby, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(17.dp))
                }
                Column {
                    SuitRichText(
                        text = gameMode.title,
                        color = DeckColors.GoldAccent,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    SuitRichText(
                        text = if (isDealerPartyGame) {
                            "${LocalRoomTheme.current.displayTitle()} · ${if (gameMode == GameMode.ANDAR_BAHAR) "Inside / Outside" else "Ullae / Veliae"}"
                        } else {
                            banner
                        },
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            ParlorTableMenuButton(
                seatCounts = if (gameMode.allowedSeatCounts().size > 1) gameMode.allowedSeatCounts() else emptyList(),
                selectedSeatCount = effectivePlayers,
                onSelectSeatCount = { onSelectPlayerCount(it) },
                onNewDeal = { dealEpoch += 1 },
                onOpenRules = { rulesOpen = true },
                onExitLobby = onExitLobby
            )
        },
        topSeatsContent = when {
            isDealerPartyGame -> {
                {
                    RivalSeatPod(
                        avatar = dealerAvatar,
                        displayName = "${dealerAvatar.displayName.substringBefore(" ")} · Dealer",
                        statLabel = "${52 - abNextIdx} left",
                        cardCount = 0,
                        mood = abDealerMood,
                        isTurn = false,
                        speech = abDealerSpeech,
                        avatarSize = if (isLandscape) 124.dp else 118.dp,
                        compactHorizontal = false,
                        allowTapEmote = true,
                        hideMiniCardBadge = true,
                        hideThinkingDots = true,
                        roomBlendEnabled = true,
                        anchorNameplateTight = true,
                        preserveFullName = true,
                        hideNameplate = true,
                        speechBesideAvatar = true,
                        allowLandscapeHeroSize = isLandscape,
                        modifier = Modifier.cardFlightAnchor("seat_dealer").tableJuiceAnchor(juice, "seat_dealer")
                    )
                }
            }
            seatPartition.topSeats.isNotEmpty() -> {
                {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (seatPartition.topSeats.size == 1) Arrangement.Center else Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        seatPartition.topSeats.forEach { s ->
                            PartySeatWidget(s = s, compact = isLandscape && seatPartition.topSeats.size >= 2)
                        }
                    }
                }
            }
            else -> null
        },
        leftSeatContent = seatPartition.leftSeat?.let { lSeat ->
            { PartySeatWidget(s = lSeat, speechAlign = Alignment.Start) }
        },
        rightSeatContent = seatPartition.rightSeat?.let { rSeat ->
            { PartySeatWidget(s = rSeat, speechAlign = Alignment.End) }
        },
        playerSeatContent = {
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = playerMood,
                isTurn = if (gameMode == GameMode.DONKEY || gameMode == GameMode.SPOONS) {
                    someoneHasFour && !donkeySlapResolved && PartyReflexEngine.hasFourOfAKind(playerHand) && summaryInfo == null && pendingSummary == null
                } else {
                    activeSeat == 0 && summaryInfo == null && pendingSummary == null
                },
                speech = playerSpeech,
                avatarSize = if (isLandscape) 72.dp else 84.dp,
                modifier = Modifier.cardFlightAnchor("seat_0").tableJuiceAnchor(juice, "seat_0")
            )
        },
        bottomDockContent = {
            if (isDealerPartyGame) {
                val isAB = gameMode == GameMode.ANDAR_BAHAR
                val sideLabel = if (isAB) abSide else if (abSide == "ANDAR") "ULLAE" else "VELIAE"
                CasinoConsoleBar(
                    bankrollText = "₹${formatCasinoChips(chips)}",
                    stakeText = "$sideLabel ₹$abStake",
                    statusLabel = "Last Hand",
                    statusValue = abLastDelta
                )
            } else {
                val isPairDodgeMode = gameMode == GameMode.GULAM_CHOR || gameMode == GameMode.OLD_MAID
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (isPairDodgeMode && playerHand.size >= 2) {
                        val thiefRank = if (gameMode == GameMode.GULAM_CHOR) Rank.JACK else Rank.QUEEN
                        val holdsThiefCandidate = playerHand.any { it.rank == thiefRank }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val leftNote = when {
                                pairDodgeHandFeedback != null -> pairDodgeHandFeedback!!
                                holdsThiefCandidate -> "${playerHand.size} cards · Hold ${thiefRank.label}? Rotate/Shuffle"
                                else -> "${playerHand.size} cards · ${if (activeSeat == 0) "Your turn" else "${shortSeat(activeSeat)}'s turn"}"
                            }
                            Text(
                                text = leftNote,
                                color = when {
                                    pairDodgeHandFeedback != null -> DeckColors.EmeraldHighlight
                                    holdsThiefCandidate -> DeckColors.GoldAccent
                                    else -> Color.White.copy(alpha = 0.82f)
                                },
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 6.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.48f),
                                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier.clickable {
                                        hands = hands.mapIndexed { i, h ->
                                            if (i == 0) PartyReflexEngine.rotateHand(h, 1) else h
                                        }
                                        pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (0 to null)
                                        pairDodgeHandFeedback = "Hand rotated!"
                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(12.dp))
                                        Text("Rotate", color = DeckColors.GoldAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.48f),
                                    border = BorderStroke(1.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.65f)),
                                    modifier = Modifier.clickable {
                                        hands = hands.mapIndexed { i, h ->
                                            if (i == 0) PartyReflexEngine.shuffleHand(h) else h
                                        }
                                        pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (0 to null)
                                        pairDodgeHandFeedback = "Hand shuffled!"
                                        CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Icon(Icons.Filled.Shuffle, contentDescription = null, tint = DeckColors.EmeraldHighlight, modifier = Modifier.size(12.dp))
                                        Text("Shuffle", color = DeckColors.EmeraldHighlight, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
                            contentPadding = PaddingValues(top = if (isPairDodgeMode) 6.dp else 16.dp, bottom = 4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(playerHand, key = { idx, _ -> handKeys.getOrElse(idx) { idx.toString() } }) { idx, card ->
                        val cardKey = handKeys.getOrElse(idx) { idx.toString() }
                        val selected = (gameMode == GameMode.BLUFF && idx in bluffSelected) || (gameMode == GameMode.GO_FISH && gfAskRank == card.rank)
                        val canPassDonkey = !someoneHasFour && !donkeySlapResolved && summaryInfo == null && pendingSummary == null
                        val clickable = when (gameMode) {
                            GameMode.DONKEY, GameMode.SPOONS -> canPassDonkey
                            else -> gameMode in setOf(GameMode.GO_FISH, GameMode.SPEED, GameMode.BLUFF)
                        }
                        val slideEnabled = when (gameMode) {
                            GameMode.DONKEY, GameMode.SPOONS -> canPassDonkey
                            GameMode.SPEED -> summaryInfo == null && pendingSummary == null
                            else -> false
                        }
                        var dragY by remember(cardKey) { mutableFloatStateOf(0f) }
                        val onPartyCardAction: () -> Unit = {
                            if (idx in playerHand.indices) when (gameMode) {
                                GameMode.GO_FISH -> if (activeSeat == 0) { gfAskRank = card.rank }
                                GameMode.DONKEY, GameMode.SPOONS -> {
                                    if (!someoneHasFour && !donkeySlapResolved && summaryInfo == null && pendingSummary == null) {
                                        val nextHands = hands.map { it.toMutableList() }
                                        val outCards = MutableList<PlayingCard?>(effectivePlayers) { null }
                                        if (idx in nextHands[0].indices) {
                                            outCards[0] = nextHands[0].removeAt(idx)
                                            for (s in 1 until effectivePlayers) {
                                                if (gameMode == GameMode.SPOONS && spoonsStock.isNotEmpty() && nextHands[s].size <= 4) {
                                                    nextHands[s].add(spoonsStock.first())
                                                    spoonsStock = spoonsStock.drop(1)
                                                }
                                                if (nextHands[s].isNotEmpty()) {
                                                    val drop = PartyReflexEngine.choosePassCardForFourKind(nextHands[s])
                                                    nextHands[s].remove(drop)
                                                    outCards[s] = drop
                                                }
                                            }
                                            for (s in 0 until effectivePlayers) {
                                                val rec = (s + 1) % effectivePlayers
                                                val moving = outCards[s]
                                                if (moving != null) {
                                                    cardFlights.launch(
                                                        fromKey = "seat_$s",
                                                        toKey = "seat_$rec",
                                                        card = if (s == 0 || rec == 0) moving else null,
                                                        startFaceUp = (s == 0),
                                                        endFaceUp = (rec == 0),
                                                        cardWidthDp = flightCardW,
                                                        durationMs = 340,
                                                        delayMs = s * 30
                                                    )
                                                    nextHands[rec].add(moving)
                                                }
                                            }
                                            CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                            hands = nextHands
                                            val passed = outCards[0]
                                            val received = outCards[(effectivePlayers - 1) % effectivePlayers]
                                            if (passed != null && received != null) {
                                                donkeyLastPass = passed to received
                                                banner = "Passed ${passed.rank.label}${passed.suit.symbol} → ${shortSeat(1)} · Got ${received.rank.label}${received.suit.symbol} ← ${shortSeat(effectivePlayers - 1)}"
                                            } else {
                                                banner = "Passed ${card.rank.label}${card.suit.symbol} clockwise!"
                                            }
                                        }
                                    }
                                }
                                GameMode.SPEED -> {
                                    val target = when {
                                        CasinoSolitaireEngine.isPlusMinusWrap(card.rank, speedPiles[0].rank) -> 0
                                        CasinoSolitaireEngine.isPlusMinusWrap(card.rank, speedPiles[1].rank) -> 1
                                        else -> -1
                                    }
                                    if (target >= 0) {
                                        speedPiles = speedPiles.mapIndexed { i, p -> if (i == target) card else p }
                                        val next = playerHand.filterIndexed { i, _ -> i != idx }.toMutableList()
                                        if (next.size < 5 && speedReserves[0].isNotEmpty()) {
                                            next.add(speedReserves[0].first())
                                            speedReserves = listOf(speedReserves[0].drop(1), speedReserves[1])
                                        }
                                        hands = listOf(next, hands[1])
                                        if (next.isEmpty() && speedReserves[0].isEmpty()) {
                                            juice.trigger(
                                                ribbon = "SPEED WIN!",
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
                                            finishMatch(true, "You emptied your Speed hand first!", playOutcomeSound = false)
                                        }
                                    } else {
                                        banner = "${card.rank.label}${card.suit.symbol} needs ±1 of ${speedPiles[0].rank.label} or ${speedPiles[1].rank.label}"
                                    }
                                }
                                GameMode.BLUFF -> if (activeSeat == 0) {
                                    if (idx in bluffSelected) {
                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                        bluffSelected = bluffSelected - idx
                                    } else if (bluffSelected.size < 4) {
                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                        bluffSelected = bluffSelected + idx
                                    } else {
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                        banner = "Select up to 4 cards per Bluff play!"
                                    }
                                }
                                else -> {}
                            }
                        }
                        Box(
                            modifier = Modifier
                                .animateItem()
                                .zIndex(if (selected || dragY < -4f) 8f else 0f)
                                .graphicsLayer { translationY = (if (selected) -16f else 0f) + dragY }
                                .slideUpCardGesture(
                                    key = cardKey,
                                    enabled = slideEnabled,
                                    onDragYChange = { dragY = it },
                                    onSlideUp = onPartyCardAction
                                )
                                .clickable(enabled = clickable, onClick = onPartyCardAction)
                                .then(if (selected) Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp)) else Modifier)
                        ) {
                            OriginalPlayingCardView(card = card, isPlayable = clickable || selected, cardWidth = handCardW)
                        }
                    }
                    }
                }
                }
            }
        }
    ) {
        // Framed Center Felt Area
        val centerCardW = if (isLandscape) 48.dp else 56.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                .tableJuiceAnchor(juice, "arena")
                .tableJuiceShake(juice)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center
        ) {
            when (gameMode) {
                GameMode.ANDAR_BAHAR, GameMode.MANGATHA -> {
                    val isAB = gameMode == GameMode.ANDAR_BAHAR
                    val leftLabel = if (isAB) "ANDAR" else "ULLAE"
                    val rightLabel = if (isAB) "BAHAR" else "VELIAE"
                    val abCardW = if (isLandscape) 44.dp else 56.dp
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 14.dp else 16.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FeltHandLabel(
                                    title = if (abSide == "ANDAR") "$leftLabel ★" else leftLabel,
                                    rankTag = "${abInside.size}",
                                    accent = if (abSide == "ANDAR") DeckColors.GoldAccent else Color(0xFF93C5FD)
                                )
                                Box(modifier = if (abInside.isNotEmpty() && !isLandscape) Modifier.feltCardContactShadow() else Modifier) {
                                    AnimatedDiscardPile(
                                        topCard = abInside.lastOrNull(),
                                        underCard = abInside.getOrNull(abInside.lastIndex - 1),
                                        pileSize = abInside.size,
                                        cardBack = saveState.cardBack,
                                        cardWidth = abCardW,
                                        highlightColor = if (abSide == "ANDAR") DeckColors.GoldAccent else null,
                                        anchorKey = "andar"
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.cardFlightAnchor("ab_shoe")
                            ) {
                                FeltHandLabel(
                                    title = if (isAB) "Joker" else "Target",
                                    rankTag = if (isAB) abMiddle.rank.label else abRank.label,
                                    accent = DeckColors.GoldAccent
                                )
                                if (isAB) {
                                    Box(modifier = if (!isLandscape) Modifier.feltCardContactShadow() else Modifier) {
                                        OriginalPlayingCardView(abMiddle, true, true, cardWidth = abCardW)
                                    }
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(width = abCardW, height = abCardW * 1.4f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF0A241A).copy(alpha = 0.88f))
                                            .border(1.4.dp, DeckColors.GoldAccent.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                    ) {
                                        Text(
                                            text = abRank.label,
                                            color = DeckColors.GoldAccent,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 24.sp
                                        )
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FeltHandLabel(
                                    title = if (abSide == "BAHAR") "$rightLabel ★" else rightLabel,
                                    rankTag = "${abOutside.size}",
                                    accent = if (abSide == "BAHAR") DeckColors.GoldAccent else Color(0xFFFCA5A5)
                                )
                                Box(modifier = if (abOutside.isNotEmpty() && !isLandscape) Modifier.feltCardContactShadow() else Modifier) {
                                    AnimatedDiscardPile(
                                        topCard = abOutside.lastOrNull(),
                                        underCard = abOutside.getOrNull(abOutside.lastIndex - 1),
                                        pileSize = abOutside.size,
                                        cardBack = saveState.cardBack,
                                        cardWidth = abCardW,
                                        highlightColor = if (abSide == "BAHAR") DeckColors.GoldAccent else null,
                                        anchorKey = "bahar"
                                    )
                                }
                            }
                        }

                        FlashResultSlot(
                            result = abFlashResult,
                            slotHeight = if (isLandscape) 32.dp else 52.dp,
                            compact = isLandscape
                        )

                        if (!abLocked) {
                            if (!isAB) {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Rank.entries.forEach { r ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (abRank == r) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.42f),
                                            modifier = Modifier.clickable { abRank = r }
                                        ) {
                                            Text(
                                                r.label,
                                                color = if (abRank == r) DeckColors.InkDark else Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            val stakeRow: @Composable () -> Unit = {
                                Row(horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf(50, 100, 250).forEach { st ->
                                        ClayPokerChipButton(
                                            amount = st,
                                            selected = abStake == st,
                                            compact = isLandscape,
                                            onClick = {
                                                abStake = st
                                                CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            }
                                        )
                                    }
                                }
                            }
                            val abSideRow: @Composable () -> Unit = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CasinoActionButton(
                                        label = leftLabel,
                                        style = if (abSide == "ANDAR") CasinoButtonStyle.GOLD else CasinoButtonStyle.DARK,
                                        height = if (isLandscape) 34.dp else 35.dp,
                                        onClick = {
                                            abSide = "ANDAR"
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                        }
                                    )
                                    CasinoActionButton(
                                        label = rightLabel,
                                        style = if (abSide == "BAHAR") CasinoButtonStyle.GOLD else CasinoButtonStyle.DARK,
                                        height = if (isLandscape) 34.dp else 35.dp,
                                        onClick = {
                                            abSide = "BAHAR"
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                        }
                                    )
                                    CasinoActionButton(
                                        label = "Deal",
                                        style = CasinoButtonStyle.EMERALD,
                                        height = if (isLandscape) 34.dp else 35.dp,
                                        onClick = {
                                            abLocked = true
                                            stepAndarBaharCard()
                                        }
                                    )
                                }
                            }
                            if (isLandscape) {
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    stakeRow()
                                    abSideRow()
                                }
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FeltHandLabel(title = "Select Stake", accent = DeckColors.GoldAccent)
                                    stakeRow()
                                }
                                abSideRow()
                            }
                        } else if (abRoundOver) {
                            CasinoActionButton(
                                label = "New Round",
                                style = CasinoButtonStyle.GOLD,
                                height = 36.dp,
                                onClick = {
                                    dealEpoch += 1
                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                }
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                CasinoActionButton(
                                    label = "Deal Next",
                                    style = CasinoButtonStyle.GOLD,
                                    height = 36.dp,
                                    onClick = { stepAndarBaharCard() }
                                )
                                CasinoActionButton(
                                    label = "Auto Deal",
                                    style = CasinoButtonStyle.EMERALD,
                                    height = 36.dp,
                                    onClick = {
                                        while (!abRoundOver && summaryInfo == null && pendingSummary == null && abNextIdx < deck.size) {
                                            stepAndarBaharCard()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                    GameMode.GULAM_CHOR, GameMode.OLD_MAID -> {
                        val donorIdx = remember(hands, effectivePlayers) {
                            var d = effectivePlayers - 1
                            while (d > 0 && hands[d].isEmpty()) d--
                            d
                        }
                        val pairsCleared = ((deck.size - hands.sumOf { it.size }) / 2).coerceAtLeast(0)
                        val isResolving = pairDodgePendingNextSeat != null
                        val rev = pairDodgeReveal
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            FeltScoreStrip(
                                left = "Pairs Cleared: $pairsCleared",
                                center = "You: ${hands.firstOrNull()?.size ?: 0} cards",
                                right = "Left: ${hands.sumOf { it.size }}"
                            )
                            if (rev != null) {
                                val accent = when {
                                    rev.matchedPair != null -> DeckColors.GoldAccent
                                    rev.involvesPlayer -> Color(0xFF93C5FD)
                                    else -> DeckColors.EmeraldHighlight
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.Black.copy(alpha = 0.56f),
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.72f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isLandscape) 4.dp else 6.dp)
                                    ) {
                                        val miniW = if (isLandscape) 26.dp else 32.dp
                                        when {
                                            rev.matchedPair != null -> {
                                                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                                    OriginalPlayingCardView(card = rev.matchedPair.first, isPlayable = true, isCompactTrick = true, cardWidth = miniW)
                                                    OriginalPlayingCardView(card = rev.matchedPair.second, isPlayable = true, isCompactTrick = true, cardWidth = miniW)
                                                }
                                            }
                                            rev.revealCard != null -> {
                                                OriginalPlayingCardView(card = rev.revealCard, isPlayable = true, isCompactTrick = true, cardWidth = miniW)
                                            }
                                            rev.isSecret -> {
                                                FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = miniW)
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            SuitRichText(
                                                text = rev.headline,
                                                color = accent,
                                                darkBg = true,
                                                fontSize = if (isLandscape) 10.sp else 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = rev.sublabel,
                                                color = Color.White.copy(alpha = 0.8f),
                                                fontSize = if (isLandscape) 8.5.sp else 9.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            if (activeSeat == 0 && donorIdx > 0 && hands[donorIdx].isNotEmpty() && !isResolving) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "Tap a face-down card from ${shortSeat(donorIdx)}!",
                                        color = DeckColors.GoldAccent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (isLandscape) 11.sp else 12.sp
                                    )
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        hands[donorIdx].forEachIndexed { cIdx, c ->
                                            Box(modifier = Modifier.clickable(enabled = !isResolving) {
                                                cardFlights.launch(fromKey = "seat_$donorIdx", toKey = "seat_0", card = c, startFaceUp = false, endFaceUp = true, cardWidthDp = flightCardW, durationMs = 420)
                                                CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                                val remDonor = hands[donorIdx].filterIndexed { i, _ -> i != cIdx }
                                                val dropRes = PartyReflexEngine.dropPairsDetailed(hands[0] + c, shuffleRemaining = false)
                                                val nextSelf = dropRes.remaining
                                                val matched = dropRes.droppedPairs.lastOrNull()
                                                if (matched != null) {
                                                    CardSoundEngine.playRunClear(saveState.soundEnabled)
                                                }
                                                pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (
                                                    0 to if (matched == null) nextSelf.lastIndex else null
                                                )
                                                pairDodgeUnshuffledInsert[donorIdx]?.let { trackedIdx ->
                                                    val nextTracked = when {
                                                        cIdx == trackedIdx -> null
                                                        cIdx < trackedIdx -> trackedIdx - 1
                                                        else -> trackedIdx
                                                    }
                                                    pairDodgeUnshuffledInsert = pairDodgeUnshuffledInsert + (donorIdx to nextTracked)
                                                }
                                                hands = hands.mapIndexed { i, h ->
                                                    when (i) { donorIdx -> remDonor; 0 -> nextSelf; else -> h }
                                                }
                                                val headline = if (matched != null) {
                                                    "Pair Cleared! You matched ${matched.first.rank.label}s"
                                                } else {
                                                    "You drew ${c.rank.label}${c.suit.symbol} from ${shortSeat(donorIdx)}"
                                                }
                                                pairDodgeReveal = PairDodgeReveal(
                                                    headline = headline,
                                                    sublabel = if (matched != null) "Drew ${c.rank.label}${c.suit.symbol} · Matched & discarded" else "No pair yet · Added to your hand",
                                                    revealCard = c,
                                                    matchedPair = matched,
                                                    isSecret = false,
                                                    involvesPlayer = true
                                                )
                                                banner = headline
                                                val nonEmpty = hands.count { it.isNotEmpty() }
                                                if (nonEmpty <= 1) {
                                                    val loser = hands.indexOfFirst { it.isNotEmpty() }.coerceAtLeast(0)
                                                    val thief = if (gameMode == GameMode.GULAM_CHOR) "Gulam Chor ♠J" else "Old Maid ♠Q"
                                                    val won = loser != 0
                                                    juice.trigger(
                                                        ribbon = if (won) "SAFE!" else if (gameMode == GameMode.GULAM_CHOR) "GULAM CHOR!" else "OLD MAID!",
                                                        actor = shortSeat(loser).uppercase(),
                                                        points = 1,
                                                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                                                        isPlayer = won,
                                                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                                                        fromKey = "arena",
                                                        toKey = "seat_$loser",
                                                        soundEnabled = saveState.soundEnabled,
                                                        showScorePill = false
                                                    )
                                                    finishMatch(
                                                        won,
                                                        "${if (loser == 0) "You are" else "${shortSeat(loser)} is"} stuck with $thief!",
                                                        showdown = listOf(ShowdownSeatHand(shortSeat(loser), hands[loser], thief, isWinner = false, subtitle = "Odd card")),
                                                        playOutcomeSound = false
                                                    )
                                                } else {
                                                    var next = 1 % effectivePlayers
                                                    var guard = 0
                                                    while (hands[next].isEmpty() && guard < effectivePlayers) {
                                                        next = (next + 1) % effectivePlayers
                                                        guard++
                                                    }
                                                    pairDodgePendingNextSeat = next
                                                }
                                            }) { FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = centerCardW) }
                                        }
                                    }
                                }
                            } else if (!isResolving) {
                                Text(
                                    "Waiting for ${shortSeat(activeSeat)} to draw...",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    GameMode.GO_FISH -> {
                        val myBooks = gfBooks.firstOrNull()?.size ?: 0
                        val bestOppBooks = gfBooks.drop(1).maxOfOrNull { it.size } ?: 0
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            FeltScoreStrip(
                                left = "YOUR BOOKS $myBooks",
                                center = "Ocean ${gfOcean.size} · ${gfBooks.sumOf { it.size }}/13 done",
                                right = "BEST OPP $bestOppBooks"
                            )
                            Box(modifier = Modifier.cardFlightAnchor("center")) {
                                FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = centerCardW)
                            }
                            Surface(shape = RoundedCornerShape(10.dp), color = Color.Black.copy(alpha = 0.45f), border = BorderStroke(1.dp, DeckColors.GoldAccent)) {
                                Text(
                                    if (gfAskRank == null) "Ocean (${gfOcean.size}) · Your Books: ${gfBooks[0].size} · Tap a card rank below to Ask!"
                                    else "Now TAP any Rival Seat around the table to ask for ${gfAskRank!!.label}!",
                                    color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            val anyBooks = gfBooks.any { it.isNotEmpty() }
                            if (anyBooks) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    gfBooks.forEachIndexed { s, ranks ->
                                        if (ranks.isNotEmpty()) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (s == 0) DeckColors.GoldAccent.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.38f),
                                                border = BorderStroke(1.dp, if (s == 0) DeckColors.GoldAccent else Color.White.copy(alpha = 0.25f))
                                            ) {
                                                Text(
                                                    "${seatLabel(s).substringBefore(" ")}: ${ranks.joinToString(",") { it.label }}",
                                                    color = if (s == 0) DeckColors.GoldAccent else Color.White,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.DONKEY, GameMode.SPOONS -> {
                        val isDonkey = gameMode == GameMode.DONKEY
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            when {
                                donkeySlapResolved -> {
                                    Text(
                                        text = if (isDonkey) "Slap complete — revealing hands..." else "Spoon grabbed — revealing hands...",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                }
                                someoneHasFour && summaryInfo == null && pendingSummary == null -> {
                                    Button(
                                        onClick = { resolveDonkeyOrSpoonsSlap(0) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                    ) {
                                        Text(
                                            if (isDonkey) "DONKEY! SLAP NOW!" else "GRAB SPOON ($spoonsAvailable left)!",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                    }
                                }
                                else -> {
                                    donkeyLastPass?.let { (passed, received) ->
                                        val miniW = if (isLandscape) 26.dp else 32.dp
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.Black.copy(alpha = 0.44f),
                                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    OriginalPlayingCardView(card = passed, isPlayable = false, isCompactTrick = true, cardWidth = miniW)
                                                    Text("Passed", color = Color.White.copy(alpha = 0.72f), fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Text("→", color = DeckColors.GoldAccent, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    OriginalPlayingCardView(card = received, isPlayable = true, isCompactTrick = true, cardWidth = miniW)
                                                    Text("Got", color = DeckColors.EmeraldHighlight, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        if (isDonkey) "Tap 1 card below to Pass Clockwise toward 4-of-a-Kind!"
                                        else "Tap Draw & Pass 1 card below until any seat hits 4-of-a-Kind!",
                                        color = DeckColors.GoldAccent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    GameMode.SPEED -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                OriginalPlayingCardView(speedPiles[0], true, true, cardWidth = centerCardW)
                                Button(onClick = {
                                    if (speedReserves[0].isNotEmpty() && speedReserves[1].isNotEmpty()) {
                                        speedPiles = listOf(speedReserves[0].first(), speedReserves[1].first())
                                        speedReserves = listOf(speedReserves[0].drop(1), speedReserves[1].drop(1))
                                        banner = "Stuck Flip! New center cards dealt!"
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                    Text("Flip Stuck", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OriginalPlayingCardView(speedPiles[1], true, true, cardWidth = centerCardW)
                            }
                        }
                    }

                    GameMode.WAR -> {
                        val onFlipBattle: () -> Unit = {
                            if (hands[0].isEmpty() || hands[1].isEmpty()) {
                                finishMatch(hands[0].size > hands[1].size, "War concluded!")
                            } else {
                                val p = hands[0].first(); val b = hands[1].first()
                                val r0 = hands[0].drop(1); val r1 = hands[1].drop(1)
                                warCenter = p to b
                                val pot = warPot + p + b
                                when {
                                    p.rank.power > b.rank.power -> {
                                        hands = listOf(r0 + pot, r1); warPot = emptyList()
                                        banner = "You won battle (${p.rank.label} > ${b.rank.label})! (${r0.size + pot.size} vs ${r1.size})"
                                        if (pot.size >= 6) {
                                            juice.trigger(
                                                ribbon = "WAR WON!",
                                                badge = "+${pot.size} CARDS",
                                                actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                points = pot.size,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.HEAVY,
                                                fromKey = "arena",
                                                toKey = "seat_0",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                        }
                                    }
                                    b.rank.power > p.rank.power -> {
                                        hands = listOf(r0, r1 + pot); warPot = emptyList()
                                        banner = "${seatLabel(1)} won battle (${b.rank.label} > ${p.rank.label})! (${r0.size} vs ${r1.size + pot.size})"
                                        if (pot.size >= 6) {
                                            juice.trigger(
                                                ribbon = "WAR LOST",
                                                badge = "${pot.size} CARDS",
                                                actor = seatLabel(1).substringBefore(" ").uppercase(),
                                                points = pot.size,
                                                accent = DeckColors.RoseLoss,
                                                isPlayer = false,
                                                tier = JuiceTier.MEDIUM,
                                                fromKey = "arena",
                                                toKey = "seat_1",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                        }
                                    }
                                    else -> {
                                        val burn0 = r0.take(3); val burn1 = r1.take(3)
                                        warPot = pot + burn0 + burn1
                                        hands = listOf(r0.drop(3), r1.drop(3))
                                        banner = "TIE ${p.rank.label}! WAR! Next flip takes ${warPot.size} cards!"
                                        juice.trigger(
                                            ribbon = "WAR!",
                                            badge = "${warPot.size} ON LINE",
                                            actor = "TIE ${p.rank.label}",
                                            points = warPot.size,
                                            accent = DeckColors.GoldAccent,
                                            isPlayer = true,
                                            tier = JuiceTier.HEAVY,
                                            fromKey = "arena",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                    }
                                }
                                if (hands[0].isEmpty() || hands[1].isEmpty()) {
                                    val won = hands[1].isEmpty()
                                    juice.trigger(
                                        ribbon = if (won) "VICTORY!" else "DEFEAT",
                                        badge = "ALL 52 CARDS",
                                        actor = if (won) saveState.playerName.substringBefore(" ").uppercase() else seatLabel(1).substringBefore(" ").uppercase(),
                                        points = 52,
                                        accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                                        isPlayer = won,
                                        tier = if (won) JuiceTier.SLAM else JuiceTier.HEAVY,
                                        fromKey = "arena",
                                        toKey = if (won) "seat_0" else "seat_1",
                                        soundEnabled = saveState.soundEnabled,
                                        showScorePill = false
                                    )
                                    finishMatch(won, if (won) "You captured all 52 cards!" else "${seatLabel(1)} captured all cards!", playOutcomeSound = false)
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)) {
                            FeltScoreStrip(
                                left = "YOU ${hands[0].size}/52 cards",
                                center = if (warPot.isNotEmpty()) "WAR POT ${warPot.size} cards" else "52-Card Battle",
                                right = "${seatLabel(1).substringBefore(" ")} ${hands[1].size}/52 cards"
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable(onClick = onFlipBattle)
                            ) {
                                warCenter?.let { (p, b) ->
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        OriginalPlayingCardView(p, p.rank.power > b.rank.power, true, cardWidth = centerCardW)
                                        Text("YOU", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    }
                                    Text("VS", color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        OriginalPlayingCardView(b, b.rank.power > p.rank.power, true, cardWidth = centerCardW)
                                        Text(seatLabel(1), color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    }
                                }
                            }
                            Button(onClick = onFlipBattle, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                Text("Flip Battle (${hands[0].size} vs ${hands[1].size})", color = DeckColors.InkDark, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    GameMode.SLAPJACK, GameMode.SNAP -> {
                        val isSlap = gameMode == GameMode.SLAPJACK
                        val top = reflexPile.lastOrNull()
                        val prev = if (reflexPile.size >= 2) reflexPile[reflexPile.lastIndex - 1] else null
                        val hot = if (isSlap) top?.rank == Rank.JACK else (top != null && prev != null && top.rank == prev.rank)
                        val onSlapSnap: () -> Unit = {
                            if (hot && reflexPile.isNotEmpty()) {
                                val scooped = reflexPile.size
                                hands = hands.mapIndexed { i, h -> if (i == 0) h + reflexPile else h }
                                reflexPile = emptyList()
                                banner = "NICE REFLEX! Scooped pile (${hands[0].size}c)!"
                                juice.trigger(
                                    ribbon = if (isSlap) "SLAP!" else "SNAP!",
                                    badge = "+$scooped CARDS",
                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                    points = scooped,
                                    accent = DeckColors.GoldAccent,
                                    isPlayer = true,
                                    tier = if (scooped >= 10) JuiceTier.SLAM else JuiceTier.HEAVY,
                                    fromKey = "arena",
                                    toKey = "seat_0",
                                    soundEnabled = saveState.soundEnabled,
                                    pillTextOverride = "+${scooped}c"
                                )
                            } else if (hands[0].isNotEmpty()) {
                                // False slap penalty: give 1 card
                                val penalty = hands[0].first()
                                hands = hands.mapIndexed { i, h -> if (i == 0) h.drop(1) else h }
                                reflexPile = reflexPile + penalty
                                banner = "False slap! -1 card penalty!"
                                juice.trigger(
                                    ribbon = "FALSE SLAP!",
                                    actor = "PENALTY",
                                    points = 1,
                                    accent = DeckColors.RoseLoss,
                                    isPlayer = false,
                                    tier = JuiceTier.MEDIUM,
                                    fromKey = "arena",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)) {
                            FeltScoreStrip(
                                left = "YOU ${hands.firstOrNull()?.size ?: 0} cards",
                                center = "Pile ${reflexPile.size} cards",
                                right = "Rivals ${hands.drop(1).sumOf { it.size }} cards"
                            )
                            Box(modifier = Modifier.cardFlightAnchor("center").clickable(onClick = onSlapSnap)) {
                                top?.let { OriginalPlayingCardView(it, hot, false, cardWidth = centerCardW) } ?: FaceDownCardView(false, saveState.cardBack, cardWidth = centerCardW)
                            }
                            Button(onClick = onSlapSnap, colors = ButtonDefaults.buttonColors(containerColor = if (hot) Color(0xFFDC2626) else DeckColors.GoldAccent)) {
                                Text(if (isSlap) "SLAP JACK! (${reflexPile.size})" else "SNAP! (${reflexPile.size})", color = if (hot) Color.White else DeckColors.InkDark, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                    }

                    GameMode.BLUFF -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val reveal = bluffReveal
                            if (bluffOutOrder.isNotEmpty()) {
                                Text(
                                    "Safe out: " + bluffOutOrder.mapIndexed { idx, s -> "#${idx + 1} ${shortSeat(s)}" }.joinToString(" · "),
                                    color = DeckColors.EmeraldHighlight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (reveal != null) {
                                val (revCards, wasTruth, revMsg) = reveal
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.cardFlightAnchor("center")
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        revCards.forEach { c ->
                                            OriginalPlayingCardView(card = c, isPlayable = false, isCompactTrick = true, cardWidth = if (isLandscape) 34.dp else 44.dp)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (wasTruth) Color(0xFF065F46) else Color(0xFF991B1B),
                                        border = BorderStroke(1.dp, if (wasTruth) DeckColors.EmeraldHighlight else Color(0xFFFCA5A5))
                                    ) {
                                        Text(
                                            revMsg,
                                            color = Color.White,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()).cardFlightAnchor("center"),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (bluffPile.isNotEmpty()) {
                                        FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = 34.dp)
                                    }
                                    Text("Pile: ${bluffPile.size}", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp)
                                    bluffLastPlay?.let { last ->
                                        val isFinalPlay = bluffPendingFinalSeat == last.first
                                        Text(
                                            "${if (isFinalPlay) "FINAL " else ""}${last.third.size}× ${last.second.label} by ${seatLabel(last.first)}",
                                            color = if (isFinalPlay) DeckColors.GoldAccent else Color.White,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (last.first != 0 && playerHand.isNotEmpty()) {
                                            Button(
                                                enabled = summaryInfo == null && pendingSummary == null && bluffPendingCall == null,
                                                onClick = { triggerBluffCall(0, last.first, last.second, last.third) },
                                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.RoseLoss),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                modifier = Modifier.height(28.dp)
                                            ) {
                                                Text("CALL BLUFF!", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                            if (isFinalPlay) {
                                                Button(
                                                    enabled = summaryInfo == null && pendingSummary == null && bluffPendingCall == null,
                                                    onClick = { finalizeBluffSafeSeat(last.first, hands) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF065F46)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(28.dp)
                                                ) {
                                                    Text("Let Out", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (playerHand.isEmpty() && summaryInfo == null && pendingSummary == null && bluffPendingCall == null) {
                                val place = bluffOutOrder.indexOf(0) + 1
                                val leftCount = hands.count { it.isNotEmpty() }
                                Text(
                                    if (place > 0) "You cleared #$place! Watching remaining $leftCount players finish..."
                                    else "Final card placed — checking if rivals call Bluff...",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else if (activeSeat == 0 && summaryInfo == null && pendingSummary == null && bluffPendingCall == null && bluffPendingFinalSeat == null) {
                                val tableClaimRank = bluffLastPlay?.second
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Rank.entries.forEach { r ->
                                            val isSelectedClaim = bluffClaimRank == r
                                            val isTableClaim = tableClaimRank == r && !isSelectedClaim
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = if (isSelectedClaim) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f),
                                                border = if (isTableClaim) BorderStroke(1.dp, DeckColors.EmeraldHighlight) else null,
                                                modifier = Modifier.clickable {
                                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                                    bluffClaimRank = r
                                                }
                                            ) {
                                                Text(
                                                    r.label,
                                                    color = if (isSelectedClaim) DeckColors.InkDark else Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        enabled = bluffSelected.isNotEmpty() && bluffSelected.size <= 4,
                                        onClick = {
                                            val chosen = bluffSelected.sorted().mapNotNull { playerHand.getOrNull(it) }
                                            val rem = playerHand.filterIndexed { i, _ -> i !in bluffSelected }
                                            val nextHands = hands.mapIndexed { i, h -> if (i == 0) rem else h }
                                            hands = nextHands
                                            CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                            chosen.forEachIndexed { idx, _ ->
                                                cardFlights.launch(fromKey = "seat_0", toKey = "center", startFaceUp = false, endFaceUp = false, delayMs = idx * 45, cardWidthDp = flightCardW)
                                            }
                                            bluffPile = bluffPile + chosen
                                            bluffLastPlay = Triple(0, bluffClaimRank, chosen)
                                            bluffSelected = emptySet()
                                            if (rem.isEmpty()) {
                                                bluffPendingFinalSeat = 0
                                                banner = "Final ${chosen.size}× ${bluffClaimRank.label} placed! Waiting to see if rivals call Bluff..."
                                            } else {
                                                banner = "You placed ${chosen.size}× ${bluffClaimRank.label} face-down"
                                                activeSeat = findNextActiveBluffSeat(0, nextHands)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text("Play ${bluffSelected.size}× as ${bluffClaimRank.label}", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }
                else -> {}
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
                onPlayAgain = { dealEpoch += 1 },
                onLobby = onExitLobby
            )
        }
}

private data class PendingBluffCall(
    val penaltySeat: Int,
    val nextSeat: Int,
    val accusedSeat: Int,
    val wasTruth: Boolean
)

private data class PairDodgeReveal(
    val headline: String,
    val sublabel: String,
    val revealCard: PlayingCard? = null,
    val matchedPair: Pair<PlayingCard, PlayingCard>? = null,
    val isSecret: Boolean = false,
    val involvesPlayer: Boolean = false
)

