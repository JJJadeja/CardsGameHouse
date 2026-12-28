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

    /**
     * Real-player Bhabhi (Thulla) & Thoso Phase 2 AI using strictly public table memory:
     * - Tracks which active players are known void in each suit (from prior thullas) so the bot
     *   stops feeding a void rival's suit and creates suspense / strategic pivots.
     * - Uses only permanently cleared cards for card counting (never counts cards picked back up).
     * - Ducks with the highest safe card below the current high card (saving 2/3 escape cards).
     * - Dumps its highest card when going last on a clean trick (zero thulla risk).
     * - Throws dangerous high cards / short-suit blockers when delivering a thulla.
     */
    fun chooseBhabhiCard(
        hand: List<PlayingCard>,
        currentTrick: List<TrickPlay>,
        mySeat: Int,
        clearedIds: Set<String>,
        knownVoidSuits: Map<Int, Set<Suit>>,
        activeTrickSeats: List<Int>,
        handSizes: List<Int>,
        difficulty: BotDifficulty,
        isOpeningTrick: Boolean = false,
        deckCount: Int = 1,
        clearedCounts: Map<String, Int> = emptyMap()
    ): PlayingCard {
        if (hand.size <= 1) return hand.first()
        if (isOpeningTrick && currentTrick.isEmpty()) {
            hand.firstOrNull { it.suit == Suit.SPADES && it.rank == Rank.ACE }?.let { return it }
        }

        val copiesPerRank = deckCount.coerceAtLeast(1)
        val otherActiveSeats = handSizes.indices.filter { it != mySeat && handSizes[it] > 0 }
        val isHeadsUp = otherActiveSeats.size == 1
        val remainingInTrick = activeTrickSeats.filter { s ->
            s != mySeat && currentTrick.none { it.seatIndex == s } && handSizes.getOrElse(s) { 0 } > 0
        }
        val leadSuit = currentTrick.firstOrNull()?.card?.suit
        val countsBySuit = hand.groupingBy { it.suit }.eachCount()
        val noiseAmp = when (difficulty) {
            BotDifficulty.GRANDMASTER -> 1.2
            BotDifficulty.TACTICAL -> 4.0
            BotDifficulty.CASUAL -> 10.0
        }
        val rememberVoidWeight = when (difficulty) {
            BotDifficulty.GRANDMASTER -> 1.0
            BotDifficulty.TACTICAL -> 0.94
            BotDifficulty.CASUAL -> 0.62
        }

        fun clearedCopyCount(suit: Suit, rank: Rank): Int {
            val key = "${suit.name}-${rank.name}"
            val tracked = clearedCounts[key]
            if (tracked != null) return tracked.coerceIn(0, copiesPerRank)
            return if (key in clearedIds) 1 else 0
        }

        fun unplayedCountInSuit(suit: Suit): Int {
            val tableCount = currentTrick.count { it.card.suit == suit }
            val myCount = countsBySuit[suit] ?: 0
            val clearedCount = Rank.entries.sumOf { r -> clearedCopyCount(suit, r) }
            return (13 * copiesPerRank - clearedCount - myCount - tableCount).coerceAtLeast(0)
        }

        fun higherUnplayedCount(card: PlayingCard): Int {
            val inMyHand = hand.count { it.suit == card.suit && it.rank.power > card.rank.power }
            val onTable = currentTrick.count { it.card.suit == card.suit && it.card.rank.power > card.rank.power }
            val clearedHigher = Rank.entries
                .filter { it.power > card.rank.power }
                .sumOf { r -> clearedCopyCount(card.suit, r) }
            val totalHigher = Rank.entries.count { it.power > card.rank.power } * copiesPerRank
            return (totalHigher - inMyHand - onTable - clearedHigher).coerceAtLeast(0)
        }

        // 1) LEADING A NEW TRICK
        if (leadSuit == null) {
            val minRivalCards = otherActiveSeats.minOfOrNull { handSizes.getOrElse(it) { 99 } } ?: 99
            val scored = hand.map { card ->
                val suit = card.suit
                val voidRivals = otherActiveSeats.filter { s -> suit in knownVoidSuits[s].orEmpty() }
                val voidCount = voidRivals.size
                val unplayed = unplayedCountInSuit(suit)
                val higherOut = higherUnplayedCount(card)
                val mySuitCount = countsBySuit[suit] ?: 1
                val power = card.rank.power

                var score = 0.0
                // Primary real-player rule: STOP leading a suit into someone who already gave thulla in it!
                if (voidCount > 0) {
                    val urgentLowRival = voidRivals.any { handSizes.getOrElse(it) { 99 } <= 2 }
                    score -= (145.0 * voidCount + if (urgentLowRival) 65.0 else 0.0) * rememberVoidWeight
                }
                // Depleted suits carry huge hidden-void thulla risk
                if (unplayed <= otherActiveSeats.size - 1) {
                    score -= (42.0 - unplayed * 8.0).coerceAtLeast(10.0) * rememberVoidWeight
                }
                // Boss-card awareness: avoid leading A/K/Q into a full table or heads-up unless no safer suit exists
                if (higherOut == 0) {
                    score -= if (isHeadsUp) 74.0 else 68.0
                } else if (higherOut == 1) {
                    score -= if (isHeadsUp) 28.0 else 22.0
                } else {
                    score += minOf(higherOut, 5) * 4.8
                }
                // Prefer safe low/mid cards while preserving prime 2/3 escapes early when holding safe mid cards
                score += when {
                    power <= 4 && hand.size > 4 -> 18.0 + (5 - power) * 1.4
                    power <= 4 -> 28.0 + (5 - power) * 1.8
                    power in 5..8 -> 22.0 - (power - 5) * 1.8
                    power in 9..11 -> 3.0 - (power - 9) * 5.5
                    else -> -32.0 - (power - 11) * 9.0
                }
                // Clearing a safe singleton or doubleton opens up future thulla opportunities!
                if (mySuitCount == 1 && voidCount == 0 && higherOut >= 2 && power <= 9) {
                    score += 24.0
                } else if (mySuitCount == 2 && voidCount == 0 && higherOut >= 2 && power <= 8) {
                    score += 8.0
                }
                // Heads-up (1v1) precision: strongly prefer leading from suits where the rival likely still holds cards
                // and has cards higher than ours, rather than handing control back or walking into a thulla.
                if (isHeadsUp) {
                    val onlyRivalCards = handSizes.getOrElse(otherActiveSeats.first()) { 0 }
                    if (voidCount == 0 && unplayed >= 2 && higherOut >= 1) {
                        score += 18.0
                    }
                    // When rival is down to 1-3 cards, don't unnecessarily burn a lone A/K if a low card exists
                    if (onlyRivalCards <= 3 && power >= 12 && hand.any { it.rank.power <= 9 && it.suit !in knownVoidSuits[otherActiveSeats.first()].orEmpty() }) {
                        score -= 34.0
                    }
                    // If we hold multiple cards in a non-void suit, lead the LOWEST card of that suit (never the King over a 6!)
                    val lowestInMySuit = hand.filter { it.suit == suit }.minOfOrNull { it.rank.power } ?: power
                    if (power > lowestInMySuit) {
                        score -= (power - lowestInMySuit) * 4.2
                    }
                }
                // Late-game tension: when someone is close to winning (1–2 cards), strongly avoid feeding a short suit
                if (minRivalCards <= 2 && unplayed <= 3) {
                    score -= 28.0 * rememberVoidWeight
                }
                score += (Random.nextDouble() - 0.5) * noiseAmp
                card to score
            }.sortedByDescending { it.second }
            return scored.first().first
        }

        val matching = hand.filter { it.suit == leadSuit }

        // 2) VOID IN LED SUIT -> DELIVERING A THULLA!
        if (matching.isEmpty()) {
            val scored = hand.map { card ->
                val suitCount = countsBySuit[card.suit] ?: 1
                var score = card.rank.power * 6.5
                // Prioritize dumping dangerous high cards from short suits to open another void
                if (suitCount == 1 && card.rank.power >= 8) score += 26.0
                else if (suitCount == 1) score += 10.0
                else if (suitCount == 2 && card.rank.power >= 10) score += 16.0
                // Preserve a super-low escape card (2/3) if we have better danger cards to dump
                if (card.rank.power <= 3 && hand.any { it.rank.power >= 9 }) score -= 22.0
                // Slightly prefer giving a suit where we hold no low protection left
                val maxInSuit = hand.filter { it.suit == card.suit }.maxOfOrNull { it.rank.power } ?: 0
                if (card.rank.power == maxInSuit && card.rank.power >= 10) score += 14.0
                // Keep our own Ace of another suit out of our hand!
                if (card.rank == Rank.ACE) score += 18.0
                score += (Random.nextDouble() - 0.5) * noiseAmp
                card to score
            }.sortedByDescending { it.second }
            return scored.first().first
        }

        if (matching.size == 1) return matching.first()

        // 3) FOLLOWING SUIT
        val curHighPower = currentTrick
            .filter { it.card.suit == leadSuit }
            .maxOfOrNull { it.card.rank.power } ?: 0
        val unplayedLead = unplayedCountInSuit(leadSuit)
        val knownVoidAfterMe = remainingInTrick.any { s -> leadSuit in knownVoidSuits[s].orEmpty() }
        val dangerAfterMe = remainingInTrick.isNotEmpty() && (knownVoidAfterMe || unplayedLead < remainingInTrick.size)
        val isLastInTrick = remainingInTrick.isEmpty()

        val duckCards = matching.filter { it.rank.power < curHighPower }
        val beatCards = matching.filter { it.rank.power > curHighPower }

        if (duckCards.isNotEmpty()) {
            // Smart duck: shed the HIGHEST card that stays safely BELOW the current high card!
            // (Saves low 2/3 cards for emergency escapes instead of burning them right away.)
            return if (difficulty == BotDifficulty.CASUAL && duckCards.size > 1 && Random.nextDouble() < 0.35) {
                duckCards.sortedByDescending { it.rank.power }[1]
            } else {
                duckCards.maxByOrNull { it.rank.power }!!
            }
        }

        // Forced to play higher than current lead high card
        if (isLastInTrick) {
            // Everyone else already followed suit -> 0 thulla risk! Safely dump highest card of the suit.
            return matching.maxByOrNull { it.rank.power }!!
        }

        // Players remain after me — play LOWEST beating card so someone higher can overtake & absorb any thulla!
        val lowestBeat = beatCards.minByOrNull { it.rank.power } ?: matching.minByOrNull { it.rank.power }!!
        if (!dangerAfterMe && matching.size >= 2 && beatCards.size >= 2 && unplayedLead >= remainingInTrick.size + 3) {
            // Only very rarely gamble mid card when safe; otherwise stay disciplined with lowestBeat
            return if (difficulty == BotDifficulty.CASUAL && Random.nextDouble() < 0.25) {
                beatCards.sortedBy { it.rank.power }[1]
            } else {
                lowestBeat
            }
        }
        return lowestBeat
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
        prioritizeTens: Boolean = false,
        knownVoidSuits: Map<Int, Set<Suit>> = emptyMap(),
        trickSize: Int = 4
    ): PlayingCard {
        val leadSuit = currentTrick.firstOrNull()?.card?.suit
        val legal = legalTrickCards(hand, leadSuit)
        if (legal.size == 1) return legal.first()

        val curBestPlay = winningPlay(currentTrick, trumpSuit, secondCardBig)
        val partnerWinning = teamMode && mySeat >= 0 && curBestPlay != null && (curBestPlay.seatIndex % 2 == mySeat % 2)
        val hasTenOnTrick = prioritizeTens && currentTrick.any { it.card.rank == Rank.TEN }
        val isLastInTrick = currentTrick.size + 1 >= trickSize
        val remainingSeats = if (mySeat >= 0 && trickSize > 1) {
            (1 until trickSize).map { (mySeat + it) % trickSize }.filter { s ->
                currentTrick.none { it.seatIndex == s }
            }
        } else emptyList()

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
                hasTenOnTrick = hasTenOnTrick,
                mySeat = mySeat,
                teamMode = teamMode,
                isLastInTrick = isLastInTrick,
                remainingSeats = remainingSeats,
                knownVoidSuits = knownVoidSuits,
                difficulty = difficulty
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
        hasTenOnTrick: Boolean,
        mySeat: Int,
        teamMode: Boolean,
        isLastInTrick: Boolean,
        remainingSeats: List<Int>,
        knownVoidSuits: Map<Int, Set<Suit>>,
        difficulty: BotDifficulty
    ): Double {
        val isTrump = trumpSuit != null && card.suit == trumpSuit
        val isTen = card.rank == Rank.TEN
        val voidWeight = when (difficulty) {
            BotDifficulty.GRANDMASTER -> 1.0
            BotDifficulty.TACTICAL -> 0.85
            BotDifficulty.CASUAL -> 0.45
        }

        if (leadSuit == null) {
            val higherUnplayed = Rank.entries.count { r ->
                r.power > card.rank.power && "${card.suit.name}-${r.name}" !in playedIds
            }
            val tenPenalty = if (prioritizeTens && isTen) -24.0 else 0.0
            val rivalVoidInSuit = remainingSeats.any { s ->
                (!teamMode || (mySeat >= 0 && s % 2 != mySeat % 2)) && card.suit in knownVoidSuits[s].orEmpty()
            }
            val partnerVoidInSuit = teamMode && mySeat >= 0 && remainingSeats.any { s ->
                s % 2 == mySeat % 2 && card.suit in knownVoidSuits[s].orEmpty()
            }
            val voidAdj = when {
                !isTrump && trumpSuit != null && rivalVoidInSuit -> -28.0 * voidWeight
                !isTrump && trumpSuit != null && partnerVoidInSuit -> 22.0 * voidWeight
                else -> 0.0
            }
            val bossLeadBonus = if (higherUnplayed == 0 && !isTrump && !(trumpSuit != null && rivalVoidInSuit)) 40.0 else 0.0
            return (if (bossLeadBonus > 0.0) bossLeadBonus else (15 - card.rank.power) * 1.4 - if (isTrump) 8.0 else 0.0) + tenPenalty + voidAdj
        }

        val rivalVoidAfterMe = !isLastInTrick && trumpSuit != null && leadSuit != trumpSuit && remainingSeats.any { s ->
            (!teamMode || (mySeat >= 0 && s % 2 != mySeat % 2)) && leadSuit in knownVoidSuits[s].orEmpty()
        }

        if (partnerWinning) {
            val partnerStrong = curBest != null && (
                curBest.rank == Rank.ACE ||
                    (trumpSuit != null && curBest.suit == trumpSuit) ||
                    isLastInTrick
                )
            val safeToFeedTen = partnerStrong && !rivalVoidAfterMe
            val feedTen = if (prioritizeTens && isTen && safeToFeedTen) 34.0 else if (prioritizeTens && isTen) -26.0 else 0.0
            val avoidOvertrump = if (isTrump) -28.0 else 0.0
            return (16 - card.rank.power) * 1.9 + feedTen + avoidOvertrump
        }

        val canWin = curBest != null && beats(card, curBest, leadSuit, trumpSuit, secondCardBig)
        return if (canWin) {
            val winBase = if (hasTenOnTrick) 62.0 else 32.0
            val cutCost = if (isTrump && card.suit != leadSuit) 4.0 else 0.0
            val saveTenRisk = if (prioritizeTens && isTen && rivalVoidAfterMe) -32.0 * voidWeight else 0.0
            // When going last, strictly pick the cheapest card that wins! When early, prefer strong control unless rival can cut.
            val rankCost = if (isLastInTrick) card.rank.power * 1.25 else if (rivalVoidAfterMe) card.rank.power * 0.95 else card.rank.power * 0.45
            winBase - rankCost - cutCost + saveTenRisk
        } else {
            val tenLoss = if (prioritizeTens && isTen) -42.0 else 0.0
            val trumpSave = if (isTrump) -22.0 else 0.0
            (16 - card.rank.power) * 1.8 + tenLoss + trumpSave
        }
    }
}
