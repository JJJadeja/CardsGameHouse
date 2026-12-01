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
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.deckhouse.cardtable.model.CardBackTheme
import com.deckhouse.cardtable.model.CharacterAvatar
import com.deckhouse.cardtable.model.FeltTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

private val Context.deckDataStore by preferencesDataStore(name = "deckhouse_prefs")

data class LocalSaveState(
    val playerName: String = "Player 01",
    val elo: Int = 1420,
    val wins: Int = 14,
    val feltTheme: FeltTheme = FeltTheme.EMERALD,
    val cardBack: CardBackTheme = CardBackTheme.EMERALD_FILIGREE,
    val hapticsEnabled: Boolean = true,
    val selectedCharacter: CharacterAvatar = CharacterAvatar.CARD_KID
)

class DeckCustomizationStore(private val context: Context) {
    private val KEY_NAME = stringPreferencesKey("player_name")
    private val KEY_ELO = intPreferencesKey("player_elo")
    private val KEY_WINS = intPreferencesKey("player_wins")
    private val KEY_FELT = stringPreferencesKey("felt_theme")
    private val KEY_BACK = stringPreferencesKey("card_back")
    private val KEY_HAPTICS = booleanPreferencesKey("haptics_enabled")
    private val KEY_CHARACTER = stringPreferencesKey("selected_character")

    val stateFlow: Flow<LocalSaveState> = context.deckDataStore.data.map { prefs ->
        LocalSaveState(
            playerName = prefs[KEY_NAME] ?: "Player 01",
            elo = prefs[KEY_ELO] ?: 1420,
            wins = prefs[KEY_WINS] ?: 14,
            feltTheme = runCatching { FeltTheme.valueOf(prefs[KEY_FELT] ?: "EMERALD") }
                .getOrDefault(FeltTheme.EMERALD),
            cardBack = runCatching { CardBackTheme.valueOf(prefs[KEY_BACK] ?: "EMERALD_FILIGREE") }
                .getOrDefault(CardBackTheme.EMERALD_FILIGREE),
            hapticsEnabled = prefs[KEY_HAPTICS] ?: true,
            selectedCharacter = runCatching { CharacterAvatar.valueOf(prefs[KEY_CHARACTER] ?: "CARD_KID") }
                .getOrDefault(CharacterAvatar.CARD_KID)
        )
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

    suspend fun saveMatchOutcome(won: Boolean) {
        context.deckDataStore.edit { prefs ->
            val currentElo = prefs[KEY_ELO] ?: 1420
            val currentWins = prefs[KEY_WINS] ?: 14
            prefs[KEY_ELO] = (currentElo + if (won) 18 else -11).coerceAtLeast(800)
            prefs[KEY_WINS] = currentWins + if (won) 1 else 0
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
