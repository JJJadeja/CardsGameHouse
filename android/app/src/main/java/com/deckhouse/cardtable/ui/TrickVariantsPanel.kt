package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
    val rivalAvatars = remember(playerAvatar) {
        CharacterAvatar.entries.filter { it != playerAvatar } + playerAvatar
    }

    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    var kachufulRound by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var roundSeed by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound) { mutableIntStateOf(0) }
    var rulesOpen by remember { mutableStateOf(false) }
    var heldRule by remember { mutableStateOf<String?>(null) }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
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
    var hiddenTrumpRevealed by remember(gameMode, dealEpoch) { mutableStateOf(gameMode != GameMode.TWENTY_EIGHT) }
    var bids by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        val initBid = when (gameMode) {
            GameMode.KACHUFUL -> 1
            GameMode.CALL_BREAK -> 3
            GameMode.SPADES -> 4
            GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT -> 17
            GameMode.FIFTY_SIX -> 30
            else -> 0
        }
        mutableStateOf(List(effectivePlayers) { i -> if (i == 0) initBid else initBid.coerceAtLeast(1) })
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
    var currentTrick by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf<List<TrickPlay>>(emptyList())
    }
    var activeSeat by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableIntStateOf(0)
    }
    var trickHoldWinSeat by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf<Int?>(null)
    }
    var hazariSwapFirst by remember(gameMode, dealEpoch) { mutableStateOf<Int?>(null) }
    var hazariResults by remember(gameMode, dealEpoch) { mutableStateOf<List<String>>(emptyList()) }

    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(playerAvatar.idleLine) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch, kachufulRound, roundSeed) {
        mutableStateOf(
            when (gameMode) {
                GameMode.HEARTS -> "Avoid Hearts (1 pt) & ♠Q (13 pts)! Your lead."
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
        rivalAvatars.getOrElse(seat - 1) { CharacterAvatar.FELIX }.displayName.substringBefore(" ")
    }

    // Main trick play & resolution loop
    LaunchedEffect(activeSeat, currentTrick.size, phase, summaryInfo, dealEpoch, kachufulRound, roundSeed) {
        if (phase != "play" || summaryInfo != null) return@LaunchedEffect

        if (currentTrick.size >= effectivePlayers) {
            val effectiveTrump = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) null else trumpSuit
            val winSeat = TrickVariantsEngine.winningSeat(currentTrick, gameMode, effectiveTrump)
            trickHoldWinSeat = winSeat
            banner = "${seatLabelFor(winSeat)} takes the trick!"
            delay(1300)
            trickHoldWinSeat = null

            val nextTricks = tricksWon.mapIndexed { i, t -> if (i == winSeat) t + 1 else t }
            tricksWon = nextTricks

            val trickPts = when (gameMode) {
                GameMode.HEARTS -> currentTrick.sumOf { p ->
                    (if (p.card.suit == Suit.HEARTS) 1 else 0) +
                        (if (p.card.suit == Suit.SPADES && p.card.rank == Rank.QUEEN) 13 else 0)
                }
                GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX ->
                    currentTrick.sumOf { TrickVariantsEngine.twentyNinePoints(it.card) } +
                        if (hands.all { it.isEmpty() }) 1 else 0
                else -> 0
            }
            val nextPts = cardPoints.mapIndexed { i, p -> if (i == winSeat) p + trickPts else p }
            cardPoints = nextPts
            currentTrick = emptyList()

            val courtPieceDone = gameMode == GameMode.COURT_PIECE &&
                ((0 until effectivePlayers step 2).sumOf { nextTricks[it] } >= 7 ||
                    (1 until effectivePlayers step 2).sumOf { nextTricks[it] } >= 7)

            if (hands.all { it.isEmpty() } || courtPieceDone) {
                when (gameMode) {
                    GameMode.KACHUFUL -> {
                        val roundAdded = nextTricks.mapIndexed { idx, wonCount ->
                            if (wonCount == bids[idx]) 10 + bids[idx] else 0
                        }
                        val nextCum = cumulativeScores.mapIndexed { idx, old -> old + roundAdded[idx] }
                        cumulativeScores = nextCum
                        if (kachufulRound < kachufulRounds.lastIndex) {
                            kachufulRound += 1
                            roundSeed += 1
                            banner = "Round scored (+${roundAdded[0]} pts)! Next round (${kachufulRounds[kachufulRound]} cards)..."
                        } else {
                            val top = nextCum.maxOrNull() ?: 0
                            val won = nextCum[0] == top
                            summaryInfo = won to "Kachuful 5-Round Total: ${nextCum[0]} pts (Best $top)"
                            onMatchFinished(won)
                        }
                    }
                    GameMode.HEARTS -> {
                        val moonShooter = nextPts.indexOfFirst { it == 26 }
                        val adjusted = if (moonShooter >= 0) {
                            nextPts.mapIndexed { i, _ -> if (i == moonShooter) 0 else 26 }
                        } else nextPts
                        val minP = adjusted.minOrNull() ?: 0
                        val won = adjusted[0] == minP
                        summaryInfo = won to "Hearts Penalty: You ${adjusted[0]} pts (Table best $minP)"
                        onMatchFinished(won)
                    }
                    GameMode.SPADES, GameMode.COURT_PIECE, GameMode.EUCHRE -> {
                        val yourTeam = (0 until effectivePlayers step 2).sumOf { nextTricks[it] }
                        val oppTeam = (1 until effectivePlayers step 2).sumOf { nextTricks[it] }
                        val won = when (gameMode) {
                            GameMode.SPADES -> yourTeam >= bids[0] && yourTeam >= oppTeam
                            GameMode.EUCHRE -> yourTeam >= 3
                            else -> yourTeam >= 7 || yourTeam > oppTeam
                        }
                        summaryInfo = won to "Team Tricks: $yourTeam vs Rivals $oppTeam"
                        onMatchFinished(won)
                    }
                    GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> {
                        val yourPts = (0 until effectivePlayers step 2).sumOf { nextPts[it] }
                        val oppPts = (1 until effectivePlayers step 2).sumOf { nextPts[it] }
                        val won = yourPts >= bids[0]
                        summaryInfo = won to "Team Card Points: $yourPts vs Bid ${bids[0]} (Rivals $oppPts)"
                        onMatchFinished(won)
                    }
                    GameMode.TEEN_DO_PAANCH -> {
                        val surplus = nextTricks[0] - 5
                        val won = surplus >= (nextTricks[1] - 3) && surplus >= (nextTricks[2] - 2)
                        summaryInfo = won to "3-2-5 Tricks: You ${nextTricks[0]}/5 · Seats ${nextTricks[1]}/3 & ${nextTricks[2]}/2"
                        onMatchFinished(won)
                    }
                    GameMode.SAAT_AATH -> {
                        val won = nextTricks[0] >= 8
                        summaryInfo = won to "Saat-Aath: You won ${nextTricks[0]}/15 tricks (Target 8)"
                        onMatchFinished(won)
                    }
                    else -> {
                        val won = nextTricks[0] >= bids[0] && nextTricks[0] == (nextTricks.maxOrNull() ?: 0)
                        summaryInfo = won to "You won ${nextTricks[0]} tricks (Bid ${bids[0]})"
                        onMatchFinished(won)
                    }
                }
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
                val effTrump = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) null else trumpSuit
                val chosen = TrickVariantsEngine.chooseBotCard(botHand, currentTrick, gameMode, effTrump, difficulty)
                val lead = currentTrick.firstOrNull()?.let { TrickVariantsEngine.effectiveSuit(it.card, gameMode, effTrump) }
                if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed && lead != null && botHand.none { it.suit == lead }) {
                    hiddenTrumpRevealed = true
                    banner = "${seatLabelFor(activeSeat)} cut — Hidden Trump ${trumpSuit?.symbol} revealed!"
                } else {
                    banner = "${seatLabelFor(activeSeat)} played ${chosen.rank.label}${chosen.suit.symbol}"
                }
                hands = hands.mapIndexed { i, h -> if (i == activeSeat) h - chosen else h }
                currentTrick = currentTrick + TrickPlay(activeSeat, chosen)
                activeSeat = (activeSeat + 1) % effectivePlayers
            }
        }
    }

    val playerHand = hands.firstOrNull().orEmpty()
    val handKeys = remember(playerHand) { stableCardKeys(playerHand) }
    val effTrump = if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed) null else trumpSuit
    val leadSuit = currentTrick.firstOrNull()?.let { TrickVariantsEngine.effectiveSuit(it.card, gameMode, effTrump) }
    val legalList = if (phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && currentTrick.size < effectivePlayers) {
        TrickVariantsEngine.legalCards(playerHand, leadSuit, gameMode, effTrump)
    } else emptyList()

    BackHandler(enabled = rulesOpen || heldRule != null || summaryInfo != null) {
        when {
            rulesOpen -> rulesOpen = false
            heldRule != null -> heldRule = null
            summaryInfo != null -> onExitLobby()
        }
    }

    ClubhouseTableContainer(
        feltTheme = saveState.feltTheme,
        isLandscape = isLandscape
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                    Text(
                        "${gameMode.title} · $trumpLabel",
                        color = DeckColors.GoldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(banner, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState())
                ) {
                    if (gameMode.maxPlayers > gameMode.minPlayers) {
                        gameMode.allowedSeatCounts().forEach { s ->
                            val sel = s == effectivePlayers
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (sel) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.35f),
                                modifier = Modifier.clickable { onSelectPlayerCount(s) }
                            ) {
                                Text("${s}P", color = if (sel) DeckColors.InkDark else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                            }
                        }
                    }
                    if (gameMode.isMultiplayer) {
                        Button(onClick = onHostWifi, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) {
                            Text("Host", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onJoinWifi, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) {
                            Text("Join", color = DeckColors.GoldAccent, fontSize = 10.sp)
                        }
                    }
                    OutlinedButton(onClick = { rulesOpen = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("Rules", color = DeckColors.GoldAccent, fontSize = 10.sp)
                    }
                }
                OutlinedButton(
                    onClick = onExitLobby,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("Lobby", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }

            heldRule?.let { note ->
                Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.6f), border = BorderStroke(1.dp, DeckColors.GoldAccent)) {
                    Text(note, color = DeckColors.GoldAccent, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }

            // Perimeter Rivals
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                (1 until effectivePlayers).forEach { s ->
                    val rAvatar = rivalAvatars.getOrElse(s - 1) { CharacterAvatar.FELIX }
                    val rCount = hands.getOrNull(s)?.size ?: 0
                    val rTurn = phase == "play" && activeSeat == s && summaryInfo == null
                    val stat = when (gameMode) {
                        GameMode.HEARTS -> "${cardPoints[s]}pt"
                        GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> "${cardPoints[s]}p"
                        GameMode.KACHUFUL -> "${tricksWon[s]}/${bids[s]}"
                        else -> "${rCount}c · ${tricksWon[s]}w"
                    }
                    RivalSeatPod(
                        avatar = rAvatar,
                        displayName = rAvatar.displayName.substringBefore(" "),
                        statLabel = stat,
                        cardCount = rCount,
                        mood = if (rTurn) ToonMood.THINK else ToonMood.IDLE,
                        isTurn = rTurn,
                        speech = null,
                        avatarSize = if (isLandscape) 42.dp else 50.dp,
                        compactHorizontal = true
                    )
                }
            }

            // Center Area
            Box(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                when (phase) {
                    "setup" -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 5.dp else 8.dp),
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        if (gameMode == GameMode.KACHUFUL) {
                            Text(
                                "Round ${kachufulRound + 1}/5 (${kachufulRounds[kachufulRound]} cards) · Total ${cumulativeScores[0]} pts · Trump ${trumpSuit?.symbol ?: "NT"}",
                                color = DeckColors.GoldAccent,
                                fontSize = if (isLandscape) 10.5.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                                        modifier = Modifier.clickable { trumpSuit = s }
                                    ) {
                                        Text(
                                            "${s.symbol} ${s.label}",
                                            color = if (sel) DeckColors.InkDark else Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = if (isLandscape) 4.dp else 5.dp)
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
                                            }
                                        ) {
                                            Text("$b", color = if (sel) DeckColors.InkDark else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        phase = "play"
                                        activeSeat = 0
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
                                            }
                                        ) {
                                            Text("$b", color = if (sel) DeckColors.InkDark else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    phase = "play"
                                    activeSeat = 0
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                banner = "Auto-arranged strongest 3+3+3+4 groups!"
                            }) { Text("Auto-Arrange Best", color = DeckColors.GoldAccent, fontSize = 11.sp) }
                            Button(
                                onClick = {
                                    val botArranged = hands.map { TrickVariantsEngine.autoArrangeHazari(it) }
                                    hands = botArranged
                                    val sliceRanges = listOf(0 until 3, 3 until 6, 6 until 9, 9 until 13)
                                    val seatTotals = MutableList(effectivePlayers) { 0 }
                                    val logLines = mutableListOf<String>()
                                    sliceRanges.forEachIndexed { gi, range ->
                                        val evals = botArranged.map { h -> TrickVariantsEngine.evaluateHazariSubHand(h.slice(range)) }
                                        val winner = evals.indices.maxByOrNull { evals[it].tieScore } ?: 0
                                        val groupPts = evals.sumOf { it.cardPoints }
                                        seatTotals[winner] += groupPts
                                        logLines.add("G${gi + 1}: ${seatLabelFor(winner)} won +$groupPts pts (${evals[winner].label})")
                                    }
                                    hazariResults = logLines
                                    val topPts = seatTotals.maxOrNull() ?: 0
                                    val won = seatTotals[0] == topPts
                                    phase = "hazari_done"
                                    summaryInfo = won to "You scored ${seatTotals[0]} pts (Table high $topPts)\n${logLines.joinToString(" · ")}"
                                    onMatchFinished(won)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                            ) { Text("Compare Showdown", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        }
                    }

                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (gameMode == GameMode.TWENTY_EIGHT && !hiddenTrumpRevealed && activeSeat == 0 && leadSuit != null && playerHand.none { it.suit == leadSuit }) {
                            Button(
                                onClick = {
                                    hiddenTrumpRevealed = true
                                    banner = "Hidden Trump Revealed: ${trumpSuit?.symbol}!"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Reveal Hidden Trump", color = DeckColors.InkDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        val latest = currentTrick.lastOrNull()
                        if (trickHoldWinSeat != null) {
                            Text("Trick Winner · ${seatLabelFor(trickHoldWinSeat!!)}", color = DeckColors.GoldAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        } else if (latest != null) {
                            Text("Latest · ${seatLabelFor(latest.seatIndex)} played ${latest.card.rank.label}${latest.card.suit.symbol}", color = Color.White.copy(alpha = 0.88f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            currentTrick.forEachIndexed { idx, p ->
                                val (dx, dy) = directionalEntryOffset(p.seatIndex, effectivePlayers)
                                val isWin = trickHoldWinSeat == p.seatIndex
                                val isLast = idx == currentTrick.lastIndex
                                SmoothTrickCard(
                                    card = p.card,
                                    isCompactTrick = true,
                                    seatLabel = if (isWin) "${seatLabelFor(p.seatIndex)} · Wins" else if (isLast) "${seatLabelFor(p.seatIndex)} · Latest" else seatLabelFor(p.seatIndex),
                                    entryOffsetX = dx,
                                    entryOffsetY = dy,
                                    isLatest = isLast || isWin
                                )
                            }
                            if (currentTrick.isEmpty()) {
                                Text(
                                    if (activeSeat == 0) "Your lead · Tap any card below" else "Waiting for ${seatLabelFor(activeSeat)}...",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Player Seat + Hand Fan
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerTableSeat(
                    avatar = playerAvatar,
                    playerName = saveState.playerName,
                    mood = playerMood,
                    isTurn = activeSeat == 0 && summaryInfo == null,
                    speech = playerSpeech,
                    avatarSize = if (isLandscape) 50.dp else 56.dp,
                    modifier = Modifier.widthIn(min = 86.dp, max = 114.dp)
                )

                val visibleHand = if (phase == "setup" && gameMode in setOf(GameMode.TEEN_DO_PAANCH, GameMode.COURT_PIECE, GameMode.SAAT_AATH)) {
                    playerHand.take(5)
                } else playerHand

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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

                    LazyRow(horizontalArrangement = Arrangement.spacedBy((-12).dp), modifier = Modifier.fillMaxWidth()) {
                        itemsIndexed(visibleHand, key = { idx, _ -> handKeys.getOrElse(idx) { idx.toString() } }) { idx, card ->
                            val isHazariSel = gameMode == GameMode.HAZARI && hazariSwapFirst == idx
                            val isLegal = (phase == "hazari_arrange") || (card in legalList)
                            val groupDividerPad = if (gameMode == GameMode.HAZARI && idx in listOf(3, 6, 9)) 16.dp else 0.dp
                            Box(
                                modifier = Modifier
                                    .padding(start = groupDividerPad)
                                    .graphicsLayer { translationY = if (isHazariSel) -14f else 0f }
                                    .clickable {
                                        if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (phase == "hazari_arrange") {
                                            val prev = hazariSwapFirst
                                            if (prev == null) hazariSwapFirst = idx
                                            else if (prev == idx) hazariSwapFirst = null
                                            else {
                                                val swapped = playerHand.toMutableList()
                                                val tmp = swapped[prev]; swapped[prev] = swapped[idx]; swapped[idx] = tmp
                                                hands = hands.mapIndexed { i, h -> if (i == 0) swapped else h }
                                                hazariSwapFirst = null
                                            }
                                        } else if (phase == "play" && activeSeat == 0 && trickHoldWinSeat == null && currentTrick.size < effectivePlayers) {
                                            if (card in legalList) {
                                                hands = hands.mapIndexed { i, h -> if (i == 0) h.filterIndexed { ci, _ -> ci != idx } else h }
                                                currentTrick = currentTrick + TrickPlay(0, card)
                                                banner = "You played ${card.rank.label}${card.suit.symbol}"
                                                playerMood = ToonMood.THINK
                                                playerSpeech = "Played ${card.rank.label}${card.suit.symbol}"
                                                activeSeat = 1 % effectivePlayers
                                            } else {
                                                heldRule = "Must follow ${leadSuit?.symbol ?: "led suit"}!"
                                            }
                                        }
                                    }
                            ) {
                                OriginalPlayingCardView(card = card, isPlayable = isLegal || isHazariSel, cardWidth = if (isLandscape) 48.dp else 60.dp)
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
                title = { Text("${gameMode.title} · Rules") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(guide.origin, color = DeckColors.EmeraldHighlight, fontSize = 11.sp)
                        Text(guide.goal, fontSize = 12.sp)
                        Text("Deck & Scoring: ${guide.deckAndScoring}", fontSize = 11.sp)
                        guide.rules.forEachIndexed { idx, r -> Text("${idx + 1}. $r", fontSize = 11.sp) }
                    }
                },
                confirmButton = { Button(onClick = { rulesOpen = false }) { Text("Close") } }
            )
        }

        summaryInfo?.let { (won, detail) ->
            AlertDialog(
                onDismissRequest = onExitLobby,
                title = { Text(if (won) "${gameMode.title} Victory!" else "${gameMode.title} Complete") },
                text = { Text(detail) },
                confirmButton = { Button(onClick = { dealEpoch += 1 }) { Text("Play Again") } },
                dismissButton = { TextButton(onClick = onExitLobby) { Text("Lobby") } }
            )
        }
    }
}
