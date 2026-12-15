package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.R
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
    var filtersExpanded by remember { mutableStateOf(false) }
    var infoMode by remember { mutableStateOf<GameMode?>(null) }
    var lobbyMood by remember { mutableStateOf(ToonMood.IDLE) }
    var showBubble by remember { mutableStateOf(false) }

    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 640

    val seatOptions = remember { listOf<Int?>(null, 2, 3, 4, 5, 6, 8) }
    val rivalSample = remember(saveState.selectedCharacter) {
        val preferred = listOf(
            CharacterAvatar.FOUJI,
            CharacterAvatar.KANO,
            CharacterAvatar.BYTE,
            CharacterAvatar.RAJA_ROYAL,
            CharacterAvatar.CARD_KID
        )
        (preferred + CharacterAvatar.entries).distinct().filter { it != saveState.selectedCharacter }.take(4)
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

    val favoriteQuickMode = remember(saveState.favoriteGames) {
        GameMode.entries.firstOrNull { it.name in saveState.favoriteGames } ?: GameMode.CHOKDI
    }

    if (isLandscape) {
        // 2-Column Landscape Clubhouse: Parlor & Avatar Left, Full Game Grid & Filters Right
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(DeckColors.DeepBg)
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(0.41f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                LobbyHeaderRow(
                    saveState = saveState,
                    onOpenProfile = onOpenProfile,
                    onOpenCustomize = onOpenCustomize
                )
                LobbyParlorStage(
                    saveState = saveState,
                    rivalSample = rivalSample,
                    lobbyMood = lobbyMood,
                    showBubble = showBubble,
                    stageHeight = 160.dp,
                    onCycleMood = {
                        val next = ToonMood.entries[(ToonMood.entries.indexOf(lobbyMood) + 1) % ToonMood.entries.size]
                        lobbyMood = next
                        showBubble = true
                    },
                    onSelectCharacter = { avatarOption ->
                        onSelectCharacter(avatarOption)
                        lobbyMood = ToonMood.HAPPY
                        showBubble = true
                    }
                )
                LobbySearchBox(search = search, onSearchChange = { search = it })
            }

            Column(
                modifier = Modifier
                    .weight(0.59f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LobbyFiltersStrip(
                    difficulty = difficulty,
                    onSelectDifficulty = onSelectDifficulty,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    selectedGroup = selectedGroup,
                    onSelectGroup = { selectedGroup = it },
                    requestedPlayers = requestedPlayers,
                    seatOptions = seatOptions,
                    onSelectPlayerCount = onSelectPlayerCount,
                    favoriteCount = saveState.favoriteGames.size,
                    showAdvancedFilters = true,
                    onToggleAdvancedFilters = {}
                )
                LobbyGameGrid(
                    games = games,
                    requestedPlayers = requestedPlayers,
                    favoriteGames = saveState.favoriteGames,
                    minCellSize = 230.dp,
                    onLaunchGame = onLaunchGame,
                    onShowInfo = { infoMode = it },
                    onToggleFavorite = onToggleFavoriteGame,
                    modifier = Modifier.weight(1f)
                )
                LobbyQuickPlayBar(
                    favoriteQuickMode = favoriteQuickMode,
                    onLaunchGame = onLaunchGame
                )
            }
        }
    } else {
        // Compact Portrait Clubhouse: Slim Parlor + Collapsible Filters so >= 4.5 Game Cards Visible Immediately
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DeckColors.DeepBg)
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            LobbyHeaderRow(
                saveState = saveState,
                onOpenProfile = onOpenProfile,
                onOpenCustomize = onOpenCustomize
            )
            LobbyParlorStage(
                saveState = saveState,
                rivalSample = rivalSample,
                lobbyMood = lobbyMood,
                showBubble = showBubble,
                stageHeight = 144.dp,
                onCycleMood = {
                    val next = ToonMood.entries[(ToonMood.entries.indexOf(lobbyMood) + 1) % ToonMood.entries.size]
                    lobbyMood = next
                    showBubble = true
                },
                onSelectCharacter = { avatarOption ->
                    onSelectCharacter(avatarOption)
                    lobbyMood = ToonMood.HAPPY
                    showBubble = true
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LobbySearchBox(
                    search = search,
                    onSearchChange = { search = it },
                    modifier = Modifier.weight(1f)
                )
                val activeFiltersCount = (if (selectedGroup != OrientationGroup.ALL) 1 else 0) +
                    (if (requestedPlayers != null) 1 else 0)
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (filtersExpanded || activeFiltersCount > 0) DeckColors.GoldAccent.copy(alpha = 0.22f) else DeckColors.CardContainer,
                    border = BorderStroke(
                        1.dp,
                        if (filtersExpanded || activeFiltersCount > 0) DeckColors.GoldAccent else Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier
                        .height(44.dp)
                        .clickable { filtersExpanded = !filtersExpanded }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Filters",
                            tint = DeckColors.GoldAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (activeFiltersCount > 0) "${difficulty.label} ($activeFiltersCount)" else difficulty.label,
                            color = DeckColors.GoldAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            LobbyFiltersStrip(
                difficulty = difficulty,
                onSelectDifficulty = onSelectDifficulty,
                selectedCategory = selectedCategory,
                onSelectCategory = { selectedCategory = it },
                selectedGroup = selectedGroup,
                onSelectGroup = { selectedGroup = it },
                requestedPlayers = requestedPlayers,
                seatOptions = seatOptions,
                onSelectPlayerCount = onSelectPlayerCount,
                favoriteCount = saveState.favoriteGames.size,
                showAdvancedFilters = filtersExpanded,
                onToggleAdvancedFilters = { filtersExpanded = !filtersExpanded }
            )
            LobbyGameGrid(
                games = games,
                requestedPlayers = requestedPlayers,
                favoriteGames = saveState.favoriteGames,
                minCellSize = 290.dp,
                onLaunchGame = onLaunchGame,
                onShowInfo = { infoMode = it },
                onToggleFavorite = onToggleFavoriteGame,
                modifier = Modifier.weight(1f)
            )
            LobbyQuickPlayBar(
                favoriteQuickMode = favoriteQuickMode,
                onLaunchGame = onLaunchGame
            )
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

@Composable
private fun LobbyHeaderRow(
    saveState: LocalSaveState,
    onOpenProfile: () -> Unit,
    onOpenCustomize: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).clickable { onOpenProfile() }) {
            Text(
                text = "DECKHOUSE",
                fontWeight = FontWeight.Black,
                color = DeckColors.GoldAccent,
                fontSize = 14.5.sp,
                letterSpacing = 1.1.sp,
                maxLines = 1
            )
            Text(
                text = "${saveState.rankTier} · ELO ${saveState.elo} · ${saveState.chips} Chips",
                color = DeckColors.EmeraldHighlight,
                fontSize = 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            OutlinedButton(
                onClick = onOpenProfile,
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = "Profile",
                    tint = DeckColors.GoldAccent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Profile", color = DeckColors.GoldAccent, fontSize = 11.sp, maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = onOpenCustomize,
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.height(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = "Deck Studio",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun LobbyParlorStage(
    saveState: LocalSaveState,
    rivalSample: List<CharacterAvatar>,
    lobbyMood: ToonMood,
    showBubble: Boolean,
    stageHeight: Dp,
    onCycleMood: () -> Unit,
    onSelectCharacter: (CharacterAvatar) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${saveState.selectedCharacter.displayName} · ${saveState.wins}W/${saveState.matchesPlayed}M (${saveState.winRatePercent}%)",
                color = DeckColors.GoldAccent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "63 Games · Tap hero",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 10.sp,
                maxLines = 1
            )
        }

        // Grounded Parlor Backdrop + Characters Seated Cleanly Along Oval Rim (Zero Curtain Overlap!)
        Surface(
            shape = RoundedCornerShape(15.dp),
            color = Color(0xFF1A0B05),
            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(stageHeight)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(15.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.parlor_clubhouse_room),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x18000000),
                                    Color(0x28000000),
                                    Color(0xAA120703)
                                )
                            )
                        )
                )

                // Classic Hoyle Parlor Cast: Hero + 3 Rivals with unobscured busts & beveled nameplates around table rim
                val compactStage = stageHeight <= 146.dp
                val heroSize = if (compactStage) 56.dp else 64.dp
                val rivalSeatSize = if (compactStage) 44.dp else 50.dp
                val sideRivalSize = if (compactStage) 48.dp else 54.dp

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(
                            x = if (compactStage) 12.dp else 16.dp,
                            y = if (compactStage) (-28).dp else (-32).dp
                        )
                ) {
                    InteractiveToonStageBadge(
                        avatar = saveState.selectedCharacter,
                        mood = lobbyMood,
                        speech = if (showBubble) lobbyMood.lineFor(saveState.selectedCharacter) else null,
                        size = heroSize,
                        onTapCharacter = onCycleMood
                    )
                }

                rivalSample.getOrNull(0)?.let { northLeft ->
                    ParlorStageRivalSeat(
                        avatar = northLeft,
                        size = rivalSeatSize,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(
                                x = if (compactStage) (-44).dp else (-52).dp,
                                y = if (compactStage) (-54).dp else (-60).dp
                            )
                    )
                }

                rivalSample.getOrNull(1)?.let { northRight ->
                    ParlorStageRivalSeat(
                        avatar = northRight,
                        size = rivalSeatSize,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .offset(
                                x = if (compactStage) 44.dp else 52.dp,
                                y = if (compactStage) (-54).dp else (-60).dp
                            )
                    )
                }

                rivalSample.getOrNull(2)?.let { eastRival ->
                    ParlorStageRivalSeat(
                        avatar = eastRival,
                        size = sideRivalSize,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(
                                x = if (compactStage) (-12).dp else (-16).dp,
                                y = if (compactStage) (-28).dp else (-32).dp
                            )
                    )
                }

                Image(
                    painter = painterResource(id = R.drawable.parlor_card_table),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactStage) 76.dp else 88.dp)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .align(Alignment.BottomCenter)
                )
            }
        }

        // Gold Medallion Choose Avatar Strip + Mood Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CharacterAvatar.entries.forEach { avatarOption ->
                    val active = avatarOption == saveState.selectedCharacter
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (active) Color(0xFF17513A) else Color(0xFF092319))
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.42f),
                                shape = CircleShape
                            )
                            .clickable { onSelectCharacter(avatarOption) }
                    ) {
                        ToonCharacterHead(
                            avatar = avatarOption,
                            mood = ToonMood.IDLE,
                            isTurn = active,
                            accentColor = Color(avatarOption.accentHex),
                            size = 28.dp,
                            useSeatedPose = false
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color(0xFF082219),
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.5f)),
                modifier = Modifier.clickable(onClick = onCycleMood)
            ) {
                Text(
                    text = "Mood: ${lobbyMood.label}",
                    color = DeckColors.GoldAccent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LobbySearchBox(
    search: String,
    onSearchChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = search,
        onValueChange = onSearchChange,
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(17.dp))
        },
        placeholder = { Text("Search 63 games...", fontSize = 12.sp, maxLines = 1) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp)
    )
}

@Composable
private fun LobbyFiltersStrip(
    difficulty: BotDifficulty,
    onSelectDifficulty: (BotDifficulty) -> Unit,
    selectedCategory: GameCategory,
    onSelectCategory: (GameCategory) -> Unit,
    selectedGroup: OrientationGroup,
    onSelectGroup: (OrientationGroup) -> Unit,
    requestedPlayers: Int?,
    seatOptions: List<Int?>,
    onSelectPlayerCount: (Int?) -> Unit,
    favoriteCount: Int,
    showAdvancedFilters: Boolean,
    onToggleAdvancedFilters: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        // Category Tabs (Always Visible)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            GameCategory.entries.forEach { cat ->
                val selected = cat == selectedCategory
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (selected) DeckColors.GoldAccent else DeckColors.CardContainer,
                    border = BorderStroke(1.dp, if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.clickable { onSelectCategory(cat) }
                ) {
                    Text(
                        text = if (cat == GameCategory.FAVORITES) "${cat.label} ($favoriteCount)" else cat.label,
                        color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.9f),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp)
                    )
                }
            }
        }

        // Collapsible Difficulty + Layout + Seat Filters
        AnimatedVisibility(visible = showAdvancedFilters) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BotDifficulty.entries.forEach { diff ->
                            val selected = diff == difficulty
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (selected) DeckColors.GoldAccent else Color.Transparent,
                                modifier = Modifier.weight(1f).clickable { onSelectDifficulty(diff) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp)) {
                                    Text(
                                        text = diff.label,
                                        color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.85f),
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OrientationGroup.entries.forEach { group ->
                        val selected = group == selectedGroup
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) DeckColors.FeltSurface else Color.Black.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, if (selected) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.clickable { onSelectGroup(group) }
                        ) {
                            Text(
                                text = group.label,
                                color = if (selected) DeckColors.EmeraldHighlight else Color.White.copy(alpha = 0.78f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.5.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(3.dp))
                    Text("Seats:", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    seatOptions.forEach { seat ->
                        val selected = seat == requestedPlayers
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.clickable { onSelectPlayerCount(seat) }
                        ) {
                            Text(
                                text = if (seat == null) "Auto" else "${seat}P",
                                color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyGameGrid(
    games: List<GameMode>,
    requestedPlayers: Int?,
    favoriteGames: Set<String>,
    minCellSize: Dp,
    onLaunchGame: (GameMode) -> Unit,
    onShowInfo: (GameMode) -> Unit,
    onToggleFavorite: (GameMode) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = minCellSize),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        items(games, key = { it.name }) { mode ->
            val isFav = mode.name in favoriteGames
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = DeckColors.CardContainer,
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.36f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onLaunchGame(mode) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GameThumbnail(mode = mode)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = mode.title,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = mode.subtitle,
                            color = DeckColors.EmeraldHighlight,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${mode.orientationTag(requestedPlayers)} · ${mode.defaultArrangeStyle().buttonLabel.removePrefix("Arrange: ")}",
                            color = DeckColors.GoldAccent.copy(alpha = 0.9f),
                            fontWeight = FontWeight.Medium,
                            fontSize = 9.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onShowInfo(mode) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = "Rules for ${mode.title}",
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onToggleFavorite(mode) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorite ${mode.title}",
                                tint = DeckColors.GoldAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyQuickPlayBar(
    favoriteQuickMode: GameMode,
    onLaunchGame: (GameMode) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = DeckColors.FeltSurface,
        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f))
    ) {
        Button(
            onClick = { onLaunchGame(favoriteQuickMode) },
            colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp).height(34.dp)
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DeckColors.InkDark, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                "Quick Play · ${favoriteQuickMode.title}",
                color = DeckColors.InkDark,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ParlorStageRivalSeat(
    avatar: CharacterAvatar,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        modifier = modifier.widthIn(min = size + 10.dp, max = size + 24.dp)
    ) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .size(width = size + 6.dp, height = size * 0.86f)
                .clip(RoundedCornerShape(topStart = 9.dp, topEnd = 9.dp))
        ) {
            ParlorChairBack(
                isTurn = false,
                accentColor = Color(avatar.accentHex),
                modifier = Modifier.fillMaxSize()
            )
            ToonCharacterHead(
                avatar = avatar,
                mood = ToonMood.IDLE,
                isTurn = false,
                accentColor = Color(avatar.accentHex),
                size = size,
                useSeatedPose = true,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
        HoyleNameplatePlaque(
            text = avatar.displayName.substringBefore(" "),
            isTurn = false,
            compact = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
