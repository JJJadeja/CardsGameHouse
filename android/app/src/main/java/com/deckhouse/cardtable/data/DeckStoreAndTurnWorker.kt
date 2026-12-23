package com.deckhouse.cardtable.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.FeltTheme
import com.deckhouse.cardtable.model.GameMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

private val Context.deckDataStore by preferencesDataStore(name = "deckhouse_prefs")

data class CharacterPlayStats(
    val played: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val strategyPlayed: Int = 0,
    val strategyWins: Int = 0,
    val memoryPlayed: Int = 0,
    val memoryWins: Int = 0,
    val bluffPlayed: Int = 0,
    val bluffWins: Int = 0,
    val totalTurnMs: Long = 0L,
    val turnCount: Int = 0
) {
    val winRatePercent: Int
        get() = if (played <= 0) 0 else ((wins.toFloat() / played.toFloat()) * 100f).toInt().coerceIn(0, 100)

    val avgTurnSeconds: Float?
        get() = if (turnCount <= 0) null else (totalTurnMs.toFloat() / turnCount.toFloat()) / 1000f

    val strategyPercent: Int?
        get() = if (strategyPlayed <= 0) null else ((winRatePercent * 0.85f) + (bestStreak * 3).coerceAtMost(15)).toInt().coerceIn(0, 100)

    val memoryPercent: Int?
        get() = if (memoryPlayed <= 0) null else ((memoryWins.toFloat() / memoryPlayed.toFloat()) * 100f).toInt().coerceIn(0, 100)

    val bluffPercent: Int?
        get() = if (bluffPlayed <= 0) null else ((bluffWins.toFloat() / bluffPlayed.toFloat()) * 100f).toInt().coerceIn(0, 100)

    val speedPercent: Int?
        get() {
            val s = avgTurnSeconds ?: return null
            return when {
                s <= 1.5f -> 100
                s <= 8.5f -> (100f - ((s - 1.5f) / 7.0f) * 75f).toInt().coerceIn(25, 100)
                else -> (25f - (s - 8.5f) * 2f).toInt().coerceAtLeast(15)
            }
        }
}

private val MEMORY_GAME_MODES: Set<String> = setOf(
    "MINDI", "SOLITAIRE", "SPIDER", "FREECELL", "PYRAMID", "TRIPEAKS", "MEMORY",
    "GOLF", "GO_FISH", "OLD_MAID", "GULAM_CHOR", "CHOKDI", "CHATAI_GRID", "CHATAAY",
    "SEEP", "COURT_PIECE", "TWENTY_EIGHT", "TWENTY_NINE", "FIFTY_SIX", "TEEN_DO_PAANCH",
    "KACHUFUL", "SPADES", "HEARTS", "CALL_BREAK", "EUCHRE", "BID_WHIST", "MINI_BRIDGE",
    "KAALI_TEERI", "HAZARI", "CRIBBAGE", "MARRIAGE_21"
)

private val BLUFF_GAME_MODES: Set<String> = setOf(
    "THOSO", "BHABHI", "BLUFF", "DONKEY", "TEEN_PATTI", "TEXAS_HOLDEM", "OMAHA",
    "THREE_CARD_POKER", "SATTE_PE_SATTA", "SAAT_AATH", "CRAZY_8S", "UNO", "PRESIDENT",
    "BIG_TWO", "PALACE", "YANIV", "INDIAN_RUMMY", "GIN_RUMMY", "CONTRACT_RUMMY", "CANASTA"
)

data class LocalSaveState(
    val playerName: String = "Player 01",
    val elo: Int = 1420,
    val wins: Int = 14,
    val matchesPlayed: Int = 22,
    val winStreak: Int = 2,
    val bestStreak: Int = 5,
    val chips: Int = 1250,
    val favoriteGames: Set<String> = setOf("CHOKDI", "MINDI", "INDIAN_RUMMY"),
    val feltTheme: FeltTheme = FeltTheme.EMERALD,
    val cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE,
    val hapticsEnabled: Boolean = true,
    val selectedCharacter: CharacterAvatar = CharacterAvatar.CARD_KID,
    val characterMatches: Map<String, Int> = emptyMap(),
    val characterWins: Map<String, Int> = emptyMap(),
    val characterStats: Map<String, CharacterPlayStats> = emptyMap()
) {
    val winRatePercent: Int
        get() = if (matchesPlayed <= 0) 0 else ((wins.toFloat() / matchesPlayed.toFloat()) * 100f).toInt().coerceIn(0, 100)

    fun statsFor(avatar: CharacterAvatar): CharacterPlayStats =
        characterStats[avatar.name] ?: CharacterPlayStats(
            played = characterMatches[avatar.name] ?: 0,
            wins = characterWins[avatar.name] ?: 0
        )

    fun matchesFor(avatar: CharacterAvatar): Int = statsFor(avatar).played
    fun winsFor(avatar: CharacterAvatar): Int = statsFor(avatar).wins
    fun winRateFor(avatar: CharacterAvatar): Int = statsFor(avatar).winRatePercent

    val rankTier: String
        get() = when {
            elo >= 1800 -> "Royal Grandmaster"
            elo >= 1600 -> "Gold Strategist"
            elo >= 1400 -> "Silver Ace"
            elo >= 1200 -> "Bronze Challenger"
            else -> "Club Novice"
        }
}

class DeckCustomizationStore(private val context: Context) {
    private val KEY_NAME = stringPreferencesKey("player_name")
    private val KEY_ELO = intPreferencesKey("player_elo")
    private val KEY_WINS = intPreferencesKey("player_wins")
    private val KEY_MATCHES = intPreferencesKey("player_matches")
    private val KEY_STREAK = intPreferencesKey("player_win_streak")
    private val KEY_BEST_STREAK = intPreferencesKey("player_best_streak")
    private val KEY_CHIPS = intPreferencesKey("player_chips")
    private val KEY_FAVORITES = stringSetPreferencesKey("favorite_games")
    private val KEY_FELT = stringPreferencesKey("felt_theme")
    private val KEY_BACK = stringPreferencesKey("card_back")
    private val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
    private val KEY_CHARACTER = stringPreferencesKey("selected_character")
    private val KEY_CHAR_RECORDS = stringPreferencesKey("character_records")

    private fun decodeCharStats(raw: String?): Map<String, CharacterPlayStats> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<String, CharacterPlayStats>()
        raw.split(",").forEach { entry ->
            val parts = entry.split(":")
            val id = parts.firstOrNull()?.trim().orEmpty()
            if (id.isEmpty()) return@forEach
            if (parts.size == 3) {
                val m = (parts[1].toIntOrNull() ?: 0).coerceAtLeast(0)
                val w = (parts[2].toIntOrNull() ?: 0).coerceIn(0, m)
                result[id] = CharacterPlayStats(
                    played = m,
                    wins = w,
                    losses = (m - w).coerceAtLeast(0),
                    strategyPlayed = m,
                    strategyWins = w
                )
            } else if (parts.size >= 15) {
                val played = (parts[1].toIntOrNull() ?: 0).coerceAtLeast(0)
                val wins = (parts[2].toIntOrNull() ?: 0).coerceIn(0, played)
                val losses = (parts[3].toIntOrNull() ?: 0).coerceAtLeast(0)
                val draws = (parts[4].toIntOrNull() ?: 0).coerceAtLeast(0)
                val streak = (parts[5].toIntOrNull() ?: 0).coerceAtLeast(0)
                val best = (parts[6].toIntOrNull() ?: 0).coerceAtLeast(streak)
                val stP = (parts[7].toIntOrNull() ?: played).coerceAtLeast(0)
                val stW = (parts[8].toIntOrNull() ?: wins).coerceIn(0, stP)
                val memP = (parts[9].toIntOrNull() ?: 0).coerceAtLeast(0)
                val memW = (parts[10].toIntOrNull() ?: 0).coerceIn(0, memP)
                val blP = (parts[11].toIntOrNull() ?: 0).coerceAtLeast(0)
                val blW = (parts[12].toIntOrNull() ?: 0).coerceIn(0, blP)
                val turnMs = (parts[13].toLongOrNull() ?: 0L).coerceAtLeast(0L)
                val turnCount = (parts[14].toIntOrNull() ?: 0).coerceAtLeast(0)
                result[id] = CharacterPlayStats(
                    played = played,
                    wins = wins,
                    losses = losses,
                    draws = draws,
                    currentStreak = streak,
                    bestStreak = best,
                    strategyPlayed = stP,
                    strategyWins = stW,
                    memoryPlayed = memP,
                    memoryWins = memW,
                    bluffPlayed = blP,
                    bluffWins = blW,
                    totalTurnMs = turnMs,
                    turnCount = turnCount
                )
            }
        }
        return result
    }

    private fun encodeCharStats(stats: Map<String, CharacterPlayStats>): String =
        stats.entries.joinToString(",") { (k, s) ->
            listOf(
                k, s.played, s.wins, s.losses, s.draws,
                s.currentStreak, s.bestStreak,
                s.strategyPlayed, s.strategyWins,
                s.memoryPlayed, s.memoryWins,
                s.bluffPlayed, s.bluffWins,
                s.totalTurnMs, s.turnCount
            ).joinToString(":")
        }

    val stateFlow: Flow<LocalSaveState> = context.deckDataStore.data.map { prefs ->
        val charStats = decodeCharStats(prefs[KEY_CHAR_RECORDS])
        val charMatches = charStats.mapValues { it.value.played }
        val charWins = charStats.mapValues { it.value.wins }
        LocalSaveState(
            playerName = prefs[KEY_NAME] ?: "Player 01",
            elo = prefs[KEY_ELO] ?: 1420,
            wins = prefs[KEY_WINS] ?: 14,
            matchesPlayed = prefs[KEY_MATCHES] ?: 22,
            winStreak = prefs[KEY_STREAK] ?: 2,
            bestStreak = prefs[KEY_BEST_STREAK] ?: 5,
            chips = prefs[KEY_CHIPS] ?: 1250,
            favoriteGames = prefs[KEY_FAVORITES] ?: setOf("CHOKDI", "MINDI", "INDIAN_RUMMY"),
            feltTheme = runCatching { FeltTheme.valueOf(prefs[KEY_FELT] ?: "EMERALD") }
                .getOrDefault(FeltTheme.EMERALD),
            cardBack = runCatching { CardBackTheme.valueOf(prefs[KEY_BACK] ?: "EMERALD_FILIGREE") }
                .getOrDefault(CardBackTheme.EMERALD_FILIGREE),
            hapticsEnabled = prefs[KEY_HAPTICS] ?: true,
            selectedCharacter = runCatching { CharacterAvatar.valueOf(prefs[KEY_CHARACTER] ?: "CARD_KID") }
                .getOrDefault(CharacterAvatar.CARD_KID),
            characterMatches = charMatches,
            characterWins = charWins,
            characterStats = charStats
        )
    }

    suspend fun savePlayerName(name: String) {
        val cleaned = name.trim().take(20).ifEmpty { "Player 01" }
        context.deckDataStore.edit { prefs ->
            prefs[KEY_NAME] = cleaned
        }
    }

    suspend fun saveSelectedCharacter(character: CharacterAvatar) {
        context.deckDataStore.edit { prefs ->
            prefs[KEY_CHARACTER] = character.name
        }
    }

    suspend fun toggleFavoriteGame(modeName: String) {
        context.deckDataStore.edit { prefs ->
            val current = (prefs[KEY_FAVORITES] ?: setOf("CHOKDI", "MINDI", "INDIAN_RUMMY")).toMutableSet()
            if (modeName in current) current.remove(modeName) else current.add(modeName)
            prefs[KEY_FAVORITES] = current
        }
    }

    suspend fun saveCustomization(
        feltTheme: FeltTheme,
        cardBack: CardBackTheme,
        haptics: Boolean,
        character: CharacterAvatar
    ) {
        context.deckDataStore.edit { prefs ->
            prefs[KEY_FELT] = feltTheme.name
            prefs[KEY_BACK] = cardBack.name
            prefs[KEY_HAPTICS] = haptics
            prefs[KEY_CHARACTER] = character.name
        }
    }

    /**
     * Records outcome strictly for the active PLAYER character (never bot seats).
     */
    suspend fun saveMatchOutcome(
        won: Boolean,
        gameMode: GameMode? = null,
        isDraw: Boolean = false,
        turnMsTotal: Long = 0L,
        turnCount: Int = 0
    ) {
        context.deckDataStore.edit { prefs ->
            val currentElo = prefs[KEY_ELO] ?: 1420
            val currentWins = prefs[KEY_WINS] ?: 14
            val currentMatches = prefs[KEY_MATCHES] ?: 22
            val currentStreak = prefs[KEY_STREAK] ?: 2
            val currentBest = prefs[KEY_BEST_STREAK] ?: 5
            val currentChips = prefs[KEY_CHIPS] ?: 1250
            val nextStreak = if (won && !isDraw) currentStreak + 1 else if (isDraw) currentStreak else 0
            prefs[KEY_ELO] = (currentElo + when {
                isDraw -> 0
                won -> 18
                else -> -11
            }).coerceAtLeast(800)
            prefs[KEY_WINS] = currentWins + if (won && !isDraw) 1 else 0
            prefs[KEY_MATCHES] = currentMatches + 1
            prefs[KEY_STREAK] = nextStreak
            prefs[KEY_BEST_STREAK] = maxOf(currentBest, nextStreak)
            prefs[KEY_CHIPS] = (currentChips + when {
                isDraw -> 25
                won -> 80
                else -> 15
            }).coerceAtLeast(100)

            val activeChar = prefs[KEY_CHARACTER] ?: "CARD_KID"
            val statsMap = decodeCharStats(prefs[KEY_CHAR_RECORDS]).toMutableMap()
            val prev = statsMap[activeChar] ?: CharacterPlayStats()
            val modeName = gameMode?.name.orEmpty()
            val isMem = modeName in MEMORY_GAME_MODES
            val isBluff = modeName in BLUFF_GAME_MODES
            val charWin = won && !isDraw
            val charStreak = if (charWin) prev.currentStreak + 1 else if (isDraw) prev.currentStreak else 0
            val safeTurns = turnCount.coerceAtLeast(0)
            val safeTurnMs = if (safeTurns > 0) turnMsTotal.coerceAtLeast(0L) else 0L

            statsMap[activeChar] = CharacterPlayStats(
                played = prev.played + 1,
                wins = prev.wins + if (charWin) 1 else 0,
                losses = prev.losses + if (!won && !isDraw) 1 else 0,
                draws = prev.draws + if (isDraw) 1 else 0,
                currentStreak = charStreak,
                bestStreak = maxOf(prev.bestStreak, charStreak),
                strategyPlayed = prev.strategyPlayed + 1,
                strategyWins = prev.strategyWins + if (charWin) 1 else 0,
                memoryPlayed = prev.memoryPlayed + if (isMem) 1 else 0,
                memoryWins = prev.memoryWins + if (isMem && charWin) 1 else 0,
                bluffPlayed = prev.bluffPlayed + if (isBluff) 1 else 0,
                bluffWins = prev.bluffWins + if (isBluff && charWin) 1 else 0,
                totalTurnMs = prev.totalTurnMs + safeTurnMs,
                turnCount = prev.turnCount + safeTurns
            )
            prefs[KEY_CHAR_RECORDS] = encodeCharStats(statsMap)
        }
    }
}

class TurnAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val matchTitle = inputData.getString("match_title") ?: "Deckhouse Table"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "deckhouse_turn_alerts"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Turn Ready Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Your turn is ready")
            .setContentText("$matchTitle is waiting for your next card.")
            .setAutoCancel(true)
            .build()

        manager.notify(matchTitle.hashCode(), notification)
        return Result.success()
    }

    companion object {
        fun scheduleTurnAlert(context: Context, matchTitle: String, delaySeconds: Long = 5) {
            val req = OneTimeWorkRequestBuilder<TurnAlertWorker>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .setInputData(workDataOf("match_title" to matchTitle))
                .build()
            WorkManager.getInstance(context).enqueue(req)
        }
    }
}
