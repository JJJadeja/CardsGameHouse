package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Deck Studio", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick = onBack) {
                Text("Done", color = DeckColors.GoldAccent)
            }
        }

        Text("Your Character (Solo & Wi-Fi)", color = DeckColors.GoldAccent, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CharacterAvatar.entries.forEach { avatar ->
                val selected = character == avatar
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) DeckColors.FeltSurface else DeckColors.CardContainer,
                    border = BorderStroke(
                        if (selected) 2.dp else 1.dp,
                        if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.18f)
                    ),
                    modifier = Modifier.clickable {
                        character = avatar
                        onSave(felt, back, haptics, avatar)
                    }
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(avatar.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(avatar.role, color = Color(avatar.accentHex), fontSize = 11.sp)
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
                        .height(52.dp)
                        .clickable {
                            felt = theme
                            onSave(felt, back, haptics, character)
                        }
                ) {}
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
