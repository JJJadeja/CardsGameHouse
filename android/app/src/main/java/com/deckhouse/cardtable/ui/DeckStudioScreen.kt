package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.CardSoundEngine
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.FeltTheme
import com.deckhouse.cardtable.model.RoomTheme
import com.deckhouse.cardtable.model.TableSpeed
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors

private enum class SettingsCategory(val label: String) {
    ALL("All"),
    THEMES("Themes"),
    AVATAR("Avatar"),
    GAMEPLAY("Gameplay"),
    CONTROLS("Feel")
}

private val ParlorBgTop = Color(0xFF1A110B)
private val ParlorBgMid = Color(0xFF0E0906)
private val ParlorBgBottom = Color(0xFF070403)
private val ParlorCardBg = Color(0xFF150E0A)
private val ParlorItemBg = Color(0xFF1E1510)
private val ParlorEmeraldActive = Color(0xFF0F3325)

@Composable
private fun royalSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = DeckColors.InkDark,
    checkedTrackColor = DeckColors.GoldAccent,
    checkedBorderColor = DeckColors.GoldAccent,
    uncheckedThumbColor = Color(0xFFB9AF9F),
    uncheckedTrackColor = Color(0xFF2B2018),
    uncheckedBorderColor = DeckColors.GoldAccent.copy(alpha = 0.30f)
)

@Composable
fun DeckStudioScreen(
    saveState: LocalSaveState,
    onSave: (FeltTheme, CardBackTheme, Boolean, CharacterAvatar, TableSpeed, Boolean, Boolean, Int, Boolean, RoomTheme) -> Unit,
    onBack: () -> Unit
) {
    var felt by remember(saveState) { mutableStateOf(saveState.feltTheme) }
    var back by remember(saveState) { mutableStateOf(saveState.cardBack) }
    var roomTheme by remember(saveState) { mutableStateOf(saveState.roomTheme) }
    var haptics by remember(saveState) { mutableStateOf(saveState.hapticsEnabled) }
    var soundOn by remember(saveState) { mutableStateOf(saveState.soundEnabled) }
    var character by remember(saveState) { mutableStateOf(saveState.selectedCharacter) }
    var tableSpeed by remember(saveState) { mutableStateOf(saveState.tableSpeed) }
    var pauseOnAction by remember(saveState) { mutableStateOf(saveState.pauseOnAction) }
    var turnTimerOn by remember(saveState) { mutableStateOf(saveState.turnTimerEnabled) }
    var turnTimerSec by remember(saveState) { mutableStateOf(saveState.turnTimerSeconds) }
    var selectedCategory by remember { mutableStateOf(SettingsCategory.ALL) }

    fun pushSave() {
        onSave(felt, back, haptics, character, tableSpeed, pauseOnAction, turnTimerOn, turnTimerSec, soundOn, roomTheme)
    }

    val showAvatar = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.AVATAR
    val showThemes = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.THEMES
    val showGameplay = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.GAMEPLAY
    val showControls = selectedCategory == SettingsCategory.ALL || selectedCategory == SettingsCategory.CONTROLS

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ParlorBgTop, ParlorBgMid, ParlorBgBottom)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Single clean parlor header (no duplicate back/Lobby button)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = ParlorItemBg,
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .size(38.dp)
                        .clickable(onClick = onBack)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DeckColors.GoldAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CLUB SETTINGS",
                        color = DeckColors.GoldAccent,
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp,
                        letterSpacing = 1.4.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "Global preferences for all 64 tables",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Category Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsCategory.entries.forEach { cat ->
                    val active = selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) DeckColors.GoldAccent else ParlorItemBg,
                        border = BorderStroke(
                            1.dp,
                            if (active) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.clickable { selectedCategory = cat }
                    ) {
                        Text(
                            text = cat.label,
                            color = if (active) DeckColors.InkDark else Color.White.copy(alpha = 0.88f),
                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // Scrollable Categorized Sections
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (showAvatar) {
                    SettingsSectionCard(
                        icon = Icons.Filled.Person,
                        title = "Player & Avatar",
                        subtitle = "Your 2D character for solo & Wi-Fi tables"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CharacterAvatar.entries.forEach { avatar ->
                                val selected = character == avatar
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) ParlorEmeraldActive else ParlorItemBg,
                                    border = BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.20f)
                                    ),
                                    modifier = Modifier
                                        .width(136.dp)
                                        .clickable {
                                            character = avatar
                                            pushSave()
                                        }
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        if (selected) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(7.dp)
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(DeckColors.GoldAccent)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = "Selected",
                                                    tint = DeckColors.InkDark,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 12.dp)
                                        ) {
                                            ToonCharacterHead(
                                                avatar = avatar,
                                                mood = if (selected) ToonMood.HAPPY else ToonMood.IDLE,
                                                isTurn = selected,
                                                accentColor = Color(avatar.accentHex),
                                                size = 56.dp
                                            )
                                            Text(
                                                text = avatar.displayName,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = avatar.role,
                                                color = if (selected) DeckColors.GoldAccent else Color(avatar.accentHex),
                                                fontSize = 10.5.sp,
                                                lineHeight = 13.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showThemes) {
                    SettingsSectionCard(
                        icon = Icons.Filled.Palette,
                        title = "Themes & Table",
                        subtitle = "Room environment, felt surface & card back artwork"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Room Environment",
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                RoomTheme.entries.chunked(2).forEach { rowThemes ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        rowThemes.forEach { room ->
                                            val selected = roomTheme == room
                                            val accent = Color(room.metalAccentHex)
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (selected) ParlorEmeraldActive else ParlorItemBg,
                                                border = BorderStroke(
                                                    if (selected) 2.dp else 1.dp,
                                                    if (selected) accent else accent.copy(alpha = 0.24f)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        roomTheme = room
                                                        pushSave()
                                                    }
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(48.dp)
                                                            .clip(RoundedCornerShape(9.dp))
                                                            .background(
                                                                Brush.radialGradient(
                                                                    colors = listOf(
                                                                        Color(room.roomCenterHex),
                                                                        Color(room.roomMidHex),
                                                                        Color(room.roomOuterHex)
                                                                    )
                                                                )
                                                            )
                                                            .border(
                                                                1.dp,
                                                                accent.copy(alpha = if (selected) 0.7f else 0.28f),
                                                                RoundedCornerShape(9.dp)
                                                            )
                                                    ) {
                                                        // Overhead lamp halo
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopCenter)
                                                                .padding(top = 4.dp)
                                                                .width(56.dp)
                                                                .height(14.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                    Brush.horizontalGradient(
                                                                        colors = listOf(
                                                                            Color.Transparent,
                                                                            Color(room.lampGlowHex),
                                                                            Color.Transparent
                                                                        )
                                                                    )
                                                                )
                                                        )
                                                        // Miniature wood rail + felt bar
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.BottomCenter)
                                                                .fillMaxWidth()
                                                                .padding(horizontal = 7.dp, vertical = 6.dp)
                                                                .height(20.dp)
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(
                                                                    Brush.verticalGradient(
                                                                        colors = listOf(
                                                                            Color(room.woodTopHex),
                                                                            Color(room.woodMidHex),
                                                                            Color(room.woodDeepHex)
                                                                        )
                                                                    )
                                                                )
                                                                .border(0.75.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    .padding(3.dp)
                                                                    .clip(RoundedCornerShape(3.dp))
                                                                    .background(Color(felt.hex))
                                                                    .border(0.6.dp, Color(room.stitchHex), RoundedCornerShape(3.dp))
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.TopStart)
                                                                    .padding(1.5.dp)
                                                                    .size(3.5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(accent)
                                                            )
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.TopEnd)
                                                                    .padding(1.5.dp)
                                                                    .size(3.5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(accent)
                                                            )
                                                        }
                                                        if (selected) {
                                                            Box(
                                                                contentAlignment = Alignment.Center,
                                                                modifier = Modifier
                                                                    .align(Alignment.TopEnd)
                                                                    .padding(4.dp)
                                                                    .size(16.dp)
                                                                    .clip(CircleShape)
                                                                    .background(accent)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Check,
                                                                    contentDescription = "Selected",
                                                                    tint = DeckColors.InkDark,
                                                                    modifier = Modifier.size(10.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                                        Text(
                                                            text = room.shortLabel,
                                                            color = if (selected) accent else Color.White,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 11.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = room.tagline,
                                                            color = Color.White.copy(alpha = 0.62f),
                                                            fontSize = 9.5.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (rowThemes.size == 1) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.14f))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Felt Surface",
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                FeltTheme.entries.forEach { theme ->
                                    val selected = felt == theme
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(theme.hex),
                                        border = BorderStroke(
                                            if (selected) 2.2.dp else 1.dp,
                                            if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.18f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(60.dp)
                                            .clickable {
                                                felt = theme
                                                pushSave()
                                            }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(5.dp)
                                        ) {
                                            if (selected) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(16.dp)
                                                        .clip(CircleShape)
                                                        .background(DeckColors.GoldAccent)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = "Selected",
                                                        tint = DeckColors.InkDark,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = theme.label.split(" ").last(),
                                                color = if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.88f),
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 10.5.sp,
                                                maxLines = 1,
                                                modifier = Modifier.align(Alignment.BottomCenter)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.14f))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Card Back Artwork",
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                CardBackTheme.entries.forEach { theme ->
                                    val selected = back == theme
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) ParlorEmeraldActive else ParlorItemBg,
                                        border = BorderStroke(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.20f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                back = theme
                                                pushSave()
                                            }
                                    ) {
                                        Box(modifier = Modifier.fillMaxWidth()) {
                                            if (selected) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(6.dp)
                                                        .size(17.dp)
                                                        .clip(CircleShape)
                                                        .background(DeckColors.GoldAccent)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Check,
                                                        contentDescription = "Selected",
                                                        tint = DeckColors.InkDark,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 6.dp, vertical = 12.dp)
                                            ) {
                                                FaceDownCardView(
                                                    isSmall = true,
                                                    cardBack = theme,
                                                    cardWidth = 50.dp
                                                )
                                                Text(
                                                    text = theme.label,
                                                    color = if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.90f),
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    fontSize = 10.5.sp,
                                                    lineHeight = 13.sp,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showGameplay) {
                    SettingsSectionCard(
                        icon = Icons.Filled.Tune,
                        title = "Gameplay & Timer",
                        subtitle = "Bot pace, action pauses & turn countdown"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Bot Speed",
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                TableSpeed.entries.forEach { spd ->
                                    val selected = tableSpeed == spd
                                    val note = when (spd) {
                                        TableSpeed.RELAXED -> "Slow & clear"
                                        TableSpeed.NORMAL -> "Balanced"
                                        TableSpeed.FAST -> "Brisk play"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) ParlorEmeraldActive else ParlorItemBg,
                                        border = BorderStroke(
                                            if (selected) 2.dp else 1.dp,
                                            if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.20f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                tableSpeed = spd
                                                pushSave()
                                            }
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)
                                        ) {
                                            Text(
                                                text = spd.label,
                                                color = if (selected) DeckColors.GoldAccent else Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = note,
                                                color = Color.White.copy(alpha = 0.66f),
                                                fontSize = 10.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.14f))

                        SettingsToggleRow(
                            title = "Action & Penalty Pause",
                            subtitle = "Hold briefly on +2/+4, Thoso & trick wins",
                            checked = pauseOnAction,
                            onCheckedChange = {
                                pauseOnAction = it
                                pushSave()
                            }
                        )

                        HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.14f))

                        SettingsToggleRow(
                            title = "Turn Timer",
                            subtitle = "Optional countdown clock on your turn",
                            checked = turnTimerOn,
                            onCheckedChange = {
                                turnTimerOn = it
                                pushSave()
                            }
                        )

                        if (turnTimerOn) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Seconds per turn",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listOf(10, 15, 20, 30).forEach { sec ->
                                        val selected = turnTimerSec == sec
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) DeckColors.GoldAccent else ParlorItemBg,
                                            border = BorderStroke(
                                                1.dp,
                                                if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.24f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    turnTimerSec = sec
                                                    pushSave()
                                                }
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = "${sec}s",
                                                    color = if (selected) DeckColors.InkDark else Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showControls) {
                    SettingsSectionCard(
                        icon = Icons.Filled.Settings,
                        title = "Controls & Feel",
                        subtitle = "Tactile response during deals & plays"
                    ) {
                        SettingsToggleRow(
                            title = "Sound Effects",
                            subtitle = "Card snaps, deals, flips, chimes & victory cues in all games",
                            checked = soundOn,
                            onCheckedChange = {
                                soundOn = it
                                if (it) CardSoundEngine.playCardSnap(true)
                                pushSave()
                            }
                        )

                        HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.14f))

                        SettingsToggleRow(
                            title = "Haptic Feedback",
                            subtitle = "Subtle vibration on card snaps, wins & turns",
                            checked = haptics,
                            onCheckedChange = {
                                haptics = it
                                pushSave()
                            }
                        )
                    }
                }

                // Helpful hint about per-game settings separation
                Text(
                    text = "Tap the gear icon on any game card to override speed, timer, or special rules for that game only.",
                    color = Color.White.copy(alpha = 0.48f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                )

                // Generous bottom clearance above system navigation bar
                Spacer(modifier = Modifier.height(36.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ParlorCardBg,
        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(ParlorEmeraldActive)
                        .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.50f), RoundedCornerShape(9.dp))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = DeckColors.GoldAccent,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = DeckColors.GoldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.60f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.16f))

            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = royalSwitchColors()
        )
    }
}
