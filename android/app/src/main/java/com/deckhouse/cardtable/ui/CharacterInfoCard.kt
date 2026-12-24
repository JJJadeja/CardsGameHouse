package com.deckhouse.cardtable.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.deckhouse.cardtable.R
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
    CharacterAvatar.JESAL to CharacterInfoProfile(
        avatar = CharacterAvatar.JESAL,
        nickname = "The Lucky Contractor",
        playStyle = "Pure Luck · Zero Logic",
        signatureTrait = "No logic, no skill — pure blind Chaal & contractor luck!",
        luckyCardRank = "7",
        luckyCardSuit = "♦",
        luckyCardIsRed = true,
        luckyCardLabel = "Seven of Diamonds",
        favoriteGames = listOf(GameMode.TEEN_PATTI),
        skills = listOf(
            CharacterSkillStat("Strategy", 5),
            CharacterSkillStat("Memory", 8),
            CharacterSkillStat("Bluff", 42),
            CharacterSkillStat("Speed", 88)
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

@DrawableRes
private fun royalCardArtFor(avatar: CharacterAvatar): Int = when (avatar) {
    CharacterAvatar.CARD_KID -> R.drawable.royal_card_jj
    CharacterAvatar.FOUJI -> R.drawable.royal_card_exmen
    CharacterAvatar.KANO -> R.drawable.royal_card_kano
    CharacterAvatar.VM -> R.drawable.royal_card_vm
    CharacterAvatar.MUNNABHAI -> R.drawable.royal_card_munnabhai
    CharacterAvatar.JESAL -> R.drawable.royal_card_jesal
    CharacterAvatar.BYTE -> R.drawable.royal_card_byte
}

private fun isLightArch(avatar: CharacterAvatar): Boolean =
    avatar == CharacterAvatar.VM ||
        avatar == CharacterAvatar.MUNNABHAI ||
        avatar == CharacterAvatar.JESAL ||
        avatar == CharacterAvatar.FOUJI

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
    val cardArtRes = remember(avatar) { royalCardArtFor(avatar) }
    val accent = Color(avatar.accentHex)
    val stats = saveState.statsFor(avatar)
    val hasBaseSkills = info.skills.isNotEmpty()
    var showLive by remember(avatar) { mutableStateOf(!hasBaseSkills) }
    var flipped by remember(avatar) { mutableStateOf(false) }
    var revealBars by remember(avatar, showLive, flipped) { mutableStateOf(false) }

    val rotationY by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "royal_card_flip"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "royal_foil_shimmer")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, delayMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )

    LaunchedEffect(avatar, showLive, flipped) {
        revealBars = flipped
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
    val topBaseRating = remember(info) {
        if (info.skills.isNotEmpty()) info.skills.map { it.percent }.average().toInt() else null
    }
    val showBack = rotationY > 90f

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .height(565.dp)
                .graphicsLayer {
                    this.rotationY = rotationY
                    cameraDistance = 12f * density
                }
        ) {
            if (!showBack) {
                // ================= FRONT FACE: ROYAL COLLECTOR PORTRAIT CARD =================
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF081C14),
                    border = BorderStroke(2.2.dp, DeckColors.GoldAccent),
                    shadowElevation = 24.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Full-bleed ornate gold filigree playing-card frame
                        Image(
                            painter = painterResource(id = cardArtRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Inner fine gold foil double border
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                                .border(
                                    width = 1.dp,
                                    color = Color(0xFFFFF2BE).copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                        )

                        // Subtle diagonal gold foil shimmer pass
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0xFFFFF6CE).copy(alpha = 0.14f),
                                            Color.Transparent
                                        ),
                                        start = Offset(shimmerOffset * 900f, 0f),
                                        end = Offset(shimmerOffset * 900f + 260f, 1200f)
                                    )
                                )
                        )

                        // Top-left Lucky Card Corner Index + Top-right Close
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFFCF7EC),
                                border = BorderStroke(1.2.dp, Color(0xFFC9A44C)),
                                shadowElevation = 6.dp,
                                modifier = Modifier.width(42.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 5.dp)
                                ) {
                                    Text(
                                        text = info.luckyCardRank,
                                        color = if (info.luckyCardIsRed) Color(0xFFC81E1E) else Color(0xFF111827),
                                        fontSize = 18.sp,
                                        fontFamily = FontFamily.Serif,
                                        fontWeight = FontWeight.Black,
                                        lineHeight = 18.sp
                                    )
                                    Text(
                                        text = info.luckyCardSuit,
                                        color = if (info.luckyCardIsRed) Color(0xFFC81E1E) else Color(0xFF111827),
                                        fontSize = 14.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF091F16).copy(alpha = 0.85f))
                                    .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.7f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close",
                                    tint = Color(0xFFF8E7AE),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        // Live Blinking Character Centered Inside the Ornate Arch
                        Box(
                            contentAlignment = Alignment.BottomCenter,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 74.dp, bottom = 205.dp)
                                .align(Alignment.Center)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(196.dp)
                                    .background(
                                        Brush.radialGradient(
                                            if (isLightArch(avatar)) {
                                                listOf(Color(0xFF191206).copy(alpha = 0.16f), Color.Transparent)
                                            } else {
                                                listOf(accent.copy(alpha = 0.28f), Color.Transparent)
                                            }
                                        )
                                    )
                            )
                            ToonCharacterHead(
                                avatar = avatar,
                                mood = ToonMood.IDLE,
                                isTurn = isSelected,
                                accentColor = accent,
                                size = if (isLightArch(avatar)) 164.dp else 182.dp,
                                useSeatedPose = true
                            )
                        }

                        // Bottom Royal Scrim & Engraved Typography Plate
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Transparent,
                                        0.28f to Color(0xFF071D14).copy(alpha = 0.92f),
                                        1.0f to Color(0xFF05140E)
                                    )
                                )
                                .padding(start = 18.dp, end = 18.dp, top = 46.dp, bottom = 16.dp)
                        ) {
                            Text(
                                text = "${info.nickname.uppercase()}  ·  ${avatar.role.uppercase()}",
                                color = DeckColors.GoldAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = avatar.displayName,
                                color = Color(0xFFFFF7DF),
                                fontSize = 31.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.ExtraBold,
                                lineHeight = 33.sp,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = info.playStyle,
                                color = Color(0xFFCFE7DC),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )

                            // Antique Gold Hairline Rule
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color.Transparent, DeckColors.GoldAccent.copy(alpha = 0.65f))
                                            )
                                        )
                                )
                                Text(text = "◆", color = DeckColors.GoldAccent, fontSize = 10.sp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(1.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(DeckColors.GoldAccent.copy(alpha = 0.65f), Color.Transparent)
                                            )
                                        )
                                )
                            }

                            Text(
                                text = "“${info.signatureTrait}”",
                                color = Color(0xFFF5E9C6),
                                fontSize = 12.sp,
                                fontStyle = FontStyle.Italic,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Clean unboxed collector summary bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 0.8.dp,
                                        color = DeckColors.GoldAccent.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Lucky ${info.luckyCardRank}${info.luckyCardSuit}",
                                    color = Color(0xFFFFF3C4),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = "·", color = DeckColors.GoldAccent.copy(alpha = 0.5f))
                                Text(
                                    text = if (topBaseRating != null) "Rating $topBaseRating%" else "Win ${stats.winRatePercent}%",
                                    color = Color(0xFFFFF3C4),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(text = "·", color = DeckColors.GoldAccent.copy(alpha = 0.5f))
                                Text(
                                    text = "Played ${stats.played}",
                                    color = Color(0xFFFFF3C4),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF0C2F21).copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .clickable { flipped = true }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            tint = Color(0xFFF6DF96),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Stats & Games",
                                            color = Color(0xFFF6DF96),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        onSelect()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) Color(0xFF1D5941) else DeckColors.GoldAccent,
                                        contentColor = if (isSelected) Color(0xFFFFF8DF) else Color(0xFF1A1204)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(
                                            text = "Selected",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    } else {
                                        Text(
                                            text = "Play as ${avatar.displayName}",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // ================= BACK FACE: ROYAL DOSSIER (COUNTER-ROTATED 180°) =================
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF0A261B),
                    border = BorderStroke(2.2.dp, DeckColors.GoldAccent),
                    shadowElevation = 24.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { this.rotationY = 180f }
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Faint royal frame watermark matching front face
                        Image(
                            painter = painterResource(id = cardArtRes),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.14f)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                                .border(
                                    width = 1.dp,
                                    color = DeckColors.GoldAccent.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(20.dp)
                                )
                        )

                        Column(modifier = Modifier.fillMaxSize()) {
                            // Back Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFFCF7EC),
                                        border = BorderStroke(1.dp, Color(0xFFC9A44C)),
                                        modifier = Modifier.size(width = 30.dp, height = 38.dp)
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = info.luckyCardRank,
                                                color = if (info.luckyCardIsRed) Color(0xFFC81E1E) else Color(0xFF111827),
                                                fontSize = 11.sp,
                                                fontFamily = FontFamily.Serif,
                                                fontWeight = FontWeight.Black,
                                                lineHeight = 11.sp
                                            )
                                            Text(
                                                text = info.luckyCardSuit,
                                                color = if (info.luckyCardIsRed) Color(0xFFC81E1E) else Color(0xFF111827),
                                                fontSize = 10.sp,
                                                lineHeight = 10.sp
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = avatar.displayName,
                                            color = Color(0xFFFFF7DF),
                                            fontSize = 18.sp,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "${info.nickname} · ${info.luckyCardLabel}",
                                            color = DeckColors.GoldAccent,
                                            fontSize = 10.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color(0xFF081F16).copy(alpha = 0.85f),
                                        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f)),
                                        modifier = Modifier.clickable { flipped = false }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = null,
                                                tint = Color(0xFFF4DE95),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Portrait",
                                                color = Color(0xFFF4DE95),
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
                                            .background(Color(0xFF081F16).copy(alpha = 0.85f))
                                            .border(1.dp, DeckColors.GoldAccent.copy(alpha = 0.55f), CircleShape)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Close",
                                            tint = Color(0xFFF8E7AE),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // Divider
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(DeckColors.GoldAccent.copy(alpha = 0.25f))
                            )

                            // Scrollable Dossier Content
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                // Skill Meters with Base | Live Toggle
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "ROYAL RATINGS",
                                            color = DeckColors.GoldAccent,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = Color.Black.copy(alpha = 0.4f),
                                            border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.3f))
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
                                            pct >= 90 -> Brush.horizontalGradient(listOf(Color(0xFF34D399), DeckColors.GoldAccent, Color(0xFFFFF2BE)))
                                            pct >= 60 -> Brush.horizontalGradient(listOf(Color(0xFF22C55E), Color(0xFF86EFAC)))
                                            else -> Brush.horizontalGradient(listOf(Color(0xFFD97706), Color(0xFFFDE68A)))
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
                                                        color = Color(0xFFF0F7F3),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    if (detail.isNotEmpty()) {
                                                        Text(
                                                            text = detail,
                                                            color = Color(0xFFA2CBB8),
                                                            fontSize = 10.sp
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = if (pct == null) "—" else "$pct%",
                                                    color = Color(0xFFF4DE95),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color.Black.copy(alpha = 0.45f))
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

                                // Favorite Games
                                if (info.favoriteGames.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(DeckColors.GoldAccent.copy(alpha = 0.2f))
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "FAVORITE GAMES · TAP TO PLAY",
                                            color = DeckColors.GoldAccent,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            info.favoriteGames.forEach { mode ->
                                                Surface(
                                                    shape = RoundedCornerShape(11.dp),
                                                    color = Color(0xFF134230),
                                                    border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.5f)),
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
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = friendlyGameName(mode),
                                                            color = Color(0xFFFFF6DC),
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
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(DeckColors.GoldAccent.copy(alpha = 0.2f))
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "PLAY RECORDS",
                                            color = DeckColors.GoldAccent,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Serif,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp
                                        )
                                        stats.avgTurnSeconds?.let { avgSec ->
                                            Text(
                                                text = String.format("Avg %.1fs / move", avgSec),
                                                color = Color(0xFFA2CBB8),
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
                            }

                            // Back Footer CTA
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF05140E).copy(alpha = 0.92f))
                                    .padding(horizontal = 18.dp, vertical = 12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onSelect()
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) Color(0xFF1D5941) else DeckColors.GoldAccent,
                                        contentColor = if (isSelected) Color(0xFFFFF8DF) else Color(0xFF1A1204)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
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
                                            fontSize = 13.5.sp
                                        )
                                    } else {
                                        Text(
                                            text = "Play as ${avatar.displayName}",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp
                                        )
                                    }
                                }
                            }
                        }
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
        shape = RoundedCornerShape(11.dp),
        color = Color.Black.copy(alpha = 0.3f),
        border = BorderStroke(1.dp, DeckColors.GoldAccent.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Text(
                text = value,
                color = valueColor,
                fontSize = 16.sp,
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
