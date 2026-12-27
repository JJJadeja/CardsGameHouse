package com.deckhouse.cardtable.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.data.SoloGameResumeStore
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors
import kotlinx.coroutines.delay

@Composable
fun LobbyScreen(
    saveState: LocalSaveState,
    difficulty: BotDifficulty,
    requestedPlayers: Int?,
    onSelectPlayerCount: (Int?) -> Unit,
    onSelectDifficulty: (BotDifficulty) -> Unit,
    onSelectCharacter: (CharacterAvatar) -> Unit,
    onToggleFavoriteGame: (GameMode) -> Unit,
    onSavePerGameSettings: (GameMode, PerGameSettings?) -> Unit = { _, _ -> },
    onLaunchGame: (GameMode) -> Unit,
    onOpenMultiplayer: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenCustomize: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(GameCategory.ALL) }
    var selectedGroup by remember { mutableStateOf(OrientationGroup.ALL) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var listExpanded by remember { mutableStateOf(false) }
    var infoMode by remember { mutableStateOf<GameMode?>(null) }
    var settingsMode by remember { mutableStateOf<GameMode?>(null) }
    var lobbyMood by remember { mutableStateOf(ToonMood.IDLE) }
    var showBubble by remember { mutableStateOf(false) }

    // Zero-gravity 3D floating card state: summons on swipe/action, drifts back into space after 5.5s idle
    var cardsVisible by remember { mutableStateOf(false) }
    var focusedIndex by remember { mutableIntStateOf(0) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var swapPulseKey by remember { mutableIntStateOf(0) }
    var swapDirection by remember { mutableIntStateOf(1) }

    val context = LocalContext.current
    var savedSoloModes by remember { mutableStateOf(SoloGameResumeStore.savedModes(context)) }
    DisposableEffect(context) {
        val lifecycle = (context as? LifecycleOwner)?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                savedSoloModes = SoloGameResumeStore.savedModes(context)
            }
        }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer) }
    }

    val config = LocalConfiguration.current
    val isLandscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE || config.screenWidthDp >= 640
    val isCompactLandscape = isLandscape && config.screenHeightDp < 540
    val seatOptions = remember { listOf<Int?>(null, 2, 3, 4, 5, 6, 8) }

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

    LaunchedEffect(games.size) {
        if (focusedIndex >= games.size) {
            focusedIndex = 0
        }
    }

    LaunchedEffect(cardsVisible, interactionNonce, searchOpen, infoMode, settingsMode, listExpanded) {
        if (cardsVisible && !searchOpen && infoMode == null && settingsMode == null && !listExpanded) {
            delay(5500)
            cardsVisible = false
        }
    }

    fun summonFloatingCards(resetIndex: Boolean = false) {
        if (resetIndex) focusedIndex = 0
        cardsVisible = true
        interactionNonce += 1
    }

    val favoriteQuickMode = remember(saveState.favoriteGames) {
        GameMode.entries.firstOrNull { it.name in saveState.favoriteGames } ?: GameMode.CHOKDI
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070403))
            .safeDrawingPadding()
    ) {
        // 1. Clean Top Header Bar (Search opens ONLY when tapping the Search icon)
        LobbyHeaderRow(
            saveState = saveState,
            searchOpen = searchOpen,
            filtersExpanded = filtersExpanded,
            difficulty = difficulty,
            activeFilterCount = (if (selectedGroup != OrientationGroup.ALL) 1 else 0) + (if (requestedPlayers != null) 1 else 0),
            onToggleSearch = {
                searchOpen = !searchOpen
                if (!searchOpen) {
                    search = ""
                } else {
                    summonFloatingCards()
                }
            },
            onToggleFilters = { filtersExpanded = !filtersExpanded },
            onOpenMultiplayer = onOpenMultiplayer,
            onOpenProfile = onOpenProfile,
            onOpenCustomize = onOpenCustomize,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (isCompactLandscape) 4.dp else 6.dp)
        )

        // Tap-to-Reveal Top Search Bar
        AnimatedVisibility(
            visible = searchOpen,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            LobbySearchBox(
                search = search,
                onSearchChange = { q ->
                    search = q
                    summonFloatingCards(resetIndex = true)
                },
                onClose = {
                    search = ""
                    searchOpen = false
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        // Optional Quick Difficulty & Seat Filter Strip (shown only when Tune icon tapped)
        AnimatedVisibility(
            visible = filtersExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            LobbyAdvancedFiltersBar(
                difficulty = difficulty,
                onSelectDifficulty = onSelectDifficulty,
                selectedGroup = selectedGroup,
                onSelectGroup = {
                    selectedGroup = it
                    summonFloatingCards(resetIndex = true)
                },
                requestedPlayers = requestedPlayers,
                seatOptions = seatOptions,
                onSelectPlayerCount = {
                    onSelectPlayerCount(it)
                    summonFloatingCards(resetIndex = true)
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        if (isCompactLandscape) {
            // Side-by-Side Phone Landscape Layout: Left Parlor Floating Stage + Right Character & Game Browser
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                ) {
                    ZeroGravityCardSpace(
                        feltTheme = saveState.feltTheme,
                        cardBack = saveState.cardBack,
                        isCarouselActive = cardsVisible,
                        swapPulseKey = swapPulseKey,
                        swapDirection = swapDirection,
                        modifier = Modifier.fillMaxSize()
                    )

                    FloatingGameShowcaseCarousel(
                        games = games,
                        focusedIndex = focusedIndex,
                        cardsVisible = cardsVisible,
                        favoriteGames = saveState.favoriteGames,
                        requestedPlayers = requestedPlayers,
                        isCompactHeight = true,
                        onSwipeActive = { summonFloatingCards() },
                        onChangeIndex = { nextIdx, dir ->
                            focusedIndex = nextIdx
                            swapDirection = dir
                            swapPulseKey += 1
                            summonFloatingCards()
                        },
                        onLaunchGame = onLaunchGame,
                        onShowInfo = { infoMode = it },
                        onToggleFavorite = onToggleFavoriteGame,
                        onOpenSettings = { settingsMode = it },
                        customizedModes = GameMode.entries.filter { saveState.hasActiveSpecificSettings(it) }.map { it.name }.toSet(),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                LandscapeRightGamesSidebar(
                    selectedCharacter = saveState.selectedCharacter,
                    mood = lobbyMood,
                    showBubble = showBubble,
                    games = games,
                    focusedIndex = focusedIndex,
                    cardsVisible = cardsVisible,
                    selectedCategory = selectedCategory,
                    favoriteCount = saveState.favoriteGames.size,
                    favoriteGames = saveState.favoriteGames,
                    favoriteQuickMode = favoriteQuickMode,
                    requestedPlayers = requestedPlayers,
                    onTapActiveCharacter = {
                        val next = ToonMood.entries[(ToonMood.entries.indexOf(lobbyMood) + 1) % ToonMood.entries.size]
                        lobbyMood = next
                        showBubble = true
                    },
                    onSelectCharacter = { avatarOption ->
                        onSelectCharacter(avatarOption)
                        lobbyMood = ToonMood.HAPPY
                        showBubble = true
                    },
                    onSelectCategory = { cat ->
                        selectedCategory = cat
                        summonFloatingCards(resetIndex = true)
                    },
                    onSelectAndLaunchGame = onLaunchGame,
                    onFocusInFloating = { idx ->
                        val step = if (idx >= focusedIndex) 1 else -1
                        swapDirection = step
                        swapPulseKey += 1
                        focusedIndex = idx
                        summonFloatingCards()
                    },
                    onShowInfo = { infoMode = it },
                    onToggleFavorite = onToggleFavoriteGame,
                    onOpenSettings = { settingsMode = it },
                    customizedModes = GameMode.entries.filter { saveState.hasActiveSpecificSettings(it) }.map { it.name }.toSet(),
                    savedSoloModes = savedSoloModes,
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight()
                )
            }
        } else {
            // Portrait / Tall Screen Layout: Full-Width Floating Stage -> Character Pill Bar -> Bottom Dock
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                ZeroGravityCardSpace(
                    feltTheme = saveState.feltTheme,
                    cardBack = saveState.cardBack,
                    isCarouselActive = cardsVisible,
                    swapPulseKey = swapPulseKey,
                    swapDirection = swapDirection,
                    modifier = Modifier.fillMaxSize()
                )

                FloatingGameShowcaseCarousel(
                    games = games,
                    focusedIndex = focusedIndex,
                    cardsVisible = cardsVisible,
                    favoriteGames = saveState.favoriteGames,
                    requestedPlayers = requestedPlayers,
                    isCompactHeight = isLandscape || listExpanded,
                    onSwipeActive = { summonFloatingCards() },
                    onChangeIndex = { nextIdx, dir ->
                        focusedIndex = nextIdx
                        swapDirection = dir
                        swapPulseKey += 1
                        summonFloatingCards()
                    },
                    onLaunchGame = onLaunchGame,
                    onShowInfo = { infoMode = it },
                    onToggleFavorite = onToggleFavoriteGame,
                    onOpenSettings = { settingsMode = it },
                    customizedModes = GameMode.entries.filter { saveState.hasActiveSpecificSettings(it) }.map { it.name }.toSet(),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            LobbyCharacterPillBar(
                selectedCharacter = saveState.selectedCharacter,
                mood = lobbyMood,
                showBubble = showBubble,
                isLandscape = isLandscape,
                onTapActive = {
                    val next = ToonMood.entries[(ToonMood.entries.indexOf(lobbyMood) + 1) % ToonMood.entries.size]
                    lobbyMood = next
                    showBubble = true
                },
                onSelectCharacter = { avatarOption ->
                    onSelectCharacter(avatarOption)
                    lobbyMood = ToonMood.HAPPY
                    showBubble = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )

            BottomGamesListDock(
                games = games,
                focusedIndex = focusedIndex,
                cardsVisible = cardsVisible,
                selectedCategory = selectedCategory,
                favoriteCount = saveState.favoriteGames.size,
                favoriteGames = saveState.favoriteGames,
                favoriteQuickMode = favoriteQuickMode,
                requestedPlayers = requestedPlayers,
                listExpanded = listExpanded,
                isLandscape = isLandscape,
                onSelectCategory = { cat ->
                    selectedCategory = cat
                    summonFloatingCards(resetIndex = true)
                },
                onToggleExpand = { listExpanded = !listExpanded },
                onSelectAndLaunchGame = onLaunchGame,
                onFocusInFloating = { idx ->
                    val step = if (idx >= focusedIndex) 1 else -1
                    swapDirection = step
                    swapPulseKey += 1
                    focusedIndex = idx
                    summonFloatingCards()
                },
                onShowInfo = { infoMode = it },
                onToggleFavorite = onToggleFavoriteGame,
                onOpenSettings = { settingsMode = it },
                customizedModes = GameMode.entries.filter { saveState.hasActiveSpecificSettings(it) }.map { it.name }.toSet(),
                savedSoloModes = savedSoloModes
            )
        }
    }

    infoMode?.let { mode ->
        ParlorRulesDialog(
            title = mode.title,
            subtitleLine = "${mode.orientationTag(requestedPlayers)} · ${mode.subtitle}",
            guide = mode.ruleInfo(),
            onDismiss = { infoMode = null }
        )
    }

    settingsMode?.let { mode ->
        GameSettingsDialog(
            mode = mode,
            saveState = saveState,
            onSave = { cfg -> onSavePerGameSettings(mode, cfg) },
            onDismiss = { settingsMode = null }
        )
    }
}

@Composable
private fun LobbyHeaderRow(
    saveState: LocalSaveState,
    searchOpen: Boolean,
    filtersExpanded: Boolean,
    difficulty: BotDifficulty,
    activeFilterCount: Int,
    onToggleSearch: () -> Unit,
    onToggleFilters: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenCustomize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val wideHeader = LocalConfiguration.current.screenWidthDp >= 520
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).clickable { onOpenProfile() }) {
            Text(
                text = "CLUB REGALE",
                fontWeight = FontWeight.Black,
                color = DeckColors.GoldAccent,
                fontSize = if (wideHeader) 14.5.sp else 13.5.sp,
                letterSpacing = if (wideHeader) 1.6.sp else 1.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${saveState.rankTier} · ${saveState.elo} ELO · ${saveState.chips}",
                color = DeckColors.EmeraldHighlight,
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(if (wideHeader) 5.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Search Icon Button — Search bar stays hidden until tapped!
            Surface(
                shape = CircleShape,
                color = if (searchOpen) DeckColors.GoldAccent else Color(0xFF142A20),
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                modifier = Modifier
                    .size(if (wideHeader) 32.dp else 30.dp)
                    .clickable(onClick = onToggleSearch)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                        contentDescription = if (searchOpen) "Close Search" else "Search Games",
                        tint = if (searchOpen) DeckColors.InkDark else DeckColors.GoldAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Dedicated Multiplayer Entry (Same Wi-Fi & Phone Hotspot)
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color(0xFF112E22),
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.85f)),
                modifier = Modifier
                    .height(if (wideHeader) 32.dp else 30.dp)
                    .clickable(onClick = onOpenMultiplayer)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = if (wideHeader) 9.dp else 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = "Multiplayer",
                        tint = DeckColors.GoldAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (wideHeader) "Multiplayer" else "Multi",
                        color = DeckColors.GoldAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Difficulty & Seat Filter Icon Toggle
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (filtersExpanded || activeFilterCount > 0) DeckColors.GoldAccent.copy(alpha = 0.22f) else Color(0xFF142A20),
                border = BorderStroke(1.dp, if (filtersExpanded || activeFilterCount > 0) DeckColors.GoldAccent else Color.White.copy(alpha = 0.22f)),
                modifier = Modifier
                    .height(if (wideHeader) 32.dp else 30.dp)
                    .clickable(onClick = onToggleFilters)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = if (wideHeader) 8.dp else 7.dp)
                ) {
                    Icon(Icons.Filled.Tune, contentDescription = "Filters", tint = DeckColors.GoldAccent, modifier = Modifier.size(14.dp))
                    if (wideHeader) {
                        Text(
                            text = if (activeFilterCount > 0) "${difficulty.label} ($activeFilterCount)" else difficulty.label,
                            color = DeckColors.GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else if (activeFilterCount > 0) {
                        Text(
                            text = "$activeFilterCount",
                            color = DeckColors.GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }

            if (wideHeader) {
                OutlinedButton(
                    onClick = onOpenProfile,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Filled.Person, contentDescription = "Profile", tint = DeckColors.GoldAccent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Profile", color = DeckColors.GoldAccent, fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .size(30.dp)
                        .clickable(onClick = onOpenProfile)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Person, contentDescription = "Profile", tint = DeckColors.GoldAccent, modifier = Modifier.size(15.dp))
                    }
                }
            }

            if (wideHeader) {
                OutlinedButton(
                    onClick = onOpenCustomize,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(32.dp)
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = "Global Settings", tint = DeckColors.GoldAccent, modifier = Modifier.size(15.dp))
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .size(30.dp)
                        .clickable(onClick = onOpenCustomize)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Settings, contentDescription = "Global Settings", tint = DeckColors.GoldAccent, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbySearchBox(
    search: String,
    onSearchChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = search,
        onValueChange = onSearchChange,
        leadingIcon = {
            Icon(Icons.Filled.Search, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(17.dp))
        },
        trailingIcon = {
            IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Close search", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
            }
        },
        placeholder = { Text("Search 64 games...", fontSize = 12.sp, maxLines = 1) },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(11.dp)
    )
}

@Composable
private fun LobbyAdvancedFiltersBar(
    difficulty: BotDifficulty,
    onSelectDifficulty: (BotDifficulty) -> Unit,
    selectedGroup: OrientationGroup,
    onSelectGroup: (OrientationGroup) -> Unit,
    requestedPlayers: Int?,
    seatOptions: List<Int?>,
    onSelectPlayerCount: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.Black.copy(alpha = 0.45f),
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
                    color = if (selected) DeckColors.FeltSurface else Color.Black.copy(alpha = 0.34f),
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
                    color = if (selected) DeckColors.GoldAccent else Color.Black.copy(alpha = 0.34f),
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

@Composable
private fun BottomGamesListDock(
    games: List<GameMode>,
    focusedIndex: Int,
    cardsVisible: Boolean,
    selectedCategory: GameCategory,
    favoriteCount: Int,
    favoriteGames: Set<String>,
    favoriteQuickMode: GameMode,
    requestedPlayers: Int?,
    listExpanded: Boolean,
    isLandscape: Boolean,
    onSelectCategory: (GameCategory) -> Unit,
    onToggleExpand: () -> Unit,
    onSelectAndLaunchGame: (GameMode) -> Unit,
    onFocusInFloating: (Int) -> Unit,
    onShowInfo: (GameMode) -> Unit,
    onToggleFavorite: (GameMode) -> Unit,
    onOpenSettings: (GameMode) -> Unit = {},
    customizedModes: Set<String> = emptySet(),
    savedSoloModes: Set<String> = emptySet()
) {
    Surface(
        color = Color(0xFF110A07).copy(alpha = 0.96f),
        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.42f)),
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Category Tabs + Quick Play + Expand All List Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameCategory.entries.forEach { cat ->
                        val selected = cat == selectedCategory
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) DeckColors.GoldAccent else Color(0xFF1A120D),
                            border = BorderStroke(1.dp, if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.clickable { onSelectCategory(cat) }
                        ) {
                            Text(
                                text = if (cat == GameCategory.FAVORITES) "${cat.label} ($favoriteCount)" else cat.label,
                                color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.9f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Quick Play button (clean base name without parenthetical cutoff)
                val shortFavTitle = favoriteQuickMode.title.substringBefore(" (")
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DeckColors.FeltSurface,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.clickable { onSelectAndLaunchGame(favoriteQuickMode) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(13.dp))
                        Text(
                            text = shortFavTitle,
                            color = DeckColors.GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 104.dp)
                        )
                    }
                }

                // Expand / Collapse Full 63 Games Vertical Bottom Sheet
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (listExpanded) DeckColors.GoldAccent else Color(0xFF142A20),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.clickable(onClick = onToggleExpand)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (listExpanded) "Float" else "All (${games.size})",
                            color = if (listExpanded) DeckColors.InkDark else DeckColors.GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = if (listExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                            contentDescription = null,
                            tint = if (listExpanded) DeckColors.InkDark else DeckColors.GoldAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            if (listExpanded) {
                // Expanded Vertical Scrollable List of Games at Bottom
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (isLandscape) 256.dp else 284.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isLandscape) 190.dp else 300.dp)
                ) {
                    items(games, key = { it.name }) { mode ->
                        BottomListGameItem(
                            mode = mode,
                            isFocused = false,
                            isFavorite = mode.name in favoriteGames,
                            requestedPlayers = requestedPlayers,
                            compact = false,
                            onPlay = { onSelectAndLaunchGame(mode) },
                            onInfo = { onShowInfo(mode) },
                            onToggleFavorite = { onToggleFavorite(mode) },
                            onSettings = { onOpenSettings(mode) },
                            hasCustomSettings = mode.name in customizedModes,
                            hasSavedGame = mode.name in savedSoloModes
                        )
                    }
                }
            } else {
                // Sleek Wider Bottom Game Strip (zero cut-off titles)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(games, key = { _, m -> m.name }) { idx, mode ->
                        BottomListGameItem(
                            mode = mode,
                            isFocused = cardsVisible && idx == focusedIndex,
                            isFavorite = mode.name in favoriteGames,
                            requestedPlayers = requestedPlayers,
                            compact = true,
                            onPlay = { onSelectAndLaunchGame(mode) },
                            onPreview = { onFocusInFloating(idx) },
                            onInfo = { onShowInfo(mode) },
                            onToggleFavorite = { onToggleFavorite(mode) },
                            onSettings = { onOpenSettings(mode) },
                            hasCustomSettings = mode.name in customizedModes,
                            hasSavedGame = mode.name in savedSoloModes,
                            modifier = Modifier.width(if (isLandscape) 268.dp else 284.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeRightGamesSidebar(
    selectedCharacter: CharacterAvatar,
    mood: ToonMood,
    showBubble: Boolean,
    games: List<GameMode>,
    focusedIndex: Int,
    cardsVisible: Boolean,
    selectedCategory: GameCategory,
    favoriteCount: Int,
    favoriteGames: Set<String>,
    favoriteQuickMode: GameMode,
    requestedPlayers: Int?,
    onTapActiveCharacter: () -> Unit,
    onSelectCharacter: (CharacterAvatar) -> Unit,
    onSelectCategory: (GameCategory) -> Unit,
    onSelectAndLaunchGame: (GameMode) -> Unit,
    onFocusInFloating: (Int) -> Unit,
    onShowInfo: (GameMode) -> Unit,
    onToggleFavorite: (GameMode) -> Unit,
    onOpenSettings: (GameMode) -> Unit = {},
    customizedModes: Set<String> = emptySet(),
    savedSoloModes: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF110A07).copy(alpha = 0.97f),
        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.42f)),
        shape = RoundedCornerShape(topStart = 16.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LobbyCharacterPillBar(
                selectedCharacter = selectedCharacter,
                mood = mood,
                showBubble = showBubble,
                isLandscape = true,
                onTapActive = onTapActiveCharacter,
                onSelectCharacter = onSelectCharacter,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GameCategory.entries.forEach { cat ->
                        val selected = cat == selectedCategory
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) DeckColors.GoldAccent else Color(0xFF1A120D),
                            border = BorderStroke(1.dp, if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.clickable { onSelectCategory(cat) }
                        ) {
                            Text(
                                text = if (cat == GameCategory.FAVORITES) "${cat.label} ($favoriteCount)" else cat.label,
                                color = if (selected) DeckColors.InkDark else Color.White.copy(alpha = 0.9f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 9.5.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val shortFavTitle = favoriteQuickMode.title.substringBefore(" (")
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DeckColors.FeltSurface,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier.clickable { onSelectAndLaunchGame(favoriteQuickMode) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DeckColors.GoldAccent, modifier = Modifier.size(12.dp))
                        Text(
                            text = shortFavTitle,
                            color = DeckColors.GoldAccent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 84.dp)
                        )
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(games, key = { _, m -> m.name }) { idx, mode ->
                    BottomListGameItem(
                        mode = mode,
                        isFocused = cardsVisible && idx == focusedIndex,
                        isFavorite = mode.name in favoriteGames,
                        requestedPlayers = requestedPlayers,
                        compact = true,
                        onPlay = { onSelectAndLaunchGame(mode) },
                        onPreview = { onFocusInFloating(idx) },
                        onInfo = { onShowInfo(mode) },
                        onToggleFavorite = { onToggleFavorite(mode) },
                        onSettings = { onOpenSettings(mode) },
                        hasCustomSettings = mode.name in customizedModes,
                        hasSavedGame = mode.name in savedSoloModes,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun LobbyCharacterPillBar(
    selectedCharacter: CharacterAvatar,
    mood: ToonMood,
    showBubble: Boolean,
    isLandscape: Boolean,
    onTapActive: () -> Unit,
    onSelectCharacter: (CharacterAvatar) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = Color(0xFF14281E),
            border = BorderStroke(1.4.dp, DeckColors.GoldAccent),
            shadowElevation = 4.dp,
            modifier = Modifier.clickable(onClick = onTapActive)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (isLandscape) 28.dp else 32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A1711))
                        .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.7f), CircleShape)
                ) {
                    ToonCharacterHead(
                        avatar = selectedCharacter,
                        mood = mood,
                        isTurn = true,
                        accentColor = Color(selectedCharacter.accentHex),
                        size = if (isLandscape) 26.dp else 30.dp,
                        useSeatedPose = false
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text(
                        text = selectedCharacter.displayName,
                        color = DeckColors.GoldAccent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        lineHeight = 12.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (showBubble) {
                        Text(
                            text = mood.lineFor(selectedCharacter),
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 105.dp)
                        )
                    } else {
                        Text(
                            text = selectedCharacter.role,
                            color = DeckColors.EmeraldHighlight,
                            fontSize = 8.5.sp,
                            lineHeight = 10.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CharacterAvatar.entries.forEach { avatarOption ->
                val active = avatarOption == selectedCharacter
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(if (isLandscape) 28.dp else 30.dp)
                        .clip(CircleShape)
                        .background(if (active) Color(0xFF17513A) else Color(0xFF0A1F17).copy(alpha = 0.90f))
                        .border(
                            width = if (active) 1.8.dp else 1.dp,
                            color = if (active) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.40f),
                            shape = CircleShape
                        )
                        .clickable { onSelectCharacter(avatarOption) }
                ) {
                    ToonCharacterHead(
                        avatar = avatarOption,
                        mood = ToonMood.IDLE,
                        isTurn = active,
                        accentColor = Color(avatarOption.accentHex),
                        size = if (isLandscape) 24.dp else 26.dp,
                        useSeatedPose = false
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomListGameItem(
    mode: GameMode,
    isFocused: Boolean,
    isFavorite: Boolean,
    requestedPlayers: Int?,
    compact: Boolean,
    onPlay: () -> Unit,
    onInfo: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSettings: () -> Unit = {},
    hasCustomSettings: Boolean = false,
    hasSavedGame: Boolean = false,
    onPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (isFocused) Color(0xFF153827) else DeckColors.CardContainer,
        border = BorderStroke(
            width = if (isFocused) 1.5.dp else 1.dp,
            color = if (isFocused) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.36f)
        ),
        modifier = modifier.clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = if (compact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            GameThumbnail(
                mode = mode,
                modifier = if (compact) {
                    Modifier.size(width = 60.dp, height = 54.dp)
                } else {
                    Modifier
                }
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = mode.title,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (compact) 12.5.sp else 13.5.sp,
                    lineHeight = if (compact) 14.5.sp else 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mode.subtitle,
                    color = DeckColors.EmeraldHighlight,
                    fontSize = if (compact) 9.5.sp else 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mode.orientationTag(requestedPlayers),
                        color = DeckColors.GoldAccent.copy(alpha = 0.92f),
                        fontWeight = FontWeight.Medium,
                        fontSize = 9.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasSavedGame) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFF0F3826),
                            border = BorderStroke(0.8.dp, DeckColors.EmeraldHighlight.copy(alpha = 0.85f))
                        ) {
                            Text(
                                text = "RESUME",
                                color = DeckColors.EmeraldHighlight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 7.5.sp,
                                letterSpacing = 0.5.sp,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (onPreview != null) {
                        Text(
                            text = "• Float",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.clickable(onClick = onPreview)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (mode.hasSpecificSettings()) {
                    val btnSize = if (compact) 22.dp else 24.dp
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(btnSize)
                            .clip(CircleShape)
                            .background(if (hasCustomSettings) DeckColors.GoldAccent.copy(alpha = 0.24f) else Color(0xFF1A120D))
                            .border(1.dp, DeckColors.GoldAccent.copy(alpha = if (hasCustomSettings) 0.95f else 0.55f), CircleShape)
                            .clickable(onClick = onSettings)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings for ${mode.title}",
                            tint = DeckColors.GoldAccent,
                            modifier = Modifier.size(if (compact) 12.5.dp else 13.5.dp)
                        )
                        if (hasCustomSettings) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .align(Alignment.TopEnd)
                                    .offset(x = (-1).dp, y = 1.dp)
                                    .background(DeckColors.GoldAccent, CircleShape)
                            )
                        }
                    }
                }
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite ${mode.title}",
                        tint = DeckColors.GoldAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(onClick = onInfo, modifier = Modifier.size(24.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Rules for ${mode.title}",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}
