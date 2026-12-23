package com.deckhouse.cardtable.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deckhouse.cardtable.data.LocalSaveState
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.ToonMood
import com.deckhouse.cardtable.ui.theme.DeckColors

data class CharacterSkillStat(
    val label: String,
    val percent: Int
)

data class CharacterInfoProfile(
    val avatar: CharacterAvatar,
    val nickname: String,
    val playStyle: String,
    val signatureTrait: String,
    val luckyCardRank: String,
    val luckyCardSuit: String,
    val luckyCardIsRed: Boolean,
    val luckyCardLabel: String,
    val favoriteGames: List<GameMode>,
    val skills: List<CharacterSkillStat>,
    val detailed: Boolean = false
)

val CHARACTER_INFO_PROFILES: Map<CharacterAvatar, CharacterInfoProfile> = mapOf(
    CharacterAvatar.CARD_KID to CharacterInfoProfile(
        avatar = CharacterAvatar.CARD_KID,
        nickname = "JD the Grandmaster",
        playStyle = "Master · Calm & Calculated",
        signatureTrait = "Always tracks every 10 & trump card",
        luckyCardRank = "Q",
        luckyCardSuit = "♥",
        luckyCardIsRed = true,
        luckyCardLabel = "Queen of Hearts",
        favoriteGames = listOf(GameMode.MINDI, GameMode.THOSO, GameMode.SOLITAIRE, GameMode.SPIDER),
        skills = listOf(
            CharacterSkillStat("Strategy", 100),
            CharacterSkillStat("Memory", 100),
            CharacterSkillStat("Bluff", 45),
            CharacterSkillStat("Speed", 65)
        ),
        detailed = true
    ),
    CharacterAvatar.FOUJI to CharacterInfoProfile(
        avatar = CharacterAvatar.FOUJI,
        nickname = "The Ex-Army Man",
        playStyle = "Fun Player · Instinct First",
        signatureTrait = "Plays purely for fun — no overthinking, pure gut instinct",
        luckyCardRank = "A",
        luckyCardSuit = "♥",
        luckyCardIsRed = true,
        luckyCardLabel = "Ace of Hearts",
        favoriteGames = listOf(
            GameMode.INDIAN_RUMMY,
            GameMode.TEEN_PATTI,
            GameMode.CHATAI_GRID,
            GameMode.BHABHI,
            GameMode.THOSO
        ),
        skills = listOf(
            CharacterSkillStat("Strategy", 70),
            CharacterSkillStat("Memory", 68),
            CharacterSkillStat("Bluff", 60),
            CharacterSkillStat("Speed", 95)
        ),
        detailed = true
    ),
    CharacterAvatar.KANO to CharacterInfoProfile(
        avatar = CharacterAvatar.KANO,
        nickname = "The Data Mind",
        playStyle = "Thinker · Light Bluffer",
        signatureTrait = "Reads every odds & card pattern before acting",
        luckyCardRank = "A",
        luckyCardSuit = "♠",
        luckyCardIsRed = false,
        luckyCardLabel = "Ace of Spades",
        favoriteGames = listOf(GameMode.MINDI, GameMode.INDIAN_RUMMY, GameMode.TEEN_PATTI),
        skills = listOf(
            CharacterSkillStat("Strategy", 92),
            CharacterSkillStat("Memory", 95),
            CharacterSkillStat("Bluff", 55),
            CharacterSkillStat("Speed", 60)
        ),
        detailed = true
    ),
    CharacterAvatar.VM to CharacterInfoProfile(
        avatar = CharacterAvatar.VM,
        nickname = "The Landlord",
        playStyle = "Pure Strategist · Smooth Bluffer",
        signatureTrait = "Takes his time, then traps the table with pure strategy",
        luckyCardRank = "J",
        luckyCardSuit = "♥",
        luckyCardIsRed = true,
        luckyCardLabel = "Jack of Hearts",
        favoriteGames = listOf(GameMode.INDIAN_RUMMY, GameMode.TEEN_PATTI),
        skills = listOf(
            CharacterSkillStat("Strategy", 96),
            CharacterSkillStat("Memory", 82),
            CharacterSkillStat("Bluff", 85),
            CharacterSkillStat("Speed", 40)
        ),
        detailed = true
    ),
    CharacterAvatar.MUNNABHAI to CharacterInfoProfile(
        avatar = CharacterAvatar.MUNNABHAI,
        nickname = "Bhandi",
        playStyle = "Calculator · Master Bluffer",
        signatureTrait = "Master of Mindi — calculates every card & bluffs the bank",
        luckyCardRank = "10",
        luckyCardSuit = "♥",
        luckyCardIsRed = true,
        luckyCardLabel = "Ten of Hearts (Mindi)",
        favoriteGames = listOf(GameMode.MINDI, GameMode.INDIAN_RUMMY, GameMode.TEEN_PATTI, GameMode.CHOKDI),
        skills = listOf(
            CharacterSkillStat("Strategy", 96),
            CharacterSkillStat("Memory", 94),
            CharacterSkillStat("Bluff", 98),
            CharacterSkillStat("Speed", 62)
        ),
        detailed = true
    ),
    CharacterAvatar.BYTE to CharacterInfoProfile(
        avatar = CharacterAvatar.BYTE,
        nickname = "Tactical Bot",
        playStyle = "Analytical · Precise",
        signatureTrait = "Profile details coming soon",
        luckyCardRank = "10",
        luckyCardSuit = "♠",
        luckyCardIsRed = false,
        luckyCardLabel = "Ten of Spades",
        favoriteGames = emptyList(),
        skills = emptyList()
    )
)

fun characterInfoFor(avatar: CharacterAvatar): CharacterInfoProfile =
    CHARACTER_INFO_PROFILES[avatar] ?: CharacterInfoProfile(
        avatar = avatar,
        nickname = avatar.role,
        playStyle = "Club Regular",
        signatureTrait = "Profile details coming soon",
        luckyCardRank = "A",
        luckyCardSuit = "♠",
        luckyCardIsRed = false,
        luckyCardLabel = "Ace of Spades",
        favoriteGames = emptyList(),
        skills = emptyList()
    )

/**
 * Returns the character whose favorite game includes [mode], excluding [playerAvatar]
 * so a player never faces themselves as an opponent.
 */
fun favoriteGameRivalsFor(mode: GameMode?, playerAvatar: CharacterAvatar): List<CharacterAvatar> {
    if (mode == null) return emptyList()
    return CHARACTER_INFO_PROFILES.values
        .filter { mode in it.favoriteGames && it.avatar != playerAvatar }
        .map { it.avatar }
}

private fun friendlyGameName(mode: GameMode): String = when (mode) {
    GameMode.MINDI -> "Mindi"
    GameMode.THOSO -> "Thoso"
    GameMode.SOLITAIRE -> "Solitaire"
    GameMode.SPIDER -> "Spider"
    GameMode.INDIAN_RUMMY -> "Rummy"
    GameMode.TEEN_PATTI -> "Teen Patti"
    GameMode.CHOKDI -> "Chokdi"
    GameMode.CHATAI_GRID -> "Chatai"
    GameMode.BHABHI -> "Bhabhi"
    else -> mode.title
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterInfoCardDialog(
    avatar: CharacterAvatar,
    saveState: LocalSaveState,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onLaunchFavoriteGame: (GameMode) -> Unit,
    onDismiss: () -> Unit
) {
    val info = remember(avatar) { characterInfoFor(avatar) }
    val accent = Color(avatar.accentHex)
    val stats = saveState.statsFor(avatar)
    val hasBaseSkills = info.skills.isNotEmpty()
    var showLive by remember(avatar) { mutableStateOf(!hasBaseSkills) }
    var revealBars by remember(avatar, showLive) { mutableStateOf(false) }

    LaunchedEffect(avatar, showLive) {
        revealBars = true
    }

    val liveSkills = remember(stats) {
        val speedDetail = stats.avgTurnSeconds?.let { String.format("%.1fs / move", it) } ?: "No moves yet"
        listOf(
            Triple("Strategy", stats.strategyPercent, if (stats.strategyPlayed > 0) "${stats.strategyWins}/${stats.strategyPlayed} W" else "Play any game"),
            Triple("Memory", stats.memoryPercent, if (stats.memoryPlayed > 0) "${stats.memoryWins}/${stats.memoryPlayed} W" else "Play trick / solo"),
            Triple("Bluff", stats.bluffPercent, if (stats.bluffPlayed > 0) "${stats.bluffWins}/${stats.bluffPlayed} W" else "Play bluff / shed"),
            Triple("Speed", stats.speedPercent, speedDetail)
        )
    }
    val displaySkills: List<Triple<String, Int?, String>> = if (!showLive && hasBaseSkills) {
        info.skills.map { Triple(it.label, it.percent, "") }
    } else {
        liveSkills
    }
    val minCalibrationMatches = 3
    val isCalibrating = showLive && stats.played < minCalibrationMatches

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0A241A),
            border = BorderStroke(
                width = 1.6.dp,
                brush = Brush.verticalGradient(
                    listOf(DeckColors.GoldAccent, accent.copy(alpha = 0.65f), Color(0xFF6B501B))
                )
            ),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF103828), Color(0xFF081C14))
                        )
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header: Nickname Badge + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = DeckColors.GoldAccent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = info.nickname,
                                color = DeckColors.GoldAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Hero Section: Live Blinking Rig + Name + Style + Lucky Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.BottomCenter,
                        modifier = Modifier
                            .size(116.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.radialGradient(
                                    listOf(accent.copy(alpha = 0.28f), Color(0xFF071B13))
                                )
                            )
                            .padding(top = 6.dp)
                    ) {
                        ToonCharacterHead(
                            avatar = avatar,
                            mood = ToonMood.IDLE,
                            isTurn = isSelected,
                            accentColor = accent,
                            size = 108.dp,
                            useSeatedPose = true
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = avatar.displayName,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 28.sp
                        )
                        Text(
                            text = avatar.role,
                            color = DeckColors.GoldAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.07f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
                            Text(
                                text = info.playStyle,
                                color = Color(0xFFD8EFE4),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        // Lucky Card Mini Ivory Badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFFFCF7EC),
                                border = BorderStroke(1.dp, Color(0xFFD5C4A1)),
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(width = 30.dp, height = 40.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = info.luckyCardRank,
                                        color = if (info.luckyCardIsRed) Color(0xFFDC2626) else Color(0xFF111827),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        lineHeight = 12.sp
                                    )
                                    Text(
                                        text = info.luckyCardSuit,
                                        color = if (info.luckyCardIsRed) Color(0xFFDC2626) else Color(0xFF111827),
                                        fontSize = 12.sp,
                                        lineHeight = 12.sp
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "LUCKY CARD",
                                    color = DeckColors.GoldAccent.copy(alpha = 0.85f),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = info.luckyCardLabel,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Signature Trait
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.30f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "SIGNATURE",
                            color = DeckColors.GoldAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = info.signatureTrait,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Skill Meters with Base | Live Toggle
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SKILLS",
                            color = DeckColors.GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color.Black.copy(alpha = 0.35f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
                            Row(modifier = Modifier.padding(2.dp)) {
                                if (hasBaseSkills) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(if (!showLive) DeckColors.GoldAccent else Color.Transparent)
                                            .clickable { showLive = false }
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Base",
                                            color = if (!showLive) Color(0xFF1A1204) else Color(0xFFB3D5C5),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (showLive) Color(0xFF34D399) else Color.Transparent)
                                        .clickable { showLive = true }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "Live",
                                        color = if (showLive) Color(0xFF062419) else Color(0xFFB3D5C5),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (isCalibrating) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = DeckColors.GoldAccent.copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Calibrating · ${stats.played}/$minCalibrationMatches player matches logged as ${avatar.displayName}",
                                color = Color(0xFFF5E19E),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    displaySkills.forEach { (label, pct, detail) ->
                        val target = if (revealBars && pct != null) (pct.coerceIn(0, 100) / 100f) else 0f
                        val fill by animateFloatAsState(
                            targetValue = target,
                            animationSpec = tween(durationMillis = 520),
                            label = "skill_${if (showLive) "live" else "base"}_$label"
                        )
                        val barColor = when {
                            pct == null -> Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.12f)))
                            pct >= 90 -> Brush.horizontalGradient(listOf(Color(0xFF34D399), DeckColors.GoldAccent))
                            pct >= 60 -> Brush.horizontalGradient(listOf(Color(0xFF22C55E), Color(0xFF86EFAC)))
                            else -> Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFFFDE68A)))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = Color(0xFFE5F4EC),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (detail.isNotEmpty()) {
                                        Text(
                                            text = detail,
                                            color = Color(0xFF9CC6B2),
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                                Text(
                                    text = if (pct == null) "—" else "$pct%",
                                    color = DeckColors.GoldAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fill)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(barColor)
                                )
                            }
                        }
                    }

                    Text(
                        text = if (!showLive) {
                            "Character base rating · Switch to Live for your real stats."
                        } else {
                            "Calculated only when you play as ${avatar.displayName} — bot games never count."
                        },
                        color = Color(0xFF9CC6B2),
                        fontSize = 10.sp
                    )
                }

                // Favorite Games (Tap to launch; character joins as opponent if you're not playing as them!)
                if (info.favoriteGames.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "FAVORITE GAMES · TAP TO PLAY",
                            color = DeckColors.GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            info.favoriteGames.forEach { mode ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF154532),
                                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.45f)),
                                    modifier = Modifier.clickable { onLaunchFavoriteGame(mode) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = DeckColors.GoldAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = friendlyGameName(mode),
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                        if (!isSelected) {
                            Text(
                                text = "${avatar.displayName} joins as your opponent in multiplayer favorite games.",
                                color = Color(0xFFB3D5C5),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }

                // Play Records
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PLAY RECORDS",
                            color = DeckColors.GoldAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        stats.avgTurnSeconds?.let { avgSec ->
                            Text(
                                text = String.format("Avg %.1fs / move", avgSec),
                                color = Color(0xFF9CC6B2),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecordTile("Played", "${stats.played}", Modifier.weight(1f))
                        RecordTile("Wins", "${stats.wins}", Modifier.weight(1f), valueColor = Color(0xFF6EE7B7))
                        RecordTile("Losses", "${stats.losses}", Modifier.weight(1f), valueColor = Color(0xFFFDA4AF))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecordTile("Draws", "${stats.draws}", Modifier.weight(1f), valueColor = Color(0xFFFDE68A))
                        RecordTile("Win %", "${stats.winRatePercent}%", Modifier.weight(1f))
                        RecordTile("Best Streak", "${stats.bestStreak}", Modifier.weight(1f), valueColor = DeckColors.GoldAccent)
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                // Primary Action Button
                Button(
                    onClick = {
                        onSelect()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSelected) Color(0xFF1E5740) else DeckColors.GoldAccent,
                        contentColor = if (isSelected) Color.White else Color(0xFF1A1204)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Selected as Your Character",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    } else {
                        Text(
                            text = "Play as ${avatar.displayName}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecordTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.White
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(
                text = value,
                color = valueColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = label,
                color = Color(0xFFB3D5C5),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
