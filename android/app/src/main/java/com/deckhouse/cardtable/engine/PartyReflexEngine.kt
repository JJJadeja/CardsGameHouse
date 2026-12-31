package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import kotlin.random.Random

data class PairDropResult(
    val remaining: List<PlayingCard>,
    val droppedPairs: List<Pair<PlayingCard, PlayingCard>>
)

enum class HandArrangementAction {
    SHUFFLE,
    ROTATE_LEFT,
    ROTATE_RIGHT
}

object PartyReflexEngine {
    /**
     * Removes matching-rank pairs (2 cards at a time) while preserving the relative order
     * of remaining unmatched cards and returning the exact pairs that were removed.
     */
    fun dropPairsDetailed(
        hand: List<PlayingCard>,
        shuffleRemaining: Boolean = false,
        random: Random = Random.Default
    ): PairDropResult {
        val dropped = mutableListOf<Pair<PlayingCard, PlayingCard>>()
        val remaining = mutableListOf<PlayingCard>()
        val waitingByRank = LinkedHashMap<Rank, PlayingCard>()
        for (card in hand) {
            val match = waitingByRank.remove(card.rank)
            if (match != null) {
                dropped.add(match to card)
                remaining.removeAll { it.id == match.id }
            } else {
                waitingByRank[card.rank] = card
                remaining.add(card)
            }
        }
        val finalRemaining = if (shuffleRemaining && remaining.size >= 2) {
            shuffleHand(remaining, random)
        } else {
            remaining
        }
        return PairDropResult(remaining = finalRemaining, droppedPairs = dropped)
    }

    /**
     * Removes matching-rank pairs (2 cards at a time), leaving odd count (0 or 1) per rank.
     */
    fun dropPairs(hand: List<PlayingCard>): List<PlayingCard> =
        dropPairsDetailed(hand, shuffleRemaining = false).remaining

    /**
     * Rotates hand order left (positive steps) or right (negative steps).
     */
    fun rotateHand(hand: List<PlayingCard>, steps: Int = 1): List<PlayingCard> {
        if (hand.size < 2) return hand
        val shift = ((steps % hand.size) + hand.size) % hand.size
        if (shift == 0) return hand
        return hand.drop(shift) + hand.take(shift)
    }

    /**
     * Shuffles hand order randomly, ensuring the order changes when at least 2 cards exist.
     */
    fun shuffleHand(hand: List<PlayingCard>, random: Random = Random.Default): List<PlayingCard> {
        if (hand.size < 2) return hand
        var next = hand.shuffled(random)
        var tries = 0
        while (next.map { it.id } == hand.map { it.id } && tries < 6) {
            next = hand.shuffled(random)
            tries++
        }
        if (next.map { it.id } == hand.map { it.id }) {
            next = rotateHand(hand, 1)
        }
        return next
    }

    /**
     * Fair, non-peeking bot draw index selection for pair-dodging games (Gulam Chor / Old Maid).
     * Uses observable table tells (whether the donor shuffled after receiving a card, and
     * avoids repeatedly picking the same index on higher difficulties).
     */
    fun choosePairDodgeDrawIndex(
        donorSize: Int,
        difficulty: BotDifficulty,
        lastPickedIndex: Int?,
        donorUnshuffledInsertIndex: Int?,
        random: Random = Random.Default
    ): Int {
        if (donorSize <= 1) return 0
        val candidates = (0 until donorSize).toList()
        return when (difficulty) {
            BotDifficulty.EASY -> candidates.random(random)
            BotDifficulty.MEDIUM -> {
                val varied = if (lastPickedIndex != null && donorSize >= 2) {
                    candidates.filterNot { it == lastPickedIndex.coerceIn(0, donorSize - 1) }
                } else {
                    candidates
                }
                (varied.ifEmpty { candidates }).random(random)
            }
            BotDifficulty.HARD, BotDifficulty.EXPERT -> {
                // Human-like tell: if a donor didn't shuffle after getting a non-pairing card,
                // smart bots weight against repeating the exact same slot or blindly taking the newest card.
                val weighted = candidates.map { idx ->
                    var weight = 10
                    if (lastPickedIndex != null && idx == lastPickedIndex.coerceIn(0, donorSize - 1)) {
                        weight -= 4
                    }
                    if (donorUnshuffledInsertIndex != null && idx == donorUnshuffledInsertIndex) {
                        weight -= if (difficulty == BotDifficulty.EXPERT) 5 else 3
                    }
                    // Slight preference for middle positions over predictable edge slots
                    if (donorSize >= 3 && idx in 1 until donorSize - 1) {
                        weight += 2
                    }
                    idx to weight.coerceAtLeast(1)
                }
                val total = weighted.sumOf { it.second }
                var roll = random.nextInt(total)
                for ((idx, w) in weighted) {
                    roll -= w
                    if (roll < 0) return idx
                }
                candidates.random(random)
            }
        }
    }

    /**
     * Probability that a bot shuffles/rotates its own hand after a turn so rivals cannot
     * track the unmatched thief card's slot position.
     */
    fun chooseBotPostTurnArrangement(
        difficulty: BotDifficulty,
        handSize: Int,
        random: Random = Random.Default
    ): HandArrangementAction? {
        if (handSize < 2) return null
        val roll = random.nextFloat()
        return when (difficulty) {
            BotDifficulty.EASY -> if (roll < 0.22f) HandArrangementAction.ROTATE_LEFT else null
            BotDifficulty.MEDIUM -> when {
                roll < 0.38f -> HandArrangementAction.SHUFFLE
                roll < 0.62f -> if (random.nextBoolean()) HandArrangementAction.ROTATE_LEFT else HandArrangementAction.ROTATE_RIGHT
                else -> null
            }
            BotDifficulty.HARD -> when {
                roll < 0.65f -> HandArrangementAction.SHUFFLE
                roll < 0.90f -> if (random.nextBoolean()) HandArrangementAction.ROTATE_LEFT else HandArrangementAction.ROTATE_RIGHT
                else -> null
            }
            BotDifficulty.EXPERT -> when {
                roll < 0.78f -> HandArrangementAction.SHUFFLE
                roll < 0.98f -> if (random.nextBoolean()) HandArrangementAction.ROTATE_LEFT else HandArrangementAction.ROTATE_RIGHT
                else -> null
            }
        }
    }

    /**
     * Removes complete 4-of-a-kind books from a hand and returns (remainingHand, completedRanks).
     */
    fun extractFourBooks(hand: List<PlayingCard>): Pair<List<PlayingCard>, List<Rank>> {
        val byRank = hand.groupBy { it.rank }
        val books = mutableListOf<Rank>()
        val remaining = mutableListOf<PlayingCard>()
        for ((rank, group) in byRank) {
            if (group.size == 4) books.add(rank)
            else remaining.addAll(group)
        }
        return remaining to books
    }

    fun hasFourOfAKind(hand: List<PlayingCard>): Boolean =
        hand.groupBy { it.rank }.any { it.value.size >= 4 }

    fun choosePassCardForFourKind(hand: List<PlayingCard>): PlayingCard {
        val counts = hand.groupingBy { it.rank }.eachCount()
        return hand.minByOrNull { counts[it.rank] ?: 1 } ?: hand.first()
    }
}

