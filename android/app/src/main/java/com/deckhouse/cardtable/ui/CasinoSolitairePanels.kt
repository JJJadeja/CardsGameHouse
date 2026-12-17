package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.engine.*
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay

fun GameMode.isCasinoSolitaireMode(): Boolean = when (this) {
    GameMode.TEEN_PATTI,
    GameMode.HOLDEM,
    GameMode.BLACKJACK,
    GameMode.BACCARAT,
    GameMode.VIDEO_POKER,
    GameMode.HIGH_LOW,
    GameMode.SOLITAIRE,
    GameMode.SPIDER,
    GameMode.FREECELL,
    GameMode.PYRAMID,
    GameMode.TRIPEAKS,
    GameMode.GOLF,
    GameMode.MEMORY -> true
    else -> false
}

data class KlondikeItem(val card: PlayingCard, val faceUp: Boolean)

@Composable
fun CasinoSolitairePanel(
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
    val rivalAvatars = remember(playerAvatar) { prioritizedRivals(playerAvatar) }

    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    var rulesOpen by remember { mutableStateOf(false) }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingSummary by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var summaryShowdown by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<ShowdownSeatHand>>(emptyList()) }
    var summaryBoard by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var rivalActionTag by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Int, String>?>(null) }
    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf("${gameMode.title} · Ready") }
    var chips by remember(gameMode) { mutableIntStateOf(1500) }
    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val flightCardW = if (isLandscape) 42f else 54f
    LaunchedEffect(gameMode, effectivePlayers, dealEpoch) { cardFlights.clear() }

    val deck = remember(gameMode, effectivePlayers, dealEpoch) { DeckFactory.deckForMode(gameMode, effectivePlayers) }

    LaunchedEffect(pendingSummary, dealEpoch) {
        val pending = pendingSummary ?: return@LaunchedEffect
        delay(if (summaryShowdown.isNotEmpty()) 1050L else 750L)
        summaryInfo = pending
    }

    fun finishMatch(
        won: Boolean,
        text: String,
        immediate: Boolean = false,
        showdown: List<ShowdownSeatHand> = emptyList(),
        board: List<PlayingCard> = emptyList()
    ) {
        if (summaryInfo == null && pendingSummary == null) {
            playerMood = if (won) ToonMood.HAPPY else ToonMood.SHOCK
            playerSpeech = if (won) playerAvatar.happyLine else playerAvatar.shockLine
            summaryShowdown = showdown
            summaryBoard = board
            onMatchFinished(won)
            if (immediate) {
                summaryInfo = won to text
            } else {
                pendingSummary = won to text
            }
        }
    }

    fun seatLabel(idx: Int): String = if (idx == 0) saveState.playerName else rivalAvatars[(idx - 1) % rivalAvatars.size].displayName

    // ── Teen Patti State ───────────────────────────────────────────────────────
    var tpVariant by remember(gameMode) { mutableStateOf(TeenPattiVariant.CLASSIC) }
    var tpHands by remember(deck, gameMode) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.TEEN_PATTI) List(effectivePlayers) { s -> deck.subList(s * 3, (s + 1) * 3) } else emptyList()
        )
    }
    val tpHukamCard = remember(deck, gameMode) { if (gameMode == GameMode.TEEN_PATTI) deck.getOrNull(effectivePlayers * 3) else null }
    var tpSeen by remember(gameMode, dealEpoch) { mutableStateOf(false) }
    var tpShowdownRevealed by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(false) }
    var tpPacked by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var tpPot by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(effectivePlayers * 25) }
    var tpChaal by remember(gameMode, dealEpoch) { mutableIntStateOf(50) }
    var tpSeat by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }

    // ── Texas Hold'em State ────────────────────────────────────────────────────
    var heHands by remember(deck, gameMode) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.HOLDEM) List(effectivePlayers) { s -> deck.subList(s * 2, (s + 1) * 2) } else emptyList()
        )
    }
    val heBoard5 = remember(deck, gameMode) {
        if (gameMode == GameMode.HOLDEM) deck.subList(effectivePlayers * 2, effectivePlayers * 2 + 5) else emptyList()
    }
    var heStreet by remember(gameMode, dealEpoch) { mutableIntStateOf(0) } // 0=Pre-Flop, 1=Flop(3), 2=Turn(4), 3=River(5), 4=Showdown
    var heFolded by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var hePot by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(effectivePlayers * 40) }
    var heSeat by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }

    // ── Blackjack State ────────────────────────────────────────────────────────
    var bjPlayer by remember(deck, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var bjDealer by remember(deck, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var bjDeckIdx by remember(deck, gameMode) { mutableIntStateOf(0) }
    var bjStake by remember(gameMode) { mutableIntStateOf(100) }
    var bjPhase by remember(gameMode, dealEpoch) { mutableStateOf("bet") } // bet, play, done

    // ── Baccarat State ─────────────────────────────────────────────────────────
    var bacSide by remember(gameMode) { mutableStateOf("PLAYER") }
    var bacStake by remember(gameMode) { mutableIntStateOf(100) }
    var bacPlayer by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var bacBanker by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }

    // ── Video Poker State ──────────────────────────────────────────────────────
    var vpHand by remember(deck, gameMode) { mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.VIDEO_POKER) deck.take(5) else emptyList()) }
    var vpHeld by remember(gameMode, dealEpoch) { mutableStateOf<Set<Int>>(emptySet()) }
    var vpDrawn by remember(gameMode, dealEpoch) { mutableStateOf(false) }

    // ── High-Low State ─────────────────────────────────────────────────────────
    var hlIdx by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }
    var hlStreak by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }
    var hlBank by remember(gameMode, dealEpoch) { mutableIntStateOf(100) }

    // ── Solitaire / FreeCell / Spider State ────────────────────────────────────
    var klCols by remember(deck, gameMode) {
        val init: List<List<KlondikeItem>> = if (gameMode == GameMode.SOLITAIRE) {
            var pos = 0
            List(7) { c ->
                val list = mutableListOf<KlondikeItem>()
                for (r in 0..c) {
                    list.add(KlondikeItem(deck[pos++], r == c))
                }
                list.toList()
            }
        } else emptyList()
        mutableStateOf<List<List<KlondikeItem>>>(init)
    }
    var klStock by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.SOLITAIRE) deck.drop(28) else emptyList())
    }
    var klWaste by remember(deck, gameMode) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var klFoundations by remember(gameMode, dealEpoch) { mutableStateOf<List<List<PlayingCard>>>(List(4) { emptyList() }) }
    var klSel by remember(gameMode, dealEpoch) { mutableStateOf<Pair<String, Int>?>(null) } // ("waste",0) or ("col", c)

    var fcCols by remember(deck, gameMode) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.FREECELL) List(8) { col ->
                deck.filterIndexed { i, _ -> i % 8 == col }
            } else emptyList()
        )
    }
    var fcCells by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard?>>(List(4) { null }) }
    var fcFoundations by remember(gameMode, dealEpoch) { mutableStateOf<List<List<PlayingCard>>>(List(4) { emptyList() }) }
    var fcSel by remember(gameMode, dealEpoch) { mutableStateOf<Pair<String, Int>?>(null) }

    var spCols by remember(deck, gameMode) {
        val init: List<List<KlondikeItem>> = if (gameMode == GameMode.SPIDER) {
            var pos = 0
            List(10) { col ->
                val count = if (col < 4) 6 else 5
                List(count) { r -> KlondikeItem(deck[pos++], r == count - 1) }
            }
        } else emptyList()
        mutableStateOf<List<List<KlondikeItem>>>(init)
    }
    var spStock by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.SPIDER) deck.drop(54) else emptyList())
    }
    var spCompleted by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }
    var spSelCol by remember(gameMode, dealEpoch) { mutableStateOf<Int?>(null) }

    // ── Pyramid / TriPeaks / Golf / Memory State ───────────────────────────────
    // Pyramid rows 0..6 -> 28 cards
    var pyCards by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard?>>(if (gameMode == GameMode.PYRAMID) deck.take(28).map { it as PlayingCard? } else emptyList())
    }
    var pyStock by remember(deck, gameMode) { mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.PYRAMID) deck.drop(28) else emptyList()) }
    var pyWaste by remember(gameMode, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var pyFirstSel by remember(gameMode, dealEpoch) { mutableStateOf<Int?>(null) } // index 0..27 or -1 for waste

    // TriPeaks / Golf open cards
    var tpBoard by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard?>>(
            when (gameMode) {
                GameMode.TRIPEAKS -> deck.take(18).map { it as PlayingCard? }
                GameMode.GOLF -> deck.take(35).map { it as PlayingCard? }
                else -> emptyList()
            }
        )
    }
    var tpStock by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(
            when (gameMode) {
                GameMode.TRIPEAKS -> deck.drop(19)
                GameMode.GOLF -> deck.drop(36)
                else -> emptyList()
            }
        )
    }
    var tpTopWaste by remember(deck, gameMode) {
        mutableStateOf<PlayingCard?>(
            when (gameMode) {
                GameMode.TRIPEAKS -> deck.getOrNull(18)
                GameMode.GOLF -> deck.getOrNull(35)
                else -> null
            }
        )
    }
    var chainScore by remember(gameMode, dealEpoch) { mutableIntStateOf(0) }

    // Memory 5x4 = 20 cards (10 pairs)
    val memDeck = remember(gameMode, dealEpoch) {
        if (gameMode == GameMode.MEMORY) {
            val base10 = DeckFactory.standardShuffled().take(10)
            (base10 + base10).shuffled()
        } else emptyList()
    }
    var memFlipped by remember(memDeck) { mutableStateOf<List<Int>>(emptyList()) }
    var memMatched by remember(memDeck) { mutableStateOf<Set<Int>>(emptySet()) }
    var memMoves by remember(memDeck) { mutableIntStateOf(0) }

    LaunchedEffect(memFlipped) {
        if (gameMode == GameMode.MEMORY && memFlipped.size == 2) {
            val (a, b) = memFlipped
            if (memDeck[a].id == memDeck[b].id) {
                memMatched = memMatched + a + b
                memFlipped = emptyList()
                if (memMatched.size + 2 >= 20 && memMatched.size == 20) {
                    finishMatch(true, "Cleared all 10 Memory pairs in $memMoves moves!")
                }
            } else {
                delay(650L)
                memFlipped = emptyList()
            }
        }
    }
    LaunchedEffect(memMatched.size) {
        if (gameMode == GameMode.MEMORY && memMatched.size == 20) {
            finishMatch(true, "Cleared all 10 Memory pairs in $memMoves moves!")
        }
    }

    // Teen Patti Bot Turn Loop
    LaunchedEffect(tpSeat, tpPacked, summaryInfo, pendingSummary, dealEpoch) {
        if (gameMode != GameMode.TEEN_PATTI || tpSeat == 0 || summaryInfo != null || pendingSummary != null) return@LaunchedEffect
        delay(620L)
        if (tpSeat !in tpPacked) {
            val ev = CasinoSolitaireEngine.evaluateTeenPatti(tpHands[tpSeat], tpVariant, tpHukamCard?.rank)
            if (ev.tier <= 1 && tpPot > 250 && kotlin.random.Random.nextFloat() < 0.32f && tpPacked.size < effectivePlayers - 2) {
                tpPacked = tpPacked + tpSeat
                rivalActionTag = tpSeat to "Packed"
                banner = "${seatLabel(tpSeat)} Packed"
            } else {
                tpPot += tpChaal
                rivalActionTag = tpSeat to "Chaal ₹$tpChaal"
                banner = "${seatLabel(tpSeat)} matched Chaal ₹$tpChaal"
            }
        }
        val alive = (0 until effectivePlayers).filter { it !in tpPacked }
        if (alive.size <= 1) {
            val winner = alive.firstOrNull() ?: 0
            if (winner == 0) chips += tpPot
            finishMatch(winner == 0, "${seatLabel(winner)} won ₹$tpPot as last player standing!")
        } else {
            var next = (tpSeat + 1) % effectivePlayers
            while (next in tpPacked) next = (next + 1) % effectivePlayers
            tpSeat = next
        }
    }

    // Hold'em Bot Turn Loop
    LaunchedEffect(heSeat, heStreet, heFolded, summaryInfo, pendingSummary, dealEpoch) {
        if (gameMode != GameMode.HOLDEM || heSeat == 0 || heStreet >= 4 || summaryInfo != null || pendingSummary != null) return@LaunchedEffect
        delay(580L)
        if (heSeat !in heFolded) {
            val revealedBoard = when (heStreet) {
                0 -> emptyList()
                1 -> heBoard5.take(3)
                2 -> heBoard5.take(4)
                else -> heBoard5
            }
            val strength = if (revealedBoard.isEmpty()) 1 else CasinoSolitaireEngine.evaluateHoldem7(heHands[heSeat], revealedBoard).tier
            if (heStreet >= 2 && strength <= 1 && kotlin.random.Random.nextFloat() < 0.25f && heFolded.size < effectivePlayers - 2) {
                heFolded = heFolded + heSeat
                rivalActionTag = heSeat to "Fold"
                banner = "${seatLabel(heSeat)} Folded"
            } else {
                hePot += 40
                rivalActionTag = heSeat to "Call ₹40"
                banner = "${seatLabel(heSeat)} Called"
            }
        }
        val alive = (0 until effectivePlayers).filter { it !in heFolded }
        if (alive.size <= 1) {
            val w = alive.firstOrNull() ?: 0
            if (w == 0) chips += hePot
            finishMatch(w == 0, "${seatLabel(w)} won Hold'em pot ($hePot chips)!")
            return@LaunchedEffect
        }
        var next = (heSeat + 1) % effectivePlayers
        var wrapped = false
        while (next in heFolded) {
            if (next == 0) wrapped = true
            next = (next + 1) % effectivePlayers
        }
        if (next == 0 || wrapped) {
            val nextStreet = heStreet + 1
            heStreet = nextStreet
            if (nextStreet >= 4) {
                val results = alive.map { s -> s to CasinoSolitaireEngine.evaluateHoldem7(heHands[s], heBoard5) }
                    .sortedByDescending { it.second.score }
                val winner = results.first()
                if (winner.first == 0) chips += hePot
                val show = results.map { (s, ev) ->
                    ShowdownSeatHand(seatLabel(s).substringBefore(" "), heHands[s], ev.label, isWinner = s == winner.first)
                }
                finishMatch(
                    winner.first == 0,
                    "${seatLabel(winner.first)} won $hePot chips with ${winner.second.label}!",
                    showdown = show,
                    board = heBoard5
                )
            } else {
                heSeat = 0
            }
        } else {
            heSeat = next
        }
    }

    val seatPartition = remember(gameMode, effectivePlayers, isLandscape) {
        when (gameMode) {
            GameMode.TEEN_PATTI, GameMode.HOLDEM -> partitionRivalSeats(effectivePlayers, isLandscape)
            else -> RivalSeatPartition(null, emptyList(), null)
        }
    }
    val rivalPodSize = when {
        !isLandscape -> 82.dp
        seatPartition.topSeats.size >= 2 -> 68.dp
        else -> 76.dp
    }

    @Composable
    fun PokerSeatWidget(s: Int, speechAlign: Alignment.Horizontal = Alignment.CenterHorizontally, compact: Boolean = false) {
        val seatAvatar = rivalAvatars[(s - 1) % rivalAvatars.size]
        val isPackedOrFolded = if (gameMode == GameMode.TEEN_PATTI) s in tpPacked else s in heFolded
        val cCount = if (isPackedOrFolded) 0 else if (gameMode == GameMode.TEEN_PATTI) 3 else 2
        val isSeatTurn = if (gameMode == GameMode.TEEN_PATTI) {
            tpSeat == s && summaryInfo == null && pendingSummary == null
        } else {
            heSeat == s && heStreet < 4 && summaryInfo == null && pendingSummary == null
        }
        val seatActionSpeech = rivalActionTag?.takeIf { it.first == s }?.second
            ?: if (isSeatTurn) "Playing..." else null
        RivalSeatPod(
            avatar = seatAvatar,
            displayName = seatAvatar.displayName,
            statLabel = when {
                gameMode == GameMode.TEEN_PATTI && isPackedOrFolded -> "Packed"
                gameMode == GameMode.TEEN_PATTI -> "3c"
                isPackedOrFolded -> "Folded"
                else -> "2c"
            },
            cardCount = cCount,
            mood = if (isSeatTurn) ToonMood.THINK else if (isPackedOrFolded) ToonMood.SHOCK else ToonMood.IDLE,
            isTurn = isSeatTurn,
            speech = seatActionSpeech,
            avatarSize = if (compact) rivalPodSize else 80.dp,
            compactHorizontal = compact,
            speechAlignment = speechAlign,
            allowTapEmote = true
        )
    }

    val dealerAvatar = rivalAvatars[0]
    val pTotBj = if (gameMode == GameMode.BLACKJACK) CasinoSolitaireEngine.blackjackTotal(bjPlayer) else 0
    val dTotBj = if (gameMode == GameMode.BLACKJACK) CasinoSolitaireEngine.blackjackTotal(bjDealer) else 0
    val canActCasino = summaryInfo == null && pendingSummary == null

    fun bjShowdown(pCards: List<PlayingCard>, dCards: List<PlayingCard>, playerWon: Boolean, dealerWon: Boolean): List<ShowdownSeatHand> = listOf(
        ShowdownSeatHand(saveState.playerName.substringBefore(" "), pCards, "${CasinoSolitaireEngine.blackjackTotal(pCards)} pts", isWinner = playerWon),
        ShowdownSeatHand("Dealer", dCards, "${CasinoSolitaireEngine.blackjackTotal(dCards)} pts", isWinner = dealerWon)
    )

    fun dealBlackjack() {
        if (!canActCasino || bjPhase != "bet") return
        val initPlayer = listOf(deck[0], deck[2])
        val initDealer = listOf(deck[1], deck[3])
        bjPlayer = initPlayer
        bjDealer = initDealer
        bjDeckIdx = 4
        chips -= bjStake
        cardFlights.launch("seat_dealer", "bj_player", card = deck[0], startFaceUp = false, endFaceUp = true, delayMs = 0, cardWidthDp = flightCardW)
        cardFlights.launch("seat_dealer", "bj_dealer", card = deck[1], startFaceUp = false, endFaceUp = true, delayMs = 90, cardWidthDp = flightCardW)
        cardFlights.launch("seat_dealer", "bj_player", card = deck[2], startFaceUp = false, endFaceUp = true, delayMs = 180, cardWidthDp = flightCardW)
        cardFlights.launch("seat_dealer", "bj_dealer", card = null, startFaceUp = false, endFaceUp = false, delayMs = 270, cardWidthDp = flightCardW)
        val initTot = CasinoSolitaireEngine.blackjackTotal(initPlayer)
        val dealerTot = CasinoSolitaireEngine.blackjackTotal(initDealer)
        if (initTot == 21) {
            bjPhase = "done"
            if (dealerTot == 21) {
                chips += bjStake
                finishMatch(false, "Push! Both hit Natural 21 (Stake returned)", showdown = bjShowdown(initPlayer, initDealer, false, false))
            } else {
                chips += (bjStake * 2.5).toInt()
                finishMatch(true, "NATURAL BLACKJACK 21! Paid 3:2!", showdown = bjShowdown(initPlayer, initDealer, true, false))
            }
        } else {
            bjPhase = "play"
            banner = "Hit, Stand, or Double!"
        }
    }

    fun hitBlackjack() {
        if (!canActCasino || bjPhase != "play") return
        val c = deck[bjDeckIdx++ % deck.size]
        val next = bjPlayer + c
        bjPlayer = next
        cardFlights.launch("seat_dealer", "bj_player", card = c, startFaceUp = false, endFaceUp = true, cardWidthDp = flightCardW, glowColor = DeckColors.EmeraldHighlight)
        val tot = CasinoSolitaireEngine.blackjackTotal(next)
        if (tot > 21) {
            bjPhase = "done"
            banner = "Bust at $tot!"
            finishMatch(false, "Bust at $tot! Dealer wins.", showdown = bjShowdown(next, bjDealer, false, true))
        }
    }

    fun standBlackjack() {
        if (!canActCasino || bjPhase != "play") return
        var d = bjDealer
        val prevCount = d.size
        while (CasinoSolitaireEngine.blackjackTotal(d) < 17) {
            d = d + deck[bjDeckIdx++ % deck.size]
        }
        d.drop(prevCount).forEachIndexed { idx, c ->
            cardFlights.launch("seat_dealer", "bj_dealer", card = c, startFaceUp = false, endFaceUp = true, delayMs = 160 + idx * 140, cardWidthDp = flightCardW)
        }
        bjDealer = d
        bjPhase = "done"
        val dt = CasinoSolitaireEngine.blackjackTotal(d)
        val isPush = dt == pTotBj
        val won = dt > 21 || pTotBj > dt
        if (isPush) chips += bjStake else if (won) chips += bjStake * 2
        banner = "You $pTotBj vs Dealer $dt"
        finishMatch(
            won,
            if (isPush) "Push! Both $pTotBj (Stake returned)" else "You: $pTotBj vs Dealer: $dt",
            showdown = bjShowdown(bjPlayer, d, won && !isPush, !won && !isPush)
        )
    }

    fun doubleBlackjack() {
        if (!canActCasino || bjPhase != "play" || bjPlayer.size != 2) return
        val doubledStake = bjStake * 2
        chips -= bjStake
        val dblCard = deck[bjDeckIdx++ % deck.size]
        val next = bjPlayer + dblCard
        bjPlayer = next
        cardFlights.launch("seat_dealer", "bj_player", card = dblCard, startFaceUp = false, endFaceUp = true, cardWidthDp = flightCardW)
        val pt = CasinoSolitaireEngine.blackjackTotal(next)
        if (pt > 21) {
            bjPhase = "done"
            banner = "Doubled & Busted at $pt!"
            finishMatch(false, "Doubled & Busted at $pt!", showdown = bjShowdown(next, bjDealer, false, true))
        } else {
            var d = bjDealer
            val prevCount = d.size
            while (CasinoSolitaireEngine.blackjackTotal(d) < 17) {
                d = d + deck[bjDeckIdx++ % deck.size]
            }
            d.drop(prevCount).forEachIndexed { idx, c ->
                cardFlights.launch("seat_dealer", "bj_dealer", card = c, startFaceUp = false, endFaceUp = true, delayMs = 180 + idx * 140, cardWidthDp = flightCardW)
            }
            bjDealer = d
            bjPhase = "done"
            val dt = CasinoSolitaireEngine.blackjackTotal(d)
            val isPush = dt == pt
            val won = dt > 21 || pt > dt
            if (isPush) chips += doubledStake else if (won) chips += doubledStake * 2
            banner = "Doubled $pt vs Dealer $dt"
            finishMatch(
                won,
                if (isPush) "Push on Double! Both $pt" else "Doubled $pt vs Dealer $dt!",
                showdown = bjShowdown(next, d, won && !isPush, !won && !isPush)
            )
        }
    }

    fun dealBaccarat() {
        if (!canActCasino) return
        val p = mutableListOf(deck[0], deck[2])
        val b = mutableListOf(deck[1], deck[3])
        var idx = 4
        var pv = CasinoSolitaireEngine.baccaratValue(p)
        var bv = CasinoSolitaireEngine.baccaratValue(b)
        if (pv < 8 && bv < 8) {
            var playerThird: PlayingCard? = null
            if (pv <= 5) {
                playerThird = deck[idx++]
                p.add(playerThird)
            }
            val bankerDraws = if (playerThird == null) {
                bv <= 5
            } else {
                val p3 = CasinoSolitaireEngine.baccaratValue(listOf(playerThird))
                when (bv) {
                    0, 1, 2 -> true
                    3 -> p3 != 8
                    4 -> p3 in 2..7
                    5 -> p3 in 4..7
                    6 -> p3 in 6..7
                    else -> false
                }
            }
            if (bankerDraws) b.add(deck[idx++])
        }
        p.forEachIndexed { i, c ->
            cardFlights.launch("seat_dealer", "center", card = c, startFaceUp = false, endFaceUp = true, delayMs = i * 110, cardWidthDp = flightCardW)
        }
        b.forEachIndexed { i, c ->
            cardFlights.launch("seat_dealer", "center", card = c, startFaceUp = false, endFaceUp = true, delayMs = 55 + i * 110, cardWidthDp = flightCardW)
        }
        bacPlayer = p
        bacBanker = b
        pv = CasinoSolitaireEngine.baccaratValue(p)
        bv = CasinoSolitaireEngine.baccaratValue(b)
        val winSide = when {
            pv > bv -> "PLAYER"
            bv > pv -> "BANKER"
            else -> "TIE (8:1)"
        }
        val won = bacSide == winSide
        if (won) chips += if (winSide.startsWith("TIE")) bacStake * 8 else bacStake else chips -= bacStake
        banner = "Player $pv vs Banker $bv → $winSide"
        finishMatch(
            won,
            "Player $pv vs Banker $bv → $winSide wins!",
            showdown = listOf(
                ShowdownSeatHand("Player", p.toList(), "$pv pts", isWinner = pv > bv),
                ShowdownSeatHand("Banker", b.toList(), "$bv pts", isWinner = bv > pv)
            )
        )
    }

    BackHandler(onBack = onExitLobby)

    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape,
        flightController = cardFlights,
        headerContent = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(onClick = onExitLobby, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(17.dp))
                }
                Column {
                    SuitRichText(
                        text = gameMode.title,
                        color = DeckColors.GoldAccent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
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
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(0.6f, fill = false).horizontalScroll(rememberScrollState())
            ) {
                if (gameMode.category == GameCategory.CASINO) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF1A0F0A).copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.height(25.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text("₹$chips", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
                if (gameMode.allowedSeatCounts().size > 1) {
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
                ParlorHeaderChip(
                    label = "Lobby",
                    accentColor = DeckColors.RoseLoss.copy(alpha = 0.78f),
                    textColor = Color(0xFFFDA4AF),
                    onClick = onExitLobby
                )
            }
        },
        topSeatsContent = when {
            gameMode == GameMode.BLACKJACK -> {
                {
                    RivalSeatPod(
                        avatar = dealerAvatar,
                        displayName = dealerAvatar.displayName,
                        statLabel = if (bjPhase == "play") "Dealer · ?" else if (bjPhase == "done") "Dealer · $dTotBj" else "Dealer",
                        cardCount = bjDealer.size,
                        mood = when {
                            bjPhase == "play" -> ToonMood.THINK
                            bjPhase == "done" && dTotBj > 21 -> ToonMood.SHOCK
                            bjPhase == "done" && (pTotBj > 21 || dTotBj > pTotBj) -> ToonMood.HAPPY
                            bjPhase == "done" && pTotBj > dTotBj -> ToonMood.SHOCK
                            else -> ToonMood.IDLE
                        },
                        isTurn = bjPhase == "done" && pendingSummary != null,
                        speech = if (bjPhase == "done" && pendingSummary != null) "Total $dTotBj" else null,
                        avatarSize = if (isLandscape) 72.dp else 86.dp,
                        compactHorizontal = false,
                        allowTapEmote = true,
                        modifier = Modifier.cardFlightAnchor("seat_dealer")
                    )
                }
            }
            gameMode == GameMode.BACCARAT -> {
                {
                    RivalSeatPod(
                        avatar = dealerAvatar,
                        displayName = dealerAvatar.displayName,
                        statLabel = "House Dealer",
                        cardCount = bacBanker.size,
                        mood = ToonMood.IDLE,
                        isTurn = false,
                        speech = null,
                        avatarSize = if (isLandscape) 76.dp else 88.dp,
                        compactHorizontal = false,
                        allowTapEmote = true,
                        modifier = Modifier.cardFlightAnchor("seat_dealer")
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
                            PokerSeatWidget(s = s, compact = isLandscape && seatPartition.topSeats.size >= 2)
                        }
                    }
                }
            }
            else -> null
        },
        leftSeatContent = seatPartition.leftSeat?.let { lSeat ->
            { PokerSeatWidget(s = lSeat, speechAlign = Alignment.Start) }
        },
        rightSeatContent = seatPartition.rightSeat?.let { rSeat ->
            { PokerSeatWidget(s = rSeat, speechAlign = Alignment.End) }
        },
        playerSeatContent = {
            val isMyCasinoTurn = when (gameMode) {
                GameMode.TEEN_PATTI -> tpSeat == 0 && 0 !in tpPacked && canActCasino
                GameMode.HOLDEM -> heSeat == 0 && heStreet < 4 && canActCasino
                GameMode.BLACKJACK -> bjPhase == "play" && canActCasino
                else -> canActCasino
            }
            val seatAvatarSize = when {
                gameMode.category != GameCategory.CASINO -> if (isLandscape) 68.dp else 78.dp
                isLandscape -> 72.dp
                else -> 84.dp
            }
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = playerMood,
                isTurn = isMyCasinoTurn,
                speech = playerSpeech,
                avatarSize = seatAvatarSize,
                modifier = Modifier.cardFlightAnchor("seat_0")
            )
        },
        bottomDockContent = {
            when (gameMode) {
                GameMode.BLACKJACK -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1A0F0A).copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                                Text("₹$chips", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 10.5.sp, maxLines = 1)
                            }
                        }
                        if (bjPhase == "bet") {
                            listOf(50, 100, 250).forEach { st ->
                                val sel = bjStake == st
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (sel) DeckColors.GoldAccent else Color(0xFF1A0F0A).copy(alpha = 0.85f),
                                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = if (sel) 1f else 0.45f)),
                                    modifier = Modifier.height(30.dp).clickable(enabled = canActCasino) { bjStake = st }
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                        Text("₹$st", color = if (sel) DeckColors.InkDark else Color.White, fontWeight = FontWeight.Bold, fontSize = 10.5.sp, maxLines = 1)
                                    }
                                }
                            }
                            Button(
                                enabled = canActCasino,
                                onClick = { dealBlackjack() },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Deal", color = DeckColors.InkDark, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
                            }
                        } else if (bjPhase == "play") {
                            Button(
                                enabled = canActCasino,
                                onClick = { hitBlackjack() },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Hit", color = DeckColors.InkDark, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
                            }
                            Button(
                                enabled = canActCasino,
                                onClick = { standBlackjack() },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text("Stand", color = DeckColors.InkDark, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1)
                            }
                            if (bjPlayer.size == 2) {
                                OutlinedButton(
                                    enabled = canActCasino,
                                    onClick = { doubleBlackjack() },
                                    border = BorderStroke(1.dp, DeckColors.GoldAccent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Double", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF1A0F0A).copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                    Text("Revealing...", color = DeckColors.GoldAccent, fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                GameMode.BACCARAT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF1A0F0A).copy(alpha = 0.90f),
                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
                                Text("₹$chips", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 10.5.sp, maxLines = 1)
                            }
                        }
                        listOf("PLAYER", "BANKER", "TIE (8:1)").forEach { s ->
                            val sel = bacSide == s
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (sel) DeckColors.GoldAccent else Color(0xFF1A0F0A).copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = if (sel) 1f else 0.45f)),
                                modifier = Modifier.height(30.dp).clickable(enabled = canActCasino) { bacSide = s }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(s, color = if (sel) DeckColors.InkDark else Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, maxLines = 1)
                                }
                            }
                        }
                        Button(
                            enabled = canActCasino,
                            onClick = { dealBaccarat() },
                            colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Deal (₹$bacStake)", color = DeckColors.InkDark, fontWeight = FontWeight.ExtraBold, fontSize = 10.5.sp, maxLines = 1)
                        }
                    }
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF140C08).copy(alpha = 0.82f),
                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val dockText = when (gameMode) {
                            GameMode.TEEN_PATTI -> "${tpVariant.label} · Bank ₹$chips · Chaal ₹$tpChaal · ${if (tpSeen) "Seen" else "Blind"}"
                            GameMode.HOLDEM -> "Bank ₹$chips · Pot ₹$hePot · Street ${listOf("Pre-Flop", "Flop", "Turn", "River", "Showdown").getOrElse(heStreet) { "" }}"
                            GameMode.VIDEO_POKER -> "Bank ₹$chips · ${vpHeld.size}/5 Held · Jacks or Better"
                            GameMode.HIGH_LOW -> "Bank ₹$chips · Streak $hlStreak · Current Multiplier ₹$hlBank"
                            GameMode.SOLITAIRE -> "Klondike · Foundations ${klFoundations.sumOf { it.size }}/52 · Stock ${klStock.size}"
                            GameMode.SPIDER -> "Spider · Runs $spCompleted/8 · Deals Left ${spStock.size / 10}"
                            GameMode.FREECELL -> "FreeCell · Foundations ${fcFoundations.sumOf { it.size }}/52"
                            GameMode.PYRAMID -> "Pyramid · Clear pairs summing to 13 · Stock ${pyStock.size}"
                            GameMode.TRIPEAKS, GameMode.GOLF -> "${gameMode.title} · Chain Score $chainScore · Stock ${tpStock.size}"
                            GameMode.MEMORY -> "Memory · Pairs ${memMatched.size / 2}/10 · Moves $memMoves"
                            else -> gameMode.subtitle
                        }
                        SuitRichText(
                            text = dockText,
                            color = DeckColors.GoldAccent,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    ) {
        // Framed Center Felt Workspace
        val casinoCardW = if (isLandscape) 48.dp else 56.dp
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            when (gameMode) {
                GameMode.TEEN_PATTI -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TeenPattiVariant.entries.forEach { v ->
                                val sel = v == tpVariant
                                Surface(shape = RoundedCornerShape(8.dp), color = if (sel) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.45f), modifier = Modifier.clickable { tpVariant = v }) {
                                    Text(v.label, color = if (sel) DeckColors.InkDark else Color.White, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                            Surface(shape = RoundedCornerShape(12.dp), color = Color.Black.copy(alpha = 0.45f), border = BorderStroke(1.dp, DeckColors.GoldAccent)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = DeckColors.GoldAccent) {
                                        Text("D", color = DeckColors.InkDark, fontWeight = FontWeight.Black, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                    }
                                    Text("POT ₹$tpPot · Chaal ₹$tpChaal", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    if (tpVariant == TeenPattiVariant.HUKAM && tpHukamCard != null) {
                                        Text("Hukam: ${tpHukamCard.rank.label}", color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                tpHands.getOrElse(0) { emptyList() }.forEach { c ->
                                    if (tpSeen || tpShowdownRevealed) OriginalPlayingCardView(card = c, isPlayable = false, isCompactTrick = true, cardWidth = casinoCardW)
                                    else Box(modifier = Modifier.clickable { tpSeen = true }) { FaceDownCardView(cardBack = saveState.cardBack, cardWidth = casinoCardW) }
                                }
                            }
                            if (tpShowdownRevealed) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (1 until effectivePlayers).filter { it !in tpPacked }.forEach { s ->
                                        val ev = CasinoSolitaireEngine.evaluateTeenPatti(tpHands[s], tpVariant, tpHukamCard?.rank)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Black.copy(alpha = 0.42f),
                                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.38f))
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                                Text("${seatLabel(s).substringBefore(" ")} · ${ev.label}", color = DeckColors.GoldAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                                    tpHands[s].forEach { c -> OriginalPlayingCardView(card = c, isPlayable = false, isCompactTrick = true, cardWidth = if (isLandscape) 28.dp else 36.dp) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!tpSeen) {
                                    Button(
                                        enabled = canActCasino,
                                        onClick = { tpSeen = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                        modifier = Modifier.height(30.dp)
                                    ) {
                                        Text("See Cards", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Button(
                                    enabled = tpSeat == 0 && 0 !in tpPacked && canActCasino,
                                    onClick = {
                                        val cost = if (tpSeen) tpChaal else tpChaal / 2
                                        chips -= cost; tpPot += cost
                                        banner = if (tpSeen) "You bet Chaal ₹$cost" else "You played Blind ₹$cost"
                                        var next = 1 % effectivePlayers
                                        while (next in tpPacked) next = (next + 1) % effectivePlayers
                                        tpSeat = next
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(if (tpSeen) "Chaal ₹$tpChaal" else "Blind ₹${tpChaal / 2}", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    enabled = tpSeat == 0 && 0 !in tpPacked && canActCasino,
                                    onClick = {
                                        tpSeen = true
                                        tpShowdownRevealed = true
                                        val alive = (0 until effectivePlayers).filter { it !in tpPacked }
                                        val scored = alive.map { s -> s to CasinoSolitaireEngine.evaluateTeenPatti(tpHands[s], tpVariant, tpHukamCard?.rank) }
                                            .sortedByDescending { it.second.score }
                                        val winner = scored.first()
                                        if (winner.first == 0) chips += tpPot
                                        val show = scored.map { (s, ev) ->
                                            ShowdownSeatHand(seatLabel(s).substringBefore(" "), tpHands[s], ev.label, isWinner = s == winner.first)
                                        }
                                        finishMatch(
                                            winner.first == 0,
                                            "Showdown (${tpVariant.label}): ${seatLabel(winner.first)} won ₹$tpPot with ${winner.second.label}!",
                                            showdown = show
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Showdown", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    enabled = tpSeat == 0 && canActCasino,
                                    onClick = { finishMatch(false, "You Packed Teen Patti pot ₹$tpPot.", immediate = true) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Pack", color = DeckColors.RoseLoss, fontSize = 10.5.sp)
                                }
                            }
                        }
                    }

                    GameMode.HOLDEM -> {
                        val visibleBoard = when (heStreet) {
                            0 -> emptyList()
                            1 -> heBoard5.take(3)
                            2 -> heBoard5.take(4)
                            else -> heBoard5
                        }
                        val myHand = heHands.getOrElse(0) { emptyList() }
                        val liveEval = if (visibleBoard.size >= 3) CasinoSolitaireEngine.evaluateHoldem7(myHand, visibleBoard).label else "Pre-Flop"
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = DeckColors.GoldAccent) {
                                        Text("D", color = DeckColors.InkDark, fontWeight = FontWeight.Black, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                    }
                                    Text("POT ₹$hePot · Your Best: $liveEval", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (i in 0 until 5) {
                                        val bc = visibleBoard.getOrNull(i)
                                        if (bc != null) OriginalPlayingCardView(card = bc, isPlayable = false, isCompactTrick = true, cardWidth = casinoCardW)
                                        else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = casinoCardW)
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                myHand.forEach { c -> OriginalPlayingCardView(card = c, isPlayable = true, isCompactTrick = true, cardWidth = casinoCardW) }
                            }
                            if (heStreet >= 4) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    (1 until effectivePlayers).filter { it !in heFolded }.forEach { s ->
                                        val ev = CasinoSolitaireEngine.evaluateHoldem7(heHands[s], heBoard5)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Black.copy(alpha = 0.42f),
                                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.38f))
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                                                Text("${seatLabel(s).substringBefore(" ")} · ${ev.label}", color = DeckColors.GoldAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                                                    heHands[s].forEach { c -> OriginalPlayingCardView(card = c, isPlayable = false, isCompactTrick = true, cardWidth = if (isLandscape) 28.dp else 36.dp) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Button(
                                    enabled = heSeat == 0 && heStreet < 4 && canActCasino,
                                    onClick = {
                                        hePot += 40; chips -= 40
                                        banner = "You Checked / Called ₹40"
                                        var next = 1 % effectivePlayers
                                        while (next in heFolded && next != 0) next = (next + 1) % effectivePlayers
                                        if (next == 0) heStreet += 1 else heSeat = next
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Check / Call ₹40", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    enabled = heSeat == 0 && heStreet < 4 && canActCasino,
                                    onClick = {
                                        hePot += 100; chips -= 100
                                        banner = "You Raised ₹100!"
                                        var next = 1 % effectivePlayers
                                        while (next in heFolded && next != 0) next = (next + 1) % effectivePlayers
                                        if (next == 0) heStreet += 1 else heSeat = next
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text("Bet +₹100", color = DeckColors.InkDark, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    enabled = heSeat == 0 && heStreet < 4 && canActCasino,
                                    onClick = { finishMatch(false, "You Folded Texas Hold'em pot ₹$hePot.", immediate = true) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) { Text("Fold", color = DeckColors.RoseLoss, fontSize = 10.5.sp) }
                            }
                        }
                    }

                    GameMode.BLACKJACK -> {
                        val pTot = CasinoSolitaireEngine.blackjackTotal(bjPlayer)
                        val bjCardW = if (isLandscape) 42.dp else 54.dp
                        val dealerLabel = if (bjPhase == "play") "DEALER (?)" else "DEALER ($dTotBj)"
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    "BLACKJACK PAYS 3:2 · DEALER STANDS ON ALL 17s",
                                    color = DeckColors.GoldAccent.copy(alpha = 0.90f),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                            if (bjPhase == "bet") {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = bjCardW)
                                    FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = bjCardW)
                                }
                                Text(
                                    "Choose your stake below & tap Deal",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            } else if (isLandscape) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(dealerLabel, color = Color(0xFFFCA5A5), fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), modifier = Modifier.cardFlightAnchor("bj_dealer")) {
                                            bjDealer.forEachIndexed { idx, c ->
                                                FlipRevealCard(
                                                    card = c,
                                                    faceUp = !(bjPhase == "play" && idx == 1),
                                                    cardBack = saveState.cardBack,
                                                    cardWidth = bjCardW,
                                                    entryOffsetY = -28f,
                                                    cardKey = "bjd_${dealEpoch}_${idx}_${c.id}"
                                                )
                                            }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("YOU ($pTot)", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                                        Row(horizontalArrangement = Arrangement.spacedBy((-6).dp), modifier = Modifier.cardFlightAnchor("bj_player")) {
                                            bjPlayer.forEachIndexed { idx, c ->
                                                FlipRevealCard(
                                                    card = c,
                                                    faceUp = true,
                                                    cardBack = saveState.cardBack,
                                                    cardWidth = bjCardW,
                                                    isPlayable = true,
                                                    entryOffsetY = -36f,
                                                    cardKey = "bjp_${dealEpoch}_${idx}_${c.id}"
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(dealerLabel, color = Color(0xFFFCA5A5), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.cardFlightAnchor("bj_dealer")) {
                                        bjDealer.forEachIndexed { idx, c ->
                                            FlipRevealCard(
                                                card = c,
                                                faceUp = !(bjPhase == "play" && idx == 1),
                                                cardBack = saveState.cardBack,
                                                cardWidth = bjCardW,
                                                entryOffsetY = -28f,
                                                cardKey = "bjd_${dealEpoch}_${idx}_${c.id}"
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("YOU ($pTot)", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.cardFlightAnchor("bj_player")) {
                                        bjPlayer.forEachIndexed { idx, c ->
                                            FlipRevealCard(
                                                card = c,
                                                faceUp = true,
                                                cardBack = saveState.cardBack,
                                                cardWidth = bjCardW,
                                                isPlayable = true,
                                                entryOffsetY = -36f,
                                                cardKey = "bjp_${dealEpoch}_${idx}_${c.id}"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.BACCARAT -> {
                        val bacCardW = if (isLandscape) 44.dp else 54.dp
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.Black.copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    "PUNTO BANCO · PLAYER 1:1 · BANKER 1:1 · TIE 8:1",
                                    color = DeckColors.GoldAccent.copy(alpha = 0.90f),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                            if (bacPlayer.isNotEmpty()) {
                                Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            "PLAYER (${CasinoSolitaireEngine.baccaratValue(bacPlayer)})${if (bacSide == "PLAYER") " ★" else ""}",
                                            color = if (bacSide == "PLAYER") DeckColors.GoldAccent else Color(0xFF93C5FD),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            bacPlayer.forEach { OriginalPlayingCardView(it, false, true, cardWidth = bacCardW) }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            "BANKER (${CasinoSolitaireEngine.baccaratValue(bacBanker)})${if (bacSide == "BANKER") " ★" else ""}",
                                            color = if (bacSide == "BANKER") DeckColors.GoldAccent else Color(0xFFFCA5A5),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.5.sp
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.cardFlightAnchor("center")) {
                                            bacBanker.forEachIndexed { idx, c ->
                                                FlipRevealCard(card = c, faceUp = true, cardBack = saveState.cardBack, cardWidth = bacCardW, entryOffsetY = -28f, cardKey = "bacb_${dealEpoch}_${idx}_${c.id}")
                                            }
                                        }
                                    }
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = bacCardW)
                                    FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = bacCardW)
                                }
                                Text(
                                    "Pick a side below & tap Deal",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    GameMode.VIDEO_POKER -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
                        ) {
                            Text("Tap cards to HOLD, then Draw! (Jacks or Better pays)", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                vpHand.forEachIndexed { idx, c ->
                                    val isHeld = idx in vpHeld
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = !vpDrawn) {
                                        vpHeld = if (isHeld) vpHeld - idx else vpHeld + idx
                                    }) {
                                        OriginalPlayingCardView(card = c, isPlayable = isHeld, isCompactTrick = isLandscape, cardWidth = if (isLandscape) 52.dp else 62.dp)
                                        Text(if (isHeld) "HELD" else "DRAW", color = if (isHeld) DeckColors.GoldAccent else Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    }
                                }
                            }
                            if (!vpDrawn) {
                                Button(onClick = {
                                    var nextIdx = 5
                                    val nextHand = vpHand.mapIndexed { i, c -> if (i in vpHeld) c else deck[nextIdx++] }
                                    vpHand = nextHand
                                    vpDrawn = true
                                    val (label, mult) = CasinoSolitaireEngine.evaluateVideoPoker(nextHand)
                                    if (mult > 0) chips += mult * 100
                                    finishMatch(mult > 0, "$label! Payout ${mult}x (${mult * 100} chips)")
                                }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                    Text("Draw Cards", color = DeckColors.InkDark, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    GameMode.HIGH_LOW -> {
                        val cur = deck[hlIdx % deck.size]
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 10.dp)
                        ) {
                            Text("Streak: $hlStreak · Bank: ₹$hlBank", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            OriginalPlayingCardView(card = cur, isPlayable = true, isCompactTrick = isLandscape, cardWidth = if (isLandscape) 54.dp else 64.dp)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = {
                                    val nxt = deck[(hlIdx + 1) % deck.size]
                                    hlIdx += 1
                                    if (nxt.rank.power >= cur.rank.power) {
                                        hlStreak += 1; hlBank *= 2; banner = "Correct! ${nxt.rank.label}${nxt.suit.symbol} is Higher/Equal!"
                                    } else {
                                        finishMatch(false, "Streak ended on ${nxt.rank.label}${nxt.suit.symbol}!")
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight)) { Text("Higher / =", fontWeight = FontWeight.Bold) }

                                Button(onClick = {
                                    val nxt = deck[(hlIdx + 1) % deck.size]
                                    hlIdx += 1
                                    if (nxt.rank.power <= cur.rank.power) {
                                        hlStreak += 1; hlBank *= 2; banner = "Correct! ${nxt.rank.label}${nxt.suit.symbol} is Lower/Equal!"
                                    } else {
                                        finishMatch(false, "Streak ended on ${nxt.rank.label}${nxt.suit.symbol}!")
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))) { Text("Lower / =", fontWeight = FontWeight.Bold) }

                                if (hlStreak > 0) {
                                    Button(onClick = {
                                        chips += hlBank
                                        finishMatch(true, "Cashed out ₹$hlBank after $hlStreak correct guesses!")
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) { Text("Cash Out", color = DeckColors.InkDark, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }

                    GameMode.SOLITAIRE -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val topW = ((maxWidth - 40.dp) / 7f).coerceIn(36.dp, 54.dp)
                            val topH = topW * 1.48f
                            val colW = ((maxWidth - 24.dp) / 7f).coerceIn(38.dp, 58.dp)
                            val stepOverlap = -(colW * 0.92f)
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                            if (klStock.isNotEmpty()) {
                                                klWaste = klWaste + klStock.first(); klStock = klStock.drop(1)
                                            } else if (klWaste.isNotEmpty()) {
                                                klStock = klWaste; klWaste = emptyList()
                                            }
                                            klSel = null
                                        }) {
                                            FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = topW)
                                            Text("Stock (${klStock.size})", color = DeckColors.GoldAccent, fontSize = 8.5.sp)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = klWaste.isNotEmpty()) {
                                            klSel = if (klSel == ("waste" to 0)) null else ("waste" to 0)
                                        }) {
                                            klWaste.lastOrNull()?.let { OriginalPlayingCardView(it, klSel == ("waste" to 0), true, cardWidth = topW) }
                                                ?: FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = topW)
                                            Text("Waste", color = Color.White, fontSize = 8.5.sp)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        klFoundations.forEachIndexed { fIdx, fPile ->
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = Color.Black.copy(alpha = 0.4f),
                                                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                                                modifier = Modifier.clickable {
                                                    val sel = klSel ?: return@clickable
                                                    val cand = if (sel.first == "waste") klWaste.lastOrNull() else klCols.getOrNull(sel.second)?.lastOrNull()?.card
                                                    if (cand != null && CasinoSolitaireEngine.canMoveToFoundation(cand, fPile.lastOrNull())) {
                                                        klFoundations = klFoundations.mapIndexed { i, p -> if (i == fIdx) p + cand else p }
                                                        if (sel.first == "waste") klWaste = klWaste.dropLast(1)
                                                        else klCols = klCols.mapIndexed { ci, col ->
                                                            if (ci != sel.second) col else col.dropLast(1).let { rem ->
                                                                if (rem.isNotEmpty() && !rem.last().faceUp) rem.dropLast(1) + rem.last().copy(faceUp = true) else rem
                                                            }
                                                        }
                                                        klSel = null
                                                        if (klFoundations.sumOf { it.size } == 52) finishMatch(true, "Completed Klondike Solitaire!")
                                                    }
                                                }
                                            ) {
                                                Box(modifier = Modifier.size(topW, topH), contentAlignment = Alignment.Center) {
                                                    fPile.lastOrNull()?.let { OriginalPlayingCardView(it, false, true, cardWidth = topW) }
                                                        ?: Text("A${Suit.entries[fIdx].symbol}", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    klCols.forEachIndexed { cIdx, col ->
                                        val isSelCol = klSel == ("col" to cIdx)
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(stepOverlap),
                                            modifier = Modifier.width(colW).clickable {
                                                val sel = klSel
                                                if (sel == null) {
                                                    if (col.isNotEmpty()) klSel = "col" to cIdx
                                                } else if (sel == ("col" to cIdx)) {
                                                    klSel = null
                                                } else if (sel.first == "waste") {
                                                    val card = klWaste.lastOrNull()
                                                    if (card != null && CasinoSolitaireEngine.canMoveKlondikeToCol(card, col.lastOrNull()?.card)) {
                                                        klWaste = klWaste.dropLast(1)
                                                        klCols = klCols.mapIndexed { ci, cc -> if (ci == cIdx) cc + KlondikeItem(card, true) else cc }
                                                        klSel = null
                                                    } else klSel = null
                                                } else {
                                                    val src = klCols[sel.second]
                                                    val faceUps = src.filter { it.faceUp }
                                                    val movedIdx = faceUps.indexOfFirst { CasinoSolitaireEngine.canMoveKlondikeToCol(it.card, col.lastOrNull()?.card) }
                                                    if (movedIdx >= 0) {
                                                        val moving = faceUps.drop(movedIdx)
                                                        val remSrc = src.dropLast(moving.size).let { rem ->
                                                            if (rem.isNotEmpty() && !rem.last().faceUp) rem.dropLast(1) + rem.last().copy(faceUp = true) else rem
                                                        }
                                                        klCols = klCols.mapIndexed { ci, cc ->
                                                            when (ci) {
                                                                sel.second -> remSrc
                                                                cIdx -> cc + moving
                                                                else -> cc
                                                            }
                                                        }
                                                    }
                                                    klSel = null
                                                }
                                            }
                                        ) {
                                            if (col.isEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color.Black.copy(alpha = 0.25f),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                                    modifier = Modifier.size(colW, colW * 1.48f)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text("K", color = Color.White.copy(alpha = 0.4f), fontSize = 11.sp)
                                                    }
                                                }
                                            }
                                            col.forEach { item ->
                                                if (item.faceUp) OriginalPlayingCardView(item.card, isSelCol, true, cardWidth = colW)
                                                else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = colW)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.SPIDER -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val colW = ((maxWidth - 18.dp) / 10f).coerceIn(31.dp, 50.dp)
                            val stepOverlap = -(colW * 0.94f)
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Completed Runs: $spCompleted / 8", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Button(enabled = spStock.size >= 10, onClick = {
                                        val row = spStock.take(10); spStock = spStock.drop(10)
                                        spCols = spCols.mapIndexed { idx, col -> col + KlondikeItem(row[idx], true) }
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                        Text("Deal 10 (${spStock.size / 10})", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    spCols.forEachIndexed { cIdx, col ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(stepOverlap),
                                            modifier = Modifier.width(colW).clickable {
                                                val sel = spSelCol
                                                if (sel == null) {
                                                    if (col.isNotEmpty()) spSelCol = cIdx
                                                } else if (sel == cIdx) {
                                                    spSelCol = null
                                                } else {
                                                    val src = spCols[sel]
                                                    val tail = mutableListOf<KlondikeItem>()
                                                    for (i in src.lastIndex downTo 0) {
                                                        val cur = src[i]
                                                        if (!cur.faceUp) break
                                                        if (tail.isEmpty() || (cur.card.suit == tail.first().card.suit && cur.card.rank.power == tail.first().card.rank.power + 1)) {
                                                            tail.add(0, cur)
                                                        } else break
                                                    }
                                                    val destTop = col.lastOrNull()?.card
                                                    val movableIdx = tail.indexOfFirst { destTop == null || it.card.rank.power + 1 == destTop.rank.power }
                                                    if (movableIdx >= 0) {
                                                        val moving = tail.drop(movableIdx)
                                                        var nextDest = col + moving
                                                        if (nextDest.size >= 13) {
                                                            val last13 = nextDest.takeLast(13)
                                                            if (last13.all { it.faceUp && it.card.suit == last13[0].card.suit } &&
                                                                last13.map { it.card.rank.power } == (14 downTo 2).toList()
                                                            ) {
                                                                nextDest = nextDest.dropLast(13)
                                                                spCompleted += 1
                                                            }
                                                        }
                                                        val nextSrc = src.dropLast(moving.size).let { rem ->
                                                            if (rem.isNotEmpty() && !rem.last().faceUp) rem.dropLast(1) + rem.last().copy(faceUp = true) else rem
                                                        }
                                                        spCols = spCols.mapIndexed { ci, cc ->
                                                            when (ci) { sel -> nextSrc; cIdx -> nextDest; else -> cc }
                                                        }
                                                        if (spCompleted >= 8) finishMatch(true, "Completed all 8 Spider runs!")
                                                    }
                                                    spSelCol = null
                                                }
                                            }
                                        ) {
                                            col.forEach { item ->
                                                if (item.faceUp) OriginalPlayingCardView(item.card, spSelCol == cIdx, true, cardWidth = colW)
                                                else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = colW)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.FREECELL -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val slotW = ((maxWidth - 36.dp) / 8f).coerceIn(33.dp, 48.dp)
                            val slotH = slotW * 1.48f
                            val colW = ((maxWidth - 21.dp) / 8f).coerceIn(34.dp, 54.dp)
                            val stepOverlap = -(colW * 0.94f)
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        fcCells.forEachIndexed { idx, card ->
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = Color.Black.copy(alpha = 0.45f),
                                                border = BorderStroke(1.dp, if (fcSel == ("cell" to idx)) DeckColors.GoldAccent else Color.White.copy(alpha = 0.35f)),
                                                modifier = Modifier.size(slotW, slotH).clickable {
                                                    val sel = fcSel
                                                    if (sel == null && card != null) fcSel = "cell" to idx
                                                    else if (sel != null && card == null) {
                                                        val moving = if (sel.first == "cell") fcCells[sel.second] else fcCols[sel.second].lastOrNull()
                                                        if (moving != null) {
                                                            fcCells = fcCells.mapIndexed { i, x -> if (i == idx) moving else if (sel.first == "cell" && i == sel.second) null else x }
                                                            if (sel.first == "col") fcCols = fcCols.mapIndexed { ci, col -> if (ci == sel.second) col.dropLast(1) else col }
                                                        }
                                                        fcSel = null
                                                    } else fcSel = null
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    card?.let { OriginalPlayingCardView(it, fcSel == ("cell" to idx), true, cardWidth = slotW) }
                                                        ?: Text("FREE", color = Color.White.copy(alpha = 0.45f), fontSize = 8.sp)
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        fcFoundations.forEachIndexed { fIdx, pile ->
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = Color.Black.copy(alpha = 0.45f),
                                                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                                                modifier = Modifier.size(slotW, slotH).clickable {
                                                    val sel = fcSel ?: return@clickable
                                                    val moving = if (sel.first == "cell") fcCells[sel.second] else fcCols[sel.second].lastOrNull()
                                                    if (moving != null && CasinoSolitaireEngine.canMoveToFoundation(moving, pile.lastOrNull())) {
                                                        fcFoundations = fcFoundations.mapIndexed { i, p -> if (i == fIdx) p + moving else p }
                                                        if (sel.first == "cell") fcCells = fcCells.mapIndexed { i, x -> if (i == sel.second) null else x }
                                                        else fcCols = fcCols.mapIndexed { ci, col -> if (ci == sel.second) col.dropLast(1) else col }
                                                        fcSel = null
                                                        if (fcFoundations.sumOf { it.size } == 52) finishMatch(true, "Completed FreeCell Solitaire!")
                                                    }
                                                }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    pile.lastOrNull()?.let { OriginalPlayingCardView(it, false, true, cardWidth = slotW) }
                                                        ?: Text("A${Suit.entries[fIdx].symbol}", color = DeckColors.GoldAccent, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .verticalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    fcCols.forEachIndexed { cIdx, col ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(stepOverlap),
                                            modifier = Modifier.width(colW).clickable {
                                                val sel = fcSel
                                                if (sel == null) {
                                                    if (col.isNotEmpty()) fcSel = "col" to cIdx
                                                } else if (sel == ("col" to cIdx)) {
                                                    fcSel = null
                                                } else {
                                                    val moving = if (sel.first == "cell") fcCells[sel.second] else fcCols[sel.second].lastOrNull()
                                                    val destTop = col.lastOrNull()
                                                    val canPlace = moving != null && (destTop == null || (moving.suit.isRed != destTop.suit.isRed && moving.rank.power + 1 == destTop.rank.power))
                                                    if (canPlace) {
                                                        fcCols = fcCols.mapIndexed { ci, cc ->
                                                            when {
                                                                ci == cIdx -> cc + moving!!
                                                                sel.first == "col" && ci == sel.second -> cc.dropLast(1)
                                                                else -> cc
                                                            }
                                                        }
                                                        if (sel.first == "cell") fcCells = fcCells.mapIndexed { i, x -> if (i == sel.second) null else x }
                                                    }
                                                    fcSel = null
                                                }
                                            }
                                        ) {
                                            if (col.isEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color.Black.copy(alpha = 0.2f),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                                    modifier = Modifier.size(colW, colW * 1.48f)
                                                ) {}
                                            }
                                            col.forEach { c -> OriginalPlayingCardView(c, fcSel == ("col" to cIdx), true, cardWidth = colW) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.PYRAMID -> {
                        fun rowStart(r: Int) = r * (r + 1) / 2
                        fun isPyramidExposed(idx: Int): Boolean {
                            var r = 0
                            while (rowStart(r + 1) <= idx) r++
                            if (r == 6) return true
                            val offset = idx - rowStart(r)
                            val leftChild = rowStart(r + 1) + offset
                            val rightChild = leftChild + 1
                            return pyCards.getOrNull(leftChild) == null && pyCards.getOrNull(rightChild) == null
                        }
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val pyW = ((maxWidth - 24.dp) / 7f).coerceIn(34.dp, 50.dp)
                            val rowOverlap = -(pyW * 0.65f)
                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(rowOverlap)) {
                                    for (r in 0..6) {
                                        val start = rowStart(r)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            for (c in 0..r) {
                                                val idx = start + c
                                                val card = pyCards.getOrNull(idx)
                                                if (card != null) {
                                                    val exp = isPyramidExposed(idx)
                                                    Box(modifier = Modifier.clickable(enabled = exp) {
                                                        val v = CasinoSolitaireEngine.pyramidValue(card.rank)
                                                        if (v == 13) {
                                                            pyCards = pyCards.mapIndexed { i, x -> if (i == idx) null else x }
                                                            pyFirstSel = null
                                                            if (pyCards.all { it == null }) finishMatch(true, "Cleared the entire Pyramid!")
                                                        } else {
                                                            val prev = pyFirstSel
                                                            if (prev == null) pyFirstSel = idx
                                                            else if (prev == idx) pyFirstSel = null
                                                            else {
                                                                val prevCard = if (prev == -1) pyWaste.lastOrNull() else pyCards.getOrNull(prev)
                                                                if (prevCard != null && CasinoSolitaireEngine.pyramidValue(prevCard.rank) + v == 13) {
                                                                    pyCards = pyCards.mapIndexed { i, x -> if (i == idx || i == prev) null else x }
                                                                    if (prev == -1) pyWaste = pyWaste.dropLast(1)
                                                                    pyFirstSel = null
                                                                    if (pyCards.all { it == null }) finishMatch(true, "Cleared the entire Pyramid!")
                                                                } else pyFirstSel = idx
                                                            }
                                                        }
                                                    }) {
                                                        OriginalPlayingCardView(card, exp && (pyFirstSel == idx), true, cardWidth = pyW)
                                                    }
                                                } else {
                                                    Spacer(Modifier.size(pyW, pyW * 1.48f))
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = {
                                        if (pyStock.isNotEmpty()) { pyWaste = pyWaste + pyStock.first(); pyStock = pyStock.drop(1) }
                                        else if (pyWaste.isNotEmpty()) { pyStock = pyWaste; pyWaste = emptyList() }
                                        pyFirstSel = null
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                        Text("Stock (${pyStock.size})", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    val wTop = pyWaste.lastOrNull()
                                    if (wTop != null) {
                                        Box(modifier = Modifier.clickable {
                                            val v = CasinoSolitaireEngine.pyramidValue(wTop.rank)
                                            if (v == 13) { pyWaste = pyWaste.dropLast(1); pyFirstSel = null }
                                            else {
                                                val prev = pyFirstSel
                                                if (prev == null) pyFirstSel = -1
                                                else if (prev >= 0) {
                                                    val pc = pyCards.getOrNull(prev)
                                                    if (pc != null && CasinoSolitaireEngine.pyramidValue(pc.rank) + v == 13) {
                                                        pyCards = pyCards.mapIndexed { i, x -> if (i == prev) null else x }
                                                        pyWaste = pyWaste.dropLast(1)
                                                        pyFirstSel = null
                                                        if (pyCards.all { it == null }) finishMatch(true, "Cleared the Pyramid!")
                                                    } else pyFirstSel = -1
                                                } else pyFirstSel = null
                                            }
                                        }) { OriginalPlayingCardView(wTop, pyFirstSel == -1, true, cardWidth = pyW) }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.TRIPEAKS, GameMode.GOLF -> {
                        val isTri = gameMode == GameMode.TRIPEAKS
                        val cols = if (isTri) 6 else 7
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val tpW = ((maxWidth - 24.dp) / cols).coerceIn(38.dp, 54.dp)
                            val colOverlap = -(tpW * 0.88f)
                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Chain: $chainScore · Tap ±1 matching Waste card", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (c in 0 until cols) {
                                        val colIndices = (c until tpBoard.size step cols).toList()
                                        val activeIdx = colIndices.lastOrNull { tpBoard[it] != null }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(colOverlap)) {
                                            colIndices.forEach { idx ->
                                                val card = tpBoard[idx]
                                                if (card != null) {
                                                    val isBottom = idx == activeIdx
                                                    val canPlay = isBottom && tpTopWaste != null && CasinoSolitaireEngine.isPlusMinusWrap(card.rank, tpTopWaste!!.rank)
                                                    Box(modifier = Modifier.clickable(enabled = canPlay) {
                                                        tpTopWaste = card
                                                        tpBoard = tpBoard.mapIndexed { i, x -> if (i == idx) null else x }
                                                        chainScore += 10
                                                        if (tpBoard.all { it == null }) finishMatch(true, "Cleared ${gameMode.title}! Score: $chainScore")
                                                    }) {
                                                        OriginalPlayingCardView(card, canPlay, true, cardWidth = tpW)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(enabled = tpStock.isNotEmpty(), onClick = {
                                        tpTopWaste = tpStock.first(); tpStock = tpStock.drop(1)
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                        Text("Draw Stock (${tpStock.size})", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    tpTopWaste?.let { OriginalPlayingCardView(it, false, true, cardWidth = tpW) }
                                }
                            }
                        }
                    }

                    GameMode.MEMORY -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val memW = ((maxWidth - 28.dp) / 5f).coerceIn(40.dp, 58.dp)
                            Column(
                                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Pairs Found: ${memMatched.size / 2} / 10 · Moves: $memMoves", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                for (r in 0 until 4) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (c in 0 until 5) {
                                            val idx = r * 5 + c
                                            val revealed = idx in memMatched || idx in memFlipped
                                            Box(modifier = Modifier.clickable(enabled = !revealed && memFlipped.size < 2) {
                                                val next = memFlipped + idx
                                                memFlipped = next
                                                if (next.size == 2) memMoves += 1
                                            }) {
                                                if (revealed) OriginalPlayingCardView(memDeck[idx], idx in memMatched, true, cardWidth = memW)
                                                else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = memW)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {}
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
                showdownHands = summaryShowdown,
                communityCards = summaryBoard,
                onPlayAgain = { dealEpoch += 1 },
                onLobby = onExitLobby
            )
        }
}
