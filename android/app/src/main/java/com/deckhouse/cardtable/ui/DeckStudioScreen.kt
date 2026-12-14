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
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun DeckStudioScreen(
    saveState: LocalSaveState,
    onSave: (FeltTheme, CardBackTheme, Boolean, CharacterAvatar) -> Unit,
    onBack: () -> Unit
) {
    var felt by remember(saveState) { mutableStateOf(saveState.feltTheme) }
    var back by remember(saveState) { mutableStateOf(saveState.cardBack) }
    var haptics by remember(saveState) { mutableStateOf(saveState.hapticsEnabled) }
    var character by remember(saveState) { mutableStateOf(saveState.selectedCharacter) }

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
                            onSave(felt, back, haptics, avatar)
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
                            onSave(felt, back, haptics, character)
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
                            onSave(felt, back, haptics, character)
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
                    onSave(felt, back, haptics, character)
                }
            )
        }
    }
}
