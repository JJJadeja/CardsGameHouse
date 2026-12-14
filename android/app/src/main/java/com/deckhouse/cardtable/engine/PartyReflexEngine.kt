package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank

object PartyReflexEngine {
    /**
     * Removes matching-rank pairs (2 cards at a time), leaving odd count (0 or 1) per rank.
     */
    fun dropPairs(hand: List<PlayingCard>): List<PlayingCard> {
        val result = mutableListOf<PlayingCard>()
        val byRank = hand.groupBy { it.rank }
        for ((_, group) in byRank) {
            if (group.size % 2 == 1) {
                result.add(group.last())
            }
        }
        return result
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
