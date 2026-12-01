package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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

    var hands by remember(gameMode, effectivePlayers, dealEpoch) {
        val deck = DeckFactory.deckForMode(gameMode, effectivePlayers)
        mutableStateOf(
            List(effectivePlayers) { seat ->
                deck.subList(seat * cardsPerPlayer, (seat + 1) * cardsPerPlayer)
            }
        )
    }
    var currentTrick by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<TrickPlay>>(emptyList()) }
    var tricksWon by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf(List(effectivePlayers) { 0 }) }
    var playedIds by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Set<String>>(emptySet()) }
    var activeSeat by remember(gameMode, effectivePlayers, dealEpoch) { mutableIntStateOf(0) }
    var chokdiTrump by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Suit?>(null) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch) {
        val modeNote = if (gameMode == GameMode.CHOKDI || gameMode == GameMode.MINDI) {
            if (chokdiHideMode) "Hide Mode · 2nd identical card big" else "Cut Mode · First void sets Hukam"
        } else {
            gameMode.orientationTag(requestedPlayers)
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

    LaunchedEffect(activeSeat, currentTrick.size, matchComplete, effectivePlayers, dealEpoch, waitingHidePick) {
        if (matchComplete != null || waitingHidePick) return@LaunchedEffect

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
    val legalIds = remember(playerHand, leadSuit) {
        botEngine.legalTrickCards(playerHand, leadSuit).map { it.id }.toSet()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(DeckColors.WoodHighlight, DeckColors.WoodMahogany, DeckColors.WoodDeep)
                )
            )
            .padding(if (isLandscape) 12.dp else 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .border(1.5.dp, DeckColors.GoldAccent.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(DeckColors.FeltGlowCenter, Color(saveState.feltTheme.hex), DeckColors.DeepBg)
                    )
                )
                .padding(if (isLandscape) 14.dp else 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Table HUD + Seat Switcher & Orientation Lock Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${gameMode.title} · ${if (landscapeOnly) "Landscape Locked (${effectivePlayers}P)" else "Portrait (${if (effectivePlayers == 1) "Solo" else "2P"})"}",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            banner,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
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

                // Top Rim Rival Placing (1 top-center in 2P Portrait, 2-5 Horseshoe rim in Landscape 3-6+P)
                if (rivalSeatNames.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = if (rivalSeatNames.size == 1) Arrangement.Center else Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rivalSeatNames.forEachIndexed { idx, seatLabel ->
                            val seatIndex = idx + 1
                            val rivalAvatar = rivalAvatars.getOrElse(idx) { CharacterAvatar.FELIX }
                            val isSeatTurn = activeSeat == seatIndex && matchComplete == null
                            val resolvedRivalMood = rivalMoodOverrides[seatIndex]
                                ?: if (isSeatTurn) ToonMood.THINK else ToonMood.IDLE
                            val cardCount = hands.getOrNull(seatIndex)?.size ?: 0
                            val showSpeech = rivalSpeech != null && activeRivalSeat == seatIndex
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                AnimatedVisibility(visible = showSpeech) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White,
                                        shadowElevation = 4.dp
                                    ) {
                                        Text(
                                            rivalSpeech.orEmpty(),
                                            color = DeckColors.InkDark,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                ToonCharacterHead(
                                    avatar = rivalAvatar,
                                    mood = resolvedRivalMood,
                                    isTurn = isSeatTurn,
                                    accentColor = if (isSeatTurn) DeckColors.GoldAccent else Color(rivalAvatar.accentHex),
                                    size = if (effectivePlayers >= 5) 36.dp else 44.dp
                                )
                                Text(
                                    "${rivalAvatar.displayName} · ${cardCount}c",
                                    color = if (isSeatTurn) DeckColors.GoldAccent else Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                heldCardRule?.let { hint ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.Black.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Text(hint, color = DeckColors.GoldAccent, fontSize = 11.sp, modifier = Modifier.padding(8.dp))
                    }
                }

                // Center Trick Area (kept completely clear for card readability)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (waitingHidePick) {
                        val first5 = playerHand.take(5)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                color = Color.White.copy(alpha = 0.7f),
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                            "or discard another color to keep hidden",
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 10.sp
                                        )
                                    }
                                } else {
                                    Text(
                                        "Seat $hideRevealOwnerSeat (First Void) holds reveal permission — discard any suit.",
                                        color = DeckColors.GoldAccent,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (isHideCutMode && chokdiHideMode && hiddenCardSetup != null) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        FaceDownCardView(isSmall = true)
                                        Text("Hidden", color = DeckColors.GoldAccent, fontSize = 9.sp)
                                    }
                                }
                                currentTrick.forEach { play ->
                                    OriginalPlayingCardView(card = play.card, isPlayable = true)
                                }
                            }
                        }
                    }
                }

                // Bottom Region: Frameless Bottom-Left Player Toon Corner Dock + Player Hand Fan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Bottom-Left Player Character Dock (100% Auto Game Reactions — Zero Emote Taps)
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.width(if (isLandscape) 132.dp else 106.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f))
                        ) {
                            Text(
                                playerSpeech,
                                color = Color.White,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ToonCharacterHead(
                                avatar = playerAvatar,
                                mood = playerMood,
                                isTurn = activeSeat == 0 && matchComplete == null,
                                accentColor = Color(playerAvatar.accentHex),
                                size = if (isLandscape) 48.dp else 42.dp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    playerAvatar.displayName,
                                    color = DeckColors.GoldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${playerMood.label} · Auto",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }

                    // Player Hand Fan with Touch, Slide-Up, and Touch-and-Hold
                    if (waitingHidePick) {
                        Box(
                            modifier = Modifier.weight(1f),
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
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            itemsIndexed(playerHand, key = { idx, c -> "${c.id}-$idx" }) { idx, card ->
                                val canPlay = activeSeat == 0 && currentTrick.size < effectivePlayers && card.id in legalIds
                                val playAction = {
                                    if (canPlay) {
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
                                    card = card,
                                    isPlayable = canPlay,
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
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 0 -> "Baavanyu! ($cardsPerPlayer–0 Sweep)"
                    gameMode == GameMode.CHOKDI && chokdiBaavanyuBy == 1 -> "Rival Baavanyu!"
                    gameMode == GameMode.CHOKDI && chokdiSatyuBy == 0 -> "Satyu Victory! (7–0)"
                    gameMode == GameMode.CHOKDI && chokdiSatyuBy == 1 -> "Rival Satyu (0–7)"
                    won -> "Match Victory"
                    else -> "Match Complete"
                }
                val dialogBody = if (gameMode == GameMode.CHOKDI) {
                    "Team tricks: $yourTeamTotal · Rivals: $oppTeamTotal / $cardsPerPlayer"
                } else {
                    "Tricks won by you: ${tricksWon.firstOrNull() ?: 0} / $cardsPerPlayer"
                }
                AlertDialog(
                    onDismissRequest = onExitLobby,
                    title = { Text(dialogTitle) },
                    text = { Text(dialogBody) },
                    confirmButton = {
                        Button(onClick = onExitLobby) { Text("Back to Lobby") }
                    }
                )
            }
        }
    }
}

@Composable
private fun ToonCharacterHead(
    avatar: CharacterAvatar,
    mood: ToonMood,
    isTurn: Boolean,
    accentColor: Color,
    size: Dp
) {
    val scale by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.HAPPY -> 1.12f
            ToonMood.SHOCK -> 1.08f
            ToonMood.THINK -> 0.97f
            ToonMood.IDLE -> 1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "toon_scale"
    )
    val tilt by animateFloatAsState(
        targetValue = when (mood) {
            ToonMood.THINK -> -7f
            ToonMood.HAPPY -> 5f
            ToonMood.SHOCK -> -4f
            ToonMood.IDLE -> 0f
        },
        animationSpec = tween(220),
        label = "toon_tilt"
    )
    val glowColor by animateColorAsState(
        targetValue = when {
            mood == ToonMood.SHOCK -> Color(0xFFFB7185)
            mood == ToonMood.HAPPY -> DeckColors.GoldAccent
            isTurn -> DeckColors.GoldAccent
            else -> accentColor.copy(alpha = 0.55f)
        },
        animationSpec = tween(250),
        label = "toon_glow"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = tilt
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            if (isTurn || mood != ToonMood.IDLE) {
                drawCircle(
                    color = glowColor.copy(alpha = 0.28f),
                    radius = w * 0.48f,
                    center = Offset(w * 0.5f, h * 0.52f)
                )
            }

            val eyeY = h * 0.52f
            val leftEyeX = w * 0.37f
            val rightEyeX = w * 0.63f

            when (avatar) {
                CharacterAvatar.BYTE -> {
                    // Robot antenna + metallic head + digital LED visor
                    drawLine(
                        color = DeckColors.GoldAccent,
                        start = Offset(w * 0.5f, h * 0.08f),
                        end = Offset(w * 0.5f, h * 0.22f),
                        strokeWidth = 3.5f
                    )
                    drawCircle(color = glowColor, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.08f))
                    drawRoundRect(
                        color = Color(0xFF475569),
                        topLeft = Offset(w * 0.16f, h * 0.20f),
                        size = Size(w * 0.68f, h * 0.66f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.18f)
                    )
                    drawRoundRect(
                        color = Color(0xFF09111E),
                        topLeft = Offset(w * 0.23f, h * 0.32f),
                        size = Size(w * 0.54f, h * 0.36f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.10f)
                    )
                    val ledColor = when (mood) {
                        ToonMood.SHOCK -> Color(0xFFFB7185)
                        ToonMood.HAPPY -> Color(0xFFFDE047)
                        ToonMood.THINK -> Color(0xFFA7F3D0)
                        ToonMood.IDLE -> Color(0xFF38BDF8)
                    }
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(ledColor, 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.06f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                            drawArc(ledColor, 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.06f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawLine(ledColor, Offset(leftEyeX, h * 0.40f), Offset(leftEyeX, h * 0.53f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                            drawLine(ledColor, Offset(rightEyeX, h * 0.40f), Offset(rightEyeX, h * 0.53f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                        }
                        ToonMood.THINK -> {
                            drawCircle(ledColor, radius = w * 0.04f, center = Offset(w * 0.35f, h * 0.49f))
                            drawCircle(ledColor, radius = w * 0.04f, center = Offset(w * 0.50f, h * 0.49f))
                            drawCircle(ledColor, radius = w * 0.04f, center = Offset(w * 0.65f, h * 0.49f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(ledColor, radius = w * 0.06f, center = Offset(leftEyeX, h * 0.49f))
                            drawCircle(ledColor, radius = w * 0.06f, center = Offset(rightEyeX, h * 0.49f))
                        }
                    }
                }

                CharacterAvatar.FELIX -> {
                    // Cat ears + round slate head + white muzzle
                    val leftEar = Path().apply {
                        moveTo(w * 0.22f, h * 0.40f)
                        lineTo(w * 0.20f, h * 0.12f)
                        lineTo(w * 0.42f, h * 0.28f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(w * 0.78f, h * 0.40f)
                        lineTo(w * 0.80f, h * 0.12f)
                        lineTo(w * 0.58f, h * 0.28f)
                        close()
                    }
                    drawPath(leftEar, Color(0xFF273244))
                    drawPath(rightEar, Color(0xFF273244))
                    drawCircle(Color(0xFF273244), radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.56f))
                    drawOval(Color(0xFFF8FAFC), topLeft = Offset(w * 0.30f, h * 0.55f), size = Size(w * 0.40f, h * 0.26f))
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3.2f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF10B981), 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3.2f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color(0xFFFEF08A), radius = w * 0.085f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFFFEF08A), radius = w * 0.085f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK -> {
                            drawCircle(Color(0xFF10B981), radius = w * 0.065f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF10B981), radius = w * 0.065f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(leftEyeX + 2f, eyeY - 2f))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.03f, center = Offset(rightEyeX + 2f, eyeY - 2f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(Color(0xFF10B981), radius = w * 0.065f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF10B981), radius = w * 0.065f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.032f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.032f, center = Offset(rightEyeX, eyeY))
                        }
                    }
                    // Whiskers
                    drawLine(Color(0xFFCBD5E1), Offset(w * 0.14f, h * 0.62f), Offset(w * 0.30f, h * 0.64f), strokeWidth = 1.8f)
                    drawLine(Color(0xFFCBD5E1), Offset(w * 0.86f, h * 0.62f), Offset(w * 0.70f, h * 0.64f), strokeWidth = 1.8f)
                }

                CharacterAvatar.SQUAWK -> {
                    // Parrot crimson head + dark pirate hat + gold emblem + beak
                    drawCircle(Color(0xFFDC2626), radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.56f))
                    drawArc(Color(0xFF0F172A), 180f, 180f, true, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.42f))
                    drawCircle(Color(0xFFFDE047), radius = w * 0.055f, center = Offset(w * 0.5f, h * 0.27f))
                    drawCircle(Color.White, radius = w * 0.10f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color.White, radius = w * 0.10f, center = Offset(rightEyeX, eyeY))
                    if (mood == ToonMood.HAPPY) {
                        drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(leftEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                        drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(rightEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                    } else {
                        val pr = if (mood == ToonMood.SHOCK) w * 0.025f else w * 0.045f
                        drawCircle(Color(0xFF0F172A), radius = pr, center = Offset(leftEyeX, eyeY))
                        drawCircle(Color(0xFF0F172A), radius = pr, center = Offset(rightEyeX, eyeY))
                    }
                    val beak = Path().apply {
                        moveTo(w * 0.42f, h * 0.62f)
                        lineTo(w * 0.58f, h * 0.62f)
                        lineTo(w * 0.50f, if (mood == ToonMood.SHOCK) h * 0.80f else h * 0.75f)
                        close()
                    }
                    drawPath(beak, Color(0xFFF59E0B))
                }

                CharacterAvatar.HOOT -> {
                    // Owl bronze head + gold spectacles + amber beak
                    drawCircle(Color(0xFF78350F), radius = w * 0.35f, center = Offset(w * 0.5f, h * 0.56f))
                    drawCircle(Color(0xFFFEF3C7), radius = w * 0.12f, center = Offset(leftEyeX, eyeY))
                    drawCircle(Color(0xFFFEF3C7), radius = w * 0.12f, center = Offset(rightEyeX, eyeY))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.12f, center = Offset(leftEyeX, eyeY), style = Stroke(2.5f))
                    drawCircle(DeckColors.GoldAccent, radius = w * 0.12f, center = Offset(rightEyeX, eyeY), style = Stroke(2.5f))
                    drawLine(DeckColors.GoldAccent, Offset(w * 0.49f, eyeY), Offset(w * 0.51f, eyeY), strokeWidth = 2.5f)
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(leftEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(rightEyeX - w * 0.05f, eyeY - h * 0.03f), Size(w * 0.10f, h * 0.07f), style = Stroke(2.8f))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.025f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.025f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.045f, center = Offset(leftEyeX + 2f, eyeY - 2f))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.045f, center = Offset(rightEyeX + 2f, eyeY - 2f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.048f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.048f, center = Offset(rightEyeX, eyeY))
                        }
                    }
                    val beak = Path().apply {
                        moveTo(w * 0.44f, h * 0.64f)
                        lineTo(w * 0.56f, h * 0.64f)
                        lineTo(w * 0.50f, h * 0.74f)
                        close()
                    }
                    drawPath(beak, Color(0xFFF59E0B))
                }

                CharacterAvatar.CARD_KID -> {
                    // Card Kid portrait with hair cap & 4 expressions
                    drawCircle(Color(0xFFF5D0A9), radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.54f))
                    drawArc(Color(0xFF1E293B), 195f, 150f, true, Offset(w * 0.14f, h * 0.14f), Size(w * 0.72f, h * 0.52f))
                    when (mood) {
                        ToonMood.HAPPY -> {
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(leftEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                            drawArc(Color(0xFF0F172A), 180f, 180f, false, Offset(rightEyeX - w * 0.06f, eyeY - h * 0.03f), Size(w * 0.12f, h * 0.08f), style = Stroke(3f, cap = StrokeCap.Round))
                        }
                        ToonMood.SHOCK -> {
                            drawCircle(Color.White, radius = w * 0.085f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color.White, radius = w * 0.085f, center = Offset(rightEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.04f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.04f, center = Offset(rightEyeX, eyeY))
                        }
                        ToonMood.THINK -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.045f, center = Offset(leftEyeX + 1.5f, eyeY - 2f))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.045f, center = Offset(rightEyeX + 1.5f, eyeY - 2f))
                        }
                        ToonMood.IDLE -> {
                            drawCircle(Color(0xFF0F172A), radius = w * 0.045f, center = Offset(leftEyeX, eyeY))
                            drawCircle(Color(0xFF0F172A), radius = w * 0.045f, center = Offset(rightEyeX, eyeY))
                        }
                    }
                    when (mood) {
                        ToonMood.HAPPY -> drawArc(Color(0xFF7F1D1D), 0f, 180f, true, Offset(w * 0.39f, h * 0.62f), Size(w * 0.22f, h * 0.14f))
                        ToonMood.SHOCK -> drawCircle(Color(0xFF7F1D1D), radius = w * 0.065f, center = Offset(w * 0.5f, h * 0.70f))
                        ToonMood.THINK -> {
                            val path = Path().apply {
                                moveTo(w * 0.42f, h * 0.69f)
                                lineTo(w * 0.58f, h * 0.66f)
                            }
                            drawPath(path, color = Color(0xFF0F172A), style = Stroke(3f, cap = StrokeCap.Round))
                        }
                        ToonMood.IDLE -> drawArc(Color(0xFF0F172A), 15f, 150f, false, Offset(w * 0.41f, h * 0.61f), Size(w * 0.18f, h * 0.10f), style = Stroke(2.8f, cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

@Composable
private fun GesturePlayingCard(
    index: Int,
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
        delay(index * 28L)
        alpha.animateTo(1f, spring(stiffness = Spring.StiffnessMediumLow))
        dealOffsetY.animateTo(
            0f,
            spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
        )
    }

    Box(
        modifier = Modifier
            .graphicsLayer {
                translationY = dealOffsetY.value + dragY + if (isPlayable) -12f else 0f
                this.alpha = alpha.value * if (isPlayable) 1f else 0.55f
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
private fun OriginalPlayingCardView(
    card: PlayingCard,
    isPlayable: Boolean
) {
    val suitColor = if (card.suit.isRed) DeckColors.SuitRed else Color(0xFF0F172A)
    Box(modifier = Modifier.size(width = 74.dp, height = 112.dp)) {
        // 3D cardstock bottom thickness edge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 4.dp)
                .background(DeckColors.CardBevelEdge, RoundedCornerShape(10.dp))
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = DeckColors.IvoryCard,
            border = BorderStroke(if (isPlayable) 1.4.dp else 1.dp, if (isPlayable) DeckColors.GoldAccent else Color(0xFFCBD5E1)),
            shadowElevation = if (isPlayable) 10.dp else 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.65f), Color.Transparent, Color(0xFFD6CBB4).copy(alpha = 0.22f))
                        )
                    )
                    .padding(4.dp)
            ) {
                // Top-left index
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.align(Alignment.TopStart)) {
                    Text(card.rank.label, color = suitColor, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 11.sp)
                    Text(card.suit.symbol, color = suitColor, fontSize = 10.sp, lineHeight = 10.sp)
                }

                // Inner classic gold-accented hairline card frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 13.dp, vertical = 10.dp)
                        .border(0.9.dp, DeckColors.GoldDark.copy(alpha = 0.35f), RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when (card.rank) {
                        Rank.ACE -> Text(card.suit.symbol, color = suitColor, fontSize = 28.sp)
                        Rank.JACK, Rank.QUEEN, Rank.KING -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("♛", color = DeckColors.GoldDark, fontSize = 13.sp)
                            Text("${card.rank.label}${card.suit.symbol}", color = suitColor, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        else -> ComposePipGrid(
                            rank = card.rank,
                            symbol = card.suit.symbol,
                            color = suitColor
                        )
                    }
                }

                // Bottom-right inverted index
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.BottomEnd).rotate(180f)
                ) {
                    Text(card.rank.label, color = suitColor, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 11.sp)
                    Text(card.suit.symbol, color = suitColor, fontSize = 10.sp, lineHeight = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun FaceDownCardView(isSmall: Boolean = false) {
    val w = if (isSmall) 52.dp else 64.dp
    val h = if (isSmall) 76.dp else 94.dp
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0F5132),
        border = BorderStroke(1.4.dp, DeckColors.GoldAccent.copy(alpha = 0.75f)),
        shadowElevation = 6.dp,
        modifier = Modifier.size(width = w, height = h)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp)
                .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "♠",
                color = DeckColors.GoldAccent,
                fontSize = if (isSmall) 14.sp else 18.sp,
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
    color: Color
) {
    val count = suitCountForRank(rank)
    val coords = pipCoordinates(count)

    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(2.dp)) {
        val w = maxWidth
        val h = maxHeight
        coords.forEach { (xf, yf, inverted) ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = (w * xf) - 6.dp, y = (h * yf) - 6.dp)
                    .size(12.dp)
            ) {
                Text(
                    text = symbol,
                    color = color,
                    fontSize = if (count <= 5) 10.sp else 8.5.sp,
                    lineHeight = 10.sp,
                    modifier = if (inverted) Modifier.rotate(180f) else Modifier
                )
            }
        }
    }
}
