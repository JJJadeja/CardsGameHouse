package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import kotlin.random.Random

data class HazariSubEval(
    val tier: Int,
    val label: String,
    val tieScore: Int,
    val cardPoints: Int
)

object TrickVariantsEngine {

    fun twentyNinePoints(card: PlayingCard): Int = when (card.rank) {
        Rank.JACK -> 3
        Rank.NINE -> 2
        Rank.ACE, Rank.TEN -> 1
        else -> 0
    }

    fun twentyNineRankPower(rank: Rank): Int = when (rank) {
        Rank.JACK -> 8
        Rank.NINE -> 7
        Rank.ACE -> 6
        Rank.TEN -> 5
        Rank.KING -> 4
        Rank.QUEEN -> 3
        Rank.EIGHT -> 2
        Rank.SEVEN -> 1
        else -> 0
    }

    fun euchreLeftBowerSuit(trump: Suit): Suit = when (trump) {
        Suit.SPADES -> Suit.CLUBS
        Suit.CLUBS -> Suit.SPADES
        Suit.HEARTS -> Suit.DIAMONDS
        Suit.DIAMONDS -> Suit.HEARTS
    }

    fun effectiveSuit(card: PlayingCard, mode: GameMode, trump: Suit?): Suit {
        if (mode == GameMode.EUCHRE && trump != null && card.rank == Rank.JACK && card.suit == euchreLeftBowerSuit(trump)) {
            return trump
        }
        return card.suit
    }

    fun rankPowerForMode(card: PlayingCard, mode: GameMode, trump: Suit?): Int = when (mode) {
        GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX -> twentyNineRankPower(card.rank)
        GameMode.EUCHRE -> {
            if (trump != null && card.rank == Rank.JACK && card.suit == trump) 20
            else if (trump != null && card.rank == Rank.JACK && card.suit == euchreLeftBowerSuit(trump)) 19
            else card.rank.power
        }
        else -> card.rank.power
    }

    fun legalCards(
        hand: List<PlayingCard>,
        leadSuit: Suit?,
        mode: GameMode,
        trump: Suit?
    ): List<PlayingCard> {
        if (leadSuit == null) return hand
        val matching = hand.filter { effectiveSuit(it, mode, trump) == leadSuit }
        return matching.ifEmpty { hand }
    }

    fun winningSeat(
        trick: List<TrickPlay>,
        mode: GameMode,
        trump: Suit?
    ): Int {
        if (trick.isEmpty()) return 0
        val leadSuit = effectiveSuit(trick.first().card, mode, trump)
        var best = trick.first()
        for (play in trick.drop(1)) {
            if (beats(play.card, best.card, leadSuit, mode, trump)) {
                best = play
            }
        }
        return best.seatIndex
    }

    private fun beats(
        cand: PlayingCard,
        best: PlayingCard,
        leadSuit: Suit,
        mode: GameMode,
        trump: Suit?
    ): Boolean {
        val cSuit = effectiveSuit(cand, mode, trump)
        val bSuit = effectiveSuit(best, mode, trump)
        val cTrump = trump != null && cSuit == trump
        val bTrump = trump != null && bSuit == trump
        if (cTrump && !bTrump) return true
        if (!cTrump && bTrump) return false
        val firstCardWinsTie = mode != GameMode.FIFTY_SIX // In 56, 1st identical card wins ties (unless special; web uses first wins)
        val cp = rankPowerForMode(cand, mode, trump)
        val bp = rankPowerForMode(best, mode, trump)
        if (cTrump && bTrump) {
            return if (firstCardWinsTie) cp > bp else cp > bp
        }
        val cLead = cSuit == leadSuit
        val bLead = bSuit == leadSuit
        if (cLead && !bLead) return true
        if (!cLead && bLead) return false
        return cp > bp
    }

    fun chooseBotCard(
        hand: List<PlayingCard>,
        currentTrick: List<TrickPlay>,
        mode: GameMode,
        trump: Suit?,
        difficulty: BotDifficulty
    ): PlayingCard {
        val leadSuit = currentTrick.firstOrNull()?.let { effectiveSuit(it.card, mode, trump) }
        val legal = legalCards(hand, leadSuit, mode, trump)
        if (legal.size == 1) return legal.first()

        val scored = legal.map { card ->
            val p = rankPowerForMode(card, mode, trump)
            val isTrump = trump != null && effectiveSuit(card, mode, trump) == trump
            var score = if (mode == GameMode.HEARTS) {
                val penaltyRisk = (if (card.suit == Suit.HEARTS) 12.0 else 0.0) +
                    (if (card.suit == Suit.SPADES && card.rank == Rank.QUEEN) 40.0 else 0.0)
                if (leadSuit == null) (15 - p) * 1.4 - penaltyRisk
                else -p * 1.3 - (if (penaltyRisk > 0) -18.0 else 0.0)
            } else {
                if (leadSuit == null) {
                    (if (isTrump) 8.0 else 16.0) + p * 1.3
                } else {
                    val curBest = currentTrick.maxByOrNull { rankPowerForMode(it.card, mode, trump) }?.card
                    val canWin = curBest != null && beats(card, curBest, leadSuit, mode, trump)
                    if (canWin) 25.0 - p * 0.4 else (16.0 - p) * 1.4
                }
            }
            score += (Random.nextDouble() - 0.5) * difficulty.noiseAmplitude
            card to score
        }.sortedByDescending { it.second }

        return scored.first().first
    }

    fun kachufulRoundSequence(players: Int): List<Int> {
        val maxCards = (52 / players).coerceAtMost(7).coerceAtLeast(3)
        return listOf(3, 4, maxCards.coerceAtLeast(5), 4, 3)
    }

    fun kachufulTrumpForRound(roundIdx: Int): Suit? = when (roundIdx % 5) {
        0 -> Suit.SPADES
        1 -> Suit.DIAMONDS
        2 -> Suit.CLUBS
        3 -> Suit.HEARTS
        else -> null // No Trump
    }

    fun hazariCardPoints(card: PlayingCard): Int =
        if (card.rank.power >= 10) 10 else 5

    fun evaluateHazariSubHand(cards: List<PlayingCard>): HazariSubEval {
        val pts = cards.sumOf { hazariCardPoints(it) }
        val sorted = cards.sortedByDescending { it.rank.power }
        val powers = sorted.map { it.rank.power }
        if (cards.size < 3) {
            return HazariSubEval(1, "High ${sorted.firstOrNull()?.rank?.label ?: ""}", powers.firstOrNull() ?: 0, pts)
        }
        val sameSuit = cards.all { it.suit == cards.first().suit }
        val allSameRank = cards.all { it.rank == cards.first().rank }
        if (allSameRank) {
            return HazariSubEval(6, "Troy (${cards.first().rank.label})", 6000 + powers.first(), pts)
        }
        val isRun3 = cards.size == 3 && (
            (powers[0] - 1 == powers[1] && powers[1] - 1 == powers[2]) ||
                (powers == listOf(14, 3, 2))
            )
        val isRun4 = cards.size == 4 && (
            (powers[0] - 1 == powers[1] && powers[1] - 1 == powers[2] && powers[2] - 1 == powers[3]) ||
                (powers == listOf(14, 4, 3, 2))
            )
        val isRun = isRun3 || isRun4
        val highTie = powers.fold(0) { acc, p -> acc * 15 + p }
        if (isRun && sameSuit) return HazariSubEval(5, "Color Run", 500000 + highTie, pts)
        if (isRun) return HazariSubEval(4, "Run", 400000 + highTie, pts)
        if (sameSuit) return HazariSubEval(3, "Color", 300000 + highTie, pts)
        val pairs = cards.groupBy { it.rank }.filter { it.value.size >= 2 }
        if (pairs.isNotEmpty()) {
            val pairPow = pairs.keys.maxOf { it.power }
            return HazariSubEval(2, "Pair (${pairs.keys.first().label})", 200000 + pairPow * 100 + powers.first(), pts)
        }
        return HazariSubEval(1, "High ${sorted.first().rank.label}", highTie, pts)
    }

    fun autoArrangeHazari(hand: List<PlayingCard>): List<PlayingCard> {
        val remaining = hand.toMutableList()
        val groups = mutableListOf<List<PlayingCard>>()
        // Greedy extract best 3-card groups first (Troy -> Color Run -> Run -> Color -> Pair)
        repeat(3) {
            var bestCombo: List<PlayingCard>? = null
            var bestScore = -1
            for (i in 0 until remaining.size) {
                for (j in i + 1 until remaining.size) {
                    for (k in j + 1 until remaining.size) {
                        val cand = listOf(remaining[i], remaining[j], remaining[k])
                        val ev = evaluateHazariSubHand(cand)
                        if (ev.tieScore > bestScore) {
                            bestScore = ev.tieScore
                            bestCombo = cand
                        }
                    }
                }
            }
            if (bestCombo != null) {
                groups.add(bestCombo)
                bestCombo.forEach { remaining.remove(it) }
            }
        }
        groups.add(remaining)
        return groups.flatten()
    }
}
