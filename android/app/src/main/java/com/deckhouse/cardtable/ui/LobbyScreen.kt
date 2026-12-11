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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun LobbyScreen(
    saveState: LocalSaveState,
    difficulty: BotDifficulty,
    requestedPlayers: Int?,
    onSelectPlayerCount: (Int?) -> Unit,
    onSelectDifficulty: (BotDifficulty) -> Unit,
    onSelectCharacter: (CharacterAvatar) -> Unit,
    onToggleFavoriteGame: (GameMode) -> Unit,
    onLaunchGame: (GameMode) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenCustomize: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(GameCategory.ALL) }
    var selectedGroup by remember { mutableStateOf(OrientationGroup.ALL) }
    var infoMode by remember { mutableStateOf<GameMode?>(null) }
    var lobbyMood by remember { mutableStateOf(ToonMood.IDLE) }
    var showBubble by remember { mutableStateOf(false) }

    val seatOptions = remember { listOf<Int?>(null, 2, 3, 4, 5, 6, 8) }
    val rivalSample = remember(saveState.selectedCharacter) {
        CharacterAvatar.entries.filter { it != saveState.selectedCharacter }.take(3)
    }

    val games = remember(search, selectedCategory, selectedGroup, requestedPlayers, saveState.favoriteGames) {
        GameMode.entries.filter { mode ->
            val matchesSearch = search.isBlank() ||
                mode.title.contains(search, ignoreCase = true) ||
                mode.subtitle.contains(search, ignoreCase = true)
            val matchesCategory = when (selectedCategory) {
                GameCategory.ALL -> true
                GameCategory.FAVORITES -> mode.name in saveState.favoriteGames
                else -> mode.category == selectedCategory
            }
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
            matchesSearch && matchesCategory && matchesGroup && supportsSeatCount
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
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Player Profile Top Header (Real 2D Character + Profile & Studio Quick Actions)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenProfile() }
            ) {
                ToonCharacterHead(
                    avatar = saveState.selectedCharacter,
                    mood = lobbyMood,
                    isTurn = true,
                    accentColor = Color(saveState.selectedCharacter.accentHex),
                    size = 48.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = saveState.playerName,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${saveState.rankTier} · ELO ${saveState.elo} · ${saveState.chips} Chips",
                        color = DeckColors.EmeraldHighlight,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onOpenProfile,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = "Profile",
                        tint = DeckColors.GoldAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Profile", color = DeckColors.GoldAccent, fontSize = 11.sp, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onOpenCustomize,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = "Deck Studio",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        // 2. Interactive 2D Own Character & Clubhouse Hero Showcase
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = DeckColors.FeltSurface,
            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF144C38), DeckColors.FeltSurface)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        InteractiveToonStageBadge(
                            avatar = saveState.selectedCharacter,
                            mood = lobbyMood,
                            speech = if (showBubble) lobbyMood.lineFor(saveState.selectedCharacter) else null,
                            size = 64.dp,
                            onTapCharacter = {
                                val next = ToonMood.entries[(ToonMood.entries.indexOf(lobbyMood) + 1) % ToonMood.entries.size]
                                lobbyMood = next
                                showBubble = true
                            }
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = saveState.selectedCharacter.displayName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1
                            )
                            Text(
                                text = "${saveState.selectedCharacter.role} · Tap to emote",
                                color = DeckColors.GoldAccent,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${saveState.wins}W / ${saveState.matchesPlayed}M · ${saveState.winRatePercent}% Win Rate",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }

                    // Rival Character Strip (Tap any rival to switch your 2D character!)
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            rivalSample.forEach { alt ->
                                Box(
                                    modifier = Modifier.clickable {
                                        onSelectCharacter(alt)
                                        lobbyMood = ToonMood.HAPPY
                                        showBubble = true
                                    }
                                ) {
                                    ToonCharacterHead(
                                        avatar = alt,
                                        mood = ToonMood.IDLE,
                                        isTurn = false,
                                        accentColor = Color(alt.accentHex),
                                        size = 34.dp
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Tap to swap avatar",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 9.sp,
                            maxLines = 1
                        )
                    }
                }

                // Clean Gold Ribbon
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(listOf(DeckColors.GoldDark, DeckColors.GoldAccent, DeckColors.GoldDark)),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "63 CARD GAMES · ≤2P PORTRAIT · >2P LANDSCAPE",
                        color = DeckColors.InkDark,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // 3. Search Bar + Single-Line Difficulty Segmented Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(18.dp))
                },
                placeholder = { Text("Search 63 games...", fontSize = 12.sp, maxLines = 1) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Segmented Difficulty Bar (Single-line buttons — zero mid-word wrapping on Grandmaster!)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Black.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                BotDifficulty.entries.forEach { diff ->
                    val selected = diff == difficulty
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) DeckColors.GoldAccent else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectDifficulty(diff) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
                        ) {
                            Text(
                                text = diff.label,
                                color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.85f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 4. Category Tabs + Layout / Seat Selectors
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GameCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) DeckColors.GoldAccent else DeckColors.CardContainer,
                    border = BorderStroke(
                        1.dp,
                        if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier.clickable { selectedCategory = cat }
                ) {
                    Text(
                        text = if (cat == GameCategory.FAVORITES) "${cat.label} (${saveState.favoriteGames.size})" else cat.label,
                        color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.9f),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrientationGroup.entries.forEach { group ->
                val selected = group == selectedGroup
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) DeckColors.FeltSurface else Color.Black.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.clickable { selectedGroup = group }
                ) {
                    Text(
                        text = group.label,
                        color = if (selected) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Text("Seats:", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            seatOptions.forEach { seat ->
                val selected = seat == requestedPlayers
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.28f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.clickable { onSelectPlayerCount(seat) }
                ) {
                    Text(
                        text = if (seat == null) "Auto" else "${seat}P",
                        color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // 5. Game Grid with Rich Thumbnails (Adaptive min 290dp so phones show spacious non-breaking 1-col rows & tablets show 2-col!)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 290.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(games, key = { it.name }) { mode ->
                val isFav = mode.name in saveState.favoriteGames
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DeckColors.CardContainer,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.36f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLaunchGame(mode) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GameThumbnail(mode = mode)

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = mode.title,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = mode.subtitle,
                                color = DeckColors.EmeraldHighlight,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${mode.orientationTag(requestedPlayers)} · ${mode.defaultArrangeStyle().buttonLabel.removePrefix("Arrange: ")}",
                                color = DeckColors.GoldAccent.copy(alpha = 0.9f),
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { infoMode = mode },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = "Rules for ${mode.title}",
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavoriteGame(mode) },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "Favorite ${mode.title}",
                                    tint = DeckColors.GoldAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Quick Play Footer Bar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = DeckColors.FeltSurface,
            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f))
        ) {
            val favoriteQuickMode = remember(saveState.favoriteGames) {
                GameMode.entries.firstOrNull { it.name in saveState.favoriteGames } ?: GameMode.CHOKDI
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onLaunchGame(favoriteQuickMode) },
                    colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        "Quick Play ${favoriteQuickMode.title}",
                        color = DeckColors.InkDark,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenProfile,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f))
                ) {
                    Text("My Profile", color = DeckColors.GoldAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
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
