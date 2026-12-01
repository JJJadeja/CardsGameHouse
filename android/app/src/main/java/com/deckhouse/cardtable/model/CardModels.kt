package com.deckhouse.cardtable.model

enum class Suit(val symbol: String, val label: String, val isRed: Boolean) {
    SPADES("♠", "Spades", false),
    HEARTS("♥", "Hearts", true),
    CLUBS("♣", "Clubs", false),
    DIAMONDS("♦", "Diamonds", true)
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
    CARD_KID("Card Kid", "Clubhouse Pro", 0xFFEED27E, "Deal me in!", "Hmm... my move!", "What a hand!", "Whoa, no way!"),
    FELIX("Felix", "Clubhouse Cat", 0xFFF43F5E, "Purr-fectly chill.", "Which paw next...", "Purr-fect scoop!", "Hiss! Watch out!"),
    BYTE("Byte", "Tactical Bot", 0xFF38BDF8, "Systems nominal.", "Calculating odds...", "Optimal play!", "ALERT! Heavy hit!"),
    SQUAWK("Capt. Squawk", "Trickster Parrot", 0xFFF59E0B, "Steady at sea.", "Plotting course...", "Plundered!", "Blimey! Rough!"),
    HOOT("Prof. Hoot", "Grandmaster Owl", 0xFFC9A44C, "Observing table.", "Counting trumps...", "Textbook win!", "My spectacles!")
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

enum class GameMode(
    val title: String,
    val subtitle: String,
    val minPlayers: Int,
    val maxPlayers: Int,
    val defaultPlayers: Int,
    val seatTier: SeatTier
) {
    KACHUFUL("Kachuful", "3–4 Players · Judgement", 3, 4, 4, SeatTier.TABLE_3_4P),
    MINDI("Mindi (Dehla Pakad)", "4 / 6 Players · Hide or Cut", 4, 6, 4, SeatTier.TABLE_3_4P),
    TEEN_DO_PAANCH("Teen Do Paanch (3-2-5)", "3 Players · 30 Cards", 3, 3, 3, SeatTier.TABLE_3_4P),
    TEEN_PATTI("Teen Patti", "Classic · Muflis · AK47", 2, 6, 5, SeatTier.PARTY_5_PLUS),
    INDIAN_RUMMY("Indian Rummy", "13 Cards · Cut Joker", 2, 6, 5, SeatTier.PARTY_5_PLUS),
    SATTE_PE_SATTA("Satte Pe Satta", "4–6 Players · Badam Satti", 4, 6, 5, SeatTier.PARTY_5_PLUS),
    BHABHI("Bhabhi (Thulla)", "3–6 Players · Get Away", 3, 6, 5, SeatTier.PARTY_5_PLUS),
    COURT_PIECE("Court Piece (Rang)", "4 Players · First to 7", 4, 4, 4, SeatTier.TABLE_3_4P),
    TWENTY_NINE("29 (Twenty-Nine)", "32 Cards · J=3, 9=2", 4, 4, 4, SeatTier.TABLE_3_4P),
    BLUFF("Bluff (Cheat)", "3–6 Players · Party Lie", 3, 6, 5, SeatTier.PARTY_5_PLUS),
    ANDAR_BAHAR("Andar Bahar", "Katti · Middle Joker", 2, 2, 2, SeatTier.SOLO_2P),
    SPIDER("Spider Solitaire", "Solo · 2-Suit Runs", 1, 1, 1, SeatTier.SOLO_2P),
    FREECELL("FreeCell", "Solo · 4 Open Cells", 1, 1, 1, SeatTier.SOLO_2P),
    PYRAMID("Pyramid Solitaire", "Solo · Pairs to 13", 1, 1, 1, SeatTier.SOLO_2P),
    HOLDEM("Texas Hold'em", "Poker · Flop/Turn/River", 2, 6, 6, SeatTier.PARTY_5_PLUS),
    BACCARAT("Baccarat", "Punto Banco · Natural 9", 2, 2, 2, SeatTier.SOLO_2P),
    VIDEO_POKER("Video Poker", "5-Card Draw · Jacks+", 1, 1, 1, SeatTier.SOLO_2P),
    GIN_RUMMY("Gin Rummy", "10 Cards · Knock & Gin", 2, 2, 2, SeatTier.SOLO_2P),
    PRESIDENT("President (Daifugo)", "3–6 Players · Climb Ranks", 3, 6, 5, SeatTier.PARTY_5_PLUS),
    EUCHRE("Euchre", "24 Cards · Bowers", 4, 4, 4, SeatTier.TABLE_3_4P),
    DONKEY("Donkey (Gadha)", "3–4 Players · 4-of-a-Kind", 3, 4, 4, SeatTier.TABLE_3_4P),
    SPEED("Speed (Spit)", "Real-Time · ±1 Rank", 2, 2, 2, SeatTier.SOLO_2P),
    WAR("War (Battle)", "1v1 · High Card Duel", 2, 2, 2, SeatTier.SOLO_2P),
    SLAPJACK("Slapjack", "Reflex · Slap the Jack", 2, 4, 4, SeatTier.TABLE_3_4P),
    SOLITAIRE("Solitaire", "Solo · Classic", 1, 1, 1, SeatTier.SOLO_2P),
    CALL_BREAK("Call Break", "4 Players · Lakadi", 4, 4, 4, SeatTier.TABLE_3_4P),
    HEARTS("Hearts", "4 Players · Solo/Local", 4, 4, 4, SeatTier.TABLE_3_4P),
    SPADES("Spades", "4 Players · Partner", 4, 4, 4, SeatTier.TABLE_3_4P),
    CRAZY_8S("Crazy 8s", "2–4 Players · Shedding", 2, 4, 4, SeatTier.TABLE_3_4P),
    BLACKJACK("Blackjack 21", "1v1 · Classic 21", 2, 2, 2, SeatTier.SOLO_2P),
    UNO("UNO", "2–6 Players · Colors & Wild +4", 2, 6, 5, SeatTier.PARTY_5_PLUS),
    TRIPEAKS("TriPeaks Solitaire", "Solo · 3-Peak Pyramid", 1, 1, 1, SeatTier.SOLO_2P),
    GO_FISH("Go Fish", "2–4 Players · Collect 4-Books", 2, 4, 4, SeatTier.TABLE_3_4P),
    OLD_MAID("Old Maid", "2–4 Players · Dodge Q♠", 2, 4, 4, SeatTier.TABLE_3_4P),
    SNAP("Snap!", "2–6 Players · Match Center Rank", 2, 6, 5, SeatTier.PARTY_5_PLUS),
    THIRTY_ONE("31 (Scat / Blitz)", "2–4 Players · Build 31 in Suit", 2, 4, 4, SeatTier.TABLE_3_4P),
    GOLF("Golf Solitaire", "Solo · ±1 Rank Columns", 1, 1, 1, SeatTier.SOLO_2P),
    MEMORY("Memory Match", "Solo · Flip & Pair Grid", 1, 1, 1, SeatTier.SOLO_2P),
    HIGH_LOW("High-Low Streak", "Solo · Double or Cash Out", 1, 1, 1, SeatTier.SOLO_2P),
    SPOONS("Spoons", "4–6 Players · 4-of-a-Kind Grab", 4, 6, 5, SeatTier.PARTY_5_PLUS),
    SAAT_AATH("Saat-Aath (7-8)", "2 Players · 30 Cards · Hukam", 2, 2, 2, SeatTier.SOLO_2P),
    TWENTY_EIGHT("28 (Twenty-Eight)", "4 Players · Hidden Trump", 4, 4, 4, SeatTier.TABLE_3_4P),
    FIFTY_SIX("56 (Fifty-Six)", "4–6 Players · Double 48-Deck", 4, 6, 4, SeatTier.TABLE_3_4P),
    HAZARI("Hazari (1000 Pts)", "4 Players · 3+3+3+4 Groups", 4, 4, 4, SeatTier.TABLE_3_4P),
    GULAM_CHOR("Gulam Chor", "3–6 Players · Dodge ♠J Thief", 3, 6, 4, SeatTier.TABLE_3_4P),
    MARRIAGE_21("21-Card Marriage", "2–5 Players · Tiplu & Maal", 2, 5, 4, SeatTier.TABLE_3_4P),
    MANGATHA("Mangatha (Cut & Deal)", "2–6 Players · Ullae & Veliae", 2, 6, 4, SeatTier.TABLE_3_4P),
    CHOKDI("Chokdi", "4 / 6 / 8 Players · Hide or Cut", 4, 8, 4, SeatTier.TABLE_3_4P);

    val isMultiplayer: Boolean get() = maxPlayers > 1

    fun allowedSeatCounts(): List<Int> = when (this) {
        CHOKDI -> listOf(4, 6, 8)
        MINDI, FIFTY_SIX -> listOf(4, 6)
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
            else -> "Landscape · ${count}P Big Table"
        }
    }

    fun originLabel(): String = GameRuleCatalog.originFor(this)
    fun ruleInfo(): GameRuleInfo = GameRuleCatalog.forMode(this)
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
        GameMode.UNO -> "Reading, Ohio, USA (1971) · Color/Number Shedding"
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
        else -> standardShuffled()
    }
}
