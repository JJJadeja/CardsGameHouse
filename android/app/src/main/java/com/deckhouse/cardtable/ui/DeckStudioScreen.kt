package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.FeltTheme
import com.deckhouse.cardtable.model.TableSpeed
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun DeckStudioScreen(
    saveState: LocalSaveState,
    onSave: (FeltTheme, CardBackTheme, Boolean, CharacterAvatar, TableSpeed, Boolean, Boolean, Int) -> Unit,
    onBack: () -> Unit
) {
    var felt by remember(saveState) { mutableStateOf(saveState.feltTheme) }
    var back by remember(saveState) { mutableStateOf(saveState.cardBack) }
    var haptics by remember(saveState) { mutableStateOf(saveState.hapticsEnabled) }
    var character by remember(saveState) { mutableStateOf(saveState.selectedCharacter) }
    var tableSpeed by remember(saveState) { mutableStateOf(saveState.tableSpeed) }
    var pauseOnAction by remember(saveState) { mutableStateOf(saveState.pauseOnAction) }
    var turnTimerOn by remember(saveState) { mutableStateOf(saveState.turnTimerEnabled) }
    var turnTimerSec by remember(saveState) { mutableStateOf(saveState.turnTimerSeconds) }

    fun pushSave() {
        onSave(felt, back, haptics, character, tableSpeed, pauseOnAction, turnTimerOn, turnTimerSec)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeckColors.DeepBg)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Lobby",
                        tint = Color.White
                    )
                }
                Text(
                    "Deck Studio",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )
            }
            OutlinedButton(onClick = onBack) {
                Text("Lobby", color = DeckColors.GoldAccent)
            }
        }

        Text("Your 2D Character (Solo & Wi-Fi)", color = DeckColors.GoldAccent, fontWeight = FontWeight.SemiBold)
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
                    color = if (selected) DeckColors.FeltSurface else DeckColors.CardContainer,
                    border = BorderStroke(
                        if (selected) 2.dp else 1.dp,
                        if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier
                        .width(120.dp)
                        .clickable {
                            character = avatar
                            pushSave()
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        ToonCharacterHead(
                            avatar = avatar,
                            mood = if (selected) ToonMood.HAPPY else ToonMood.IDLE,
                            isTurn = selected,
                            accentColor = Color(avatar.accentHex),
                            size = 54.dp
                        )
                        Text(avatar.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                        Text(avatar.role, color = Color(avatar.accentHex), fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }

        Text("Table Felt Surface", color = DeckColors.GoldAccent, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FeltTheme.entries.forEach { theme ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(theme.hex),
                    border = BorderStroke(if (felt == theme) 2.dp else 1.dp, if (felt == theme) DeckColors.GoldAccent else Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clickable {
                            felt = theme
                            pushSave()
                        }
                ) {
                    Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        Text(theme.label.split(" ").last(), color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                    }
                }
            }
        }

        Text("Card Back", color = DeckColors.GoldAccent, fontWeight = FontWeight.SemiBold)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CardBackTheme.entries.forEach { theme ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DeckColors.CardContainer,
                    border = BorderStroke(1.dp, if (back == theme) DeckColors.GoldAccent else Color.White.copy(alpha = 0.15f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            back = theme
                            pushSave()
                        }
                ) {
                    Text(theme.label, color = Color.White, modifier = Modifier.padding(14.dp))
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Haptic Feedback", color = Color.White)
            Switch(
                checked = haptics,
                onCheckedChange = {
                    haptics = it
                    pushSave()
                }
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

        Text("Table Speed & Timer", color = DeckColors.GoldAccent, fontWeight = FontWeight.SemiBold)
        Text(
            "Control bot tempo, pauses on +2/+4 & tricks, and optional turn countdown.",
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 12.sp
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TableSpeed.entries.forEach { spd ->
                val selected = tableSpeed == spd
                val note = when (spd) {
                    TableSpeed.RELAXED -> "Slow & clear"
                    TableSpeed.NORMAL -> "Balanced"
                    TableSpeed.FAST -> "Brisk play"
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) Color(0xFF0F3325) else DeckColors.CardContainer,
                    border = BorderStroke(
                        if (selected) 1.8.dp else 1.dp,
                        if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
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
                        Text(spd.label, color = if (selected) DeckColors.GoldAccent else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(note, color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Action & Penalty Pause", color = Color.White, fontWeight = FontWeight.Medium)
                Text("Hold briefly on +2/+4, Thoso & trick wins", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
            }
            Switch(
                checked = pauseOnAction,
                onCheckedChange = {
                    pauseOnAction = it
                    pushSave()
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Turn Timer", color = Color.White, fontWeight = FontWeight.Medium)
                Text("Optional countdown on your turn", color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp)
            }
            Switch(
                checked = turnTimerOn,
                onCheckedChange = {
                    turnTimerOn = it
                    pushSave()
                }
            )
        }

        if (turnTimerOn) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(10, 15, 20, 30).forEach { sec ->
                    val selected = turnTimerSec == sec
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) DeckColors.GoldAccent else DeckColors.CardContainer,
                        border = BorderStroke(1.dp, if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                turnTimerSec = sec
                                pushSave()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text(
                                "${sec}s",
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
