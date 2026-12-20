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
}
