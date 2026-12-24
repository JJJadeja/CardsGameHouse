package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import com.deckhouse.cardtable.model.UnoTwistSettings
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

enum class UnoColor(
    val label: String,
    val hex: Long,
    val lightHex: Long,
    val deepHex: Long,
    val inkHex: Long,
    val badgeTextHex: Long = 0xFFFFFFFF
) {
    RED("Red", 0xFFD90429, 0xFFFF3B4E, 0xFF7A0116, 0xFFB80222),
    YELLOW("Yellow", 0xFFF5B301, 0xFFFFE14D, 0xFFB37400, 0xFF7A4B00, 0xFF1F1200),
    GREEN("Green", 0xFF00994D, 0xFF28DF78, 0xFF004F27, 0xFF006E37),
    BLUE("Blue", 0xFF0059D6, 0xFF3395FF, 0xFF00286E, 0xFF003F9E),
    WILD("Wild", 0xFF1B1526, 0xFF372B4A, 0xFF07050A, 0xFF1E142B)
}

enum class UnoValue(val shortLabel: String) {
    ZERO("0"), ONE("1"), TWO("2"), THREE("3"), FOUR("4"),
    FIVE("5"), SIX("6"), SEVEN("7"), EIGHT("8"), NINE("9"),
    SKIP("⊘"), SKIP_ALL("ALL"), REVERSE("⇄"), DRAW_TWO("+2"),
    WILD("W"), WILD_FOUR("+4"), WILD_SIX("+6"), SWAP_HANDS("⇄H"), SHUFFLE_ALL("SHF")
}

fun UnoValue.drawPenaltyPower(): Int = when (this) {
    UnoValue.DRAW_TWO -> 2
    UnoValue.WILD_FOUR -> 4
    UnoValue.WILD_SIX -> 6
    else -> 0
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
        val wildsNeeded: Int,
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
                val resReq = res.pureSeqCount.coerceAtMost(1) + (res.pureSeqCount + res.impureSeqCount).coerceAtMost(2)
                val bestReq = if (bestSummary == null) -1 else bestSummary.pureSeqCount.coerceAtMost(1) + (bestSummary.pureSeqCount + bestSummary.impureSeqCount).coerceAtMost(2)
                val candCard = hand[dropIdx]
                val bestCard = hand[bestDropIdx]
                val candNonWild = candCard.rank != wildRank
                val bestNonWild = bestCard.rank != wildRank
                val isBetterDrop = when {
                    bestSummary == null -> true
                    res.canDeclareIndian != bestSummary.canDeclareIndian -> res.canDeclareIndian
                    resReq != bestReq -> resReq > bestReq
                    res.deadwood != bestSummary.deadwood -> res.deadwood < bestSummary.deadwood
                    candNonWild != bestNonWild -> candNonWild
                    else -> cardDeadwoodPoints(candCard, wildRank) > cardDeadwoodPoints(bestCard, wildRank)
                }
                if (isBetterDrop) {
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
        val seenKeys = HashSet<Long>()
        fun addCandidate(mask: Int, wildsNeeded: Int, isPure: Boolean, isSeq: Boolean, label: String, cards: List<PlayingCard>) {
            val key = (mask.toLong() shl 6) or (wildsNeeded.toLong() shl 2) or (if (isPure) 2L else 0L) or (if (isSeq) 1L else 0L)
            if (seenKeys.add(key)) {
                candidates.add(CandidateMeld(mask, wildsNeeded, isPure, isSeq, label, cards))
            }
        }

        // 1) Pure sequences (3..6 cards, supports both Ace-high and Ace-low A-2-3; may include wild-rank card used naturally)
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
                                addCandidate(mask, 0, isPure = true, isSeq = true, label = "Pure", cards = streak.map { hand[it] })
                            }
                        } else {
                            break
                        }
                    }
                }
            }
        }

        val wildIndices = hand.indices.filter { hand[it].rank == wildRank }
        val totalWilds = wildIndices.size

        // 2) Impure sequences (wildcards stay fungible via wildsNeeded so multiple melds never collide on wildIndices[0])
        if (totalWilds > 0) {
            for (suit in Suit.entries) {
                val natIndices = hand.indices.filter { hand[it].suit == suit && hand[it].rank != wildRank }
                for (useLowAce in listOf(false, true)) {
                    val distinctNats = natIndices
                        .distinctBy { hand[it].rank }
                        .sortedBy { if (useLowAce && hand[it].rank == Rank.ACE) 1 else hand[it].rank.power }
                    if (totalWilds >= 2) {
                        for (ni in distinctNats) {
                            addCandidate(1 shl ni, 2, isPure = false, isSeq = true, label = "Seq*", cards = listOf(hand[ni]))
                        }
                    }
                    for (start in distinctNats.indices) {
                        for (end in start + 1 until distinctNats.size) {
                            val groupNats = distinctNats.subList(start, end + 1)
                            if (groupNats.size > 4) break
                            val powers = groupNats.map { if (useLowAce && hand[it].rank == Rank.ACE) 1 else hand[it].rank.power }
                            val span = powers.last() - powers.first() + 1
                            val neededWilds = span - groupNats.size
                            for (extraWild in 0..1) {
                                val wCount = neededWilds + extraWild
                                val totalLen = groupNats.size + wCount
                                if (wCount in 1..totalWilds && totalLen in 3..5) {
                                    val mask = groupNats.fold(0) { acc, i -> acc or (1 shl i) }
                                    addCandidate(mask, wCount, isPure = false, isSeq = true, label = "Seq*", cards = groupNats.map { hand[it] })
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3) Sets (3..4 cards of same rank, distinct suits, all subsets so a suit stays free for a pure run)
        for (rank in Rank.entries) {
            if (rank == wildRank) continue
            val rankIndices = hand.indices.filter { hand[it].rank == rank }.distinctBy { hand[it].suit }
            if (rankIndices.isEmpty()) continue
            val maxNat = rankIndices.size.coerceAtMost(4)
            fun addSetSubsets(targetSize: Int, wCount: Int) {
                val lbl = if (wCount == 0) "Set" else "Set*"
                fun pick(start: Int, acc: MutableList<Int>) {
                    if (acc.size == targetSize) {
                        val mask = acc.fold(0) { m, i -> m or (1 shl i) }
                        addCandidate(mask, wCount, isPure = false, isSeq = false, label = lbl, cards = acc.map { hand[it] })
                        return
                    }
                    for (i in start until maxNat) {
                        acc.add(rankIndices[i])
                        pick(i + 1, acc)
                        acc.removeAt(acc.lastIndex)
                    }
                }
                pick(0, mutableListOf())
            }
            if (maxNat >= 3) addSetSubsets(3, 0)
            if (maxNat == 4) addSetSubsets(4, 0)
            if (totalWilds > 0) {
                for (natCount in 1..minOf(3, maxNat)) {
                    for (wCount in 1..minOf(2, totalWilds)) {
                        if (natCount + wCount in 3..4) {
                            addSetSubsets(natCount, wCount)
                        }
                    }
                }
            }
        }

        val meldsByCard = Array(n) { idx ->
            val bit = 1 shl idx
            candidates.filter { (it.mask and bit) != 0 }
                .sortedByDescending { (if (it.isPure) 100 else if (it.isSeq) 50 else 20) + it.cards.size + it.wildsNeeded }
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
            val remNatMask = remMask and nonWildMask
            if (remNatMask == 0) {
                val extraWilds = wildIndices.filter { (usedMask and (1 shl it)) == 0 }
                val finalMelds = chosenMelds.toMutableList()
                val finalLoose = looseIdxs.toMutableList()
                var finalImpure = impureCount
                if (extraWilds.size >= 3) {
                    val grouped = extraWilds.take(3).map { hand[it] }
                    finalMelds.add("Seq*" to grouped)
                    finalImpure += 1
                    finalLoose.addAll(extraWilds.drop(3))
                } else {
                    finalLoose.addAll(extraWilds)
                }
                val totalSeqs = pureCount + finalImpure
                val cappedDw = deadwoodSoFar.coerceAtMost(80)
                val canDecl = pureCount >= 1 && totalSeqs >= 2 && cappedDw == 0 && finalMelds.isNotEmpty()
                val reqScore = pureCount.coerceAtMost(1) * 2 + totalSeqs.coerceAtMost(2)
                val candidate = SolveState(
                    canDeclare = canDecl,
                    reqScore = reqScore,
                    deadwood = cappedDw,
                    pureCount = pureCount,
                    impureCount = finalImpure,
                    setCount = setCount,
                    melds = finalMelds,
                    looseIndices = finalLoose
                )
                if (isBetter(candidate, bestState)) {
                    bestState = candidate
                }
                return
            }

            val firstIdx = Integer.numberOfTrailingZeros(remNatMask)
            val availWilds = if (totalWilds > 0) wildIndices.filter { (usedMask and (1 shl it)) == 0 } else emptyList()
            for (cm in meldsByCard[firstIdx]) {
                if ((cm.mask and usedMask) == 0 && cm.wildsNeeded <= availWilds.size) {
                    var nextMask = usedMask or cm.mask
                    val meldCards = if (cm.wildsNeeded == 0) {
                        cm.cards
                    } else {
                        val pickedWilds = availWilds.take(cm.wildsNeeded)
                        for (wi in pickedWilds) nextMask = nextMask or (1 shl wi)
                        cm.cards + pickedWilds.map { hand[it] }
                    }
                    chosenMelds.add(cm.label to meldCards)
                    dfs(
                        usedMask = nextMask,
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
        // Gin Rummy rules: Ace is ALWAYS low (1), runs can be 3..10 cards, sets are 3..4 cards.
        val n = hand.size
        val candidateMelds = mutableListOf<Pair<Int, List<Int>>>()
        val seen = HashSet<Int>()

        for (suit in Suit.entries) {
            val sorted = hand.indices
                .filter { hand[it].suit == suit }
                .sortedBy { if (hand[it].rank == Rank.ACE) 1 else hand[it].rank.power }
            for (start in sorted.indices) {
                val run = mutableListOf(sorted[start])
                var prev = if (hand[sorted[start]].rank == Rank.ACE) 1 else hand[sorted[start]].rank.power
                var mask = 1 shl sorted[start]
                for (next in start + 1 until sorted.size) {
                    val idx = sorted[next]
                    val p = if (hand[idx].rank == Rank.ACE) 1 else hand[idx].rank.power
                    if (p == prev + 1) {
                        run.add(idx)
                        mask = mask or (1 shl idx)
                        prev = p
                        if (run.size >= 3 && seen.add(mask)) {
                            candidateMelds.add(mask to run.toList())
                        }
                    } else if (p > prev + 1) {
                        break
                    }
                }
            }
        }
        for (rank in Rank.entries) {
            val idxs = hand.indices.filter { hand[it].rank == rank }
            if (idxs.size == 3) {
                val m = (1 shl idxs[0]) or (1 shl idxs[1]) or (1 shl idxs[2])
                if (seen.add(m)) candidateMelds.add(m to idxs)
            } else if (idxs.size >= 4) {
                val four = idxs.take(4)
                val m4 = four.fold(0) { acc, i -> acc or (1 shl i) }
                if (seen.add(m4)) candidateMelds.add(m4 to four)
                for (skip in 0 until 4) {
                    val three = four.filterIndexed { i, _ -> i != skip }
                    val m3 = three.fold(0) { acc, i -> acc or (1 shl i) }
                    if (seen.add(m3)) candidateMelds.add(m3 to three)
                }
            }
        }

        val pts = IntArray(n) { ginCardPoints(hand[it]) }
        val totalPts = pts.sum()
        var bestDeadwood = totalPts
        var bestMelds = emptyList<List<Int>>()

        fun dfs(idx: Int, usedMask: Int, savedPts: Int, chosen: MutableList<List<Int>>) {
            val curDw = totalPts - savedPts
            if (curDw < bestDeadwood) {
                bestDeadwood = curDw
                bestMelds = chosen.toList()
            }
            if (bestDeadwood == 0 || idx >= candidateMelds.size) return
            for (m in idx until candidateMelds.size) {
                val (mask, idxs) = candidateMelds[m]
                if ((usedMask and mask) == 0) {
                    var gain = 0
                    for (x in idxs) gain += pts[x]
                    chosen.add(idxs)
                    dfs(m + 1, usedMask or mask, savedPts + gain, chosen)
                    chosen.removeAt(chosen.lastIndex)
                }
            }
        }

        dfs(0, 0, 0, mutableListOf())
        return bestDeadwood to bestMelds.map { ids -> ids.map { hand[it] } }
    }

    fun evaluateMarriage21(hand: List<PlayingCard>, tiplu: PlayingCard): MarriageSummary {
        if (hand.size == 22) {
            var best: MarriageSummary? = null
            var bestDropIdx = 0
            for (dropIdx in hand.indices) {
                val sub = hand.filterIndexed { i, _ -> i != dropIdx }
                val res = evaluateMarriage21(sub, tiplu)
                val candCard = hand[dropIdx]
                val bestCard = hand[bestDropIdx]
                val candNonWild = candCard.rank != tiplu.rank
                val bestNonWild = bestCard.rank != tiplu.rank
                val isBetterDrop = when {
                    best == null -> true
                    res.validAllMelds != best.validAllMelds -> res.validAllMelds
                    res.pureSeqAndTunnellaCount != best.pureSeqAndTunnellaCount -> res.pureSeqAndTunnellaCount > best.pureSeqAndTunnellaCount
                    res.deadwood != best.deadwood -> res.deadwood < best.deadwood
                    candNonWild != bestNonWild -> candNonWild
                    else -> cardDeadwoodPoints(candCard, tiplu.rank) > cardDeadwoodPoints(bestCard, tiplu.rank)
                }
                if (isBetterDrop) {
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
        // Extract Pure sequences (both Ace-high and Ace-low A-2-3)
        for (suit in Suit.entries) {
            for (useLowAce in listOf(false, true)) {
                var found = true
                while (found) {
                    val uniq = remaining
                        .filter { it.suit == suit }
                        .distinctBy { it.rank }
                        .sortedBy { if (useLowAce && it.rank == Rank.ACE) 1 else it.rank.power }
                    var run = mutableListOf<PlayingCard>()
                    var best = emptyList<PlayingCard>()
                    for (c in uniq) {
                        val cp = if (useLowAce && c.rank == Rank.ACE) 1 else c.rank.power
                        val lp = run.lastOrNull()?.let { if (useLowAce && it.rank == Rank.ACE) 1 else it.rank.power }
                        if (lp == null || cp == lp + 1) run.add(c)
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
        }
        // If >13 cards remain, greedily extract valid sets so the exact solver can finish cleanly
        if (remaining.size > 13) {
            for (rank in Rank.entries) {
                if (rank == tiplu.rank) continue
                val distinctSuitCards = remaining.filter { it.rank == rank }.distinctBy { it.suit }
                if (distinctSuitCards.size >= 3 && remaining.size > 13) {
                    distinctSuitCards.take(3).forEach { remaining.remove(it) }
                }
            }
        }
        if (remaining.size > 13) {
            // Pair + 1 wild sets
            for (rank in Rank.entries) {
                if (rank == tiplu.rank || remaining.size <= 13) continue
                val pair = remaining.filter { it.rank == rank }.distinctBy { it.suit }
                val wild = remaining.firstOrNull { it.rank == tiplu.rank }
                if (pair.size >= 2 && wild != null) {
                    pair.take(2).forEach { remaining.remove(it) }
                    remaining.remove(wild)
                }
            }
        }
        val remDw = if (remaining.size <= 13) {
            evaluateIndianRummy(remaining, tiplu.rank).deadwood
        } else {
            remaining.sumOf { cardDeadwoodPoints(it, tiplu.rank) }.coerceAtMost(80)
        }
        val valid = pureOrTunnella >= 3 && remDw == 0
        return MarriageSummary(
            pureSeqAndTunnellaCount = pureOrTunnella,
            validAllMelds = valid,
            maalPoints = maal,
            deadwood = remDw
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

    fun formatThirtyOneScore(score: Double): String =
        if (score % 1.0 == 0.0) score.toInt().toString() else score.toString()

    fun buildUnoDeck(twists: UnoTwistSettings = UnoTwistSettings()): List<UnoCard> {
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
            if (twists.skipEveryone) list.add(UnoCard(nextId++, c, UnoValue.SKIP_ALL))
        }
        repeat(4) {
            list.add(UnoCard(nextId++, UnoColor.WILD, UnoValue.WILD))
            list.add(UnoCard(nextId++, UnoColor.WILD, UnoValue.WILD_FOUR))
        }
        if (twists.wildPlus6) repeat(2) { list.add(UnoCard(nextId++, UnoColor.WILD, UnoValue.WILD_SIX)) }
        if (twists.swapHands) repeat(2) { list.add(UnoCard(nextId++, UnoColor.WILD, UnoValue.SWAP_HANDS)) }
        if (twists.shuffleHands) repeat(2) { list.add(UnoCard(nextId++, UnoColor.WILD, UnoValue.SHUFFLE_ALL)) }
        return list.shuffled()
    }

    fun canPlayUno(
        card: UnoCard,
        top: UnoCard,
        activeColor: UnoColor,
        pendingStackMinPower: Int = 0
    ): Boolean {
        if (pendingStackMinPower > 0) {
            return card.value.drawPenaltyPower() >= pendingStackMinPower
        }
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
            val dw = when {
                hand.size > 14 && wildRank != null -> {
                    val m = evaluateMarriage21(sub, PlayingCard(Suit.SPADES, wildRank))
                    m.deadwood - m.pureSeqAndTunnellaCount * 25
                }
                wildRank != null -> evaluateIndianRummy(sub, wildRank).deadwood
                else -> evaluateGinRummy(sub).first
            }
            if (dw < bestRemainScore) {
                bestRemainScore = dw
                bestDropIdx = i
            }
        }
        return bestDropIdx
    }
}
