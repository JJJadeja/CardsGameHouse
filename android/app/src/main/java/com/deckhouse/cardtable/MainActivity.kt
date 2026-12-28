package com.deckhouse.cardtable

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.deckhouse.cardtable.data.CardSoundEngine
import com.deckhouse.cardtable.data.DeckCustomizationStore
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.data.TurnAlertWorker
import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.network.LocalNetMode
import com.deckhouse.cardtable.network.WifiLocalLobbyManager
import com.deckhouse.cardtable.ui.CardTableScreen
import com.deckhouse.cardtable.ui.DeckStudioScreen
import com.deckhouse.cardtable.ui.LobbyScreen
import com.deckhouse.cardtable.ui.LocalRoomTheme
import com.deckhouse.cardtable.ui.MultiplayerHubDialog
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
        volumeControlStream = AudioManager.STREAM_MUSIC
        CardSoundEngine.init(applicationContext)
        CrashGuard.install(applicationContext)
        store = DeckCustomizationStore(applicationContext)
        wifiManager = WifiLocalLobbyManager(applicationContext)

        setContent {
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            val saveState by store.stateFlow.collectAsState(initial = LocalSaveState())
            val discoveredTables by wifiManager.discoveredTables.collectAsState()

            var route by remember { mutableStateOf(ScreenRoute.LOBBY) }
            var selectedGame by remember { mutableStateOf(GameMode.SPADES) }
            var requestedPlayers by remember { mutableStateOf<Int?>(null) }
            var tablePlayersOverride by remember { mutableStateOf<Int?>(null) }
            var difficulty by remember { mutableStateOf(BotDifficulty.TACTICAL) }
            var wifiDialog by remember { mutableStateOf<String?>(null) }
            var savedCrashReport by remember { mutableStateOf(CrashGuard.readSavedCrash(this@MainActivity)) }
            var crashCopied by remember { mutableStateOf(false) }
            var multiplayerOpen by remember { mutableStateOf(false) }
            var hostedRoomCode by remember { mutableStateOf<String?>(null) }
            var hostedPort by remember { mutableStateOf<Int?>(null) }
            var localIps by remember { mutableStateOf<List<String>>(emptyList()) }
            var mpStatusMessage by remember { mutableStateOf<String?>(null) }
            var mpStatusIsError by remember { mutableStateOf(false) }
            var mpBusy by remember { mutableStateOf(false) }

            val effectiveTablePlayers = tablePlayersOverride
                ?: requestedPlayers
                ?: saveState.defaultPlayersFor(selectedGame)

            SideEffect {
                val label = when (route) {
                    ScreenRoute.TABLE -> "TABLE:${selectedGame.name}:${effectiveTablePlayers ?: selectedGame.defaultPlayers}P:room=${saveState.roomTheme.name}"
                    else -> route.name
                }
                CrashGuard.setContext(label)
            }

            DisposableEffect(route, selectedGame, effectiveTablePlayers) {
                requestedOrientation = when (route) {
                    ScreenRoute.TABLE -> {
                        if (selectedGame.isLandscapeOnly(effectiveTablePlayers)) {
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

            BackHandler(enabled = multiplayerOpen || wifiDialog != null || route != ScreenRoute.LOBBY) {
                when {
                    multiplayerOpen -> {
                        wifiManager.stopDiscovery()
                        multiplayerOpen = false
                    }
                    wifiDialog != null -> wifiDialog = null
                    else -> route = ScreenRoute.LOBBY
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
                                tablePlayersOverride = null
                                CrashGuard.setContext("TABLE:${mode.name}:${(requestedPlayers ?: saveState.defaultPlayersFor(mode) ?: mode.defaultPlayers)}P:room=${saveState.roomTheme.name}")
                                route = ScreenRoute.TABLE
                            },
                            onOpenMultiplayer = {
                                localIps = WifiLocalLobbyManager.getLocalIpv4Addresses()
                                mpStatusMessage = null
                                mpStatusIsError = false
                                multiplayerOpen = true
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
                                tablePlayersOverride = null
                                CrashGuard.setContext("TABLE:${mode.name}:${(requestedPlayers ?: saveState.defaultPlayersFor(mode) ?: mode.defaultPlayers)}P:room=${saveState.roomTheme.name}")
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
                                    requestedPlayers = effectiveTablePlayers,
                                    onSelectPlayerCount = { tablePlayersOverride = it },
                                    difficulty = difficulty,
                                    saveState = saveState,
                                    onHostWifi = {
                                        localIps = WifiLocalLobbyManager.getLocalIpv4Addresses()
                                        mpStatusMessage = null
                                        mpStatusIsError = false
                                        multiplayerOpen = true
                                    },
                                    onJoinWifi = {
                                        localIps = WifiLocalLobbyManager.getLocalIpv4Addresses()
                                        mpStatusMessage = null
                                        mpStatusIsError = false
                                        wifiManager.startDiscovery()
                                        multiplayerOpen = true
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

                if (multiplayerOpen) {
                    MultiplayerHubDialog(
                        saveState = saveState,
                        initialMode = selectedGame,
                        discoveredTables = discoveredTables,
                        hostedRoomCode = hostedRoomCode,
                        hostedPort = hostedPort,
                        localIps = localIps,
                        statusMessage = mpStatusMessage,
                        statusIsError = mpStatusIsError,
                        isBusy = mpBusy,
                        onRefreshIps = {
                            localIps = WifiLocalLobbyManager.getLocalIpv4Addresses()
                        },
                        onOpenHotspotSettings = {
                            WifiLocalLobbyManager.openHotspotSettings(this@MainActivity)
                        },
                        onHostTable = { mode, seats, netMode ->
                            val prefix = if (netMode == LocalNetMode.HOTSPOT) "HOT" else "WIFI"
                            val code = "$prefix-${(1000..9999).random()}"
                            mpBusy = true
                            mpStatusMessage = null
                            mpStatusIsError = false
                            lifecycleScope.launch {
                                runCatching {
                                    wifiManager.hostTable(code)
                                }.onSuccess { port ->
                                    hostedRoomCode = code
                                    hostedPort = port
                                    localIps = WifiLocalLobbyManager.getLocalIpv4Addresses()
                                    val ipHint = localIps.firstOrNull()
                                        ?: if (netMode == LocalNetMode.HOTSPOT) WifiLocalLobbyManager.COMMON_HOTSPOT_IP else "local IP"
                                    mpStatusMessage = "Hosting ${mode.title} (${seats}P). Share $ipHint:$port with friends."
                                    mpStatusIsError = false
                                }.onFailure { err ->
                                    mpStatusMessage = "Could not start host: ${err.message ?: "check Wi-Fi or Hotspot"}"
                                    mpStatusIsError = true
                                }
                                mpBusy = false
                            }
                        },
                        onStopHosting = {
                            wifiManager.stopHosting()
                            hostedRoomCode = null
                            hostedPort = null
                            mpStatusMessage = "Stopped hosting table."
                            mpStatusIsError = false
                        },
                        onStartDiscovery = {
                            wifiManager.startDiscovery()
                            mpStatusMessage = "Scanning same Wi-Fi network for Club Regale tables…"
                            mpStatusIsError = false
                        },
                        onJoinByAddress = { mode, seats, host, port ->
                            mpBusy = true
                            mpStatusMessage = "Connecting to $host:$port…"
                            mpStatusIsError = false
                            lifecycleScope.launch {
                                runCatching {
                                    wifiManager.joinTable(host, port).use { }
                                }.onSuccess {
                                    wifiManager.stopDiscovery()
                                    selectedGame = mode
                                    tablePlayersOverride = seats
                                    multiplayerOpen = false
                                    mpStatusMessage = null
                                    CrashGuard.setContext("TABLE:${mode.name}:${seats}P:room=${saveState.roomTheme.name}")
                                    route = ScreenRoute.TABLE
                                    wifiDialog = "Connected to host $host:$port for ${mode.title} (${seats}P)."
                                }.onFailure { err ->
                                    mpStatusMessage = "Unable to reach $host:$port — make sure both phones share the same Wi-Fi or Hotspot. (${err.message ?: "timeout"})"
                                    mpStatusIsError = true
                                }
                                mpBusy = false
                            }
                        },
                        onEnterTable = { mode, seats ->
                            wifiManager.stopDiscovery()
                            selectedGame = mode
                            tablePlayersOverride = seats
                            multiplayerOpen = false
                            CrashGuard.setContext("TABLE:${mode.name}:${seats}P:room=${saveState.roomTheme.name}")
                            route = ScreenRoute.TABLE
                        },
                        onDismiss = {
                            wifiManager.stopDiscovery()
                            multiplayerOpen = false
                        }
                    )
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

                savedCrashReport?.let { report ->
                    AlertDialog(
                        onDismissRequest = {
                            CrashGuard.clearSavedCrash(this@MainActivity)
                            savedCrashReport = null
                            crashCopied = false
                        },
                        containerColor = Color(0xFF1A1410),
                        titleContentColor = Color(0xFFF3D48A),
                        textContentColor = Color(0xFFE8DFCE),
                        title = {
                            Text(if (crashCopied) "Crash Log Copied" else "Last Crash Details")
                        },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = report,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        color = Color(0xFFE8DFCE)
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Club Regale Crash", report))
                                crashCopied = true
                            }) {
                                Text(if (crashCopied) "Copied!" else "Copy")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                CrashGuard.clearSavedCrash(this@MainActivity)
                                savedCrashReport = null
                                crashCopied = false
                            }) {
                                Text("Dismiss", color = Color(0xFFF3D48A))
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::wifiManager.isInitialized) {
            wifiManager.stopDiscovery()
            wifiManager.stopHosting()
        }
    }
}
