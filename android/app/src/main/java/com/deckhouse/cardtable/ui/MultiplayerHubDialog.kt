package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.network.DiscoveredWifiTable
import com.deckhouse.cardtable.network.LocalNetMode
import com.deckhouse.cardtable.network.WifiLocalLobbyManager
import com.deckhouse.cardtable.ui.theme.DeckColors

private enum class MultiplayerActionTab(val label: String) {
    HOST("Host Table"),
    JOIN("Join Table")
}

@Composable
fun MultiplayerHubDialog(
    saveState: LocalSaveState,
    initialMode: GameMode,
    discoveredTables: List<DiscoveredWifiTable>,
    hostedRoomCode: String?,
    hostedPort: Int?,
    localIps: List<String>,
    statusMessage: String?,
    statusIsError: Boolean,
    isBusy: Boolean,
    onRefreshIps: () -> Unit,
    onOpenHotspotSettings: () -> Unit,
    onHostTable: (GameMode, Int, LocalNetMode) -> Unit,
    onStopHosting: () -> Unit,
    onStartDiscovery: () -> Unit,
    onJoinByAddress: (GameMode, Int, String, Int) -> Unit,
    onEnterTable: (GameMode, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val multiplayerGames = remember {
        GameMode.entries
            .filter { it.isMultiplayer }
            .sortedBy { it.title.lowercase() }
    }
    var selectedGame by remember(initialMode) {
        mutableStateOf(
            if (initialMode.isMultiplayer) initialMode
            else multiplayerGames.firstOrNull { it.name in saveState.favoriteGames } ?: GameMode.CHOKDI
        )
    }
    val allowedSeats = remember(selectedGame) { selectedGame.allowedSeatCounts() }
    var seatCount by remember(selectedGame, saveState) {
        val preferred = saveState.defaultPlayersFor(selectedGame) ?: selectedGame.defaultPlayers
        mutableIntStateOf(
            if (preferred in allowedSeats) preferred else allowedSeats.first()
        )
    }
    var netMode by remember { mutableStateOf(LocalNetMode.WIFI) }
    var actionTab by remember { mutableStateOf(MultiplayerActionTab.HOST) }
    var ipInput by remember { mutableStateOf(WifiLocalLobbyManager.COMMON_HOTSPOT_IP) }
    var portInput by remember { mutableStateOf(WifiLocalLobbyManager.DEFAULT_PORT.toString()) }

    LaunchedEffect(netMode, actionTab) {
        if (netMode == LocalNetMode.HOTSPOT) {
            onRefreshIps()
        } else if (actionTab == MultiplayerActionTab.JOIN) {
            onStartDiscovery()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF150E0A),
            border = BorderStroke(1.8.dp, DeckColors.GoldAccent.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .heightIn(max = 720.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (netMode == LocalNetMode.HOTSPOT) Icons.Filled.WifiTethering else Icons.Filled.Wifi,
                                contentDescription = null,
                                tint = DeckColors.GoldAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "LOCAL MULTIPLAYER",
                                color = DeckColors.GoldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                        }
                        Text(
                            text = "Play With Friends Nearby",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF1E1510))
                            .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.30f), RoundedCornerShape(9.dp))
                            .clickable(onClick = onDismiss)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = DeckColors.GoldAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Connection Mode Toggle (Same Wi-Fi vs Phone Hotspot)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E1510),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.24f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LocalNetMode.entries.forEach { mode ->
                            val selected = mode == netMode
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) Color(0xFF0F3325) else Color.Transparent,
                                border = if (selected) BorderStroke(1.3.dp, DeckColors.GoldAccent) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        netMode = mode
                                        if (mode == LocalNetMode.HOTSPOT) {
                                            ipInput = WifiLocalLobbyManager.COMMON_HOTSPOT_IP
                                        }
                                    }
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (mode == LocalNetMode.HOTSPOT) Icons.Filled.WifiTethering else Icons.Filled.Wifi,
                                        contentDescription = null,
                                        tint = if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.65f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = mode.label,
                                        color = if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.78f),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // Multiplayer Game Picker
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Select Game",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp
                        )
                        Text(
                            text = "${selectedGame.minPlayers}–${selectedGame.maxPlayers}P · ${multiplayerGames.size} games",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 10.5.sp
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        multiplayerGames.forEach { mode ->
                            val selected = mode == selectedGame
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) Color(0xFF0F3325) else Color(0xFF1E1510),
                                border = BorderStroke(
                                    if (selected) 1.5.dp else 1.dp,
                                    if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.clickable { selectedGame = mode }
                            ) {
                                Text(
                                    text = mode.title.substringBefore(" ("),
                                    color = if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.85f),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Player Count Picker
                if (allowedSeats.size > 1) {
                    val savedDefault = saveState.defaultPlayersFor(selectedGame) ?: selectedGame.defaultPlayers
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "Players at Table  (Saved Default: ${savedDefault}P)",
                            color = Color.White.copy(alpha = 0.88f),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            allowedSeats.forEach { seats ->
                                val selected = seats == seatCount
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) DeckColors.GoldAccent else Color(0xFF1E1510),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier
                                        .widthIn(min = 50.dp)
                                        .clickable { seatCount = seats }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = "${seats}P",
                                            color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.86f),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.16f))

                // Host / Join Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MultiplayerActionTab.entries.forEach { tab ->
                        val selected = tab == actionTab
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) DeckColors.GoldAccent else Color(0xFF1E1510),
                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = if (selected) 1f else 0.28f)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { actionTab = tab }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 9.dp)
                            ) {
                                Text(
                                    text = tab.label,
                                    color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.86f),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                    }
                }

                if (actionTab == MultiplayerActionTab.HOST) {
                    // Host Flow
                    if (netMode == LocalNetMode.HOTSPOT) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1B140E),
                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "How to play via Phone Hotspot",
                                    color = DeckColors.GoldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "1. Turn on your Mobile Hotspot below.\n2. Ask friends to connect to your hotspot Wi-Fi.\n3. Tap Host Table and share the IP address & port.",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    lineHeight = 15.5.sp
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = onOpenHotspotSettings,
                                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Icon(Icons.Filled.Settings, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(5.dp))
                                        Text("Open Hotspot Settings", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = onRefreshIps,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh IP", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (hostedRoomCode != null && hostedPort != null) {
                        val displayIp = localIps.firstOrNull() ?: if (netMode == LocalNetMode.HOTSPOT) WifiLocalLobbyManager.COMMON_HOTSPOT_IP else "Checking IP..."
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF0E2B1F),
                            border = BorderStroke(1.4.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.8f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "TABLE READY TO JOIN",
                                    color = DeckColors.EmeraldHighlight,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "Room Code: $hostedRoomCode",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "Address: $displayIp : $hostedPort",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                if (localIps.size > 1) {
                                    Text(
                                        text = "Other IPs: ${localIps.drop(1).joinToString(", ")}",
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 10.sp
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                ) {
                                    Button(
                                        onClick = { onEnterTable(selectedGame, seatCount) },
                                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DeckColors.InkDark, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Enter Table", color = DeckColors.InkDark, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = onStopHosting,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                                    ) {
                                        Text("Stop", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        Button(
                            enabled = !isBusy,
                            onClick = { onHostTable(selectedGame, seatCount, netMode) },
                            colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Icon(
                                imageVector = if (netMode == LocalNetMode.HOTSPOT) Icons.Filled.WifiTethering else Icons.Filled.Router,
                                contentDescription = null,
                                tint = DeckColors.InkDark,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Host ${selectedGame.title.substringBefore(" (")} (${seatCount}P)",
                                color = DeckColors.InkDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    // Join Flow
                    if (netMode == LocalNetMode.WIFI) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Nearby Wi-Fi Tables",
                                    color = DeckColors.GoldAccent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                                TextButton(
                                    onClick = onStartDiscovery,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Scan", color = DeckColors.GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }

                            if (discoveredTables.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF1B140E),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Scanning same Wi-Fi network… or join directly by IP below.",
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(11.dp)
                                    )
                                }
                            } else {
                                discoveredTables.forEach { table ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF10281E),
                                        border = BorderStroke(1.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isBusy) {
                                                onJoinByAddress(selectedGame, seatCount, table.hostAddress, table.port)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(table.serviceName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                                Text("${table.hostAddress}:${table.port}", color = DeckColors.GoldAccent, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                                            }
                                            Text("Join →", color = DeckColors.EmeraldHighlight, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Direct IP / Hotspot Join
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (netMode == LocalNetMode.HOTSPOT) "Join Host's Hotspot IP" else "Or Join Directly by IP",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        if (netMode == LocalNetMode.HOTSPOT) {
                            Text(
                                text = "Connect this phone to the host's hotspot Wi-Fi first. Android hotspots usually use 192.168.43.1.",
                                color = Color.White.copy(alpha = 0.68f),
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = ipInput,
                                onValueChange = { ipInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                                label = { Text("Host IP", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1.7f)
                            )
                            OutlinedTextField(
                                value = portInput,
                                onValueChange = { portInput = it.filter(Char::isDigit).take(5) },
                                label = { Text("Port", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Button(
                            enabled = !isBusy && ipInput.isNotBlank() && (portInput.toIntOrNull() in 1..65535),
                            onClick = {
                                val port = portInput.toIntOrNull() ?: WifiLocalLobbyManager.DEFAULT_PORT
                                onJoinByAddress(selectedGame, seatCount, ipInput.trim(), port)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            Text(
                                text = if (isBusy) "Connecting…" else "Join by IP",
                                color = DeckColors.InkDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (statusIsError) Color(0xFF361818) else Color(0xFF102A20),
                        border = BorderStroke(
                            1.dp,
                            if (statusIsError) Color(0xFFE07070).copy(alpha = 0.65f) else DeckColors.EmeraldHighlight.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            color = if (statusIsError) Color(0xFFFFB5B5) else Color(0xFFC5F4DC),
                            fontSize = 11.sp,
                            lineHeight = 14.5.sp,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                        )
                    }
                }

                // Footer note
                Text(
                    text = "Tip: You can also launch ${selectedGame.title.substringBefore(" (")} (${seatCount}P) offline with smart bots anytime from the lobby.",
                    color = Color.White.copy(alpha = 0.48f),
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }
        }
    }
}
