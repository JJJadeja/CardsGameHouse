package com.deckhouse.cardtable.model

enum class Suit(val symbol: String, val label: String, val isRed: Boolean) {
    SPADES("♠\uFE0E", "Spades", false),
    HEARTS("♥\uFE0E", "Hearts", true),
    CLUBS("♣\uFE0E", "Clubs", false),
    DIAMONDS("♦\uFE0E", "Diamonds", true)
}

enum class Rank(val label: String, val power: Int) {
    TWO("2", 2),
    THREE("3", 3),
    FOUR("4", 4),
    FIVE("5", 5),
    SIX("6", 6),
    SEVEN("7", 7),
    EIGHT("8", 8),
    NINE("9", 9),
    TEN("10", 10),
    JACK("J", 11),
    QUEEN("Q", 12),
    KING("K", 13),
    ACE("A", 14)
}

data class PlayingCard(
    val suit: Suit,
    val rank: Rank
) {
    val id: String get() = "${suit.name}-${rank.name}"
}

enum class SeatTier {
    SOLO_2P,
    TABLE_3_4P,
    PARTY_5_PLUS
}

enum class OrientationGroup(val label: String) {
    ALL("All Layouts"),
    PORTRAIT_SOLO_2P("Portrait · Solo & 2P"),
    LANDSCAPE_3_4P("Landscape · 3–4P"),
    LANDSCAPE_5_PLUS("Landscape · 5–8P")
}

enum class CharacterAvatar(
    val displayName: String,
    val role: String,
    val accentHex: Long,
    val idleLine: String,
    val thinkLine: String,
    val happyLine: String,
    val shockLine: String
) {
    CARD_KID("JJ", "Master of Every Game", 0xFFEED27E, "Deal me in!", "Reading every angle...", "Clean calculation!", "Interesting twist!"),
    FOUJI("Exmen", "Retired Army Veteran", 0xFF4ADE80, "Retired life, deal the fun!", "No overthinking — straight shot!", "Haha! Easy fun win!", "Arre waah! What a shot!"),
    KANO("Kano", "Data Master", 0xFF93C5FD, "Let's crunch the odds.", "Running the numbers...", "Calculated win!", "Whoa — didn't see that stat!"),
    VM("VM", "The Landlord", 0xFFCBD5E1, "Pull up a chair, I own this table.", "Taking my time... pure strategy.", "House rules, clean win!", "Arre! Nice bluff, respect!"),
    MUNNABHAI("Munnabhai", "Bank Accountant · Mindi Master", 0xFFF87171, "Bole toh, balance sheet open!", "Calculating every single card...", "100% profit — pure bluff!", "Arre bhai! Account hil gaya!"),
    JESAL("Jesal", "Building Contractor", 0xFFF59E0B, "Deal Teen Patti — logic chhodo!", "No plan, seedha Chaal!", "Arre! Pure luck, full profit!", "Arey! Yeh kaise ho gaya?!"),
    BYTE("Byte", "Tactical Bot", 0xFF38BDF8, "Systems nominal.", "Calculating odds...", "Optimal play!", "ALERT! Heavy hit!")
}

enum class ToonMood(val label: String) {
    IDLE("Ready"),
    THINK("Thinking"),
    HAPPY("Happy"),
    SHOCK("Shocked");

    fun lineFor(avatar: CharacterAvatar): String = when (this) {
        IDLE -> avatar.idleLine
        THINK -> avatar.thinkLine
        HAPPY -> avatar.happyLine
        SHOCK -> avatar.shockLine
    }
}

enum class GameCategory(val label: String) {
    ALL("All (64)"),
    FAVORITES("Favorites"),
    TRICK("Trick-Taking"),
    SHEDDING("Rummy & Melds"),
    PARTY("Party & Reflex"),
    CASINO("Casino & Poker"),
    SOLO("Solo & Patience")
}

enum class CardArrangeStyle(val buttonLabel: String, val bannerNote: String) {
    COLOR_WISE("Arrange: Color", "Arranged Color-Wise (♠ ♥ ♣ ♦)"),
    SET_WISE("Arrange: Sets", "Arranged Set-Wise (Trios & Pairs first)"),
    SEQUENCE_WISE("Arrange: Runs", "Arranged Sequence-Wise (Suit Runs first)"),
    RANK_WISE("Arrange: Rank", "Arranged Rank-Wise (High to Low)")
}

enum class GameMode(
    val title: String,
    val subtitle: String,
    val minPlayers: Int,
    val maxPlayers: Int,
    val defaultPlayers: Int,
    val seatTier: SeatTier,
    val category: GameCategory
) {
    KACHUFUL("Kachuful", "3–4 Players · Judgement", 3, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    MINDI("Mindi (Dehla Pakad)", "4 / 6 Players · Hide or Cut", 4, 6, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    TEEN_DO_PAANCH("Teen Do Paanch (3-2-5)", "3 Players · 30 Cards", 3, 3, 3, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    TEEN_PATTI("Teen Patti", "Classic · Muflis · AK47", 2, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.CASINO),
    INDIAN_RUMMY("Indian Rummy", "13 Cards · Cut Joker", 2, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.SHEDDING),
    SATTE_PE_SATTA("Satte Pe Satta", "4–6 Players · Badam Satti", 4, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.SHEDDING),
    BHABHI("Bhabhi (Thulla)", "3–6 Players · Get Away", 3, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.SHEDDING),
    COURT_PIECE("Court Piece (Rang)", "4 Players · First to 7", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    TWENTY_NINE("29 (Twenty-Nine)", "32 Cards · J=3, 9=2", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    BLUFF("Bluff (Cheat)", "3–6 Players · Party Lie", 3, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.PARTY),
    ANDAR_BAHAR("Andar Bahar", "Katti · Middle Joker vs House", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.PARTY),
    SPIDER("Spider Solitaire", "Solo · 2-Suit Runs", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.SOLO),
    FREECELL("FreeCell", "Solo · 4 Open Cells", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.SOLO),
    PYRAMID("Pyramid Solitaire", "Solo · Pairs to 13", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.SOLO),
    HOLDEM("Texas Hold'em", "Poker · Flop/Turn/River", 2, 6, 6, SeatTier.PARTY_5_PLUS, GameCategory.CASINO),
    BACCARAT("Baccarat", "Punto Banco · Natural 9", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.CASINO),
    VIDEO_POKER("Video Poker", "5-Card Draw · Jacks+", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.CASINO),
    GIN_RUMMY("Gin Rummy", "10 Cards · Knock & Gin", 2, 2, 2, SeatTier.SOLO_2P, GameCategory.SHEDDING),
    PRESIDENT("President (Daifugo)", "3–6 Players · Climb Ranks", 3, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.SHEDDING),
    EUCHRE("Euchre", "24 Cards · Bowers", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    DONKEY("Donkey (Gadha)", "3–4 Players · 4-of-a-Kind", 3, 4, 4, SeatTier.TABLE_3_4P, GameCategory.PARTY),
    SPEED("Speed (Spit)", "Real-Time · ±1 Rank", 2, 2, 2, SeatTier.SOLO_2P, GameCategory.PARTY),
    WAR("War (Battle)", "1v1 · High Card Duel", 2, 2, 2, SeatTier.SOLO_2P, GameCategory.PARTY),
    SLAPJACK("Slapjack", "Reflex · Slap the Jack", 2, 4, 4, SeatTier.TABLE_3_4P, GameCategory.PARTY),
    SOLITAIRE("Solitaire", "Solo · Classic", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.SOLO),
    CALL_BREAK("Call Break", "4 Players · Lakadi", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    HEARTS("Hearts", "4 Players · Penalty", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    SPADES("Spades", "4 Players · Partner", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    CRAZY_8S("Crazy 8s", "2–4 Players · Wild 8", 2, 4, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    BLACKJACK("Blackjack 21", "Solo vs Dealer · Classic 21", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.CASINO),
    UNO("Last Card", "2–6 Players · Colors & Wild +4", 2, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.SHEDDING),
    TRIPEAKS("Three Peaks Solitaire", "Solo · 3-Peak Pyramid", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.SOLO),
    GO_FISH("Go Fish", "2–4 Players · Collect 4-Books", 2, 4, 4, SeatTier.TABLE_3_4P, GameCategory.PARTY),
    OLD_MAID("Old Maid", "2–4 Players · Dodge Q♠", 2, 4, 4, SeatTier.TABLE_3_4P, GameCategory.PARTY),
    SNAP("Snap!", "2–6 Players · Match Center Rank", 2, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.PARTY),
    THIRTY_ONE("31 (Scat / Blitz)", "2–4 Players · Build 31 in Suit", 2, 4, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    GOLF("Golf Solitaire", "Solo · ±1 Rank Columns", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.SOLO),
    MEMORY("Memory Match", "Solo · Flip & Pair Grid", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.SOLO),
    HIGH_LOW("High-Low Streak", "Solo · Double or Cash Out", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.CASINO),
    SPOONS("Spoons", "4–6 Players · 4-of-a-Kind Grab", 4, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.PARTY),
    SAAT_AATH("Saat-Aath (7-8)", "2 Players · 30 Cards · Hukam", 2, 2, 2, SeatTier.SOLO_2P, GameCategory.TRICK),
    TWENTY_EIGHT("28 (Twenty-Eight)", "4 Players · Hidden Trump", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    FIFTY_SIX("56 (Fifty-Six)", "4 / 6 Players · Double 48-Deck", 4, 6, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    HAZARI("Hazari (1000 Pts)", "4 Players · 3+3+3+4 Groups", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    GULAM_CHOR("Gulam Chor", "3–6 Players · Dodge ♠J Thief", 3, 6, 4, SeatTier.TABLE_3_4P, GameCategory.PARTY),
    MARRIAGE_21("21-Card Marriage", "2–5 Players · Tiplu & Maal", 2, 5, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    MANGATHA("Mangatha (Cut & Deal)", "Solo vs House · Ullae & Veliae", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.PARTY),
    CHOKDI("Chokdi", "4 / 6 / 8 Players · Hide or Cut", 4, 8, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    CHATAAY("Chataay (Mat Combo)", "2–4 Players · Hand + Mat Combos", 2, 4, 4, SeatTier.TABLE_3_4P, GameCategory.PARTY),
    KAALI_TEERI("Kaali Teeri (3♠)", "4–6 Players · Secret Partner · 250 Pts", 4, 6, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    SEEP("Seep / Sweep", "2P / 4P · House Capture · +50 Sweep", 2, 4, 4, SeatTier.TABLE_3_4P, GameCategory.PARTY),
    SEVEN_UP_DOWN("7 Up – 7 Down", "Casino · <7, =7 (4x), >7 Flip", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.CASINO),
    PALACE("Palace (Karma)", "2–5 Players · Blind, Burn 10 & Reset 2", 2, 5, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    BIG_TWO("Big Two (Dai Di)", "4 Players · 2♠ Highest · Poker Combos", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    YANIV("Yaniv / Assaf", "2–5 Players · Call ≤7 & Assaf Ambush", 2, 5, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    CRIBBAGE("Cribbage (121 Pegs)", "2 Players · 15s, Runs, Go & Crib", 2, 2, 2, SeatTier.SOLO_2P, GameCategory.PARTY),
    CONTRACT_RUMMY("Shanghai Contract Rummy", "3–5 Players · Sets & Runs Contracts", 3, 5, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    CANASTA("Canasta Partnership", "4 Players · 2 Decks · Wild 2s · 7-Melds", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    BID_WHIST("Bid Whist (Kitty)", "4 Players · Uptown / Downtown / NT", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    MINI_BRIDGE("Mini-Bridge (Dummy)", "4 Players · Contract + Visible Dummy", 4, 4, 4, SeatTier.TABLE_3_4P, GameCategory.TRICK),
    THREE_CARD_POKER("3-Card Royal", "Casino · Ante & Pair Bonus vs Dealer", 1, 1, 1, SeatTier.SOLO_2P, GameCategory.CASINO),
    OMAHA("Omaha Hold'em Poker", "2–6 Players · Strict 2 Hole + 3 Board", 2, 6, 5, SeatTier.PARTY_5_PLUS, GameCategory.CASINO),
    THOSO("Thoso (Gujarati Stack)", "2–6P · Open Stack Chain → Bhabhi", 2, 6, 4, SeatTier.TABLE_3_4P, GameCategory.SHEDDING),
    CHATAI_GRID("Chatai (8×8 Board)", "2–3P: 4 Start · 4P: 8 Start · Even Turns", 2, 4, 2, SeatTier.TABLE_3_4P, GameCategory.PARTY);

    val isMultiplayer: Boolean get() = maxPlayers > 1

    fun availableArrangeStyles(): List<CardArrangeStyle> = when (this) {
        INDIAN_RUMMY, GIN_RUMMY, MARRIAGE_21, HAZARI, CHATAAY, CONTRACT_RUMMY, CANASTA, CRIBBAGE, YANIV ->
            listOf(CardArrangeStyle.SET_WISE, CardArrangeStyle.SEQUENCE_WISE, CardArrangeStyle.COLOR_WISE)
        GO_FISH, OLD_MAID, GULAM_CHOR, SPOONS, DONKEY, BLUFF, PRESIDENT, PALACE, BIG_TWO ->
            listOf(CardArrangeStyle.SET_WISE, CardArrangeStyle.COLOR_WISE, CardArrangeStyle.RANK_WISE)
        else ->
            listOf(CardArrangeStyle.COLOR_WISE, CardArrangeStyle.RANK_WISE)
    }

    fun defaultArrangeStyle(): CardArrangeStyle = availableArrangeStyles().first()

    fun thumbnailCards(): Pair<PlayingCard, PlayingCard> = when (this) {
        MINDI -> PlayingCard(Suit.HEARTS, Rank.TEN) to PlayingCard(Suit.SPADES, Rank.TEN)
        CHOKDI -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.KING)
        KACHUFUL -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.DIAMONDS, Rank.KING)
        TEEN_DO_PAANCH -> PlayingCard(Suit.HEARTS, Rank.FIVE) to PlayingCard(Suit.SPADES, Rank.THREE)
        COURT_PIECE -> PlayingCard(Suit.CLUBS, Rank.KING) to PlayingCard(Suit.HEARTS, Rank.QUEEN)
        TWENTY_NINE -> PlayingCard(Suit.SPADES, Rank.JACK) to PlayingCard(Suit.HEARTS, Rank.NINE)
        TWENTY_EIGHT -> PlayingCard(Suit.HEARTS, Rank.JACK) to PlayingCard(Suit.CLUBS, Rank.NINE)
        FIFTY_SIX -> PlayingCard(Suit.SPADES, Rank.JACK) to PlayingCard(Suit.DIAMONDS, Rank.NINE)
        SAAT_AATH -> PlayingCard(Suit.SPADES, Rank.EIGHT) to PlayingCard(Suit.HEARTS, Rank.SEVEN)
        HAZARI -> PlayingCard(Suit.DIAMONDS, Rank.ACE) to PlayingCard(Suit.DIAMONDS, Rank.KING)
        INDIAN_RUMMY -> PlayingCard(Suit.DIAMONDS, Rank.THREE) to PlayingCard(Suit.DIAMONDS, Rank.FOUR)
        GIN_RUMMY -> PlayingCard(Suit.HEARTS, Rank.FOUR) to PlayingCard(Suit.HEARTS, Rank.FIVE)
        MARRIAGE_21 -> PlayingCard(Suit.HEARTS, Rank.SIX) to PlayingCard(Suit.HEARTS, Rank.SEVEN)
        SATTE_PE_SATTA -> PlayingCard(Suit.HEARTS, Rank.SEVEN) to PlayingCard(Suit.SPADES, Rank.SEVEN)
        BHABHI -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.CLUBS, Rank.JACK)
        GULAM_CHOR -> PlayingCard(Suit.SPADES, Rank.JACK) to PlayingCard(Suit.HEARTS, Rank.QUEEN)
        OLD_MAID -> PlayingCard(Suit.SPADES, Rank.QUEEN) to PlayingCard(Suit.DIAMONDS, Rank.KING)
        TEEN_PATTI -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.ACE)
        HOLDEM -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.SPADES, Rank.KING)
        BLACKJACK -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.JACK)
        BACCARAT -> PlayingCard(Suit.DIAMONDS, Rank.NINE) to PlayingCard(Suit.CLUBS, Rank.KING)
        VIDEO_POKER -> PlayingCard(Suit.HEARTS, Rank.JACK) to PlayingCard(Suit.DIAMONDS, Rank.JACK)
        HIGH_LOW -> PlayingCard(Suit.SPADES, Rank.KING) to PlayingCard(Suit.CLUBS, Rank.TWO)
        ANDAR_BAHAR -> PlayingCard(Suit.HEARTS, Rank.KING) to PlayingCard(Suit.CLUBS, Rank.KING)
        MANGATHA -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.DIAMONDS, Rank.SEVEN)
        UNO -> PlayingCard(Suit.HEARTS, Rank.FOUR) to PlayingCard(Suit.DIAMONDS, Rank.TWO)
        CRAZY_8S -> PlayingCard(Suit.DIAMONDS, Rank.EIGHT) to PlayingCard(Suit.CLUBS, Rank.TWO)
        THIRTY_ONE -> PlayingCard(Suit.HEARTS, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.TEN)
        SPADES -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.SPADES, Rank.TEN)
        CALL_BREAK -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.DIAMONDS, Rank.KING)
        HEARTS -> PlayingCard(Suit.SPADES, Rank.QUEEN) to PlayingCard(Suit.HEARTS, Rank.THREE)
        EUCHRE -> PlayingCard(Suit.SPADES, Rank.JACK) to PlayingCard(Suit.CLUBS, Rank.JACK)
        SOLITAIRE -> PlayingCard(Suit.HEARTS, Rank.KING) to PlayingCard(Suit.SPADES, Rank.QUEEN)
        SPIDER -> PlayingCard(Suit.SPADES, Rank.KING) to PlayingCard(Suit.SPADES, Rank.QUEEN)
        FREECELL -> PlayingCard(Suit.HEARTS, Rank.ACE) to PlayingCard(Suit.CLUBS, Rank.TWO)
        PYRAMID -> PlayingCard(Suit.DIAMONDS, Rank.TEN) to PlayingCard(Suit.CLUBS, Rank.THREE)
        TRIPEAKS -> PlayingCard(Suit.SPADES, Rank.THREE) to PlayingCard(Suit.HEARTS, Rank.FOUR)
        GOLF -> PlayingCard(Suit.CLUBS, Rank.FIVE) to PlayingCard(Suit.DIAMONDS, Rank.SIX)
        MEMORY -> PlayingCard(Suit.HEARTS, Rank.NINE) to PlayingCard(Suit.DIAMONDS, Rank.NINE)
        BLUFF -> PlayingCard(Suit.DIAMONDS, Rank.QUEEN) to PlayingCard(Suit.CLUBS, Rank.ACE)
        PRESIDENT -> PlayingCard(Suit.SPADES, Rank.TWO) to PlayingCard(Suit.HEARTS, Rank.ACE)
        DONKEY -> PlayingCard(Suit.CLUBS, Rank.QUEEN) to PlayingCard(Suit.HEARTS, Rank.QUEEN)
        SPEED -> PlayingCard(Suit.DIAMONDS, Rank.SIX) to PlayingCard(Suit.CLUBS, Rank.SEVEN)
        WAR -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.KING)
        SLAPJACK -> PlayingCard(Suit.HEARTS, Rank.JACK) to PlayingCard(Suit.SPADES, Rank.JACK)
        GO_FISH -> PlayingCard(Suit.CLUBS, Rank.SEVEN) to PlayingCard(Suit.HEARTS, Rank.SEVEN)
        SNAP -> PlayingCard(Suit.HEARTS, Rank.EIGHT) to PlayingCard(Suit.SPADES, Rank.EIGHT)
        SPOONS -> PlayingCard(Suit.DIAMONDS, Rank.JACK) to PlayingCard(Suit.HEARTS, Rank.JACK)
        CHATAAY -> PlayingCard(Suit.HEARTS, Rank.ACE) to PlayingCard(Suit.SPADES, Rank.ACE)
        KAALI_TEERI -> PlayingCard(Suit.SPADES, Rank.THREE) to PlayingCard(Suit.SPADES, Rank.ACE)
        SEEP -> PlayingCard(Suit.DIAMONDS, Rank.TEN) to PlayingCard(Suit.SPADES, Rank.QUEEN)
        SEVEN_UP_DOWN -> PlayingCard(Suit.HEARTS, Rank.SEVEN) to PlayingCard(Suit.SPADES, Rank.KING)
        PALACE -> PlayingCard(Suit.DIAMONDS, Rank.TEN) to PlayingCard(Suit.SPADES, Rank.TWO)
        BIG_TWO -> PlayingCard(Suit.SPADES, Rank.TWO) to PlayingCard(Suit.DIAMONDS, Rank.THREE)
        YANIV -> PlayingCard(Suit.CLUBS, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.TWO)
        CRIBBAGE -> PlayingCard(Suit.HEARTS, Rank.FIVE) to PlayingCard(Suit.SPADES, Rank.JACK)
        CONTRACT_RUMMY -> PlayingCard(Suit.CLUBS, Rank.NINE) to PlayingCard(Suit.CLUBS, Rank.TEN)
        CANASTA -> PlayingCard(Suit.HEARTS, Rank.TWO) to PlayingCard(Suit.SPADES, Rank.ACE)
        BID_WHIST -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.CLUBS, Rank.TWO)
        MINI_BRIDGE -> PlayingCard(Suit.HEARTS, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.QUEEN)
        THREE_CARD_POKER -> PlayingCard(Suit.SPADES, Rank.QUEEN) to PlayingCard(Suit.SPADES, Rank.KING)
        OMAHA -> PlayingCard(Suit.DIAMONDS, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.ACE)
        THOSO -> PlayingCard(Suit.SPADES, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.FIVE)
        CHATAI_GRID -> PlayingCard(Suit.HEARTS, Rank.ACE) to PlayingCard(Suit.HEARTS, Rank.KING)
    }

    fun allowedSeatCounts(): List<Int> = when (this) {
        CHOKDI -> listOf(4, 6, 8)
        MINDI, FIFTY_SIX -> listOf(4, 6)
        SEEP -> listOf(2, 4)
        else -> (minPlayers..maxPlayers).toList()
    }

    fun effectivePlayers(requested: Int?): Int {
        if (requested == null) return defaultPlayers
        val allowed = allowedSeatCounts()
        return if (requested in allowed) requested
        else allowed.minByOrNull { kotlin.math.abs(it - requested) } ?: requested.coerceIn(minPlayers, maxPlayers)
    }

    fun isLandscapeOnly(requested: Int?): Boolean =
        effectivePlayers(requested) > 2

    fun effectiveTier(requested: Int?): SeatTier {
        val count = effectivePlayers(requested)
        return when {
            count <= 2 -> SeatTier.SOLO_2P
            count <= 4 -> SeatTier.TABLE_3_4P
            else -> SeatTier.PARTY_5_PLUS
        }
    }

    fun orientationTag(requested: Int?): String {
        val count = effectivePlayers(requested)
        return when {
            count == 1 -> "Portrait · Solo"
            count == 2 -> "Portrait · 2P"
            count <= 4 -> "Landscape · ${count}P"
            else -> "Landscape · ${count}P Table"
        }
    }

    fun originLabel(): String = GameRuleCatalog.originFor(this)
    fun ruleInfo(): GameRuleInfo = GameRuleCatalog.forMode(this)
}

object CardArrangeEngine {
    private val alternatingSuitOrder = mapOf(
        Suit.SPADES to 0,
        Suit.HEARTS to 1,
        Suit.CLUBS to 2,
        Suit.DIAMONDS to 3
    )

    private fun trickRankWeight(card: PlayingCard, mode: GameMode): Int = when (mode) {
        GameMode.TWENTY_EIGHT, GameMode.TWENTY_NINE, GameMode.FIFTY_SIX -> when (card.rank) {
            Rank.JACK -> 20
            Rank.NINE -> 19
            Rank.ACE -> 18
            Rank.TEN -> 17
            Rank.KING -> 16
            Rank.QUEEN -> 15
            Rank.EIGHT -> 14
            Rank.SEVEN -> 13
            else -> card.rank.power
        }
        else -> card.rank.power
    }

    fun arrange(
        hand: List<PlayingCard>,
        style: CardArrangeStyle,
        mode: GameMode
    ): Pair<List<PlayingCard>, String> {
        if (hand.size <= 1) return hand to style.bannerNote
        return when (style) {
            CardArrangeStyle.COLOR_WISE -> {
                val sorted = hand.sortedWith(
                    compareBy<PlayingCard> { alternatingSuitOrder[it.suit] ?: 0 }
                        .thenByDescending { trickRankWeight(it, mode) }
                )
                sorted to "${mode.title}: Arranged Color-Wise (♠ ♥ ♣ ♦)"
            }
            CardArrangeStyle.RANK_WISE -> {
                val sorted = hand.sortedWith(
                    compareByDescending<PlayingCard> { trickRankWeight(it, mode) }
                        .thenBy { alternatingSuitOrder[it.suit] ?: 0 }
                )
                sorted to "${mode.title}: Arranged High to Low Rank"
            }
            CardArrangeStyle.SET_WISE -> arrangeSetWise(hand, mode)
            CardArrangeStyle.SEQUENCE_WISE -> arrangeSequenceWise(hand, mode)
        }
    }

    private fun extractSequenceRuns(cards: List<PlayingCard>): Pair<List<PlayingCard>, List<PlayingCard>> {
        val remaining = cards.toMutableList()
        val runCards = mutableListOf<PlayingCard>()
        for (suit in Suit.entries) {
            var searching = true
            while (searching) {
                val ofSuit = remaining
                    .filter { it.suit == suit }
                    .sortedBy { it.rank.power }
                var foundRun = listOf<PlayingCard>()
                var streak = mutableListOf<PlayingCard>()
                for (card in ofSuit) {
                    if (streak.isEmpty()) {
                        streak.add(card)
                    } else if (card.rank.power == streak.last().rank.power + 1) {
                        streak.add(card)
                    } else if (card.rank.power != streak.last().rank.power) {
                        if (streak.size >= 3 && streak.size > foundRun.size) {
                            foundRun = streak.toList()
                        }
                        streak = mutableListOf(card)
                    }
                }
                if (streak.size >= 3 && streak.size > foundRun.size) {
                    foundRun = streak.toList()
                }
                if (foundRun.size >= 3) {
                    runCards.addAll(foundRun)
                    foundRun.forEach { remaining.remove(it) }
                } else {
                    searching = false
                }
            }
        }
        return runCards to remaining
    }

    private fun arrangeSetWise(hand: List<PlayingCard>, mode: GameMode): Pair<List<PlayingCard>, String> {
        // Group matching rank sets (trios / quads first, then pairs), then suit runs, then color-wise
        val byRank = hand.groupBy { it.rank }
        val triosAndQuads = byRank.values
            .filter { it.size >= 3 }
            .sortedByDescending { it.first().rank.power }
            .flatten()
        val afterTrios = hand.toMutableList().apply { removeAll(triosAndQuads) }

        val (runs, leftoversAfterRuns) = extractSequenceRuns(afterTrios)
        val byPairs = leftoversAfterRuns.groupBy { it.rank }
        val pairs = byPairs.values
            .filter { it.size == 2 }
            .sortedByDescending { it.first().rank.power }
            .flatten()
        val finalLoose = leftoversAfterRuns
            .filterNot { it in pairs }
            .sortedWith(
                compareBy<PlayingCard> { alternatingSuitOrder[it.suit] ?: 0 }
                    .thenBy { it.rank.power }
            )

        val setCount = byRank.values.count { it.size >= 3 }
        val pairCount = byPairs.values.count { it.size == 2 }
        return (triosAndQuads + runs + pairs + finalLoose) to
            "${mode.title}: Arranged Set-Wise ($setCount sets · $pairCount pairs)"
    }

    private fun arrangeSequenceWise(hand: List<PlayingCard>, mode: GameMode): Pair<List<PlayingCard>, String> {
        val (runs, leftovers) = extractSequenceRuns(hand)
        val byRank = leftovers.groupBy { it.rank }
        val sets = byRank.values
            .filter { it.size >= 3 }
            .sortedByDescending { it.first().rank.power }
            .flatten()
        val pairs = byRank.values
            .filter { it.size == 2 }
            .sortedByDescending { it.first().rank.power }
            .flatten()
        val loose = leftovers
            .filterNot { it in sets || it in pairs }
            .sortedWith(
                compareBy<PlayingCard> { alternatingSuitOrder[it.suit] ?: 0 }
                    .thenBy { it.rank.power }
            )
        return (runs + sets + pairs + loose) to "${mode.title}: Arranged Sequence & Color-Wise"
    }
}

data class GameRuleInfo(
    val origin: String,
    val goal: String,
    val deckAndScoring: String,
    val rules: List<String>,
    val touchHint: String
)

object GameRuleCatalog {
    fun originFor(mode: GameMode): String = when (mode) {
        GameMode.SOLITAIRE -> "Baltic & Europe (18th Century) · Classic Single-Player Patience"
        GameMode.CALL_BREAK -> "Nepal & North India · 4-Player Spades-Trump Trick Game"
        GameMode.SPADES -> "United States (1930s) · 4-Player Partnership Whist"
        GameMode.HEARTS -> "United States & Europe (Reversis) · Evasion Trick Game"
        GameMode.CRAZY_8S -> "United States (1930s Switch Family) · Shedding Classic"
        GameMode.BLACKJACK -> "France (Vingt-et-Un, 1700s) · Classic Casino 21"
        GameMode.KACHUFUL -> "Gujarat, India · Rotating-Trump Exact-Bid Trick Game"
        GameMode.MINDI -> "Gujarat & Western India · 4P / 6P Team Trick Game"
        GameMode.TEEN_DO_PAANCH -> "India & Pakistan · 30-Card 3-Player Trick Game"
        GameMode.COURT_PIECE -> "India, Pakistan & Iran (Hokm) · 4P Partnership"
        GameMode.TWENTY_NINE -> "North India & South Asia (Jass Family) · 4P Bidding"
        GameMode.TEEN_PATTI -> "India (Three-Card Brag Adaptation) · 3-Card Betting"
        GameMode.INDIAN_RUMMY -> "India (Paplu Adaptation) · 13-Card Meld Game"
        GameMode.SATTE_PE_SATTA -> "India (Badam Satti / Fan Tan Family) · Suit Chain"
        GameMode.BHABHI -> "Punjab & North India · Get-Away Shedding Classic"
        GameMode.BLUFF -> "Europe & India (I Doubt It / Cheat) · Deception"
        GameMode.ANDAR_BAHAR -> "Karnataka & Bengaluru, India (Katti) · 50/50 Cut Betting"
        GameMode.SPIDER -> "United States (1949) · Two-Deck Sequence Solitaire"
        GameMode.FREECELL -> "United States (Paul Alfille, 1978) · Open-Tableau Solitaire"
        GameMode.PYRAMID -> "Europe & America (Tut's Tomb) · Pair-to-13 Patience"
        GameMode.HOLDEM -> "Robstown, Texas, USA (Early 1900s) · Community Poker"
        GameMode.BACCARAT -> "Italy & France (15th Century Baccara) · Punto Banco"
        GameMode.VIDEO_POKER -> "United States (1970s Arcade Draw Poker) · 5-Card Draw"
        GameMode.GIN_RUMMY -> "New York, USA (Elwood Baker, 1909) · 2-Player Rummy"
        GameMode.PRESIDENT -> "Japan (Daifugo / Daihinmin) · Climbing Hierarchy"
        GameMode.EUCHRE -> "Alsace, Germany & Midwest USA · 24-Card Partnership"
        GameMode.DONKEY -> "India & South Asia (Gadha) · 4-of-a-Kind Race"
        GameMode.SPEED -> "United States & Scandinavia (Spit) · Real-Time Shedding"
        GameMode.WAR -> "Europe & North America (Bataille) · 2-Player Rank Duel"
        GameMode.SLAPJACK -> "United States & United Kingdom · Reflex Matching"
        GameMode.UNO -> "Classic Color/Number Shedding · Call Last Card at 1!"
        GameMode.TRIPEAKS -> "United States (Robert Hogue, 1989) · Peak Patience"
        GameMode.GO_FISH -> "United States & Britain · Classic Book-Collecting"
        GameMode.OLD_MAID -> "Europe (Vieux Garçon / Schwarzer Peter) · Pair Matching"
        GameMode.SNAP -> "Britain & Ireland (19th Century) · Fast Reflex Matching"
        GameMode.THIRTY_ONE -> "France (Trente-et-Un / Scat) · Suit-Total Knock"
        GameMode.GOLF -> "Britain & United States · 7-Column ±1 Patience"
        GameMode.MEMORY -> "Japan & Europe (Shinkei-suijaku) · Pair Recall"
        GameMode.HIGH_LOW -> "United States & UK (Acey-Deucey) · Streak Prediction"
        GameMode.SPOONS -> "United States & UK (Pig Family) · Group Reflex"
        GameMode.SAAT_AATH -> "North & West India · 30-Card 2-Player Duel"
        GameMode.TWENTY_EIGHT -> "Kerala & South India · 4-Player Partnership Bidding"
        GameMode.FIFTY_SIX -> "Kerala & South India · Double-Deck 4–6P Bidding"
        GameMode.HAZARI -> "Bengal & East India · 4-Player 13-Card Arrangement"
        GameMode.GULAM_CHOR -> "India (Gulam Chor Family) · 3–6P Pair Shedding"
        GameMode.MARRIAGE_21 -> "North India & Nepal · 21-Card Tiplu / Maal Rummy"
        GameMode.MANGATHA -> "Tamil Nadu & South India (Ullae-Veliae) · Cut Betting"
        GameMode.CHOKDI -> "Gujarat, India · 4 / 6 / 8P Even-Team Trick-Taking"
        GameMode.CHATAAY -> "Gujarat & Western India · Traditional 4-Card Mat Combo"
        GameMode.KAALI_TEERI -> "Gujarat & Western India · 4–6P Secret-Partner Bidding (3♠)"
        GameMode.SEEP -> "Punjab & North India · 2P / 4P Fishing & House Capture"
        GameMode.SEVEN_UP_DOWN -> "India · Classic Party & Casino Card Flip"
        GameMode.PALACE -> "Scandinavia & Backpackers · 3-Layer Shedding Classic"
        GameMode.BIG_TWO -> "Cantonese China & Philippines · 4P Poker-Combo Climber"
        GameMode.YANIV -> "Israel & Nepal Trail · Low-Point Hand Shedding (Assaf)"
        GameMode.CRIBBAGE -> "England (1600s) · 2-Player 121-Pegboard Classic"
        GameMode.CONTRACT_RUMMY -> "USA & Europe · 3-Round Shanghai Contract Rummy"
        GameMode.CANASTA -> "Montevideo, Uruguay (1939) · 2-Deck Partnership Melder"
        GameMode.BID_WHIST -> "United States · 4P Kitty + Uptown / Downtown Whist"
        GameMode.MINI_BRIDGE -> "World Bridge Federation · 4P Contract + Visible Dummy"
        GameMode.THREE_CARD_POKER -> "Casino Table Classic · Head-to-Head 3-Card Brag/Poker"
        GameMode.OMAHA -> "Las Vegas & Poker Rooms · Strict 2 Hole + 3 Board Omaha"
        GameMode.THOSO -> "Gujarat, India · 2-Phase Open-Stack Chain → Hidden Bhabhi"
        GameMode.CHATAI_GRID -> "India · Shared 8×8 Teen Patti Chatai Board (Multi-Combo)"
    }

    fun forMode(mode: GameMode): GameRuleInfo = when (mode) {
        GameMode.SAAT_AATH -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Win 8 tricks when leading (or 7 defending) using a 30-card stripped deck.",
            deckAndScoring = "30 cards (8–A in all 4 suits + 7♠ & 7♥), 15 cards each.",
            rules = listOf(
                "Inspect your opening 5 cards and choose Hukam (Trump) suit.",
                "Follow led suit whenever held; highest Trump or led suit takes the trick.",
                "Reach 8+ tricks as leader to score the win."
            ),
            touchHint = "Tap or slide a highlighted legal card upward to play; hold any card for trump rules."
        )
        GameMode.TWENTY_EIGHT -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Bid 16–24 points with Hidden Trump and hit your partnership target.",
            deckAndScoring = "32 cards (7–A) · J=3, 9=2, A=1, 10=1 (28 total points).",
            rules = listOf(
                "You & North partner face West & East across 8 tricks.",
                "Hidden Trump stays secret until someone is void in the led suit and cuts.",
                "Card rank order: J > 9 > A > 10 > K > Q > 8 > 7."
            ),
            touchHint = "Tap or slide up a legal card; hold any card to see its 28 point value."
        )
        GameMode.FIFTY_SIX -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Bid 28–42 points with your team across a double 48-card deck.",
            deckAndScoring = "48 cards (9–A × 2 per suit) · J=3, 9=2, A/10=1 (56 total points).",
            rules = listOf(
                "Two copies of 9–A exist per suit; the first played identical card wins ties.",
                "Set your team Bid target and Hukam suit before the opening lead.",
                "Score at least your Bid points in J/9/A/10 tricks to win."
            ),
            touchHint = "Tap or slide up legal cards; hold any card to inspect its 56 point value."
        )
        GameMode.HAZARI -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Arrange 13 cards into 3 + 3 + 3 + 4 groups to sweep showdown rounds toward 1,000 pts.",
            deckAndScoring = "Trio > Color Run > Run > Color > Pair > High Card (10s–As=10 pts, 2–9=5 pts).",
            rules = listOf(
                "Arrange four sub-hands (three 3-card groups + one 4-card finale).",
                "Tap two cards to swap slots before revealing the table comparison.",
                "Winner of each sub-hand collects all card points in that round."
            ),
            touchHint = "Tap two cards to swap slots, then reveal; hold a card to check its points."
        )
        GameMode.GULAM_CHOR -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Pair off all cards and never be the last player holding the lone ♠J Thief.",
            deckAndScoring = "51 cards (Standard 52 minus ♣J) · Matching rank pairs auto-discard.",
            rules = listOf(
                "Duplicate rank pairs clear automatically from everyone's hand.",
                "Draw one face-down card from your neighbor on your turn.",
                "Whichever seat ends holding the lone ♠J is the Gulam Chor."
            ),
            touchHint = "Tap a neighbor's face-down card to draw it; hold cards to inspect your hand."
        )
        GameMode.MARRIAGE_21 -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Build 3 Pure Sequences or Tunnella triplets and Declare your 21-card hand.",
            deckAndScoring = "Double deck · Tiplu (3 Maal), Poplu (+1, 2 Maal), Jhiplu (-1, 2 Maal), Alter (1 Maal).",
            rules = listOf(
                "Draw 1 card from Stock or Open Discard, then discard 1 unwanted card.",
                "Form 3 Pure Sequences / Tunnella first to unlock Tiplu wildcards and Declare.",
                "Collect Maal cards for bonus showdown points."
            ),
            touchHint = "Tap Stock/Discard to draw, slide up a card to discard, hold to inspect Maal."
        )
        GameMode.MANGATHA -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Pick your Rank and Ullae (Inside) or Veliae (Outside) before the alternating deal hits.",
            deckAndScoring = "Single 52-card deck dealt alternating between Ullae & Veliae spots.",
            rules = listOf(
                "Choose any target rank (2–A) and bet on Ullae or Veliae.",
                "Deal alternating cards onto Inside & Outside piles.",
                "Whichever side matches your chosen rank first wins the round."
            ),
            touchHint = "Tap Deal Next or slide cards to advance the Mangatha cut."
        )
        GameMode.CHOKDI -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Win the majority of tricks, take the first 7 straight for Satyu, or sweep all tricks for Baavanyu!",
            deckAndScoring = "4P: 1 deck (13) · 6P: 2 decks minus two 2s (17) · 8P: 2 decks (13). Satyu = first 7 straight · Baavanyu = all-tricks sweep.",
            rules = listOf(
                "Hide Mode: First 5 cards stay face-down—pick 1 blindly. When void, revealing is optional: keep emptying other suits onto your partner's winning cards!",
                "First-Void Permission: Only the first player in the game to run out of a color has permission to reveal the hidden Hukam (Cut Mode: first void sets Hukam).",
                "Satyu (7–0) = first 7 tricks consecutively; Baavanyu = sweeping all 13/17 tricks! No 10-card collection rule.",
                "In 6P & 8P double-deck play, when two identical cards tie for best, the second card played wins."
            ),
            touchHint = "Toggle Hide or Cut at the table; tap or slide up legal cards to play."
        )
        GameMode.KACHUFUL -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Bid your exact trick count across rotating Gujarati rounds (Spades → Diamonds → Clubs → Hearts → NT).",
            deckAndScoring = "Exact bid awards 10 + bid points; missing scores 0.",
            rules = listOf(
                "Predict your exact tricks before each round begins.",
                "Follow led suit whenever held; active round Trump beats side suits.",
                "Highest cumulative score across rounds wins."
            ),
            touchHint = "Tap or slide up a legal card to play; hold any card to verify Trump."
        )
        GameMode.MINDI -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Capture the majority of 10s (Dehla) with your alternating-seat team using Hide or Cut Hukam!",
            deckAndScoring = "4P: 1 deck (52, 4 Tens) · 6P: 2 decks minus two 2s (102, 17 each, 8 Tens · 2nd identical big).",
            rules = listOf(
                "Hide Mode: First 5 cards stay face-down—pick 1 blindly. When void, you may keep Hukam hidden and empty other colors onto your partner's winning cards!",
                "First-Void Permission: Only the first player in the game to go void holds permission to reveal the hidden Hukam (Cut Mode: first void sets Hukam).",
                "4P team with 3+ Tens wins (6P needs 5+ Tens); sweeping all Tens is a Mindi Kot!"
            ),
            touchHint = "Toggle Hide or Cut at the table; tap or slide up a legal card to play."
        )
        GameMode.TEEN_DO_PAANCH -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Hit your 5-trick target in a 30-card 3-player battle.",
            deckAndScoring = "30 cards (8–A + 7♠ & 7♥) · Targets 5, 3, and 2 tricks.",
            rules = listOf(
                "Pick Hukam trump suit and aim for 5+ tricks out of 10.",
                "Must follow led suit; Hukam trumps beat side suits.",
                "Surpassing your 5-trick target wins the deal."
            ),
            touchHint = "Tap or slide up highlighted legal cards."
        )
        GameMode.TEEN_PATTI -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Hold the best 3-card hand at Showdown or bluff rivals into packing.",
            deckAndScoring = "Trail > Pure Seq > Seq > Color > Pair > High Card · Classic, Muflis, AK47, Hukam.",
            rules = listOf(
                "Play Blind at half Chaal or tap See Cards to reveal your 3-card hand.",
                "Bet Chaal, Pack, or call Showdown when ready.",
                "Switch variations between Classic, Muflis (low wins), AK47, or Hukam wild."
            ),
            touchHint = "Tap cards to peek; hold revealed cards to inspect Teen Patti rank."
        )
        GameMode.TWENTY_NINE -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Capture J (3), 9 (2), A (1), and 10 (1) points to meet your partnership bid.",
            deckAndScoring = "32 cards (7–A) · 28 card points + 1 last trick = 29.",
            rules = listOf(
                "Set your team Bid target (16–22) and choose Trump.",
                "Jacks and Nines outrank Aces and Tens.",
                "Reach your bid total with your North partner to win."
            ),
            touchHint = "Tap or slide up legal cards; hold any card for exact 29 points."
        )
        GameMode.ANDAR_BAHAR -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Pick Andar (Inside) or Bahar (Outside) to match the Middle Joker rank first.",
            deckAndScoring = "Single 52-card deck · 1:1 payout on matching side.",
            rules = listOf(
                "A Middle Joker card sets the target rank.",
                "Stake chips on Andar or Bahar, then deal alternating cards.",
                "First side receiving a matching rank wins."
            ),
            touchHint = "Tap Andar or Bahar and Deal; hold the Middle Joker to check rank."
        )
        GameMode.BHABHI -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Empty your hand safely—never be the last player left holding cards (the Bhabhi)!",
            deckAndScoring = "Single 52-card deck · Ace of Spades (♠A) leads Trick 1. Void Thulla gives trick leader the pile.",
            rules = listOf(
                "Holder of ♠A leads the very first trick automatically.",
                "Follow the led suit; if void, throw any off-suit card (Thulla) to force the highest led card to pick up the pile.",
                "Players who clear all cards wait safely (#1 Safe) while remaining seats play down to the final Bhabhi."
            ),
            touchHint = "Tap or slide up highlighted legal cards; wait or Fast-Forward if you finish 1st."
        )
        GameMode.CHATAAY -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Pair 1–2 Hand cards with 1–2 open Chataay Mat cards to build Teen Patti / Rummy combos for highest points!",
            deckAndScoring = "Trail/Trio (+100) > Pure Sequence (+60) > Sequence (+40) > Color (+20) > Pair (+10).",
            rules = listOf(
                "4 cards are dealt to each player plus 4 open cards on the central Chataay mat.",
                "On your turn, select 1–2 Hand cards + 1–2 Mat cards forming a Pair, Color, Sequence, Pure Sequence, or Trail.",
                "After claiming, both your Hand and the Mat refill from stock up to 4 cards—or Refresh Mat & Pass if stuck."
            ),
            touchHint = "Tap cards in your Hand and on the Mat, then tap Claim Combo!"
        )
        GameMode.KAALI_TEERI -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Bid 140–250 points, pick Trump & call a secret Partner card, and capture your bid points!",
            deckAndScoring = "3♠ (Kaali Teeri) = 30 pts · Aces & 10s = 10 pts · 5s = 5 pts (250 total).",
            rules = listOf(
                "Bidder chooses Trump and calls 1 Partner card (secret until played in a trick).",
                "5P drops 2♣/2♦ (50 cards, 10 each); 6P drops all 2s (48 cards, 8 each).",
                "Follow led suit whenever held; Trump beats side suits."
            ),
            touchHint = "Lock Bid, Trump & Partner, then tap or slide up legal trick cards."
        )
        GameMode.SEEP -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Capture matching ranks or sum-combos, build Houses (9–12), and sweep the floor (+50)!",
            deckAndScoring = "100 pts: Spades = face value, 10♦ = 6, Aces = 1, Clearing floor = +50 Seep Sweep.",
            rules = listOf(
                "Match floor card rank or combine floor cards whose values sum to your played card.",
                "Build a permanent House (9–12) if you hold that total card in hand.",
                "Play in 2P Portrait or 4P Landscape Partnership."
            ),
            touchHint = "Tap a hand card, tap floor target(s), then tap Capture, Build House, or Throw."
        )
        GameMode.SEVEN_UP_DOWN -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Call 7 Down (<7), Lucky 7 (=7 for 4x!), or 7 Up (>7) before each card flip.",
            deckAndScoring = "A=1..K=13 · 7 Down & 7 Up pay 1:1 · Lucky 7 pays 3:1 (4x return)!",
            rules = listOf(
                "Select your chip stake (25 / 50 / 100 / 250).",
                "Tap 7 Down (A–6), Lucky 7 (=7), or 7 Up (8–K) to flip immediately.",
                "Track consecutive win streaks across the deck."
            ),
            touchHint = "Tap Stake and call 7 Down, Lucky 7, or 7 Up."
        )
        GameMode.PALACE -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Clear your Hand, open Armor cards, and blind bottom cards first!",
            deckAndScoring = "2 resets pile · 7 caps next ≤7 · 8 skips next · 10 burns pile & grants extra turn.",
            rules = listOf(
                "Play a card ≥ top pile rank (or multiples of the same rank).",
                "Draw back up to 3 cards while Stock remains.",
                "Unlock Face-Up Armor once Hand & Stock empty, then flip Blind cards!"
            ),
            touchHint = "Tap playable Hand/Armor/Blind cards or Pick Up Pile when blocked."
        )
        GameMode.BIG_TWO -> GameRuleInfo(
            origin = originFor(mode),
            goal = "First seat to empty all 13 cards with Singles, Pairs, Triples, or 5-Card Poker combos wins!",
            deckAndScoring = "Rank 2 > A > K > … > 3 · Suit tie-break ♠ > ♥ > ♣ > ♦ · 3♦ leads Trick 1.",
            rules = listOf(
                "Beat the active center play with same size & higher value/tier.",
                "5-card hierarchy: Straight < Flush < Full House < Quads+1 < Straight Flush.",
                "If all rivals Pass, winner takes control and leads any combo."
            ),
            touchHint = "Tap 1–5 cards in your hand, then tap Play Combo or Pass."
        )
        GameMode.YANIV -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Shed cards down to total ≤ 7 and call Yaniv before a rival hits Assaf!",
            deckAndScoring = "A=1, 2–10=face, J/Q/K=10 · Calling Yaniv when rival has ≤ loses by Assaf!",
            rules = listOf(
                "Discard Single, matching-rank Set, or 3+ same-suit Sequence.",
                "Draw 1 card from Stock or the rival's previous top discard.",
                "Call Yaniv anytime your hand value reaches ≤ 7!"
            ),
            touchHint = "Tap card(s) to discard, then tap Stock or Prev Discard (or Call Yaniv!)."
        )
        GameMode.CRIBBAGE -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Out-peg your opponent across Pegging (≤31) and Showdowns to hit 121 points first!",
            deckAndScoring = "15 (+2), 31 (+2), Pair (+2), Trips (+6), Run (+3/+4), Go (+1) + Hand & Crib Showdown.",
            rules = listOf(
                "Send 2 cards from 6 dealt to the alternating Crib before cutting Starter.",
                "Alternate pegging cards ≤ 31 to score 15s, 31s, Pairs, Runs, and Go.",
                "Score 15s, Pairs, Runs, Flush & Nobs at Showdown."
            ),
            touchHint = "Tap 2 cards for Crib, then tap cards ≤ 31 during Pegging."
        )
        GameMode.CONTRACT_RUMMY -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Fulfill Shanghai Contract Rounds 1–3 (Sets & Runs) with the lowest cumulative deadwood!",
            deckAndScoring = "R1: 2 Sets (3+) · R2: 1 Set + 1 Run (4+) · R3: 2 Runs (4+).",
            rules = listOf(
                "Draw 1 from Stock or Open Discard on your turn.",
                "Lay down Contract melds or tap existing table melds to Lay Off matching cards.",
                "Discard 1 card to end your turn; going out ends the round."
            ),
            touchHint = "Tap Stock/Discard to draw, select cards to Meld/Lay Off, then Discard 1."
        )
        GameMode.CANASTA -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Partner up with North to meld matching ranks into 7-card Canastas!",
            deckAndScoring = "2 decks (104 cards), 2s Wild · Natural Canasta (+500), Mixed (+300).",
            rules = listOf(
                "Draw from Stock or take the entire Discard Pile.",
                "Meld 3+ matching ranks (with up to 3 wild 2s) or extend team melds to 7+.",
                "Highest team points win!"
            ),
            touchHint = "Tap Stock/Pile, select cards to Meld or extend, then Discard 1."
        )
        GameMode.BID_WHIST -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Win the contract bid, swap the 4-card Kitty, and win 6 + Bid tricks!",
            deckAndScoring = "12 cards each + 4 Kitty · Uptown (Ace High), Downtown (Low ranks), or No-Trump.",
            rules = listOf(
                "Set Bid (1–6 above 6), Trump Suit, and Uptown / Downtown / No-Trump.",
                "Pick up the 4 Kitty cards to make 16 and bury 4 discards back to 12.",
                "Follow led suit whenever held."
            ),
            touchHint = "Lock Bid & Kitty discards, then tap or slide up legal trick cards."
        )
        GameMode.MINI_BRIDGE -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Set your Contract (7–10 tricks) and play both South & North's open Dummy hand!",
            deckAndScoring = "52 cards (13 each) · Make 6 + Contract Bid tricks with Dummy North.",
            rules = listOf(
                "Choose Bid (1–4 over 6) & Trump (or NT) after checking High-Card Points.",
                "West leads opening trick, immediately exposing North's 13-card Dummy face-up.",
                "Control both your hand and Dummy North on their turns!"
            ),
            touchHint = "Tap cards from your Hand (or open North Dummy on North's turn)."
        )
        GameMode.THREE_CARD_POKER -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Stake Ante + Pair Bonus, peek 3 cards, and Play or Fold against Q-high Dealer!",
            deckAndScoring = "Straight Flush > Trips > Straight > Flush > Pair > High Card · Pair Bonus up to 40:1.",
            rules = listOf(
                "Place Ante + optional Pair Bonus, then deal 3 cards.",
                "Play matches Ante to challenge Dealer (Q-high qualifies); Fold surrenders Ante.",
                "Pair Bonus pays on any Pair or better regardless of Dealer."
            ),
            touchHint = "Tap Ante/Pair Bonus, Deal, then Play or Fold."
        )
        GameMode.OMAHA -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Combine EXACTLY 2 of 4 hole cards + EXACTLY 3 of 5 board cards to scoop the pot!",
            deckAndScoring = "Strict 2-Hole + 3-Board evaluator across Pre-Flop, Flop, Turn, and River.",
            rules = listOf(
                "Each seat gets 4 private hole cards.",
                "Bet, Check/Call, or Fold across Flop (3), Turn (1), and River (1).",
                "At Showdown, C(4,2)×C(5,3) = 60 strict 2+3 hands determine the winner!"
            ),
            touchHint = "Tap Check/Call, Bet, or Fold; hold cards to check your 2+3 hand."
        )
        GameMode.THOSO -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Dump cards in Phase 1 (Option 1 or Option 2) so you finish with 0 cards or dominate Phase 2 Bhabhi!",
            deckAndScoring = "1 deck (2–4P) / 2 decks (5–6P) · 0 cards at deck end = 1st Winner; ♠A leads Phase 2!",
            rules = listOf(
                "Phase 1: Draw 1 card. Option 1 stacks +1 (5 on 4, A on K/2, 2 on A). Option 2 stacks ±1 (4 on 3 or 5) + A↔K/2. Never same rank!",
                "If multiple seats match, choose who gets your card, then chain exposed top cards from your own stack.",
                "Phase 2: Stacks turn hidden! 0 cards = 1st Winner; remaining players play Bhabhi from ♠A!"
            ),
            touchHint = "Phase 1: Tap Deck & glowing opponent stack · Phase 2: Tap legal suit card."
        )
        GameMode.CHATAI_GRID -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Build Teen Patti combos on the shared 8×8 Chatai board by expanding outward from the center!",
            deckAndScoring = "1 standard 52-card deck · 2–3P: 2×2 (4 start) · 4P: 2×4 (8 start) · 4-card hands · 64 cells total.",
            rules = listOf(
                "Select 1 card from your 4-card hand and tap any empty slot touching an existing card (rows, columns, or diagonals).",
                "Every 3-card Teen Patti line passing through your placed card scores: Trio 100 · Pure Sequence 60 · Sequence 40 · Color 20 · Double 10.",
                "Multiple combos made by a single card stack together! Use the Sum / Combo ×N toggle at the top to multiply multi-combo turns.",
                "You automatically draw 1 card back up to 4 until the deck empties. Highest score once all 52 cards are placed wins!"
            ),
            touchHint = "Tap 1 of your 4 cards, then tap any glowing adjacent slot on the 8×8 board."
        )
        else -> GameRuleInfo(
            origin = originFor(mode),
            goal = "Outplay ${mode.defaultPlayers - 1} table seat(s) in ${mode.title} (${mode.subtitle}).",
            deckAndScoring = "Orientation locks automatically for 3+ players · ≤2P supports Portrait.",
            rules = listOf(
                "Play legal cards on your turn following ${mode.title} rules (${mode.subtitle}).",
                "Tap highlighted cards or slide them upward onto the felt to play quickly.",
                "Touch and hold any card at the table to inspect suit, trump, or legality."
            ),
            touchHint = "Tap or Slide Up to play · Touch & Hold to inspect card rule."
        )
    }
}

enum class BotDifficulty(val label: String, val noiseAmplitude: Double, val bluffProbability: Double) {
    CASUAL("Casual", 22.0, 0.45),
    TACTICAL("Tactical", 11.0, 0.22),
    GRANDMASTER("Grandmaster", 4.5, 0.12)
}

enum class FeltTheme(val label: String, val hex: Long) {
    EMERALD("Classic Emerald", 0xFF0F5132),
    NAVY("Velvet Navy", 0xFF0A192F),
    SLATE("Charcoal Slate", 0xFF1E293B),
    MAHOGANY("Deep Mahogany", 0xFF3E2723)
}

enum class RoomTheme(
    val label: String,
    val shortLabel: String,
    val tagline: String,
    val roomCenterHex: Long,
    val roomMidHex: Long,
    val roomOuterHex: Long,
    val lampGlowHex: Long,
    val sconceGlowHex: Long,
    val woodTopHex: Long,
    val woodMidHex: Long,
    val woodDeepHex: Long,
    val leatherTopHex: Long,
    val leatherBotHex: Long,
    val metalAccentHex: Long,
    val metalDarkHex: Long,
    val stitchHex: Long
) {
    MAHOGANY_PARLOR(
        label = "Mahogany Parlor",
        shortLabel = "Mahogany",
        tagline = "Amber lamp · Walnut & brass",
        roomCenterHex = 0xFF2B180E,
        roomMidHex = 0xFF140B07,
        roomOuterHex = 0xFF070403,
        lampGlowHex = 0x36FBE3A1,
        sconceGlowHex = 0x20E5A952,
        woodTopHex = 0xFF985A34,
        woodMidHex = 0xFF4D2814,
        woodDeepHex = 0xFF200E06,
        leatherTopHex = 0xFF36231A,
        leatherBotHex = 0xFF120A06,
        metalAccentHex = 0xFFEED27E,
        metalDarkHex = 0xFF8C6B28,
        stitchHex = 0x80EED27E
    ),
    ROYAL_VIP(
        label = "Royal VIP Lounge",
        shortLabel = "Royal VIP",
        tagline = "Champagne glow · Ebony & gold",
        roomCenterHex = 0xFF211C18,
        roomMidHex = 0xFF100E0C,
        roomOuterHex = 0xFF050404,
        lampGlowHex = 0x30FFF1C9,
        sconceGlowHex = 0x1CCFB56A,
        woodTopHex = 0xFF4B433C,
        woodMidHex = 0xFF24201C,
        woodDeepHex = 0xFF0F0D0B,
        leatherTopHex = 0xFF252220,
        leatherBotHex = 0xFF0A0908,
        metalAccentHex = 0xFFF3D785,
        metalDarkHex = 0xFF9B7B2E,
        stitchHex = 0x88F3D785
    ),
    HERITAGE_TEAK(
        label = "Heritage Teak Club",
        shortLabel = "Teak Club",
        tagline = "Lantern warmth · Copper & tan",
        roomCenterHex = 0xFF341E10,
        roomMidHex = 0xFF190E07,
        roomOuterHex = 0xFF090503,
        lampGlowHex = 0x38FFD392,
        sconceGlowHex = 0x24DF8A45,
        woodTopHex = 0xFFB06D3B,
        woodMidHex = 0xFF66361A,
        woodDeepHex = 0xFF2B1408,
        leatherTopHex = 0xFF5A3722,
        leatherBotHex = 0xFF26140A,
        metalAccentHex = 0xFFF1B878,
        metalDarkHex = 0xFF9E5A27,
        stitchHex = 0x8CEBC596
    ),
    MIDNIGHT_SUITE(
        label = "Midnight Velvet",
        shortLabel = "Midnight",
        tagline = "Silver-blue rim · Obsidian & steel",
        roomCenterHex = 0xFF161F30,
        roomMidHex = 0xFF0B101A,
        roomOuterHex = 0xFF04060B,
        lampGlowHex = 0x2CDCEBFF,
        sconceGlowHex = 0x1E6DA4E8,
        woodTopHex = 0xFF425066,
        woodMidHex = 0xFF1F2836,
        woodDeepHex = 0xFF0C1119,
        leatherTopHex = 0xFF1E2633,
        leatherBotHex = 0xFF090D14,
        metalAccentHex = 0xFFD2E0F2,
        metalDarkHex = 0xFF667A96,
        stitchHex = 0x7ABED2EE
    )
}

enum class PortraitTableStyle {
    CLASSIC,
    DEALER_CASINO,
    SPLIT_HOUSE,
    DUEL_1V1,
    SOLO_PATIENCE
}

fun GameMode.portraitTableStyle(): PortraitTableStyle = when (this) {
    GameMode.BLACKJACK,
    GameMode.THREE_CARD_POKER,
    GameMode.BACCARAT,
    GameMode.SEVEN_UP_DOWN,
    GameMode.HIGH_LOW,
    GameMode.VIDEO_POKER -> PortraitTableStyle.DEALER_CASINO

    GameMode.ANDAR_BAHAR,
    GameMode.MANGATHA -> PortraitTableStyle.SPLIT_HOUSE

    GameMode.GIN_RUMMY,
    GameMode.WAR,
    GameMode.SPEED,
    GameMode.SAAT_AATH,
    GameMode.CRIBBAGE -> PortraitTableStyle.DUEL_1V1

    GameMode.SOLITAIRE,
    GameMode.SPIDER,
    GameMode.FREECELL,
    GameMode.PYRAMID,
    GameMode.TRIPEAKS,
    GameMode.GOLF,
    GameMode.MEMORY -> PortraitTableStyle.SOLO_PATIENCE

    else -> PortraitTableStyle.CLASSIC
}

enum class CardBackTheme(val label: String, val hex: Long) {
    EMERALD_FILIGREE("Emerald Filigree", 0xFF0B3B28),
    OBSIDIAN_BAUHAUS("Obsidian Bauhaus", 0xFF1E293B),
    CRIMSON_ARCH("Crimson Arch", 0xFF7F1D1D)
}

object DeckFactory {
    fun standardShuffled(): List<PlayingCard> {
        val cards = Suit.entries.flatMap { suit ->
            Rank.entries.map { rank -> PlayingCard(suit, rank) }
        }
        return cards.shuffled()
    }

    fun spiderDeck(suitCount: Int): List<PlayingCard> {
        val suits = when (suitCount) {
            1 -> listOf(Suit.SPADES)
            4 -> listOf(Suit.SPADES, Suit.HEARTS, Suit.DIAMONDS, Suit.CLUBS)
            else -> listOf(Suit.SPADES, Suit.HEARTS)
        }
        val copiesPerSuit = 8 / suits.size
        return buildList(104) {
            suits.forEach { s ->
                repeat(copiesPerSuit) {
                    Rank.entries.forEach { r -> add(PlayingCard(s, r)) }
                }
            }
        }.shuffled()
    }

    fun deckForMode(mode: GameMode, players: Int = mode.defaultPlayers): List<PlayingCard> = when (mode) {
        GameMode.CHOKDI, GameMode.MINDI -> {
            if (players <= 4) {
                standardShuffled()
            } else {
                val single = Suit.entries.flatMap { s -> Rank.entries.map { r -> PlayingCard(s, r) } }
                val twoDecks = (single + single).toMutableList()
                if (players == 6) {
                    // Remove any two 2s (2♣ and 2♦) -> 102 cards = 17 cards each
                    val idxClub2 = twoDecks.indexOfFirst { it.suit == Suit.CLUBS && it.rank == Rank.TWO }
                    if (idxClub2 >= 0) twoDecks.removeAt(idxClub2)
                    val idxDia2 = twoDecks.indexOfFirst { it.suit == Suit.DIAMONDS && it.rank == Rank.TWO }
                    if (idxDia2 >= 0) twoDecks.removeAt(idxDia2)
                }
                twoDecks.shuffled()
            }
        }
        GameMode.TEEN_DO_PAANCH, GameMode.SAAT_AATH -> {
            val highRanks = listOf(Rank.EIGHT, Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE)
            val base = Suit.entries.flatMap { s -> highRanks.map { r -> PlayingCard(s, r) } }
            (base + PlayingCard(Suit.SPADES, Rank.SEVEN) + PlayingCard(Suit.HEARTS, Rank.SEVEN)).shuffled()
        }
        GameMode.TWENTY_NINE, GameMode.TWENTY_EIGHT -> {
            val ranks = listOf(Rank.SEVEN, Rank.EIGHT, Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE)
            Suit.entries.flatMap { s -> ranks.map { r -> PlayingCard(s, r) } }.shuffled()
        }
        GameMode.FIFTY_SIX -> {
            val ranks = listOf(Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE)
            val single = Suit.entries.flatMap { s -> ranks.map { r -> PlayingCard(s, r) } }
            (single + single).shuffled()
        }
        GameMode.KAALI_TEERI -> {
            val all = Suit.entries.flatMap { s -> Rank.entries.map { r -> PlayingCard(s, r) } }
            when (players) {
                5 -> all.filterNot { it.rank == Rank.TWO && (it.suit == Suit.CLUBS || it.suit == Suit.DIAMONDS) }.shuffled()
                6 -> all.filterNot { it.rank == Rank.TWO }.shuffled()
                else -> all.shuffled()
            }
        }
        GameMode.EUCHRE -> {
            val ranks = listOf(Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE)
            Suit.entries.flatMap { s -> ranks.map { r -> PlayingCard(s, r) } }.shuffled()
        }
        GameMode.GULAM_CHOR -> {
            Suit.entries.flatMap { s -> Rank.entries.map { r -> PlayingCard(s, r) } }
                .filterNot { it.suit == Suit.CLUBS && it.rank == Rank.JACK }
                .shuffled()
        }
        GameMode.OLD_MAID -> {
            Suit.entries.flatMap { s -> Rank.entries.map { r -> PlayingCard(s, r) } }
                .filterNot { it.suit == Suit.CLUBS && it.rank == Rank.QUEEN }
                .shuffled()
        }
        GameMode.DONKEY -> {
            val ranks = listOf(Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE).take(players.coerceIn(3, 4))
            Suit.entries.flatMap { s -> ranks.map { r -> PlayingCard(s, r) } }.shuffled()
        }
        GameMode.SPIDER -> spiderDeck(2)
        GameMode.INDIAN_RUMMY -> {
            if (players <= 2) standardShuffled() else (standardShuffled() + standardShuffled()).shuffled()
        }
        GameMode.MARRIAGE_21 -> {
            val threeDecks = if (players >= 4) standardShuffled() + standardShuffled() + standardShuffled()
            else standardShuffled() + standardShuffled()
            threeDecks.shuffled()
        }
        GameMode.CONTRACT_RUMMY, GameMode.CANASTA -> {
            (standardShuffled() + standardShuffled()).shuffled()
        }
        GameMode.THOSO -> {
            if (players <= 4) standardShuffled() else (standardShuffled() + standardShuffled()).shuffled()
        }
        else -> standardShuffled()
    }
}

data class ChataayComboEval(
    val valid: Boolean,
    val label: String,
    val points: Int
)

object ChataayEngine {
    fun evaluate(handCards: List<PlayingCard>, matCards: List<PlayingCard>): ChataayComboEval {
        if (handCards.isEmpty() || handCards.size > 2 || matCards.isEmpty() || matCards.size > 2) {
            return ChataayComboEval(false, "Pick 1–2 Hand + 1–2 Mat", 0)
        }
        val all = handCards + matCards
        if (all.size == 2) {
            return if (all[0].rank == all[1].rank) {
                ChataayComboEval(true, "Pair (${all[0].rank.label})", 10)
            } else {
                ChataayComboEval(false, "2 cards must form a Pair", 0)
            }
        }
        if (all.size == 3) {
            val ranks = all.map { it.rank.power }.sorted()
            if (all.all { it.rank == all[0].rank }) {
                return ChataayComboEval(true, "Trail / Trio (${all[0].rank.label})", 100)
            }
            val sameSuit = all.all { it.suit == all[0].suit }
            val isStraight =
                (ranks[0] + 1 == ranks[1] && ranks[1] + 1 == ranks[2]) ||
                (ranks[0] == 2 && ranks[1] == 3 && ranks[2] == 14)
            if (isStraight && sameSuit) return ChataayComboEval(true, "Pure Sequence", 60)
            if (isStraight) return ChataayComboEval(true, "Sequence", 40)
            if (sameSuit) return ChataayComboEval(true, "Color (Flush)", 20)
            return ChataayComboEval(false, "Invalid 3-card combo", 0)
        }
        if (all.all { it.rank == all[0].rank }) {
            return ChataayComboEval(true, "Quad Trail (${all[0].rank.label})", 120)
        }
        val twoPairs = all.groupBy { it.rank }.values.let { g -> g.size == 2 && g.all { it.size == 2 } }
        if (twoPairs) return ChataayComboEval(true, "Double Pair", 25)
        val ranks = all.map { it.rank.power }.sorted()
        val sameSuit = all.all { it.suit == all[0].suit }
        val isStraight4 =
            (ranks[0] + 1 == ranks[1] && ranks[1] + 1 == ranks[2] && ranks[2] + 1 == ranks[3]) ||
            (ranks[0] == 2 && ranks[1] == 3 && ranks[2] == 4 && ranks[3] == 14)
        if (isStraight4 && sameSuit) return ChataayComboEval(true, "4-Card Pure Sequence", 80)
        if (isStraight4) return ChataayComboEval(true, "4-Card Sequence", 50)
        if (sameSuit) return ChataayComboEval(true, "4-Card Color", 25)
        return ChataayComboEval(false, "Invalid 4-card combo", 0)
    }

    fun findBestMove(
        hand: List<PlayingCard>,
        mat: List<PlayingCard>
    ): Triple<List<PlayingCard>, List<PlayingCard>, ChataayComboEval>? {
        val handSubsets = mutableListOf<List<PlayingCard>>()
        val matSubsets = mutableListOf<List<PlayingCard>>()
        for (i in hand.indices) {
            handSubsets.add(listOf(hand[i]))
            for (j in i + 1 until hand.size) {
                handSubsets.add(listOf(hand[i], hand[j]))
            }
        }
        for (i in mat.indices) {
            matSubsets.add(listOf(mat[i]))
            for (j in i + 1 until mat.size) {
                matSubsets.add(listOf(mat[i], mat[j]))
            }
        }
        var best: Triple<List<PlayingCard>, List<PlayingCard>, ChataayComboEval>? = null
        for (hs in handSubsets) {
            for (ms in matSubsets) {
                val ev = evaluate(hs, ms)
                if (ev.valid && (best == null || ev.points > best.third.points)) {
                    best = Triple(hs, ms, ev)
                }
            }
        }
        return best
    }
}

