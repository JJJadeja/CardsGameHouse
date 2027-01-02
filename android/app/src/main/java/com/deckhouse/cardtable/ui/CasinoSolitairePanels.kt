package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.deckhouse.cardtable.data.CardSoundEngine
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.data.SavedFcStep
import com.deckhouse.cardtable.data.SavedKlStep
import com.deckhouse.cardtable.data.SavedSoloGame
import com.deckhouse.cardtable.data.SavedSpStep
import com.deckhouse.cardtable.data.SoloGameResumeStore
import com.deckhouse.cardtable.engine.*
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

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

private const val MAX_SOL_UNDO_STEPS = 60

private data class KlSnapshot(
    val cols: List<List<KlondikeItem>>,
    val stock: List<PlayingCard>,
    val waste: List<PlayingCard>,
    val foundations: List<List<PlayingCard>>
)

private data class SpSnapshot(
    val cols: List<List<KlondikeItem>>,
    val stock: List<PlayingCard>,
    val completed: Int
)

private data class FcSnapshot(
    val cols: List<List<PlayingCard>>,
    val cells: List<PlayingCard?>,
    val foundations: List<List<PlayingCard>>
)

@Composable
private fun SolitaireUndoRedoButtons(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (canUndo) Color(0xFF1F1610) else Color(0xFF140C08).copy(alpha = 0.55f),
            border = BorderStroke(
                1.dp,
                if (canUndo) DeckColors.GoldAccent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .clickable(enabled = canUndo, onClick = onUndo)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) DeckColors.GoldAccent else Color.White.copy(alpha = 0.30f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    "Undo",
                    color = if (canUndo) DeckColors.GoldAccent else Color.White.copy(alpha = 0.32f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (canRedo) Color(0xFF1F1610) else Color(0xFF140C08).copy(alpha = 0.55f),
            border = BorderStroke(
                1.dp,
                if (canRedo) DeckColors.GoldAccent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .clickable(enabled = canRedo, onClick = onRedo)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) DeckColors.GoldAccent else Color.White.copy(alpha = 0.30f),
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    "Redo",
                    color = if (canRedo) DeckColors.GoldAccent else Color.White.copy(alpha = 0.32f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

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
    val rivalAvatars = remember(playerAvatar, gameMode) { prioritizedRivals(playerAvatar, gameMode) }

    val context = LocalContext.current
    var dealEpoch by remember(gameMode, effectivePlayers) { mutableIntStateOf(0) }
    val restoredSolo = remember(gameMode, effectivePlayers, dealEpoch) {
        if (dealEpoch == 0 && SoloGameResumeStore.isResumable(gameMode)) {
            SoloGameResumeStore.load(context, gameMode)
        } else null
    }
    val restoredKl = restoredSolo as? SavedSoloGame.Klondike
    val restoredSp = restoredSolo as? SavedSoloGame.Spider
    val restoredFc = restoredSolo as? SavedSoloGame.FreeCell
    val restoredPy = restoredSolo as? SavedSoloGame.Pyramid
    val restoredTpg = restoredSolo as? SavedSoloGame.TriPeaksGolf
    val restoredMem = restoredSolo as? SavedSoloGame.Memory
    val skipAutoSave = remember(gameMode, effectivePlayers, dealEpoch) { AtomicBoolean(false) }

    var rulesOpen by remember { mutableStateOf(false) }
    var summaryInfo by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingSummary by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Boolean, String>?>(null) }
    var summaryShowdown by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<ShowdownSeatHand>>(emptyList()) }
    var summaryBoard by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var rivalActionTag by remember(gameMode, effectivePlayers, dealEpoch) { mutableStateOf<Pair<Int, String>?>(null) }
    var playerMood by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf(ToonMood.IDLE) }
    var playerSpeech by remember(gameMode, dealEpoch, playerAvatar) { mutableStateOf<String?>(null) }
    var banner by remember(gameMode, effectivePlayers, dealEpoch) {
        mutableStateOf(
            if (restoredSolo != null) "Resumed where you left off · ${restoredSolo.moves} moves"
            else "${gameMode.title} · Ready"
        )
    }
    var chips by remember(gameMode) { mutableIntStateOf(1500) }
    val cardFlights = rememberCardFlightController(saveState.cardBack)
    val juice = rememberTableJuiceController()
    val flightCardW = if (isLandscape) 42f else 54f
    LaunchedEffect(gameMode, effectivePlayers, dealEpoch) {
        cardFlights.clear()
        juice.clear()
    }

    val spiderSuits = remember(saveState.perGameSettings, restoredSp) {
        restoredSp?.spiderSuits ?: saveState.spiderSuits()
    }
    val deck = remember(gameMode, effectivePlayers, dealEpoch, spiderSuits) {
        if (gameMode == GameMode.SPIDER) DeckFactory.spiderDeck(spiderSuits)
        else DeckFactory.deckForMode(gameMode, effectivePlayers)
    }

    LaunchedEffect(pendingSummary, dealEpoch) {
        val pending = pendingSummary ?: return@LaunchedEffect
        delay(if (summaryShowdown.isNotEmpty()) 1050L else 750L)
        summaryInfo = pending
    }

    fun clearSavedAndStartFreshDeal() {
        skipAutoSave.set(true)
        if (SoloGameResumeStore.isResumable(gameMode)) {
            SoloGameResumeStore.clear(context, gameMode)
        }
        dealEpoch += 1
    }

    fun finishMatch(
        won: Boolean,
        text: String,
        immediate: Boolean = false,
        showdown: List<ShowdownSeatHand> = emptyList(),
        board: List<PlayingCard> = emptyList(),
        playOutcomeSound: Boolean = true
    ) {
        if (summaryInfo == null && pendingSummary == null) {
            if (SoloGameResumeStore.isResumable(gameMode)) {
                skipAutoSave.set(true)
                SoloGameResumeStore.clear(context, gameMode)
            }
            playerMood = if (won) ToonMood.HAPPY else ToonMood.SHOCK
            playerSpeech = if (won) playerAvatar.happyLine else playerAvatar.shockLine
            summaryShowdown = showdown
            summaryBoard = board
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
    var casinoFlashResult by remember(gameMode, dealEpoch) { mutableStateOf<TableFlashResult?>(null) }
    var casinoLastDelta by remember(gameMode) { mutableStateOf("Ready") }
    var houseDealerMood by remember(gameMode, dealEpoch) { mutableStateOf(ToonMood.IDLE) }
    var houseDealerSpeech by remember(gameMode, dealEpoch) { mutableStateOf<String?>(null) }
    LaunchedEffect(houseDealerMood, houseDealerSpeech) {
        if (houseDealerSpeech == null && houseDealerMood == ToonMood.IDLE) return@LaunchedEffect
        delay(2200L)
        houseDealerMood = ToonMood.IDLE
        houseDealerSpeech = null
    }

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
            restoredKl?.state?.cols?.map { col -> col.map { (c, up) -> KlondikeItem(c, up) } }
                ?: run {
                    var pos = 0
                    List(7) { c ->
                        val list = mutableListOf<KlondikeItem>()
                        for (r in 0..c) {
                            list.add(KlondikeItem(deck[pos++], r == c))
                        }
                        list.toList()
                    }
                }
        } else emptyList()
        mutableStateOf<List<List<KlondikeItem>>>(init)
    }
    var klStock by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(
            if (gameMode == GameMode.SOLITAIRE) restoredKl?.state?.stock ?: deck.drop(28) else emptyList()
        )
    }
    var klWaste by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.SOLITAIRE) restoredKl?.state?.waste ?: emptyList() else emptyList())
    }
    var klFoundations by remember(deck, gameMode) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.SOLITAIRE) restoredKl?.state?.foundations ?: List(4) { emptyList() }
            else List(4) { emptyList() }
        )
    }
    var klSel by remember(deck, gameMode) { mutableStateOf<SolSel?>(null) }
    var klUndo by remember(deck, gameMode) {
        mutableStateOf<List<KlSnapshot>>(
            if (gameMode == GameMode.SOLITAIRE) {
                restoredKl?.undo?.map { s ->
                    KlSnapshot(s.cols.map { col -> col.map { (c, up) -> KlondikeItem(c, up) } }, s.stock, s.waste, s.foundations)
                } ?: emptyList()
            } else emptyList()
        )
    }
    var klRedo by remember(deck, gameMode) {
        mutableStateOf<List<KlSnapshot>>(
            if (gameMode == GameMode.SOLITAIRE) {
                restoredKl?.redo?.map { s ->
                    KlSnapshot(s.cols.map { col -> col.map { (c, up) -> KlondikeItem(c, up) } }, s.stock, s.waste, s.foundations)
                } ?: emptyList()
            } else emptyList()
        )
    }
    var klAutoAligning by remember(deck, gameMode, dealEpoch) { mutableStateOf(false) }
    var klAutoPaused by remember(deck, gameMode, dealEpoch) {
        mutableStateOf(if (gameMode == GameMode.SOLITAIRE) restoredKl?.autoPaused ?: false else false)
    }

    var fcCols by remember(deck, gameMode) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.FREECELL) {
                restoredFc?.state?.cols ?: List(8) { col ->
                    deck.filterIndexed { i, _ -> i % 8 == col }
                }
            } else emptyList()
        )
    }
    var fcCells by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard?>>(
            if (gameMode == GameMode.FREECELL) restoredFc?.state?.cells ?: List(4) { null }
            else List(4) { null }
        )
    }
    var fcFoundations by remember(deck, gameMode) {
        mutableStateOf<List<List<PlayingCard>>>(
            if (gameMode == GameMode.FREECELL) restoredFc?.state?.foundations ?: List(4) { emptyList() }
            else List(4) { emptyList() }
        )
    }
    var fcSel by remember(deck, gameMode) { mutableStateOf<SolSel?>(null) }
    var fcUndo by remember(deck, gameMode) {
        mutableStateOf<List<FcSnapshot>>(
            if (gameMode == GameMode.FREECELL) {
                restoredFc?.undo?.map { s -> FcSnapshot(s.cols, s.cells, s.foundations) } ?: emptyList()
            } else emptyList()
        )
    }
    var fcRedo by remember(deck, gameMode) {
        mutableStateOf<List<FcSnapshot>>(
            if (gameMode == GameMode.FREECELL) {
                restoredFc?.redo?.map { s -> FcSnapshot(s.cols, s.cells, s.foundations) } ?: emptyList()
            } else emptyList()
        )
    }
    var fcAutoAligning by remember(deck, gameMode, dealEpoch) { mutableStateOf(false) }
    var fcAutoPaused by remember(deck, gameMode, dealEpoch) {
        mutableStateOf(if (gameMode == GameMode.FREECELL) restoredFc?.autoPaused ?: false else false)
    }

    var spCols by remember(deck, gameMode) {
        val init: List<List<KlondikeItem>> = if (gameMode == GameMode.SPIDER) {
            restoredSp?.state?.cols?.map { col -> col.map { (c, up) -> KlondikeItem(c, up) } }
                ?: run {
                    var pos = 0
                    List(10) { col ->
                        val count = if (col < 4) 6 else 5
                        List(count) { r -> KlondikeItem(deck[pos++], r == count - 1) }
                    }
                }
        } else emptyList()
        mutableStateOf<List<List<KlondikeItem>>>(init)
    }
    var spStock by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(
            if (gameMode == GameMode.SPIDER) restoredSp?.state?.stock ?: deck.drop(54) else emptyList()
        )
    }
    var spCompleted by remember(deck, gameMode) {
        mutableIntStateOf(if (gameMode == GameMode.SPIDER) restoredSp?.state?.completed ?: 0 else 0)
    }
    var spSel by remember(deck, gameMode) { mutableStateOf<SolSel?>(null) }
    var spUndo by remember(deck, gameMode) {
        mutableStateOf<List<SpSnapshot>>(
            if (gameMode == GameMode.SPIDER) {
                restoredSp?.undo?.map { s ->
                    SpSnapshot(s.cols.map { col -> col.map { (c, up) -> KlondikeItem(c, up) } }, s.stock, s.completed)
                } ?: emptyList()
            } else emptyList()
        )
    }
    var spRedo by remember(deck, gameMode) {
        mutableStateOf<List<SpSnapshot>>(
            if (gameMode == GameMode.SPIDER) {
                restoredSp?.redo?.map { s ->
                    SpSnapshot(s.cols.map { col -> col.map { (c, up) -> KlondikeItem(c, up) } }, s.stock, s.completed)
                } ?: emptyList()
            } else emptyList()
        )
    }
    var spDealWaveIds by remember(deck, gameMode) { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var spDealWaveEpoch by remember(deck, gameMode) { mutableIntStateOf(0) }
    var spFlipCardId by remember(deck, gameMode) { mutableStateOf<String?>(null) }
    var spRunPopVisible by remember(deck, gameMode) { mutableStateOf(false) }
    var spRunPopEpoch by remember(deck, gameMode) { mutableIntStateOf(0) }
    var spAutoAligning by remember(deck, gameMode, dealEpoch) { mutableStateOf(false) }
    var spAutoPaused by remember(deck, gameMode, dealEpoch) { mutableStateOf(false) }

    LaunchedEffect(spDealWaveEpoch) {
        if (spDealWaveEpoch > 0) {
            delay(880L)
            spDealWaveIds = emptyMap()
        }
    }
    LaunchedEffect(spFlipCardId) {
        if (spFlipCardId != null) {
            delay(360L)
            spFlipCardId = null
        }
    }
    LaunchedEffect(spRunPopEpoch) {
        if (spRunPopEpoch > 0) {
            spRunPopVisible = true
            delay(1350L)
            spRunPopVisible = false
        }
    }

    val haptics = LocalHapticFeedback.current
    val solDensity = LocalDensity.current
    var solDrag by remember(gameMode, dealEpoch) { mutableStateOf<SolDragSession?>(null) }
    val solDropBounds = remember(gameMode, dealEpoch) { HashMap<String, Rect>() }
    val solSourceBounds = remember(gameMode, dealEpoch) { HashMap<String, Rect>() }
    var solBoardOrigin by remember(gameMode, dealEpoch) { mutableStateOf(Offset.Zero) }

    // ── Pyramid / TriPeaks / Golf / Memory State ───────────────────────────────
    // Pyramid rows 0..6 -> 28 cards
    var pyCards by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard?>>(
            if (gameMode == GameMode.PYRAMID) restoredPy?.cards ?: deck.take(28).map { it as PlayingCard? }
            else emptyList()
        )
    }
    var pyStock by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(
            if (gameMode == GameMode.PYRAMID) restoredPy?.stock ?: deck.drop(28) else emptyList()
        )
    }
    var pyWaste by remember(gameMode, dealEpoch) {
        mutableStateOf<List<PlayingCard>>(if (gameMode == GameMode.PYRAMID) restoredPy?.waste ?: emptyList() else emptyList())
    }
    var pyFirstSel by remember(gameMode, dealEpoch) { mutableStateOf<Int?>(null) } // index 0..27 or -1 for waste

    // TriPeaks / Golf open cards
    var tpBoard by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard?>>(
            when (gameMode) {
                GameMode.TRIPEAKS -> restoredTpg?.board ?: deck.take(18).map { it as PlayingCard? }
                GameMode.GOLF -> restoredTpg?.board ?: deck.take(35).map { it as PlayingCard? }
                else -> emptyList()
            }
        )
    }
    var tpStock by remember(deck, gameMode) {
        mutableStateOf<List<PlayingCard>>(
            when (gameMode) {
                GameMode.TRIPEAKS -> restoredTpg?.stock ?: deck.drop(19)
                GameMode.GOLF -> restoredTpg?.stock ?: deck.drop(36)
                else -> emptyList()
            }
        )
    }
    var tpTopWaste by remember(deck, gameMode) {
        mutableStateOf<PlayingCard?>(
            when (gameMode) {
                GameMode.TRIPEAKS -> restoredTpg?.topWaste ?: deck.getOrNull(18)
                GameMode.GOLF -> restoredTpg?.topWaste ?: deck.getOrNull(35)
                else -> null
            }
        )
    }
    var chainScore by remember(gameMode, dealEpoch) {
        mutableIntStateOf(
            if (gameMode == GameMode.TRIPEAKS || gameMode == GameMode.GOLF) restoredTpg?.chainScore ?: 0 else 0
        )
    }
    var solStuckReason by remember(deck, gameMode, dealEpoch) { mutableStateOf<String?>(null) }
    var solLossRecorded by remember(deck, gameMode, dealEpoch) { mutableStateOf(false) }
    var klNoProgressRecycles by remember(deck, gameMode, dealEpoch) { mutableIntStateOf(0) }
    var solMoves by remember(deck, gameMode, dealEpoch) { mutableIntStateOf(restoredSolo?.moves ?: 0) }
    var spDeckCenter by remember(deck, gameMode) { mutableStateOf<Offset?>(null) }
    val spColTopCenters = remember(deck, gameMode) { mutableStateMapOf<Int, Offset>() }

    LaunchedEffect(
        gameMode, deck, summaryInfo, pendingSummary,
        klCols, klStock, klWaste, klFoundations, klNoProgressRecycles,
        spCols, spStock, spCompleted,
        fcCols, fcCells, fcFoundations,
        pyCards, pyStock, pyWaste,
        tpBoard, tpStock, tpTopWaste
    ) {
        if (summaryInfo != null || pendingSummary != null) {
            solStuckReason = null
            return@LaunchedEffect
        }
        val stuckMsg = when (gameMode) {
            GameMode.SOLITAIRE -> {
                when {
                    klCols.isNotEmpty() && !CasinoSolitaireEngine.hasKlondikeMoves(
                        klCols.map { col -> col.map { it.card to it.faceUp } },
                        klStock, klWaste, klFoundations
                    ) -> "No legal moves left across tableau, foundations, or stock."
                    klNoProgressRecycles >= 2 -> "Stock cycled twice with no productive moves left. Try Undo or a New Deal!"
                    else -> null
                }
            }
            GameMode.SPIDER -> {
                if (spCols.isNotEmpty() && !CasinoSolitaireEngine.hasSpiderMoves(
                        spCols.map { col -> col.map { it.card to it.faceUp } },
                        spStock, spCompleted
                    )
                ) "No legal card moves left and 0 deal rows remaining. ($spCompleted/8 runs cleared)" else null
            }
            GameMode.FREECELL -> {
                if (fcCols.isNotEmpty() && !CasinoSolitaireEngine.hasFreeCellMoves(
                        fcCols, fcCells, fcFoundations
                    )
                ) "All 4 free cells and columns are blocked with no moves left." else null
            }
            GameMode.PYRAMID -> {
                if (pyCards.isNotEmpty() && !CasinoSolitaireEngine.hasPyramidMoves(
                        pyCards, pyStock, pyWaste
                    )
                ) "No Kings or pairs summing to 13 remain across the Pyramid or stock." else null
            }
            GameMode.TRIPEAKS, GameMode.GOLF -> {
                val colsCount = if (gameMode == GameMode.TRIPEAKS) 6 else 7
                if (tpBoard.isNotEmpty() && !CasinoSolitaireEngine.hasTriPeaksOrGolfMoves(
                        tpBoard, colsCount, tpStock, tpTopWaste
                    )
                ) "No ±1 card moves left and stock is empty. Final Chain: $chainScore" else null
            }
            else -> null
        }
        if (stuckMsg != null) {
            delay(550L)
            if (solStuckReason != stuckMsg && summaryInfo == null && pendingSummary == null) {
                solStuckReason = stuckMsg
                banner = "Game Over · No moves left!"
                CardSoundEngine.playMatchOutcome(saveState.soundEnabled, false)
                if (gameMode == GameMode.PYRAMID || gameMode == GameMode.TRIPEAKS || gameMode == GameMode.GOLF) {
                    if (!solLossRecorded) {
                        solLossRecorded = true
                        skipAutoSave.set(true)
                        SoloGameResumeStore.clear(context, gameMode)
                        onMatchFinished(false)
                    }
                }
            }
        } else {
            solStuckReason = null
        }
    }

    // Klondike Solitaire automatic foundation cascade when stock/waste empty and all cards face-up & descending
    LaunchedEffect(
        gameMode, deck, summaryInfo, pendingSummary, solDrag,
        klCols, klStock, klWaste, klFoundations, klAutoPaused
    ) {
        if (gameMode != GameMode.SOLITAIRE || summaryInfo != null || pendingSummary != null || solDrag != null) {
            klAutoAligning = false
            return@LaunchedEffect
        }
        val mappedCols = klCols.map { col -> col.map { it.card to it.faceUp } }
        val ready = !klAutoPaused && CasinoSolitaireEngine.isKlondikeAutoFinishReady(
            mappedCols, klStock, klWaste, klFoundations
        )
        if (!ready) {
            klAutoAligning = false
            return@LaunchedEffect
        }
        if (!klAutoAligning) {
            klUndo = (klUndo + KlSnapshot(klCols, klStock, klWaste, klFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
            klRedo = emptyList()
            klSel = null
            klAutoAligning = true
            banner = "All cards unlocked · Auto-aligning to foundations..."
            delay(280L)
        } else {
            delay(105L)
        }
        val next = CasinoSolitaireEngine.findNextKlondikeFoundationMove(
            klCols.map { col -> col.map { it.card to it.faceUp } },
            klFoundations
        )
        if (next == null) {
            klAutoAligning = false
            return@LaunchedEffect
        }
        val nextFound = klFoundations.mapIndexed { i, p ->
            if (i == next.foundationIdx) p + next.card else p
        }
        val nextCols = klCols.mapIndexed { i, col ->
            if (i == next.colIdx) col.dropLast(1) else col
        }
        klFoundations = nextFound
        klCols = nextCols
        val total = nextFound.sumOf { it.size }
        CardSoundEngine.playCardSnap(saveState.soundEnabled)
        banner = "Auto-aligning ${next.card.rank.label}${next.card.suit.symbol} → Foundation ($total/52)"
        if (total == 52) {
            klAutoAligning = false
            if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            juice.trigger(
                ribbon = "SOLITAIRE WIN!",
                badge = "$solMoves MOVES",
                actor = saveState.playerName.substringBefore(" ").uppercase(),
                points = 52,
                accent = DeckColors.GoldAccent,
                isPlayer = true,
                tier = JuiceTier.SLAM,
                fromKey = "arena",
                toKey = "seat_0",
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            finishMatch(true, "Completed Klondike Solitaire in $solMoves moves!", playOutcomeSound = false)
        }
    }

    // FreeCell automatic foundation cascade when all tableau columns are unlocked & strictly descending
    LaunchedEffect(
        gameMode, deck, summaryInfo, pendingSummary, solDrag,
        fcCols, fcCells, fcFoundations, fcAutoPaused
    ) {
        if (gameMode != GameMode.FREECELL || summaryInfo != null || pendingSummary != null || solDrag != null) {
            fcAutoAligning = false
            return@LaunchedEffect
        }
        val ready = !fcAutoPaused && CasinoSolitaireEngine.isFreeCellAutoFinishReady(fcCols, fcCells, fcFoundations)
        if (!ready) {
            fcAutoAligning = false
            return@LaunchedEffect
        }
        if (!fcAutoAligning) {
            fcUndo = (fcUndo + FcSnapshot(fcCols, fcCells, fcFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
            fcRedo = emptyList()
            fcSel = null
            fcAutoAligning = true
            banner = "All cards unlocked · Auto-aligning to foundations..."
            delay(280L)
        } else {
            delay(105L)
        }
        val next = CasinoSolitaireEngine.findNextFreeCellFoundationMove(fcCols, fcCells, fcFoundations)
        if (next == null) {
            fcAutoAligning = false
            return@LaunchedEffect
        }
        val nextFound = fcFoundations.mapIndexed { i, p ->
            if (i == next.foundationIdx) p + next.card else p
        }
        val nextCells = if (next.fromCell) {
            fcCells.mapIndexed { i, c -> if (i == next.sourceIdx) null else c }
        } else fcCells
        val nextCols = if (!next.fromCell) {
            fcCols.mapIndexed { i, col -> if (i == next.sourceIdx) col.dropLast(1) else col }
        } else fcCols
        fcFoundations = nextFound
        fcCells = nextCells
        fcCols = nextCols
        val total = nextFound.sumOf { it.size }
        CardSoundEngine.playCardSnap(saveState.soundEnabled)
        banner = "Auto-aligning ${next.card.rank.label}${next.card.suit.symbol} → Foundation ($total/52)"
        if (total == 52) {
            fcAutoAligning = false
            if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            juice.trigger(
                ribbon = "FREECELL WIN!",
                badge = "$solMoves MOVES",
                actor = saveState.playerName.substringBefore(" ").uppercase(),
                points = 52,
                accent = DeckColors.GoldAccent,
                isPlayer = true,
                tier = JuiceTier.SLAM,
                fromKey = "arena",
                toKey = "seat_0",
                soundEnabled = saveState.soundEnabled,
                showScorePill = false
            )
            finishMatch(true, "Completed FreeCell Solitaire in $solMoves moves!", playOutcomeSound = false)
        }
    }

    // Spider Solitaire automatic run merge & clear cascade when stock is empty and all columns are pure same-suit runs
    LaunchedEffect(
        gameMode, deck, summaryInfo, pendingSummary, solDrag,
        spCols, spStock, spCompleted, spAutoPaused
    ) {
        if (gameMode != GameMode.SPIDER || summaryInfo != null || pendingSummary != null || solDrag != null) {
            spAutoAligning = false
            return@LaunchedEffect
        }
        val mappedCols = spCols.map { col -> col.map { it.card to it.faceUp } }
        val ready = !spAutoPaused && CasinoSolitaireEngine.isSpiderAutoFinishReady(
            mappedCols, spStock, spCompleted
        )
        if (!ready) {
            spAutoAligning = false
            return@LaunchedEffect
        }
        if (!spAutoAligning) {
            spUndo = (spUndo + SpSnapshot(spCols, spStock, spCompleted)).takeLast(MAX_SOL_UNDO_STEPS)
            spRedo = emptyList()
            spSel = null
            spAutoAligning = true
            banner = "All runs unlocked · Auto-aligning Spider runs..."
            delay(280L)
        } else {
            delay(175L)
        }

        // First clear any already-complete K→A run
        val clearIdx = spCols.indexOfFirst { col ->
            col.size >= 13 && col.takeLast(13).let { last13 ->
                last13.all { it.faceUp && it.card.suit == last13[0].card.suit } &&
                    last13.map { CasinoSolitaireEngine.solitaireRank(it.card.rank) } == (13 downTo 1).toList()
            }
        }
        if (clearIdx >= 0) {
            val nextCols = spCols.mapIndexed { ci, col -> if (ci == clearIdx) col.dropLast(13) else col }
            val nextDone = spCompleted + 1
            spCols = nextCols
            spCompleted = nextDone
            spRunPopEpoch += 1
            CardSoundEngine.playRunClear(saveState.soundEnabled)
            banner = "Auto-cleared K→A Run! ($nextDone/8)"
            if (nextDone >= 8) {
                spAutoAligning = false
                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                juice.trigger(
                    ribbon = "SPIDER WIN!",
                    badge = "$solMoves MOVES",
                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                    points = 8,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = JuiceTier.SLAM,
                    fromKey = "arena",
                    toKey = "seat_0",
                    soundEnabled = saveState.soundEnabled,
                    showScorePill = false
                )
                finishMatch(true, "Completed all 8 Spider runs in $solMoves moves!", playOutcomeSound = false)
            } else {
                juice.trigger(
                    ribbon = "RUN CLEARED!",
                    badge = "$nextDone/8",
                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                    points = nextDone,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = JuiceTier.HEAVY,
                    fromKey = "arena",
                    soundEnabled = saveState.soundEnabled,
                    playSound = false,
                    showScorePill = false
                )
            }
            return@LaunchedEffect
        }

        val next = CasinoSolitaireEngine.findNextSpiderAutoMove(
            spCols.map { col -> col.map { it.card to it.faceUp } }
        )
        if (next == null) {
            spAutoAligning = false
            return@LaunchedEffect
        }
        val moving = spCols[next.srcColIdx]
        var nextDest = spCols[next.dstColIdx] + moving
        var clearedNow = false
        if (nextDest.size >= 13) {
            val last13 = nextDest.takeLast(13)
            val fullSuit = last13.all { it.faceUp && it.card.suit == last13[0].card.suit }
            val fullSeq = last13.map { CasinoSolitaireEngine.solitaireRank(it.card.rank) } == (13 downTo 1).toList()
            if (fullSuit && fullSeq) {
                nextDest = nextDest.dropLast(13)
                clearedNow = true
            }
        }
        val nextCols = spCols.mapIndexed { ci, col ->
            when (ci) {
                next.srcColIdx -> emptyList()
                next.dstColIdx -> nextDest
                else -> col
            }
        }
        spCols = nextCols
        if (clearedNow) {
            val nextDone = spCompleted + 1
            spCompleted = nextDone
            spRunPopEpoch += 1
            CardSoundEngine.playRunClear(saveState.soundEnabled)
            banner = "Auto-cleared K→A Run! ($nextDone/8)"
            if (nextDone >= 8) {
                spAutoAligning = false
                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                juice.trigger(
                    ribbon = "SPIDER WIN!",
                    badge = "$solMoves MOVES",
                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                    points = 8,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = JuiceTier.SLAM,
                    fromKey = "arena",
                    toKey = "seat_0",
                    soundEnabled = saveState.soundEnabled,
                    showScorePill = false
                )
                finishMatch(true, "Completed all 8 Spider runs in $solMoves moves!", playOutcomeSound = false)
            } else {
                juice.trigger(
                    ribbon = "RUN CLEARED!",
                    badge = "$nextDone/8",
                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                    points = nextDone,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = JuiceTier.HEAVY,
                    fromKey = "arena",
                    soundEnabled = saveState.soundEnabled,
                    playSound = false,
                    showScorePill = false
                )
            }
        } else {
            CardSoundEngine.playCardSnap(saveState.soundEnabled)
            banner = "Auto-aligning ${next.card.rank.label}${next.card.suit.symbol} run..."
        }
    }

    // Memory 5x4 = 20 cards (10 pairs)
    val memDeck = remember(gameMode, dealEpoch) {
        if (gameMode == GameMode.MEMORY) {
            restoredMem?.deck ?: run {
                val base10 = DeckFactory.standardShuffled().take(10)
                (base10 + base10).shuffled()
            }
        } else emptyList()
    }
    var memFlipped by remember(memDeck) { mutableStateOf<List<Int>>(emptyList()) }
    var memMatched by remember(memDeck) {
        mutableStateOf<Set<Int>>(if (gameMode == GameMode.MEMORY) restoredMem?.matched ?: emptySet() else emptySet())
    }
    var memMoves by remember(memDeck) {
        mutableIntStateOf(if (gameMode == GameMode.MEMORY) restoredMem?.moves ?: 0 else 0)
    }

    // ── Auto-Save & Resume Persistence for All 7 Solo Games ───────────────────
    fun persistSoloState(flushSync: Boolean) {
        if (!SoloGameResumeStore.isResumable(gameMode)) return
        if (skipAutoSave.get() || summaryInfo != null || pendingSummary != null || solLossRecorded) return
        val snapshot: SavedSoloGame? = when (gameMode) {
            GameMode.SOLITAIRE -> {
                val hasProgress = solMoves > 0 || klWaste.isNotEmpty() || klFoundations.any { it.isNotEmpty() }
                if (!hasProgress || klCols.size != 7 || klFoundations.sumOf { it.size } >= 52) null
                else SavedSoloGame.Klondike(
                    state = SavedKlStep(klCols.map { col -> col.map { it.card to it.faceUp } }, klStock, klWaste, klFoundations),
                    undo = klUndo.map { s -> SavedKlStep(s.cols.map { col -> col.map { it.card to it.faceUp } }, s.stock, s.waste, s.foundations) },
                    redo = klRedo.map { s -> SavedKlStep(s.cols.map { col -> col.map { it.card to it.faceUp } }, s.stock, s.waste, s.foundations) },
                    autoPaused = klAutoPaused,
                    moves = solMoves,
                    savedAtMs = System.currentTimeMillis()
                )
            }
            GameMode.SPIDER -> {
                val hasProgress = solMoves > 0 || spCompleted > 0 || spStock.size < 50
                if (!hasProgress || spCols.size != 10 || spCompleted >= 8) null
                else SavedSoloGame.Spider(
                    state = SavedSpStep(spCols.map { col -> col.map { it.card to it.faceUp } }, spStock, spCompleted),
                    spiderSuits = spiderSuits,
                    undo = spUndo.map { s -> SavedSpStep(s.cols.map { col -> col.map { it.card to it.faceUp } }, s.stock, s.completed) },
                    redo = spRedo.map { s -> SavedSpStep(s.cols.map { col -> col.map { it.card to it.faceUp } }, s.stock, s.completed) },
                    moves = solMoves,
                    savedAtMs = System.currentTimeMillis()
                )
            }
            GameMode.FREECELL -> {
                val hasProgress = solMoves > 0 || fcCells.any { it != null } || fcFoundations.any { it.isNotEmpty() }
                if (!hasProgress || fcCols.size != 8 || fcFoundations.sumOf { it.size } >= 52) null
                else SavedSoloGame.FreeCell(
                    state = SavedFcStep(fcCols, fcCells, fcFoundations),
                    undo = fcUndo.map { s -> SavedFcStep(s.cols, s.cells, s.foundations) },
                    redo = fcRedo.map { s -> SavedFcStep(s.cols, s.cells, s.foundations) },
                    autoPaused = fcAutoPaused,
                    moves = solMoves,
                    savedAtMs = System.currentTimeMillis()
                )
            }
            GameMode.PYRAMID -> {
                val hasProgress = pyCards.any { it == null } || pyWaste.isNotEmpty() || pyStock.size < 24
                if (!hasProgress || pyCards.size != 28 || pyCards.all { it == null }) null
                else SavedSoloGame.Pyramid(pyCards, pyStock, pyWaste, solMoves, System.currentTimeMillis())
            }
            GameMode.TRIPEAKS, GameMode.GOLF -> {
                val initStock = if (gameMode == GameMode.TRIPEAKS) 33 else 16
                val hasProgress = tpBoard.any { it == null } || chainScore > 0 || tpStock.size < initStock
                if (!hasProgress || tpBoard.all { it == null }) null
                else SavedSoloGame.TriPeaksGolf(tpBoard, tpStock, tpTopWaste, chainScore, solMoves, System.currentTimeMillis())
            }
            GameMode.MEMORY -> {
                val hasProgress = memMoves > 0 || memMatched.isNotEmpty()
                if (!hasProgress || memDeck.size != 20 || memMatched.size >= 20) null
                else SavedSoloGame.Memory(memDeck, memMatched, memMoves, System.currentTimeMillis())
            }
            else -> null
        }
        if (snapshot != null) {
            SoloGameResumeStore.save(context, gameMode, snapshot, flushSync = flushSync)
        }
    }

    val latestPersistSolo by rememberUpdatedState<(Boolean) -> Unit> { flushSync -> persistSoloState(flushSync) }

    LaunchedEffect(
        gameMode, dealEpoch, solMoves,
        klCols, klStock, klWaste, klFoundations, klAutoPaused,
        spCols, spStock, spCompleted, spiderSuits,
        fcCols, fcCells, fcFoundations, fcAutoPaused,
        pyCards, pyStock, pyWaste,
        tpBoard, tpStock, tpTopWaste, chainScore,
        memMatched, memMoves,
        summaryInfo, pendingSummary, solLossRecorded
    ) {
        if (SoloGameResumeStore.isResumable(gameMode)) {
            latestPersistSolo(false)
        }
    }

    DisposableEffect(context, gameMode, dealEpoch) {
        val lifecycle = (context as? LifecycleOwner)?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                latestPersistSolo(true)
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            latestPersistSolo(true)
        }
    }

    LaunchedEffect(memFlipped) {
        if (gameMode == GameMode.MEMORY && memFlipped.size == 2) {
            val (a, b) = memFlipped
            if (memDeck[a].id == memDeck[b].id) {
                val nextMatched = memMatched + a + b
                memMatched = nextMatched
                memFlipped = emptyList()
                val pairCount = nextMatched.size / 2
                if (nextMatched.size >= 20) {
                    juice.trigger(
                        ribbon = "ALL MATCHED!",
                        badge = "$memMoves MOVES",
                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                        points = 10,
                        accent = DeckColors.GoldAccent,
                        isPlayer = true,
                        tier = JuiceTier.SLAM,
                        fromKey = "arena",
                        toKey = "seat_0",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                    finishMatch(true, "Cleared all 10 Memory pairs in $memMoves moves!", playOutcomeSound = false)
                } else {
                    juice.trigger(
                        ribbon = "MATCH!",
                        badge = "$pairCount/10",
                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                        points = pairCount,
                        accent = DeckColors.EmeraldHighlight,
                        isPlayer = true,
                        tier = JuiceTier.LIGHT,
                        fromKey = "arena",
                        soundEnabled = saveState.soundEnabled,
                        showScorePill = false
                    )
                }
            } else {
                delay(650L)
                memFlipped = emptyList()
            }
        }
    }
    LaunchedEffect(memMatched.size) {
        if (gameMode == GameMode.MEMORY && memMatched.size == 20) {
            finishMatch(true, "Cleared all 10 Memory pairs in $memMoves moves!", playOutcomeSound = false)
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
            val won = winner == 0
            if (won) chips += tpPot
            juice.trigger(
                ribbon = if (won) "LAST STANDING!" else "POT TAKEN",
                actor = seatLabel(winner).substringBefore(" ").uppercase(),
                points = tpPot,
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.HEAVY else JuiceTier.MEDIUM,
                fromKey = "arena",
                toKey = "seat_$winner",
                soundEnabled = saveState.soundEnabled,
                pillTextOverride = if (won) "+₹$tpPot" else "POT ₹$tpPot"
            )
            finishMatch(won, "${seatLabel(winner)} won ₹$tpPot as last player standing!", playOutcomeSound = false)
        } else {
            var next = (tpSeat + 1) % effectivePlayers
            var guard = 0
            while (next in tpPacked && guard < effectivePlayers) {
                next = (next + 1) % effectivePlayers
                guard++
            }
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
            val won = w == 0
            if (won) chips += hePot
            juice.trigger(
                ribbon = if (won) "POT YOURS!" else "FOLD WIN",
                actor = seatLabel(w).substringBefore(" ").uppercase(),
                points = hePot,
                accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                isPlayer = won,
                tier = if (won) JuiceTier.HEAVY else JuiceTier.MEDIUM,
                fromKey = "arena",
                toKey = "seat_$w",
                soundEnabled = saveState.soundEnabled,
                pillTextOverride = if (won) "+₹$hePot" else "POT ₹$hePot"
            )
            finishMatch(won, "${seatLabel(w)} won Hold'em pot ($hePot chips)!", playOutcomeSound = false)
            return@LaunchedEffect
        }
        var next = (heSeat + 1) % effectivePlayers
        var wrapped = false
        var guard = 0
        while (next in heFolded && guard < effectivePlayers) {
            if (next == 0) wrapped = true
            next = (next + 1) % effectivePlayers
            guard++
        }
        if (next == 0 || wrapped) {
            val nextStreet = heStreet + 1
            heStreet = nextStreet
            if (nextStreet >= 4) {
                val results = alive.map { s -> s to CasinoSolitaireEngine.evaluateHoldem7(heHands[s], heBoard5) }
                    .sortedByDescending { it.second.score }
                val winner = results.first()
                val won = winner.first == 0
                if (won) chips += hePot
                val show = results.map { (s, ev) ->
                    ShowdownSeatHand(seatLabel(s).substringBefore(" "), heHands[s], ev.label, isWinner = s == winner.first)
                }
                val isBigHand = winner.second.tier >= 4 || hePot >= 500
                juice.trigger(
                    ribbon = if (won) "${winner.second.label.uppercase()}!" else winner.second.label.uppercase(),
                    badge = if (isBigHand) "SHOWDOWN" else null,
                    actor = seatLabel(winner.first).substringBefore(" ").uppercase(),
                    points = hePot,
                    accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                    isPlayer = won,
                    tier = if (won || isBigHand) JuiceTier.SLAM else JuiceTier.HEAVY,
                    fromKey = "arena",
                    toKey = "seat_${winner.first}",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = if (won) "+₹$hePot" else "POT ₹$hePot"
                )
                finishMatch(
                    won,
                    "${seatLabel(winner.first)} won $hePot chips with ${winner.second.label}!",
                    showdown = show,
                    board = heBoard5,
                    playOutcomeSound = false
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
            allowTapEmote = true,
            roomBlendEnabled = isLandscape,
            anchorNameplateTight = isLandscape,
            showChairBack = showChair,
            chairLeanBias = leanBias,
            modifier = Modifier.tableJuiceAnchor(juice, "seat_$s")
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
        casinoFlashResult = null
        houseDealerMood = ToonMood.IDLE
        houseDealerSpeech = null
        chips -= bjStake
        cardFlights.launch("bj_dealer", "bj_player", card = deck[0], startFaceUp = false, endFaceUp = true, delayMs = 0, cardWidthDp = flightCardW)
        cardFlights.launch("bj_dealer", "bj_player", card = deck[2], startFaceUp = false, endFaceUp = true, delayMs = 120, cardWidthDp = flightCardW)
        val initTot = CasinoSolitaireEngine.blackjackTotal(initPlayer)
        val dealerTot = CasinoSolitaireEngine.blackjackTotal(initDealer)
        if (initTot == 21) {
            bjPhase = "done"
            if (dealerTot == 21) {
                chips += bjStake
                casinoLastDelta = "0"
                houseDealerMood = ToonMood.IDLE
                houseDealerSpeech = "Push 21"
                casinoFlashResult = TableFlashResult("PUSH · 0", "Both hit Natural 21", FlashResultKind.PUSH)
                CardSoundEngine.playPushChime(saveState.soundEnabled)
                juice.trigger(
                    ribbon = "PUSH 21",
                    actor = "TABLE",
                    points = 1,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = JuiceTier.LIGHT,
                    fromKey = "arena",
                    soundEnabled = saveState.soundEnabled,
                    playSound = false,
                    showScorePill = false
                )
            } else {
                val winNet = (bjStake * 1.5).toInt()
                chips += bjStake + winNet
                casinoLastDelta = "+$winNet"
                houseDealerMood = ToonMood.SHOCK
                houseDealerSpeech = "Blackjack!"
                casinoFlashResult = TableFlashResult("BLACKJACK! +$winNet", "Natural 21 · Paid 3:2", FlashResultKind.WIN)
                juice.trigger(
                    ribbon = "BLACKJACK!",
                    badge = "3:2 PAY",
                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                    points = winNet,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = JuiceTier.SLAM,
                    fromKey = "arena",
                    toKey = "seat_0",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = "+₹$winNet"
                )
                onMatchFinished(true)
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
        cardFlights.launch("bj_dealer", "bj_player", card = c, startFaceUp = false, endFaceUp = true, cardWidthDp = flightCardW, glowColor = DeckColors.EmeraldHighlight)
        val tot = CasinoSolitaireEngine.blackjackTotal(next)
        if (tot > 21) {
            bjPhase = "done"
            casinoLastDelta = "-$bjStake"
            houseDealerMood = ToonMood.HAPPY
            houseDealerSpeech = "Bust!"
            casinoFlashResult = TableFlashResult("BUST · -$bjStake", "Total $tot · Dealer wins", FlashResultKind.LOSS)
            banner = "Bust at $tot!"
            juice.trigger(
                ribbon = "BUST!",
                badge = "TOTAL $tot",
                actor = "DEALER",
                points = bjStake,
                accent = DeckColors.RoseLoss,
                isPlayer = false,
                tier = JuiceTier.MEDIUM,
                fromKey = "arena",
                toKey = "seat_dealer",
                soundEnabled = saveState.soundEnabled,
                pillTextOverride = "-₹$bjStake"
            )
            onMatchFinished(false)
        }
    }

    fun standBlackjack() {
        if (!canActCasino || bjPhase != "play") return
        var d = bjDealer
        while (CasinoSolitaireEngine.blackjackTotal(d) < 17) {
            d = d + deck[bjDeckIdx++ % deck.size]
        }
        bjDealer = d
        bjPhase = "done"
        val dt = CasinoSolitaireEngine.blackjackTotal(d)
        val isPush = dt == pTotBj
        val won = dt > 21 || pTotBj > dt
        val delta = when {
            isPush -> 0
            won -> bjStake
            else -> -bjStake
        }
        if (isPush) chips += bjStake else if (won) chips += bjStake * 2
        casinoLastDelta = when {
            delta > 0 -> "+$delta"
            delta < 0 -> "$delta"
            else -> "0"
        }
        houseDealerMood = when {
            isPush -> ToonMood.IDLE
            won -> ToonMood.SHOCK
            else -> ToonMood.HAPPY
        }
        houseDealerSpeech = when {
            isPush -> "Push $pTotBj"
            dt > 21 -> "Dealer bust"
            won -> "Nice hand!"
            else -> "Total $dt"
        }
        casinoFlashResult = when {
            isPush -> TableFlashResult("PUSH · 0", "Both $pTotBj · Stake returned", FlashResultKind.PUSH)
            won -> TableFlashResult(
                title = "YOU WIN! +$bjStake",
                detail = if (dt > 21) "Dealer bust at $dt" else "You $pTotBj vs Dealer $dt",
                kind = FlashResultKind.WIN
            )
            else -> TableFlashResult("DEALER WINS · -$bjStake", "Dealer $dt vs You $pTotBj", FlashResultKind.LOSS)
        }
        banner = "You $pTotBj vs Dealer $dt"
        when {
            isPush -> {
                CardSoundEngine.playPushChime(saveState.soundEnabled)
                juice.trigger(
                    ribbon = "PUSH",
                    actor = "TABLE",
                    points = 1,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = JuiceTier.LIGHT,
                    fromKey = "arena",
                    soundEnabled = saveState.soundEnabled,
                    playSound = false,
                    showScorePill = false
                )
            }
            won -> {
                juice.trigger(
                    ribbon = if (dt > 21) "DEALER BUST!" else "YOU WIN!",
                    badge = if (dt > 21) "BUST $dt" else "$pTotBj vs $dt",
                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                    points = bjStake,
                    accent = DeckColors.GoldAccent,
                    isPlayer = true,
                    tier = if (dt > 21 || pTotBj == 21) JuiceTier.SLAM else JuiceTier.HEAVY,
                    fromKey = "arena",
                    toKey = "seat_0",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = "+₹$bjStake"
                )
            }
            else -> {
                juice.trigger(
                    ribbon = "DEALER WINS",
                    badge = "$dt vs $pTotBj",
                    actor = "DEALER",
                    points = bjStake,
                    accent = DeckColors.RoseLoss,
                    isPlayer = false,
                    tier = JuiceTier.LIGHT,
                    fromKey = "arena",
                    toKey = "seat_dealer",
                    soundEnabled = saveState.soundEnabled,
                    pillTextOverride = "-₹$bjStake"
                )
            }
        }
        if (!isPush) onMatchFinished(won)
    }

    fun doubleBlackjack() {
        if (!canActCasino || bjPhase != "play" || bjPlayer.size != 2) return
        val doubledStake = bjStake * 2
        chips -= bjStake
        val dblCard = deck[bjDeckIdx++ % deck.size]
        val next = bjPlayer + dblCard
        bjPlayer = next
        cardFlights.launch("bj_dealer", "bj_player", card = dblCard, startFaceUp = false, endFaceUp = true, cardWidthDp = flightCardW)
        val pt = CasinoSolitaireEngine.blackjackTotal(next)
        if (pt > 21) {
            bjPhase = "done"
            casinoLastDelta = "-$doubledStake"
            houseDealerMood = ToonMood.HAPPY
            houseDealerSpeech = "Bust!"
            casinoFlashResult = TableFlashResult("BUST · -$doubledStake", "Doubled to $pt", FlashResultKind.LOSS)
            banner = "Doubled & Busted at $pt!"
            juice.trigger(
                ribbon = "DOUBLE BUST!",
                badge = "TOTAL $pt",
                actor = "DEALER",
                points = doubledStake,
                accent = DeckColors.RoseLoss,
                isPlayer = false,
                tier = JuiceTier.HEAVY,
                fromKey = "arena",
                toKey = "seat_dealer",
                soundEnabled = saveState.soundEnabled,
                pillTextOverride = "-₹$doubledStake"
            )
            onMatchFinished(false)
        } else {
            var d = bjDealer
            while (CasinoSolitaireEngine.blackjackTotal(d) < 17) {
                d = d + deck[bjDeckIdx++ % deck.size]
            }
            bjDealer = d
            bjPhase = "done"
            val dt = CasinoSolitaireEngine.blackjackTotal(d)
            val isPush = dt == pt
            val won = dt > 21 || pt > dt
            val delta = when {
                isPush -> 0
                won -> doubledStake
                else -> -doubledStake
            }
            if (isPush) chips += doubledStake else if (won) chips += doubledStake * 2
            casinoLastDelta = when {
                delta > 0 -> "+$delta"
                delta < 0 -> "$delta"
                else -> "0"
            }
            houseDealerMood = when {
                isPush -> ToonMood.IDLE
                won -> ToonMood.SHOCK
                else -> ToonMood.HAPPY
            }
            houseDealerSpeech = when {
                isPush -> "Push $pt"
                dt > 21 -> "Dealer bust"
                won -> "Bold double!"
                else -> "House wins"
            }
            casinoFlashResult = when {
                isPush -> TableFlashResult("PUSH · 0", "Doubled $pt ties $dt", FlashResultKind.PUSH)
                won -> TableFlashResult("YOU WIN! +$doubledStake", if (dt > 21) "Dealer bust at $dt" else "Doubled $pt vs $dt", FlashResultKind.WIN)
                else -> TableFlashResult("DEALER WINS · -$doubledStake", "Dealer $dt vs You $pt", FlashResultKind.LOSS)
            }
            banner = "Doubled $pt vs Dealer $dt"
            when {
                isPush -> {
                    CardSoundEngine.playPushChime(saveState.soundEnabled)
                    juice.trigger(
                        ribbon = "PUSH",
                        actor = "TABLE",
                        points = 1,
                        accent = DeckColors.GoldAccent,
                        isPlayer = true,
                        tier = JuiceTier.LIGHT,
                        fromKey = "arena",
                        soundEnabled = saveState.soundEnabled,
                        playSound = false,
                        showScorePill = false
                    )
                }
                won -> {
                    juice.trigger(
                        ribbon = "DOUBLE WIN!",
                        badge = if (dt > 21) "DEALER BUST" else "$pt vs $dt",
                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                        points = doubledStake,
                        accent = DeckColors.GoldAccent,
                        isPlayer = true,
                        tier = JuiceTier.SLAM,
                        fromKey = "arena",
                        toKey = "seat_0",
                        soundEnabled = saveState.soundEnabled,
                        pillTextOverride = "+₹$doubledStake"
                    )
                }
                else -> {
                    juice.trigger(
                        ribbon = "HOUSE WINS",
                        badge = "$dt vs $pt",
                        actor = "DEALER",
                        points = doubledStake,
                        accent = DeckColors.RoseLoss,
                        isPlayer = false,
                        tier = JuiceTier.MEDIUM,
                        fromKey = "arena",
                        toKey = "seat_dealer",
                        soundEnabled = saveState.soundEnabled,
                        pillTextOverride = "-₹$doubledStake"
                    )
                }
            }
            if (!isPush) onMatchFinished(won)
        }
    }

    fun dealBaccarat() {
        if (!canActCasino) return
        val roundDeck = DeckFactory.standardShuffled()
        val p = mutableListOf(roundDeck[0], roundDeck[2])
        val b = mutableListOf(roundDeck[1], roundDeck[3])
        var idx = 4
        var pv = CasinoSolitaireEngine.baccaratValue(p)
        var bv = CasinoSolitaireEngine.baccaratValue(b)
        if (pv < 8 && bv < 8) {
            var playerThird: PlayingCard? = null
            if (pv <= 5) {
                playerThird = roundDeck[idx++]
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
            if (bankerDraws) b.add(roundDeck[idx++])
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
        val delta = if (won) (if (winSide.startsWith("TIE")) bacStake * 8 else bacStake) else -bacStake
        chips = (chips + delta).coerceAtLeast(0)
        casinoLastDelta = if (delta >= 0) "+$delta" else "$delta"
        houseDealerMood = if (won) ToonMood.SHOCK else ToonMood.HAPPY
        houseDealerSpeech = when {
            winSide.startsWith("TIE") -> "Tie hand!"
            won -> "Nice call!"
            else -> "$winSide wins"
        }
        casinoFlashResult = TableFlashResult(
            title = if (won) "${winSide.substringBefore(" ")} WINS! +${delta}" else "${winSide.substringBefore(" ")} WINS · $delta",
            detail = "Player $pv vs Banker $bv",
            kind = if (winSide.startsWith("TIE") && won) FlashResultKind.PUSH else if (won) FlashResultKind.WIN else FlashResultKind.LOSS
        )
        banner = "Player $pv vs Banker $bv → $winSide"
        CardSoundEngine.playCardFlip(saveState.soundEnabled)
        val isTieWin = won && winSide.startsWith("TIE")
        juice.trigger(
            ribbon = when {
                isTieWin -> "TIE 8:1!"
                won -> "${winSide.substringBefore(" ")} WINS!"
                else -> "${winSide.substringBefore(" ")} WINS"
            },
            badge = "$pv vs $bv",
            actor = if (won) saveState.playerName.substringBefore(" ").uppercase() else "DEALER",
            points = kotlin.math.abs(delta),
            accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
            isPlayer = won,
            tier = when {
                isTieWin -> JuiceTier.SLAM
                won -> JuiceTier.HEAVY
                else -> JuiceTier.LIGHT
            },
            fromKey = "arena",
            toKey = if (won) "seat_0" else "seat_dealer",
            soundEnabled = saveState.soundEnabled,
            pillTextOverride = if (delta >= 0) "+₹$delta" else "-₹${-delta}"
        )
        onMatchFinished(won)
    }

    BackHandler(onBack = onExitLobby)

    Box(modifier = Modifier.fillMaxSize().tableJuiceRoot(juice)) {
    HoyleParlorTableLayout(
        feltTheme = saveState.feltTheme,
        roomTheme = saveState.roomTheme,
        isLandscape = isLandscape,
        flightController = cardFlights,
        tableStyle = gameMode.portraitTableStyle(),
        feltBadgeText = when (gameMode) {
            GameMode.BLACKJACK -> "Dealer Stands 17 · Pays 3:2"
            GameMode.BACCARAT -> "Punto Banco · Natural 9"
            GameMode.VIDEO_POKER -> "Jacks or Better · 5-Card Draw"
            GameMode.HIGH_LOW -> "Streak Multiplier"
            else -> null
        },
        topRailNameplate = if (gameMode == GameMode.BLACKJACK || gameMode == GameMode.BACCARAT) {
            {
                BrassRailNameplate(
                    name = "${dealerAvatar.displayName.substringBefore(" ")} · Dealer",
                    badgeText = when (gameMode) {
                        GameMode.BLACKJACK -> if (bjPhase == "play") "Stands 17" else if (bjPhase == "done") "$dTotBj" else "3:2"
                        else -> "Punto Banco"
                    }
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
                        text = when (gameMode) {
                            GameMode.BLACKJACK -> "${saveState.roomTheme.displayTitle()} · Stands 17 · 3:2"
                            GameMode.BACCARAT -> "${saveState.roomTheme.displayTitle()} · Punto Banco"
                            else -> banner
                        },
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (gameMode.category == GameCategory.CASINO && gameMode != GameMode.BLACKJACK && gameMode != GameMode.BACCARAT) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF1A0F0A).copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.height(25.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text("₹${formatCasinoChips(chips)}", color = DeckColors.GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
            ParlorTableMenuButton(
                seatCounts = if (gameMode.allowedSeatCounts().size > 1) gameMode.allowedSeatCounts() else emptyList(),
                selectedSeatCount = effectivePlayers,
                onSelectSeatCount = { onSelectPlayerCount(it) },
                onNewDeal = { solDrag = null; clearSavedAndStartFreshDeal() },
                onOpenRules = { rulesOpen = true },
                onExitLobby = onExitLobby
            )
        },
        topSeatsContent = when {
            gameMode == GameMode.BLACKJACK -> {
                {
                    RivalSeatPod(
                        avatar = dealerAvatar,
                        displayName = "${dealerAvatar.displayName.substringBefore(" ")} · Dealer",
                        statLabel = if (bjPhase == "play") "Stands 17" else if (bjPhase == "done") "$dTotBj" else "3:2",
                        cardCount = 0,
                        mood = houseDealerMood,
                        isTurn = false,
                        speech = houseDealerSpeech,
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
            gameMode == GameMode.BACCARAT -> {
                {
                    RivalSeatPod(
                        avatar = dealerAvatar,
                        displayName = "${dealerAvatar.displayName.substringBefore(" ")} · Dealer",
                        statLabel = "Punto Banco",
                        cardCount = 0,
                        mood = houseDealerMood,
                        isTurn = false,
                        speech = houseDealerSpeech,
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
            val isSoloGame = gameMode in setOf(
                GameMode.SOLITAIRE, GameMode.SPIDER, GameMode.FREECELL,
                GameMode.PYRAMID, GameMode.TRIPEAKS, GameMode.GOLF, GameMode.MEMORY
            )
            val isMyCasinoTurn = if (isSoloGame) false else when (gameMode) {
                GameMode.TEEN_PATTI -> tpSeat == 0 && 0 !in tpPacked && canActCasino
                GameMode.HOLDEM -> heSeat == 0 && heStreet < 4 && canActCasino
                GameMode.BLACKJACK -> bjPhase == "play" && canActCasino
                else -> canActCasino
            }
            val soloSubTag: String? = when (gameMode) {
                GameMode.SOLITAIRE, GameMode.SPIDER, GameMode.FREECELL -> "$solMoves MOVES"
                GameMode.MEMORY -> "$memMoves MOVES"
                GameMode.PYRAMID, GameMode.TRIPEAKS, GameMode.GOLF -> "SOLO"
                else -> null
            }
            val seatAvatarSize = when {
                gameMode.category != GameCategory.CASINO -> if (isLandscape) 66.dp else 74.dp
                isLandscape -> 72.dp
                else -> 84.dp
            }
            PlayerTableSeat(
                avatar = playerAvatar,
                playerName = saveState.playerName,
                mood = playerMood,
                isTurn = isMyCasinoTurn,
                subTag = soloSubTag,
                speech = playerSpeech,
                avatarSize = seatAvatarSize,
                modifier = Modifier.cardFlightAnchor("seat_0").tableJuiceAnchor(juice, "seat_0")
            )
        },
        bottomDockContent = {
            when (gameMode) {
                GameMode.BLACKJACK -> {
                    CasinoConsoleBar(
                        bankrollText = "₹${formatCasinoChips(chips)}",
                        stakeText = "Bet ₹$bjStake",
                        statusLabel = "Last Hand",
                        statusValue = casinoLastDelta
                    )
                }
                GameMode.BACCARAT -> {
                    CasinoConsoleBar(
                        bankrollText = "₹${formatCasinoChips(chips)}",
                        stakeText = "${bacSide.substringBefore(" ")} ₹$bacStake",
                        statusLabel = "Last Hand",
                        statusValue = casinoLastDelta
                    )
                }
                GameMode.SOLITAIRE, GameMode.SPIDER, GameMode.FREECELL -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF140C08).copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.38f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val performUndo = {
                            solDrag = null
                            when (gameMode) {
                                GameMode.SOLITAIRE -> {
                                    val prev = klUndo.lastOrNull()
                                    if (prev != null) {
                                        klRedo = (klRedo + KlSnapshot(klCols, klStock, klWaste, klFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                        klUndo = klUndo.dropLast(1)
                                        klCols = prev.cols; klStock = prev.stock; klWaste = prev.waste; klFoundations = prev.foundations
                                        solMoves += 1
                                        klAutoPaused = true; klAutoAligning = false
                                        klSel = null; banner = "Undid last move"
                                        CardSoundEngine.playCardUndo(saveState.soundEnabled)
                                    }
                                }
                                GameMode.SPIDER -> {
                                    val prev = spUndo.lastOrNull()
                                    if (prev != null) {
                                        spRedo = (spRedo + SpSnapshot(spCols, spStock, spCompleted)).takeLast(MAX_SOL_UNDO_STEPS)
                                        spUndo = spUndo.dropLast(1)
                                        spCols = prev.cols; spStock = prev.stock; spCompleted = prev.completed
                                        spFlipCardId = null; spDealWaveIds = emptyMap()
                                        solMoves += 1
                                        spAutoPaused = true; spAutoAligning = false
                                        spSel = null; banner = "Undid last move"
                                        CardSoundEngine.playCardUndo(saveState.soundEnabled)
                                    }
                                }
                                else -> {
                                    val prev = fcUndo.lastOrNull()
                                    if (prev != null) {
                                        fcRedo = (fcRedo + FcSnapshot(fcCols, fcCells, fcFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                        fcUndo = fcUndo.dropLast(1)
                                        fcCols = prev.cols; fcCells = prev.cells; fcFoundations = prev.foundations
                                        solMoves += 1
                                        fcAutoPaused = true; fcAutoAligning = false
                                        fcSel = null; banner = "Undid last move"
                                        CardSoundEngine.playCardUndo(saveState.soundEnabled)
                                    }
                                }
                            }
                            if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        val performRedo = {
                            solDrag = null
                            when (gameMode) {
                                GameMode.SOLITAIRE -> {
                                    val next = klRedo.lastOrNull()
                                    if (next != null) {
                                        klUndo = (klUndo + KlSnapshot(klCols, klStock, klWaste, klFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                        klRedo = klRedo.dropLast(1)
                                        klCols = next.cols; klStock = next.stock; klWaste = next.waste; klFoundations = next.foundations
                                        solMoves += 1
                                        klAutoPaused = false
                                        klSel = null; banner = "Redid move"
                                        CardSoundEngine.playCardUndo(saveState.soundEnabled)
                                    }
                                }
                                GameMode.SPIDER -> {
                                    val next = spRedo.lastOrNull()
                                    if (next != null) {
                                        spUndo = (spUndo + SpSnapshot(spCols, spStock, spCompleted)).takeLast(MAX_SOL_UNDO_STEPS)
                                        spRedo = spRedo.dropLast(1)
                                        spCols = next.cols; spStock = next.stock; spCompleted = next.completed
                                        spFlipCardId = null; spDealWaveIds = emptyMap()
                                        solMoves += 1
                                        spSel = null; banner = "Redid move"
                                        CardSoundEngine.playCardUndo(saveState.soundEnabled)
                                    }
                                }
                                else -> {
                                    val next = fcRedo.lastOrNull()
                                    if (next != null) {
                                        fcUndo = (fcUndo + FcSnapshot(fcCols, fcCells, fcFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                        fcRedo = fcRedo.dropLast(1)
                                        fcCols = next.cols; fcCells = next.cells; fcFoundations = next.foundations
                                        solMoves += 1
                                        fcAutoPaused = false
                                        fcSel = null; banner = "Redid move"
                                        CardSoundEngine.playCardUndo(saveState.soundEnabled)
                                    }
                                }
                            }
                            if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }

                        if (gameMode == GameMode.SPIDER) {
                            val dealsLeft = spStock.size / 10
                            val visibleLayers = dealsLeft.coerceAtMost(5)
                            val pulse = rememberInfiniteTransition(label = "spDeckPulse")
                            val glowAlpha by pulse.animateFloat(
                                initialValue = 0.35f,
                                targetValue = 0.90f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1100, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "spGlowAlpha"
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    SolitaireUndoRedoButtons(
                                        canUndo = spUndo.isNotEmpty(),
                                        canRedo = spRedo.isNotEmpty(),
                                        onUndo = performUndo,
                                        onRedo = performRedo
                                    )
                                    Text(
                                        text = when {
                                            spAutoAligning -> "Auto-aligning · $spCompleted/8 runs"
                                            dealsLeft > 0 -> "Moves $solMoves · $dealsLeft deal${if (dealsLeft == 1) "" else "s"} left"
                                            else -> "Moves $solMoves · $spCompleted/8 runs"
                                        },
                                        color = DeckColors.GoldAccent.copy(alpha = 0.88f),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }

                                if (dealsLeft > 0) {
                                    val stackW = 36.dp + ((visibleLayers - 1).coerceAtLeast(0) * 8).dp
                                    Box(
                                        modifier = Modifier
                                            .width(stackW + 8.dp)
                                            .height(54.dp)
                                            .onGloballyPositioned { coords ->
                                                if (coords.isAttached) spDeckCenter = coords.boundsInRoot().center
                                            }
                                            .clickable {
                                                spUndo = (spUndo + SpSnapshot(spCols, spStock, spCompleted)).takeLast(MAX_SOL_UNDO_STEPS)
                                                spRedo = emptyList()
                                                solMoves += 1
                                                solDrag = null
                                                spSel = null
                                                val row = spStock.take(10)
                                                spStock = spStock.drop(10)
                                                spDealWaveIds = spCols.mapIndexed { idx, col -> "$idx:${col.size}" to idx }.toMap()
                                                spDealWaveEpoch += 1
                                                spFlipCardId = null
                                                spCols = spCols.mapIndexed { idx, col -> col + KlondikeItem(row[idx], true) }
                                                banner = "Dealt 10 new cards"
                                                repeat(10) { i -> CardSoundEngine.playCardDeal(saveState.soundEnabled, i) }
                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                    ) {
                                        for (i in 0 until visibleLayers) {
                                            Box(
                                                modifier = Modifier
                                                    .offset(x = (i * 8).dp, y = 2.dp)
                                                    .border(
                                                        if (i == visibleLayers - 1) 1.5.dp else 0.8.dp,
                                                        DeckColors.GoldAccent.copy(alpha = if (i == visibleLayers - 1) glowAlpha else 0.35f),
                                                        RoundedCornerShape(6.dp)
                                                    )
                                            ) {
                                                FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = 34.dp)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = DeckColors.GoldAccent,
                                            border = BorderStroke(1.dp, Color(0xFF1A1205)),
                                            modifier = Modifier.align(Alignment.BottomEnd)
                                        ) {
                                            Text(
                                                text = "+$dealsLeft",
                                                color = DeckColors.InkDark,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color.Black.copy(alpha = 0.25f),
                                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.28f)),
                                        modifier = Modifier.size(38.dp, 50.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("0", color = Color.White.copy(alpha = 0.35f), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            val dockText = when (gameMode) {
                                GameMode.SOLITAIRE -> if (klAutoAligning) "Auto-aligning · ${klFoundations.sumOf { it.size }}/52" else "Moves $solMoves · Found ${klFoundations.sumOf { it.size }}/52 · Stock ${klStock.size}"
                                else -> if (fcAutoAligning) "Auto-aligning · ${fcFoundations.sumOf { it.size }}/52" else "Moves $solMoves · Found ${fcFoundations.sumOf { it.size }}/52 · Free ${fcCells.count { it == null }}"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SuitRichText(
                                    text = dockText,
                                    color = DeckColors.GoldAccent,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                SolitaireUndoRedoButtons(
                                    canUndo = if (gameMode == GameMode.SOLITAIRE) klUndo.isNotEmpty() else fcUndo.isNotEmpty(),
                                    canRedo = if (gameMode == GameMode.SOLITAIRE) klRedo.isNotEmpty() else fcRedo.isNotEmpty(),
                                    onUndo = performUndo,
                                    onRedo = performRedo
                                )
                            }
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .tableJuiceAnchor(juice, "arena")
                .tableJuiceShake(juice)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) solBoardOrigin = coords.positionInRoot()
                },
            contentAlignment = Alignment.Center
        ) {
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
                                        var guard = 0
                                        while (next in tpPacked && guard < effectivePlayers) {
                                            next = (next + 1) % effectivePlayers
                                            guard++
                                        }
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
                                        val won = winner.first == 0
                                        val isBigTp = winner.second.tier >= 3 || tpPot >= 400
                                        juice.trigger(
                                            ribbon = if (won) "${winner.second.label.uppercase()}!" else winner.second.label.uppercase(),
                                            badge = "SHOWDOWN",
                                            actor = seatLabel(winner.first).substringBefore(" ").uppercase(),
                                            points = tpPot,
                                            accent = if (won) DeckColors.GoldAccent else DeckColors.RoseLoss,
                                            isPlayer = won,
                                            tier = when {
                                                isBigTp && won -> JuiceTier.SLAM
                                                won -> JuiceTier.HEAVY
                                                else -> JuiceTier.MEDIUM
                                            },
                                            fromKey = "arena",
                                            toKey = "seat_${winner.first}",
                                            soundEnabled = saveState.soundEnabled,
                                            pillTextOverride = if (won) "+₹$tpPot" else "POT ₹$tpPot"
                                        )
                                        finishMatch(
                                            won,
                                            "Showdown (${tpVariant.label}): ${seatLabel(winner.first)} won ₹$tpPot with ${winner.second.label}!",
                                            showdown = show,
                                            playOutcomeSound = false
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
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp)
                        ) {
                            if (isLandscape) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FeltHandLabel(
                                            title = "Dealer",
                                            rankTag = when {
                                                bjPhase == "bet" -> null
                                                bjPhase == "play" -> "?"
                                                else -> "$dTotBj"
                                            },
                                            accent = Color(0xFFE7E2D5)
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .cardFlightAnchor("bj_dealer")
                                                .then(if (bjPhase != "bet") Modifier.feltCardContactShadow() else Modifier)
                                        ) {
                                            if (bjPhase == "bet") {
                                                repeat(2) { FeltCardSlotPlaceholder(cardWidth = bjCardW) }
                                            } else {
                                                bjDealer.forEachIndexed { idx, c ->
                                                    FlipRevealCard(
                                                        card = c,
                                                        faceUp = !(bjPhase == "play" && idx == 1),
                                                        cardBack = saveState.cardBack,
                                                        cardWidth = bjCardW,
                                                        entryOffsetY = -20f,
                                                        cardKey = "bjd_${dealEpoch}_${idx}_${c.id}"
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FeltHandLabel(
                                            title = "Your Hand",
                                            rankTag = if (bjPhase == "bet") null else "$pTot",
                                            accent = DeckColors.GoldAccent
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .cardFlightAnchor("bj_player")
                                                .then(if (bjPhase != "bet") Modifier.feltCardContactShadow() else Modifier)
                                        ) {
                                            if (bjPhase == "bet") {
                                                repeat(2) { FeltCardSlotPlaceholder(cardWidth = bjCardW) }
                                            } else {
                                                bjPlayer.forEachIndexed { idx, c ->
                                                    FlipRevealCard(
                                                        card = c,
                                                        faceUp = true,
                                                        cardBack = saveState.cardBack,
                                                        cardWidth = bjCardW,
                                                        isPlayable = bjPhase == "play",
                                                        entryOffsetY = -20f,
                                                        cardKey = "bjp_${dealEpoch}_${idx}_${c.id}"
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                FlashResultSlot(result = casinoFlashResult, slotHeight = 32.dp, compact = true)
                            } else {
                                // 1. Dealer Hand
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltHandLabel(
                                        title = "Dealer",
                                        rankTag = when {
                                            bjPhase == "bet" -> null
                                            bjPhase == "play" -> "?"
                                            else -> "$dTotBj"
                                        },
                                        accent = Color(0xFFE7E2D5)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        modifier = Modifier
                                            .cardFlightAnchor("bj_dealer")
                                            .then(if (bjPhase != "bet") Modifier.feltCardContactShadow() else Modifier)
                                            .graphicsLayer {
                                                cameraDistance = 12f * density
                                                rotationX = 16f
                                            }
                                    ) {
                                        if (bjPhase == "bet") {
                                            repeat(2) { FeltCardSlotPlaceholder(cardWidth = bjCardW) }
                                        } else {
                                            bjDealer.forEachIndexed { idx, c ->
                                                FlipRevealCard(
                                                    card = c,
                                                    faceUp = !(bjPhase == "play" && idx == 1),
                                                    cardBack = saveState.cardBack,
                                                    cardWidth = bjCardW,
                                                    entryOffsetY = -24f,
                                                    cardKey = "bjd_${dealEpoch}_${idx}_${c.id}"
                                                )
                                            }
                                        }
                                    }
                                }
                                // 2. Fixed-height in-felt crest banner
                                FlashResultSlot(result = casinoFlashResult, slotHeight = 52.dp)
                                // 3. Your Hand
                                val pCardW = bjCardW + 4.dp
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltHandLabel(
                                        title = "Your Hand",
                                        rankTag = if (bjPhase == "bet") null else "$pTot",
                                        accent = DeckColors.GoldAccent
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.cardFlightAnchor("bj_player")) {
                                        if (bjPhase == "bet") {
                                            repeat(2) { FeltCardSlotPlaceholder(cardWidth = pCardW) }
                                        } else {
                                            bjPlayer.forEachIndexed { idx, c ->
                                                FlipRevealCard(
                                                    card = c,
                                                    faceUp = true,
                                                    cardBack = saveState.cardBack,
                                                    cardWidth = pCardW,
                                                    isPlayable = bjPhase == "play",
                                                    entryOffsetY = -28f,
                                                    cardKey = "bjp_${dealEpoch}_${idx}_${c.id}"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            // 4. Stake / Controls anchored near thumb
                            if (bjPhase == "bet") {
                                val bjChipsRow: @Composable () -> Unit = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        listOf(50, 100, 250).forEach { st ->
                                            ClayPokerChipButton(
                                                amount = st,
                                                selected = bjStake == st,
                                                compact = isLandscape,
                                                onClick = {
                                                    bjStake = st
                                                    CardSoundEngine.playChipClick(saveState.soundEnabled)
                                                }
                                            )
                                        }
                                    }
                                }
                                val bjDealBtn: @Composable () -> Unit = {
                                    CasinoActionButton(
                                        label = "Deal (₹$bjStake)",
                                        style = CasinoButtonStyle.GOLD,
                                        height = if (isLandscape) 34.dp else 36.dp,
                                        onClick = {
                                            CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            dealBlackjack()
                                        }
                                    )
                                }
                                if (isLandscape) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                        bjChipsRow()
                                        bjDealBtn()
                                    }
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        FeltHandLabel(title = "Select Stake", accent = DeckColors.GoldAccent)
                                        bjChipsRow()
                                    }
                                    bjDealBtn()
                                }
                            } else if (bjPhase == "play") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    CasinoActionButton(label = "Hit", style = CasinoButtonStyle.EMERALD, height = 36.dp, onClick = { hitBlackjack() })
                                    CasinoActionButton(label = "Stand", style = CasinoButtonStyle.GOLD, height = 36.dp, onClick = { standBlackjack() })
                                    if (bjPlayer.size == 2) {
                                        CasinoActionButton(label = "Double", style = CasinoButtonStyle.DARK, height = 36.dp, onClick = { doubleBlackjack() })
                                    }
                                }
                            } else {
                                CasinoActionButton(
                                    label = "New Hand",
                                    style = CasinoButtonStyle.GOLD,
                                    height = 36.dp,
                                    onClick = {
                                        dealEpoch += 1
                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                    }
                                )
                            }
                        }
                    }

                    GameMode.BACCARAT -> {
                        val bacCardW = if (isLandscape) 44.dp else 56.dp
                        val bacPV = if (bacPlayer.isNotEmpty()) CasinoSolitaireEngine.baccaratValue(bacPlayer) else null
                        val bacBV = if (bacBanker.isNotEmpty()) CasinoSolitaireEngine.baccaratValue(bacBanker) else null
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(if (isLandscape) 6.dp else 8.dp)
                        ) {
                            // 1. Banker Hand (top) & Player Hand (right/beside) with grounded contact shadows
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltHandLabel(
                                        title = if (bacSide == "PLAYER") "Player ★" else "Player",
                                        rankTag = bacPV?.toString(),
                                        accent = if (bacSide == "PLAYER") DeckColors.GoldAccent else Color(0xFF93C5FD)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = if (bacPlayer.isNotEmpty() && !isLandscape) Modifier.feltCardContactShadow() else Modifier
                                    ) {
                                        if (bacPlayer.isEmpty()) {
                                            repeat(2) { FeltCardSlotPlaceholder(cardWidth = bacCardW) }
                                        } else {
                                            bacPlayer.forEach { OriginalPlayingCardView(it, false, true, cardWidth = bacCardW) }
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltHandLabel(
                                        title = if (bacSide == "BANKER") "Banker ★" else "Banker",
                                        rankTag = bacBV?.toString(),
                                        accent = if (bacSide == "BANKER") DeckColors.GoldAccent else Color(0xFFFCA5A5)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .cardFlightAnchor("center")
                                            .then(if (bacBanker.isNotEmpty() && !isLandscape) Modifier.feltCardContactShadow() else Modifier)
                                            .then(
                                                if (!isLandscape && bacBanker.isNotEmpty()) Modifier.graphicsLayer {
                                                    cameraDistance = 12f * density
                                                    rotationX = 14f
                                                } else Modifier
                                            )
                                    ) {
                                        if (bacBanker.isEmpty()) {
                                            repeat(2) { FeltCardSlotPlaceholder(cardWidth = bacCardW) }
                                        } else {
                                            bacBanker.forEachIndexed { idx, c ->
                                                FlipRevealCard(card = c, faceUp = true, cardBack = saveState.cardBack, cardWidth = bacCardW, entryOffsetY = -22f, cardKey = "bacb_${bacPV}_${bacBV}_${idx}_${c.id}")
                                            }
                                        }
                                    }
                                }
                            }
                            // 2. Fixed-height in-felt crest banner
                            FlashResultSlot(
                                result = casinoFlashResult,
                                slotHeight = if (isLandscape) 32.dp else 52.dp,
                                compact = isLandscape
                            )
                            // 3. Stake chips + side selector + Deal (single compact row in landscape)
                            val bacChipsRow: @Composable () -> Unit = {
                                Row(horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf(50, 100, 250).forEach { st ->
                                        ClayPokerChipButton(
                                            amount = st,
                                            selected = bacStake == st,
                                            compact = isLandscape,
                                            onClick = {
                                                bacStake = st
                                                CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            }
                                        )
                                    }
                                }
                            }
                            val bacSideRow: @Composable () -> Unit = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    listOf("PLAYER" to "Player", "BANKER" to "Banker", "TIE (8:1)" to "Tie 8:1").forEach { (key, lbl) ->
                                        CasinoActionButton(
                                            label = lbl,
                                            style = if (bacSide == key) CasinoButtonStyle.GOLD else CasinoButtonStyle.DARK,
                                            height = 34.dp,
                                            onClick = {
                                                bacSide = key
                                                CardSoundEngine.playChipClick(saveState.soundEnabled)
                                            }
                                        )
                                    }
                                }
                            }
                            val bacDealBtn: @Composable () -> Unit = {
                                CasinoActionButton(
                                    label = "Deal (₹$bacStake)",
                                    style = CasinoButtonStyle.EMERALD,
                                    height = if (isLandscape) 34.dp else 36.dp,
                                    onClick = { dealBaccarat() }
                                )
                            }
                            if (isLandscape) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    bacChipsRow()
                                    bacSideRow()
                                    bacDealBtn()
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    FeltHandLabel(title = "Select Stake", accent = DeckColors.GoldAccent)
                                    bacChipsRow()
                                }
                                bacSideRow()
                                bacDealBtn()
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
                                    val payout = mult * 100
                                    if (mult > 0) {
                                        chips += payout
                                        juice.trigger(
                                            ribbon = "${label.uppercase()}!",
                                            badge = "${mult}× PAYOUT",
                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                            points = payout,
                                            accent = DeckColors.GoldAccent,
                                            isPlayer = true,
                                            tier = when {
                                                mult >= 6 -> JuiceTier.SLAM
                                                mult >= 2 -> JuiceTier.HEAVY
                                                else -> JuiceTier.MEDIUM
                                            },
                                            fromKey = "arena",
                                            toKey = "seat_0",
                                            soundEnabled = saveState.soundEnabled,
                                            pillTextOverride = "+₹$payout"
                                        )
                                    }
                                    finishMatch(
                                        mult > 0,
                                        "$label! Payout ${mult}x ($payout chips)",
                                        playOutcomeSound = mult == 0
                                    )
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
                                        juice.trigger(
                                            ribbon = "HIGHER!",
                                            badge = "STREAK $hlStreak",
                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                            points = hlBank,
                                            accent = DeckColors.EmeraldHighlight,
                                            isPlayer = true,
                                            tier = if (hlStreak >= 3) JuiceTier.MEDIUM else JuiceTier.LIGHT,
                                            fromKey = "arena",
                                            toKey = "seat_0",
                                            soundEnabled = saveState.soundEnabled,
                                            pillTextOverride = "₹$hlBank"
                                        )
                                    } else {
                                        juice.trigger(
                                            ribbon = "STREAK OVER",
                                            badge = "${nxt.rank.label}${nxt.suit.symbol}",
                                            actor = "HOUSE",
                                            points = hlBank,
                                            accent = DeckColors.RoseLoss,
                                            isPlayer = false,
                                            tier = if (hlStreak >= 2) JuiceTier.MEDIUM else JuiceTier.LIGHT,
                                            fromKey = "arena",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                        finishMatch(false, "Streak ended on ${nxt.rank.label}${nxt.suit.symbol}!", playOutcomeSound = false)
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.EmeraldHighlight)) { Text("Higher / =", fontWeight = FontWeight.Bold) }

                                Button(onClick = {
                                    val nxt = deck[(hlIdx + 1) % deck.size]
                                    hlIdx += 1
                                    if (nxt.rank.power <= cur.rank.power) {
                                        hlStreak += 1; hlBank *= 2; banner = "Correct! ${nxt.rank.label}${nxt.suit.symbol} is Lower/Equal!"
                                        juice.trigger(
                                            ribbon = "LOWER!",
                                            badge = "STREAK $hlStreak",
                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                            points = hlBank,
                                            accent = DeckColors.EmeraldHighlight,
                                            isPlayer = true,
                                            tier = if (hlStreak >= 3) JuiceTier.MEDIUM else JuiceTier.LIGHT,
                                            fromKey = "arena",
                                            toKey = "seat_0",
                                            soundEnabled = saveState.soundEnabled,
                                            pillTextOverride = "₹$hlBank"
                                        )
                                    } else {
                                        juice.trigger(
                                            ribbon = "STREAK OVER",
                                            badge = "${nxt.rank.label}${nxt.suit.symbol}",
                                            actor = "HOUSE",
                                            points = hlBank,
                                            accent = DeckColors.RoseLoss,
                                            isPlayer = false,
                                            tier = if (hlStreak >= 2) JuiceTier.MEDIUM else JuiceTier.LIGHT,
                                            fromKey = "arena",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                        finishMatch(false, "Streak ended on ${nxt.rank.label}${nxt.suit.symbol}!", playOutcomeSound = false)
                                    }
                                }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))) { Text("Lower / =", fontWeight = FontWeight.Bold) }

                                if (hlStreak > 0) {
                                    Button(onClick = {
                                        chips += hlBank
                                        juice.trigger(
                                            ribbon = "CASHED OUT!",
                                            badge = "$hlStreak IN A ROW",
                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                            points = hlBank,
                                            accent = DeckColors.GoldAccent,
                                            isPlayer = true,
                                            tier = if (hlStreak >= 3) JuiceTier.SLAM else JuiceTier.HEAVY,
                                            fromKey = "arena",
                                            toKey = "seat_0",
                                            soundEnabled = saveState.soundEnabled,
                                            pillTextOverride = "+₹$hlBank"
                                        )
                                        finishMatch(true, "Cashed out ₹$hlBank after $hlStreak correct guesses!", playOutcomeSound = false)
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) { Text("Cash Out", color = DeckColors.InkDark, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }

                    GameMode.SOLITAIRE -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val topW = ((maxWidth - 40.dp) / 7f).coerceIn(36.dp, 54.dp)
                            val topH = topW * 1.46f
                            val colW = ((maxWidth - 24.dp) / 7f).coerceIn(38.dp, 58.dp)
                            val cardH = colW * 1.46f
                            val faceDownStep = (colW * 0.24f).coerceIn(9.dp, 14.dp)
                            val faceUpStep = (colW * 0.44f).coerceIn(17.dp, 26.dp)
                            val colMinH = (maxHeight - topH - 36.dp).coerceAtLeast(cardH + 24.dp)
                            val snapPx = with(solDensity) { (colW * 0.85f).toPx() }

                            fun klCardsFor(kind: String, pile: Int, cardIdx: Int): List<PlayingCard> = when (kind) {
                                "waste" -> klWaste.lastOrNull()?.let { listOf(it) } ?: emptyList()
                                "col" -> {
                                    val c = klCols.getOrNull(pile) ?: return emptyList()
                                    if (cardIdx !in c.indices || !c[cardIdx].faceUp) emptyList()
                                    else c.drop(cardIdx).map { it.card }
                                }
                                else -> emptyList()
                            }

                            fun klCanDrop(src: SolSel, target: String): Boolean {
                                val moving = klCardsFor(src.kind, src.pile, src.cardIdx)
                                if (moving.isEmpty()) return false
                                return when {
                                    target.startsWith("found:") -> {
                                        if (moving.size != 1) return false
                                        val fIdx = target.substringAfter(":").toIntOrNull() ?: return false
                                        val fPile = klFoundations.getOrNull(fIdx) ?: return false
                                        CasinoSolitaireEngine.canMoveToFoundation(moving.first(), fPile.lastOrNull())
                                    }
                                    target.startsWith("col:") -> {
                                        val cIdx = target.substringAfter(":").toIntOrNull() ?: return false
                                        if (src.kind == "col" && src.pile == cIdx) return false
                                        val destCol = klCols.getOrNull(cIdx) ?: return false
                                        CasinoSolitaireEngine.canMoveKlondikeToCol(moving.first(), destCol.lastOrNull()?.card)
                                    }
                                    else -> false
                                }
                            }

                            fun klExecuteMove(src: SolSel, target: String): Boolean {
                                if (!klCanDrop(src, target)) return false
                                klUndo = (klUndo + KlSnapshot(klCols, klStock, klWaste, klFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                klRedo = emptyList()
                                klAutoPaused = false
                                klNoProgressRecycles = 0
                                solMoves += 1
                                val moving = klCardsFor(src.kind, src.pile, src.cardIdx)
                                fun trimSource() {
                                    if (src.kind == "waste") {
                                        klWaste = klWaste.dropLast(1)
                                    } else {
                                        klCols = klCols.mapIndexed { ci, col ->
                                            if (ci != src.pile) col else col.dropLast(moving.size).let { rem ->
                                                if (rem.isNotEmpty() && !rem.last().faceUp) rem.dropLast(1) + rem.last().copy(faceUp = true) else rem
                                            }
                                        }
                                    }
                                }
                                if (target.startsWith("found:")) {
                                    val fIdx = target.substringAfter(":").toInt()
                                    val card = moving.first()
                                    trimSource()
                                    klFoundations = klFoundations.mapIndexed { i, p -> if (i == fIdx) p + card else p }
                                    banner = "Moved ${card.rank.label}${card.suit.symbol} to Foundation!"
                                    if (klFoundations.sumOf { it.size } == 52) {
                                        juice.trigger(
                                            ribbon = "SOLITAIRE WIN!",
                                            badge = "$solMoves MOVES",
                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                            points = 52,
                                            accent = DeckColors.GoldAccent,
                                            isPlayer = true,
                                            tier = JuiceTier.SLAM,
                                            fromKey = "arena",
                                            toKey = "seat_0",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                        finishMatch(true, "Completed Klondike Solitaire!", playOutcomeSound = false)
                                    }
                                } else if (target.startsWith("col:")) {
                                    val cIdx = target.substringAfter(":").toInt()
                                    val movedItems = moving.map { KlondikeItem(it, true) }
                                    if (src.kind == "waste") {
                                        klWaste = klWaste.dropLast(1)
                                        klCols = klCols.mapIndexed { ci, cc -> if (ci == cIdx) cc + movedItems else cc }
                                    } else {
                                        klCols = klCols.mapIndexed { ci, cc ->
                                            when (ci) {
                                                src.pile -> cc.dropLast(moving.size).let { rem ->
                                                    if (rem.isNotEmpty() && !rem.last().faceUp) rem.dropLast(1) + rem.last().copy(faceUp = true) else rem
                                                }
                                                cIdx -> cc + movedItems
                                                else -> cc
                                            }
                                        }
                                    }
                                    val lead = moving.first()
                                    banner = if (moving.size == 1) "Moved ${lead.rank.label}${lead.suit.symbol}" else "Moved ${moving.size} cards from ${lead.rank.label}${lead.suit.symbol}"
                                }
                                klSel = null
                                CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                return true
                            }

                            fun klSmartAutoMove(src: SolSel): Boolean {
                                val moving = klCardsFor(src.kind, src.pile, src.cardIdx)
                                val lead = moving.firstOrNull() ?: return false
                                if (moving.size == 1) {
                                    // Prefer matching-suit foundation first, then any legal foundation
                                    val prefIdx = Suit.entries.indexOf(lead.suit)
                                    val order = (listOf(prefIdx) + (0..3)).distinct()
                                    for (fIdx in order) {
                                        if (klExecuteMove(src, "found:$fIdx")) return true
                                    }
                                }
                                for (cIdx in klCols.indices) {
                                    if (klCols[cIdx].isNotEmpty() && klExecuteMove(src, "col:$cIdx")) return true
                                }
                                val avoidKingShuffle = src.kind == "col" && src.cardIdx == 0 && lead.rank == Rank.KING
                                if (!avoidKingShuffle) {
                                    for (cIdx in klCols.indices) {
                                        if (klCols[cIdx].isEmpty() && klExecuteMove(src, "col:$cIdx")) return true
                                    }
                                }
                                return false
                            }

                            fun klTapCard(kind: String, pile: Int, cardIdx: Int) {
                                val tapped = SolSel(kind, pile, cardIdx)
                                val prev = klSel
                                val lead = klCardsFor(kind, pile, cardIdx).firstOrNull() ?: return
                                val label = "${lead.rank.label}${lead.suit.symbol}"
                                if (prev == null) {
                                    klSel = tapped
                                    banner = "Selected $label · Tap destination, drag, or tap again"
                                } else if (prev == tapped) {
                                    if (!klSmartAutoMove(prev)) {
                                        klSel = null
                                        banner = "No valid move for $label · Tap Stock (${klStock.size})"
                                    }
                                } else if (kind == "col" && klExecuteMove(prev, "col:$pile")) {
                                    // moved onto tapped column
                                } else {
                                    klSel = tapped
                                    banner = "Selected $label · Drag or tap a glowing spot"
                                }
                            }

                            val activeDrag = solDrag
                            val activeSrc = activeDrag?.let { SolSel(it.kind, it.pile, it.cardIdx) } ?: klSel
                            val hoveredTarget = activeDrag?.let {
                                findBestDropTarget(it.center, solDropBounds, { t -> klCanDrop(SolSel(it.kind, it.pile, it.cardIdx), t) }, snapPx)
                            }

                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.clickable {
                                                solDrag = null
                                                if (klStock.isNotEmpty()) {
                                                    klUndo = (klUndo + KlSnapshot(klCols, klStock, klWaste, klFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                                    klRedo = emptyList()
                                                    solMoves += 1
                                                    val drawn = klStock.first()
                                                    klWaste = klWaste + drawn
                                                    klStock = klStock.drop(1)
                                                    banner = "Drew ${drawn.rank.label}${drawn.suit.symbol}"
                                                } else if (klWaste.isNotEmpty()) {
                                                    klUndo = (klUndo + KlSnapshot(klCols, klStock, klWaste, klFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                                    klRedo = emptyList()
                                                    solMoves += 1
                                                    klStock = klWaste
                                                    klWaste = emptyList()
                                                    klNoProgressRecycles += 1
                                                    banner = if (klNoProgressRecycles >= 2) {
                                                        "No progress after 2 stock cycles — Game Over!"
                                                    } else {
                                                        "Recycled Waste back into Stock"
                                                    }
                                                } else {
                                                    banner = "Stock is empty"
                                                }
                                                klSel = null
                                                CardSoundEngine.playCardDeal(saveState.soundEnabled, 0)
                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        ) {
                                            if (klStock.isNotEmpty()) {
                                                FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = topW)
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(7.dp),
                                                    color = Color.Black.copy(alpha = 0.28f),
                                                    border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = if (klWaste.isNotEmpty()) 0.7f else 0.25f)),
                                                    modifier = Modifier.size(topW, topH)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            if (klWaste.isNotEmpty()) "↻" else "—",
                                                            color = DeckColors.GoldAccent.copy(alpha = if (klWaste.isNotEmpty()) 0.95f else 0.4f),
                                                            fontSize = 18.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                            Text("Stock (${klStock.size})", color = DeckColors.GoldAccent, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        val wasteTop = klWaste.lastOrNull()
                                        val wasteSel = klSel?.kind == "waste"
                                        val wasteDragging = activeDrag?.kind == "waste"
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            if (wasteTop != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .onGloballyPositioned { c ->
                                                            if (c.isAttached) solSourceBounds["kl_waste"] = c.boundsInRoot()
                                                        }
                                                        .graphicsLayer {
                                                            alpha = if (wasteDragging) 0.22f else 1f
                                                            translationY = if (wasteSel) -6f else 0f
                                                            val sc = if (wasteSel) 1.04f else 1f
                                                            scaleX = sc; scaleY = sc
                                                        }
                                                        .then(
                                                            if (wasteSel) Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(9.dp))
                                                            else Modifier
                                                        )
                                                        .solitaireDragOrTap(
                                                            key = "kl_waste_${wasteTop.id}_${klWaste.size}",
                                                            enabled = true,
                                                            kind = "waste",
                                                            pile = 0,
                                                            cardIdx = 0,
                                                            cardWidth = topW,
                                                            cardsProvider = { klWaste.lastOrNull()?.let { listOf(it) } ?: emptyList() },
                                                            sourceRectProvider = { solSourceBounds["kl_waste"] },
                                                            onDragStart = {
                                                                klSel = SolSel("waste", 0, 0)
                                                                solDrag = it
                                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            },
                                                            onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                            onDragEnd = { sess ->
                                                                val src = SolSel("waste", 0, 0)
                                                                val target = findBestDropTarget(sess.center, solDropBounds, { t -> klCanDrop(src, t) }, snapPx)
                                                                solDrag = null
                                                                if (target != null) {
                                                                    klExecuteMove(src, target)
                                                                } else {
                                                                    val c = sess.cards.firstOrNull()
                                                                    banner = if (c != null) "Can't place ${c.rank.label}${c.suit.symbol} there · Tap a glowing spot or Stock" else banner
                                                                    klSel = null
                                                                }
                                                            },
                                                            onDragCancel = { solDrag = null },
                                                            onTap = { klTapCard("waste", 0, 0) }
                                                        )
                                                ) {
                                                    OriginalPlayingCardView(wasteTop, true, true, cardWidth = topW)
                                                }
                                            } else {
                                                Surface(
                                                    shape = RoundedCornerShape(7.dp),
                                                    color = Color.Black.copy(alpha = 0.22f),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                                    modifier = Modifier.size(topW, topH)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text("EMPTY", color = Color.White.copy(alpha = 0.35f), fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            Text("Waste", color = Color.White.copy(alpha = 0.85f), fontSize = 8.5.sp)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        klFoundations.forEachIndexed { fIdx, fPile ->
                                            val tag = "found:$fIdx"
                                            val isHover = hoveredTarget == tag
                                            val isLegal = activeSrc != null && klCanDrop(activeSrc, tag)
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = when {
                                                    isHover -> DeckColors.GoldAccent.copy(alpha = 0.32f)
                                                    isLegal -> DeckColors.EmeraldHighlight.copy(alpha = 0.26f)
                                                    else -> Color.Black.copy(alpha = 0.36f)
                                                },
                                                border = BorderStroke(
                                                    if (isHover) 2.2.dp else if (isLegal) 1.8.dp else 1.dp,
                                                    when {
                                                        isHover -> DeckColors.GoldAccent
                                                        isLegal -> DeckColors.EmeraldHighlight
                                                        else -> DeckColors.GoldAccent.copy(alpha = 0.55f)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .onGloballyPositioned { c ->
                                                        if (c.isAttached) solDropBounds[tag] = c.boundsInRoot()
                                                    }
                                                    .clickable {
                                                        val sel = klSel ?: return@clickable
                                                        if (!klExecuteMove(sel, tag)) {
                                                            banner = "Foundations build A → K by same suit!"
                                                        }
                                                    }
                                            ) {
                                                Box(modifier = Modifier.size(topW, topH), contentAlignment = Alignment.Center) {
                                                    fPile.lastOrNull()?.let { OriginalPlayingCardView(it, false, true, cardWidth = topW) }
                                                        ?: Text("A${Suit.entries[fIdx].symbol}", color = DeckColors.GoldAccent.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, fontSize = 10.sp)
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
                                        val tag = "col:$cIdx"
                                        val isHover = hoveredTarget == tag
                                        val isLegal = activeSrc != null && klCanDrop(activeSrc, tag)
                                        val yOffsets = remember(col, faceDownStep, faceUpStep) {
                                            var cur = 0.dp
                                            col.map { item ->
                                                val y = cur
                                                cur += if (item.faceUp) faceUpStep else faceDownStep
                                                y
                                            }
                                        }
                                        val totalColH = if (col.isEmpty()) colMinH else maxOf(colMinH, yOffsets.last() + cardH + 24.dp)
                                        Box(
                                            modifier = Modifier
                                                .width(colW)
                                                .height(totalColH)
                                                .onGloballyPositioned { c ->
                                                    if (c.isAttached) solDropBounds[tag] = c.boundsInRoot()
                                                }
                                                .clickable {
                                                    val sel = klSel
                                                    if (sel != null) {
                                                        if (!klExecuteMove(sel, tag)) {
                                                            if (col.isNotEmpty() && col.last().faceUp) {
                                                                klTapCard("col", cIdx, col.lastIndex)
                                                            } else {
                                                                banner = if (col.isEmpty()) "Only a King can go in an empty column!" else "Needs alternating color & 1 lower rank!"
                                                                klSel = null
                                                            }
                                                        }
                                                    } else if (col.isNotEmpty() && col.last().faceUp) {
                                                        klTapCard("col", cIdx, col.lastIndex)
                                                    }
                                                }
                                        ) {
                                            if (col.isEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(7.dp),
                                                    color = when {
                                                        isHover -> DeckColors.GoldAccent.copy(alpha = 0.30f)
                                                        isLegal -> DeckColors.EmeraldHighlight.copy(alpha = 0.25f)
                                                        else -> Color.Black.copy(alpha = 0.22f)
                                                    },
                                                    border = BorderStroke(
                                                        if (isHover) 2.2.dp else if (isLegal) 1.8.dp else 1.dp,
                                                        when {
                                                            isHover -> DeckColors.GoldAccent
                                                            isLegal -> DeckColors.EmeraldHighlight
                                                            else -> Color.White.copy(alpha = 0.22f)
                                                        }
                                                    ),
                                                    modifier = Modifier.size(colW, cardH)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text("K", color = Color.White.copy(alpha = 0.45f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            col.forEachIndexed { rIdx, item ->
                                                val yPos = yOffsets[rIdx]
                                                val isSelCard = klSel?.kind == "col" && klSel?.pile == cIdx && rIdx >= (klSel?.cardIdx ?: Int.MAX_VALUE)
                                                val isDraggedCard = activeDrag?.kind == "col" && activeDrag.pile == cIdx && rIdx >= activeDrag.cardIdx
                                                val isBottomTarget = rIdx == col.lastIndex && (isHover || isLegal)
                                                val srcKey = "kl_${cIdx}_${rIdx}"
                                                Box(
                                                    modifier = Modifier
                                                        .offset(y = yPos)
                                                        .onGloballyPositioned { c ->
                                                            if (c.isAttached && item.faceUp) solSourceBounds[srcKey] = c.boundsInRoot()
                                                        }
                                                        .graphicsLayer {
                                                            alpha = if (isDraggedCard) 0.18f else 1f
                                                            translationY = if (isSelCard) -5f else 0f
                                                        }
                                                        .then(
                                                            when {
                                                                isSelCard -> Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp))
                                                                isBottomTarget && isHover -> Modifier.border(2.4.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp))
                                                                isBottomTarget && isLegal -> Modifier.border(2.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                                                                else -> Modifier
                                                            }
                                                        )
                                                        .then(
                                                            if (item.faceUp) {
                                                                Modifier.solitaireDragOrTap(
                                                                    key = "kl_${cIdx}_${rIdx}_${item.card.id}",
                                                                    enabled = true,
                                                                    kind = "col",
                                                                    pile = cIdx,
                                                                    cardIdx = rIdx,
                                                                    cardWidth = colW,
                                                                    cardsProvider = { klCardsFor("col", cIdx, rIdx) },
                                                                    sourceRectProvider = { solSourceBounds[srcKey] },
                                                                    onDragStart = {
                                                                        klSel = SolSel("col", cIdx, rIdx)
                                                                        solDrag = it
                                                                        if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    },
                                                                    onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                                    onDragEnd = { sess ->
                                                                        val src = SolSel("col", cIdx, rIdx)
                                                                        val target = findBestDropTarget(sess.center, solDropBounds, { t -> klCanDrop(src, t) }, snapPx)
                                                                        solDrag = null
                                                                        if (target != null) {
                                                                            klExecuteMove(src, target)
                                                                        } else {
                                                                            val c = sess.cards.firstOrNull()
                                                                            banner = if (c != null) "Can't drop ${c.rank.label}${c.suit.symbol} there · Needs opposite color & 1 lower" else banner
                                                                            klSel = null
                                                                        }
                                                                    },
                                                                    onDragCancel = { solDrag = null },
                                                                    onTap = { klTapCard("col", cIdx, rIdx) }
                                                                )
                                                            } else Modifier
                                                        )
                                                ) {
                                                    if (item.faceUp) OriginalPlayingCardView(item.card, true, true, cardWidth = colW, compactSolitaireStack = true)
                                                    else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = colW)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.SPIDER -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val colW = ((maxWidth - 10.dp) / 10f).coerceIn(33.dp, 50.dp)
                            val cardH = colW * 1.46f
                            val baseFaceDownStep = (colW * 0.22f).coerceIn(8.dp, 12.dp)
                            val maxFaceUpStep = (colW * 0.62f).coerceIn(21.dp, 28.dp)
                            val availColStackH = (maxHeight - cardH - 42.dp).coerceAtLeast(80.dp)
                            val colMinH = (maxHeight - 40.dp).coerceAtLeast(cardH + 36.dp)
                            val snapPx = with(solDensity) { (colW * 0.9f).toPx() }

                            fun isSpiderMovableRun(col: List<KlondikeItem>, startIdx: Int): Boolean {
                                if (startIdx !in col.indices || !col[startIdx].faceUp) return false
                                for (i in startIdx until col.lastIndex) {
                                    val a = col[i]
                                    val b = col[i + 1]
                                    if (!a.faceUp || !b.faceUp) return false
                                    if (a.card.suit != b.card.suit) return false
                                    if (CasinoSolitaireEngine.solitaireRank(a.card.rank) != CasinoSolitaireEngine.solitaireRank(b.card.rank) + 1) return false
                                }
                                return true
                            }

                            fun spCardsFor(pile: Int, cardIdx: Int): List<PlayingCard> {
                                val col = spCols.getOrNull(pile) ?: return emptyList()
                                return if (isSpiderMovableRun(col, cardIdx)) col.drop(cardIdx).map { it.card } else emptyList()
                            }

                            /**
                             * Walks upward from [tappedIdx] to find the highest card in the same connected
                             * same-suit descending run (e.g., holding 2♥ in 4♥-3♥-2♥ grabs 4♥-3♥-2♥).
                             */
                            fun spiderRunStartFor(col: List<KlondikeItem>, tappedIdx: Int): Int? {
                                if (!isSpiderMovableRun(col, tappedIdx)) return null
                                var start = tappedIdx
                                while (start > 0) {
                                    val prev = col[start - 1]
                                    val curr = col[start]
                                    if (!prev.faceUp || prev.card.suit != curr.card.suit ||
                                        CasinoSolitaireEngine.solitaireRank(prev.card.rank) != CasinoSolitaireEngine.solitaireRank(curr.card.rank) + 1
                                    ) break
                                    start -= 1
                                }
                                return start
                            }

                            fun spCanDrop(src: SolSel, target: String): Boolean {
                                if (!target.startsWith("col:")) return false
                                val cIdx = target.substringAfter(":").toIntOrNull() ?: return false
                                if (src.pile == cIdx) return false
                                val moving = spCardsFor(src.pile, src.cardIdx)
                                if (moving.isEmpty()) return false
                                val destTop = spCols.getOrNull(cIdx)?.lastOrNull()?.card
                                return CasinoSolitaireEngine.canStackSpider(moving.first(), destTop)
                            }

                            fun spExecuteMove(src: SolSel, target: String): Boolean {
                                if (!spCanDrop(src, target)) return false
                                spUndo = (spUndo + SpSnapshot(spCols, spStock, spCompleted)).takeLast(MAX_SOL_UNDO_STEPS)
                                spRedo = emptyList()
                                spAutoPaused = false
                                solMoves += 1
                                val cIdx = target.substringAfter(":").toInt()
                                val srcCol = spCols[src.pile]
                                val moving = srcCol.drop(src.cardIdx)
                                var nextDest = spCols[cIdx] + moving
                                var clearedRun = false
                                var flippedSlotKey: String? = null
                                if (nextDest.size >= 13) {
                                    val last13 = nextDest.takeLast(13)
                                    val fullSuit = last13.all { it.faceUp && it.card.suit == last13[0].card.suit }
                                    val fullSeq = last13.map { CasinoSolitaireEngine.solitaireRank(it.card.rank) } == (13 downTo 1).toList()
                                    if (fullSuit && fullSeq) {
                                        nextDest = nextDest.dropLast(13).let { rem ->
                                            if (rem.isNotEmpty() && !rem.last().faceUp) {
                                                flippedSlotKey = "$cIdx:${rem.lastIndex}"
                                                rem.dropLast(1) + rem.last().copy(faceUp = true)
                                            } else rem
                                        }
                                        spCompleted += 1
                                        clearedRun = true
                                    }
                                }
                                val nextSrc = srcCol.dropLast(moving.size).let { rem ->
                                    if (rem.isNotEmpty() && !rem.last().faceUp) {
                                        flippedSlotKey = "${src.pile}:${rem.lastIndex}"
                                        rem.dropLast(1) + rem.last().copy(faceUp = true)
                                    } else rem
                                }
                                spCols = spCols.mapIndexed { ci, cc ->
                                    when (ci) { src.pile -> nextSrc; cIdx -> nextDest; else -> cc }
                                }
                                spSel = null
                                spFlipCardId = flippedSlotKey
                                if (clearedRun) {
                                    spRunPopEpoch += 1
                                    CardSoundEngine.playRunClear(saveState.soundEnabled)
                                } else {
                                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                    if (flippedSlotKey != null) CardSoundEngine.playCardFlip(saveState.soundEnabled, 95L)
                                }
                                banner = if (clearedRun) "Cleared K→A Run! ($spCompleted/8)" else "Moved ${moving.size} card${if (moving.size == 1) "" else "s"}"
                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (spCompleted >= 8) {
                                    juice.trigger(
                                        ribbon = "SPIDER WIN!",
                                        badge = "$solMoves MOVES",
                                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                                        points = 8,
                                        accent = DeckColors.GoldAccent,
                                        isPlayer = true,
                                        tier = JuiceTier.SLAM,
                                        fromKey = "arena",
                                        toKey = "seat_0",
                                        soundEnabled = saveState.soundEnabled,
                                        showScorePill = false
                                    )
                                    finishMatch(true, "Completed all 8 Spider runs in $solMoves moves!", playOutcomeSound = false)
                                }
                                return true
                            }

                            fun spSmartAutoMove(src: SolSel): Boolean {
                                val lead = spCardsFor(src.pile, src.cardIdx).firstOrNull() ?: return false
                                // Prefer same-suit non-empty stack first, then any non-empty, then empty
                                for (cIdx in spCols.indices) {
                                    val top = spCols[cIdx].lastOrNull()?.card
                                    if (top != null && top.suit == lead.suit && spExecuteMove(src, "col:$cIdx")) return true
                                }
                                for (cIdx in spCols.indices) {
                                    if (spCols[cIdx].isNotEmpty() && spExecuteMove(src, "col:$cIdx")) return true
                                }
                                if (src.cardIdx > 0) {
                                    for (cIdx in spCols.indices) {
                                        if (spCols[cIdx].isEmpty() && spExecuteMove(src, "col:$cIdx")) return true
                                    }
                                }
                                return false
                            }

                            fun spTapCard(cIdx: Int, rIdx: Int) {
                                val col = spCols.getOrNull(cIdx) ?: return
                                val prev = spSel
                                if (prev != null && prev.pile != cIdx && spExecuteMove(prev, "col:$cIdx")) return
                                // If user tapped a non-run face-up card, fall back to the deepest movable run start
                                val pickIdx = if (isSpiderMovableRun(col, rIdx)) rIdx else {
                                    (rIdx..col.lastIndex).firstOrNull { isSpiderMovableRun(col, it) } ?: -1
                                }
                                if (pickIdx < 0) {
                                    spSel = null
                                    banner = "Only same-suit descending runs can move together"
                                    CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                    return
                                }
                                val tapped = SolSel("col", cIdx, pickIdx)
                                val label = "${col[pickIdx].card.rank.label}${col[pickIdx].card.suit.symbol}"
                                if (prev == tapped) {
                                    if (!spSmartAutoMove(prev)) {
                                        spSel = null
                                        banner = "No valid move for $label · Tap the deck below"
                                        CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                    }
                                } else {
                                    val hasTarget = spCols.indices.any { spCanDrop(tapped, "col:$it") }
                                    spSel = tapped
                                    banner = if (hasTarget) {
                                        "Selected $label · Drag or tap a glowing column"
                                    } else {
                                        "No legal column for $label"
                                    }
                                    if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }

                            val activeDrag = solDrag
                            val activeSrc = activeDrag?.let { SolSel("col", it.pile, it.cardIdx) } ?: spSel
                            val hoveredTarget = activeDrag?.let {
                                findBestDropTarget(it.center, solDropBounds, { t -> spCanDrop(SolSel("col", it.pile, it.cardIdx), t) }, snapPx)
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${spiderSuits}-Suit Spider · $solMoves Moves", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        repeat(8) { idx ->
                                            val done = idx < spCompleted
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (done) DeckColors.GoldAccent else Color(0xFF0E291C).copy(alpha = 0.65f),
                                                border = BorderStroke(
                                                    if (done) 1.2.dp else 1.dp,
                                                    if (done) Color(0xFFFFF3C6) else DeckColors.GoldAccent.copy(alpha = 0.42f)
                                                ),
                                                modifier = Modifier.size(18.dp, 24.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = if (done) "♠" else "",
                                                        color = DeckColors.InkDark,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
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
                                    spCols.forEachIndexed { cIdx, col ->
                                        val tag = "col:$cIdx"
                                        val isHover = hoveredTarget == tag
                                        val isLegal = activeSrc != null && spCanDrop(activeSrc, tag)
                                        val faceDownCount = col.count { !it.faceUp }
                                        val faceUpCount = (col.size - faceDownCount).coerceAtLeast(1)
                                        val fitFaceUp = (availColStackH - baseFaceDownStep * faceDownCount) / (faceUpCount - 1).coerceAtLeast(1)
                                        val colFaceUpStep = fitFaceUp.coerceIn(15.dp, maxFaceUpStep)
                                        val colFaceDownStep = if (fitFaceUp < 16.dp) (baseFaceDownStep * 0.78f).coerceAtLeast(6.dp) else baseFaceDownStep
                                        val yOffsets = remember(col, colFaceDownStep, colFaceUpStep) {
                                            var cur = 0.dp
                                            col.map { item ->
                                                val y = cur
                                                cur += if (item.faceUp) colFaceUpStep else colFaceDownStep
                                                y
                                            }
                                        }
                                        val colHasFlyingDeal = spDealWaveIds.any { (k, _) -> k.startsWith("$cIdx:") }
                                        val totalColH = if (col.isEmpty()) colMinH else maxOf(colMinH, yOffsets.last() + cardH + 24.dp)
                                        Box(
                                            modifier = Modifier
                                                .width(colW)
                                                .height(totalColH)
                                                .zIndex(if (colHasFlyingDeal) 30f + cIdx else cIdx.toFloat())
                                                .onGloballyPositioned { c ->
                                                    if (c.isAttached) {
                                                        val b = c.boundsInRoot()
                                                        solDropBounds[tag] = b
                                                        spColTopCenters[cIdx] = Offset(b.center.x, b.top + (cardH.value * solDensity.density * 0.5f))
                                                    }
                                                }
                                                .clickable {
                                                    val sel = spSel
                                                    if (sel != null && spExecuteMove(sel, tag)) return@clickable
                                                    if (col.isNotEmpty() && col.last().faceUp) spTapCard(cIdx, col.lastIndex)
                                                    else {
                                                        spSel = null
                                                        if (sel != null) banner = "Needs 1 rank lower (K→A)!"
                                                    }
                                                }
                                        ) {
                                            if (col.isEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = when {
                                                        isHover -> DeckColors.GoldAccent.copy(alpha = 0.30f)
                                                        isLegal -> DeckColors.EmeraldHighlight.copy(alpha = 0.25f)
                                                        else -> Color.Black.copy(alpha = 0.22f)
                                                    },
                                                    border = BorderStroke(
                                                        if (isHover) 2.2.dp else if (isLegal) 1.8.dp else 1.dp,
                                                        when {
                                                            isHover -> DeckColors.GoldAccent
                                                            isLegal -> DeckColors.EmeraldHighlight
                                                            else -> Color.White.copy(alpha = 0.22f)
                                                        }
                                                    ),
                                                    modifier = Modifier.size(colW, cardH)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text("ANY", color = Color.White.copy(alpha = 0.4f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            col.forEachIndexed { rIdx, item ->
                                                val yPos = yOffsets[rIdx]
                                                val movable = isSpiderMovableRun(col, rIdx)
                                                val isSelCard = spSel?.pile == cIdx && rIdx >= (spSel?.cardIdx ?: Int.MAX_VALUE)
                                                val isDraggedCard = activeDrag?.pile == cIdx && rIdx >= activeDrag.cardIdx
                                                val isBottomTarget = rIdx == col.lastIndex && (isHover || isLegal)
                                                val slotKey = "${cIdx}:${rIdx}"
                                                val srcKey = "sp_${cIdx}_${rIdx}"
                                                val dealColOrder = spDealWaveIds[slotKey]
                                                val dealAnim = remember(slotKey, spDealWaveEpoch, dealColOrder != null) {
                                                    Animatable(if (dealColOrder != null) 0f else 1f)
                                                }
                                                LaunchedEffect(slotKey, spDealWaveEpoch, dealColOrder != null) {
                                                    if (dealColOrder != null) {
                                                        delay(dealColOrder * 36L)
                                                        dealAnim.animateTo(
                                                            targetValue = 1f,
                                                            animationSpec = spring(
                                                                dampingRatio = 0.80f,
                                                                stiffness = 310f
                                                            )
                                                        )
                                                    }
                                                }
                                                val isFlippingCard = spFlipCardId == slotKey
                                                val flipAnim = remember(slotKey, isFlippingCard) {
                                                    Animatable(if (isFlippingCard) 0f else 1f)
                                                }
                                                LaunchedEffect(slotKey, isFlippingCard) {
                                                    if (isFlippingCard) {
                                                        flipAnim.animateTo(
                                                            targetValue = 1f,
                                                            animationSpec = tween(
                                                                durationMillis = 220,
                                                                easing = FastOutSlowInEasing
                                                            )
                                                        )
                                                    }
                                                }
                                                val showBackDuringFlip = isFlippingCard && flipAnim.value < 0.5f
                                                val selLiftY by animateFloatAsState(
                                                    targetValue = if (isSelCard) -9f else 0f,
                                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                                                    label = "spSelLift"
                                                )
                                                val colCenter = spColTopCenters[cIdx]
                                                val deckPt = spDeckCenter
                                                val maxStartDyPx = with(solDensity) { 420.dp.toPx() }
                                                val maxStartDxPx = with(solDensity) { 290.dp.toPx() }
                                                val rawDx = if (colCenter != null && deckPt != null) (deckPt.x - colCenter.x) else (9 - cIdx) * 34f
                                                val rawDy = if (colCenter != null && deckPt != null) (deckPt.y - (colCenter.y + yPos.value * solDensity.density)) else maxStartDyPx
                                                val dealStartDx = rawDx.coerceIn(-maxStartDxPx, maxStartDxPx)
                                                val dealStartDy = rawDy.coerceIn(140f, maxStartDyPx)
                                                val isFlyingDeal = dealColOrder != null && dealAnim.value < 0.99f
                                                if (isBottomTarget && isHover) {
                                                    // Crisp gold drop-target halo peeking beneath the hovered card
                                                    Box(
                                                        modifier = Modifier
                                                            .offset(y = yPos + cardH - 4.dp)
                                                            .width(colW)
                                                            .height(10.dp)
                                                            .background(
                                                                DeckColors.GoldAccent.copy(alpha = 0.65f),
                                                                RoundedCornerShape(bottomStart = 7.dp, bottomEnd = 7.dp)
                                                            )
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .offset(y = yPos)
                                                        .zIndex(if (isFlyingDeal) 40f + (dealColOrder ?: 0) else if (isSelCard) 20f + rIdx else rIdx.toFloat())
                                                        .onGloballyPositioned { c ->
                                                            if (c.isAttached && movable) solSourceBounds[srcKey] = c.boundsInRoot()
                                                        }
                                                        .graphicsLayer {
                                                            val p = dealAnim.value
                                                            val fp = flipAnim.value
                                                            val flipRotY = if (isFlippingCard) {
                                                                if (fp < 0.5f) fp * 180f else (fp - 1f) * 180f
                                                            } else 0f
                                                            val arcLift = if (dealColOrder != null) kotlin.math.sin(p.coerceIn(0f, 1f) * Math.PI).toFloat() * 26f else 0f
                                                            val dealAlpha = if (dealColOrder != null) (p / 0.12f).coerceIn(0f, 1f) else 1f
                                                            cameraDistance = 14f * density
                                                            alpha = (if (isDraggedCard) 0.04f else 1f) * dealAlpha
                                                            translationX = (1f - p) * dealStartDx
                                                            translationY = selLiftY + (1f - p) * dealStartDy - arcLift - (if (isFlippingCard) kotlin.math.sin(fp * Math.PI).toFloat() * 10f else 0f)
                                                            val dealScale = 0.80f + 0.20f * p + (if (dealColOrder != null) kotlin.math.sin(p.coerceIn(0f, 1f) * Math.PI).toFloat() * 0.06f else 0f)
                                                            val flipScale = if (isFlippingCard) 1f + kotlin.math.sin(fp * Math.PI).toFloat() * 0.06f else 1f
                                                            scaleX = dealScale * flipScale
                                                            scaleY = dealScale * flipScale
                                                            rotationX = (1f - p) * 20f
                                                            rotationY = flipRotY
                                                            rotationZ = (1f - p) * -11f + (if (isSelCard) -1.2f else 0f)
                                                            shadowElevation = if (isFlyingDeal) (1f - p) * 18f + 4f else 0f
                                                        }
                                                        .then(
                                                            when {
                                                                isSelCard -> Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(7.dp))
                                                                isBottomTarget && isHover -> Modifier.border(2.6.dp, DeckColors.GoldAccent, RoundedCornerShape(7.dp))
                                                                isBottomTarget && isLegal -> Modifier.border(1.8.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.72f), RoundedCornerShape(7.dp))
                                                                else -> Modifier
                                                            }
                                                        )
                                                        .then(
                                                            if (item.faceUp) {
                                                                Modifier.solitaireDragOrTap(
                                                                    key = "sp_${cIdx}_${rIdx}_${item.card.id}",
                                                                    enabled = true,
                                                                    kind = "col",
                                                                    pile = cIdx,
                                                                    cardIdx = rIdx,
                                                                    cardWidth = colW,
                                                                    cardsProvider = { spCardsFor(cIdx, rIdx) },
                                                                    sourceRectProvider = { solSourceBounds[srcKey] },
                                                                    onDragStart = {
                                                                        spSel = SolSel("col", cIdx, it.cardIdx)
                                                                        solDrag = it
                                                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                                                        if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    },
                                                                    onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                                    onDragEnd = { sess ->
                                                                        val src = SolSel("col", cIdx, sess.cardIdx)
                                                                        val target = findBestDropTarget(sess.center, solDropBounds, { t -> spCanDrop(src, t) }, snapPx)
                                                                        solDrag = null
                                                                        if (target != null) {
                                                                            spExecuteMove(src, target)
                                                                        } else {
                                                                            banner = "Can't drop there · Stack 1 rank lower (K→A)!"
                                                                            CardSoundEngine.playInvalidBuzz(saveState.soundEnabled)
                                                                            spSel = null
                                                                        }
                                                                    },
                                                                    onDragCancel = { solDrag = null },
                                                                    onTap = { spTapCard(cIdx, rIdx) },
                                                                    holdGroupStartProvider = {
                                                                        spCols.getOrNull(cIdx)?.let { spiderRunStartFor(it, rIdx) }
                                                                    },
                                                                    holdGroupCardsProvider = { startIdx ->
                                                                        spCardsFor(cIdx, startIdx)
                                                                    },
                                                                    holdGroupRectProvider = { startIdx ->
                                                                        solSourceBounds["sp_${cIdx}_${startIdx}"]
                                                                    },
                                                                    onHoldGroupStart = { sess ->
                                                                        spSel = SolSel("col", cIdx, sess.cardIdx)
                                                                        solDrag = sess
                                                                        val first = sess.cards.firstOrNull()
                                                                        val last = sess.cards.lastOrNull()
                                                                        if (first != null && last != null) {
                                                                            banner = "Holding ${sess.cards.size} cards (${first.rank.label}${first.suit.symbol}→${last.rank.label}${last.suit.symbol}) · Drag to move"
                                                                        }
                                                                        CardSoundEngine.playChipClick(saveState.soundEnabled)
                                                                        if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    },
                                                                    onHoldGroupRelease = { sess ->
                                                                        solDrag = null
                                                                        spSel = SolSel("col", cIdx, sess.cardIdx)
                                                                    }
                                                                )
                                                            } else Modifier
                                                        )
                                                ) {
                                                    if (item.faceUp && !showBackDuringFlip) OriginalPlayingCardView(
                                                        item.card,
                                                        isPlayable = movable,
                                                        isCompactTrick = true,
                                                        cardWidth = colW,
                                                        isMuted = !movable,
                                                        compactSolitaireStack = true
                                                    )
                                                    else FaceDownCardView(isSmall = true, cardBack = saveState.cardBack, cardWidth = colW)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            androidx.compose.animation.AnimatedVisibility(
                                visible = spRunPopVisible,
                                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.78f, animationSpec = spring(dampingRatio = 0.65f)),
                                exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.90f),
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = DeckColors.GoldAccent,
                                    border = BorderStroke(1.5.dp, Color(0xFFFFF3C6)),
                                    shadowElevation = 10.dp
                                ) {
                                    Text(
                                        text = "★ K→A Run Cleared! ($spCompleted/8)",
                                        color = DeckColors.InkDark,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            }
                        }
                    }

                    GameMode.FREECELL -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val slotW = ((maxWidth - 26.dp) / 8f).coerceIn(34.dp, 48.dp)
                            val slotH = slotW * 1.46f
                            val colW = ((maxWidth - 14.dp) / 8f).coerceIn(36.dp, 54.dp)
                            val cardH = colW * 1.46f
                            val availFcStackH = (maxHeight - slotH - cardH - 36.dp).coerceAtLeast(80.dp)
                            val maxFcStep = (colW * 0.62f).coerceIn(22.dp, 30.dp)
                            val colMinH = (maxHeight - slotH - 28.dp).coerceAtLeast(cardH + 24.dp)
                            val snapPx = with(solDensity) { (colW * 0.85f).toPx() }
                            val emptyCellsCount = fcCells.count { it == null }
                            val emptyColsCount = fcCols.count { it.isEmpty() }

                            fun isFcValidRun(col: List<PlayingCard>, startIdx: Int): Boolean {
                                if (startIdx !in col.indices) return false
                                for (i in startIdx until col.lastIndex) {
                                    if (!CasinoSolitaireEngine.canStackAlternating(col[i + 1], col[i])) return false
                                }
                                return true
                            }

                            fun fcCardsFor(kind: String, pile: Int, cardIdx: Int): List<PlayingCard> = when (kind) {
                                "cell" -> fcCells.getOrNull(pile)?.let { listOf(it) } ?: emptyList()
                                "col" -> {
                                    val col = fcCols.getOrNull(pile) ?: return emptyList()
                                    val count = col.size - cardIdx
                                    val maxAny = CasinoSolitaireEngine.freeCellMaxMovable(emptyCellsCount, emptyColsCount)
                                    if (isFcValidRun(col, cardIdx) && count <= maxAny) col.drop(cardIdx) else emptyList()
                                }
                                else -> emptyList()
                            }

                            fun fcCanDrop(src: SolSel, target: String): Boolean {
                                val moving = fcCardsFor(src.kind, src.pile, src.cardIdx)
                                if (moving.isEmpty()) return false
                                return when {
                                    target.startsWith("cell:") -> {
                                        val idx = target.substringAfter(":").toIntOrNull() ?: return false
                                        if (src.kind == "cell" && src.pile == idx) return false
                                        moving.size == 1 && fcCells.getOrNull(idx) == null
                                    }
                                    target.startsWith("found:") -> {
                                        val fIdx = target.substringAfter(":").toIntOrNull() ?: return false
                                        val pile = fcFoundations.getOrNull(fIdx) ?: return false
                                        moving.size == 1 && CasinoSolitaireEngine.canMoveToFoundation(moving.first(), pile.lastOrNull())
                                    }
                                    target.startsWith("col:") -> {
                                        val cIdx = target.substringAfter(":").toIntOrNull() ?: return false
                                        if (src.kind == "col" && src.pile == cIdx) return false
                                        val destCol = fcCols.getOrNull(cIdx) ?: return false
                                        val destEmpty = destCol.isEmpty()
                                        val otherEmptyCols = if (destEmpty) (emptyColsCount - 1).coerceAtLeast(0) else emptyColsCount
                                        val maxAllowed = CasinoSolitaireEngine.freeCellMaxMovable(emptyCellsCount, otherEmptyCols)
                                        moving.size <= maxAllowed && CasinoSolitaireEngine.canStackAlternating(moving.first(), destCol.lastOrNull())
                                    }
                                    else -> false
                                }
                            }

                            fun fcExecuteMove(src: SolSel, target: String): Boolean {
                                if (!fcCanDrop(src, target)) return false
                                fcAutoPaused = false
                                fcUndo = (fcUndo + FcSnapshot(fcCols, fcCells, fcFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                fcRedo = emptyList()
                                solMoves += 1
                                val moving = fcCardsFor(src.kind, src.pile, src.cardIdx)
                                when {
                                    target.startsWith("cell:") -> {
                                        val idx = target.substringAfter(":").toInt()
                                        val c = moving.first()
                                        fcCells = fcCells.mapIndexed { i, x ->
                                            when {
                                                i == idx -> c
                                                src.kind == "cell" && i == src.pile -> null
                                                else -> x
                                            }
                                        }
                                        if (src.kind == "col") fcCols = fcCols.mapIndexed { ci, col -> if (ci == src.pile) col.dropLast(1) else col }
                                        banner = "Parked ${c.rank.label}${c.suit.symbol} in Free Cell"
                                    }
                                    target.startsWith("found:") -> {
                                        val fIdx = target.substringAfter(":").toInt()
                                        val c = moving.first()
                                        fcFoundations = fcFoundations.mapIndexed { i, p -> if (i == fIdx) p + c else p }
                                        if (src.kind == "cell") fcCells = fcCells.mapIndexed { i, x -> if (i == src.pile) null else x }
                                        else fcCols = fcCols.mapIndexed { ci, col -> if (ci == src.pile) col.dropLast(1) else col }
                                        banner = "Moved ${c.rank.label}${c.suit.symbol} to Foundation!"
                                        if (fcFoundations.sumOf { it.size } == 52) {
                                            juice.trigger(
                                                ribbon = "FREECELL WIN!",
                                                badge = "$solMoves MOVES",
                                                actor = saveState.playerName.substringBefore(" ").uppercase(),
                                                points = 52,
                                                accent = DeckColors.GoldAccent,
                                                isPlayer = true,
                                                tier = JuiceTier.SLAM,
                                                fromKey = "arena",
                                                toKey = "seat_0",
                                                soundEnabled = saveState.soundEnabled,
                                                showScorePill = false
                                            )
                                            finishMatch(true, "Completed FreeCell Solitaire!", playOutcomeSound = false)
                                        }
                                    }
                                    target.startsWith("col:") -> {
                                        val cIdx = target.substringAfter(":").toInt()
                                        fcCols = fcCols.mapIndexed { ci, cc ->
                                            when {
                                                ci == cIdx -> cc + moving
                                                src.kind == "col" && ci == src.pile -> cc.dropLast(moving.size)
                                                else -> cc
                                            }
                                        }
                                        if (src.kind == "cell") fcCells = fcCells.mapIndexed { i, x -> if (i == src.pile) null else x }
                                        val lead = moving.first()
                                        banner = if (moving.size == 1) "Moved ${lead.rank.label}${lead.suit.symbol}" else "Moved ${moving.size}-card stack"
                                    }
                                }
                                fcSel = null
                                CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                return true
                            }

                            fun fcSmartAutoMove(src: SolSel): Boolean {
                                val moving = fcCardsFor(src.kind, src.pile, src.cardIdx)
                                val lead = moving.firstOrNull() ?: return false
                                if (moving.size == 1) {
                                    val pref = Suit.entries.indexOf(lead.suit)
                                    for (fIdx in (listOf(pref) + (0..3)).distinct()) {
                                        if (fcExecuteMove(src, "found:$fIdx")) return true
                                    }
                                }
                                for (cIdx in fcCols.indices) {
                                    if (fcCols[cIdx].isNotEmpty() && fcExecuteMove(src, "col:$cIdx")) return true
                                }
                                val avoidEmptyBounce = src.kind == "col" && src.cardIdx == 0
                                if (!avoidEmptyBounce) {
                                    for (cIdx in fcCols.indices) {
                                        if (fcCols[cIdx].isEmpty() && fcExecuteMove(src, "col:$cIdx")) return true
                                    }
                                }
                                if (moving.size == 1 && src.kind != "cell") {
                                    for (idx in fcCells.indices) {
                                        if (fcCells[idx] == null && fcExecuteMove(src, "cell:$idx")) return true
                                    }
                                }
                                return false
                            }

                            fun fcTapCard(kind: String, pile: Int, cardIdx: Int) {
                                val prev = fcSel
                                if (prev != null && kind == "col" && prev.pile != pile && fcExecuteMove(prev, "col:$pile")) return
                                val moving = fcCardsFor(kind, pile, cardIdx)
                                if (moving.isEmpty()) {
                                    fcSel = null
                                    banner = "Only alternating descending stacks (within Free Cell limit) can move"
                                    return
                                }
                                val tapped = SolSel(kind, pile, cardIdx)
                                val label = "${moving.first().rank.label}${moving.first().suit.symbol}"
                                if (prev == tapped) {
                                    if (!fcSmartAutoMove(prev)) {
                                        fcSel = null
                                        banner = "No valid move for $label"
                                    }
                                } else {
                                    fcSel = tapped
                                    banner = "Selected $label · Drag or tap a glowing spot"
                                }
                            }

                            val activeDrag = solDrag
                            val activeSrc = activeDrag?.let { SolSel(it.kind, it.pile, it.cardIdx) } ?: fcSel
                            val hoveredTarget = activeDrag?.let {
                                findBestDropTarget(it.center, solDropBounds, { t -> fcCanDrop(SolSel(it.kind, it.pile, it.cardIdx), t) }, snapPx)
                            }

                            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        fcCells.forEachIndexed { idx, card ->
                                            val tag = "cell:$idx"
                                            val isSelCell = fcSel?.kind == "cell" && fcSel?.pile == idx
                                            val isDragCell = activeDrag?.kind == "cell" && activeDrag.pile == idx
                                            val isHover = hoveredTarget == tag
                                            val isLegal = activeSrc != null && fcCanDrop(activeSrc, tag)
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = when {
                                                    isHover -> DeckColors.GoldAccent.copy(alpha = 0.30f)
                                                    isLegal -> DeckColors.EmeraldHighlight.copy(alpha = 0.25f)
                                                    else -> Color.Black.copy(alpha = 0.40f)
                                                },
                                                border = BorderStroke(
                                                    if (isSelCell || isHover) 2.2.dp else if (isLegal) 1.8.dp else 1.dp,
                                                    when {
                                                        isSelCell || isHover -> DeckColors.GoldAccent
                                                        isLegal -> DeckColors.EmeraldHighlight
                                                        else -> Color.White.copy(alpha = 0.32f)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .size(slotW, slotH)
                                                    .onGloballyPositioned { c ->
                                                        if (c.isAttached) {
                                                            solDropBounds[tag] = c.boundsInRoot()
                                                            solSourceBounds["fc_cell_$idx"] = c.boundsInRoot()
                                                        }
                                                    }
                                                    .then(
                                                        if (card != null) {
                                                            Modifier.solitaireDragOrTap(
                                                                key = "fc_cell_${idx}_${card.id}",
                                                                enabled = true,
                                                                kind = "cell",
                                                                pile = idx,
                                                                cardIdx = 0,
                                                                cardWidth = slotW,
                                                                cardsProvider = { fcCells.getOrNull(idx)?.let { listOf(it) } ?: emptyList() },
                                                                sourceRectProvider = { solSourceBounds["fc_cell_$idx"] },
                                                                onDragStart = {
                                                                    fcSel = SolSel("cell", idx, 0)
                                                                    solDrag = it
                                                                    if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                },
                                                                onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                                onDragEnd = { sess ->
                                                                    val src = SolSel("cell", idx, 0)
                                                                    val target = findBestDropTarget(sess.center, solDropBounds, { t -> fcCanDrop(src, t) }, snapPx)
                                                                    solDrag = null
                                                                    if (target != null) fcExecuteMove(src, target)
                                                                    else { fcSel = null; banner = "Can't drop there!" }
                                                                },
                                                                onDragCancel = { solDrag = null },
                                                                onTap = { fcTapCard("cell", idx, 0) }
                                                            )
                                                        } else {
                                                            Modifier.clickable {
                                                                val sel = fcSel ?: return@clickable
                                                                if (!fcExecuteMove(sel, tag)) banner = "Free Cell holds 1 card at a time!"
                                                            }
                                                        }
                                                    )
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.graphicsLayer { alpha = if (isDragCell) 0.2f else 1f }
                                                ) {
                                                    card?.let { OriginalPlayingCardView(it, true, true, cardWidth = slotW) }
                                                        ?: Text("FREE", color = Color.White.copy(alpha = 0.42f), fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        fcFoundations.forEachIndexed { fIdx, pile ->
                                            val tag = "found:$fIdx"
                                            val isHover = hoveredTarget == tag
                                            val isLegal = activeSrc != null && fcCanDrop(activeSrc, tag)
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = when {
                                                    isHover -> DeckColors.GoldAccent.copy(alpha = 0.30f)
                                                    isLegal -> DeckColors.EmeraldHighlight.copy(alpha = 0.25f)
                                                    else -> Color.Black.copy(alpha = 0.40f)
                                                },
                                                border = BorderStroke(
                                                    if (isHover) 2.2.dp else if (isLegal) 1.8.dp else 1.dp,
                                                    when {
                                                        isHover -> DeckColors.GoldAccent
                                                        isLegal -> DeckColors.EmeraldHighlight
                                                        else -> DeckColors.GoldAccent.copy(alpha = 0.55f)
                                                    }
                                                ),
                                                modifier = Modifier
                                                    .size(slotW, slotH)
                                                    .onGloballyPositioned { c ->
                                                        if (c.isAttached) solDropBounds[tag] = c.boundsInRoot()
                                                    }
                                                    .clickable {
                                                        val sel = fcSel ?: return@clickable
                                                        if (!fcExecuteMove(sel, tag)) banner = "Foundations build A → K by same suit!"
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    val topCard = pile.lastOrNull()
                                                    if (topCard != null) {
                                                        val landAnim = remember(topCard.id) { Animatable(0f) }
                                                        LaunchedEffect(topCard.id) {
                                                            landAnim.animateTo(
                                                                targetValue = 1f,
                                                                animationSpec = spring(
                                                                    dampingRatio = 0.65f,
                                                                    stiffness = 460f
                                                                )
                                                            )
                                                        }
                                                        Box(
                                                            modifier = Modifier.graphicsLayer {
                                                                val lp = landAnim.value
                                                                cameraDistance = 10f * density
                                                                translationY = (1f - lp) * 26f
                                                                val sc = 1.13f - 0.13f * lp
                                                                scaleX = sc
                                                                scaleY = sc
                                                                rotationZ = (1f - lp) * -3.5f
                                                            }
                                                        ) {
                                                            OriginalPlayingCardView(topCard, false, true, cardWidth = slotW)
                                                        }
                                                    } else {
                                                        Text("A${Suit.entries[fIdx].symbol}", color = DeckColors.GoldAccent.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                    }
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
                                        val tag = "col:$cIdx"
                                        val isHover = hoveredTarget == tag
                                        val isLegal = activeSrc != null && fcCanDrop(activeSrc, tag)
                                        val fcColStep = if (col.size <= 1) maxFcStep else (availFcStackH / (col.size - 1)).coerceIn(16.dp, maxFcStep)
                                        val totalColH = if (col.isEmpty()) colMinH else maxOf(colMinH, fcColStep * col.lastIndex + cardH + 24.dp)
                                        Box(
                                            modifier = Modifier
                                                .width(colW)
                                                .height(totalColH)
                                                .onGloballyPositioned { c ->
                                                    if (c.isAttached) solDropBounds[tag] = c.boundsInRoot()
                                                }
                                                .clickable {
                                                    val sel = fcSel
                                                    if (sel != null && fcExecuteMove(sel, tag)) return@clickable
                                                    if (col.isNotEmpty()) fcTapCard("col", cIdx, col.lastIndex)
                                                    else { fcSel = null; if (sel != null) banner = "Not enough free cells for that stack size!" }
                                                }
                                        ) {
                                            if (col.isEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = when {
                                                        isHover -> DeckColors.GoldAccent.copy(alpha = 0.30f)
                                                        isLegal -> DeckColors.EmeraldHighlight.copy(alpha = 0.25f)
                                                        else -> Color.Black.copy(alpha = 0.20f)
                                                    },
                                                    border = BorderStroke(
                                                        if (isHover) 2.2.dp else if (isLegal) 1.8.dp else 1.dp,
                                                        when {
                                                            isHover -> DeckColors.GoldAccent
                                                            isLegal -> DeckColors.EmeraldHighlight
                                                            else -> Color.White.copy(alpha = 0.20f)
                                                        }
                                                    ),
                                                    modifier = Modifier.size(colW, cardH)
                                                ) {}
                                            }
                                            col.forEachIndexed { rIdx, c ->
                                                val yPos = fcColStep * rIdx
                                                val canMoveFrom = fcCardsFor("col", cIdx, rIdx).isNotEmpty()
                                                val isSelCard = fcSel?.kind == "col" && fcSel?.pile == cIdx && rIdx >= (fcSel?.cardIdx ?: Int.MAX_VALUE)
                                                val isDraggedCard = activeDrag?.kind == "col" && activeDrag.pile == cIdx && rIdx >= activeDrag.cardIdx
                                                val isBottomTarget = rIdx == col.lastIndex && (isHover || isLegal)
                                                val srcKey = "fc_${cIdx}_${rIdx}"
                                                val fcLiftY by animateFloatAsState(
                                                    targetValue = if (isSelCard) -8f else 0f,
                                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                                                    label = "fcSelLift"
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .offset(y = yPos)
                                                        .onGloballyPositioned { coords ->
                                                            if (coords.isAttached && canMoveFrom) solSourceBounds[srcKey] = coords.boundsInRoot()
                                                        }
                                                        .graphicsLayer {
                                                            alpha = if (isDraggedCard) 0.18f else 1f
                                                            translationY = fcLiftY
                                                            rotationZ = if (isSelCard) -1.2f else 0f
                                                        }
                                                        .then(
                                                            when {
                                                                isSelCard -> Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp))
                                                                isBottomTarget && isHover -> Modifier.border(2.4.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp))
                                                                isBottomTarget && isLegal -> Modifier.border(2.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                                                                else -> Modifier
                                                            }
                                                        )
                                                        .solitaireDragOrTap(
                                                            key = "fc_${cIdx}_${rIdx}_${c.id}",
                                                            enabled = true,
                                                            kind = "col",
                                                            pile = cIdx,
                                                            cardIdx = rIdx,
                                                            cardWidth = colW,
                                                            cardsProvider = { fcCardsFor("col", cIdx, rIdx) },
                                                            sourceRectProvider = { solSourceBounds[srcKey] },
                                                            onDragStart = {
                                                                fcSel = SolSel("col", cIdx, rIdx)
                                                                solDrag = it
                                                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            },
                                                            onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                            onDragEnd = { sess ->
                                                                val src = SolSel("col", cIdx, rIdx)
                                                                val target = findBestDropTarget(sess.center, solDropBounds, { t -> fcCanDrop(src, t) }, snapPx)
                                                                solDrag = null
                                                                if (target != null) fcExecuteMove(src, target)
                                                                else {
                                                                    fcSel = null
                                                                    banner = "Can't drop there · Needs alternating color & 1 lower!"
                                                                }
                                                            },
                                                            onDragCancel = { solDrag = null },
                                                            onTap = { fcTapCard("col", cIdx, rIdx) }
                                                        )
                                                ) {
                                                    OriginalPlayingCardView(c, canMoveFrom, true, cardWidth = colW, isMuted = !canMoveFrom, compactSolitaireStack = true)
                                                }
                                            }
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
                        fun pyCardAt(idx: Int): PlayingCard? = if (idx == -1) pyWaste.lastOrNull() else pyCards.getOrNull(idx)
                        fun pyIsAvailable(idx: Int): Boolean = if (idx == -1) pyWaste.isNotEmpty() else (pyCards.getOrNull(idx) != null && isPyramidExposed(idx))
                        fun pyTryPair(a: Int, b: Int): Boolean {
                            if (a == b || !pyIsAvailable(a) || !pyIsAvailable(b)) return false
                            val ca = pyCardAt(a) ?: return false
                            val cb = pyCardAt(b) ?: return false
                            if (CasinoSolitaireEngine.pyramidValue(ca.rank) + CasinoSolitaireEngine.pyramidValue(cb.rank) != 13) return false
                            pyCards = pyCards.mapIndexed { i, x -> if (i == a || i == b) null else x }
                            if (a == -1 || b == -1) pyWaste = pyWaste.dropLast(1)
                            pyFirstSel = null
                            banner = "Cleared ${ca.rank.label}${ca.suit.symbol} + ${cb.rank.label}${cb.suit.symbol} = 13!"
                            CardSoundEngine.playCardSnap(saveState.soundEnabled)
                            if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (pyCards.all { it == null }) {
                                juice.trigger(
                                    ribbon = "PYRAMID WIN!",
                                    actor = saveState.playerName.substringBefore(" ").uppercase(),
                                    points = 13,
                                    accent = DeckColors.GoldAccent,
                                    isPlayer = true,
                                    tier = JuiceTier.SLAM,
                                    fromKey = "arena",
                                    toKey = "seat_0",
                                    soundEnabled = saveState.soundEnabled,
                                    showScorePill = false
                                )
                                finishMatch(true, "Cleared the entire Pyramid!", playOutcomeSound = false)
                            }
                            return true
                        }
                        fun pyTap(idx: Int) {
                            val card = pyCardAt(idx) ?: return
                            val v = CasinoSolitaireEngine.pyramidValue(card.rank)
                            if (v == 13) {
                                if (idx == -1) pyWaste = pyWaste.dropLast(1)
                                else pyCards = pyCards.mapIndexed { i, x -> if (i == idx) null else x }
                                pyFirstSel = null
                                banner = "Cleared King ${card.rank.label}${card.suit.symbol}!"
                                CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (pyCards.all { it == null }) {
                                    juice.trigger(
                                        ribbon = "PYRAMID WIN!",
                                        actor = saveState.playerName.substringBefore(" ").uppercase(),
                                        points = 13,
                                        accent = DeckColors.GoldAccent,
                                        isPlayer = true,
                                        tier = JuiceTier.SLAM,
                                        fromKey = "arena",
                                        toKey = "seat_0",
                                        soundEnabled = saveState.soundEnabled,
                                        showScorePill = false
                                    )
                                    finishMatch(true, "Cleared the entire Pyramid!", playOutcomeSound = false)
                                }
                                return
                            }
                            val prev = pyFirstSel
                            when {
                                prev == null -> { pyFirstSel = idx; banner = "Need ${13 - v} to pair with ${card.rank.label}${card.suit.symbol}" }
                                prev == idx -> { pyFirstSel = null }
                                pyTryPair(prev, idx) -> {}
                                else -> { pyFirstSel = idx; banner = "Need ${13 - v} to pair with ${card.rank.label}${card.suit.symbol}" }
                            }
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val pyW = ((maxWidth - 24.dp) / 7f).coerceIn(34.dp, 50.dp)
                            val rowOverlap = -(pyW * 0.56f)
                            val snapPx = with(solDensity) { (pyW * 0.85f).toPx() }
                            val activeDrag = solDrag
                            val activeIdx = activeDrag?.pile ?: pyFirstSel
                            val activeVal = activeIdx?.let { pyCardAt(it)?.rank }?.let { CasinoSolitaireEngine.pyramidValue(it) }
                            val hoveredTarget = activeDrag?.let { sess ->
                                findBestDropTarget(sess.center, solDropBounds, { t ->
                                    if (!t.startsWith("py:")) false else {
                                        val ti = t.substringAfter(":").toIntOrNull() ?: return@findBestDropTarget false
                                        ti != sess.pile && pyIsAvailable(ti) &&
                                            activeVal != null &&
                                            pyCardAt(ti)?.let { CasinoSolitaireEngine.pyramidValue(it.rank) + activeVal == 13 } == true
                                    }
                                }, snapPx)
                            }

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
                                                    val isSel = exp && pyFirstSel == idx
                                                    val isDrag = activeDrag?.pile == idx
                                                    val tag = "py:$idx"
                                                    val isMatch = exp && activeIdx != null && activeIdx != idx && activeVal != null &&
                                                        CasinoSolitaireEngine.pyramidValue(card.rank) + activeVal == 13
                                                    val isHover = hoveredTarget == tag
                                                    Box(
                                                        modifier = Modifier
                                                            .onGloballyPositioned { coords ->
                                                                if (coords.isAttached && exp) {
                                                                    val b = coords.boundsInRoot()
                                                                    solSourceBounds[tag] = b
                                                                    solDropBounds[tag] = b
                                                                }
                                                            }
                                                            .graphicsLayer {
                                                                alpha = if (isDrag) 0.18f else 1f
                                                                translationY = if (isSel) -6f else 0f
                                                            }
                                                            .then(
                                                                when {
                                                                    isSel || isHover -> Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp))
                                                                    isMatch -> Modifier.border(2.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                                                                    else -> Modifier
                                                                }
                                                            )
                                                            .then(
                                                                if (exp) {
                                                                    Modifier.solitaireDragOrTap(
                                                                        key = "py_${idx}_${card.id}",
                                                                        enabled = true,
                                                                        kind = "py",
                                                                        pile = idx,
                                                                        cardIdx = 0,
                                                                        cardWidth = pyW,
                                                                        cardsProvider = { pyCardAt(idx)?.let { listOf(it) } ?: emptyList() },
                                                                        sourceRectProvider = { solSourceBounds[tag] },
                                                                        onDragStart = { pyFirstSel = idx; solDrag = it },
                                                                        onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                                        onDragEnd = { sess ->
                                                                            solDrag = null
                                                                            val curCard = pyCardAt(idx)
                                                                            if (curCard != null && CasinoSolitaireEngine.pyramidValue(curCard.rank) == 13 && sess.dy < -32f) {
                                                                                pyTap(idx)
                                                                            } else {
                                                                                val target = findBestDropTarget(sess.center, solDropBounds, { t ->
                                                                                    val ti = t.removePrefix("py:").toIntOrNull() ?: return@findBestDropTarget false
                                                                                    ti != idx && pyIsAvailable(ti) && curCard != null &&
                                                                                        pyCardAt(ti)?.let { CasinoSolitaireEngine.pyramidValue(it.rank) + CasinoSolitaireEngine.pyramidValue(curCard.rank) == 13 } == true
                                                                                }, snapPx)
                                                                                if (target != null) pyTryPair(idx, target.removePrefix("py:").toInt())
                                                                                else pyFirstSel = null
                                                                            }
                                                                        },
                                                                        onDragCancel = { solDrag = null },
                                                                        onTap = { pyTap(idx) }
                                                                    )
                                                                } else Modifier
                                                            )
                                                    ) {
                                                        OriginalPlayingCardView(card, exp, true, cardWidth = pyW)
                                                        if (!exp) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .matchParentSize()
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background(Color(0x47071E15))
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    Spacer(Modifier.size(pyW, pyW * 1.46f))
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = {
                                        solDrag = null
                                        if (pyStock.isNotEmpty()) { pyWaste = pyWaste + pyStock.first(); pyStock = pyStock.drop(1) }
                                        else if (pyWaste.isNotEmpty()) { pyStock = pyWaste; pyWaste = emptyList() }
                                        pyFirstSel = null
                                    }, colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)) {
                                        Text("Stock (${pyStock.size})", color = DeckColors.InkDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    val wTop = pyWaste.lastOrNull()
                                    if (wTop != null) {
                                        val isSel = pyFirstSel == -1
                                        val isDrag = activeDrag?.pile == -1
                                        val wTag = "py:-1"
                                        val isMatch = activeIdx != null && activeIdx != -1 && activeVal != null &&
                                            CasinoSolitaireEngine.pyramidValue(wTop.rank) + activeVal == 13
                                        val isHover = hoveredTarget == wTag
                                        Box(
                                            modifier = Modifier
                                                .onGloballyPositioned { coords ->
                                                    if (coords.isAttached) {
                                                        val b = coords.boundsInRoot()
                                                        solSourceBounds[wTag] = b
                                                        solDropBounds[wTag] = b
                                                    }
                                                }
                                                .graphicsLayer {
                                                    alpha = if (isDrag) 0.2f else 1f
                                                    translationY = if (isSel) -6f else 0f
                                                }
                                                .then(
                                                    when {
                                                        isSel || isHover -> Modifier.border(2.2.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp))
                                                        isMatch -> Modifier.border(2.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                                                        else -> Modifier
                                                    }
                                                )
                                                .solitaireDragOrTap(
                                                    key = "py_waste_${wTop.id}_${pyWaste.size}",
                                                    enabled = true,
                                                    kind = "py",
                                                    pile = -1,
                                                    cardIdx = 0,
                                                    cardWidth = pyW,
                                                    cardsProvider = { pyWaste.lastOrNull()?.let { listOf(it) } ?: emptyList() },
                                                    sourceRectProvider = { solSourceBounds[wTag] },
                                                    onDragStart = { pyFirstSel = -1; solDrag = it },
                                                    onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                    onDragEnd = { sess ->
                                                        solDrag = null
                                                        val curCard = pyWaste.lastOrNull()
                                                        if (curCard != null && CasinoSolitaireEngine.pyramidValue(curCard.rank) == 13 && sess.dy < -32f) {
                                                            pyTap(-1)
                                                        } else {
                                                            val target = findBestDropTarget(sess.center, solDropBounds, { t ->
                                                                val ti = t.removePrefix("py:").toIntOrNull() ?: return@findBestDropTarget false
                                                                ti >= 0 && pyIsAvailable(ti) && curCard != null &&
                                                                    pyCardAt(ti)?.let { CasinoSolitaireEngine.pyramidValue(it.rank) + CasinoSolitaireEngine.pyramidValue(curCard.rank) == 13 } == true
                                                            }, snapPx)
                                                            if (target != null) pyTryPair(-1, target.removePrefix("py:").toInt())
                                                            else pyFirstSel = null
                                                        }
                                                    },
                                                    onDragCancel = { solDrag = null },
                                                    onTap = { pyTap(-1) }
                                                )
                                        ) { OriginalPlayingCardView(wTop, true, true, cardWidth = pyW) }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = Color.Black.copy(alpha = 0.22f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                            modifier = Modifier.size(pyW, pyW * 1.46f)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("EMPTY", color = Color.White.copy(alpha = 0.35f), fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameMode.TRIPEAKS, GameMode.GOLF -> {
                        val isTri = gameMode == GameMode.TRIPEAKS
                        val cols = if (isTri) 6 else 7
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val tpW = ((maxWidth - 28.dp) / cols).coerceIn(38.dp, 54.dp)
                            val cardH = tpW * 1.46f
                            val maxRows = if (isTri) 4 else 5
                            // Dynamic vertical spacing so stacked rows stay crisp & readable without cramming or leaving half the felt empty
                            val reservedH = cardH + 106.dp
                            val availTableauH = (maxHeight - reservedH).coerceAtLeast(cardH * 1.45f)
                            val stepDp = ((availTableauH - cardH) / (maxRows - 1).coerceAtLeast(1))
                                .coerceIn(tpW * 0.44f, tpW * 0.72f)
                            val colOverlap = -(cardH - stepDp)
                            val wasteCardW = (tpW * 1.06f).coerceIn(42.dp, 58.dp)
                            val snapPx = with(solDensity) { (tpW * 1.15f).toPx() }
                            val activeDrag = solDrag
                            val draggedCard = activeDrag?.takeIf { it.kind == "tp" }?.cards?.firstOrNull()
                            val hoveredWaste = activeDrag != null &&
                                draggedCard != null &&
                                tpTopWaste != null &&
                                findBestDropTarget(
                                    activeDrag.center,
                                    solDropBounds,
                                    { t -> t == "tp_waste" && CasinoSolitaireEngine.isPlusMinusWrap(draggedCard.rank, tpTopWaste!!.rank) },
                                    snapPx
                                ) == "tp_waste"
                            fun playTpCard(idx: Int, card: PlayingCard) {
                                val top = tpTopWaste
                                if (top != null && CasinoSolitaireEngine.isPlusMinusWrap(card.rank, top.rank)) {
                                    tpTopWaste = card
                                    tpBoard = tpBoard.mapIndexed { i, x -> if (i == idx) null else x }
                                    chainScore += 10
                                    banner = "Played ${card.rank.label}${card.suit.symbol} · Chain $chainScore"
                                    CardSoundEngine.playCardSnap(saveState.soundEnabled)
                                    if (saveState.hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (tpBoard.all { it == null }) {
                                        juice.trigger(
                                            ribbon = "${gameMode.title.uppercase()}!",
                                            badge = "SCORE $chainScore",
                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                            points = chainScore.coerceAtLeast(1),
                                            accent = DeckColors.GoldAccent,
                                            isPlayer = true,
                                            tier = JuiceTier.SLAM,
                                            fromKey = "arena",
                                            toKey = "seat_0",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                        finishMatch(true, "Cleared ${gameMode.title}! Score: $chainScore", playOutcomeSound = false)
                                    } else if (chainScore >= 30 && chainScore % 30 == 0) {
                                        juice.trigger(
                                            ribbon = "CHAIN!",
                                            badge = "$chainScore PTS",
                                            actor = saveState.playerName.substringBefore(" ").uppercase(),
                                            points = chainScore,
                                            accent = DeckColors.EmeraldHighlight,
                                            isPlayer = true,
                                            tier = JuiceTier.MEDIUM,
                                            fromKey = "arena",
                                            soundEnabled = saveState.soundEnabled,
                                            showScorePill = false
                                        )
                                    }
                                } else {
                                    banner = "${card.rank.label}${card.suit.symbol} needs ±1 of ${top?.rank?.label ?: ""}"
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .heightIn(min = maxHeight)
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (maxHeight > 420.dp) 22.dp else 10.dp, Alignment.CenterVertically)
                            ) {
                                Text(
                                    "Chain: $chainScore · Tap or drop ±1 card on Waste",
                                    color = DeckColors.GoldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    for (c in 0 until cols) {
                                        val colIndices = (c until tpBoard.size step cols).toList()
                                        val activeIdx = colIndices.lastOrNull { tpBoard[it] != null }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(colOverlap)
                                        ) {
                                            colIndices.forEach { idx ->
                                                val card = tpBoard[idx]
                                                if (card != null) {
                                                    val isBottom = idx == activeIdx
                                                    val canPlay = isBottom && tpTopWaste != null && CasinoSolitaireEngine.isPlusMinusWrap(card.rank, tpTopWaste!!.rank)
                                                    val isDrag = activeDrag?.kind == "tp" && activeDrag.pile == idx
                                                    val srcKey = "tp_$idx"
                                                    Box(
                                                        modifier = Modifier
                                                            .onGloballyPositioned { coords ->
                                                                if (coords.isAttached && isBottom) solSourceBounds[srcKey] = coords.boundsInRoot()
                                                            }
                                                            .graphicsLayer {
                                                                alpha = if (isDrag) 0.2f else 1f
                                                            }
                                                            .then(
                                                                if (canPlay) Modifier.border(2.2.dp, DeckColors.EmeraldHighlight, RoundedCornerShape(8.dp))
                                                                else Modifier
                                                            )
                                                            .then(
                                                                if (isBottom) {
                                                                    Modifier.solitaireDragOrTap(
                                                                        key = "tp_${idx}_${card.id}",
                                                                        enabled = true,
                                                                        kind = "tp",
                                                                        pile = idx,
                                                                        cardIdx = 0,
                                                                        cardWidth = tpW,
                                                                        cardsProvider = { listOf(card) },
                                                                        sourceRectProvider = { solSourceBounds[srcKey] },
                                                                        onDragStart = { solDrag = it },
                                                                        onDragMove = { dx, dy -> solDrag = solDrag?.copy(dx = dx, dy = dy) },
                                                                        onDragEnd = { sess ->
                                                                            solDrag = null
                                                                            val overWaste = findBestDropTarget(
                                                                                sess.center,
                                                                                solDropBounds,
                                                                                { t -> t == "tp_waste" },
                                                                                snapPx
                                                                            ) == "tp_waste"
                                                                            if (overWaste) playTpCard(idx, card)
                                                                        },
                                                                        onDragCancel = { solDrag = null },
                                                                        onTap = { playTpCard(idx, card) }
                                                                    )
                                                                } else Modifier
                                                            )
                                                    ) {
                                                        OriginalPlayingCardView(
                                                            card = card,
                                                            isPlayable = canPlay,
                                                            isCompactTrick = isBottom,
                                                            cardWidth = tpW,
                                                            isMuted = !isBottom,
                                                            compactSolitaireStack = !isBottom
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.clickable(enabled = tpStock.isNotEmpty()) {
                                                solDrag = null
                                                CardSoundEngine.playCardFlip(saveState.soundEnabled)
                                                tpTopWaste = tpStock.first()
                                                tpStock = tpStock.drop(1)
                                            }
                                        ) {
                                            AnimatedStockPile(
                                                count = tpStock.size,
                                                cardBack = saveState.cardBack,
                                                cardWidth = wasteCardW,
                                                highlight = tpStock.isNotEmpty()
                                            )
                                        }
                                        AnimatedPileCountText(
                                            text = if (tpStock.isNotEmpty()) "Stock (${tpStock.size})" else "Empty",
                                            color = if (tpStock.isNotEmpty()) DeckColors.GoldAccent else Color.White.copy(alpha = 0.55f)
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        tpTopWaste?.let { wasteCard ->
                                            Box(
                                                modifier = Modifier
                                                    .onGloballyPositioned { coords ->
                                                        if (coords.isAttached) solDropBounds["tp_waste"] = coords.boundsInRoot()
                                                    }
                                                    .then(
                                                        if (hoveredWaste) Modifier.border(2.5.dp, DeckColors.GoldAccent, RoundedCornerShape(8.dp))
                                                        else Modifier
                                                    )
                                            ) {
                                                OriginalPlayingCardView(
                                                    card = wasteCard,
                                                    isPlayable = true,
                                                    isCompactTrick = true,
                                                    cardWidth = wasteCardW
                                                )
                                            }
                                        }
                                        AnimatedPileCountText(
                                            text = "Waste (±1)",
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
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

                // Unclipped floating drag preview for Solitaire / Spider / FreeCell / Pyramid / TriPeaks / Golf
                val dragSess = solDrag
                if (dragSess != null && dragSess.startRootCenter != Offset.Zero) {
                    val stackStep = -(dragSess.cardWidth * 0.90f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .zIndex(30f)
                            .offset {
                                IntOffset(
                                    (dragSess.center.x - solBoardOrigin.x - dragSess.halfW).roundToInt(),
                                    (dragSess.center.y - solBoardOrigin.y - dragSess.halfH).roundToInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = 1.07f
                                scaleY = 1.07f
                            }
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(stackStep)
                        ) {
                            dragSess.cards.forEach { draggedCard ->
                                Box(modifier = Modifier.border(2.dp, DeckColors.GoldAccent, RoundedCornerShape(9.dp))) {
                                    OriginalPlayingCardView(
                                        draggedCard,
                                        isPlayable = true,
                                        isCompactTrick = true,
                                        cardWidth = dragSess.cardWidth,
                                        compactSolitaireStack = dragSess.cards.size > 1
                                    )
                                }
                            }
                        }
                        if (dragSess.cards.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = DeckColors.GoldAccent,
                                border = BorderStroke(1.2.dp, Color(0xFF1A1205)),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 8.dp, y = (-8).dp)
                            ) {
                                Text(
                                    text = "×${dragSess.cards.size}",
                                    color = DeckColors.InkDark,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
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
                title = "${gameMode.title} · Rules",
                guide = gameMode.ruleInfo(),
                onDismiss = { rulesOpen = false }
            )
        }

        solStuckReason?.let { stuckDetail ->
            if (summaryInfo == null) {
                val canUndoGame = when (gameMode) {
                    GameMode.SOLITAIRE -> klUndo.isNotEmpty()
                    GameMode.SPIDER -> spUndo.isNotEmpty()
                    GameMode.FREECELL -> fcUndo.isNotEmpty()
                    else -> false
                }
                val undoFromDialog: (() -> Unit)? = if (canUndoGame) {
                    {
                        solDrag = null
                        solStuckReason = null
                        when (gameMode) {
                            GameMode.SOLITAIRE -> {
                                val prev = klUndo.lastOrNull()
                                if (prev != null) {
                                    klRedo = (klRedo + KlSnapshot(klCols, klStock, klWaste, klFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                    klUndo = klUndo.dropLast(1)
                                    klCols = prev.cols; klStock = prev.stock; klWaste = prev.waste; klFoundations = prev.foundations
                                    solMoves += 1
                                    klAutoPaused = true; klAutoAligning = false
                                    klNoProgressRecycles = 0
                                    klSel = null; banner = "Undid last move · Try another line"
                                }
                            }
                            GameMode.SPIDER -> {
                                val prev = spUndo.lastOrNull()
                                if (prev != null) {
                                    spRedo = (spRedo + SpSnapshot(spCols, spStock, spCompleted)).takeLast(MAX_SOL_UNDO_STEPS)
                                    spUndo = spUndo.dropLast(1)
                                    spCols = prev.cols; spStock = prev.stock; spCompleted = prev.completed
                                    spFlipCardId = null; spDealWaveIds = emptyMap()
                                    solMoves += 1
                                    spAutoPaused = true; spAutoAligning = false
                                    spSel = null; banner = "Undid last move · Try another line"
                                }
                            }
                            GameMode.FREECELL -> {
                                val prev = fcUndo.lastOrNull()
                                if (prev != null) {
                                    fcRedo = (fcRedo + FcSnapshot(fcCols, fcCells, fcFoundations)).takeLast(MAX_SOL_UNDO_STEPS)
                                    fcUndo = fcUndo.dropLast(1)
                                    fcCols = prev.cols; fcCells = prev.cells; fcFoundations = prev.foundations
                                    solMoves += 1
                                    fcAutoPaused = true; fcAutoAligning = false
                                    fcSel = null; banner = "Undid last move · Try another line"
                                }
                            }
                            else -> {}
                        }
                        CardSoundEngine.playCardUndo(saveState.soundEnabled)
                    }
                } else null
                ParlorResultDialog(
                    won = false,
                    badgeOverride = "GAME OVER",
                    title = "No Moves Left!",
                    detail = stuckDetail,
                    playAgainLabel = "New Deal",
                    onUndo = undoFromDialog,
                    undoLabel = "Undo Last Move",
                    onPlayAgain = {
                        if (!solLossRecorded) {
                            solLossRecorded = true
                            onMatchFinished(false)
                        }
                        solStuckReason = null
                        clearSavedAndStartFreshDeal()
                    },
                    onLobby = {
                        if (!solLossRecorded) {
                            solLossRecorded = true
                            onMatchFinished(false)
                        }
                        skipAutoSave.set(true)
                        SoloGameResumeStore.clear(context, gameMode)
                        onExitLobby()
                    }
                )
            }
        }

        summaryInfo?.let { (won, detail) ->
            ParlorResultDialog(
                won = won,
                title = if (won) "${gameMode.title} Victory!" else "${gameMode.title} Complete",
                detail = detail,
                showdownHands = summaryShowdown,
                communityCards = summaryBoard,
                onPlayAgain = { clearSavedAndStartFreshDeal() },
                onLobby = onExitLobby
            )
        }
}

private data class SolSel(
    val kind: String,
    val pile: Int,
    val cardIdx: Int = 0
)

private data class SolDragSession(
    val kind: String,
    val pile: Int,
    val cardIdx: Int,
    val cards: List<PlayingCard>,
    val cardWidth: Dp,
    val startRootCenter: Offset,
    val dx: Float,
    val dy: Float,
    val halfW: Float,
    val halfH: Float
) {
    val center: Offset get() = Offset(startRootCenter.x + dx, startRootCenter.y + dy)
}

private fun distSqToRect(p: Offset, r: Rect): Float {
    val cx = p.x.coerceIn(r.left, r.right)
    val cy = p.y.coerceIn(r.top, r.bottom)
    val dx = p.x - cx
    val dy = p.y - cy
    return dx * dx + dy * dy
}

private fun findBestDropTarget(
    drop: Offset,
    bounds: Map<String, Rect>,
    isLegal: (String) -> Boolean,
    maxSnapPx: Float
): String? {
    fun priority(tag: String): Int = when {
        tag.startsWith("found:") -> 0
        tag.startsWith("cell:") || tag.startsWith("py:") -> 1
        else -> 2
    }
    var bestHit: String? = null
    var bestHitPrio = Int.MAX_VALUE
    var bestHitDist = Float.MAX_VALUE
    val maxSnapSq = maxSnapPx * maxSnapPx
    var bestSnap: String? = null
    var bestSnapDist = maxSnapSq
    for ((tag, rect) in bounds) {
        if (!isLegal(tag)) continue
        if (rect.inflate(20f).contains(drop)) {
            val prio = priority(tag)
            val dx = drop.x - rect.center.x
            val dy = drop.y - rect.center.y
            val d = dx * dx + dy * dy
            if (prio < bestHitPrio || (prio == bestHitPrio && d < bestHitDist)) {
                bestHit = tag
                bestHitPrio = prio
                bestHitDist = d
            }
        } else {
            val d = distSqToRect(drop, rect)
            if (d < bestSnapDist) {
                bestSnap = tag
                bestSnapDist = d
            }
        }
    }
    return bestHit ?: bestSnap
}

@Composable
private fun Modifier.solitaireDragOrTap(
    key: Any,
    enabled: Boolean,
    kind: String,
    pile: Int,
    cardIdx: Int,
    cardWidth: Dp,
    cardsProvider: () -> List<PlayingCard>,
    sourceRectProvider: () -> Rect?,
    onDragStart: (SolDragSession) -> Unit,
    onDragMove: (Float, Float) -> Unit,
    onDragEnd: (SolDragSession) -> Unit,
    onDragCancel: () -> Unit,
    onTap: () -> Unit,
    holdGroupStartProvider: (() -> Int?)? = null,
    holdGroupCardsProvider: ((Int) -> List<PlayingCard>)? = null,
    holdGroupRectProvider: ((Int) -> Rect?)? = null,
    onHoldGroupStart: ((SolDragSession) -> Unit)? = null,
    onHoldGroupRelease: ((SolDragSession) -> Unit)? = null
): Modifier {
    val viewConfig = LocalViewConfiguration.current
    val latestEnabled by rememberUpdatedState(enabled)
    val latestKind by rememberUpdatedState(kind)
    val latestPile by rememberUpdatedState(pile)
    val latestCardIdx by rememberUpdatedState(cardIdx)
    val latestCardWidth by rememberUpdatedState(cardWidth)
    val latestCards by rememberUpdatedState(cardsProvider)
    val latestRect by rememberUpdatedState(sourceRectProvider)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragMove by rememberUpdatedState(onDragMove)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestHoldStart by rememberUpdatedState(holdGroupStartProvider)
    val latestHoldCards by rememberUpdatedState(holdGroupCardsProvider)
    val latestHoldRect by rememberUpdatedState(holdGroupRectProvider)
    val latestOnHoldStart by rememberUpdatedState(onHoldGroupStart)
    val latestOnHoldRelease by rememberUpdatedState(onHoldGroupRelease)
    return this.pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            if (!latestEnabled) return@awaitEachGesture
            down.consume()
            var totalDx = 0f
            var totalDy = 0f
            var activeSession: SolDragSession? = null
            var heldGroupMode = false
            var movedAfterHold = false
            var holdChecked = false
            var finished = false
            val slop = (viewConfig.touchSlop * 0.6f).coerceAtLeast(8f)
            val holdTimeoutMs = 210L
            try {
                while (true) {
                    val canHoldGrab = !holdChecked &&
                        activeSession == null &&
                        latestHoldStart != null &&
                        latestHoldCards != null &&
                        latestOnHoldStart != null &&
                        hypot(totalDx.toDouble(), totalDy.toDouble()) <= slop
                    val event = if (canHoldGrab) {
                        withTimeoutOrNull(holdTimeoutMs) { awaitPointerEvent() }
                    } else {
                        awaitPointerEvent()
                    }
                    if (event == null) {
                        holdChecked = true
                        // Pointer stayed still past hold timeout — grab full connected same-suit run!
                        val groupStart = latestHoldStart?.invoke()
                        if (groupStart != null) {
                            val groupCards = latestHoldCards?.invoke(groupStart).orEmpty()
                            if (groupCards.size > 1) {
                                val gRect = latestHoldRect?.invoke(groupStart) ?: latestRect()
                                val sess = SolDragSession(
                                    kind = latestKind,
                                    pile = latestPile,
                                    cardIdx = groupStart,
                                    cards = groupCards,
                                    cardWidth = latestCardWidth,
                                    startRootCenter = gRect?.center ?: Offset.Zero,
                                    dx = totalDx,
                                    dy = totalDy,
                                    halfW = (gRect?.width ?: 90f) * 0.5f,
                                    halfH = (gRect?.height ?: 130f) * 0.5f
                                )
                                activeSession = sess
                                heldGroupMode = true
                                latestOnHoldStart?.invoke(sess)
                                continue
                            }
                        }
                        // Not a multi-card run; continue normal gesture tracking without timeout
                        continue
                    }
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        val sess = activeSession
                        finished = true
                        if (sess != null) {
                            if (heldGroupMode && !movedAfterHold) {
                                latestOnHoldRelease?.invoke(sess.copy(dx = totalDx, dy = totalDy))
                            } else {
                                latestOnDragEnd(sess.copy(dx = totalDx, dy = totalDy))
                            }
                        } else {
                            latestOnTap()
                        }
                        break
                    }
                    val d = change.positionChange()
                    totalDx += d.x
                    totalDy += d.y
                    if (activeSession == null) {
                        if (hypot(totalDx.toDouble(), totalDy.toDouble()) > slop) {
                            val cards = latestCards()
                            if (cards.isNotEmpty()) {
                                val rect = latestRect()
                                val sess = SolDragSession(
                                    kind = latestKind,
                                    pile = latestPile,
                                    cardIdx = latestCardIdx,
                                    cards = cards,
                                    cardWidth = latestCardWidth,
                                    startRootCenter = rect?.center ?: Offset.Zero,
                                    dx = totalDx,
                                    dy = totalDy,
                                    halfW = (rect?.width ?: 90f) * 0.5f,
                                    halfH = (rect?.height ?: 130f) * 0.5f
                                )
                                activeSession = sess
                                latestOnDragStart(sess)
                            }
                            change.consume()
                        }
                    } else {
                        if (heldGroupMode && hypot(totalDx.toDouble(), totalDy.toDouble()) > slop) {
                            movedAfterHold = true
                        }
                        change.consume()
                        latestOnDragMove(totalDx, totalDy)
                    }
                }
            } finally {
                if (activeSession != null && !finished) {
                    latestOnDragCancel()
                }
            }
        }
    }
}
