package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun ProfileScreen(
    saveState: LocalSaveState,
    onSaveName: (String) -> Unit,
    onSelectCharacter: (CharacterAvatar) -> Unit,
    onLaunchFavorite: (GameMode) -> Unit,
    onOpenDeckStudio: () -> Unit,
    onBack: () -> Unit
) {
    var draftName by remember(saveState.playerName) { mutableStateOf(saveState.playerName) }
    var previewMood by remember { mutableStateOf(ToonMood.HAPPY) }
    var nameSavedToast by remember { mutableStateOf(false) }
    var inspectedAvatar by remember { mutableStateOf<CharacterAvatar?>(null) }

    val favoriteModes = remember(saveState.favoriteGames) {
        GameMode.entries.filter { it.name in saveState.favoriteGames }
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
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Lobby",
                        tint = Color.White
                    )
                }
                Text(
                    text = "Player Profile",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
            OutlinedButton(
                onClick = onOpenDeckStudio,
                border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.6f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Palette,
                    contentDescription = null,
                    tint = DeckColors.GoldAccent,
                    modifier = Modifier.padding(end = 6.dp).width(16.dp).height(16.dp)
                )
                Text("Club Settings", color = DeckColors.GoldAccent, fontSize = 12.sp, maxLines = 1)
            }
        }

        // Identity Hero Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = DeckColors.FeltSurface,
            border = BorderStroke(1.2.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF144E39), DeckColors.FeltSurface)
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    InteractiveToonStageBadge(
                        avatar = saveState.selectedCharacter,
                        mood = previewMood,
                        speech = previewMood.lineFor(saveState.selectedCharacter),
                        size = 86.dp,
                        onTapCharacter = {
                            val list = ToonMood.entries
                            previewMood = list[(list.indexOf(previewMood) + 1) % list.size]
                        }
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = saveState.playerName,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${saveState.rankTier} · ELO ${saveState.elo}",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "Character: ${saveState.selectedCharacter.displayName} · Tap avatar for reactions",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "${saveState.chips} Chips Bankroll",
                            color = DeckColors.EmeraldHighlight,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                // Display Name Editor
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = {
                            if (it.length <= 20) {
                                draftName = it
                                nameSavedToast = false
                            }
                        },
                        label = { Text("Display Name", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Button(
                        onClick = {
                            onSaveName(draftName)
                            nameSavedToast = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Save name",
                            tint = DeckColors.InkDark
                        )
                    }
                }
                if (nameSavedToast) {
                    Text(
                        text = "Player name updated!",
                        color = DeckColors.EmeraldHighlight,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Character Roster Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Your 2D Character",
                color = DeckColors.GoldAccent,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CharacterAvatar.entries.forEach { avatar ->
                    val selected = saveState.selectedCharacter == avatar
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) DeckColors.FeltSurface else DeckColors.CardContainer,
                        border = BorderStroke(
                            if (selected) 2.dp else 1.dp,
                            if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .width(126.dp)
                            .clickable {
                                inspectedAvatar = avatar
                            }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            ToonCharacterHead(
                                avatar = avatar,
                                mood = if (selected) ToonMood.HAPPY else ToonMood.IDLE,
                                isTurn = selected,
                                accentColor = Color(avatar.accentHex),
                                size = 60.dp
                            )
                            Text(
                                text = avatar.displayName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = avatar.role,
                                color = Color(avatar.accentHex),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Career Stats Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Table Statistics",
                color = DeckColors.GoldAccent,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard("Matches", "${saveState.matchesPlayed}", Modifier.weight(1f))
                StatCard("Wins", "${saveState.wins}", Modifier.weight(1f))
                StatCard("Win Rate", "${saveState.winRatePercent}%", Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard("Current Streak", "${saveState.winStreak}", Modifier.weight(1f))
                StatCard("Best Streak", "${saveState.bestStreak}", Modifier.weight(1f))
                StatCard("Favorites", "${saveState.favoriteGames.size}", Modifier.weight(1f))
            }
        }

        // Favorite Games Quick Launch
        if (favoriteModes.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Favorite Tables",
                    color = DeckColors.GoldAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    favoriteModes.forEach { mode ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DeckColors.CardContainer,
                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { onLaunchFavorite(mode) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                GameThumbnail(mode = mode)
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = DeckColors.GoldAccent,
                                            modifier = Modifier.width(14.dp).height(14.dp)
                                        )
                                        Text(
                                            text = mode.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = "Tap to Deal",
                                        color = DeckColors.EmeraldHighlight,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    inspectedAvatar?.let { avatar ->
        CharacterInfoCardDialog(
            avatar = avatar,
            saveState = saveState,
            isSelected = saveState.selectedCharacter == avatar,
            onSelect = {
                onSelectCharacter(avatar)
                previewMood = ToonMood.HAPPY
            },
            onLaunchFavoriteGame = { mode ->
                inspectedAvatar = null
                onLaunchFavorite(mode)
            },
            onDismiss = { inspectedAvatar = null }
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = DeckColors.CardContainer,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
