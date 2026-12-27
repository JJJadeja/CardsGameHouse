package com.deckhouse.cardtable.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.*
import com.deckhouse.cardtable.ui.theme.DeckColors

fun GameMode.hasSpecificSettings(): Boolean = true

fun LocalSaveState.hasActiveSpecificSettings(mode: GameMode): Boolean {
    val ov = perGameSettings[mode.name] ?: return false
    val hasPacingOverride = ov.tableSpeed != null ||
        ov.pauseOnAction != null ||
        ov.turnTimerEnabled != null ||
        ov.turnTimerSeconds != null
    val hasTwists = mode == GameMode.UNO && (
        ov.unoTwists.stacking || ov.unoTwists.swapHands || ov.unoTwists.shuffleHands ||
            ov.unoTwists.sevenZero || ov.unoTwists.wildPlus6 || ov.unoTwists.skipEveryone
        )
    val hasSpiderCustom = mode == GameMode.SPIDER && ov.spiderSuits != null && ov.spiderSuits != 2
    val hasPlayersCustom = ov.defaultPlayers != null && ov.defaultPlayers in mode.allowedSeatCounts()
    return hasPacingOverride || hasTwists || hasSpiderCustom || hasPlayersCustom
}

@Composable
fun GameSettingsDialog(
    mode: GameMode,
    saveState: LocalSaveState,
    onSave: (PerGameSettings?) -> Unit,
    onDismiss: () -> Unit
) {
    val existing = saveState.perGameSettings[mode.name]
    var speedOv by remember(mode, saveState) { mutableStateOf(existing?.tableSpeed) }
    var pauseOv by remember(mode, saveState) { mutableStateOf(existing?.pauseOnAction) }
    var timerOnOv by remember(mode, saveState) { mutableStateOf(existing?.turnTimerEnabled) }
    var timerSecOv by remember(mode, saveState) { mutableStateOf(existing?.turnTimerSeconds) }
    var twists by remember(mode, saveState) { mutableStateOf(existing?.unoTwists ?: UnoTwistSettings()) }
    var spiderSuitsOv by remember(mode, saveState) { mutableStateOf(existing?.spiderSuits) }
    val allowedSeats = remember(mode) { mode.allowedSeatCounts() }
    var playersOv by remember(mode, saveState) {
        mutableStateOf(existing?.defaultPlayers?.takeIf { it in allowedSeats })
    }

    val hasAnyCustom = speedOv != null ||
        pauseOv != null ||
        timerOnOv != null ||
        timerSecOv != null ||
        playersOv != null ||
        (mode == GameMode.UNO && twists != UnoTwistSettings()) ||
        (mode == GameMode.SPIDER && spiderSuitsOv != null && spiderSuitsOv != 2)

    fun emitSave(
        nextSpeed: TableSpeed? = speedOv,
        nextPause: Boolean? = pauseOv,
        nextTimerOn: Boolean? = timerOnOv,
        nextTimerSec: Int? = timerSecOv,
        nextTwists: UnoTwistSettings = twists,
        nextSpiderSuits: Int? = spiderSuitsOv,
        nextPlayers: Int? = playersOv
    ) {
        speedOv = nextSpeed
        pauseOv = nextPause
        timerOnOv = nextTimerOn
        timerSecOv = nextTimerSec
        twists = nextTwists
        spiderSuitsOv = nextSpiderSuits
        playersOv = nextPlayers
        val emptyTwists = mode != GameMode.UNO || nextTwists == UnoTwistSettings()
        val emptySpider = mode != GameMode.SPIDER || nextSpiderSuits == null
        val emptyPlayers = allowedSeats.size <= 1 || nextPlayers == null
        if (nextSpeed == null && nextPause == null && nextTimerOn == null && nextTimerSec == null && emptyTwists && emptySpider && emptyPlayers) {
            onSave(null)
        } else {
            onSave(
                PerGameSettings(
                    tableSpeed = nextSpeed,
                    pauseOnAction = nextPause,
                    turnTimerEnabled = nextTimerOn,
                    turnTimerSeconds = nextTimerSec,
                    unoTwists = if (mode == GameMode.UNO) nextTwists else UnoTwistSettings(),
                    spiderSuits = if (mode == GameMode.SPIDER) nextSpiderSuits else null,
                    defaultPlayers = if (allowedSeats.size > 1) nextPlayers else null
                )
            )
        }
    }

    val effectiveTimerEnabled = timerOnOv ?: saveState.turnTimerEnabled
    val effectiveTimerSec = (timerSecOv ?: saveState.turnTimerSeconds).coerceIn(10, 30)
    val categoryLabel = remember(mode) { GamePacing.categoryFor(mode) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF150E0A),
            border = BorderStroke(1.8.dp, DeckColors.GoldAccent.copy(alpha = 0.78f)),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
                .heightIn(max = 660.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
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
                                text = "$categoryLabel · Only This Game",
                                color = DeckColors.GoldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "${mode.title} Settings",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color(0xFF1E1510))
                            .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.30f), RoundedCornerShape(9.dp))
                            .clickable(onClick = onDismiss)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = DeckColors.GoldAccent,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.16f))

                // Player Count & Saved Default Selector (for multi-seat games)
                if (allowedSeats.size > 1) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Players at Table  (Default: ${mode.defaultPlayers}P)",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            "Choose how many seats open automatically when you launch ${mode.title}.",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                        val useScroll = allowedSeats.size >= 4
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = if (useScroll) {
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            } else {
                                Modifier.fillMaxWidth()
                            }
                        ) {
                            OverrideChoiceChip(
                                label = "Default",
                                selected = playersOv == null,
                                modifier = if (useScroll) Modifier.widthIn(min = 66.dp) else Modifier.weight(1.25f),
                                onClick = { emitSave(nextPlayers = null) }
                            )
                            allowedSeats.forEach { seatCount ->
                                OverrideChoiceChip(
                                    label = "${seatCount}P",
                                    selected = playersOv == seatCount,
                                    modifier = if (useScroll) Modifier.widthIn(min = 48.dp) else Modifier.weight(1f),
                                    onClick = {
                                        emitSave(nextPlayers = if (seatCount == mode.defaultPlayers) null else seatCount)
                                    }
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.16f))
                }

                // UNO-specific Twist Cards & House Rules
                if (mode == GameMode.UNO) {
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
                            "UNO Twist Cards & House Rules",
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
                        onToggle = { emitSave(nextTwists = twists.copy(stacking = it)) }
                    )
                    TwistToggleCard(
                        title = "Wild Swap Hands",
                        badge = "+2 CARDS",
                        desc = "Trade your entire hand with any player of your choice.",
                        checked = twists.swapHands,
                        onToggle = { emitSave(nextTwists = twists.copy(swapHands = it)) }
                    )
                    TwistToggleCard(
                        title = "Wild Shuffle All Hands",
                        badge = "+2 CARDS",
                        desc = "Mix and re-deal every player's cards evenly around the table.",
                        checked = twists.shuffleHands,
                        onToggle = { emitSave(nextTwists = twists.copy(shuffleHands = it)) }
                    )
                    TwistToggleCard(
                        title = "7–0 Hand Twist",
                        badge = "RULE",
                        desc = "7 swaps hands with a chosen player · 0 rotates all hands.",
                        checked = twists.sevenZero,
                        onToggle = { emitSave(nextTwists = twists.copy(sevenZero = it)) }
                    )
                    TwistToggleCard(
                        title = "Wild Draw +6",
                        badge = "+2 CARDS",
                        desc = "Color change + next player draws 6 cards.",
                        checked = twists.wildPlus6,
                        onToggle = { emitSave(nextTwists = twists.copy(wildPlus6 = it)) }
                    )
                    TwistToggleCard(
                        title = "Skip Everyone",
                        badge = "+4 CARDS",
                        desc = "1 per color — skips all rivals and lets you play again!",
                        checked = twists.skipEveryone,
                        onToggle = { emitSave(nextTwists = twists.copy(skipEveryone = it)) }
                    )

                    HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.16f))
                }

                // Spider Solitaire Suit / Difficulty Selector
                if (mode == GameMode.SPIDER) {
                    val activeSuits = spiderSuitsOv ?: 2
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Spider Difficulty (Suits)",
                            color = DeckColors.GoldAccent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            "More suits make descending same-suit K→A runs harder to build.",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            listOf(
                                Triple(1, "1 Suit", "Easy · ♠"),
                                Triple(2, "2 Suits", "Medium · ♠ ♥"),
                                Triple(4, "4 Suits", "Hard · All 4")
                            ).forEach { (count, title, note) ->
                                val selected = activeSuits == count
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (selected) Color(0xFF0F3325) else Color(0xFF1E1510),
                                    border = BorderStroke(
                                        if (selected) 1.8.dp else 1.dp,
                                        if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            emitSave(nextSpiderSuits = if (count == 2) null else count)
                                        }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            color = if (selected) DeckColors.GoldAccent else Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = note,
                                            color = Color.White.copy(alpha = 0.66f),
                                            fontSize = 9.5.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.16f))
                }

                // Per-Game Speed, Pause & Turn Timer Overrides (ALL 64 Games)
                Text(
                    "Speed & Timer Override",
                    color = DeckColors.GoldAccent,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
                Text(
                    "Leave on Global to follow Club Settings, or customize just for ${mode.title}.",
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp
                )

                // Bot Speed Override
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Bot Speed  (Global: ${saveState.tableSpeed.label})",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OverrideChoiceChip(
                            label = "Global",
                            selected = speedOv == null,
                            modifier = Modifier.weight(1f),
                            onClick = { emitSave(nextSpeed = null) }
                        )
                        TableSpeed.entries.forEach { spd ->
                            OverrideChoiceChip(
                                label = spd.label,
                                selected = speedOv == spd,
                                modifier = Modifier.weight(1f),
                                onClick = { emitSave(nextSpeed = spd) }
                            )
                        }
                    }
                }

                // Action & Penalty Pause Override
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val globalPauseLabel = if (saveState.pauseOnAction) "On" else "Off"
                    Text(
                        "Action & Penalty Pause  (Global: $globalPauseLabel)",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OverrideChoiceChip(
                            label = "Global",
                            selected = pauseOv == null,
                            modifier = Modifier.weight(1f),
                            onClick = { emitSave(nextPause = null) }
                        )
                        OverrideChoiceChip(
                            label = "On",
                            selected = pauseOv == true,
                            modifier = Modifier.weight(1f),
                            onClick = { emitSave(nextPause = true) }
                        )
                        OverrideChoiceChip(
                            label = "Off",
                            selected = pauseOv == false,
                            modifier = Modifier.weight(1f),
                            onClick = { emitSave(nextPause = false) }
                        )
                    }
                }

                // Turn Timer Override
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val globalTimerLabel = if (saveState.turnTimerEnabled) "${saveState.turnTimerSeconds}s" else "Off"
                    Text(
                        "Turn Timer  (Global: $globalTimerLabel)",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OverrideChoiceChip(
                            label = "Global",
                            selected = timerOnOv == null,
                            modifier = Modifier.weight(1f),
                            onClick = { emitSave(nextTimerOn = null, nextTimerSec = null) }
                        )
                        OverrideChoiceChip(
                            label = "On",
                            selected = timerOnOv == true,
                            modifier = Modifier.weight(1f),
                            onClick = { emitSave(nextTimerOn = true, nextTimerSec = effectiveTimerSec) }
                        )
                        OverrideChoiceChip(
                            label = "Off",
                            selected = timerOnOv == false,
                            modifier = Modifier.weight(1f),
                            onClick = { emitSave(nextTimerOn = false, nextTimerSec = null) }
                        )
                    }

                    if (effectiveTimerEnabled && timerOnOv != false) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            listOf(10, 15, 20, 30).forEach { sec ->
                                val selected = effectiveTimerSec == sec && (timerSecOv != null || timerOnOv == null)
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (selected) DeckColors.GoldAccent else Color(0xFF1E1510),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.22f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            emitSave(nextTimerOn = true, nextTimerSec = sec)
                                        }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    ) {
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
                }

                HorizontalDivider(color = DeckColors.GoldAccent.copy(alpha = 0.16f))

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        enabled = hasAnyCustom,
                        onClick = {
                            emitSave(
                                nextSpeed = null,
                                nextPause = null,
                                nextTimerOn = null,
                                nextTimerSec = null,
                                nextTwists = UnoTwistSettings(),
                                nextSpiderSuits = null,
                                nextPlayers = null
                            )
                        }
                    ) {
                        Text(
                            "Reset to Global",
                            color = if (hasAnyCustom) DeckColors.GoldAccent else Color.White.copy(alpha = 0.30f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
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
private fun OverrideChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) Color(0xFF0F3325) else Color(0xFF1E1510),
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) DeckColors.GoldAccent else DeckColors.GoldAccent.copy(alpha = 0.20f)
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Text(
                text = label,
                color = if (selected) DeckColors.GoldAccent else Color.White.copy(alpha = 0.85f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp,
                maxLines = 1
            )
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
        color = if (checked) Color(0xFF0F3325) else Color(0xFF1E1510),
        border = BorderStroke(
            if (checked) 1.6.dp else 1.dp,
            if (checked) DeckColors.GoldAccent.copy(alpha = 0.88f) else DeckColors.GoldAccent.copy(alpha = 0.20f)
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
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DeckColors.InkDark,
                    checkedTrackColor = DeckColors.GoldAccent,
                    checkedBorderColor = DeckColors.GoldAccent,
                    uncheckedThumbColor = Color(0xFFB9AF9F),
                    uncheckedTrackColor = Color(0xFF2B2018),
                    uncheckedBorderColor = DeckColors.GoldAccent.copy(alpha = 0.30f)
                )
            )
        }
    }
}
