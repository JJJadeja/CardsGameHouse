package com.deckhouse.cardtable.engine

import com.deckhouse.cardtable.model.BotDifficulty
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit

data class SeepFloorPile(
    val id: String,
    val cards: List<PlayingCard>,
    val value: Int,
    val isHouse: Boolean = false
)

data class BigTwoCombo(
    val size: Int,
    val tier: Int,
    val keyPower: Int,
    val label: String
)

data class PokerEvalResult(
    val tier: Int,
    val score: Long,
    val label: String
)

data class RummyMeldGroup(
    val owner: Int,
    val cards: List<PlayingCard>,
    val kind: String
)

object NewGamesEngines {
    // ── Kaali Teeri ───────────────────────────────────────────────────────────
    fun kaaliTeeriPoints(card: PlayingCard): Int = when {
        card.suit == Suit.SPADES && card.rank == Rank.THREE -> 30
        card.rank == Rank.ACE || card.rank == Rank.TEN -> 10
        card.rank == Rank.FIVE -> 5
        else -> 0
    }

    // ── Seep ──────────────────────────────────────────────────────────────────
    fun seepValue(rank: Rank): Int = when (rank) {
        Rank.ACE -> 1
        Rank.JACK -> 11
        Rank.QUEEN -> 12
        Rank.KING -> 13
        else -> rank.power
    }

    fun seepPoints(card: PlayingCard): Int = when {
        card.suit == Suit.SPADES -> seepValue(card.rank)
        card.suit == Suit.DIAMONDS && card.rank == Rank.TEN -> 6
        card.rank == Rank.ACE -> 1
        else -> 0
    }

    // ── Bid Whist Uptown/Downtown Winner ──────────────────────────────────────
    fun resolveCustomTrickWinner(
        trick: List<TrickPlay>,
        trump: Suit?,
        downtown: Boolean = false
    ): Int {
        if (trick.isEmpty()) return 0
        val lead = trick.first().card.suit
        fun power(r: Rank): Int = if (!downtown) r.power else when (r) {
            Rank.ACE -> 14
            Rank.TWO -> 13
            else -> 15 - r.power
        }
        var best = trick.first()
        for (play in trick.drop(1)) {
            val cT = trump != null && play.card.suit == trump
            val bT = trump != null && best.card.suit == trump
            if (cT && !bT) {
                best = play
            } else if (cT == bT && play.card.suit == best.card.suit) {
                if (power(play.card.rank) > power(best.card.rank)) best = play
            } else if (!cT && !bT && play.card.suit == lead && best.card.suit != lead) {
                best = play
            }
        }
        return best.seatIndex
    }

    // ── Palace ────────────────────────────────────────────────────────────────
    fun palaceRankValue(rank: Rank): Int = when (rank) {
        Rank.ACE -> 14
        Rank.TWO -> 2
        else -> rank.power
    }

    fun isPalaceLegal(card: PlayingCard, pile: List<PlayingCard>): Boolean {
        if (pile.isEmpty()) return true
        if (card.rank == Rank.TWO || card.rank == Rank.TEN || card.rank == Rank.EIGHT) return true
        val top = pile.last()
        if (top.rank == Rank.SEVEN) return palaceRankValue(card.rank) <= 7
        if (top.rank == Rank.TWO) return true
        return palaceRankValue(card.rank) >= palaceRankValue(top.rank)
    }

    // ── Big Two ───────────────────────────────────────────────────────────────
    private fun bigTwoSuitWeight(suit: Suit): Int = when (suit) {
        Suit.DIAMONDS -> 1
        Suit.CLUBS -> 2
        Suit.HEARTS -> 3
        Suit.SPADES -> 4
    }

    fun bigTwoRankPower(rank: Rank): Int = when (rank) {
        Rank.TWO -> 15
        Rank.ACE -> 14
        else -> rank.power
    }

    fun bigTwoSinglePower(card: PlayingCard): Int =
        bigTwoRankPower(card.rank) * 10 + bigTwoSuitWeight(card.suit)

    fun evaluateBigTwo(cards: List<PlayingCard>): BigTwoCombo? {
        if (cards.size == 1) {
            return BigTwoCombo(1, 1, bigTwoSinglePower(cards[0]), "${cards[0].rank.label}${cards[0].suit.symbol}")
        }
        if (cards.size == 2 && cards[0].rank == cards[1].rank) {
            return BigTwoCombo(2, 1, cards.maxOf { bigTwoSinglePower(it) }, "Pair ${cards[0].rank.label}s")
        }
        if (cards.size == 3 && cards.all { it.rank == cards[0].rank }) {
            return BigTwoCombo(3, 1, bigTwoRankPower(cards[0].rank) * 10, "Trips ${cards[0].rank.label}s")
        }
        if (cards.size == 5) {
            val flush = cards.all { it.suit == cards[0].suit }
            val asc = cards.map { it.rank.power }.sorted()
            val isStraight = asc.distinct().size == 5 &&
                (asc[4] - asc[0] == 4 || asc == listOf(2, 3, 4, 5, 14))
            val groups = cards.groupBy { it.rank }.entries.sortedByDescending { it.value.size }
            val hi = cards.maxOf { bigTwoSinglePower(it) }
            if (flush && isStraight) return BigTwoCombo(5, 5, 5000 + hi, "Straight Flush")
            if (groups[0].value.size == 4) return BigTwoCombo(5, 4, 4000 + bigTwoRankPower(groups[0].key) * 10, "Four of a Kind")
            if (groups[0].value.size == 3 && groups.getOrNull(1)?.value?.size == 2) {
                return BigTwoCombo(5, 3, 3000 + bigTwoRankPower(groups[0].key) * 10, "Full House")
            }
            if (flush) return BigTwoCombo(5, 2, 2000 + hi, "Flush")
            if (isStraight) return BigTwoCombo(5, 1, 1000 + hi, "Straight")
        }
        return null
    }

    fun beatsBigTwo(cand: BigTwoCombo, active: BigTwoCombo?): Boolean {
        if (active == null) return true
        if (cand.size != active.size) return false
        if (cand.tier != active.tier) return cand.tier > active.tier
        return cand.keyPower > active.keyPower
    }

    // ── Yaniv ─────────────────────────────────────────────────────────────────
    fun yanivValue(card: PlayingCard): Int = when (card.rank) {
        Rank.ACE -> 1
        Rank.JACK, Rank.QUEEN, Rank.KING -> 10
        else -> card.rank.power
    }

    fun isValidYanivDiscard(cards: List<PlayingCard>): Boolean {
        if (cards.size == 1) return true
        if (cards.size >= 2 && cards.all { it.rank == cards[0].rank }) return true
        if (cards.size >= 3 && cards.all { it.suit == cards[0].suit }) {
            // Ace is always low (1) in Yaniv runs (A-2-3 valid, Q-K-A invalid)
            val asc = cards.map { if (it.rank == Rank.ACE) 1 else it.rank.power }.sorted()
            return asc.zipWithNext().all { (a, b) -> b == a + 1 }
        }
        return false
    }

    // ── Cribbage ──────────────────────────────────────────────────────────────
    private fun cribRunRank(rank: Rank): Int = if (rank == Rank.ACE) 1 else rank.power

    fun cribPip(rank: Rank): Int = when (rank) {
        Rank.ACE -> 1
        Rank.JACK, Rank.QUEEN, Rank.KING -> 10
        else -> rank.power
    }

    fun scoreCribbagePeg(seq: List<PlayingCard>, newSum: Int): Pair<Int, String> {
        var pts = 0
        val notes = mutableListOf<String>()
        if (newSum == 15) { pts += 2; notes.add("15 (+2)") }
        if (newSum == 31) { pts += 2; notes.add("31 (+2)") }
        if (seq.size >= 2) {
            var same = 1
            for (i in seq.size - 2 downTo 0) {
                if (seq[i].rank == seq.last().rank) same++ else break
            }
            when (same) {
                2 -> { pts += 2; notes.add("Pair +2") }
                3 -> { pts += 6; notes.add("Trips +6") }
                4 -> { pts += 12; notes.add("Quads +12") }
            }
        }
        if (seq.size >= 3) {
            for (len in minOf(5, seq.size) downTo 3) {
                val slice = seq.takeLast(len).map { cribRunRank(it.rank) }.sorted()
                if (slice.distinct().size == len && slice.last() - slice.first() == len - 1) {
                    pts += len
                    notes.add("Run $len (+$len)")
                    break
                }
            }
        }
        return pts to notes.joinToString(" · ")
    }

    fun scoreCribbageHand(hand4: List<PlayingCard>, starter: PlayingCard): Int {
        val five = hand4 + starter
        var pts = 0
        for (mask in 1 until 32) {
            var sum = 0
            for (i in 0 until 5) {
                if ((mask and (1 shl i)) != 0) sum += cribPip(five[i].rank)
            }
            if (sum == 15) pts += 2
        }
        for (i in five.indices) {
            for (j in i + 1 until five.size) {
                if (five[i].rank == five[j].rank) pts += 2
            }
        }
        if (hand4.isNotEmpty() && hand4.all { it.suit == hand4[0].suit }) {
            pts += if (starter.suit == hand4[0].suit) 5 else 4
        }
        if (hand4.any { it.rank == Rank.JACK && it.suit == starter.suit }) pts += 1
        val counts = five.groupingBy { cribRunRank(it.rank) }.eachCount()
        val uniq = counts.keys.sorted()
        var idx = 0
        while (idx < uniq.size) {
            var end = idx
            while (end + 1 < uniq.size && uniq[end + 1] == uniq[end] + 1) end++
            val len = end - idx + 1
            if (len >= 3) {
                var mult = 1
                for (k in idx..end) mult *= (counts[uniq[k]] ?: 1)
                pts += len * mult
            }
            idx = end + 1
        }
        return pts
    }

    // ── Contract Rummy & Canasta ──────────────────────────────────────────────
    fun isValidRummyMeld(cards: List<PlayingCard>, minLen: Int): Boolean {
        if (cards.size < minLen) return false
        val isSet = cards.size <= 4 && cards.all { it.rank == cards[0].rank } &&
            cards.map { it.suit }.distinct().size == cards.size
        val sameSuit = cards.all { it.suit == cards[0].suit }
        val highAsc = cards.map { it.rank.power }.sorted()
        val lowAsc = cards.map { if (it.rank == Rank.ACE) 1 else it.rank.power }.sorted()
        val isHighRun = sameSuit && highAsc.distinct().size == cards.size && highAsc.zipWithNext().all { (a, b) -> b == a + 1 }
        val isLowRun = sameSuit && lowAsc.distinct().size == cards.size && lowAsc.zipWithNext().all { (a, b) -> b == a + 1 }
        return isSet || isHighRun || isLowRun
    }

    fun isValidCanastaMeld(cards: List<PlayingCard>): Boolean {
        if (cards.size < 3 || cards.any { it.rank == Rank.THREE }) return false
        val naturals = cards.filter { it.rank != Rank.TWO }
        val wilds = cards.size - naturals.size
        return naturals.size >= 2 && wilds <= 3 && naturals.all { it.rank == naturals[0].rank }
    }

    fun canastaCardPoints(card: PlayingCard): Int = when (card.rank) {
        Rank.TWO, Rank.ACE -> 20
        Rank.THREE -> if (card.suit.isRed) 100 else 5
        Rank.KING, Rank.QUEEN, Rank.JACK, Rank.TEN, Rank.NINE, Rank.EIGHT -> 10
        else -> 5
    }

    fun canastaMeldRank(meld: RummyMeldGroup): Rank? =
        meld.cards.firstOrNull { it.rank != Rank.TWO && it.rank != Rank.THREE }?.rank

    fun canastaIsFrozen(discardPile: List<PlayingCard>): Boolean =
        discardPile.any { it.rank == Rank.TWO }

    fun canPickCanastaDiscard(
        hand: List<PlayingCard>,
        topCard: PlayingCard,
        discardPile: List<PlayingCard>,
        teamMelds: List<RummyMeldGroup>
    ): Boolean {
        if (topCard.rank == Rank.TWO || topCard.rank == Rank.THREE) return false
        val natCount = hand.count { it.rank == topCard.rank }
        if (canastaIsFrozen(discardPile)) {
            return natCount >= 2
        }
        val wildCount = hand.count { it.rank == Rank.TWO }
        val hasTeamMeld = teamMelds.any { canastaMeldRank(it) == topCard.rank }
        return natCount >= 2 || (natCount >= 1 && wildCount >= 1) || hasTeamMeld
    }

    fun findCanastaMeldCards(hand: List<PlayingCard>): List<PlayingCard>? {
        val byRank = hand
            .filter { it.rank != Rank.TWO && it.rank != Rank.THREE }
            .groupBy { it.rank }
        val natural = byRank.values.filter { it.size >= 3 }.maxByOrNull { it.size }
        if (natural != null) return natural
        val wild = hand.firstOrNull { it.rank == Rank.TWO } ?: return null
        val pair = byRank.values.filter { it.size == 2 }.maxByOrNull { canastaCardPoints(it.first()) }
        return if (pair != null) pair + wild else null
    }

    fun findCanastaExtension(hand: List<PlayingCard>, meld: RummyMeldGroup): List<PlayingCard> {
        val rank = canastaMeldRank(meld) ?: return emptyList()
        return hand.filter { it.rank == rank }
    }

    // ── 3-Card Poker & Omaha Strict 2+3 ───────────────────────────────────────
    fun evaluateThreeCard(cards: List<PlayingCard>): PokerEvalResult {
        if (cards.size < 3) return PokerEvalResult(1, 0L, "High Card")
        val vals = cards.map { it.rank.power }.sortedDescending()
        val asc = vals.sorted()
        val sameSuit = cards.all { it.suit == cards[0].suit }
        val isSeq = (asc[0] + 1 == asc[1] && asc[1] + 1 == asc[2]) || asc == listOf(2, 3, 14)
        val seqHigh = if (asc == listOf(2, 3, 14)) 3 else asc[2]
        val isTrips = vals[0] == vals[1] && vals[1] == vals[2]
        val hasPair = vals[0] == vals[1] || vals[1] == vals[2]
        val pairRank = if (vals[0] == vals[1]) vals[0] else vals[1]
        val kicker = if (vals[0] == vals[1]) vals[2] else vals[0]
        val base = vals[0] * 400L + vals[1] * 25L + vals[2]
        return when {
            isSeq && sameSuit -> PokerEvalResult(6, 6_000_000L + seqHigh, "Straight Flush")
            isTrips -> PokerEvalResult(5, 5_000_000L + vals[0], "Three of a Kind")
            isSeq -> PokerEvalResult(4, 4_000_000L + seqHigh, "Straight")
            sameSuit -> PokerEvalResult(3, 3_000_000L + base, "Flush")
            hasPair -> PokerEvalResult(2, 2_000_000L + pairRank * 30L + kicker, "Pair")
            else -> PokerEvalResult(1, 1_000_000L + base, "High Card")
        }
    }

    fun evaluateFiveCardPoker(cards: List<PlayingCard>): PokerEvalResult {
        val vals = cards.map { it.rank.power }.sortedDescending()
        val flush = cards.all { it.suit == cards[0].suit }
        val groups = vals.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key })
        val uniqAsc = vals.distinct().sorted()
        val straightHi = when {
            uniqAsc.size == 5 && uniqAsc[4] - uniqAsc[0] == 4 -> uniqAsc[4]
            uniqAsc == listOf(2, 3, 4, 5, 14) -> 5
            else -> 0
        }
        // Exact base-15 packing of group-frequency-ordered ranks (max 759,374 < 1,000,000)
        val ordered = groups.flatMap { e -> List(e.value) { e.key } }
        val tie = ordered.fold(0L) { acc, v -> acc * 15L + v }
        return when {
            flush && straightHi > 0 -> PokerEvalResult(9, 9_000_000L + straightHi, if (straightHi == 14) "Royal Flush" else "Straight Flush")
            groups[0].value == 4 -> PokerEvalResult(8, 8_000_000L + tie, "Four of a Kind")
            groups[0].value == 3 && groups.getOrNull(1)?.value == 2 -> PokerEvalResult(7, 7_000_000L + tie, "Full House")
            flush -> PokerEvalResult(6, 6_000_000L + tie, "Flush")
            straightHi > 0 -> PokerEvalResult(5, 5_000_000L + straightHi, "Straight")
            groups[0].value == 3 -> PokerEvalResult(4, 4_000_000L + tie, "Three of a Kind")
            groups[0].value == 2 && groups.getOrNull(1)?.value == 2 -> PokerEvalResult(3, 3_000_000L + tie, "Two Pair")
            groups[0].value == 2 -> PokerEvalResult(2, 2_000_000L + tie, "One Pair")
            else -> PokerEvalResult(1, 1_000_000L + tie, "High Card")
        }
    }

    fun evaluateOmahaStrict(hole4: List<PlayingCard>, board5: List<PlayingCard>): PokerEvalResult {
        if (hole4.size < 2 || board5.size < 3) return PokerEvalResult(0, 0L, "Waiting for Flop")
        var best = PokerEvalResult(0, -1L, "High Card")
        for (h1 in 0 until hole4.size) {
            for (h2 in h1 + 1 until hole4.size) {
                for (b1 in 0 until board5.size) {
                    for (b2 in b1 + 1 until board5.size) {
                        for (b3 in b2 + 1 until board5.size) {
                            val ev = evaluateFiveCardPoker(listOf(hole4[h1], hole4[h2], board5[b1], board5[b2], board5[b3]))
                            if (ev.score > best.score) best = ev
                        }
                    }
                }
            }
        }
        return best
    }

    // ── Thoso (Gujarati 2-Phase Stack → Hidden Bhabhi) ────────────────────────
    fun thosoRankNum(rank: Rank): Int = when (rank) {
        Rank.ACE -> 1
        Rank.JACK -> 11
        Rank.QUEEN -> 12
        Rank.KING -> 13
        else -> rank.power
    }

    fun canStackThoso(card: PlayingCard, targetTop: PlayingCard, option2: Boolean): Boolean {
        val c = thosoRankNum(card.rank)
        val t = thosoRankNum(targetTop.rank)
        if (c == t) return false
        if (!option2) {
            return c == t + 1 || (c == 1 && (t == 13 || t == 2))
        }
        return kotlin.math.abs(c - t) == 1 ||
            (c == 1 && (t == 13 || t == 2)) ||
            (t == 1 && (c == 13 || c == 2))
    }

    // ── Chatai (Shared 8×8 Teen Patti Board: 64 cells, 2–3P: 2×2 (4), 4P: 2×4 (8), 4-card hands, Multi-Combo scoring) ──
    const val CHATAI_BOARD_SIZE = 8
    const val CHATAI_CELL_COUNT = 64
    const val CHATAI_HAND_SIZE = 4

    data class ChataiComboHit(
        val axis: String,
        val combo: String,
        val shortTag: String,
        val points: Int,
        val cells: List<Int>
    )

    data class ChataiMoveScore(
        val baseSum: Int,
        val totalPoints: Int,
        val hits: List<ChataiComboHit>,
        val multiplier: Int
    )

    data class ChataiBotMove(
        val handIndex: Int,
        val cellIndex: Int
    )

    private val CHATAI_AXES = listOf(
        Triple("Row", 0, 1),
        Triple("Col", 1, 0),
        Triple("Diag ↘", 1, 1),
        Triple("Diag ↙", 1, -1)
    )

    fun chataiCenterCells(playerCount: Int = 4): List<Int> = buildList {
        val cols = if (playerCount >= 4) 2..5 else 3..4
        for (r in 3..4) {
            for (c in cols) {
                add(r * CHATAI_BOARD_SIZE + c)
            }
        }
    }

    fun evaluateChataiLine(cards: List<PlayingCard>): Triple<String, String, Int> {
        if (cards.size < 3) return Triple("", "", 0)
        val vals = cards.map { it.rank.power }.sorted()
        val sameSuit = cards.all { it.suit == cards[0].suit }
        val isSeq = (vals[0] + 1 == vals[1] && vals[1] + 1 == vals[2]) || vals == listOf(2, 3, 14)
        val isTrio = vals[0] == vals[1] && vals[1] == vals[2]
        val isPair = vals[0] == vals[1] || vals[1] == vals[2]
        return when {
            isTrio -> Triple("Trio (${cards[0].rank.label})", "TRIO", 100)
            isSeq && sameSuit -> Triple("Pure Sequence", "PURE", 60)
            isSeq -> Triple("Sequence", "SEQ", 40)
            sameSuit -> Triple("Color", "CLR", 20)
            isPair -> {
                val pairPow = if (vals[0] == vals[1]) vals[0] else vals[1]
                val lbl = cards.firstOrNull { it.rank.power == pairPow }?.rank?.label ?: ""
                Triple("Double ($lbl)", "DBL", 10)
            }
            else -> Triple("High Card", "", 0)
        }
    }

    fun chataiValidCells(board: List<PlayingCard?>): Set<Int> {
        val result = mutableSetOf<Int>()
        for (r in 0 until CHATAI_BOARD_SIZE) {
            for (c in 0 until CHATAI_BOARD_SIZE) {
                val idx = r * CHATAI_BOARD_SIZE + c
                if (board.getOrNull(idx) != null) continue
                var touches = false
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until CHATAI_BOARD_SIZE && nc in 0 until CHATAI_BOARD_SIZE) {
                            if (board.getOrNull(nr * CHATAI_BOARD_SIZE + nc) != null) {
                                touches = true
                                break
                            }
                        }
                    }
                    if (touches) break
                }
                if (touches) result.add(idx)
            }
        }
        return result
    }

    fun scoreChataiPlacement(
        board: List<PlayingCard?>,
        cellIdx: Int,
        card: PlayingCard,
        comboMultiplier: Boolean
    ): ChataiMoveScore {
        if (cellIdx !in 0 until CHATAI_CELL_COUNT || board.getOrNull(cellIdx) != null) {
            return ChataiMoveScore(0, 0, emptyList(), 1)
        }
        val r = cellIdx / CHATAI_BOARD_SIZE
        val c = cellIdx % CHATAI_BOARD_SIZE
        val hits = mutableListOf<ChataiComboHit>()

        for ((axisLabel, dr, dc) in CHATAI_AXES) {
            for (offset in -2..0) {
                val cells = mutableListOf<Int>()
                val cards = mutableListOf<PlayingCard>()
                var valid = true
                for (step in 0..2) {
                    val nr = r + (offset + step) * dr
                    val nc = c + (offset + step) * dc
                    if (nr !in 0 until CHATAI_BOARD_SIZE || nc !in 0 until CHATAI_BOARD_SIZE) {
                        valid = false
                        break
                    }
                    val nIdx = nr * CHATAI_BOARD_SIZE + nc
                    val nCard = if (nIdx == cellIdx) card else board.getOrNull(nIdx)
                    if (nCard == null) {
                        valid = false
                        break
                    }
                    cells.add(nIdx)
                    cards.add(nCard)
                }
                if (valid && cards.size == 3) {
                    val (combo, shortTag, pts) = evaluateChataiLine(cards)
                    if (pts > 0) {
                        hits.add(ChataiComboHit(axisLabel, combo, shortTag, pts, cells))
                    }
                }
            }
        }

        val baseSum = hits.sumOf { it.points }
        val mult = if (comboMultiplier && hits.size > 1) hits.size else 1
        return ChataiMoveScore(baseSum, baseSum * mult, hits, mult)
    }

    fun chooseChataiBotMove(
        board: List<PlayingCard?>,
        hand: List<PlayingCard>,
        comboMultiplier: Boolean,
        difficulty: BotDifficulty
    ): ChataiBotMove? {
        if (hand.isEmpty()) return null
        val validCells = chataiValidCells(board)
        if (validCells.isEmpty()) return null

        var bestMove = ChataiBotMove(0, validCells.first())
        var bestScore = Double.NEGATIVE_INFINITY
        val centerR = 3
        val centerC = 3

        for (hIdx in hand.indices) {
            val card = hand[hIdx]
            for (cellIdx in validCells) {
                val ev = scoreChataiPlacement(board, cellIdx, card, comboMultiplier)
                var score = ev.totalPoints.toDouble() * 3.0 + ev.hits.size * 6.0

                val r = cellIdx / CHATAI_BOARD_SIZE
                val c = cellIdx % CHATAI_BOARD_SIZE
                // Slightly favor compact central cells early on
                score -= (kotlin.math.abs(r - centerR) + kotlin.math.abs(c - centerC)) * 0.6

                // Synergy with adjacent cards to set up future combos
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until CHATAI_BOARD_SIZE && nc in 0 until CHATAI_BOARD_SIZE) {
                            val neighbor = board.getOrNull(nr * CHATAI_BOARD_SIZE + nc) ?: continue
                            if (neighbor.rank == card.rank) score += 9.0
                            if (neighbor.suit == card.suit) score += 4.0
                            val diff = kotlin.math.abs(neighbor.rank.power - card.rank.power)
                            if (diff in 1..2 || (neighbor.rank == Rank.ACE && card.rank.power in 2..3) || (card.rank == Rank.ACE && neighbor.rank.power in 2..3)) {
                                score += 3.5
                            }
                        }
                    }
                }

                score += (kotlin.random.Random.nextDouble() - 0.5) * (difficulty.noiseAmplitude * 0.7)
                if (score > bestScore) {
                    bestScore = score
                    bestMove = ChataiBotMove(hIdx, cellIdx)
                }
            }
        }
        return bestMove
    }
}
