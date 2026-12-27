package com.deckhouse.cardtable.data

import android.content.Context
import com.deckhouse.cardtable.model.GameMode
import com.deckhouse.cardtable.model.PlayingCard
import com.deckhouse.cardtable.model.Rank
import com.deckhouse.cardtable.model.Suit
import org.json.JSONArray
import org.json.JSONObject

data class SavedKlStep(
    val cols: List<List<Pair<PlayingCard, Boolean>>>,
    val stock: List<PlayingCard>,
    val waste: List<PlayingCard>,
    val foundations: List<List<PlayingCard>>
)

data class SavedSpStep(
    val cols: List<List<Pair<PlayingCard, Boolean>>>,
    val stock: List<PlayingCard>,
    val completed: Int
)

data class SavedFcStep(
    val cols: List<List<PlayingCard>>,
    val cells: List<PlayingCard?>,
    val foundations: List<List<PlayingCard>>
)

sealed class SavedSoloGame {
    abstract val moves: Int
    abstract val savedAtMs: Long

    data class Klondike(
        val state: SavedKlStep,
        val undo: List<SavedKlStep>,
        val redo: List<SavedKlStep>,
        val autoPaused: Boolean,
        override val moves: Int,
        override val savedAtMs: Long
    ) : SavedSoloGame()

    data class Spider(
        val state: SavedSpStep,
        val spiderSuits: Int,
        val undo: List<SavedSpStep>,
        val redo: List<SavedSpStep>,
        override val moves: Int,
        override val savedAtMs: Long
    ) : SavedSoloGame()

    data class FreeCell(
        val state: SavedFcStep,
        val undo: List<SavedFcStep>,
        val redo: List<SavedFcStep>,
        val autoPaused: Boolean,
        override val moves: Int,
        override val savedAtMs: Long
    ) : SavedSoloGame()

    data class Pyramid(
        val cards: List<PlayingCard?>,
        val stock: List<PlayingCard>,
        val waste: List<PlayingCard>,
        override val moves: Int,
        override val savedAtMs: Long
    ) : SavedSoloGame()

    data class TriPeaksGolf(
        val board: List<PlayingCard?>,
        val stock: List<PlayingCard>,
        val topWaste: PlayingCard?,
        val chainScore: Int,
        override val moves: Int,
        override val savedAtMs: Long
    ) : SavedSoloGame()

    data class Memory(
        val deck: List<PlayingCard>,
        val matched: Set<Int>,
        override val moves: Int,
        override val savedAtMs: Long
    ) : SavedSoloGame()
}

object SoloGameResumeStore {
    private const val PREFS_NAME = "deckhouse_solo_resume"
    private const val KEY_PREFIX = "solo_v1_"
    private const val MAX_SAVED_UNDO = 15
    private const val MAX_SAVED_REDO = 6

    val RESUMABLE_MODES: Set<GameMode> = setOf(
        GameMode.SOLITAIRE,
        GameMode.SPIDER,
        GameMode.FREECELL,
        GameMode.PYRAMID,
        GameMode.TRIPEAKS,
        GameMode.GOLF,
        GameMode.MEMORY
    )

    fun isResumable(mode: GameMode): Boolean = mode in RESUMABLE_MODES

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savedModes(context: Context): Set<String> = runCatching {
        val p = prefs(context)
        RESUMABLE_MODES
            .filter { p.contains(KEY_PREFIX + it.name) }
            .map { it.name }
            .toSet()
    }.getOrDefault(emptySet())

    fun clear(context: Context, mode: GameMode) {
        if (!isResumable(mode)) return
        prefs(context).edit().remove(KEY_PREFIX + mode.name).apply()
    }

    fun save(context: Context, mode: GameMode, data: SavedSoloGame, flushSync: Boolean = false) {
        if (!isResumable(mode)) return
        runCatching {
            val json = encode(data)
            val editor = prefs(context).edit().putString(KEY_PREFIX + mode.name, json.toString())
            if (flushSync) editor.commit() else editor.apply()
        }
    }

    fun load(context: Context, mode: GameMode): SavedSoloGame? {
        if (!isResumable(mode)) return null
        val raw = prefs(context).getString(KEY_PREFIX + mode.name, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val savedAt = obj.optLong("t", 0L)
            val moves = obj.optInt("m", 0).coerceAtLeast(0)
            when (mode) {
                GameMode.SOLITAIRE -> decodeKlondike(obj, moves, savedAt)
                GameMode.SPIDER -> decodeSpider(obj, moves, savedAt)
                GameMode.FREECELL -> decodeFreeCell(obj, moves, savedAt)
                GameMode.PYRAMID -> decodePyramid(obj, moves, savedAt)
                GameMode.TRIPEAKS, GameMode.GOLF -> decodeTriPeaksGolf(obj, mode, moves, savedAt)
                GameMode.MEMORY -> decodeMemory(obj, moves, savedAt)
                else -> null
            }
        }.onFailure {
            // Drop corrupted entry so the player always lands on a valid deal.
            clear(context, mode)
        }.getOrNull()
    }

    // ── Card & Collection Codecs ───────────────────────────────────────────────

    private fun encodeCard(card: PlayingCard): String = "${card.suit.name}:${card.rank.name}"

    private fun decodeCard(token: String?): PlayingCard? {
        if (token.isNullOrBlank()) return null
        val parts = token.split(":")
        if (parts.size < 2) return null
        val suit = runCatching { Suit.valueOf(parts[0]) }.getOrNull() ?: return null
        val rank = runCatching { Rank.valueOf(parts[1]) }.getOrNull() ?: return null
        return PlayingCard(suit, rank)
    }

    private fun encodeCards(list: List<PlayingCard>): JSONArray =
        JSONArray().apply { list.forEach { put(encodeCard(it)) } }

    private fun decodeCards(arr: JSONArray?): List<PlayingCard>? {
        if (arr == null) return null
        val out = ArrayList<PlayingCard>(arr.length())
        for (i in 0 until arr.length()) {
            out.add(decodeCard(arr.optString(i)) ?: return null)
        }
        return out
    }

    private fun encodeNullableCards(list: List<PlayingCard?>): JSONArray =
        JSONArray().apply { list.forEach { put(it?.let(::encodeCard) ?: "") } }

    private fun decodeNullableCards(arr: JSONArray?): List<PlayingCard?>? {
        if (arr == null) return null
        val out = ArrayList<PlayingCard?>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optString(i, "")
            out.add(if (s.isEmpty()) null else (decodeCard(s) ?: return null))
        }
        return out
    }

    private fun encodeFaceCards(list: List<Pair<PlayingCard, Boolean>>): JSONArray =
        JSONArray().apply {
            list.forEach { (c, up) -> put("${encodeCard(c)}:${if (up) 1 else 0}") }
        }

    private fun decodeFaceCards(arr: JSONArray?): List<Pair<PlayingCard, Boolean>>? {
        if (arr == null) return null
        val out = ArrayList<Pair<PlayingCard, Boolean>>(arr.length())
        for (i in 0 until arr.length()) {
            val parts = arr.optString(i, "").split(":")
            if (parts.size != 3) return null
            val suit = runCatching { Suit.valueOf(parts[0]) }.getOrNull() ?: return null
            val rank = runCatching { Rank.valueOf(parts[1]) }.getOrNull() ?: return null
            out.add(PlayingCard(suit, rank) to (parts[2] == "1"))
        }
        return out
    }

    private fun encodeFaceCols(cols: List<List<Pair<PlayingCard, Boolean>>>): JSONArray =
        JSONArray().apply { cols.forEach { put(encodeFaceCards(it)) } }

    private fun decodeFaceCols(arr: JSONArray?): List<List<Pair<PlayingCard, Boolean>>>? {
        if (arr == null) return null
        val out = ArrayList<List<Pair<PlayingCard, Boolean>>>(arr.length())
        for (i in 0 until arr.length()) {
            out.add(decodeFaceCards(arr.optJSONArray(i)) ?: return null)
        }
        return out
    }

    private fun encodeCardCols(cols: List<List<PlayingCard>>): JSONArray =
        JSONArray().apply { cols.forEach { put(encodeCards(it)) } }

    private fun decodeCardCols(arr: JSONArray?): List<List<PlayingCard>>? {
        if (arr == null) return null
        val out = ArrayList<List<PlayingCard>>(arr.length())
        for (i in 0 until arr.length()) {
            out.add(decodeCards(arr.optJSONArray(i)) ?: return null)
        }
        return out
    }

    private fun encodeKlStep(s: SavedKlStep): JSONObject = JSONObject().apply {
        put("c", encodeFaceCols(s.cols))
        put("s", encodeCards(s.stock))
        put("w", encodeCards(s.waste))
        put("f", encodeCardCols(s.foundations))
    }

    private fun decodeKlStep(obj: JSONObject?): SavedKlStep? {
        if (obj == null) return null
        val cols = decodeFaceCols(obj.optJSONArray("c")) ?: return null
        val stock = decodeCards(obj.optJSONArray("s")) ?: return null
        val waste = decodeCards(obj.optJSONArray("w")) ?: return null
        val found = decodeCardCols(obj.optJSONArray("f")) ?: return null
        if (cols.size != 7 || found.size != 4) return null
        return SavedKlStep(cols, stock, waste, found)
    }

    private fun encodeSpStep(s: SavedSpStep): JSONObject = JSONObject().apply {
        put("c", encodeFaceCols(s.cols))
        put("s", encodeCards(s.stock))
        put("k", s.completed)
    }

    private fun decodeSpStep(obj: JSONObject?): SavedSpStep? {
        if (obj == null) return null
        val cols = decodeFaceCols(obj.optJSONArray("c")) ?: return null
        val stock = decodeCards(obj.optJSONArray("s")) ?: return null
        val completed = obj.optInt("k", 0).coerceIn(0, 8)
        if (cols.size != 10) return null
        return SavedSpStep(cols, stock, completed)
    }

    private fun encodeFcStep(s: SavedFcStep): JSONObject = JSONObject().apply {
        put("c", encodeCardCols(s.cols))
        put("e", encodeNullableCards(s.cells))
        put("f", encodeCardCols(s.foundations))
    }

    private fun decodeFcStep(obj: JSONObject?): SavedFcStep? {
        if (obj == null) return null
        val cols = decodeCardCols(obj.optJSONArray("c")) ?: return null
        val cells = decodeNullableCards(obj.optJSONArray("e")) ?: return null
        val found = decodeCardCols(obj.optJSONArray("f")) ?: return null
        if (cols.size != 8 || cells.size != 4 || found.size != 4) return null
        return SavedFcStep(cols, cells, found)
    }

    // ── Top-level Encode / Decode ──────────────────────────────────────────────

    private fun encode(data: SavedSoloGame): JSONObject = JSONObject().apply {
        put("v", 1)
        put("m", data.moves)
        put("t", data.savedAtMs)
        when (data) {
            is SavedSoloGame.Klondike -> {
                put("st", encodeKlStep(data.state))
                put("ap", data.autoPaused)
                put("u", JSONArray().apply { data.undo.takeLast(MAX_SAVED_UNDO).forEach { put(encodeKlStep(it)) } })
                put("r", JSONArray().apply { data.redo.takeLast(MAX_SAVED_REDO).forEach { put(encodeKlStep(it)) } })
            }
            is SavedSoloGame.Spider -> {
                put("st", encodeSpStep(data.state))
                put("ss", data.spiderSuits)
                put("u", JSONArray().apply { data.undo.takeLast(MAX_SAVED_UNDO).forEach { put(encodeSpStep(it)) } })
                put("r", JSONArray().apply { data.redo.takeLast(MAX_SAVED_REDO).forEach { put(encodeSpStep(it)) } })
            }
            is SavedSoloGame.FreeCell -> {
                put("st", encodeFcStep(data.state))
                put("ap", data.autoPaused)
                put("u", JSONArray().apply { data.undo.takeLast(MAX_SAVED_UNDO).forEach { put(encodeFcStep(it)) } })
                put("r", JSONArray().apply { data.redo.takeLast(MAX_SAVED_REDO).forEach { put(encodeFcStep(it)) } })
            }
            is SavedSoloGame.Pyramid -> {
                put("b", encodeNullableCards(data.cards))
                put("s", encodeCards(data.stock))
                put("w", encodeCards(data.waste))
            }
            is SavedSoloGame.TriPeaksGolf -> {
                put("b", encodeNullableCards(data.board))
                put("s", encodeCards(data.stock))
                put("w", data.topWaste?.let(::encodeCard) ?: "")
                put("cs", data.chainScore)
            }
            is SavedSoloGame.Memory -> {
                put("d", encodeCards(data.deck))
                put("ok", JSONArray().apply { data.matched.sorted().forEach { put(it) } })
            }
        }
    }

    private fun decodeKlondike(obj: JSONObject, moves: Int, savedAt: Long): SavedSoloGame.Klondike? {
        val state = decodeKlStep(obj.optJSONObject("st")) ?: return null
        if (state.foundations.sumOf { it.size } >= 52) return null
        val undoArr = obj.optJSONArray("u")
        val undo = buildList {
            if (undoArr != null) for (i in 0 until undoArr.length()) decodeKlStep(undoArr.optJSONObject(i))?.let(::add)
        }
        val redoArr = obj.optJSONArray("r")
        val redo = buildList {
            if (redoArr != null) for (i in 0 until redoArr.length()) decodeKlStep(redoArr.optJSONObject(i))?.let(::add)
        }
        return SavedSoloGame.Klondike(state, undo, redo, obj.optBoolean("ap", false), moves, savedAt)
    }

    private fun decodeSpider(obj: JSONObject, moves: Int, savedAt: Long): SavedSoloGame.Spider? {
        val state = decodeSpStep(obj.optJSONObject("st")) ?: return null
        if (state.completed >= 8) return null
        val suits = obj.optInt("ss", 2).let { if (it == 1 || it == 2 || it == 4) it else 2 }
        val undoArr = obj.optJSONArray("u")
        val undo = buildList {
            if (undoArr != null) for (i in 0 until undoArr.length()) decodeSpStep(undoArr.optJSONObject(i))?.let(::add)
        }
        val redoArr = obj.optJSONArray("r")
        val redo = buildList {
            if (redoArr != null) for (i in 0 until redoArr.length()) decodeSpStep(redoArr.optJSONObject(i))?.let(::add)
        }
        return SavedSoloGame.Spider(state, suits, undo, redo, moves, savedAt)
    }

    private fun decodeFreeCell(obj: JSONObject, moves: Int, savedAt: Long): SavedSoloGame.FreeCell? {
        val state = decodeFcStep(obj.optJSONObject("st")) ?: return null
        if (state.foundations.sumOf { it.size } >= 52) return null
        val undoArr = obj.optJSONArray("u")
        val undo = buildList {
            if (undoArr != null) for (i in 0 until undoArr.length()) decodeFcStep(undoArr.optJSONObject(i))?.let(::add)
        }
        val redoArr = obj.optJSONArray("r")
        val redo = buildList {
            if (redoArr != null) for (i in 0 until redoArr.length()) decodeFcStep(redoArr.optJSONObject(i))?.let(::add)
        }
        return SavedSoloGame.FreeCell(state, undo, redo, obj.optBoolean("ap", false), moves, savedAt)
    }

    private fun decodePyramid(obj: JSONObject, moves: Int, savedAt: Long): SavedSoloGame.Pyramid? {
        val cards = decodeNullableCards(obj.optJSONArray("b")) ?: return null
        val stock = decodeCards(obj.optJSONArray("s")) ?: return null
        val waste = decodeCards(obj.optJSONArray("w")) ?: return null
        if (cards.size != 28 || cards.all { it == null }) return null
        return SavedSoloGame.Pyramid(cards, stock, waste, moves, savedAt)
    }

    private fun decodeTriPeaksGolf(
        obj: JSONObject,
        mode: GameMode,
        moves: Int,
        savedAt: Long
    ): SavedSoloGame.TriPeaksGolf? {
        val board = decodeNullableCards(obj.optJSONArray("b")) ?: return null
        val expectedSize = if (mode == GameMode.TRIPEAKS) 18 else 35
        if (board.size != expectedSize || board.all { it == null }) return null
        val stock = decodeCards(obj.optJSONArray("s")) ?: return null
        val topStr = obj.optString("w", "")
        val top = if (topStr.isEmpty()) null else decodeCard(topStr)
        val chainScore = obj.optInt("cs", 0).coerceAtLeast(0)
        return SavedSoloGame.TriPeaksGolf(board, stock, top, chainScore, moves, savedAt)
    }

    private fun decodeMemory(obj: JSONObject, moves: Int, savedAt: Long): SavedSoloGame.Memory? {
        val deck = decodeCards(obj.optJSONArray("d")) ?: return null
        if (deck.size != 20) return null
        val arr = obj.optJSONArray("ok") ?: return null
        val matched = buildSet {
            for (i in 0 until arr.length()) {
                val idx = arr.optInt(i, -1)
                if (idx in 0 until 20) add(idx)
            }
        }
        if (matched.size >= 20) return null
        return SavedSoloGame.Memory(deck, matched, moves, savedAt)
    }
}
