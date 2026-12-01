package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Suit
import kotlin.random.Random

data class TrickPlay(
    val seatIndex: Int,
    val card: PlayingCard
)

class AdaptiveBotEngine {

    fun legalTrickCards(hand: List<PlayingCard>, leadSuit: Suit?): List<PlayingCard> {
        if (leadSuit == null) return hand
        return hand.filter { it.suit == leadSuit }.ifEmpty { hand }
    }

    fun chooseTrickCard(
        hand: List<PlayingCard>,
        currentTrick: List<TrickPlay>,
        trumpSuit: Suit,
        playedIds: Set<String>,
        difficulty: BotDifficulty
    ): PlayingCard {
        val leadSuit = currentTrick.firstOrNull()?.card?.suit
        val legal = legalTrickCards(hand, leadSuit)
        if (legal.size == 1) return legal.first()

        val scored = legal.map { card ->
            var score = evaluateTrickCard(card, leadSuit, trumpSuit, playedIds)
            score += (Random.nextDouble() - 0.5) * difficulty.noiseAmplitude
            card to score
        }.sortedByDescending { it.second }

        val shouldSwitchTempo = scored.size > 1 && Random.nextDouble() < difficulty.bluffProbability
        return if (shouldSwitchTempo) scored[1].first else scored.first().first
    }

    fun winningSeat(trick: List<TrickPlay>, trumpSuit: Suit, secondCardBig: Boolean = false): Int {
        if (trick.isEmpty()) return 0
        val leadSuit = trick.first().card.suit
        var best = trick.first()
        for (play in trick.drop(1)) {
            if (beats(play.card, best.card, leadSuit, trumpSuit, secondCardBig)) {
                best = play
            }
        }
        return best.seatIndex
    }

    private fun beats(
        cand: PlayingCard,
        best: PlayingCard,
        leadSuit: Suit,
        trumpSuit: Suit,
        secondCardBig: Boolean
    ): Boolean {
        val candTrump = cand.suit == trumpSuit
        val bestTrump = best.suit == trumpSuit
        if (candTrump && !bestTrump) return true
        if (!candTrump && bestTrump) return false
        if (candTrump && bestTrump) {
            return if (secondCardBig) cand.rank.power >= best.rank.power else cand.rank.power > best.rank.power
        }
        val candFollows = cand.suit == leadSuit
        val bestFollows = best.suit == leadSuit
        if (candFollows && !bestFollows) return true
        if (!candFollows && bestFollows) return false
        return if (secondCardBig) cand.rank.power >= best.rank.power else cand.rank.power > best.rank.power
    }

    private fun evaluateTrickCard(
        card: PlayingCard,
        leadSuit: Suit?,
        trumpSuit: Suit,
        playedIds: Set<String>
    ): Double {
        val isTrump = card.suit == trumpSuit
        return if (leadSuit == null) {
            val higherUnplayed = listOf(14, 13, 12, 11).count { p ->
                p > card.rank.power && "${card.suit.name}-$p" !in playedIds
            }
            if (higherUnplayed == 0 && !isTrump) 36.0 else (15 - card.rank.power) * 1.4
        } else {
            if (isTrump) 26.0 - card.rank.power * 0.5 else (15 - card.rank.power) * 1.6
        }
    }
}
