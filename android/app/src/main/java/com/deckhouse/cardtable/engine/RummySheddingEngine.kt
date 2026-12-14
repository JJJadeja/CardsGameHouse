package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import kotlin.math.min

data class RummyHandSummary(
    val pureSeqCount: Int,
    val impureSeqCount: Int,
    val setCount: Int,
    val deadwood: Int,
    val canDeclareIndian: Boolean,
    val organizedCards: List<PlayingCard>,
    val meldGroups: List<Pair<String, List<PlayingCard>>>,
    val looseCards: List<PlayingCard>
)

data class MarriageSummary(
    val pureSeqAndTunnellaCount: Int,
    val validAllMelds: Boolean,
    val maalPoints: Int,
    val deadwood: Int
)

enum class UnoColor(val label: String, val hex: Long) {
    RED("Red", 0xFFDC2626),
    YELLOW("Yellow", 0xFFEAB308),
    GREEN("Green", 0xFF16A34A),
    BLUE("Blue", 0xFF2563EB),
    WILD("Wild", 0xFF1E293B)
}

enum class UnoValue(val shortLabel: String) {
    ZERO("0"), ONE("1"), TWO("2"), THREE("3"), FOUR("4"),
    FIVE("5"), SIX("6"), SEVEN("7"), EIGHT("8"), NINE("9"),
    SKIP("⊘"), REVERSE("⇄"), DRAW_TWO("+2"), WILD("W"), WILD_FOUR("+4")
}

data class UnoCard(
    val id: Int,
    val color: UnoColor,
    val value: UnoValue
)

object RummySheddingEngine {
    fun cardDeadwoodPoints(card: PlayingCard, wildRank: Rank? = null): Int {
        if (wildRank != null && card.rank == wildRank) return 0
        return when (card.rank) {
            Rank.ACE, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.TEN -> 10
            else -> card.rank.power
        }
    }

    private fun ginCardPoints(card: PlayingCard): Int = when (card.rank) {
        Rank.ACE -> 1
        Rank.JACK, Rank.QUEEN, Rank.KING, Rank.TEN -> 10
        else -> card.rank.power
    }

    private fun seqPowers(cards: List<PlayingCard>): List<Int> = cards.map { it.rank.power }.sorted()

    fun isPureSequence(cards: List<PlayingCard>): Boolean {
        if (cards.size < 3) return false
        if (!cards.all { it.suit == cards[0].suit }) return false
        val asc = seqPowers(cards)
        if (asc.distinct().size != cards.size) return false
        if (asc.zipWithNext().all { (a, b) -> b == a + 1 }) return true
        // Support A-2-3 wrap
        if (cards.size == 3 && asc == listOf(2, 3, 14)) return true
        return false
    }

    fun isImpureSequence(cards: List<PlayingCard>, wildRank: Rank): Boolean {
        if (cards.size < 3) return false
        val naturals = cards.filter { it.rank != wildRank }
        if (naturals.isEmpty()) return true
        if (!naturals.all { it.suit == naturals[0].suit }) return false
        val wilds = cards.size - naturals.size
        val asc = naturals.map { it.rank.power }.sorted()
        if (asc.distinct().size != naturals.size) return false
        val gaps = asc.zipWithNext().sumOf { (a, b) -> b - a - 1 }
        return gaps <= wilds
    }

    fun isRummySet(cards: List<PlayingCard>, wildRank: Rank?): Boolean {
        if (cards.size !in 3..4) return false
        val naturals = if (wildRank == null) cards else cards.filter { it.rank != wildRank }
        if (naturals.isEmpty()) return true
        if (!naturals.all { it.rank == naturals[0].rank }) return false
        return naturals.map { it.suit }.distinct().size == naturals.size
    }

    /**
     * Evaluates an Indian Rummy hand (13 cards, or best 13 out of 14 when declaring) cleanly.
     */
    fun evaluateIndianRummy(hand: List<PlayingCard>, wildRank: Rank): RummyHandSummary {
        if (hand.size == 14) {
            var bestSummary: RummyHandSummary? = null
            for (dropIdx in hand.indices) {
                val sub = hand.filterIndexed { i, _ -> i != dropIdx }
                val res = evaluateIndianRummy(sub, wildRank)
                if (bestSummary == null ||
                    (res.canDeclareIndian && !bestSummary.canDeclareIndian) ||
                    (res.canDeclareIndian == bestSummary.canDeclareIndian && res.deadwood < bestSummary.deadwood)
                ) {
                    bestSummary = res
                }
            }
            if (bestSummary != null) return bestSummary
        }

        val remaining = hand.toMutableList()
        val melds = mutableListOf<Pair<String, List<PlayingCard>>>()
        var pureCount = 0
        var impureCount = 0
        var setCount = 0

        // Pass 1: Pure sequences (prioritize longest non-wild runs first)
        for (suit in Suit.entries) {
            var found = true
            while (found) {
                val ofSuit = remaining.filter { it.suit == suit }.sortedBy { it.rank.power }
                var bestRun: List<PlayingCard> = emptyList()
                val uniq = ofSuit.distinctBy { it.rank }
                var run = mutableListOf<PlayingCard>()
                for (c in uniq) {
                    if (run.isEmpty() || c.rank.power == run.last().rank.power + 1) {
                        run.add(c)
                    } else {
                        if (run.size >= 3 && run.size > bestRun.size) bestRun = run.toList()
                        run = mutableListOf(c)
                    }
                }
                if (run.size >= 3 && run.size > bestRun.size) bestRun = run.toList()
                if (bestRun.size >= 3) {
                    val take = bestRun.take(4)
                    pureCount++
                    melds.add("Pure" to take)
                    take.forEach { target ->
                        val idx = remaining.indexOf(target)
                        if (idx >= 0) remaining.removeAt(idx)
                    }
                } else {
                    found = false
                }
            }
        }

        // Pass 2: Impure sequences using remaining wilds or 1-gap suit neighbors
        var searchingImpure = true
        while (searchingImpure) {
            var picked = false
            val wildPool = remaining.filter { it.rank == wildRank }
            for (suit in Suit.entries) {
                val naturals = remaining.filter { it.suit == suit && it.rank != wildRank }
                    .distinctBy { it.rank }.sortedBy { it.rank.power }
                if (naturals.size >= 2 && wildPool.isNotEmpty()) {
                    for (i in 0 until naturals.size - 1) {
                        val gap = naturals[i + 1].rank.power - naturals[i].rank.power - 1
                        if (gap in 0..1 && wildPool.isNotEmpty()) {
                            val group = listOf(naturals[i], naturals[i + 1], wildPool.first())
                            impureCount++
                            melds.add("Seq*" to group)
                            group.forEach { target ->
                                val idx = remaining.indexOf(target)
                                if (idx >= 0) remaining.removeAt(idx)
                            }
                            picked = true
                            break
                        }
                    }
                }
                if (picked) break
            }
            if (!picked) searchingImpure = false
        }

        // Pass 3: Sets (3 or 4 of same rank, different suits, plus wilds if needed)
        for (rank in Rank.entries.reversed()) {
            if (rank == wildRank) continue
            val ofRank = remaining.filter { it.rank == rank }.distinctBy { it.suit }
            if (ofRank.size >= 3) {
                val take = ofRank.take(4)
                setCount++
                melds.add("Set" to take)
                take.forEach { target ->
                    val idx = remaining.indexOf(target)
                    if (idx >= 0) remaining.removeAt(idx)
                }
            } else if (ofRank.size == 2 && remaining.any { it.rank == wildRank }) {
                val wild = remaining.first { it.rank == wildRank }
                val take = ofRank + wild
                setCount++
                melds.add("Set*" to take)
                take.forEach { target ->
                    val idx = remaining.indexOf(target)
                    if (idx >= 0) remaining.removeAt(idx)
                }
            }
        }

        // Any leftover wild cards can extend existing melds if needed -> zero deadwood
        val looseNonWild = remaining.filter { it.rank != wildRank }
        val totalSeqs = pureCount + impureCount
        val deadwood = looseNonWild.sumOf { cardDeadwoodPoints(it, wildRank) }.coerceAtMost(80)
        val canDeclare = pureCount >= 1 && totalSeqs >= 2 && deadwood == 0 && melds.isNotEmpty()
        val organized = melds.flatMap { it.second } + remaining.sortedWith(compareBy({ it.suit.ordinal }, { it.rank.power }))

        return RummyHandSummary(
            pureSeqCount = pureCount,
            impureSeqCount = impureCount,
            setCount = setCount,
            deadwood = deadwood,
            canDeclareIndian = canDeclare,
            organizedCards = organized,
            meldGroups = melds,
            looseCards = remaining
        )
    }

    fun evaluateGinRummy(hand: List<PlayingCard>): Pair<Int, List<List<PlayingCard>>> {
        // Partition into valid disjoint sets/runs to minimize deadwood
        val n = hand.size
        val candidateMelds = mutableListOf<List<Int>>()
        for (i in 0 until n) {
            for (j in i + 1 until n) {
                for (k in j + 1 until n) {
                    val sub3 = listOf(hand[i], hand[j], hand[k])
                    if (isPureSequence(sub3) || isRummySet(sub3, null)) {
                        candidateMelds.add(listOf(i, j, k))
                    }
                    for (l in k + 1 until n) {
                        val sub4 = listOf(hand[i], hand[j], hand[k], hand[l])
                        if (isPureSequence(sub4) || isRummySet(sub4, null)) {
                            candidateMelds.add(listOf(i, j, k, l))
                        }
                    }
                }
            }
        }

        var bestDeadwood = hand.sumOf { ginCardPoints(it) }
        var bestMelds = emptyList<List<Int>>()

        fun dfs(idx: Int, usedMask: Int, chosen: MutableList<List<Int>>) {
            var currentDw = 0
            for (c in 0 until n) {
                if ((usedMask and (1 shl c)) == 0) currentDw += ginCardPoints(hand[c])
            }
            if (currentDw < bestDeadwood) {
                bestDeadwood = currentDw
                bestMelds = chosen.toList()
            }
            if (bestDeadwood == 0 || idx >= candidateMelds.size) return
            for (m in idx until candidateMelds.size) {
                val idxs = candidateMelds[m]
                var mask = 0
                var overlap = false
                for (x in idxs) {
                    val bit = 1 shl x
                    if ((usedMask and bit) != 0) { overlap = true; break }
                    mask = mask or bit
                }
                if (!overlap) {
                    chosen.add(idxs)
                    dfs(m + 1, usedMask or mask, chosen)
                    chosen.removeAt(chosen.lastIndex)
                }
            }
        }

        dfs(0, 0, mutableListOf())
        return bestDeadwood to bestMelds.map { ids -> ids.map { hand[it] } }
    }

    fun evaluateMarriage21(hand: List<PlayingCard>, tiplu: PlayingCard): MarriageSummary {
        val popluRank = Rank.entries[(tiplu.rank.ordinal + 1) % Rank.entries.size]
        val jhipluRank = Rank.entries[(tiplu.rank.ordinal - 1 + Rank.entries.size) % Rank.entries.size]

        var maal = 0
        for (c in hand) {
            when {
                c.suit == tiplu.suit && c.rank == tiplu.rank -> maal += 3
                c.suit == tiplu.suit && c.rank == popluRank -> maal += 2
                c.suit == tiplu.suit && c.rank == jhipluRank -> maal += 2
                c.suit != tiplu.suit && c.suit.isRed == tiplu.suit.isRed && c.rank == tiplu.rank -> maal += 1
            }
        }

        val remaining = hand.toMutableList()
        var pureOrTunnella = 0
        // Extract Tunnellas (3 identical cards)
        val byExact = remaining.groupBy { it.id }
        for ((_, group) in byExact) {
            if (group.size == 3) {
                pureOrTunnella++
                group.forEach { remaining.remove(it) }
            }
        }
        // Extract Pure sequences
        for (suit in Suit.entries) {
            var found = true
            while (found) {
                val uniq = remaining.filter { it.suit == suit }.distinctBy { it.rank }.sortedBy { it.rank.power }
                var run = mutableListOf<PlayingCard>()
                var best = emptyList<PlayingCard>()
                for (c in uniq) {
                    if (run.isEmpty() || c.rank.power == run.last().rank.power + 1) run.add(c)
                    else {
                        if (run.size >= 3 && run.size > best.size) best = run.toList()
                        run = mutableListOf(c)
                    }
                }
                if (run.size >= 3 && run.size > best.size) best = run.toList()
                if (best.size >= 3) {
                    val take = best.take(3)
                    pureOrTunnella++
                    take.forEach { remaining.remove(it) }
                } else found = false
            }
        }
        val remRummy = evaluateIndianRummy(remaining, tiplu.rank)
        val valid = pureOrTunnella >= 3 && remRummy.deadwood == 0
        return MarriageSummary(
            pureSeqAndTunnellaCount = pureOrTunnella,
            validAllMelds = valid,
            maalPoints = maal,
            deadwood = remRummy.deadwood
        )
    }

    fun presidentPower(rank: Rank): Int = when (rank) {
        Rank.TWO -> 15
        Rank.ACE -> 14
        else -> rank.power
    }

    fun thirtyOneBestTotal(hand: List<PlayingCard>): Double {
        if (hand.size == 3 && hand[0].rank == hand[1].rank && hand[1].rank == hand[2].rank) return 30.5
        val bySuit = hand.groupBy { it.suit }.values.maxOfOrNull { group ->
            group.sumOf { card ->
                when (card.rank) {
                    Rank.ACE -> 11
                    Rank.KING, Rank.QUEEN, Rank.JACK -> 10
                    else -> card.rank.power
                }
            }
        } ?: 0
        return bySuit.toDouble()
    }

    fun buildUnoDeck(): List<UnoCard> {
        val list = mutableListOf<UnoCard>()
        var nextId = 1
        val colors = listOf(UnoColor.RED, UnoColor.YELLOW, UnoColor.GREEN, UnoColor.BLUE)
        val numbers1to9 = listOf(
            UnoValue.ONE, UnoValue.TWO, UnoValue.THREE, UnoValue.FOUR, UnoValue.FIVE,
            UnoValue.SIX, UnoValue.SEVEN, UnoValue.EIGHT, UnoValue.NINE
        )
        val actions = listOf(UnoValue.SKIP, UnoValue.REVERSE, UnoValue.DRAW_TWO)
        for (c in colors) {
            list.add(UnoCard(nextId++, c, UnoValue.ZERO))
            repeat(2) {
                for (v in numbers1to9) list.add(UnoCard(nextId++, c, v))
                for (v in actions) list.add(UnoCard(nextId++, c, v))
            }
        }
        repeat(4) {
            list.add(UnoCard(nextId++, UnoColor.WILD, UnoValue.WILD))
            list.add(UnoCard(nextId++, UnoColor.WILD, UnoValue.WILD_FOUR))
        }
        return list.shuffled()
    }

    fun canPlayUno(card: UnoCard, top: UnoCard, activeColor: UnoColor): Boolean {
        if (card.color == UnoColor.WILD) return true
        return card.color == activeColor || card.value == top.value
    }

    fun satteLegalCards(hand: List<PlayingCard>, board: Map<Suit, Pair<Int, Int>>): List<PlayingCard> {
        if (board.isEmpty()) {
            val sevenHearts = hand.firstOrNull { it.suit == Suit.HEARTS && it.rank == Rank.SEVEN }
            return if (sevenHearts != null) listOf(sevenHearts) else emptyList()
        }
        return hand.filter { card ->
            val bounds = board[card.suit]
            if (bounds == null) card.rank == Rank.SEVEN
            else card.rank.power == bounds.first - 1 || card.rank.power == bounds.second + 1
        }
    }

    fun chooseWorstDiscard(hand: List<PlayingCard>, wildRank: Rank?): Int {
        if (hand.isEmpty()) return 0
        var bestDropIdx = 0
        var bestRemainScore = Int.MAX_VALUE
        for (i in hand.indices) {
            if (wildRank != null && hand[i].rank == wildRank) continue
            val sub = hand.filterIndexed { idx, _ -> idx != i }
            val dw = if (wildRank != null) evaluateIndianRummy(sub, wildRank).deadwood
            else evaluateGinRummy(sub).first
            if (dw < bestRemainScore) {
                bestRemainScore = dw
                bestDropIdx = i
            }
        }
        return bestDropIdx
    }
}
