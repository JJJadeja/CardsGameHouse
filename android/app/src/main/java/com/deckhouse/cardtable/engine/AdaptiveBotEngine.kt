package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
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
        trumpSuit: Suit?,
        playedIds: Set<String>,
        difficulty: BotDifficulty,
        mySeat: Int = -1,
        teamMode: Boolean = false,
        secondCardBig: Boolean = false,
        prioritizeTens: Boolean = false
    ): PlayingCard {
        val leadSuit = currentTrick.firstOrNull()?.card?.suit
        val legal = legalTrickCards(hand, leadSuit)
        if (legal.size == 1) return legal.first()

        val curBestPlay = winningPlay(currentTrick, trumpSuit, secondCardBig)
        val partnerWinning = teamMode && mySeat >= 0 && curBestPlay != null && (curBestPlay.seatIndex % 2 == mySeat % 2)
        val hasTenOnTrick = prioritizeTens && currentTrick.any { it.card.rank == Rank.TEN }

        val scored = legal.map { card ->
            var score = evaluateTrickCard(
                card = card,
                leadSuit = leadSuit,
                trumpSuit = trumpSuit,
                playedIds = playedIds,
                curBest = curBestPlay?.card,
                partnerWinning = partnerWinning,
                secondCardBig = secondCardBig,
                prioritizeTens = prioritizeTens,
                hasTenOnTrick = hasTenOnTrick
            )
            score += (Random.nextDouble() - 0.5) * difficulty.noiseAmplitude
            card to score
        }.sortedByDescending { it.second }

        val shouldSwitchTempo = scored.size > 1 && Random.nextDouble() < difficulty.bluffProbability && !hasTenOnTrick
        return if (shouldSwitchTempo) scored[1].first else scored.first().first
    }

    fun winningSeat(trick: List<TrickPlay>, trumpSuit: Suit?, secondCardBig: Boolean = false): Int {
        return winningPlay(trick, trumpSuit, secondCardBig)?.seatIndex ?: 0
    }

    private fun winningPlay(trick: List<TrickPlay>, trumpSuit: Suit?, secondCardBig: Boolean): TrickPlay? {
        if (trick.isEmpty()) return null
        val leadSuit = trick.first().card.suit
        var best = trick.first()
        for (play in trick.drop(1)) {
            if (beats(play.card, best.card, leadSuit, trumpSuit, secondCardBig)) {
                best = play
            }
        }
        return best
    }

    private fun beats(
        cand: PlayingCard,
        best: PlayingCard,
        leadSuit: Suit,
        trumpSuit: Suit?,
        secondCardBig: Boolean
    ): Boolean {
        val candTrump = trumpSuit != null && cand.suit == trumpSuit
        val bestTrump = trumpSuit != null && best.suit == trumpSuit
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
        trumpSuit: Suit?,
        playedIds: Set<String>,
        curBest: PlayingCard?,
        partnerWinning: Boolean,
        secondCardBig: Boolean,
        prioritizeTens: Boolean,
        hasTenOnTrick: Boolean
    ): Double {
        val isTrump = trumpSuit != null && card.suit == trumpSuit
        val isTen = card.rank == Rank.TEN
        if (leadSuit == null) {
            val higherUnplayed = Rank.entries.count { r ->
                r.power > card.rank.power && "${card.suit.name}-${r.name}" !in playedIds
            }
            val tenPenalty = if (prioritizeTens && isTen) -18.0 else 0.0
            return (if (higherUnplayed == 0 && !isTrump) 36.0 else (15 - card.rank.power) * 1.4 - if (isTrump) 8.0 else 0.0) + tenPenalty
        }
        if (partnerWinning) {
            val partnerStrong = curBest != null && (curBest.rank == Rank.ACE || (trumpSuit != null && curBest.suit == trumpSuit))
            val feedTen = if (prioritizeTens && isTen && partnerStrong) 28.0 else if (prioritizeTens && isTen) -8.0 else 0.0
            val avoidOvertrump = if (isTrump) -28.0 else 0.0
            return (16 - card.rank.power) * 1.9 + feedTen + avoidOvertrump
        }
        val canWin = curBest != null && beats(card, curBest, leadSuit, trumpSuit, secondCardBig)
        return if (canWin) {
            val winBase = if (hasTenOnTrick) 58.0 else 32.0
            val cutCost = if (isTrump && card.suit != leadSuit) 4.0 else 0.0
            winBase - card.rank.power * 0.6 - cutCost
        } else {
            val tenLoss = if (prioritizeTens && isTen) -38.0 else 0.0
            val trumpSave = if (isTrump) -22.0 else 0.0
            (16 - card.rank.power) * 1.8 + tenLoss + trumpSave
        }
    }
}
