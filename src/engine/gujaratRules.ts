import {RANK_POWER, SUIT_LABEL, SUIT_SYMBOL, SUITS} from './cards';
import type {AIDifficulty, Card, GameMode, Rank, Suit} from '../types/game';

export const GAME_LABEL_MAP: Record<GameMode, string> = {
  solitaire: 'Solitaire',
  callbreak: 'Call Break',
  spades: 'Spades',
  hearts: 'Hearts',
  crazy8s: 'Crazy 8s',
  blackjack: 'Blackjack 21',
  kachuful: 'Kachuful',
  mindi: 'Mindi (Dehla Pakad)',
  teendopaanch: 'Teen Do Paanch (3-2-5)',
  courtpiece: 'Court Piece (Rang)',
  twentynine: '29 (Twenty-Nine)',
  teenpatti: 'Teen Patti',
  rummy: 'Indian Rummy',
  sattepesatta: 'Satte Pe Satta',
  bhabhi: 'Bhabhi (Thulla)',
  bluff: 'Bluff (Cheat)',
  andarbahar: 'Andar Bahar',
  spider: 'Spider Solitaire',
  freecell: 'FreeCell',
  pyramid: 'Pyramid Solitaire',
  holdem: "Texas Hold'em Poker",
  baccarat: 'Baccarat',
  videopoker: 'Video Poker (Jacks+)',
  ginrummy: 'Gin Rummy',
  president: 'President (Daifugo)',
  euchre: 'Euchre',
  donkey: 'Donkey (Gadha)',
  speed: 'Speed (Spit)',
  war: 'War (Battle)',
  slapjack: 'Slapjack',
  uno: 'Last Card',
  tripeaks: 'Three Peaks Solitaire',
  gofish: 'Go Fish',
  oldmaid: 'Old Maid',
  snap: 'Snap!',
  thirtyone: '31 (Scat)',
  golf: 'Golf Solitaire',
  memory: 'Memory Match',
  highlow: 'High-Low Streak',
  spoons: 'Spoons',
  saataath: 'Saat-Aath (7-8)',
  twentyeight: '28 (Twenty-Eight)',
  fiftysix: '56 (Fifty-Six)',
  hazari: 'Hazari (1000 Pts)',
  gulamchor: 'Gulam Chor',
  marriage21: '21-Card Marriage',
  mangatha: 'Mangatha (Cut & Deal)',
  chokdi: 'Chokdi (4 / 6 / 8P)',
  chataay: 'Chataay (Mat Combo)',
  kaaliteeri: 'Kaali Teeri (3♠)',
  seep: 'Seep / Sweep',
  sevenupdown: '7 Up – 7 Down',
  palace: 'Palace (Karma)',
  bigtwo: 'Big Two (Dai Di)',
  yaniv: 'Yaniv / Assaf',
  cribbage: 'Cribbage (121 Pegs)',
  contractrummy: 'Shanghai Contract Rummy',
  canasta: 'Canasta Partnership',
  bidwhist: 'Bid Whist (Kitty)',
  minibridge: 'Mini-Bridge (Dummy)',
  threecardpoker: '3-Card Royal',
  omaha: 'Omaha Hold’em Poker',
  thoso: 'Thoso (Gujarati Stack)',
  chataigrid: 'Chatai (8×8 Board)',
};

// 30-card stripped deck for 3-2-5: 8..A in all 4 suits (28) + 7♠ and 7♥ (2)
export function create30CardDeck(): Card[] {
  const highRanks: Rank[] = ['8', '9', '10', 'J', 'Q', 'K', 'A'];
  const deck: Card[] = [];
  for (const suit of SUITS) {
    for (const rank of highRanks) {
      deck.push({id: `${suit}-${rank}`, suit, rank});
    }
  }
  deck.push({id: 'spades-7', suit: 'spades', rank: '7'});
  deck.push({id: 'hearts-7', suit: 'hearts', rank: '7'});
  return deck;
}

// 32-card stripped deck for 29: 7..A in all 4 suits
export function create32CardDeck(): Card[] {
  const ranks32: Rank[] = ['7', '8', '9', '10', 'J', 'Q', 'K', 'A'];
  const deck: Card[] = [];
  for (const suit of SUITS) {
    for (const rank of ranks32) {
      deck.push({id: `${suit}-${rank}`, suit, rank});
    }
  }
  return deck;
}

export function twentyNineCardPoints(card: Card): number {
  if (card.rank === 'J') return 3;
  if (card.rank === '9') return 2;
  if (card.rank === 'A' || card.rank === '10') return 1;
  return 0;
}

export function twentyNineTrickPower(rank: Rank): number {
  const order: Record<Rank, number> = {
    J: 8,
    '9': 7,
    A: 6,
    '10': 5,
    K: 4,
    Q: 3,
    '8': 2,
    '7': 1,
    '6': 0,
    '5': 0,
    '4': 0,
    '3': 0,
    '2': 0,
  };
  return order[rank];
}

export type TeenPattiVariant = 'classic' | 'muflis' | 'ak47' | 'hukam';

export interface TeenPattiEvaluation {
  tier: number; // 6=Trail, 5=Pure Seq, 4=Seq, 3=Color, 2=Pair, 1=High Card
  score: number;
  label: string;
}

function isSequenceValues(sortedAsc: number[]): boolean {
  if (sortedAsc[0] + 1 === sortedAsc[1] && sortedAsc[1] + 1 === sortedAsc[2]) return true;
  // A-2-3 is highest/valid sequence in Teen Patti (14, 2, 3)
  return sortedAsc[0] === 2 && sortedAsc[1] === 3 && sortedAsc[2] === 14;
}

function evalThreeCardsBase(cards: Card[]): TeenPattiEvaluation {
  const powers = cards.map((c) => RANK_POWER[c.rank]).sort((a, b) => a - b);
  const allSameSuit = cards[0].suit === cards[1].suit && cards[1].suit === cards[2].suit;
  const seq = isSequenceValues(powers);
  const isTrail = powers[0] === powers[1] && powers[1] === powers[2];
  const isPair = powers[0] === powers[1] || powers[1] === powers[2];

  const tieBreaker =
    powers[0] === 2 && powers[1] === 3 && powers[2] === 14
      ? 14 * 10000 + 3 * 100 + 2
      : powers[2] * 10000 + powers[1] * 100 + powers[0];

  if (isTrail) {
    return {tier: 6, score: 6_000_000 + tieBreaker, label: 'Trail (Trio)'};
  }
  if (allSameSuit && seq) {
    return {tier: 5, score: 5_000_000 + tieBreaker, label: 'Pure Sequence'};
  }
  if (seq) {
    return {tier: 4, score: 4_000_000 + tieBreaker, label: 'Sequence'};
  }
  if (allSameSuit) {
    return {tier: 3, score: 3_000_000 + tieBreaker, label: 'Color (Flush)'};
  }
  if (isPair) {
    const pairVal = powers[1];
    const kicker = powers[0] === pairVal ? powers[2] : powers[0];
    return {tier: 2, score: 2_000_000 + pairVal * 100 + kicker, label: 'Pair'};
  }
  return {tier: 1, score: 1_000_000 + tieBreaker, label: 'High Card'};
}

export function evaluateTeenPattiHand(
  cards: Card[],
  variant: TeenPattiVariant,
  hukamRank: Rank = '9',
): TeenPattiEvaluation {
  if (cards.length < 3) {
    return {tier: 1, score: 0, label: 'Incomplete'};
  }
  if (variant === 'ak47' || variant === 'hukam') {
    const wildRanks: Rank[] = variant === 'ak47' ? ['A', 'K', '4', '7'] : [hukamRank];
    const tag = variant === 'ak47' ? 'AK47 Wild' : `Hukam ${hukamRank} Wild`;
    const wildIndices = cards
      .map((c, idx) => (wildRanks.includes(c.rank) ? idx : -1))
      .filter((i) => i >= 0);
    if (wildIndices.length > 0 && wildIndices.length <= 2) {
      const nonWilds = cards.filter((_, idx) => !wildIndices.includes(idx));
      if (nonWilds.length === 1) {
        const target = nonWilds[0];
        const synth: Card[] = [
          target,
          {...target, id: 'w1'},
          {...target, id: 'w2'},
        ];
        const res = evalThreeCardsBase(synth);
        return {...res, label: `${res.label} (${tag})`};
      }
      if (nonWilds.length === 2) {
        const ranksPool: Rank[] = ['A', 'K', 'Q', 'J', '10', '9', '8', '7', '6', '5', '4', '3', '2'];
        let best = evalThreeCardsBase(cards);
        for (const s of SUITS) {
          for (const r of ranksPool) {
            const candidate = evalThreeCardsBase([...nonWilds, {id: 'wild', suit: s, rank: r}]);
            if (candidate.score > best.score) best = candidate;
          }
        }
        return {...best, label: `${best.label} (${tag})`};
      }
    } else if (wildIndices.length === 3) {
      return {tier: 6, score: 6_141_414, label: `Trail of Aces (${tag})`};
    }
  }
  const base = evalThreeCardsBase(cards);
  if (variant === 'muflis') {
    return {
      tier: base.tier,
      score: 10_000_000 - base.score,
      label: `Muflis · ${base.label}`,
    };
  }
  return base;
}

// 13-Card Indian Rummy analyzer
export interface RummyAnalysis {
  pureSequences: Card[][];
  impureSequences: Card[][];
  sets: Card[][];
  deadwood: Card[];
  deadwoodPoints: number;
  canDeclare: boolean;
}

function rummyOrderVal(rank: Rank): number {
  const map: Record<Rank, number> = {
    A: 1,
    '2': 2,
    '3': 3,
    '4': 4,
    '5': 5,
    '6': 6,
    '7': 7,
    '8': 8,
    '9': 9,
    '10': 10,
    J: 11,
    Q: 12,
    K: 13,
  };
  return map[rank];
}

export function rummyCardPoints(rank: Rank): number {
  if (['A', 'K', 'Q', 'J', '10'].includes(rank)) return 10;
  return Number(rank);
}

export function analyzeRummyHand(cards: Card[], jokerRank: Rank): RummyAnalysis {
  const pool = [...cards];
  const used = new Set<string>();
  const pureSequences: Card[][] = [];
  const impureSequences: Card[][] = [];
  const sets: Card[][] = [];

  // 1. Greedy find pure sequences (3+ consecutive same suit without wildcards)
  for (const suit of SUITS) {
    const suited = pool
      .filter((c) => c.suit === suit && !used.has(c.id))
      .sort((a, b) => rummyOrderVal(a.rank) - rummyOrderVal(b.rank));

    let run: Card[] = [];
    for (const c of suited) {
      if (run.length === 0) {
        run = [c];
      } else {
        const prev = run[run.length - 1];
        if (rummyOrderVal(c.rank) === rummyOrderVal(prev.rank) + 1) {
          run.push(c);
        } else {
          if (run.length >= 3) {
            pureSequences.push(run);
            run.forEach((x) => used.add(x.id));
          }
          run = [c];
        }
      }
    }
    if (run.length >= 3) {
      pureSequences.push(run);
      run.forEach((x) => used.add(x.id));
    }
  }

  // Available wild jokers
  const jokers = pool.filter((c) => c.rank === jokerRank && !used.has(c.id));

  // 2. Find impure sequences (2 consecutive or gap-1 same suit + 1 joker)
  for (const suit of SUITS) {
    const suited = pool
      .filter((c) => c.suit === suit && !used.has(c.id) && c.rank !== jokerRank)
      .sort((a, b) => rummyOrderVal(a.rank) - rummyOrderVal(b.rank));
    for (let i = 0; i < suited.length - 1 && jokers.length > 0; i++) {
      const a = suited[i];
      const b = suited[i + 1];
      if (used.has(a.id) || used.has(b.id)) continue;
      const diff = rummyOrderVal(b.rank) - rummyOrderVal(a.rank);
      if (diff === 1 || diff === 2) {
        const j = jokers.shift()!;
        const meld = [a, b, j];
        meld.forEach((x) => used.add(x.id));
        impureSequences.push(meld);
      }
    }
  }

  // 3. Find sets (3 or 4 cards of same rank, different suits; optionally 1 joker)
  const ranks: Rank[] = ['A', 'K', 'Q', 'J', '10', '9', '8', '7', '6', '5', '4', '3', '2'];
  for (const r of ranks) {
    if (r === jokerRank) continue;
    const sameRank = pool.filter((c) => c.rank === r && !used.has(c.id));
    if (sameRank.length >= 3) {
      const meld = sameRank.slice(0, 4);
      meld.forEach((x) => used.add(x.id));
      sets.push(meld);
    } else if (sameRank.length === 2 && jokers.length > 0) {
      const j = jokers.shift()!;
      const meld = [...sameRank, j];
      meld.forEach((x) => used.add(x.id));
      sets.push(meld);
    }
  }

  const deadwood = pool.filter((c) => !used.has(c.id));
  const deadwoodPoints = deadwood.reduce(
    (sum, c) => sum + (c.rank === jokerRank ? 0 : rummyCardPoints(c.rank)),
    0,
  );
  const totalSequences = pureSequences.length + impureSequences.length;
  const canDeclare =
    cards.length === 13 && pureSequences.length >= 1 && totalSequences >= 2 && deadwood.length === 0;

  return {
    pureSequences,
    impureSequences,
    sets,
    deadwood,
    deadwoodPoints,
    canDeclare,
  };
}

// Satte Pe Satta (Badam Satti) layout rules
export type SatteLayout = Record<Suit, {low: number; high: number} | null>;

export function satteRankNum(rank: Rank): number {
  const map: Record<Rank, number> = {
    A: 1,
    '2': 2,
    '3': 3,
    '4': 4,
    '5': 5,
    '6': 6,
    '7': 7,
    '8': 8,
    '9': 9,
    '10': 10,
    J: 11,
    Q: 12,
    K: 13,
  };
  return map[rank];
}

export function isLegalSatteMove(card: Card, layout: SatteLayout, heartsSevenPlaced: boolean): boolean {
  if (!heartsSevenPlaced) {
    return card.suit === 'hearts' && card.rank === '7';
  }
  const slot = layout[card.suit];
  const val = satteRankNum(card.rank);
  if (!slot) {
    return val === 7;
  }
  return val === slot.low - 1 || val === slot.high + 1;
}

export function chooseSatteBotCard(
  hand: Card[],
  layout: SatteLayout,
  heartsSevenPlaced: boolean,
  difficulty: AIDifficulty,
): Card | null {
  const legal = hand.filter((c) => isLegalSatteMove(c, layout, heartsSevenPlaced));
  if (legal.length === 0) return null;
  if (difficulty === 'casual') {
    return legal[Math.floor(Math.random() * legal.length)];
  }
  // Tactical/Grandmaster prefers releasing 7s or cards closer to A/K edges when holding blockers
  const scored = legal.map((c) => {
    const num = satteRankNum(c.rank);
    const edgeBonus = Math.abs(num - 7);
    const sameSuitCount = hand.filter((h) => h.suit === c.suit).length;
    return {c, score: (num === 7 ? 15 : edgeBonus * 2) + sameSuitCount};
  });
  scored.sort((a, b) => b.score - a.score);
  return scored[0].c;
}

export function formatSuitHint(suit: Suit): string {
  return `${SUIT_LABEL[suit]} (${SUIT_SYMBOL[suit]})`;
}

export interface PokerEvaluation {
  tier: number;
  score: number;
  label: string;
}

export function evaluateFiveCardPoker(cards: Card[]): PokerEvaluation {
  if (cards.length < 5) return {tier: 0, score: 0, label: 'High Card'};
  const powers = cards.map((c) => RANK_POWER[c.rank]).sort((a, b) => b - a);
  const counts: Record<number, number> = {};
  powers.forEach((p) => {
    counts[p] = (counts[p] ?? 0) + 1;
  });
  const groups = Object.entries(counts)
    .map(([p, c]) => ({p: Number(p), c}))
    .sort((a, b) => b.c - a.c || b.p - a.p);

  const isFlush = cards.every((c) => c.suit === cards[0].suit);
  const uniqAsc = Array.from(new Set(powers)).sort((a, b) => a - b);
  let straightHigh = 0;
  if (uniqAsc.length === 5) {
    if (uniqAsc[4] - uniqAsc[0] === 4) straightHigh = uniqAsc[4];
    else if (uniqAsc.join(',') === '2,3,4,5,14') straightHigh = 5;
  }
  const isStraight = straightHigh > 0;
  const tie = groups.reduce((acc, g) => acc * 15 + g.p, 0);

  if (isFlush && isStraight) {
    return {
      tier: 8,
      score: 8_000_000 + straightHigh,
      label: straightHigh === 14 ? 'Royal Flush' : 'Straight Flush',
    };
  }
  if (groups[0].c === 4) return {tier: 7, score: 7_000_000 + tie, label: 'Four of a Kind'};
  if (groups[0].c === 3 && groups[1]?.c === 2) {
    return {tier: 6, score: 6_000_000 + tie, label: 'Full House'};
  }
  if (isFlush) return {tier: 5, score: 5_000_000 + tie, label: 'Flush'};
  if (isStraight) return {tier: 4, score: 4_000_000 + straightHigh, label: 'Straight'};
  if (groups[0].c === 3) return {tier: 3, score: 3_000_000 + tie, label: 'Three of a Kind'};
  if (groups[0].c === 2 && groups[1]?.c === 2) {
    return {tier: 2, score: 2_000_000 + tie, label: 'Two Pair'};
  }
  if (groups[0].c === 2) {
    return {
      tier: 1,
      score: 1_000_000 + tie,
      label: groups[0].p >= 11 ? 'Jacks or Better' : 'Low Pair',
    };
  }
  return {tier: 0, score: tie, label: 'High Card'};
}

export function evaluateBestHoldemHand(cards: Card[]): PokerEvaluation {
  if (cards.length <= 5) return evaluateFiveCardPoker(cards);
  let best: PokerEvaluation = {tier: -1, score: -1, label: 'High Card'};
  const n = cards.length;
  for (let a = 0; a < n - 4; a++) {
    for (let b = a + 1; b < n - 3; b++) {
      for (let c = b + 1; c < n - 2; c++) {
        for (let d = c + 1; d < n - 1; d++) {
          for (let e = d + 1; e < n; e++) {
            const ev = evaluateFiveCardPoker([cards[a], cards[b], cards[c], cards[d], cards[e]]);
            if (ev.score > best.score) best = ev;
          }
        }
      }
    }
  }
  return best;
}

export function evaluateBaccaratTotal(cards: Card[]): number {
  const sum = cards.reduce((acc, c) => {
    if (c.rank === 'A') return acc + 1;
    if (['10', 'J', 'Q', 'K'].includes(c.rank)) return acc;
    return acc + Number(c.rank);
  }, 0);
  return sum % 10;
}

// 48-card double deck for 56 (9..A x 2 copies per suit = 56 total card points)
export function create56DoubleDeck(): Card[] {
  const ranks56: Rank[] = ['9', '10', 'J', 'Q', 'K', 'A'];
  const deck: Card[] = [];
  for (let copy = 1; copy <= 2; copy++) {
    for (const suit of SUITS) {
      for (const rank of ranks56) {
        deck.push({id: `${suit}-${rank}-c${copy}`, suit, rank});
      }
    }
  }
  return deck;
}

// 104-card double standard deck for 21-Card Marriage (Paplu)
export function createDoubleStandardDeck(): Card[] {
  const ranks: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];
  const deck: Card[] = [];
  for (let copy = 1; copy <= 2; copy++) {
    for (const suit of SUITS) {
      for (const rank of ranks) {
        deck.push({id: `${suit}-${rank}-m${copy}`, suit, rank});
      }
    }
  }
  return deck;
}

const MARRIAGE_ORDER: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];

export function getMarriageMaalRole(
  card: Card,
  tiplu: Card,
): {kind: 'tiplu' | 'poplu' | 'jhiplu' | 'alter'; label: string; points: number} | null {
  const tipluIdx = MARRIAGE_ORDER.indexOf(tiplu.rank);
  const popluRank = MARRIAGE_ORDER[(tipluIdx + 1) % MARRIAGE_ORDER.length];
  const jhipluRank = MARRIAGE_ORDER[(tipluIdx + MARRIAGE_ORDER.length - 1) % MARRIAGE_ORDER.length];
  if (card.suit === tiplu.suit && card.rank === tiplu.rank) {
    return {kind: 'tiplu', label: 'Tiplu (Wild · 3 Maal)', points: 3};
  }
  if (card.suit === tiplu.suit && card.rank === popluRank) {
    return {kind: 'poplu', label: 'Poplu (2 Maal)', points: 2};
  }
  if (card.suit === tiplu.suit && card.rank === jhipluRank) {
    return {kind: 'jhiplu', label: 'Jhiplu (2 Maal)', points: 2};
  }
  const sameColor =
    (tiplu.suit === 'hearts' || tiplu.suit === 'diamonds') ===
    (card.suit === 'hearts' || card.suit === 'diamonds');
  if (card.rank === tiplu.rank && card.suit !== tiplu.suit && sameColor) {
    return {kind: 'alter', label: 'Alter Maal (1 pt)', points: 1};
  }
  return null;
}

export function analyzeMarriage21Hand(hand: Card[], tiplu: Card) {
  const used = new Set<string>();
  const pureSequences: Card[][] = [];
  const tunnella: Card[][] = [];
  const sets: Card[][] = [];

  // Tunnella (3 identical suit + rank cards in double/triple deck, or 2+ wildcard)
  for (const suit of SUITS) {
    for (const rank of MARRIAGE_ORDER) {
      const same = hand.filter((c) => c.suit === suit && c.rank === rank && !used.has(c.id));
      if (same.length >= 3) {
        const g = same.slice(0, 3);
        g.forEach((x) => used.add(x.id));
        tunnella.push(g);
      }
    }
  }

  // Pure sequences (3+ consecutive same suit)
  for (const suit of SUITS) {
    const suited = hand
      .filter((c) => c.suit === suit && !used.has(c.id))
      .sort((a, b) => MARRIAGE_ORDER.indexOf(a.rank) - MARRIAGE_ORDER.indexOf(b.rank));
    let run: Card[] = [];
    for (const c of suited) {
      if (run.length === 0) {
        run = [c];
      } else {
        const prev = run[run.length - 1];
        const prevIdx = MARRIAGE_ORDER.indexOf(prev.rank);
        const curIdx = MARRIAGE_ORDER.indexOf(c.rank);
        if (curIdx === prevIdx + 1) {
          run.push(c);
        } else if (curIdx !== prevIdx) {
          if (run.length >= 3) {
            pureSequences.push(run);
            run.forEach((x) => used.add(x.id));
          }
          run = [c];
        }
      }
    }
    if (run.length >= 3) {
      pureSequences.push(run);
      run.forEach((x) => used.add(x.id));
    }
  }

  // Sets (3+ of same rank, distinct suits)
  for (const rank of MARRIAGE_ORDER) {
    const group: Card[] = [];
    const seenSuits = new Set<Suit>();
    for (const c of hand) {
      if (!used.has(c.id) && c.rank === rank && !seenSuits.has(c.suit)) {
        seenSuits.add(c.suit);
        group.push(c);
      }
    }
    if (group.length >= 3) {
      const g = group.slice(0, 4);
      g.forEach((x) => used.add(x.id));
      sets.push(g);
    }
  }

  const deadwood = hand.filter((c) => !used.has(c.id) && !getMarriageMaalRole(c, tiplu));
  const maalPoints = hand.reduce((sum, c) => sum + (getMarriageMaalRole(c, tiplu)?.points ?? 0), 0);
  const meldCount = pureSequences.length + tunnella.length + sets.length;
  const canDeclare = hand.length === 21 && pureSequences.length + tunnella.length >= 3 && deadwood.length <= 3;

  return {pureSequences, tunnella, sets, deadwood, maalPoints, meldCount, canDeclare};
}

// Hazari (1000 Points): evaluate 3-card or 4-card group
export function evaluateHazariGroup(cards: Card[]): {tier: number; score: number; label: string; points: number} {
  if (cards.length < 3) return {tier: 1, score: 0, label: 'Incomplete', points: 0};
  // For 4 cards, evaluate best 3-card combination plus 4th card kicker
  let best = evalThreeCardsBase(cards.slice(0, 3));
  if (cards.length === 4) {
    const combos = [
      [cards[0], cards[1], cards[2]],
      [cards[0], cards[1], cards[3]],
      [cards[0], cards[2], cards[3]],
      [cards[1], cards[2], cards[3]],
    ];
    for (const combo of combos) {
      const ev = evalThreeCardsBase(combo);
      if (ev.score > best.score) best = ev;
    }
    const ranksAll = cards.map((c) => RANK_POWER[c.rank]);
    if (new Set(ranksAll).size === 1) {
      best = {tier: 7, score: 7_000_000 + ranksAll[0], label: 'Four-of-a-Kind'};
    }
  }
  const cardPts = cards.reduce(
    (s, c) => s + (['A', 'K', 'Q', 'J', '10'].includes(c.rank) ? 10 : 5),
    0,
  );
  return {...best, points: cardPts};
}

export function autoArrangeHazari(cards: Card[]): [Card[], Card[], Card[], Card[]] {
  const sorted = [...cards].sort((a, b) => RANK_POWER[b.rank] - RANK_POWER[a.rank]);
  // Put highest power cards in earlier 3-card slots & 4-card finish
  return [
    sorted.slice(0, 3),
    sorted.slice(3, 6),
    sorted.slice(6, 9),
    sorted.slice(9, 13),
  ];
}

// Chokdi deck builder: 4P -> 1 deck (52, 13 each), 6P -> 2 decks minus two 2s (102, 17 each), 8P -> 2 decks (104, 13 each)
export function createChokdiDeck(players: number): Card[] {
  if (players <= 4) {
    const ranks: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];
    const deck: Card[] = [];
    for (const suit of SUITS) {
      for (const rank of ranks) {
        deck.push({id: `${suit}-${rank}`, suit, rank});
      }
    }
    return deck;
  }
  const doubleDeck = createDoubleStandardDeck();
  if (players === 6) {
    // Remove two 2s (2♣ and 2♦ from second copy) -> 102 cards = 17 cards each
    return doubleDeck.filter((c) => c.id !== 'clubs-2-m2' && c.id !== 'diamonds-2-m2');
  }
  return doubleDeck;
}

export interface ChataayComboEval {
  valid: boolean;
  label: string;
  points: number;
}

// Chataay (Chatai): Evaluate 2-card Pair (10 pts) or 3-card Color (20), Sequence (40), Pure Sequence (60), Trail/Trio (100)
export function evaluateChataayCombo(cards: Card[]): ChataayComboEval {
  if (cards.length === 2) {
    if (cards[0].rank === cards[1].rank) {
      return {valid: true, label: `Pair of ${cards[0].rank}s (+10)`, points: 10};
    }
    return {valid: false, label: 'Select 2 matching ranks or 3-card combo', points: 0};
  }
  if (cards.length === 3) {
    const r0 = cards[0].rank;
    const r1 = cards[1].rank;
    const r2 = cards[2].rank;
    const sameSuit = cards[0].suit === cards[1].suit && cards[1].suit === cards[2].suit;
    const vals = cards.map((c) => RANK_POWER[c.rank]).sort((a, b) => a - b);
    const isSeq =
      (vals[0] + 1 === vals[1] && vals[1] + 1 === vals[2]) ||
      (vals[0] === 2 && vals[1] === 3 && vals[2] === 14);
    if (r0 === r1 && r1 === r2) {
      return {valid: true, label: `Trail / Trio of ${r0}s (+100)`, points: 100};
    }
    if (sameSuit && isSeq) {
      return {valid: true, label: 'Pure Sequence (+60)', points: 60};
    }
    if (isSeq) {
      return {valid: true, label: 'Sequence (+40)', points: 40};
    }
    if (sameSuit) {
      return {valid: true, label: 'Color / Flush (+20)', points: 20};
    }
    return {valid: false, label: 'Need Trio, Pure Seq, Sequence, or Color', points: 0};
  }
  return {valid: false, label: 'Pick 1–2 Hand + 1–2 Mat cards (2 or 3 total)', points: 0};
}

export function findBestChataayMove(
  hand: Card[],
  mat: Card[],
): {handCards: Card[]; matCards: Card[]; evalResult: ChataayComboEval} | null {
  let best: {handCards: Card[]; matCards: Card[]; evalResult: ChataayComboEval} | null = null;
  const check = (hCards: Card[], mCards: Card[]) => {
    const ev = evaluateChataayCombo([...hCards, ...mCards]);
    if (ev.valid && (!best || ev.points > best.evalResult.points)) {
      best = {handCards: hCards, matCards: mCards, evalResult: ev};
    }
  };
  // 1 hand + 1 mat (pair)
  for (const h of hand) {
    for (const m of mat) {
      check([h], [m]);
    }
  }
  // 1 hand + 2 mat (3-card combo)
  for (const h of hand) {
    for (let i = 0; i < mat.length; i++) {
      for (let j = i + 1; j < mat.length; j++) {
        check([h], [mat[i], mat[j]]);
      }
    }
  }
  // 2 hand + 1 mat (3-card combo)
  for (let i = 0; i < hand.length; i++) {
    for (let j = i + 1; j < hand.length; j++) {
      for (const m of mat) {
        check([hand[i], hand[j]], [m]);
      }
    }
  }
  return best;
}


