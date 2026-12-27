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
        val cp = rankPowerForMode(cand, mode, trump)
        val bp = rankPowerForMode(best, mode, trump)
        // First played identical card wins ties (including double-deck 56)
        if (cTrump && bTrump) {
            return cp > bp
        }
        val cLead = cSuit == leadSuit
        val bLead = bSuit == leadSuit
        if (cLead && !bLead) return true
        if (!cLead && bLead) return false
        return cp > bp
    }

    fun legalCallBreakCards(
        hand: List<PlayingCard>,
        currentTrick: List<TrickPlay>,
        trump: Suit = Suit.SPADES
    ): List<PlayingCard> {
        val leadSuit = currentTrick.firstOrNull()?.card?.suit ?: return hand
        val curWinSeat = winningSeat(currentTrick, GameMode.CALL_BREAK, trump)
        val curWinCard = currentTrick.firstOrNull { it.seatIndex == curWinSeat }?.card
        val suited = hand.filter { it.suit == leadSuit }
        if (suited.isNotEmpty()) {
            if (curWinCard != null && curWinCard.suit == leadSuit) {
                val higher = suited.filter { it.rank.power > curWinCard.rank.power }
                return higher.ifEmpty { suited }
            }
            return suited
        }
        val trumps = hand.filter { it.suit == trump }
        if (trumps.isNotEmpty()) {
            if (curWinCard != null && curWinCard.suit == trump) {
                val higherTrumps = trumps.filter { it.rank.power > curWinCard.rank.power }
                return higherTrumps.ifEmpty { hand }
            }
            return trumps
        }
        return hand
    }

    fun legalHeartsCards(
        hand: List<PlayingCard>,
        leadSuit: Suit?,
        heartsBroken: Boolean,
        isFirstTrick: Boolean
    ): List<PlayingCard> {
        if (leadSuit == null) {
            if (isFirstTrick) {
                val twoClubs = hand.firstOrNull { it.suit == Suit.CLUBS && it.rank == Rank.TWO }
                if (twoClubs != null) return listOf(twoClubs)
            }
            if (!heartsBroken) {
                val nonHearts = hand.filter { it.suit != Suit.HEARTS }
                if (nonHearts.isNotEmpty()) return nonHearts
            }
            return hand
        }
        val suited = hand.filter { it.suit == leadSuit }
        if (suited.isNotEmpty()) return suited
        if (isFirstTrick) {
            val safe = hand.filter { it.suit != Suit.HEARTS && !(it.suit == Suit.SPADES && it.rank == Rank.QUEEN) }
            if (safe.isNotEmpty()) return safe
        }
        return hand
    }

    fun legalSpadesCards(
        hand: List<PlayingCard>,
        leadSuit: Suit?,
        spadesBroken: Boolean
    ): List<PlayingCard> {
        if (leadSuit == null) {
            if (!spadesBroken) {
                val nonSpades = hand.filter { it.suit != Suit.SPADES }
                if (nonSpades.isNotEmpty()) return nonSpades
            }
            return hand
        }
        return hand.filter { it.suit == leadSuit }.ifEmpty { hand }
    }

    fun estimateTrickBid(hand: List<PlayingCard>, mode: GameMode, trump: Suit?): Int {
        if (hand.isEmpty()) return 1
        val trumpCards = if (trump != null) hand.filter { it.suit == trump } else emptyList()
        var est = 0.0
        for (c in hand) {
            val isT = trump != null && c.suit == trump
            est += when {
                c.rank == Rank.ACE -> if (isT) 1.0 else 0.85
                c.rank == Rank.KING -> if (isT) 0.8 else 0.45
                c.rank == Rank.QUEEN -> if (isT) 0.55 else 0.15
                isT -> 0.25
                else -> 0.0
            }
        }
        if (trumpCards.size >= 4) est += 0.6
        val rounded = est.toInt()
        return when (mode) {
            GameMode.KACHUFUL -> rounded.coerceIn(0, hand.size)
            GameMode.CALL_BREAK -> rounded.coerceIn(1, 8)
            GameMode.SPADES -> rounded.coerceIn(1, 7)
            else -> rounded.coerceAtLeast(1)
        }
    }

    fun chooseBotCard(
        hand: List<PlayingCard>,
        currentTrick: List<TrickPlay>,
        mode: GameMode,
        trump: Suit?,
        difficulty: BotDifficulty,
        mySeat: Int = -1,
        isTeamMode: Boolean = false,
        legalOverride: List<PlayingCard>? = null,
        knownVoidSuits: Map<Int, Set<Suit>> = emptyMap(),
        playedIds: Set<String> = emptySet(),
        playerCount: Int = 4
    ): PlayingCard {
        val leadSuit = currentTrick.firstOrNull()?.let { effectiveSuit(it.card, mode, trump) }
        val legal = (legalOverride ?: legalCards(hand, leadSuit, mode, trump)).ifEmpty { hand }
        if (legal.size == 1) return legal.first()

        val curWinSeat = if (currentTrick.isNotEmpty()) winningSeat(currentTrick, mode, trump) else -1
        val curBest = if (curWinSeat >= 0) currentTrick.firstOrNull { it.seatIndex == curWinSeat }?.card else null
        val partnerWinning = isTeamMode && mySeat >= 0 && curWinSeat >= 0 && (curWinSeat % 2 == mySeat % 2)
        val isPointMode = mode in setOf(GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT, GameMode.FIFTY_SIX)
        val isLastInTrick = currentTrick.size + 1 >= playerCount
        val remainingSeats = if (mySeat >= 0 && playerCount > 1) {
            (1 until playerCount).map { (mySeat + it) % playerCount }.filter { s ->
                currentTrick.none { it.seatIndex == s }
            }
        } else emptyList()
        val voidWeight = when (difficulty) {
            BotDifficulty.GRANDMASTER -> 1.0
            BotDifficulty.TACTICAL -> 0.85
            BotDifficulty.CASUAL -> 0.45
        }

        val scored = legal.map { card ->
            val p = rankPowerForMode(card, mode, trump)
            val effSuit = effectiveSuit(card, mode, trump)
            val isTrump = trump != null && effSuit == trump
            var score = if (mode == GameMode.HEARTS) {
                val isQS = card.suit == Suit.SPADES && card.rank == Rank.QUEEN
                val isHeart = card.suit == Suit.HEARTS
                if (leadSuit == null) {
                    val oppVoidInSuit = remainingSeats.any { s -> effSuit in knownVoidSuits[s].orEmpty() }
                    val spadeTrapPenalty = if (effSuit == Suit.SPADES && card.rank.power >= Rank.QUEEN.power) -38.0 else 0.0
                    val voidDanger = if (oppVoidInSuit) -26.0 * voidWeight else 0.0
                    (15 - p) * 1.6 - (if (isQS) 52.0 else 0.0) - (if (isHeart) 18.0 else 0.0) + spadeTrapPenalty + voidDanger
                } else {
                    val isVoid = effSuit != leadSuit
                    val wouldWin = curBest != null && beats(card, curBest, leadSuit, mode, null)
                    val trickPts = currentTrick.count { it.card.suit == Suit.HEARTS } +
                        (if (currentTrick.any { it.card.suit == Suit.SPADES && it.card.rank == Rank.QUEEN }) 13 else 0)
                    when {
                        isVoid && isQS -> 90.0
                        isVoid && isHeart -> 34.0 + p * 1.5
                        isVoid -> 14.0 + p * 1.2
                        !wouldWin && isQS -> 48.0
                        !wouldWin -> 26.0 + p * 1.45 // Duck with highest safe card below leader!
                        isLastInTrick && trickPts == 0 && !isQS && !isHeart -> 18.0 + p * 0.9 // Safe dump on clean trick!
                        isQS -> -75.0
                        isHeart -> -26.0 - p
                        trickPts > 0 -> -30.0 - p * 1.4
                        else -> -p * 1.5
                    }
                }
            } else if (leadSuit == null) {
                val ptAvoid = if (isPointMode) twentyNinePoints(card) * 2.8 else 0.0
                val rivalVoidInSuit = remainingSeats.any { s ->
                    (!isTeamMode || (mySeat >= 0 && s % 2 != mySeat % 2)) && effSuit in knownVoidSuits[s].orEmpty()
                }
                val partnerVoidInSuit = isTeamMode && mySeat >= 0 && remainingSeats.any { s ->
                    s % 2 == mySeat % 2 && effSuit in knownVoidSuits[s].orEmpty()
                }
                val higherUnplayed = Rank.entries.count { r ->
                    r.power > card.rank.power && "${card.suit.name}-${r.name}" !in playedIds
                }
                val bossBonus = if (!isTrump && higherUnplayed == 0 && !(trump != null && rivalVoidInSuit)) 18.0 else 0.0
                val voidAdj = when {
                    !isTrump && trump != null && rivalVoidInSuit -> -24.0 * voidWeight
                    !isTrump && trump != null && partnerVoidInSuit -> 20.0 * voidWeight
                    else -> 0.0
                }
                (if (isTrump) 8.0 else 16.0) + p * 1.25 - ptAvoid + bossBonus + voidAdj
            } else if (partnerWinning) {
                val rivalVoidAfter = !isLastInTrick && trump != null && leadSuit != trump && remainingSeats.any { s ->
                    (!isTeamMode || (mySeat >= 0 && s % 2 != mySeat % 2)) && leadSuit in knownVoidSuits[s].orEmpty()
                }
                val safeFeed = isLastInTrick || !rivalVoidAfter
                val feedPts = if (isPointMode) {
                    if (safeFeed) twentyNinePoints(card) * 5.8 else -twentyNinePoints(card) * 3.5
                } else 0.0
                (16.0 - p) * 1.6 - (if (isTrump) 24.0 else 0.0) + feedPts
            } else {
                val canWin = curBest != null && beats(card, curBest, leadSuit, mode, trump)
                val trickHasPts = if (isPointMode) currentTrick.sumOf { twentyNinePoints(it.card) } else 0
                if (canWin) {
                    val costMult = if (isLastInTrick) 1.2 else 0.5
                    28.0 + trickHasPts * 4.5 - p * costMult
                } else {
                    val savePts = if (isPointMode) twentyNinePoints(card) * 4.8 else 0.0
                    (16.0 - p) * 1.5 - (if (isTrump) 18.0 else 0.0) - savePts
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
            return HazariSubEval(6, "Troy (${cards.first().rank.label})", 600000 + powers.first(), pts)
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
            val bestPairRank = pairs.keys.maxBy { it.power }
            val kickers = powers.filter { it != bestPairRank.power }.fold(0) { acc, p -> acc * 15 + p }
            return HazariSubEval(2, "Pair (${bestPairRank.label})", 200000 + bestPairRank.power * 3400 + kickers, pts)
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
