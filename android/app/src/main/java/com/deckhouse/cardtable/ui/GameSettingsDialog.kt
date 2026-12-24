package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors

@Composable
fun GameSettingsDialog(
    mode: GameMode,
    saveState: LocalSaveState,
    onSave: (PerGameSettings?) -> Unit,
    onDismiss: () -> Unit
) {
    val existing = saveState.perGameSettings[mode.name]
    var speed by remember(mode, saveState) { mutableStateOf(existing?.tableSpeed ?: saveState.tableSpeed) }
    var pauseOn by remember(mode, saveState) { mutableStateOf(existing?.pauseOnAction ?: saveState.pauseOnAction) }
    var timerOn by remember(mode, saveState) { mutableStateOf(existing?.turnTimerEnabled ?: saveState.turnTimerEnabled) }
    var timerSec by remember(mode, saveState) { mutableIntStateOf(existing?.turnTimerSeconds ?: saveState.turnTimerSeconds) }
    var twists by remember(mode, saveState) { mutableStateOf(existing?.unoTwists ?: UnoTwistSettings()) }
    var hasOverride by remember(mode, saveState) { mutableStateOf(existing != null) }

    fun pushUpdate(
        nextSpeed: TableSpeed = speed,
        nextPause: Boolean = pauseOn,
        nextTimerOn: Boolean = timerOn,
        nextTimerSec: Int = timerSec,
        nextTwists: UnoTwistSettings = twists
    ) {
        hasOverride = true
        onSave(
            PerGameSettings(
                tableSpeed = nextSpeed,
                pauseOnAction = nextPause,
                turnTimerEnabled = nextTimerOn,
                turnTimerSeconds = nextTimerSec,
                unoTwists = nextTwists
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF0A251C),
            border = BorderStroke(1.8.dp, DeckColors.GoldAccent.copy(alpha = 0.78f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .heightIn(max = 620.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = null,
                                tint = DeckColors.GoldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${GamePacing.categoryFor(mode)} · Game Settings",
                                color = DeckColors.GoldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = mode.title,
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bot Speed",
                        color = DeckColors.GoldAccent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (hasOverride) "Custom" else "Global default",
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 11.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TableSpeed.entries.forEach { spd ->
                        val selected = speed == spd
                        val note = when (spd) {
                            TableSpeed.RELAXED -> "Slow & clear"
                            TableSpeed.NORMAL -> "Balanced"
                            TableSpeed.FAST -> "Brisk play"
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color(0xFF123B2B) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(
                                if (selected) 1.6.dp else 1.dp,
                                if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    speed = spd
                                    pushUpdate(nextSpeed = spd)
                                }
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    spd.label,
                                    color = if (selected) DeckColors.GoldAccent else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                )
                                Text(
                                    note,
                                    color = Color.White.copy(alpha = 0.64f),
                                    fontSize = 9.5.sp
                                )
                            }
                        }
                    }
                }

                ToggleSettingRow(
                    title = "Action & Penalty Pause",
                    subtitle = "Hold briefly on +2/+4, swaps, Thoso & trick wins",
                    checked = pauseOn,
                    onToggle = {
                        pauseOn = it
                        pushUpdate(nextPause = it)
                    }
                )

                ToggleSettingRow(
                    title = "Turn Timer",
                    subtitle = "Optional live countdown on your turn",
                    checked = timerOn,
                    onToggle = {
                        timerOn = it
                        pushUpdate(nextTimerOn = it)
                    }
                )

                if (timerOn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(10, 15, 20, 30).forEach { sec ->
                            val selected = timerSec == sec
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.06f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        timerSec = sec
                                        pushUpdate(nextTimerSec = sec)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Text(
                                        "${sec}s",
                                        color = if (selected) DeckColors.InkDark else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (mode == GameMode.UNO) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                    val activeCount = listOf(
                        twists.stacking, twists.swapHands, twists.shuffleHands,
                        twists.sevenZero, twists.wildPlus6, twists.skipEveryone
                    ).count { it }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "UNO Twist Cards & Rules",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            "$activeCount/6 active",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp
                        )
                    }

                    TwistToggleCard(
                        title = "Stacking +2 / +4 / +6",
                        badge = "RULE",
                        desc = "Chain draw penalties onto the next player instead of drawing.",
                        checked = twists.stacking,
                        onToggle = {
                            val next = twists.copy(stacking = it)
                            twists = next
                            pushUpdate(nextTwists = next)
                        }
                    )
                    TwistToggleCard(
                        title = "Wild Swap Hands",
                        badge = "+2 CARDS",
                        desc = "Trade your entire hand with any player of your choice.",
                        checked = twists.swapHands,
                        onToggle = {
                            val next = twists.copy(swapHands = it)
                            twists = next
                            pushUpdate(nextTwists = next)
                        }
                    )
                    TwistToggleCard(
                        title = "Wild Shuffle All Hands",
                        badge = "+2 CARDS",
                        desc = "Mix and re-deal every player's cards evenly around the table.",
                        checked = twists.shuffleHands,
                        onToggle = {
                            val next = twists.copy(shuffleHands = it)
                            twists = next
                            pushUpdate(nextTwists = next)
                        }
                    )
                    TwistToggleCard(
                        title = "7–0 Hand Twist",
                        badge = "RULE",
                        desc = "7 swaps hands with a chosen player · 0 rotates all hands.",
                        checked = twists.sevenZero,
                        onToggle = {
                            val next = twists.copy(sevenZero = it)
                            twists = next
                            pushUpdate(nextTwists = next)
                        }
                    )
                    TwistToggleCard(
                        title = "Wild Draw +6",
                        badge = "+2 CARDS",
                        desc = "Color change + next player draws 6 cards.",
                        checked = twists.wildPlus6,
                        onToggle = {
                            val next = twists.copy(wildPlus6 = it)
                            twists = next
                            pushUpdate(nextTwists = next)
                        }
                    )
                    TwistToggleCard(
                        title = "Skip Everyone",
                        badge = "+4 CARDS",
                        desc = "1 per color — skips all rivals and lets you play again!",
                        checked = twists.skipEveryone,
                        onToggle = {
                            val next = twists.copy(skipEveryone = it)
                            twists = next
                            pushUpdate(nextTwists = next)
                        }
                    )
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = hasOverride,
                        onClick = {
                            hasOverride = false
                            speed = saveState.tableSpeed
                            pauseOn = saveState.pauseOnAction
                            timerOn = saveState.turnTimerEnabled
                            timerSec = saveState.turnTimerSeconds
                            twists = UnoTwistSettings()
                            onSave(null)
                        }
                    ) {
                        Text(
                            "Reset Default",
                            color = if (hasOverride) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.30f),
                            fontSize = 12.sp
                        )
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = DeckColors.GoldAccent)
                    ) {
                        Text("Done", color = DeckColors.InkDark, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 10.5.sp)
            }
            Switch(checked = checked, onCheckedChange = onToggle)
        }
    }
}

@Composable
private fun TwistToggleCard(
    title: String,
    badge: String,
    desc: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (checked) Color(0xFF123B2B) else Color.White.copy(alpha = 0.04f),
        border = BorderStroke(
            if (checked) 1.4.dp else 1.dp,
            if (checked) DeckColors.GoldAccent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.12f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Box(
                        modifier = Modifier
                            .background(DeckColors.GoldAccent.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(badge, color = DeckColors.GoldAccent, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Text(desc, color = Color.White.copy(alpha = 0.66f), fontSize = 10.5.sp, lineHeight = 13.sp)
            }
            Switch(checked = checked, onCheckedChange = onToggle)
        }
    }
}
