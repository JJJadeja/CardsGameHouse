package com.deckhouse.cardtable

import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.lifecycleScope
import com.deckhouse.cardtable.data.DeckCustomizationStore
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.data.TurnAlertWorker
import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.network.WifiLocalLobbyManager
import com.deckhouse.cardtable.ui.CardTableScreen
import com.deckhouse.cardtable.ui.DeckStudioScreen
import com.deckhouse.cardtable.ui.LobbyScreen
import com.deckhouse.cardtable.ui.LocalRoomTheme
import com.deckhouse.cardtable.ui.ParlorInfoDialog
import com.deckhouse.cardtable.ui.ProfileScreen
import com.deckhouse.cardtable.ui.theme.DeckhouseTheme
import kotlinx.coroutines.launch

enum class ScreenRoute { LOBBY, TABLE, PROFILE, CUSTOMIZE }

class MainActivity : ComponentActivity() {

    private lateinit var store: DeckCustomizationStore
    private lateinit var wifiManager: WifiLocalLobbyManager

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        store = DeckCustomizationStore(applicationContext)
        wifiManager = WifiLocalLobbyManager(applicationContext)

        setContent {
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            val saveState by store.stateFlow.collectAsState(initial = LocalSaveState())
            val discoveredTables by wifiManager.discoveredTables.collectAsState()

            var route by remember { mutableStateOf(ScreenRoute.LOBBY) }
            var selectedGame by remember { mutableStateOf(GameMode.SPADES) }
            var requestedPlayers by remember { mutableStateOf<Int?>(null) }
            var difficulty by remember { mutableStateOf(BotDifficulty.TACTICAL) }
            var wifiDialog by remember { mutableStateOf<String?>(null) }

            DisposableEffect(route, selectedGame, requestedPlayers) {
                requestedOrientation = when (route) {
                    ScreenRoute.TABLE -> {
                        if (selectedGame.isLandscapeOnly(requestedPlayers)) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR
                        }
                    }
                    else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
                onDispose {
                    requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            BackHandler(enabled = wifiDialog != null || route != ScreenRoute.LOBBY) {
                if (wifiDialog != null) {
                    wifiDialog = null
                } else {
                    route = ScreenRoute.LOBBY
                }
            }

            DeckhouseTheme {
                CompositionLocalProvider(LocalRoomTheme provides saveState.roomTheme) {
                AnimatedContent(
                    targetState = route,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                    label = "screen_transition"
                ) { current ->
                    when (current) {
                        ScreenRoute.LOBBY -> LobbyScreen(
                            saveState = saveState,
                            difficulty = difficulty,
                            requestedPlayers = requestedPlayers,
                            onSelectPlayerCount = { requestedPlayers = it },
                            onSelectDifficulty = { difficulty = it },
                            onSelectCharacter = { avatar ->
                                lifecycleScope.launch { store.saveSelectedCharacter(avatar) }
                            },
                            onToggleFavoriteGame = { mode ->
                                lifecycleScope.launch { store.toggleFavoriteGame(mode.name) }
                            },
                            onSavePerGameSettings = { mode, cfg ->
                                lifecycleScope.launch { store.savePerGameSettings(mode, cfg) }
                            },
                            onLaunchGame = { mode ->
                                selectedGame = mode
                                route = ScreenRoute.TABLE
                            },
                            onOpenProfile = { route = ScreenRoute.PROFILE },
                            onOpenCustomize = { route = ScreenRoute.CUSTOMIZE }
                        )

                        ScreenRoute.PROFILE -> ProfileScreen(
                            saveState = saveState,
                            onSaveName = { newName ->
                                lifecycleScope.launch { store.savePlayerName(newName) }
                            },
                            onSelectCharacter = { avatar ->
                                lifecycleScope.launch { store.saveSelectedCharacter(avatar) }
                            },
                            onLaunchFavorite = { mode ->
                                selectedGame = mode
                                route = ScreenRoute.TABLE
                            },
                            onOpenDeckStudio = { route = ScreenRoute.CUSTOMIZE },
                            onBack = { route = ScreenRoute.LOBBY }
                        )

                        ScreenRoute.TABLE -> {
                            var lastPlayerTapMs by remember(selectedGame) { mutableLongStateOf(0L) }
                            var matchTurnMsTotal by remember(selectedGame) { mutableLongStateOf(0L) }
                            var matchTurnCount by remember(selectedGame) { mutableIntStateOf(0) }

                            Box(
                                modifier = Modifier.pointerInput(selectedGame) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                        val now = android.os.SystemClock.elapsedRealtime()
                                        if (lastPlayerTapMs > 0L) {
                                            val delta = now - lastPlayerTapMs
                                            if (delta in 300L..15000L) {
                                                matchTurnMsTotal += delta
                                                matchTurnCount += 1
                                            }
                                        }
                                        lastPlayerTapMs = now
                                    }
                                }
                            ) {
                                CardTableScreen(
                                    widthSizeClass = widthSizeClass,
                                    gameMode = selectedGame,
                                    requestedPlayers = requestedPlayers,
                                    onSelectPlayerCount = { requestedPlayers = it },
                                    difficulty = difficulty,
                                    saveState = saveState,
                                    onHostWifi = {
                                        val code = "WIFI-${(1000..9999).random()}"
                                        lifecycleScope.launch {
                                            val port = wifiManager.hostTable(code)
                                            wifiDialog = "Hosting ${selectedGame.title} ($code) on local port $port"
                                        }
                                    },
                                    onJoinWifi = {
                                        wifiManager.startDiscovery()
                                        wifiDialog = if (discoveredTables.isEmpty()) {
                                            "Scanning local Wi-Fi for ${selectedGame.title} tables..."
                                        } else {
                                            "Found: ${discoveredTables.joinToString { it.serviceName }}"
                                        }
                                    },
                                    onMatchFinished = { won ->
                                        val recordedMs = matchTurnMsTotal
                                        val recordedTurns = matchTurnCount
                                        matchTurnMsTotal = 0L
                                        matchTurnCount = 0
                                        lastPlayerTapMs = 0L
                                        lifecycleScope.launch {
                                            store.saveMatchOutcome(
                                                won = won,
                                                gameMode = selectedGame,
                                                isDraw = false,
                                                turnMsTotal = recordedMs,
                                                turnCount = recordedTurns
                                            )
                                        }
                                        TurnAlertWorker.scheduleTurnAlert(applicationContext, selectedGame.title)
                                    },
                                    onExitLobby = { route = ScreenRoute.LOBBY }
                                )
                            }
                        }

                        ScreenRoute.CUSTOMIZE -> DeckStudioScreen(
                            saveState = saveState,
                            onSave = { felt, back, haptics, character, speed, pauseOnAction, timerOn, timerSec, soundOn, roomTheme ->
                                lifecycleScope.launch {
                                    store.saveCustomization(
                                        felt, back, haptics, character,
                                        speed, pauseOnAction, timerOn, timerSec, soundOn, roomTheme
                                    )
                                }
                            },
                            onBack = { route = ScreenRoute.LOBBY }
                        )
                    }
                }
                }

                wifiDialog?.let { info ->
                    ParlorInfoDialog(
                        title = "Local Wi-Fi Multiplayer",
                        body = info,
                        confirmLabel = "Open Table",
                        onConfirm = {
                            wifiDialog = null
                            route = ScreenRoute.TABLE
                        },
                        onDismiss = { wifiDialog = null }
                    )
                }
            }
        }
    }
}
