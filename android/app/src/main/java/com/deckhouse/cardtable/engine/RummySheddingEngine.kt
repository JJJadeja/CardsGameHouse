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
    val looseCards: List<PlayingCard>,
    val recommendedDeclareDrop: PlayingCard? = null
)

data class MarriageSummary(
    val pureSeqAndTunnellaCount: Int,
    val validAllMelds: Boolean,
    val maalPoints: Int,
    val deadwood: Int,
    val recommendedDeclareDrop: PlayingCard? = null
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

    private fun lowAcePowers(cards: List<PlayingCard>): List<Int> =
        cards.map { if (it.rank == Rank.ACE) 1 else it.rank.power }.sorted()

    fun isPureSequence(cards: List<PlayingCard>): Boolean {
        if (cards.size < 3) return false
        if (!cards.all { it.suit == cards[0].suit }) return false
        val highAsc = seqPowers(cards)
        if (highAsc.distinct().size == cards.size && highAsc.zipWithNext().all { (a, b) -> b == a + 1 }) {
            return true
        }
        val lowAsc = lowAcePowers(cards)
        return lowAsc.distinct().size == cards.size && lowAsc.zipWithNext().all { (a, b) -> b == a + 1 }
    }

    fun isImpureSequence(cards: List<PlayingCard>, wildRank: Rank): Boolean {
        if (cards.size < 3) return false
        val naturals = cards.filter { it.rank != wildRank }
        if (naturals.isEmpty()) return true
        if (!naturals.all { it.suit == naturals[0].suit }) return false
        val wilds = cards.size - naturals.size

        fun fits(powers: List<Int>): Boolean {
            if (powers.distinct().size != powers.size) return false
            val gaps = powers.zipWithNext().sumOf { (a, b) -> b - a - 1 }
            return gaps <= wilds
        }
        return fits(seqPowers(naturals)) || fits(lowAcePowers(naturals))
    }

    fun isRummySet(cards: List<PlayingCard>, wildRank: Rank?): Boolean {
        if (cards.size !in 3..4) return false
        val naturals = if (wildRank == null) cards else cards.filter { it.rank != wildRank }
        if (naturals.isEmpty()) return true
        if (!naturals.all { it.rank == naturals[0].rank }) return false
        return naturals.map { it.suit }.distinct().size == naturals.size
    }

    private data class CandidateMeld(
        val mask: Int,
        val isPure: Boolean,
        val isSeq: Boolean,
        val label: String,
        val cards: List<PlayingCard>
    )

    private data class SolveState(
        val canDeclare: Boolean,
        val reqScore: Int,
        val deadwood: Int,
        val pureCount: Int,
        val impureCount: Int,
        val setCount: Int,
        val melds: List<Pair<String, List<PlayingCard>>>,
        val looseIndices: List<Int>
    )

    /**
     * Exact solver for Indian Rummy (up to 13 cards, or best 13 out of 14 when discarding to Finish/Declare).
     * Handles A-2-3..5, Q-K-A, 3-to-6 card runs, 3-to-4 card sets, multi-wildcards, and avoids greedy splits.
     */
    fun evaluateIndianRummy(hand: List<PlayingCard>, wildRank: Rank): RummyHandSummary {
        if (hand.size == 14) {
            var bestSummary: RummyHandSummary? = null
            var bestDropIdx = 0
            for (dropIdx in hand.indices) {
                val sub = hand.filterIndexed { i, _ -> i != dropIdx }
                val res = evaluateIndianRummy(sub, wildRank)
                if (bestSummary == null ||
                    (res.canDeclareIndian && !bestSummary.canDeclareIndian) ||
                    (res.canDeclareIndian == bestSummary.canDeclareIndian &&
                        ((res.pureSeqCount.coerceAtMost(1) + (res.pureSeqCount + res.impureSeqCount).coerceAtMost(2)) >
                            (bestSummary.pureSeqCount.coerceAtMost(1) + (bestSummary.pureSeqCount + bestSummary.impureSeqCount).coerceAtMost(2)) ||
                        ((res.pureSeqCount.coerceAtMost(1) + (res.pureSeqCount + res.impureSeqCount).coerceAtMost(2)) ==
                            (bestSummary.pureSeqCount.coerceAtMost(1) + (bestSummary.pureSeqCount + bestSummary.impureSeqCount).coerceAtMost(2)) &&
                            res.deadwood < bestSummary.deadwood)))
                ) {
                    bestSummary = res
                    bestDropIdx = dropIdx
                }
            }
            if (bestSummary != null) {
                val dropCard = hand[bestDropIdx]
                return bestSummary.copy(
                    organizedCards = bestSummary.organizedCards + dropCard,
                    recommendedDeclareDrop = dropCard
                )
            }
        }

        val n = hand.size
        if (n == 0) {
            return RummyHandSummary(0, 0, 0, 0, false, emptyList(), emptyList(), emptyList())
        }
        if (n > 13) {
            val sortedLoose = hand.sortedWith(compareBy({ it.suit.ordinal }, { it.rank.power }))
            val rawDw = hand.sumOf { cardDeadwoodPoints(it, wildRank) }.coerceAtMost(80)
            return RummyHandSummary(
                pureSeqCount = 0,
                impureSeqCount = 0,
                setCount = 0,
                deadwood = rawDw,
                canDeclareIndian = false,
                organizedCards = sortedLoose,
                meldGroups = emptyList(),
                looseCards = sortedLoose
            )
        }

        val candidates = mutableListOf<CandidateMeld>()
        val seenMasks = HashSet<Int>()

        // 1) Pure sequences (3..6 cards, supports both Ace-high and Ace-low A-2-3)
        for (suit in Suit.entries) {
            val suitIndices = hand.indices.filter { hand[it].suit == suit }
            if (suitIndices.size < 3) continue
            for (useLowAce in listOf(false, true)) {
                val sorted = suitIndices
                    .distinctBy { hand[it].rank }
                    .sortedBy { if (useLowAce && hand[it].rank == Rank.ACE) 1 else hand[it].rank.power }
                for (start in sorted.indices) {
                    val streak = mutableListOf(sorted[start])
                    var prevP = if (useLowAce && hand[sorted[start]].rank == Rank.ACE) 1 else hand[sorted[start]].rank.power
                    for (next in start + 1 until sorted.size) {
                        val curIdx = sorted[next]
                        val curP = if (useLowAce && hand[curIdx].rank == Rank.ACE) 1 else hand[curIdx].rank.power
                        if (curP == prevP + 1) {
                            streak.add(curIdx)
                            prevP = curP
                            if (streak.size in 3..6) {
                                val mask = streak.fold(0) { acc, i -> acc or (1 shl i) }
                                if (seenMasks.add(mask)) {
                                    candidates.add(CandidateMeld(mask, isPure = true, isSeq = true, label = "Pure", cards = streak.map { hand[it] }))
                                }
                            }
                        } else {
                            break
                        }
                    }
                }
            }
        }

        val wildIndices = hand.indices.filter { hand[it].rank == wildRank }

        // 2) Impure sequences (3..5 cards: 1..4 naturals of same suit + 1..3 wilds)
        if (wildIndices.isNotEmpty()) {
            for (suit in Suit.entries) {
                val natIndices = hand.indices.filter { hand[it].suit == suit && hand[it].rank != wildRank }
                for (useLowAce in listOf(false, true)) {
                    val distinctNats = natIndices
                        .distinctBy { hand[it].rank }
                        .sortedBy { if (useLowAce && hand[it].rank == Rank.ACE) 1 else hand[it].rank.power }
                    // Single natural + 2 wilds
                    if (wildIndices.size >= 2) {
                        for (ni in distinctNats) {
                            val wMask = (1 shl ni) or (1 shl wildIndices[0]) or (1 shl wildIndices[1])
                            if (seenMasks.add(wMask)) {
                                candidates.add(
                                    CandidateMeld(
                                        wMask,
                                        isPure = false,
                                        isSeq = true,
                                        label = "Seq*",
                                        cards = listOf(hand[ni], hand[wildIndices[0]], hand[wildIndices[1]])
                                    )
                                )
                            }
                        }
                    }
                    // 2..4 naturals + k wilds filling gaps / extending to 3..5 cards
                    for (start in distinctNats.indices) {
                        for (end in start + 1 until distinctNats.size) {
                            val groupNats = distinctNats.subList(start, end + 1)
                            if (groupNats.size > 4) break
                            val powers = groupNats.map { if (useLowAce && hand[it].rank == Rank.ACE) 1 else hand[it].rank.power }
                            val span = powers.last() - powers.first() + 1
                            val neededWilds = span - groupNats.size
                            for (extraWild in 0..1) {
                                val wCount = neededWilds + extraWild
                                if (wCount in 1..wildIndices.size) {
                                    val totalLen = groupNats.size + wCount
                                    if (totalLen in 3..5) {
                                        var mask = 0
                                        val cards = mutableListOf<PlayingCard>()
                                        groupNats.forEach { idx ->
                                            mask = mask or (1 shl idx)
                                            cards.add(hand[idx])
                                        }
                                        for (wi in 0 until wCount) {
                                            val wIdx = wildIndices[wi]
                                            mask = mask or (1 shl wIdx)
                                            cards.add(hand[wIdx])
                                        }
                                        if (seenMasks.add(mask)) {
                                            candidates.add(CandidateMeld(mask, isPure = false, isSeq = true, label = "Seq*", cards = cards))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3) Sets (3..4 cards of same rank, distinct suits, optional wildcards)
        for (rank in Rank.entries) {
            if (rank == wildRank) continue
            val rankIndices = hand.indices.filter { hand[it].rank == rank }.distinctBy { hand[it].suit }
            if (rankIndices.isEmpty()) continue
            val maxNat = rankIndices.size.coerceAtMost(4)
            // Pure sets of 3 or 4 naturals
            if (maxNat >= 3) {
                for (sz in 3..maxNat) {
                    val chosen = rankIndices.take(sz)
                    val mask = chosen.fold(0) { acc, i -> acc or (1 shl i) }
                    if (seenMasks.add(mask)) {
                        candidates.add(CandidateMeld(mask, isPure = false, isSeq = false, label = "Set", cards = chosen.map { hand[it] }))
                    }
                }
            }
            // Sets with wildcards (e.g. 2 nat + 1 wild, 3 nat + 1 wild, 1 nat + 2 wilds)
            if (wildIndices.isNotEmpty()) {
                for (natCount in 1..minOf(3, maxNat)) {
                    for (wCount in 1..minOf(2, wildIndices.size)) {
                        val total = natCount + wCount
                        if (total in 3..4) {
                            val chosenNats = rankIndices.take(natCount)
                            val chosenWilds = wildIndices.take(wCount)
                            var mask = 0
                            val cards = mutableListOf<PlayingCard>()
                            chosenNats.forEach { i -> mask = mask or (1 shl i); cards.add(hand[i]) }
                            chosenWilds.forEach { i -> mask = mask or (1 shl i); cards.add(hand[i]) }
                            if (seenMasks.add(mask)) {
                                candidates.add(CandidateMeld(mask, isPure = false, isSeq = false, label = "Set*", cards = cards))
                            }
                        }
                    }
                }
            }
        }

        // Group candidate melds by every card index they contain for fast exact DFS
        val meldsByCard = Array(n) { idx ->
            val bit = 1 shl idx
            candidates.filter { (it.mask and bit) != 0 }
                .sortedByDescending { (if (it.isPure) 100 else if (it.isSeq) 50 else 20) + it.cards.size }
        }

        val fullMask = (1 shl n) - 1
        val wildMask = wildIndices.fold(0) { acc, i -> acc or (1 shl i) }
        val nonWildMask = fullMask xor wildMask
        val cardPoints = IntArray(n) { cardDeadwoodPoints(hand[it], wildRank) }

        var bestState: SolveState? = null
        val memo = HashMap<Long, Int>()

        fun isBetter(a: SolveState, b: SolveState?): Boolean {
            if (b == null) return true
            if (a.canDeclare != b.canDeclare) return a.canDeclare
            if (a.reqScore != b.reqScore) return a.reqScore > b.reqScore
            if (a.deadwood != b.deadwood) return a.deadwood < b.deadwood
            return a.melds.size > b.melds.size
        }

        fun dfs(
            usedMask: Int,
            pureCount: Int,
            impureCount: Int,
            setCount: Int,
            deadwoodSoFar: Int,
            chosenMelds: MutableList<Pair<String, List<PlayingCard>>>,
            looseIdxs: MutableList<Int>
        ) {
            val bestSeen = bestState
            if (bestSeen != null && bestSeen.canDeclare && deadwoodSoFar > 0) return

            val stateKey = (usedMask.toLong() shl 6) or
                (pureCount.coerceAtMost(2).toLong() shl 4) or
                ((pureCount + impureCount).coerceAtMost(3).toLong() shl 2) or
                (if (chosenMelds.isNotEmpty()) 1L else 0L)
            val prevDw = memo[stateKey]
            if (prevDw != null && prevDw <= deadwoodSoFar) return
            memo[stateKey] = deadwoodSoFar

            val remMask = fullMask xor usedMask
            // If all remaining unused cards are wildcards and at least one meld exists, leftover wildcards extend melds for 0 deadwood
            if (remMask == 0 || ((remMask and nonWildMask) == 0 && chosenMelds.isNotEmpty())) {
                val totalSeqs = pureCount + impureCount
                val cappedDw = deadwoodSoFar.coerceAtMost(80)
                val canDecl = pureCount >= 1 && totalSeqs >= 2 && cappedDw == 0 && chosenMelds.isNotEmpty()
                val reqScore = pureCount.coerceAtMost(1) * 2 + totalSeqs.coerceAtMost(2)
                val extraLoose = mutableListOf<Int>()
                var m = remMask
                while (m != 0) {
                    val i = Integer.numberOfTrailingZeros(m)
                    extraLoose.add(i)
                    m = m and (m - 1)
                }
                val candidate = SolveState(
                    canDeclare = canDecl,
                    reqScore = reqScore,
                    deadwood = cappedDw,
                    pureCount = pureCount,
                    impureCount = impureCount,
                    setCount = setCount,
                    melds = chosenMelds.toList(),
                    looseIndices = looseIdxs + extraLoose
                )
                if (isBetter(candidate, bestState)) {
                    bestState = candidate
                }
                return
            }

            val firstIdx = Integer.numberOfTrailingZeros(remMask)
            // Branch 1: cover firstIdx with one of its candidate melds
            for (cm in meldsByCard[firstIdx]) {
                if ((cm.mask and usedMask) == 0) {
                    chosenMelds.add(cm.label to cm.cards)
                    dfs(
                        usedMask = usedMask or cm.mask,
                        pureCount = pureCount + if (cm.isPure) 1 else 0,
                        impureCount = impureCount + if (!cm.isPure && cm.isSeq) 1 else 0,
                        setCount = setCount + if (!cm.isSeq) 1 else 0,
                        deadwoodSoFar = deadwoodSoFar,
                        chosenMelds = chosenMelds,
                        looseIdxs = looseIdxs
                    )
                    chosenMelds.removeAt(chosenMelds.lastIndex)
                }
            }

            // Branch 2: leave firstIdx as loose deadwood
            looseIdxs.add(firstIdx)
            dfs(
                usedMask = usedMask or (1 shl firstIdx),
                pureCount = pureCount,
                impureCount = impureCount,
                setCount = setCount,
                deadwoodSoFar = deadwoodSoFar + cardPoints[firstIdx],
                chosenMelds = chosenMelds,
                looseIdxs = looseIdxs
            )
            looseIdxs.removeAt(looseIdxs.lastIndex)
        }

        dfs(0, 0, 0, 0, 0, mutableListOf(), mutableListOf())

        val solved = bestState ?: SolveState(
            canDeclare = false,
            reqScore = 0,
            deadwood = hand.sumOf { cardDeadwoodPoints(it, wildRank) }.coerceAtMost(80),
            pureCount = 0,
            impureCount = 0,
            setCount = 0,
            melds = emptyList(),
            looseIndices = hand.indices.toList()
        )
        val loose = solved.looseIndices.map { hand[it] }
        val organized = solved.melds.flatMap { it.second } +
            loose.sortedWith(compareBy({ it.suit.ordinal }, { it.rank.power }))

        return RummyHandSummary(
            pureSeqCount = solved.pureCount,
            impureSeqCount = solved.impureCount,
            setCount = solved.setCount,
            deadwood = solved.deadwood,
            canDeclareIndian = solved.canDeclare,
            organizedCards = organized,
            meldGroups = solved.melds,
            looseCards = loose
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
        if (hand.size == 22) {
            var best: MarriageSummary? = null
            var bestDropIdx = 0
            for (dropIdx in hand.indices) {
                val sub = hand.filterIndexed { i, _ -> i != dropIdx }
                val res = evaluateMarriage21(sub, tiplu)
                if (best == null ||
                    (res.validAllMelds && !best.validAllMelds) ||
                    (res.validAllMelds == best.validAllMelds &&
                        (res.pureSeqAndTunnellaCount > best.pureSeqAndTunnellaCount ||
                            (res.pureSeqAndTunnellaCount == best.pureSeqAndTunnellaCount && res.deadwood < best.deadwood)))
                ) {
                    best = res
                    bestDropIdx = dropIdx
                }
            }
            if (best != null) {
                return best.copy(recommendedDeclareDrop = hand[bestDropIdx])
            }
        }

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
