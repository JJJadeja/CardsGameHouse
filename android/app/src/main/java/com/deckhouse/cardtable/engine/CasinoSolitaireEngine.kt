package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import kotlin.math.abs

enum class TeenPattiVariant(val label: String) {
    CLASSIC("Classic"),
    MUFLIS("Muflis (Low)"),
    AK47("AK47 Wild"),
    HUKAM("Hukam Wild")
}

data class TeenPattiEval(
    val tier: Int,
    val score: Long,
    val label: String
)

object CasinoSolitaireEngine {
    fun evaluateHoldem7(hole2: List<PlayingCard>, board5: List<PlayingCard>): PokerEvalResult {
        val all = hole2 + board5
        if (all.size < 5) return PokerEvalResult(0, 0L, "Waiting")
        var best = PokerEvalResult(0, -1L, "High Card")
        val n = all.size
        for (a in 0 until n) {
            for (b in a + 1 until n) {
                for (c in b + 1 until n) {
                    for (d in c + 1 until n) {
                        for (e in d + 1 until n) {
                            val ev = NewGamesEngines.evaluateFiveCardPoker(listOf(all[a], all[b], all[c], all[d], all[e]))
                            if (ev.score > best.score) best = ev
                        }
                    }
                }
            }
        }
        return best
    }

    fun evaluateTeenPatti(cards: List<PlayingCard>, variant: TeenPattiVariant, hukamRank: Rank? = null): TeenPattiEval {
        if (cards.size < 3) return TeenPattiEval(0, 0L, "Incomplete")
        val isWild: (PlayingCard) -> Boolean = { c ->
            when (variant) {
                TeenPattiVariant.AK47 -> c.rank in setOf(Rank.ACE, Rank.KING, Rank.FOUR, Rank.SEVEN)
                TeenPattiVariant.HUKAM -> hukamRank != null && c.rank == hukamRank
                else -> false
            }
        }
        val wildCount = cards.count(isWild)
        val naturals = cards.filterNot(isWild)

        fun baseEval(sub3: List<PlayingCard>): TeenPattiEval {
            val asc = sub3.map { it.rank.power }.sorted()
            val desc = asc.reversed()
            val sameSuit = sub3.all { it.suit == sub3[0].suit }
            val isSeq = (asc[0] + 1 == asc[1] && asc[1] + 1 == asc[2]) || asc == listOf(2, 3, 14) || asc == listOf(12, 13, 14)
            // Classic Teen Patti sequence order: A-K-Q > A-2-3 > K-Q-J
            val seqHi = when (asc) {
                listOf(12, 13, 14) -> 15
                listOf(2, 3, 14) -> 14
                else -> asc[2]
            }
            val isTrail = desc[0] == desc[1] && desc[1] == desc[2]
            val isPair = desc[0] == desc[1] || desc[1] == desc[2]
            val pairVal = if (desc[0] == desc[1]) desc[0] else desc[1]
            val kicker = if (desc[0] == desc[1]) desc[2] else desc[0]
            val base = desc[0] * 400L + desc[1] * 25L + desc[2]
            val ev = when {
                isTrail -> TeenPattiEval(6, 6_000_000L + desc[0], "Trail (Set)")
                isSeq && sameSuit -> TeenPattiEval(5, 5_000_000L + seqHi, "Pure Sequence")
                isSeq -> TeenPattiEval(4, 4_000_000L + seqHi, "Sequence")
                sameSuit -> TeenPattiEval(3, 3_000_000L + base, "Color")
                isPair -> TeenPattiEval(2, 2_000_000L + pairVal * 30L + kicker, "Pair")
                else -> TeenPattiEval(1, 1_000_000L + base, "High Card")
            }
            return if (variant == TeenPattiVariant.MUFLIS) {
                ev.copy(score = 10_000_000L - ev.score, label = "Muflis ${ev.label}")
            } else ev
        }

        if (wildCount == 0) return baseEval(cards)
        if (wildCount == 3) return TeenPattiEval(6, 6_000_014L, "Triple Wild Trail!")
        var best = TeenPattiEval(0, -1L, "High Card")
        val allCandidates = Suit.entries.flatMap { s -> Rank.entries.map { r -> PlayingCard(s, r) } }
        if (wildCount == 1) {
            for (sub in allCandidates) {
                val res = baseEval(naturals + sub)
                if (res.score > best.score) best = res
            }
        } else {
            // 2 wilds + 1 natural -> best possible is Trial with that natural rank or A-A-natural
            val nat = naturals.first()
            best = TeenPattiEval(6, 6_000_000L + nat.rank.power, "Wild Trail (${nat.rank.label})")
        }
        return best
    }

    fun blackjackTotal(cards: List<PlayingCard>): Int {
        var total = 0
        var aces = 0
        for (c in cards) {
            when (c.rank) {
                Rank.ACE -> { total += 11; aces++ }
                Rank.KING, Rank.QUEEN, Rank.JACK, Rank.TEN -> total += 10
                else -> total += c.rank.power
            }
        }
        while (total > 21 && aces > 0) {
            total -= 10
            aces--
        }
        return total
    }

    fun baccaratValue(cards: List<PlayingCard>): Int {
        val sum = cards.sumOf { c ->
            when (c.rank) {
                Rank.ACE -> 1
                Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING -> 0
                else -> c.rank.power
            }
        }
        return sum % 10
    }

    fun evaluateVideoPoker(cards: List<PlayingCard>): Pair<String, Int> {
        val res = NewGamesEngines.evaluateFiveCardPoker(cards)
        if (res.tier == 2) {
            val counts = cards.groupingBy { it.rank }.eachCount()
            val pairRank = counts.entries.firstOrNull { it.value == 2 }?.key?.power ?: 0
            return if (pairRank >= Rank.JACK.power) "Jacks or Better" to 1 else "Low Pair (No Win)" to 0
        }
        return when (res.tier) {
            9 -> if (res.label == "Royal Flush") "Royal Flush" to 250 else "Straight Flush" to 50
            8 -> "Four of a Kind" to 25
            7 -> "Full House" to 9
            6 -> "Flush" to 6
            5 -> "Straight" to 4
            4 -> "Three of a Kind" to 3
            3 -> "Two Pair" to 2
            else -> "No Win" to 0
        }
    }

    fun pyramidValue(rank: Rank): Int = when (rank) {
        Rank.ACE -> 1
        Rank.JACK -> 11
        Rank.QUEEN -> 12
        Rank.KING -> 13
        else -> rank.power
    }

    fun isPlusMinusWrap(a: Rank, b: Rank): Boolean {
        val diff = abs(a.power - b.power)
        return diff == 1 || (a == Rank.ACE && b == Rank.TWO) || (b == Rank.ACE && a == Rank.TWO) ||
            (a == Rank.ACE && b == Rank.KING) || (b == Rank.ACE && a == Rank.KING)
    }

    /** Ace-low ordering (A=1, 2=2 .. K=13) used by Klondike, FreeCell, and Spider. */
    fun solitaireRank(rank: Rank): Int = if (rank == Rank.ACE) 1 else rank.power

    fun canMoveKlondikeToCol(card: PlayingCard, colTop: PlayingCard?): Boolean {
        if (colTop == null) return card.rank == Rank.KING
        return card.suit.isRed != colTop.suit.isRed && solitaireRank(card.rank) + 1 == solitaireRank(colTop.rank)
    }

    fun canStackAlternating(card: PlayingCard, colTop: PlayingCard?): Boolean {
        if (colTop == null) return true
        return card.suit.isRed != colTop.suit.isRed && solitaireRank(card.rank) + 1 == solitaireRank(colTop.rank)
    }

    fun canStackSpider(card: PlayingCard, colTop: PlayingCard?): Boolean {
        if (colTop == null) return true
        return solitaireRank(card.rank) + 1 == solitaireRank(colTop.rank)
    }

    fun freeCellMaxMovable(emptyCells: Int, emptyOtherCols: Int): Int =
        (emptyCells.coerceAtLeast(0) + 1) shl emptyOtherCols.coerceIn(0, 6)

    fun canMoveToFoundation(card: PlayingCard, foundationTop: PlayingCard?): Boolean {
        if (foundationTop == null) return card.rank == Rank.ACE
        return card.suit == foundationTop.suit && solitaireRank(card.rank) == solitaireRank(foundationTop.rank) + 1
    }

    /**
     * Returns true if at least one constructive legal move remains in Klondike Solitaire.
     * Checks tableau→foundation, meaningful tableau→tableau, and any card in stock ∪ waste
     * playable to foundation or tableau (so cycling waste never hides a true deadlock).
     */
    fun hasKlondikeMoves(
        cols: List<List<Pair<PlayingCard, Boolean>>>,
        stock: List<PlayingCard>,
        waste: List<PlayingCard>,
        foundations: List<List<PlayingCard>>
    ): Boolean {
        if (foundations.sumOf { it.size } >= 52) return true
        val fTops = foundations.map { it.lastOrNull() }
        val pool = stock + waste
        val hasEmptyCol = cols.any { it.isEmpty() }
        val hasMovableKing = pool.any { it.rank == Rank.KING } ||
            cols.any { col -> col.indices.any { i -> col[i].second && col[i].first.rank == Rank.KING && i > 0 } }

        // 1. Any tableau top card to foundation
        for (col in cols) {
            val top = col.lastOrNull() ?: continue
            if (top.second && fTops.indices.any { canMoveToFoundation(top.first, fTops[it]) }) return true
        }
        // 2. Constructive face-up tableau moves (filter pointless full-col loops & equal-parent ping-pongs)
        for (srcIdx in cols.indices) {
            val src = cols[srcIdx]
            for (rIdx in src.indices) {
                if (!src[rIdx].second) continue
                val lead = src[rIdx].first
                val revealsFaceDown = rIdx > 0 && !src[rIdx - 1].second
                val parentCard = if (rIdx > 0 && src[rIdx - 1].second) src[rIdx - 1].first else null
                val parentToFoundation = parentCard != null && fTops.indices.any { canMoveToFoundation(parentCard, fTops[it]) }
                for (dstIdx in cols.indices) {
                    if (dstIdx == srcIdx) continue
                    val dst = cols[dstIdx]
                    if (dst.isEmpty()) {
                        if (lead.rank == Rank.KING && rIdx > 0) return true
                    } else if (canMoveKlondikeToCol(lead, dst.last().first)) {
                        val dstTop = dst.last().first
                        when {
                            revealsFaceDown || parentToFoundation -> return true
                            parentCard != null -> {
                                // Only meaningful if dstTop isn't an identical-color twin of the current parent
                                val isTwinSwap = dstTop.rank == parentCard.rank && dstTop.suit.isRed == parentCard.suit.isRed
                                if (!isTwinSwap) return true
                            }
                            rIdx == 0 && !hasEmptyCol && hasMovableKing -> return true
                        }
                    }
                }
            }
        }
        // 3. Any card reachable from stock or waste playable to foundation or tableau
        for (card in pool) {
            if (fTops.indices.any { canMoveToFoundation(card, fTops[it]) }) return true
            for (dst in cols) {
                if (dst.isEmpty()) {
                    if (card.rank == Rank.KING) {
                        val hasOppositeQueen = pool.any { it.rank == Rank.QUEEN && it.suit.isRed != card.suit.isRed } ||
                            cols.any { c -> c.any { it.second && it.first.rank == Rank.QUEEN && it.first.suit.isRed != card.suit.isRed } }
                        if (hasOppositeQueen) return true
                    }
                } else if (canMoveKlondikeToCol(card, dst.last().first)) {
                    return true
                }
            }
        }
        return false
    }

    /**
     * Returns true if at least one constructive legal move remains in Spider Solitaire.
     *
     * Beyond skipping off-suit ping-pongs, runs a fast bounded BFS across equal-rank
     * swap moves (e.g., shifting A♠/A♥ between two 2s when no 3 is exposed) so true
     * deadlocks trigger Game Over immediately while temporary shuffles that actually
     * unlock a flip, empty column, run clear, suit join, or non-equal-rank move stay alive.
     */
    fun hasSpiderMoves(
        cols: List<List<Pair<PlayingCard, Boolean>>>,
        stock: List<PlayingCard>,
        completedRuns: Int
    ): Boolean {
        if (completedRuns >= 8) return true
        if (stock.size >= 10) return true
        if (cols.any { it.isEmpty() } && cols.any { it.size > 1 }) return true

        fun isValidSameSuitRun(col: List<Pair<PlayingCard, Boolean>>, rIdx: Int): Boolean {
            if (!col[rIdx].second) return false
            for (k in rIdx until col.lastIndex) {
                val a = col[k]
                val b = col[k + 1]
                if (!a.second || !b.second || a.first.suit != b.first.suit ||
                    solitaireRank(a.first.rank) != solitaireRank(b.first.rank) + 1
                ) {
                    return false
                }
            }
            return true
        }

        fun wouldCompleteRun(dst: List<Pair<PlayingCard, Boolean>>, moving: List<Pair<PlayingCard, Boolean>>): Boolean {
            if (dst.size + moving.size < 13) return false
            val combined = dst + moving
            val last13 = combined.takeLast(13)
            val suit = last13[0].first.suit
            if (!last13.all { it.second && it.first.suit == suit }) return false
            for (i in 0 until 13) {
                if (solitaireRank(last13[i].first.rank) != 13 - i) return false
            }
            return true
        }

        fun signature(state: List<List<Pair<PlayingCard, Boolean>>>): String =
            state.joinToString("|") { col ->
                val fd = col.count { !it.second }
                val fu = col.dropWhile { !it.second }.joinToString(",") {
                    "${it.first.rank.ordinal}${it.first.suit.ordinal}"
                }
                "$fd:$fu"
            }

        fun sameSuitPairs(state: List<List<Pair<PlayingCard, Boolean>>>): Int {
            var total = 0
            for (col in state) {
                for (k in 0 until col.lastIndex) {
                    val a = col[k]
                    val b = col[k + 1]
                    if (a.second && b.second && a.first.suit == b.first.suit &&
                        solitaireRank(a.first.rank) == solitaireRank(b.first.rank) + 1
                    ) {
                        total += 1
                    }
                }
            }
            return total
        }

        val startPairs = sameSuitPairs(cols)
        val maxStates = 160
        val visited = HashSet<String>(maxStates)
        val queue = ArrayDeque<List<List<Pair<PlayingCard, Boolean>>>>()
        val startSig = signature(cols)
        visited.add(startSig)
        queue.addLast(cols)

        while (queue.isNotEmpty() && visited.size <= maxStates) {
            val state = queue.removeFirst()
            if (state.any { it.isEmpty() } && state.any { it.size > 1 }) return true

            for (srcIdx in state.indices) {
                val src = state[srcIdx]
                if (src.isEmpty()) continue
                for (rIdx in src.indices) {
                    if (!isValidSameSuitRun(src, rIdx)) continue
                    val lead = src[rIdx].first
                    val moving = src.subList(rIdx, src.size)
                    val prevItem = if (rIdx > 0) src[rIdx - 1] else null
                    val prevFaceUp = if (prevItem != null && prevItem.second) prevItem.first else null
                    val exposesFaceDown = prevItem != null && !prevItem.second
                    val emptiesCol = rIdx == 0

                    for (dstIdx in state.indices) {
                        if (dstIdx == srcIdx) continue
                        val dst = state[dstIdx]
                        val dstTop = dst.lastOrNull()?.first ?: continue
                        if (!canStackSpider(lead, dstTop)) continue

                        val nextSrc = src.subList(0, rIdx).toList()
                        val nextDst = dst + moving
                        val nextState = state.mapIndexed { idx, col ->
                            when (idx) {
                                srcIdx -> nextSrc
                                dstIdx -> nextDst
                                else -> col
                            }
                        }

                        val completesRun = wouldCompleteRun(dst, moving)
                        val differentRankParent = prevFaceUp == null ||
                            solitaireRank(prevFaceUp.rank) != solitaireRank(dstTop.rank)

                        if (completesRun || exposesFaceDown || emptiesCol || differentRankParent || sameSuitPairs(nextState) > startPairs) {
                            return true
                        }

                        // Equal-rank swap (e.g., A♠ on 2♠→2♠ or A♥ on 2♥→2♠): explore if it unlocks a constructive move
                        if (visited.size < maxStates) {
                            val sig = signature(nextState)
                            if (visited.add(sig)) {
                                queue.addLast(nextState)
                            }
                        }
                    }
                }
            }
        }
        return false
    }

    /**
     * Returns true if at least one legal move remains in FreeCell.
     */
    fun hasFreeCellMoves(
        cols: List<List<PlayingCard>>,
        cells: List<PlayingCard?>,
        foundations: List<List<PlayingCard>>
    ): Boolean {
        if (foundations.sumOf { it.size } >= 52) return true
        if (cells.any { it == null }) return true
        if (cols.any { it.isEmpty() }) return true
        val fTops = foundations.map { it.lastOrNull() }
        // Any free cell card to foundation or column
        for (card in cells) {
            if (card == null) continue
            if (fTops.indices.any { canMoveToFoundation(card, fTops[it]) }) return true
            if (cols.any { col -> canStackAlternating(card, col.lastOrNull()) }) return true
        }
        // Any column top card to foundation or another column
        for (srcIdx in cols.indices) {
            val top = cols[srcIdx].lastOrNull() ?: continue
            if (fTops.indices.any { canMoveToFoundation(top, fTops[it]) }) return true
            for (dstIdx in cols.indices) {
                if (dstIdx != srcIdx && canStackAlternating(top, cols[dstIdx].lastOrNull())) return true
            }
        }
        return false
    }

    data class KlondikeAutoMove(
        val colIdx: Int,
        val foundationIdx: Int,
        val card: PlayingCard
    )

    /**
     * Returns true when Klondike stock & waste are empty, every tableau card is face-up,
     * and every column is strictly descending in rank so remaining cards can safely cascade
     * straight home to their foundations.
     */
    fun isKlondikeAutoFinishReady(
        cols: List<List<Pair<PlayingCard, Boolean>>>,
        stock: List<PlayingCard>,
        waste: List<PlayingCard>,
        foundations: List<List<PlayingCard>>
    ): Boolean {
        val totalFound = foundations.sumOf { it.size }
        if (totalFound >= 52) return false
        if (stock.isNotEmpty() || waste.isNotEmpty()) return false
        val remaining = cols.sumOf { it.size }
        if (remaining == 0) return false
        return cols.all { col ->
            col.all { it.second } &&
                col.indices.all { i ->
                    i == col.lastIndex || solitaireRank(col[i].first.rank) > solitaireRank(col[i + 1].first.rank)
                }
        }
    }

    /**
     * Picks the lowest-ranked exposed Klondike column top card that can advance to a foundation right now.
     */
    fun findNextKlondikeFoundationMove(
        cols: List<List<Pair<PlayingCard, Boolean>>>,
        foundations: List<List<PlayingCard>>
    ): KlondikeAutoMove? {
        fun targetFoundationIndex(card: PlayingCard): Int? {
            val matchingSuitIdx = foundations.indexOfFirst { pile ->
                val top = pile.lastOrNull()
                top != null && top.suit == card.suit && canMoveToFoundation(card, top)
            }
            if (matchingSuitIdx >= 0) return matchingSuitIdx
            if (card.rank == Rank.ACE) {
                val pref = Suit.entries.indexOf(card.suit)
                if (foundations.getOrNull(pref)?.isEmpty() == true) return pref
                val anyEmpty = foundations.indexOfFirst { it.isEmpty() }
                if (anyEmpty >= 0) return anyEmpty
            }
            return null
        }

        var best: KlondikeAutoMove? = null
        var bestRank = Int.MAX_VALUE
        cols.forEachIndexed { idx, col ->
            val top = col.lastOrNull() ?: return@forEachIndexed
            if (!top.second) return@forEachIndexed
            val fIdx = targetFoundationIndex(top.first)
            val r = solitaireRank(top.first.rank)
            if (fIdx != null && r < bestRank) {
                bestRank = r
                best = KlondikeAutoMove(colIdx = idx, foundationIdx = fIdx, card = top.first)
            }
        }
        return best
    }

    data class FreeCellAutoMove(
        val fromCell: Boolean,
        val sourceIdx: Int,
        val foundationIdx: Int,
        val card: PlayingCard
    )

    /**
     * Returns true when every FreeCell tableau column is strictly descending in rank
     * (no lower-rank card is buried under a higher/equal card), so every remaining card
     * can safely cascade straight to its suit's foundation deck without blocking.
     */
    fun isFreeCellAutoFinishReady(
        cols: List<List<PlayingCard>>,
        cells: List<PlayingCard?>,
        foundations: List<List<PlayingCard>>
    ): Boolean {
        val totalFound = foundations.sumOf { it.size }
        if (totalFound >= 52) return false
        val remaining = cells.count { it != null } + cols.sumOf { it.size }
        if (remaining == 0) return false
        return cols.all { col ->
            col.indices.all { i ->
                i == col.lastIndex || solitaireRank(col[i].rank) > solitaireRank(col[i + 1].rank)
            }
        }
    }

    /**
     * Picks the lowest-ranked exposed card (from free cells or column bottoms)
     * that can legally advance to a foundation pile right now.
     */
    fun findNextFreeCellFoundationMove(
        cols: List<List<PlayingCard>>,
        cells: List<PlayingCard?>,
        foundations: List<List<PlayingCard>>
    ): FreeCellAutoMove? {
        fun targetFoundationIndex(card: PlayingCard): Int? {
            val matchingSuitIdx = foundations.indexOfFirst { pile ->
                val top = pile.lastOrNull()
                top != null && top.suit == card.suit && canMoveToFoundation(card, top)
            }
            if (matchingSuitIdx >= 0) return matchingSuitIdx
            if (card.rank == Rank.ACE) {
                val pref = Suit.entries.indexOf(card.suit)
                if (foundations.getOrNull(pref)?.isEmpty() == true) return pref
                val anyEmpty = foundations.indexOfFirst { it.isEmpty() }
                if (anyEmpty >= 0) return anyEmpty
            }
            return null
        }

        var best: FreeCellAutoMove? = null
        var bestRank = Int.MAX_VALUE

        cells.forEachIndexed { idx, card ->
            if (card != null) {
                val fIdx = targetFoundationIndex(card)
                val r = solitaireRank(card.rank)
                if (fIdx != null && r < bestRank) {
                    bestRank = r
                    best = FreeCellAutoMove(fromCell = true, sourceIdx = idx, foundationIdx = fIdx, card = card)
                }
            }
        }
        cols.forEachIndexed { idx, col ->
            val card = col.lastOrNull()
            if (card != null) {
                val fIdx = targetFoundationIndex(card)
                val r = solitaireRank(card.rank)
                if (fIdx != null && r < bestRank) {
                    bestRank = r
                    best = FreeCellAutoMove(fromCell = false, sourceIdx = idx, foundationIdx = fIdx, card = card)
                }
            }
        }
        return best
    }

    data class SpiderAutoMove(
        val srcColIdx: Int,
        val dstColIdx: Int,
        val card: PlayingCard
    )

    /**
     * Returns true when Spider stock is empty, every tableau card is face-up,
     * every non-empty column is a pure same-suit strictly descending run, and
     * at least one same-suit merge (or complete K→A clear) can proceed cleanly.
     */
    fun isSpiderAutoFinishReady(
        cols: List<List<Pair<PlayingCard, Boolean>>>,
        stock: List<PlayingCard>,
        completedRuns: Int
    ): Boolean {
        if (completedRuns >= 8 || stock.isNotEmpty()) return false
        val nonEmpty = cols.filter { it.isNotEmpty() }
        if (nonEmpty.isEmpty()) return false
        val allPureRuns = nonEmpty.all { col ->
            col.all { it.second } &&
                col.indices.all { i ->
                    i == col.lastIndex || (
                        col[i].first.suit == col[i + 1].first.suit &&
                            solitaireRank(col[i].first.rank) == solitaireRank(col[i + 1].first.rank) + 1
                        )
                }
        }
        if (!allPureRuns) return false
        val hasCompleteRun = nonEmpty.any { it.size >= 13 }
        return hasCompleteRun || findNextSpiderAutoMove(cols) != null
    }

    /**
     * Picks the highest-ranked same-suit descending column run that can merge
     * directly onto the bottom of another same-suit column run.
     */
    fun findNextSpiderAutoMove(
        cols: List<List<Pair<PlayingCard, Boolean>>>
    ): SpiderAutoMove? {
        var best: SpiderAutoMove? = null
        var bestRank = -1
        for (srcIdx in cols.indices) {
            val src = cols[srcIdx]
            if (src.isEmpty() || !src.first().second) continue
            val lead = src.first().first
            val leadRank = solitaireRank(lead.rank)
            for (dstIdx in cols.indices) {
                if (dstIdx == srcIdx) continue
                val dst = cols[dstIdx]
                val dstTop = dst.lastOrNull()?.takeIf { it.second }?.first ?: continue
                if (dstTop.suit == lead.suit && leadRank + 1 == solitaireRank(dstTop.rank)) {
                    if (leadRank > bestRank) {
                        bestRank = leadRank
                        best = SpiderAutoMove(srcColIdx = srcIdx, dstColIdx = dstIdx, card = lead)
                    }
                }
            }
        }
        return best
    }

    /**
     * Returns true if Pyramid Solitaire still has a clearable King or sum-13 pair
     * across exposed pyramid cards and cards reachable in stock ∪ waste.
     */
    fun hasPyramidMoves(
        pyCards: List<PlayingCard?>,
        stock: List<PlayingCard>,
        waste: List<PlayingCard>
    ): Boolean {
        if (pyCards.all { it == null }) return true
        fun rowStart(r: Int) = r * (r + 1) / 2
        val exposed = mutableListOf<PlayingCard>()
        for (idx in pyCards.indices) {
            val card = pyCards[idx] ?: continue
            var r = 0
            while (rowStart(r + 1) <= idx) r++
            val isExp = if (r == 6) true else {
                val offset = idx - rowStart(r)
                val left = rowStart(r + 1) + offset
                val right = left + 1
                pyCards.getOrNull(left) == null && pyCards.getOrNull(right) == null
            }
            if (isExp) exposed.add(card)
        }
        // Exposed King clears itself
        if (exposed.any { pyramidValue(it.rank) == 13 }) return true
        // Any two exposed cards summing to 13
        for (i in exposed.indices) {
            for (j in i + 1 until exposed.size) {
                if (pyramidValue(exposed[i].rank) + pyramidValue(exposed[j].rank) == 13) return true
            }
        }
        // Any card reachable in stock or waste pairing with an exposed card
        val pool = stock + waste
        for (pc in pool) {
            val pv = pyramidValue(pc.rank)
            if (exposed.any { pyramidValue(it.rank) + pv == 13 }) return true
        }
        return false
    }

    /**
     * Returns true if TriPeaks or Golf still has a draw card or a ±1 playable bottom card.
     */
    fun hasTriPeaksOrGolfMoves(
        board: List<PlayingCard?>,
        cols: Int,
        stock: List<PlayingCard>,
        topWaste: PlayingCard?
    ): Boolean {
        if (board.all { it == null }) return true
        if (stock.isNotEmpty()) return true
        val top = topWaste ?: return false
        for (c in 0 until cols) {
            val activeIdx = (c until board.size step cols).lastOrNull { board[it] != null } ?: continue
            val card = board[activeIdx] ?: continue
            if (isPlusMinusWrap(card.rank, top.rank)) return true
        }
        return false
    }
}
