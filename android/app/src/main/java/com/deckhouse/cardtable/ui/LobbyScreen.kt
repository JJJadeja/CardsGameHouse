package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.OrientationGroup
import com.deckhouse.cardtable.model.SeatTier
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun LobbyScreen(
    saveState: LocalSaveState,
    difficulty: BotDifficulty,
    requestedPlayers: Int?,
    onSelectPlayerCount: (Int?) -> Unit,
    onSelectDifficulty: (BotDifficulty) -> Unit,
    onLaunchGame: (GameMode) -> Unit,
    onOpenCustomize: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf(OrientationGroup.ALL) }
    var infoMode by remember { mutableStateOf<GameMode?>(null) }
    val seatOptions = remember { listOf<Int?>(null, 2, 3, 4, 5, 6, 8) }

    val games = remember(search, selectedGroup, requestedPlayers) {
        GameMode.entries.filter { mode ->
            val matchesSearch = search.isBlank() || mode.title.contains(search, ignoreCase = true)
            val tier = mode.effectiveTier(requestedPlayers)
            val matchesGroup = when (selectedGroup) {
                OrientationGroup.ALL -> true
                OrientationGroup.PORTRAIT_SOLO_2P -> tier == SeatTier.SOLO_2P
                OrientationGroup.LANDSCAPE_3_4P -> tier == SeatTier.TABLE_3_4P
                OrientationGroup.LANDSCAPE_5_PLUS -> tier == SeatTier.PARTY_5_PLUS
            }
            val supportsSeatCount = requestedPlayers == null ||
                (requestedPlayers in mode.allowedSeatCounts()) ||
                mode.maxPlayers == 1
            matchesSearch && matchesGroup && supportsSeatCount
        }.sortedWith { a, b ->
            val aLead = Regex("^\\d+").find(a.title)?.value?.toIntOrNull()
            val bLead = Regex("^\\d+").find(b.title)?.value?.toIntOrNull()
            when {
                aLead != null && bLead != null && aLead != bLead -> aLead.compareTo(bLead)
                else -> a.title.lowercase().compareTo(b.title.lowercase())
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeckColors.DeepBg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Player Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(DeckColors.GoldAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("♠", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Column {
                    Text(saveState.playerName.uppercase(), fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        "Offline Ready ✓ · ELO ${saveState.elo}",
                        color = DeckColors.EmeraldHighlight,
                        fontSize = 12.sp
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenCustomize,
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.5f))
            ) {
                Text("Customize", color = DeckColors.GoldAccent, fontSize = 12.sp)
            }
        }

        // Gold Ribbon
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(DeckColors.GoldDark, DeckColors.GoldAccent, DeckColors.GoldDark)),
                    RoundedCornerShape(12.dp)
                )
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "48 CARD GAMES · ≤2P PORTRAIT · >2P LANDSCAPE",
                color = DeckColors.InkDark,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search offline games...", fontSize = 13.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        // Layout Tier Filter Row (Portrait <=2P vs Landscape 3-4P vs Landscape 5-6+P)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OrientationGroup.entries.forEach { group ->
                FilterChip(
                    selected = group == selectedGroup,
                    onClick = { selectedGroup = group },
                    label = { Text(group.label, fontSize = 11.sp, maxLines = 1) }
                )
            }
        }

        // Dynamic Table Seat Count Selector + Bot Difficulty
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Seats:", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            seatOptions.forEach { seat ->
                FilterChip(
                    selected = seat == requestedPlayers,
                    onClick = { onSelectPlayerCount(seat) },
                    label = { Text(if (seat == null) "Auto" else "${seat}P", fontSize = 11.sp, maxLines = 1) }
                )
            }
        }

        // Difficulty Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BotDifficulty.entries.forEach { diff ->
                val selected = diff == difficulty
                FilterChip(
                    selected = selected,
                    onClick = { onSelectDifficulty(diff) },
                    label = { Text(diff.label, fontSize = 12.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2-Column Game Grid
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(games, key = { it.name }) { mode ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DeckColors.CardContainer,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLaunchGame(mode) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                mode.title.uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "Rules",
                                color = DeckColors.GoldAccent,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .clickable { infoMode = mode }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(mode.subtitle, color = DeckColors.EmeraldHighlight, fontSize = 11.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            mode.orientationTag(requestedPlayers),
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Bottom Quick Play Bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = DeckColors.FeltSurface,
            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onLaunchGame(GameMode.SPADES) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Play Solo vs AI", color = DeckColors.InkDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onOpenCustomize,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Deck Studio", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }

    infoMode?.let { mode ->
        val guide = mode.ruleInfo()
        AlertDialog(
            onDismissRequest = { infoMode = null },
            title = { Text("${mode.title} · Rules") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${mode.orientationTag(requestedPlayers)} · ${mode.subtitle}",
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
                Button(
                    onClick = {
                        infoMode = null
                        onLaunchGame(mode)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                ) {
                    Text("Play Now", color = DeckColors.InkDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { infoMode = null }) {
                    Text("Close")
                }
            }
        )
    }
}
