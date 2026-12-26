import {SUIT_LABEL, SUIT_SYMBOL} from '../engine/cards';
import {twentyNineCardPoints} from '../engine/gujaratRules';
import type {Card, GameMode, Suit} from '../types/game';

export interface GameRuleGuide {
  title: string;
  origin?: string;
  setupNote?: string;
  scoringNote?: string;
  goal: string;
  rules: string[];
  gestures: {
    tap: string;
    slide: string;
    hold: string;
  };
}

export const GAME_RULES_MAP: Record<GameMode, GameRuleGuide> = {
  solitaire: {
    title: 'Klondike Solitaire',
    origin: 'Baltic & Europe (18th Century) · Classic Single-Player Patience',
    goal: 'Build all 4 Foundations by suit from Ace up to King.',
    rules: [
      'Stack Tableau cards in descending order with alternating red and black colors.',
      'Only a King (or sequence led by a King) can fill an empty Tableau column.',
      'Tap the Stock pile to draw cards into Waste; tap Reset when Stock empties.',
    ],
    gestures: {
      tap: 'Tap a face-up card to select it, then tap a column or Foundation to move.',
      slide: 'Slide any top card upward to auto-send it to its matching Foundation.',
      hold: 'Touch & Hold a card to preview legal moves and Foundation status.',
    },
  },
  callbreak: {
    title: 'Call Break (Lakadi)',
    origin: 'Nepal & North India · 4-Player Spades-Trump Trick Game',
    goal: 'Win as many of the 13 tricks as possible against 3 opponents.',
    rules: [
      'Players must follow the suit of the first card led if they hold one.',
      'Spades (♠) are permanent Trump and beat all Hearts, Diamonds, and Clubs.',
      'Highest card of the led suit wins unless trumped by a higher Spade.',
    ],
    gestures: {
      tap: 'Tap a highlighted legal card to play (or select & tap again in 2-Tap Easy mode).',
      slide: 'Slide a legal card upward onto the felt to snap-play it smoothly.',
      hold: 'Touch & Hold any card to inspect whether it is Trump or Forced.',
    },
  },
  spades: {
    title: 'Spades Partnership',
    origin: 'United States (1930s) · 4-Player Partnership Whist',
    goal: 'Combine tricks with your North partner to outscore West & East.',
    rules: [
      'You and North (across the table) form a team against West and East.',
      'You must follow the led suit whenever possible; otherwise any card is legal.',
      'Spades (♠) always act as Trump and outrank all other suits.',
    ],
    gestures: {
      tap: 'Tap a valid card to play it into the center trick.',
      slide: 'Slide a valid card upward toward the center felt to throw it.',
      hold: 'Touch & Hold a card to check trump strength and partnership status.',
    },
  },
  hearts: {
    title: 'Hearts',
    origin: 'United States & Europe (Reversis Family) · Evasion Trick Game',
    goal: 'Finish with the lowest penalty score by avoiding Hearts and the Queen of Spades.',
    rules: [
      'Every Heart (♥) taken in a trick adds 1 penalty point.',
      'The Queen of Spades (♠Q) carries 13 penalty points—avoid winning her trick.',
      'No trump suit exists; highest card of the led suit wins the trick.',
    ],
    gestures: {
      tap: 'Tap a valid card to follow suit or safely dump high cards.',
      slide: 'Slide a valid card upward to play it to the trick.',
      hold: 'Touch & Hold any card to view its penalty value and suit safety.',
    },
  },
  crazy8s: {
    title: 'Crazy 8s',
    origin: 'United States (1930s Switch Family) · Shedding Classic',
    goal: 'Be the first player to shed every card from your hand.',
    rules: [
      'Match the top discard card by Suit or Rank, or draw 1 card from Stock.',
      '8 is Wild: Play any 8 at any time and choose the next active Suit.',
      'Action Cards: 2 forces next player to draw 2 · Jack skips · Queen reverses.',
    ],
    gestures: {
      tap: 'Tap a matching card (or Wild 8) to shed it onto the discard pile.',
      slide: 'Slide a legal card upward to snap-discard it quickly.',
      hold: 'Touch & Hold a card to see its special action (Wild, Draw-2, Skip, Reverse).',
    },
  },
  blackjack: {
    title: 'Blackjack 21',
    origin: 'France (Vingt-et-Un, 1700s) · Classic Casino 21',
    goal: 'Reach a hand value closer to 21 than the dealer without busting over 21.',
    rules: [
      'Number cards count face value; J, Q, K count 10; Aces count 1 or 11.',
      'Hit to draw another card, Stand to hold, or Double Down on your first 2 cards.',
      'Dealer draws until reaching at least 17 (adaptive soft-17 logic on Tactical+).',
    ],
    gestures: {
      tap: 'Tap Hit, Stand, or Double Down controls directly.',
      slide: 'Slide the dealer shoe or tap Hit to draw smoothly.',
      hold: 'Touch & Hold your cards to check soft/hard Ace value breakdown.',
    },
  },
  kachuful: {
    title: 'Kachuful (Judgement)',
    origin: 'Gujarat, India · Rotating-Trump Exact-Bid Trick Game',
    goal: 'Bid the exact number of tricks you will win across 5 Gujarati rounds (3-4-5-4-3).',
    rules: [
      'Trump rotates every round in authentic Gujarati order: Spades → Diamonds → Clubs → Hearts → No Trump.',
      'Before each round begins, predict your exact trick count (0 up to round cards).',
      'Making your exact bid awards 10 + bid points; missing it scores 0 for that round.',
    ],
    gestures: {
      tap: 'Tap your exact trick bid, then tap any highlighted legal card to play.',
      slide: 'Slide a legal card upward onto the center felt to throw it.',
      hold: 'Touch & Hold a card to verify the active rotating Trump suit.',
    },
  },
  mindi: {
    title: 'Mindi (Dehla Pakad)',
    origin: 'India / Gujarat · 4P Single-Deck or 6P 2-Deck Team Trick Game',
    setupNote: '4P: 1 deck (52 cards, 13 each, 4 Tens). 6P: 2 decks minus two 2s (102 cards, 17 each, 8 Tens).',
    scoringNote: 'Majority of 10s wins (all 4 or 8 Tens = Mindi Kot). Ties broken by majority tricks (7+ or 9+).',
    goal: 'Capture the majority of 10s (Dehla) with your alternating-seat team using either Hide or Cut Hukam!',
    rules: [
      'Hide Mode: First 5 cards stay face-down—pick 1 blindly. When void, you do NOT have to reveal it: keep emptying another color onto your partner\'s winning card!',
      'First-Void Permission: Only the first player in the game to run out of a led suit holds permission to reveal the hidden Hukam (or Cut Mode: first void sets Hukam).',
      '4 players (2v2) play 13 tricks; 6 players (3v3) use 2 decks minus two 2s for 17 tricks (2nd identical card wins ties). 3+ Tens (4P) or 5+ Tens (6P) wins; all Tens = Mindi Kot!',
    ],
    gestures: {
      tap: 'Toggle Hide/Cut; in Hide mode pick 1 face-down card blindly, and when void either Reveal Hidden Hukam or discard another suit to keep it hidden.',
      slide: 'Slide any legal card upward onto the trick pile.',
      hold: 'Touch & Hold a card to spot valuable 10s (Dehla) and Hukam strength.',
    },
  },
  teendopaanch: {
    title: 'Teen Do Paanch (3-2-5)',
    origin: 'India & Pakistan · 30-Card 3-Player Trick Game',
    goal: 'Using a 30-card deck (8–A plus 7♠ & 7♥), meet or exceed your 5-trick target!',
    rules: [
      '3 players receive 10 cards each; you pick Trump (Hukam) and must win 5 tricks (Bots need 3 and 2).',
      'You must follow the led suit if held; Trump beats all side suits.',
      'Winning 5+ tricks (or beating your target margin) wins the match.',
    ],
    gestures: {
      tap: 'Tap a trump suit before leading, then tap highlighted cards to win tricks.',
      slide: 'Slide a legal card upward to lead or follow.',
      hold: 'Touch & Hold a card to inspect its rank in the 30-card deck.',
    },
  },
  courtpiece: {
    title: 'Court Piece (Rang / Hokm)',
    origin: 'India, Pakistan & Iran (Hokm / Coat Piece) · 4P Partnership',
    goal: 'First partnership (You & North vs West & East) to win 7 out of 13 tricks wins the hand!',
    rules: [
      'Look at your opening 5 cards first and select the Trump suit (Rang), then receive the remaining 8.',
      'Follow the led suit whenever possible; otherwise cut with Rang or discard.',
      'Taking 7 tricks wins immediately (7 straight tricks = Double Court!).',
    ],
    gestures: {
      tap: 'Tap your chosen Rang suit, then tap legal cards to win tricks.',
      slide: 'Slide a legal card upward onto the felt.',
      hold: 'Touch & Hold a card to check Rang trump priority.',
    },
  },
  twentynine: {
    title: '29 (Twenty-Nine)',
    origin: 'North India & South Asia (Jass Family) · 4P Partnership Bidding',
    goal: 'Capture card points (J=3, 9=2, A=1, 10=1) to reach your team bid target.',
    rules: [
      'Played with 32 cards (7 through A in all 4 suits); Jacks (3 pts) and Nines (2 pts) are highest.',
      'Select your bid target (16–22 pts) and choose Trump before playing the 8 tricks.',
      'Your partnership (You & North) wins by reaching or exceeding your bid point total.',
    ],
    gestures: {
      tap: 'Tap your bid & trump suit, then tap a legal card to play.',
      slide: 'Slide a legal card upward onto the center trick.',
      hold: 'Touch & Hold any card to see its exact 29 point value (J=3, 9=2, A/10=1).',
    },
  },
  teenpatti: {
    title: 'Teen Patti (3 Patti)',
    origin: 'India (Three-Card Brag Adaptation) · 3-Card Betting Classic',
    goal: 'Hold the highest 3-card hand at Showdown—or bluff opponents into packing!',
    rules: [
      'Hand Rank: Trail (Trio) > Pure Sequence > Sequence > Color (Flush) > Pair > High Card.',
      'Switch variations anytime: Classic, Muflis (lowest hand wins!), or AK47 (A, K, 4, 7 are Wild).',
      'Tap See Cards to reveal your hand, then Chaal (Bet), Pack (Fold), or Show when 2 remain.',
    ],
    gestures: {
      tap: 'Tap your face-down cards to peek, or use Chaal / Pack / Show buttons.',
      slide: 'Slide your cards up to reveal them quickly for a Seen Chaal.',
      hold: 'Touch & Hold any revealed card to view your current Teen Patti hand strength.',
    },
  },
  rummy: {
    title: 'Indian Rummy (13-Card)',
    origin: 'India (Paplu / Classic Rummy Adaptation) · 13-Card Meld Game',
    goal: 'Arrange all 13 cards into valid Sequences and Sets, including at least 1 Pure Sequence.',
    rules: [
      'Draw 1 card each turn from Closed Stock or Open Discard, then discard 1 unwanted card.',
      'Cut Wild Joker: All cards matching the revealed Wild Rank substitute in impure sequences or sets.',
      'You need at least 2 Sequences (1 Pure Sequence without Jokers) + Sets to Declare!',
    ],
    gestures: {
      tap: 'Tap Stock/Discard to draw, then tap a card to discard it.',
      slide: 'Slide any card in your hand upward to discard it directly.',
      hold: 'Touch & Hold a card to inspect its Deadwood points & Wild Joker status.',
    },
  },
  sattepesatta: {
    title: 'Satte Pe Satta (Badam Satti)',
    origin: 'India (Badam Satti / Fan Tan Family) · 4-Player Suit Chain',
    goal: 'Be the first player to lay down all 13 cards outward from the 7s.',
    rules: [
      'The player holding the 7 of Hearts (♥) starts the layout.',
      'On your turn, place any 7 to open a suit—or extend an open suit 1 step up (toward K) or down (toward A).',
      'If you have no legal card to place, tap Pass Turn.',
    ],
    gestures: {
      tap: 'Tap any highlighted legal card to snap it onto its suit row.',
      slide: 'Slide a legal card upward to place it onto the layout.',
      hold: 'Touch & Hold a card to check whether it connects to an active suit.',
    },
  },
  bhabhi: {
    title: 'Bhabhi (Thulla / Get Away)',
    origin: 'Punjab & North India · Classic Get-Away Shedding Game',
    goal: 'Empty your hand of all cards so you are not left as the final Bhabhi!',
    rules: [
      'The Ace of Spades (♠A) leads the very first round; players must follow the led suit.',
      'THULLA RULE: If a player cannot follow suit, they drop any card—immediately ending the round and forcing the highest card holder of the led suit to pick up the entire pile!',
      'Once your cards reach 0, you Get Away safe!',
    ],
    gestures: {
      tap: 'Tap a legal card (or any card for a Thulla!) to throw it into the pile.',
      slide: 'Slide a legal card upward onto the center pile.',
      hold: 'Touch & Hold any card to check if it follows suit or triggers a Thulla pickup.',
    },
  },
  bluff: {
    title: 'Bluff (Cheat)',
    origin: 'Europe & India (I Doubt It / Cheat) · Deception Shedding',
    goal: 'Empty your hand first by playing cards face-down and claiming the active rank.',
    rules: [
      'Select 1–3 cards and Play Claimed Rank (matching the table rank—or secretly bluffing!).',
      'Any player can tap Call Bluff! If the last play was a lie, the bluffer picks up the pile.',
      'If the play was actually truthful, the challenger picks up the pile instead!',
    ],
    gestures: {
      tap: 'Tap 1 to 3 cards in your hand to select them, then tap Play Claim.',
      slide: 'Slide a selected card upward to quick-play your claim.',
      hold: 'Touch & Hold a card to verify whether it matches the honest table rank.',
    },
  },
  andarbahar: {
    title: 'Andar Bahar (Katti)',
    origin: 'Karnataka & Bengaluru, India (Katti) · 50/50 Cut Betting',
    goal: 'Pick Andar (Inside) or Bahar (Outside) and match the Middle Joker card rank first!',
    rules: [
      'A single Middle Joker card is dealt face-up in the center.',
      'Place your chip wager on Andar or Bahar, then deal alternating cards.',
      'Whichever side receives a card matching the Middle Joker rank first wins the pot!',
    ],
    gestures: {
      tap: 'Tap Andar or Bahar to set your side and Deal.',
      slide: 'Slide the deck card upward to flip the next Andar/Bahar deal.',
      hold: 'Touch & Hold the Middle Joker to view its target matching rank.',
    },
  },
  spider: {
    title: 'Spider Solitaire',
    origin: 'United States (1949) · Two-Deck Sequence Solitaire',
    goal: 'Build descending King-to-Ace runs in the same suit across 10 columns to clear 4 complete runs.',
    rules: [
      'Move face-up cards onto any card 1 rank higher (same-suit sequences move together as a stack).',
      'Completing a full K→A sequence in one suit automatically clears that run off the board.',
      'Tap the Stock pile to deal 10 fresh cards—1 across each column.',
    ],
    gestures: {
      tap: 'Tap a card or movable run, then tap a valid destination column.',
      slide: 'Slide Stock up or tap Stock to deal a fresh row of 10 cards.',
      hold: 'Touch & Hold any card to inspect its rank and movable stack status.',
    },
  },
  freecell: {
    title: 'FreeCell',
    origin: 'United States (Paul Alfille, 1978) · Open-Tableau Solitaire',
    goal: 'Move all 52 cards into the 4 Foundations by suit from Ace up to King.',
    rules: [
      'Every card starts face-up across 8 cascades with 4 temporary Free Cells.',
      'Stack cascades in descending alternating red/black colors.',
      'Park single blocker cards inside Free Cells to uncover buried Aces and low cards.',
    ],
    gestures: {
      tap: 'Tap a bottom card to select it, then tap a Free Cell, Column, or Foundation.',
      slide: 'Slide any bottom or Free Cell card upward to send it directly to its Foundation.',
      hold: 'Touch & Hold a card to verify alternating-color stacking and Foundation status.',
    },
  },
  pyramid: {
    title: 'Pyramid Solitaire',
    origin: 'Europe & North America (Tut’s Tomb) · Sum-to-13 Patience',
    goal: 'Remove all 28 cards from the Pyramid by pairing exposed cards that sum to 13.',
    rules: [
      'Kings (13) clear alone with a single tap or slide up!',
      'Valid Pairs totaling 13: Q+A, J+2, 10+3, 9+4, 8+5, 7+6.',
      'Only uncovered Pyramid cards (or the top Waste card) can be paired.',
    ],
    gestures: {
      tap: 'Tap two exposed cards summing to 13 (or tap a King once to clear it).',
      slide: 'Slide an exposed King upward to clear it instantly.',
      hold: 'Touch & Hold any card to see its exact partner rank needed to reach 13.',
    },
  },
  holdem: {
    title: "Texas Hold'em Poker",
    origin: 'Robstown, Texas, USA (Early 1900s) · Community Poker',
    goal: 'Win the chip pot by making the best 5-card hand from your 2 hole cards + 5 community cards.',
    rules: [
      'Hand Ranks: Straight Flush > Four of a Kind > Full House > Flush > Straight > Trips > Two Pair > Pair.',
      'Bet, Check, Call, or Fold through Pre-Flop, Flop (3), Turn (1), and River (1).',
      'Adaptive Toon bots read board texture and occasionally bluff the River.',
    ],
    gestures: {
      tap: 'Tap Check/Call, Raise, or Fold to act on your hole cards.',
      slide: 'Slide your hole cards up to quickly Check/Call in turn.',
      hold: 'Touch & Hold your cards to inspect your current best 5-card Hold’em rank.',
    },
  },
  baccarat: {
    title: 'Baccarat (Punto Banco)',
    origin: 'Italy & France (15th Century Baccara) · Punto Banco Table',
    goal: 'Pick whether the Player or Banker hand finishes closer to 9 (or bet Tie).',
    rules: [
      'Cards 2–9 count face value, Aces count 1, and 10/J/Q/K count 0; totals wrap modulo 10.',
      'A natural 8 or 9 stands immediately; otherwise standard Baccarat 3rd-card draw rules apply.',
      'Winning Player or Banker pays 1:1; Tie pays 8:1.',
    ],
    gestures: {
      tap: 'Select Player, Banker, or Tie and stake chips, then tap Deal Hand.',
      slide: 'Slide the shoe card upward to deal immediately.',
      hold: 'Touch & Hold any dealt card to check its Baccarat point value (0–9).',
    },
  },
  videopoker: {
    title: 'Video Poker (Jacks or Better)',
    origin: 'United States (1970s Arcade Draw Poker) · 5-Card Draw',
    goal: 'Hold your strongest cards and draw replacements to hit Jacks-or-Better or higher!',
    rules: [
      'You are dealt 5 cards; tap cards to mark them HELD before drawing replacements.',
      'Minimum winning payout starts at a Pair of Jacks, Queens, Kings, or Aces.',
      'Higher payouts for Two Pair, Trips, Straight, Flush, Full House, Four of a Kind, and Royal Flush.',
    ],
    gestures: {
      tap: 'Tap any of the 5 cards to toggle HOLD, then tap Draw.',
      slide: 'Slide a card upward to toggle HOLD swiftly.',
      hold: 'Touch & Hold a card to inspect your current live Poker hand evaluation.',
    },
  },
  ginrummy: {
    title: 'Gin Rummy',
    origin: 'New York, USA (Elwood Baker, 1909) · 2-Player Rummy',
    goal: 'Form runs and sets in your 10-card hand to Knock (≤ 10 deadwood) or score Gin (0 deadwood).',
    rules: [
      'Draw 1 card from Stock or Discard pile, then discard 1 card from your hand.',
      'Sequences (3+ same suit) and Sets (3–4 same rank) reduce your Deadwood points.',
      'Knock whenever your Deadwood is 10 points or less—or hit 0 Deadwood for a +25 Gin bonus!',
    ],
    gestures: {
      tap: 'Tap Stock/Discard to draw, then tap a card to discard it.',
      slide: 'Slide any unwanted card upward to discard it cleanly.',
      hold: 'Touch & Hold a card to inspect its Deadwood point cost.',
    },
  },
  president: {
    title: 'President (Daifugo)',
    origin: 'Japan (Daifugo / Daihinmin) · Hierarchy Climbing Game',
    goal: 'Shed all your cards first by playing higher-ranking cards than the previous play.',
    rules: [
      'Card Rank Order (Low to High): 3 < 4 < ... < Q < K < A < 2 (2 is highest!).',
      'Beat the active center card with a strictly higher rank, or Pass if unable.',
      'When all other players Pass, the pile clears and the last player leads fresh.',
    ],
    gestures: {
      tap: 'Tap any highlighted card higher than the table card to shed it.',
      slide: 'Slide a legal card upward onto the center pile.',
      hold: 'Touch & Hold any card to check its President hierarchy power.',
    },
  },
  euchre: {
    title: 'Euchre',
    origin: 'Alsace, Germany (Juckerspiel) & Midwest USA · 24-Card Partnership',
    goal: 'Win at least 3 of the 5 tricks with your North partner using the 24-card deck (9–A).',
    rules: [
      'Played with 9, 10, J, Q, K, A across all 4 suits; choose Trump at the start of the deal.',
      'Right Bower (Jack of Trump) is highest; Left Bower (same-color Jack) is 2nd highest Trump!',
      'Taking 3–4 tricks scores 1 point; taking all 5 scores a March (2 points)!',
    ],
    gestures: {
      tap: 'Pick your Trump suit, then tap any legal card to play a trick.',
      slide: 'Slide a legal card upward onto the trick pile.',
      hold: 'Touch & Hold a Jack or Trump card to check Bower priority.',
    },
  },
  donkey: {
    title: 'Donkey (Gadha)',
    origin: 'India & South Asia (Gadha) · 4-of-a-Kind Passing Race',
    goal: 'Collect 4 cards of the same rank and avoid being the slowest player!',
    rules: [
      'Every player holds 4 cards; on each round, choose 1 card to pass clockwise.',
      'As soon as your 4 cards share the exact same rank, tap Claim 4-of-a-Kind!',
      'Bots also race to pass and match—be quick before an opponent completes 4-of-a-kind!',
    ],
    gestures: {
      tap: 'Tap any card in your 4-card hand to pass it clockwise.',
      slide: 'Slide a card upward to pass it smoothly to the next seat.',
      hold: 'Touch & Hold a card to see how many matching rank copies you currently hold.',
    },
  },
  speed: {
    title: 'Speed (Spit)',
    origin: 'United States & Scandinavia (Spit) · Real-Time Shedding',
    goal: 'Empty your hand and reserve stack first by playing cards ±1 rank onto either center pile!',
    rules: [
      'Play any card 1 rank higher or lower than either Center Pile (Kings wrap around to Aces!).',
      'Your hand automatically refills from your reserve stack after each play.',
      'If both you and the bot stall, tap Flip Fresh Piles to refresh both center cards.',
    ],
    gestures: {
      tap: 'Tap a highlighted ±1 card to snap it onto a matching center pile.',
      slide: 'Slide a highlighted card upward to rapid-play it.',
      hold: 'Touch & Hold a card to see which Center Pile (±1 rank) it connects to.',
    },
  },
  war: {
    title: 'War (Battle)',
    origin: 'Europe & North America (Bataille) · 2-Player Rank Duel',
    goal: 'Win all skirmishes by flipping a higher-ranked card than your Toon opponent.',
    rules: [
      'Both players flip their top card simultaneously; Aces are highest.',
      'When ranks tie, WAR begins: 3 cards are placed face-down and the 4th card decides the entire pot!',
      'First player to reach +5 net wins or exhaust the deck wins the match.',
    ],
    gestures: {
      tap: 'Tap Battle Flip to reveal the next duel.',
      slide: 'Slide your top deck card upward to launch a Battle Flip.',
      hold: 'Touch & Hold your flipped card to view its War rank power.',
    },
  },
  slapjack: {
    title: 'Slapjack',
    origin: 'United States & United Kingdom · Reflex Matching Game',
    goal: 'React fastest and SLAP the center pile whenever a Jack (J) appears!',
    rules: [
      'Cards flip into the center pile automatically; watch closely for any Jack.',
      'Slapping a Jack wins the whole pile! Slapping a non-Jack gives a 2-card penalty.',
      'Reach the target score or collect the most cards to beat the Toon Bot.',
    ],
    gestures: {
      tap: 'Tap SLAP NOW the moment a Jack hits the center!',
      slide: 'Slide the center card upward quickly to slap!',
      hold: 'Touch & Hold the pile card to check its rank.',
    },
  },
  uno: {
    title: 'UNO',
    origin: 'Reading, Ohio, USA (Merle Robbins, 1971) · Color/Number Shedding',
    goal: 'Empty your hand first by matching the top discard card by color, number, or symbol—and shout UNO when down to 1 card!',
    rules: [
      'Match the active Color, Number, or Action icon (Skip ⊘, Reverse ⇄, Draw +2).',
      'Wild and Wild +4 cards play anytime and let you choose the active color.',
      'Tap the UNO! call button before playing your second-to-last card or suffer a +2 penalty!',
    ],
    gestures: {
      tap: 'Tap any glowing matching UNO card to play it (or tap Draw Deck to draw 1).',
      slide: 'Slide a playable card upward to throw it onto the discard pile.',
      hold: 'Touch & Hold any UNO card to inspect its special Action power.',
    },
  },
  tripeaks: {
    title: 'TriPeaks Solitaire',
    origin: 'United States (Robert Hogue, 1989) · Peak-Chaining Patience',
    goal: 'Clear all three interlocking Pyramid peaks by chaining uncovered cards ±1 rank onto the Waste pile!',
    rules: [
      'Tap any uncovered peak card that is exactly 1 rank higher or lower than the Waste card (Kings wrap to Aces).',
      'Long consecutive chains without drawing build higher Streak Combo scores.',
      'Tap the Stock pile whenever you need a fresh Waste card.',
    ],
    gestures: {
      tap: 'Tap any lit ±1 peak card to clear it onto the Waste pile.',
      slide: 'Slide an exposed peak card upward to chain it smoothly.',
      hold: 'Touch & Hold any peak card to see which Waste ranks unlock it.',
    },
  },
  gofish: {
    title: 'Go Fish',
    origin: 'United States & Britain · Classic Book-Collecting Game',
    goal: 'Collect the most 4-of-a-kind Books by asking rivals for ranks you hold!',
    rules: [
      'Choose a rival seat, then tap any card in your hand to ask if they hold that rank.',
      'If they have matching cards, they hand all of them over and you go again; otherwise Go Fish from the pond!',
      'Any 4 matching cards automatically form a scored Book.',
    ],
    gestures: {
      tap: 'Select a target opponent above, then tap a rank in your hand to ask for it.',
      slide: 'Slide a card upward to immediately ask the highlighted opponent for that rank.',
      hold: 'Touch & Hold a card to count how many of that rank you currently hold.',
    },
  },
  oldmaid: {
    title: 'Old Maid',
    origin: 'Europe (Vieux Garçon / Schwarzer Peter) · Pair-Matching Classic',
    goal: 'Pair off every card in your hand and avoid being the last player stuck holding the lone Queen of Spades!',
    rules: [
      'All matching pairs in your hand clear automatically.',
      'On your turn, pick one face-down card from the previous rival’s hand fan.',
      'Play continues until every pair is cleared and one player holds the lone Queen (Old Maid).',
    ],
    gestures: {
      tap: 'Tap any face-down card in your neighbor’s fan to draw it into your hand.',
      slide: 'Slide a face-down neighbor card downward to pull it into your hand.',
      hold: 'Touch & Hold your remaining cards to inspect whether you hold the Queen.',
    },
  },
  snap: {
    title: 'Snap!',
    origin: 'Britain & Ireland (19th Century) · Fast Reflex Matching',
    goal: 'Watch both center stacks flip and hit SNAP! fastest whenever the two top ranks match!',
    rules: [
      'Players take turns flipping their top card onto their active center pile.',
      'The instant both center piles show the same rank, hit SNAP! before the bot reacts to scoop all cards.',
      'False snaps on non-matching ranks forfeit 2 cards to the opponent.',
    ],
    gestures: {
      tap: 'Tap Flip Card to advance, and tap SNAP! immediately on any matching rank.',
      slide: 'Slide your deck card upward to flip quickly.',
      hold: 'Touch & Hold a pile card to verify its rank.',
    },
  },
  thirtyone: {
    title: '31 (Scat / Blitz)',
    origin: 'France (Trente-et-Un / Scat) · Suit-Total Knock Game',
    goal: 'Hold the highest single-suit total (max 31) or Three-of-a-Kind (30.5) when someone Knocks!',
    rules: [
      'Start your turn by drawing 1 card from Stock or Discard, then discard 1 card back.',
      'Aces = 11, Face cards (K/Q/J) = 10, Number cards = face value (summed per suit).',
      'Tap Knock if you trust your score—every rival gets one final turn before showdown!',
    ],
    gestures: {
      tap: 'Tap Stock or Discard to draw, then tap a card in hand to discard.',
      slide: 'Slide an unwanted card upward to discard it after drawing.',
      hold: 'Touch & Hold any card to view its 31-point suit contribution.',
    },
  },
  golf: {
    title: 'Golf Solitaire',
    origin: 'Britain & United States · 7-Column ±1 Rank Patience',
    goal: 'Clear all 35 cards from the 7 columns by chaining bottom cards ±1 rank onto the Waste pile!',
    rules: [
      'Only the bottom exposed card in each of the 7 columns can be moved.',
      'Move any card 1 rank higher or lower than the current Waste card (wrap A↔K enabled).',
      'Draw from Stock when stuck until all 35 tableau cards are cleared.',
    ],
    gestures: {
      tap: 'Tap a highlighted bottom column card to send it to the Waste pile.',
      slide: 'Slide an exposed ±1 card upward to clear it smoothly.',
      hold: 'Touch & Hold a column card to inspect adjacent valid ranks.',
    },
  },
  memory: {
    title: 'Memory Match',
    origin: 'Japan & Europe (Shinkei-suijaku / Pelmanism) · Pair Recall',
    goal: 'Flip pairs across the 20-card grid and match all 10 pairs in as few turns as possible!',
    rules: [
      'Tap two face-down cards per turn to reveal them.',
      'Matching ranks of the same color stay face-up and score a pair.',
      'Clear all 10 pairs before running out of your 22-turn par budget!',
    ],
    gestures: {
      tap: 'Tap any face-down 3D card on the board to flip it.',
      slide: 'Slide up or tap cards cleanly to test pairs.',
      hold: 'Touch & Hold any matched card to inspect its pair details.',
    },
  },
  highlow: {
    title: 'High-Low Streak',
    origin: 'United States & UK (Acey-Deucey Family) · Streak Prediction',
    goal: 'Predict whether the next card drawn will be Higher or Lower than the active card and Cash Out your streak!',
    rules: [
      'Aces are highest (14), Twos are lowest (2). Ties push cleanly without breaking your streak.',
      'Each correct guess increases your chip multiplier!',
      'Cash Out anytime to bank your winnings before risking a miss.',
    ],
    gestures: {
      tap: 'Tap Higher or Lower (or Cash Out to lock in chips).',
      slide: 'Slide the active card upward to predict Higher.',
      hold: 'Touch & Hold the current card to check exact higher/lower rank odds.',
    },
  },
  spoons: {
    title: 'Spoons',
    origin: 'United States & UK (Pig / Donkey Family) · Group Reflex Grab',
    goal: 'Draw and swap until all 4 cards in your hand share the same rank—then hit GRAB SPOON fastest!',
    rules: [
      'Each cycle, tap Swap from Deck or pass a card to improve your 4-card set.',
      'As soon as any player completes 4-of-a-kind, the Spoon bell rings!',
      'Be fast grabbing a Spoon—slowest player loses the round!',
    ],
    gestures: {
      tap: 'Tap any card to discard/swap for a fresh card, and tap GRAB SPOON when alerted!',
      slide: 'Slide your unwanted card upward to swap it rapidly.',
      hold: 'Touch & Hold a card to count matching ranks in your hand.',
    },
  },
  saataath: {
    title: 'Saat-Aath (7-8)',
    origin: 'North & West India · 2-Player Duel',
    setupNote: '30-card stripped deck (8–A in all suits + 7♠ & 7♥), 15 cards per player.',
    scoringNote: 'Leader picks Trump after seeing 5 cards and targets 8 tricks; rival targets 7.',
    goal: 'Win 8 tricks when leading the round (or 7 tricks when defending) with a 30-card deck!',
    rules: [
      'Deck uses 30 cards (8 through Ace in all 4 suits plus 7♠ and 7♥).',
      'Look at your opening 5 cards to choose the Trump (Hukam) suit, then receive 10 more cards.',
      'Must follow led suit whenever held; highest Trump or highest led card wins each trick.',
    ],
    gestures: {
      tap: 'Tap your Trump suit first, then tap highlighted legal cards to play each trick.',
      slide: 'Slide any legal card upward onto the center felt to throw it.',
      hold: 'Touch & Hold any card to inspect whether it is Hukam Trump or side suit.',
    },
  },
  twentyeight: {
    title: '28 (Twenty-Eight)',
    origin: 'South India & Kerala · 4-Player Partnership',
    setupNote: '32-card deck (7–A in all 4 suits), 8 cards each across 2 partnerships.',
    scoringNote: 'Jacks = 3 pts · Nines = 2 pts · Aces & Tens = 1 pt each (28 pts total).',
    goal: 'Bid 16–24 points, hide a secret Trump card, and reach your team point target!',
    rules: [
      'You & North partner compete against West & East across 8 tricks.',
      'Your chosen Trump stays hidden face-down until someone is void in the led suit and cuts!',
      'Card point power: J (3 pts) > 9 (2 pts) > A (1 pt) > 10 (1 pt) > K > Q > 8 > 7.',
    ],
    gestures: {
      tap: 'Set your Bid and Hidden Trump suit, then tap any legal card to play.',
      slide: 'Slide a legal card upward onto the trick pile.',
      hold: 'Touch & Hold a card to inspect its exact 28 point value and trump status.',
    },
  },
  fiftysix: {
    title: '56 (Fifty-Six)',
    origin: 'Kerala & South India · 4–6 Player Teams',
    setupNote: 'Double 48-card deck (9, 10, J, Q, K, A × 2 per suit) dealt across 4 or 6 seats.',
    scoringNote: 'Jacks = 3 · Nines = 2 · Aces = 1 · Tens = 1 across 2 copies = 56 points total.',
    goal: 'Bid 28–42 points with your partnership and outscore opponents in trick points!',
    rules: [
      'Played with 48 cards (two copies each of 9–A per suit); identical second-played card ties lose to the first.',
      'Select your team Bid target and Trump suit before leading the first trick.',
      'Reach or exceed your Bid total in J/9/A/10 points to win the deal.',
    ],
    gestures: {
      tap: 'Choose your Bid and Trump suit, then tap highlighted cards to play.',
      slide: 'Slide any legal card upward to throw it to the trick.',
      hold: 'Touch & Hold any card to check its 56 point value (J=3, 9=2, A/10=1).',
    },
  },
  hazari: {
    title: 'Hazari (1000 Points)',
    origin: 'East India & Bengal · 4-Player Arrangement',
    setupNote: 'Standard 52-card deck, 13 cards per player split into 3 + 3 + 3 + 4 groups.',
    scoringNote: 'Trio/Trail > Color Run > Run > Color > Pair > High Card. K/Q/J/10/A = 10 pts, 2–9 = 5 pts.',
    goal: 'Arrange your 13 cards into four sub-hands (3, 3, 3, 4) to sweep the table comparison rounds!',
    rules: [
      'Arrange your hand into Round 1 (3), Round 2 (3), Round 3 (3), and Finale (4) card groups.',
      'Tap any two cards in your groups to swap positions before revealing the showdown.',
      'Strongest Teen Patti style combination wins each round and collects all card points (target 1000!).',
    ],
    gestures: {
      tap: 'Tap two cards to swap them between sub-hands, then tap Reveal Showdown.',
      slide: 'Slide your top card or hit Auto-Arrange to optimize your 4 groups quickly.',
      hold: 'Touch & Hold any card to inspect its Hazari card point value (5 or 10 pts).',
    },
  },
  gulamchor: {
    title: 'Gulam Chor (Catch the Jack)',
    origin: 'Pan-India Family Classic · 3–6 Players',
    setupNote: '51 cards (Standard 52 minus ♣J) so ♠J remains the unmatched Thief (Gulam Chor).',
    scoringNote: 'All matching rank pairs discard automatically; avoid holding ♠J at the end.',
    goal: 'Pair off every card in your hand by drawing from your neighbor—never get stuck with the ♠J!',
    rules: [
      'Duplicate ranks in every seat’s starting hand pair off and discard automatically.',
      'On your turn, tap a face-down card from the previous seat’s hand to draw it.',
      'If it pairs with a card in your hand, both discard immediately; last player holding ♠J is the Gulam Chor!',
    ],
    gestures: {
      tap: 'Tap any face-down card in your neighbor’s fan to pull it into your hand.',
      slide: 'Slide a neighbor’s face-down card toward you to draw it smoothly.',
      hold: 'Touch & Hold cards in your hand to spot whether the ♠J Chor is hiding with you.',
    },
  },
  marriage21: {
    title: '21-Card Marriage (Paplu)',
    origin: 'North India & Nepal · 2–5 Players',
    setupNote: 'Double 104-card deck, 21 cards per player + cut Tiplu Joker & Maal cards.',
    scoringNote: 'Tiplu (3 Maal) · Poplu (+1 rank, 2 Maal) · Jhiplu (-1 rank, 2 Maal) · Alter (1 Maal).',
    goal: 'Form 3 Pure Sequences or Tunnella (3 identical cards) and Declare your 21-card hand!',
    rules: [
      'Draw 1 card from Stock or Discard each turn, then discard 1 card back.',
      'Hold 3 Pure Sequences / Tunnella triplets first to unlock Tiplu wildcards and Declare!',
      'Collect Maal cards (Tiplu, Poplu, Jhiplu, Alter) for extra bonus points at showdown.',
    ],
    gestures: {
      tap: 'Tap Stock or Discard to draw, then tap an unwanted card to discard.',
      slide: 'Slide an unwanted card upward to discard it cleanly.',
      hold: 'Touch & Hold any card to check if it is Tiplu, Poplu, Jhiplu, or Alter Maal.',
    },
  },
  mangatha: {
    title: 'Mangatha (Cut & Deal)',
    origin: 'South India & Tamil Nadu · 2–6 Players',
    setupNote: 'Single 52-card deck dealt alternating between Ullae (Inside) & Veliae (Outside).',
    scoringNote: 'Pick any rank (2–A) + Ullae or Veliae; exact rank match on your side wins 1:1!',
    goal: 'Predict your chosen card rank and pick Ullae (Inside) or Veliae (Outside) before the deal matches it!',
    rules: [
      'Select your target Rank (2 through A) and stake chips on Ullae (Inside) or Veliae (Outside).',
      'Tap Deal Next (or Auto-Deal) as cards alternate between Ullae and Veliae spots.',
      'The first side to land your chosen rank wins the pot immediately!',
    ],
    gestures: {
      tap: 'Tap your Rank, pick Ullae or Veliae, and tap Deal Card.',
      slide: 'Slide the deck upward to flip the next Ullae/Veliae pair.',
      hold: 'Touch & Hold dealt cards to inspect rank odds remaining.',
    },
  },
  chokdi: {
    title: 'Chokdi (4 / 6 / 8 Players)',
    origin: 'Gujarat & India · Even-Team Trick-Taking',
    setupNote:
      '4P: 1 deck (13 cards each) · 6P: 2 decks minus two 2s (17 cards each) · 8P: 2 decks (13 cards each).',
    scoringNote:
      'Pure trick-making (no 10s rule). Satyu = first 7 tricks straight (7–0). Baavanyu = sweeping all 13/17 tricks! In 6P/8P, 2nd identical card wins ties.',
    goal: 'Win the majority of tricks (7 in 4P/8P, 9 in 6P), sweep the first 7 for Satyu, or win every trick for Baavanyu!',
    rules: [
      'Hide Mode: First 5 cards stay face-down—pick 1 blindly. When void, revealing is optional: empty another suit onto your partner\'s winning card while keeping Hukam hidden!',
      'First-Void Permission: Only the first player to go void in the game gets permission to flip the hidden Hukam (Cut Mode: first void sets Hukam).',
      'Pure trick-making: 10s do not score separately. Satyu = first 7 consecutive tricks (7–0); Baavanyu = sweeping all 13/17 tricks!',
      '2-Deck Rule (6P & 8P): If two identical cards of the winning suit/rank appear in the same trick, the SECOND played card is bigger!',
    ],
    gestures: {
      tap: 'In Hide mode tap 1 face-down card blindly; when void with reveal permission, tap Reveal Hidden Hukam or discard another suit to keep it hidden.',
      slide: 'Slide a legal card upward onto the center trick pile.',
      hold: 'Touch & Hold any card to check Hukam status and 2-deck second-card priority.',
    },
  },
  chataay: {
    title: 'Chataay (Mat Combo)',
    origin: 'India · Family & Party Mat Game',
    setupNote: 'Standard 52-card deck: 4 face-up cards on the central Chataay Mat + 4 cards in each player’s hand.',
    scoringNote: 'Trail (100 pts) > Pure Sequence (60 pts) > Sequence (40 pts) > Color (20 pts) > Pair (10 pts).',
    goal: 'Combine cards from your hand with cards on the central Chataay Mat to score the highest Teen Patti combos!',
    rules: [
      'Pick 1–2 cards from your Hand and 1–2 cards from the open Chataay Mat (2 or 3 cards total, at least 1 from each).',
      'Claim Trio (100 pts), Pure Sequence (60 pts), Sequence (40 pts), Color (20 pts), or Pair (10 pts).',
      'Used Hand and Mat slots automatically refill from the Stock; if stuck, refresh a Mat card to pass turn. Highest score when Stock ends wins!',
    ],
    gestures: {
      tap: 'Tap cards in your Hand and on the Chataay Mat to preview the combo score, then tap Claim Combo.',
      slide: 'Slide a selected hand card up or tap Swap Mat Card if no combo is available.',
      hold: 'Touch & Hold any card on the Mat or in Hand to inspect Chataay combo values.',
    },
  },
  kaaliteeri: {
    title: 'Kaali Teeri (Black Three · 3♠)',
    origin: 'Gujarat & Western India · 4–6P Secret-Partner Bidding Game',
    setupNote: '4P uses 52 cards (13 each); 5–6P drops low 2s so everyone gets an equal hand. Total deck = 250 points.',
    scoringNote: '3♠ (Kaali Teeri) = 30 pts · Aces & 10s = 10 pts · 5s = 5 pts. Calling Bidder + Secret Partner vs Remaining Seats.',
    goal: 'Win the auction bid (140–250), declare Trump & call a secret Partner card, then capture your bid points!',
    rules: [
      'The 3 of Spades (3♠) is worth 30 points; every Ace and 10 is worth 10 pts; every 5 is worth 5 pts.',
      'Bidder chooses Trump suit and calls 1 secret Partner card (such as A♠ or K♥) without knowing who holds it.',
      'Your partner remains hidden until that called card is played in a trick! Follow led suit whenever held.',
    ],
    gestures: {
      tap: 'Set your Bid, pick Trump & Partner card, then tap any highlighted legal card to play.',
      slide: 'Slide a legal card upward onto the felt to lead or follow.',
      hold: 'Touch & Hold any card to inspect its Kaali Teeri point value (30 / 10 / 5 / 0).',
    },
  },
  seep: {
    title: 'Seep (Sweep)',
    origin: 'Punjab & North India · 2P or 4P Fishing & House Capture',
    setupNote: 'Standard 52-card deck (100 total points). Deal 4 cards to table + 12 each in 4P (or 12 each per round in 2P).',
    scoringNote: 'All Spades = face value (A=1..K=13), 10♦ = 6 pts, other Aces = 1 pt, rest = 0. Clearing the table = +50 Seep Sweep!',
    goal: 'Capture matching ranks, sum-combinations, or build permanent Houses (9–12) to score 51+ points and bonus Sweeps!',
    rules: [
      'Play a card from hand to capture any table cards matching that rank OR summing to its rank (A=1..K=13).',
      'Alternatively, throw a card to build or cement a House (value 9–12) if you hold the matching capture card in hand.',
      'Clearing the entire table with a capture awards a +50 pt Seep Sweep bonus!',
    ],
    gestures: {
      tap: 'Select a card in hand, tap matching/summing Floor Cards to Capture, Build House, or Throw Loose.',
      slide: 'Slide a selected card upward to throw it onto the floor quickly.',
      hold: 'Touch & Hold any card to view its Seep point value (♠ face, 10♦=6, A=1).',
    },
  },
  sevenupdown: {
    title: '7 Up – 7 Down',
    origin: 'India · Classic Party & Casino Card Flip',
    setupNote: 'Standard 52-card deck · Ace counts low as 1, J=11, Q=12, K=13.',
    scoringNote: '7 Down (<7) pays 1:1 · 7 Up (>7) pays 1:1 · Lucky 7 (=7) pays 3:1 (4x return)!',
    goal: 'Predict whether the next revealed card falls below 7, hits exact 7, or rises above 7 to build a chip streak.',
    rules: [
      'Choose your chip stake (25, 50, 100, or 250) before flipping.',
      'Pick 7 Down (A–6), Lucky 7 (exact 7 for 4x return), or 7 Up (8–K).',
      'Build consecutive winning streaks and collect your payout immediately.',
    ],
    gestures: {
      tap: 'Tap 7 Down, Lucky 7, or 7 Up to stake and flip the next card immediately.',
      slide: 'Slide the deck upward to draw and reveal the next card.',
      hold: 'Touch & Hold dealt history cards to check their numerical rank (1–13).',
    },
  },
  palace: {
    title: 'Palace (Karma / Shedhead)',
    origin: 'Scandinavia & Global Backpackers · 3-Layer Shedding Classic',
    setupNote: 'Each player receives 3 Blind face-down cards + 3 Face-Up Armor cards + 3 Hand cards.',
    scoringNote: '2 resets pile · 7 forces next card ≤ 7 · 8 skips next seat · 10 burns the whole pile & grants an extra turn!',
    goal: 'Empty your Hand, clear your 3 open Armor cards, and survive the 3 Blind cards to shed everything first!',
    rules: [
      'Play a card equal to or higher than the top pile rank (or play multiples of the same rank together).',
      'Specials: 2 resets to lowest · 10 burns the pile · 8 skips next player · 7 caps next play at 7 or lower.',
      'Draw back up to 3 cards while Stock remains. Once Stock & Hand are empty, play your Face-Up cards, then flip Blind cards!',
    ],
    gestures: {
      tap: 'Tap playable cards (or Tap Pick Up Pile if stuck); tap Face-Up or Blind cards once unlocked.',
      slide: 'Slide a legal card upward onto the center Palace pile.',
      hold: 'Touch & Hold any card to inspect its Palace action (2 Reset, 7 Cap, 8 Skip, 10 Burn).',
    },
  },
  bigtwo: {
    title: 'Big Two (Dai Di / Pusoy Dos)',
    origin: 'Cantonese China & Philippines · 4-Player Climbing Shedder',
    setupNote: 'All 52 cards dealt (13 each). Rank order: 2 > A > K > Q > J > 10 > … > 3. Suit tie-breaker: ♠ > ♥ > ♣ > ♦.',
    scoringNote: 'Player holding 3♦ leads Trick 1. First seat to empty all 13 cards wins!',
    goal: 'Beat the active table combination with a higher Single, Pair, Triple, or 5-Card Poker hand (or Pass).',
    rules: [
      'Match the active combination size: Single beats Single, Pair beats Pair, Triple beats Triple, 5-card beats 5-card.',
      'Five-card hierarchy: Straight < Flush < Full House < Four-of-a-Kind + 1 < Straight Flush.',
      'If all 3 rivals Pass, you win control of the table and lead any legal combo next!',
    ],
    gestures: {
      tap: 'Tap 1–5 cards in your hand to select a combo, then tap Play Selected or Pass.',
      slide: 'Slide a single legal card upward to snap-play it when Singles are active.',
      hold: 'Touch & Hold any card to inspect its Big Two rank & suit strength (2♠ is highest).',
    },
  },
  yaniv: {
    title: 'Yaniv / Assaf',
    origin: 'Israel & Nepal Trail · Low-Point Hand Shedding',
    setupNote: 'Standard 52-card deck · 5 cards each · Aces=1, Number=face value, J/Q/K=10.',
    scoringNote: 'Call Yaniv when hand total ≤ 7! If any rival holds ≤ your score, they trigger ASSAF (+30 penalty to you)!',
    goal: 'Shed high cards via Singles, Sets, or 3+ Suit Runs so your hand totals ≤ 7, then call Yaniv before an Assaf ambush!',
    rules: [
      'Select 1 card, a matching-rank Set (2–4 cards), or a same-suit 3+ Sequence to discard.',
      'After discarding, draw 1 card from Stock OR take the rival’s previous top discard.',
      'Tap Call Yaniv! whenever your hand sum hits 7 or less—win the round unless a rival ties or beats you for Assaf!',
    ],
    gestures: {
      tap: 'Select card(s) to discard, then pick Stock or Previous Discard to finish your turn.',
      slide: 'Slide selected card(s) upward to discard them quickly.',
      hold: 'Touch & Hold any card to view its exact Yaniv point weight (A=1, 2–10=face, J/Q/K=10).',
    },
  },
  cribbage: {
    title: 'Cribbage (121 Pegs)',
    origin: 'England (Sir John Suckling, 1600s) · Classic 2P Pegboard Duel',
    setupNote: 'Deal 6 cards each -> each discards 2 to the alternating Crib -> cut 1 Starter card.',
    scoringNote: 'Pegging scores: Hit 15 (+2), Hit 31 (+2), Pair (+2), Trips (+6), Run (+3/+4), Go (+1). Hand + Crib score 15s, Pairs, Runs, Flush & Nobs.',
    goal: 'Out-peg your opponent across the Pegging & Showdown phases to reach 121 points first!',
    rules: [
      'Discard 2 cards to the Crib, then alternate playing cards while keeping the running count ≤ 31.',
      'Score points immediately during Pegging for hitting 15, 31, Pairs, 3+ Runs, or forcing a Go (+1).',
      'After all 8 cards are pegged, your Hand (plus Crib when Dealer) scores all 15-combos, Pairs, Runs, and Nobs (J of Starter suit).',
    ],
    gestures: {
      tap: 'Tap 2 cards to send to the Crib, then tap playable cards ≤ 31 during Pegging.',
      slide: 'Slide any card ≤ 31 upward to peg it immediately.',
      hold: 'Touch & Hold a card to check its Cribbage pip count (J/Q/K=10, A=1).',
    },
  },
  contractrummy: {
    title: 'Shanghai Contract Rummy',
    origin: 'United States & Europe · Progressive 3-Contract Rummy',
    setupNote: 'Round 1: 2 Sets (3+ each) · Round 2: 1 Set + 1 Run (4+) · Round 3: 2 Runs (4+ each).',
    scoringNote: 'Lowest cumulative deadwood score across all 3 Contract rounds wins (A=15, J/Q/K/10=10, rest=face).',
    goal: 'Draw, fulfill each round’s required Sets/Runs contract on the table, lay off remaining cards, and go out!',
    rules: [
      'Draw 1 card from Stock or Open Discard, optionally lay down your Contract melds or lay off onto table melds, then Discard 1.',
      'Round 1 requires 2 Sets of 3+; Round 2 requires 1 Set (3+) & 1 Run (4+); Round 3 requires 2 Runs of 4+.',
      'Going out ends the round immediately—opponents add their remaining cards as deadwood points.',
    ],
    gestures: {
      tap: 'Draw first, select cards to Lay Down Contract or Lay Off onto table melds, then tap Discard 1.',
      slide: 'Slide a card upward to discard it after drawing.',
      hold: 'Touch & Hold any card to inspect its deadwood penalty points.',
    },
  },
  canasta: {
    title: 'Canasta Partnership',
    origin: 'Montevideo, Uruguay (1939) · 2-Deck Partnership Meld Classic',
    setupNote: 'Double 52-card deck (104 cards), 11 cards per player. All 2s act as Wildcards!',
    scoringNote: 'Natural Canasta (7+ same rank, no wilds) = +500 · Mixed Canasta (with wilds) = +300 · Going Out = +100.',
    goal: 'Team up with North to meld sets of matching ranks, build 7-card Canastas, and outscore West & East!',
    rules: [
      'Draw from Stock (or take the Discard Pile), meld 3+ matching ranks (max 1 wild per meld on initial laydown), then discard 1.',
      'Extend existing team melds with matching ranks or Wild 2s until reaching 7+ cards for a Canasta bonus!',
      'Once your team holds at least 1 Canasta and empties your hand, you win the deal!',
    ],
    gestures: {
      tap: 'Draw, select 3+ same-rank cards to Meld (or 1+ to Add to Meld), then discard 1 card.',
      slide: 'Slide an unwanted card upward to discard and finish your turn.',
      hold: 'Touch & Hold a card to see its Canasta point value (2=Wild 20, A=20, 8–K=10, 3–7=5).',
    },
  },
  bidwhist: {
    title: 'Bid Whist (Kitty + Uptown/Downtown)',
    origin: 'United States · 4-Player Partnership Trick-Taking Classic',
    setupNote: '52 cards -> 12 to each player + 4 face-down Kitty cards for the winning Bid team.',
    scoringNote: 'Bid 1–7 above book (6 tricks). Uptown = Ace high; Downtown = Ace low (2 beats K, A beats 2)!',
    goal: 'Win the contract bid, swap the 4-card Kitty, declare Uptown / Downtown / No-Trump, and make your tricks!',
    rules: [
      'Bid tricks above 6 (1 to 7) and choose Trump + Direction (Uptown High Aces, Downtown Low, or No-Trump).',
      'Declarer picks up the 4-card Kitty and discards 4 unwanted cards back face-down.',
      'Follow the led suit whenever held; meeting your bid contract awards full trick points!',
    ],
    gestures: {
      tap: 'Tap Bid/Trump/Direction, select 4 discards from your 16 cards, then tap highlighted trick cards.',
      slide: 'Slide a legal card upward onto the trick pile.',
      hold: 'Touch & Hold a card to verify Uptown vs Downtown rank order.',
    },
  },
  minibridge: {
    title: 'Mini-Bridge (Visible Dummy)',
    origin: 'Europe & World Bridge Federation · Accessible 4P Contract Bridge',
    setupNote: '52 cards (13 each). Bid tricks (1–4 over book of 6) + Trump or No-Trump (NT).',
    scoringNote: 'Make your Contract (6 + bid tricks) with your North Dummy partner to score Contract + Overtrick bonus!',
    goal: 'Win the Contract, watch North lay their Dummy hand face-up after the opening lead, and play BOTH your hand and Dummy!',
    rules: [
      'Set your Contract (7–10 tricks) in ♠, ♥, ♦, ♣, or No-Trump (NT). West makes the opening lead.',
      'Immediately after West leads, North’s 13-card Dummy hand opens face-up on the table.',
      'On North’s turn, YOU tap the Dummy card directly to coordinate finesses and win your Contract!',
    ],
    gestures: {
      tap: 'Tap Bid & Suit to declare, then tap cards in your Hand or North’s face-up Dummy on their turn.',
      slide: 'Slide a legal card upward from your hand to play to the trick.',
      hold: 'Touch & Hold any card to inspect High-Card Points (A=4, K=3, Q=2, J=1) and legality.',
    },
  },
  threecardpoker: {
    title: '3-Card Poker',
    origin: 'Casino Table Classic (Derek Webb, 1994) · Fast Head-to-Head Poker',
    setupNote: 'Standard 52-card deck · 3 cards dealt to Player and Dealer. Straight beats Flush in 3-Card Poker!',
    scoringNote: 'Dealer qualifies with Q-high+. Pair Plus bonus pays Pair (1:1), Flush (3:1), Straight (6:1), Trips (30:1), Straight Flush (40:1)!',
    goal: 'Stake Ante + optional Pair Plus, peek at your 3 cards, and Play (matching Ante) or Fold against the Dealer.',
    rules: [
      'Place Ante and optional Pair Plus bet to deal 3 cards face-up to you and 3 face-down to the Dealer.',
      'Tap Play (doubles your bet) to challenge the Dealer, or Fold to surrender Ante.',
      'Pair Plus pays independently on Pair or better even if Dealer wins or fails to qualify!',
    ],
    gestures: {
      tap: 'Tap Stake/Pair Plus, Deal 3 Cards, then tap Play or Fold.',
      slide: 'Slide your 3-card hand upward to call Play quickly.',
      hold: 'Touch & Hold any card to inspect 3-Card Poker hand hierarchy.',
    },
  },
  omaha: {
    title: "Omaha Hold'em Poker",
    origin: 'Las Vegas & Casino Poker Rooms · 4-Hole-Card Community Poker',
    setupNote: '4 private hole cards per seat + 5 shared Community cards (Flop, Turn, River).',
    scoringNote: 'STRICT OMAHA RULE: Best 5-card hand MUST use EXACTLY 2 of your 4 hole cards + EXACTLY 3 of the 5 board cards!',
    goal: 'Combine 2 hole cards + 3 board cards across Pre-Flop, Flop, Turn, and River betting streets to scoop the pot!',
    rules: [
      'Each seat receives 4 private hole cards instead of 2.',
      'Check/Call, Bet/Raise, or Fold through Pre-Flop, Flop (3), Turn (1), and River (1).',
      'At Showdown, all C(4,2) × C(5,3) = 60 combinations are evaluated using exact 2-hole + 3-board rule!',
    ],
    gestures: {
      tap: 'Tap Check/Call, Bet, or Fold; tap hole cards to inspect your best Omaha 2+3 combo.',
      slide: 'Slide a chip stack button or tap Bet to raise.',
      hold: 'Touch & Hold any hole or community card to view how it pairs into your 2+3 hand.',
    },
  },
  thoso: {
    title: 'Thoso (Gujarati Open-Stack → Bhabhi)',
    origin: 'Gujarat, India · 2-Phase Open Stack Drafting & Hidden-Hand Bhabhi',
    setupNote: '2–4 Players use 1 deck (52 cards); 5–6 Players use 2 decks (104 cards). Choose Option 1 or Option 2.',
    scoringNote: '0 cards left when the center deck empties = Instant 1st Winner! Otherwise play Bhabhi from ♠A until 1 final Thoso remains.',
    goal: 'Dump drawn & stacked cards onto opponents during Phase 1 so you enter Phase 2 with the smallest hand (or 0 cards to win immediately!).',
    rules: [
      'Phase 1: Draw 1 card from the middle deck. Option 1 stacks +1 upward (5 on 4, 6 on 5, plus A on 2). Option 2 stacks ±1 either way (4 on 3 or 5; A on K or 2). Same rank (5 on 5) is never allowed!',
      'If multiple opponents match, pick who receives your card—then keep chaining exposed top cards from your own stack! If no match exists, place it face-up on your own stack.',
      'Phase 2: Once the deck empties, stacks flip hidden! Anyone with 0 cards wins 1st immediately; remaining seats follow suit from Ace of Spades (♠A) just like Bhabhi!',
    ],
    gestures: {
      tap: 'Phase 1: Tap Center Deck to draw, then tap a glowing opponent stack to dump/chain. Phase 2: Tap highlighted legal cards.',
      slide: 'Phase 2: Slide a legal suit-matching card upward onto the center trick pile.',
      hold: 'Touch & Hold any card in Phase 2 to verify suit legality before playing.',
    },
  },
  chataigrid: {
    title: 'Chatai (8×8 Teen Patti Board)',
    origin: 'India · Shared 8×8 Chatai Board (2–3P: 4 Start · 4P: 8 Start)',
    setupNote: '1 standard 52-card deck · Dead-center 2×2 (4 cards) for 2–3P or 2×4 (8 cards) for 4P · 4 cards per hand · Even turns.',
    scoringNote: 'Every 3-card line touching your placed card scores: Trio 100 · Pure Sequence 60 · Sequence 40 · Color 20 · Double 10.',
    goal: 'Expand outward from the center cards on the shared 8×8 board and stack multiple Teen Patti combos in a single move!',
    rules: [
      'On your turn, pick 1 card from your 4-card hand and place it on any empty slot touching an existing card (orthogonal or diagonal).',
      'All 3-card lines passing through your card across rows, columns, and both diagonals score simultaneously.',
      'Toggle Multi-Combo between Sum (add all combos hit) and ×N (multiply total by the number of combos hit).',
      'Automatically draw back up to 4 cards until the deck runs out. Highest score once all 52 cards are placed wins!',
    ],
    gestures: {
      tap: 'Tap a card in your 4-card hand, then tap any glowing adjacent slot on the 8×8 board.',
      slide: 'Tap directly — live +points and ×N HIT hints preview every multi-combo move.',
      hold: 'Center cards start neutral so everyone scores fairly from the cards they place.',
    },
  },
};

export function describeCardInGame(
  card: Card,
  gameMode: GameMode,
  trumpSuit: Suit | null,
  activeSuit: Suit,
  isLegal: boolean,
): string {
  const label = `${card.rank} of ${SUIT_LABEL[card.suit]} (${SUIT_SYMBOL[card.suit]})`;
  if (gameMode === 'crazy8s') {
    if (card.rank === '8') return `${label} · Wild Card: Play anytime & pick next suit.`;
    if (card.rank === '2') return `${label} · Draw-2: Forces next seat to draw 2 cards.`;
    if (card.rank === 'J') return `${label} · Skip: Skips the next player's turn.`;
    if (card.rank === 'Q') return `${label} · Reverse: Flips turn direction (3–4 players).`;
    return `${label} · ${isLegal ? `Matches active ${SUIT_LABEL[activeSuit]} or rank.` : 'Hold until suit/rank matches.'}`;
  }

  if (gameMode === 'hearts') {
    if (card.suit === 'spades' && card.rank === 'Q') {
      return `${label} · Danger: 13 Penalty Points if captured.`;
    }
    if (card.suit === 'hearts') {
      return `${label} · Penalty Card: +1 point to trick winner.`;
    }
    return `${label} · Safe suit (0 penalty pts). ${isLegal ? 'Legal to play.' : 'Must follow led suit.'}`;
  }

  if (gameMode === 'mindi') {
    if (card.rank === '10') {
      return `${label} · Mindi (Dehla)! Worth 1 of the key Tens needed to win.`;
    }
    if (trumpSuit === null) {
      return `${label} · Hukam still hidden face-down. ${isLegal ? 'Legal play.' : 'Follow led suit first.'}`;
    }
    if (card.suit === trumpSuit) {
      return `${label} · Hukam (Trump). ${isLegal ? 'Legal play.' : 'Follow led suit first.'}`;
    }
    return `${label} · ${isLegal ? 'Legal trick card.' : 'Locked: must follow led suit.'}`;
  }

  if (gameMode === 'twentynine' || gameMode === 'twentyeight' || gameMode === 'fiftysix') {
    const pts = twentyNineCardPoints(card);
    const labelName = gameMode === 'fiftysix' ? '56' : gameMode === 'twentyeight' ? '28' : '29';
    return `${label} · Worth ${pts} pt${pts === 1 ? '' : 's'} in ${labelName}${trumpSuit && card.suit === trumpSuit ? ' · Trump' : ''}.`;
  }

  if (
    gameMode === 'spades' ||
    gameMode === 'callbreak' ||
    gameMode === 'kachuful' ||
    gameMode === 'teendopaanch' ||
    gameMode === 'courtpiece' ||
    gameMode === 'saataath' ||
    gameMode === 'chokdi'
  ) {
    if (gameMode === 'chokdi') {
      const suitStatus = trumpSuit === null ? 'Hukam Hidden' : card.suit === trumpSuit ? 'Hukam (Trump)' : 'Side Suit';
      return `${label} · ${suitStatus} · 2-Deck rule: 2nd identical card beats 1st!`;
    }
    if (trumpSuit && card.suit === trumpSuit) {
      return `${label} · Trump Card. ${isLegal ? 'Legal play.' : 'Must follow led suit.'}`;
    }
    return `${label} · ${isLegal ? 'Legal play in current trick.' : 'Locked: must follow led suit.'}`;
  }

  if (gameMode === 'sattepesatta') {
    return `${label} · ${
      card.rank === '7'
        ? 'Starter 7: Opens this suit row.'
        : isLegal
          ? 'Fits directly onto the open suit chain!'
          : 'Wait until adjacent rank is placed on board.'
    }`;
  }

  if (gameMode === 'bhabhi') {
    return `${label} · ${
      isLegal
        ? 'Follows suit cleanly (or triggers a Thulla if you are void!).'
        : 'Must follow led suit when holding it.'
    }`;
  }

  if (gameMode === 'rummy') {
    const pts = ['A', 'K', 'Q', 'J', '10'].includes(card.rank) ? 10 : Number(card.rank);
    return `${label} · Deadwood value: ${pts} pts.`;
  }

  if (gameMode === 'teenpatti') {
    return `${label} · Higher ranks (A > K > Q...) boost Trio, Sequence, and Pair tie-breakers.`;
  }

  if (gameMode === 'bluff') {
    return `${label} · Tap to toggle selection, then Play Honest or Bluff!`;
  }

  if (gameMode === 'andarbahar') {
    return `${label} · Target rank is ${card.rank}. First side matching ${card.rank} wins!`;
  }

  if (gameMode === 'pyramid') {
    const val = card.rank === 'A' ? 1 : card.rank === 'J' ? 11 : card.rank === 'Q' ? 12 : card.rank === 'K' ? 13 : Number(card.rank);
    const need = 13 - val;
    return need === 0
      ? `${label} · Value 13: Tap or slide up alone to clear immediately!`
      : `${label} · Value ${val}: Pair with any ${need === 1 ? 'Ace' : need === 11 ? 'J' : need === 12 ? 'Q' : need} to total 13.`;
  }

  if (gameMode === 'president') {
    const order = card.rank === '2' ? 'Highest Rank (2)' : card.rank === 'A' ? '2nd Highest (Ace)' : `Rank ${card.rank}`;
    return `${label} · ${order} · ${isLegal ? 'Beats current center card!' : 'Too low for current lead.'}`;
  }

  if (gameMode === 'euchre') {
    if (card.rank === 'J' && card.suit === trumpSuit) {
      return `${label} · RIGHT BOWER! Highest card in Euchre.`;
    }
    return `${label} · ${card.suit === trumpSuit ? 'Trump Card' : 'Side Suit'} · ${isLegal ? 'Legal play.' : 'Follow led suit.'}`;
  }

  if (gameMode === 'solitaire' || gameMode === 'freecell' || gameMode === 'spider') {
    const color = card.suit === 'hearts' || card.suit === 'diamonds' ? 'Red' : 'Black';
    return `${label} · ${color} · Tap or slide up to move.`;
  }

  if (gameMode === 'holdem' || gameMode === 'videopoker') {
    return `${label} · Contributes toward Pairs, Straights, Flushes, and Full Houses.`;
  }

  if (gameMode === 'baccarat') {
    const pts = card.rank === 'A' ? 1 : ['10', 'J', 'Q', 'K'].includes(card.rank) ? 0 : Number(card.rank);
    return `${label} · Baccarat Value: ${pts} pts (Totals mod 10).`;
  }

  if (gameMode === 'tripeaks' || gameMode === 'golf') {
    return `${label} · Play when ±1 rank from the active Waste card.`;
  }

  if (gameMode === 'thirtyone') {
    const val = card.rank === 'A' ? 11 : ['K', 'Q', 'J', '10'].includes(card.rank) ? 10 : Number(card.rank);
    return `${label} · Worth ${val} pts toward its ${SUIT_LABEL[card.suit]} suit total (target 31).`;
  }

  if (gameMode === 'gofish' || gameMode === 'spoons') {
    return `${label} · Collect all 4 ${card.rank}s to complete a full 4-of-a-kind set!`;
  }

  if (gameMode === 'oldmaid' || gameMode === 'gulamchor') {
    return card.suit === 'spades' && (card.rank === 'Q' || card.rank === 'J')
      ? `${label} · ${gameMode === 'gulamchor' ? 'THE GULAM CHOR (Thief)!' : 'THE OLD MAID!'} Avoid holding this at the end.`
      : `${label} · Pair this rank to discard safely.`;
  }

  if (gameMode === 'hazari') {
    const pts = ['A', 'K', 'Q', 'J', '10'].includes(card.rank) ? 10 : 5;
    return `${label} · Worth ${pts} Hazari pts. Build Trio, Color Run, Run, Color, or Pair groups.`;
  }

  if (gameMode === 'marriage21') {
    return `${label} · Check if this matches Tiplu/Poplu/Jhiplu Maal or fits a Pure Sequence / Tunnella.`;
  }

  if (gameMode === 'mangatha') {
    return `${label} · Rank ${card.rank}. Match your target rank on Ullae or Veliae to win!`;
  }

  if (gameMode === 'chataay') {
    return `${label} · Pair with same rank (+10), 3 same suit Color (+20), Sequence (+40), Pure Seq (+60), or Trail (+100)!`;
  }

  if (gameMode === 'kaaliteeri') {
    const pts =
      card.suit === 'spades' && card.rank === '3'
        ? 30
        : card.rank === 'A' || card.rank === '10'
          ? 10
          : card.rank === '5'
            ? 5
            : 0;
    return `${label} · Kaali Teeri value: ${pts} pts${trumpSuit && card.suit === trumpSuit ? ' · Trump' : ''}. ${isLegal ? 'Legal play.' : 'Follow led suit.'}`;
  }

  if (gameMode === 'seep') {
    const pts =
      card.suit === 'spades'
        ? card.rank === 'A'
          ? 1
          : card.rank === 'J'
            ? 11
            : card.rank === 'Q'
              ? 12
              : card.rank === 'K'
                ? 13
                : Number(card.rank)
        : card.suit === 'diamonds' && card.rank === '10'
          ? 6
          : card.rank === 'A'
            ? 1
            : 0;
    return `${label} · Seep score: ${pts} pts (Match/Sum floor cards to capture or build 9–12 House).`;
  }

  if (gameMode === 'palace') {
    if (card.rank === '2') return `${label} · Wild Reset: Plays on anything & resets pile base.`;
    if (card.rank === '10') return `${label} · Burn! Clears center pile & grants another turn.`;
    if (card.rank === '8') return `${label} · Skip! Plays anytime & skips next seat.`;
    if (card.rank === '7') return `${label} · Cap! Next card must be 7 or lower.`;
    return `${label} · ${isLegal ? 'Legal Palace play.' : 'Play equal/higher rank (or ≤7 after a 7).'}`;
  }

  if (gameMode === 'bigtwo') {
    return `${label} · Big Two rank (2 > A > K > … > 3) · Suit tie-break: ♠ > ♥ > ♣ > ♦.`;
  }

  if (gameMode === 'yaniv') {
    const pts = card.rank === 'A' ? 1 : ['J', 'Q', 'K'].includes(card.rank) ? 10 : Number(card.rank);
    return `${label} · Yaniv weight: ${pts} pts (Call Yaniv when hand total ≤ 7!).`;
  }

  if (gameMode === 'cribbage') {
    const pts = card.rank === 'A' ? 1 : ['J', 'Q', 'K'].includes(card.rank) ? 10 : Number(card.rank);
    return `${label} · Cribbage count: ${pts} toward 15s & 31 pegging.`;
  }

  if (gameMode === 'contractrummy' || gameMode === 'canasta') {
    if (gameMode === 'canasta' && card.rank === '2') {
      return `${label} · Wild Deuce (20 pts): Completes any Canasta meld!`;
    }
    return `${label} · Meld in Sets/Runs${gameMode === 'canasta' ? ' toward a 7-card Canasta' : ' to satisfy round Contract'}.`;
  }

  if (gameMode === 'bidwhist' || gameMode === 'minibridge') {
    const hcp = card.rank === 'A' ? 4 : card.rank === 'K' ? 3 : card.rank === 'Q' ? 2 : card.rank === 'J' ? 1 : 0;
    return `${label} · ${trumpSuit && card.suit === trumpSuit ? 'Trump · ' : ''}${hcp > 0 ? `${hcp} HCP · ` : ''}${isLegal ? 'Legal play.' : 'Must follow led suit.'}`;
  }

  if (gameMode === 'threecardpoker' || gameMode === 'omaha' || gameMode === 'sevenupdown') {
    return `${label} · ${
      gameMode === 'omaha'
        ? 'Uses EXACTLY 2 hole + 3 board cards.'
        : gameMode === 'sevenupdown'
          ? 'Ranks A=1 through K=13 relative to 7.'
          : 'Counts toward Pair, Flush, Straight, Trips & Straight Flush.'
    }`;
  }

  if (gameMode === 'thoso') {
    return `${label} · ${
      isLegal
        ? 'Phase 2 Thoso/Bhabhi: Legal suit play (or Thulla if void in led suit!).'
        : 'Must follow led suit when holding it.'
    }`;
  }

  const pts = card.rank === 'A' ? '1 or 11' : ['K', 'Q', 'J'].includes(card.rank) ? '10' : card.rank;
  return `${label} · Rank Value: ${pts} points.`;
}
