package com.deckhouse.cardtable.model

import com.deckhouse.cardtable.data.LocalSaveState

enum class TableSpeed(val label: String, val multiplier: Float) {
    RELAXED("Relaxed", 1.45f),
    NORMAL("Normal", 1.0f),
    FAST("Fast", 0.62f)
}

data class UnoTwistSettings(
    val stacking: Boolean = false,
    val swapHands: Boolean = false,
    val shuffleHands: Boolean = false,
    val sevenZero: Boolean = false,
    val wildPlus6: Boolean = false,
    val skipEveryone: Boolean = false
)

data class PerGameSettings(
    val tableSpeed: TableSpeed? = null,
    val pauseOnAction: Boolean? = null,
    val turnTimerEnabled: Boolean? = null,
    val turnTimerSeconds: Int? = null,
    val unoTwists: UnoTwistSettings = UnoTwistSettings(),
    val spiderSuits: Int? = null,
    val defaultPlayers: Int? = null
)

data class GamePacingProfile(
    val categoryLabel: String,
    val thinkMs: Long,
    val cardActionMs: Long,
    val penaltyHoldMs: Long,
    val skipHoldMs: Long
)

object GamePacing {
    private val TRICK_MODES = setOf(
        GameMode.MINDI, GameMode.CHOKDI, GameMode.COURT_PIECE, GameMode.SPADES,
        GameMode.CALL_BREAK, GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX,
        GameMode.HEARTS, GameMode.KACHUFUL, GameMode.TEEN_DO_PAANCH, GameMode.EUCHRE,
        GameMode.BID_WHIST, GameMode.MINI_BRIDGE, GameMode.KAALI_TEERI, GameMode.HAZARI
    )

    private val SHEDDING_MODES = setOf(
        GameMode.UNO, GameMode.CRAZY_8S, GameMode.BHABHI, GameMode.THOSO,
        GameMode.BLUFF, GameMode.DONKEY, GameMode.PRESIDENT, GameMode.SATTE_PE_SATTA,
        GameMode.SAAT_AATH, GameMode.BIG_TWO, GameMode.PALACE, GameMode.YANIV,
        GameMode.OLD_MAID, GameMode.GULAM_CHOR, GameMode.GO_FISH, GameMode.THIRTY_ONE
    )

    private val RUMMY_CALC_MODES = setOf(
        GameMode.INDIAN_RUMMY, GameMode.GIN_RUMMY, GameMode.MARRIAGE_21, GameMode.CONTRACT_RUMMY,
        GameMode.CANASTA, GameMode.SEEP, GameMode.CHATAI_GRID, GameMode.CHATAAY, GameMode.CRIBBAGE
    )

    private val SOLO_MODES = setOf(
        GameMode.SOLITAIRE, GameMode.SPIDER, GameMode.PYRAMID, GameMode.FREECELL,
        GameMode.TRIPEAKS, GameMode.GOLF, GameMode.MEMORY, GameMode.HIGH_LOW, GameMode.VIDEO_POKER
    )

    private fun baseFor(mode: GameMode): GamePacingProfile = when (mode) {
        in SOLO_MODES -> GamePacingProfile("Solo", 0L, 250L, 0L, 0L)
        in RUMMY_CALC_MODES -> GamePacingProfile("Rummy & Calc", 1550L, 750L, 1450L, 1200L)
        in TRICK_MODES -> GamePacingProfile("Trick-Taking", 1150L, 600L, 1800L, 1200L)
        in SHEDDING_MODES -> GamePacingProfile("Action & Shedding", 1250L, 650L, 1950L, 1450L)
        else -> GamePacingProfile("Casino & Fast", 1000L, 550L, 1400L, 1100L)
    }

    fun categoryFor(mode: GameMode): String = baseFor(mode).categoryLabel

    fun forMode(mode: GameMode, saveState: LocalSaveState): GamePacingProfile {
        val base = baseFor(mode)
        val ov = saveState.perGameSettings[mode.name]
        val mult = (ov?.tableSpeed ?: saveState.tableSpeed).multiplier
        val pauseOn = ov?.pauseOnAction ?: saveState.pauseOnAction
        return GamePacingProfile(
            categoryLabel = base.categoryLabel,
            thinkMs = (base.thinkMs * mult).toLong(),
            cardActionMs = (base.cardActionMs * mult).toLong(),
            penaltyHoldMs = if (pauseOn) (base.penaltyHoldMs * mult).toLong() else (base.cardActionMs * 0.65f * mult).toLong(),
            skipHoldMs = if (pauseOn) (base.skipHoldMs * mult).toLong() else (base.cardActionMs * 0.6f * mult).toLong()
        )
    }
}
