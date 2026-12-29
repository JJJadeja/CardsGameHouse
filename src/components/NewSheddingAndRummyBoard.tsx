import {CheckCircle2, Layers, Sparkles} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {
  type CardArrangeStyle,
  RANK_POWER,
  SUIT_SYMBOL,
  arrangeHandByStyle,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import type {AIDifficulty, Card, DeckCustomization, GameMode, Rank, Suit} from '../types/game';
import {
  playCardDeal,
  playCardSnap,
  playInvalidBuzz,
  playTrumpChime,
  triggerHaptic,
} from '../utils/feedback';
import {ArrangeHandBar} from './ArrangeHandBar';
import {PlayingCard, getSeatEntryDirection} from './PlayingCard';
import {ShowdownHandsStrip, type ShowdownHandEntry} from './ShowdownHandsStrip';

export type NewSheddingRummyMode =
  | 'palace'
  | 'bigtwo'
  | 'yaniv'
  | 'cribbage'
  | 'contractrummy'
  | 'canasta';

interface NewSheddingAndRummyBoardProps {
  gameMode: NewSheddingRummyMode;
  difficulty: AIDifficulty;
  playerName: string;
  seatLabels: string[];
  customization: DeckCustomization;
  resetSignal: number;
  onHoldRule: (note: string | null) => void;
  onMatchComplete: (won: boolean, gameMode: GameMode, chipDelta?: number) => void;
  onCharacterReact?: CharacterReactionCallback;
  onReturnLobby?: () => void;
}

// ── Palace Helpers ─────────────────────────────────────────────────────────────
function palaceRankValue(rank: Rank): number {
  if (rank === 'A') return 14;
  if (rank === '2') return 2;
  return RANK_POWER[rank];
}

function isPalaceLegal(card: Card, pile: Card[]): boolean {
  if (pile.length === 0) return true;
  if (card.rank === '2' || card.rank === '10' || card.rank === '8') return true;
  const top = pile[pile.length - 1];
  if (top.rank === '7') return palaceRankValue(card.rank) <= 7;
  if (top.rank === '2') return true;
  return palaceRankValue(card.rank) >= palaceRankValue(top.rank);
}

// ── Big Two Helpers ────────────────────────────────────────────────────────────
const BIG_TWO_SUIT_POWER: Record<Suit, number> = {
  diamonds: 1,
  clubs: 2,
  hearts: 3,
  spades: 4,
};

function bigTwoRankPower(rank: Rank): number {
  if (rank === '2') return 15;
  if (rank === 'A') return 14;
  return RANK_POWER[rank];
}

function bigTwoSinglePower(card: Card): number {
  return bigTwoRankPower(card.rank) * 10 + BIG_TWO_SUIT_POWER[card.suit];
}

interface BigTwoCombo {
  size: number; // 1, 2, 3, or 5
  tier: number; // 1=single/pair/trip, or 5-card 1..5
  keyPower: number;
  label: string;
}

function evaluateBigTwoCombo(cards: Card[]): BigTwoCombo | null {
  if (cards.length === 1) {
    return {
      size: 1,
      tier: 1,
      keyPower: bigTwoSinglePower(cards[0]),
      label: `${cards[0].rank}${SUIT_SYMBOL[cards[0].suit]}`,
    };
  }
  if (cards.length === 2 && cards[0].rank === cards[1].rank) {
    return {
      size: 2,
      tier: 1,
      keyPower: Math.max(...cards.map(bigTwoSinglePower)),
      label: `Pair ${cards[0].rank}s`,
    };
  }
  if (cards.length === 3 && cards.every((c) => c.rank === cards[0].rank)) {
    return {
      size: 3,
      tier: 1,
      keyPower: bigTwoRankPower(cards[0].rank) * 10,
      label: `Trips ${cards[0].rank}s`,
    };
  }
  if (cards.length === 5) {
    const flush = cards.every((c) => c.suit === cards[0].suit);
    const stdAsc = [...cards].map((c) => RANK_POWER[c.rank]).sort((a, b) => a - b);
    const isStraight =
      new Set(stdAsc).size === 5 &&
      (stdAsc[4] - stdAsc[0] === 4 || stdAsc.join(',') === '2,3,4,5,14');
    const counts = new Map<Rank, number>();
    for (const c of cards) counts.set(c.rank, (counts.get(c.rank) ?? 0) + 1);
    const groups = Array.from(counts.entries()).sort((a, b) => b[1] - a[1]);
    const highCard = Math.max(...cards.map(bigTwoSinglePower));

    if (flush && isStraight) return {size: 5, tier: 5, keyPower: 5000 + highCard, label: 'Straight Flush'};
    if (groups[0][1] === 4) return {size: 5, tier: 4, keyPower: 4000 + bigTwoRankPower(groups[0][0]) * 10, label: 'Four of a Kind'};
    if (groups[0][1] === 3 && groups[1]?.[1] === 2) {
      return {size: 5, tier: 3, keyPower: 3000 + bigTwoRankPower(groups[0][0]) * 10, label: 'Full House'};
    }
    if (flush) return {size: 5, tier: 2, keyPower: 2000 + highCard, label: 'Flush'};
    if (isStraight) return {size: 5, tier: 1, keyPower: 1000 + highCard, label: 'Straight'};
  }
  return null;
}

function beatsBigTwo(cand: BigTwoCombo, active: BigTwoCombo | null): boolean {
  if (!active) return true;
  if (cand.size !== active.size) return false;
  if (cand.tier !== active.tier) return cand.tier > active.tier;
  return cand.keyPower > active.keyPower;
}

// ── Yaniv Helpers ──────────────────────────────────────────────────────────────
function yanivCardValue(card: Card): number {
  if (card.rank === 'A') return 1;
  if (card.rank === 'J' || card.rank === 'Q' || card.rank === 'K') return 10;
  return Number(card.rank);
}

function isValidYanivDiscard(cards: Card[]): boolean {
  if (cards.length === 1) return true;
  if (cards.length >= 2 && cards.every((c) => c.rank === cards[0].rank)) return true;
  if (cards.length >= 3 && cards.every((c) => c.suit === cards[0].suit)) {
    const asc = [...cards].map((c) => RANK_POWER[c.rank]).sort((a, b) => a - b);
    for (let i = 1; i < asc.length; i++) {
      if (asc[i] !== asc[i - 1] + 1) return false;
    }
    return true;
  }
  return false;
}

// ── Cribbage Helpers ───────────────────────────────────────────────────────────
function cribPipValue(rank: Rank): number {
  if (rank === 'A') return 1;
  if (rank === 'J' || rank === 'Q' || rank === 'K') return 10;
  return Number(rank);
}

function scoreCribbagePegging(playedSeq: Card[], newSum: number): {pts: number; note: string} {
  let pts = 0;
  const notes: string[] = [];
  if (newSum === 15) {
    pts += 2;
    notes.push('Fifteen 2');
  }
  if (newSum === 31) {
    pts += 2;
    notes.push('Thirty-One +2');
  }
  const n = playedSeq.length;
  if (n >= 2) {
    let same = 1;
    for (let i = n - 2; i >= 0; i--) {
      if (playedSeq[i].rank === playedSeq[n - 1].rank) same++;
      else break;
    }
    if (same === 2) {
      pts += 2;
      notes.push('Pair +2');
    } else if (same === 3) {
      pts += 6;
      notes.push('Trips +6');
    } else if (same === 4) {
      pts += 12;
      notes.push('Quads +12');
    }
  }
  if (n >= 3) {
    for (let len = Math.min(5, n); len >= 3; len--) {
      const slice = playedSeq.slice(n - len).map((c) => RANK_POWER[c.rank]).sort((a, b) => a - b);
      const isRun = new Set(slice).size === len && slice[len - 1] - slice[0] === len - 1;
      if (isRun) {
        pts += len;
        notes.push(`Run of ${len} +${len}`);
        break;
      }
    }
  }
  return {pts, note: notes.join(' · ')};
}

function scoreCribbageHand(hand4: Card[], starter: Card): number {
  const five = [...hand4, starter];
  let pts = 0;
  // 15 combinations (2^5 - 1 subsets)
  for (let mask = 1; mask < 32; mask++) {
    let sum = 0;
    for (let i = 0; i < 5; i++) {
      if (mask & (1 << i)) sum += cribPipValue(five[i].rank);
    }
    if (sum === 15) pts += 2;
  }
  // Pairs
  for (let i = 0; i < 5; i++) {
    for (let j = i + 1; j < 5; j++) {
      if (five[i].rank === five[j].rank) pts += 2;
    }
  }
  // Flush (4 in hand same suit, or 5)
  if (hand4.every((c) => c.suit === hand4[0].suit)) {
    pts += starter.suit === hand4[0].suit ? 5 : 4;
  }
  // Nobs (J of starter suit in hand)
  if (hand4.some((c) => c.rank === 'J' && c.suit === starter.suit)) pts += 1;
  // Simple Run check (3/4/5 distinct ranks)
  const rankCounts = new Map<number, number>();
  for (const c of five) {
    const p = RANK_POWER[c.rank];
    rankCounts.set(p, (rankCounts.get(p) ?? 0) + 1);
  }
  const uniq = Array.from(rankCounts.keys()).sort((a, b) => a - b);
  let bestRun = 0;
  let i = 0;
  while (i < uniq.length) {
    let j = i;
    while (j + 1 < uniq.length && uniq[j + 1] === uniq[j] + 1) j++;
    const len = j - i + 1;
    if (len >= 3) {
      let mult = 1;
      for (let k = i; k <= j; k++) mult *= rankCounts.get(uniq[k]) ?? 1;
      bestRun += len * mult;
    }
    i = j + 1;
  }
  pts += bestRun;
  return pts;
}

// ── Rummy / Canasta Meld Validators ────────────────────────────────────────────
function isValidSetOrRun(cards: Card[], minLen: number, mode: 'set' | 'run' | 'either'): boolean {
  if (cards.length < minLen) return false;
  const isSet = cards.every((c) => c.rank === cards[0].rank);
  const sameSuit = cards.every((c) => c.suit === cards[0].suit);
  const asc = [...cards].map((c) => RANK_POWER[c.rank]).sort((a, b) => a - b);
  const isRun =
    sameSuit &&
    new Set(asc).size === cards.length &&
    asc.every((v, idx) => idx === 0 || v === asc[idx - 1] + 1);
  if (mode === 'set') return isSet;
  if (mode === 'run') return isRun;
  return isSet || isRun;
}

function canastaDeadwood(card: Card): number {
  if (card.rank === '2') return 20;
  if (card.rank === 'A') return 20;
  if (['8', '9', '10', 'J', 'Q', 'K'].includes(card.rank)) return 10;
  return 5;
}

function isValidCanastaMeld(cards: Card[]): boolean {
  if (cards.length < 3) return false;
  const naturals = cards.filter((c) => c.rank !== '2');
  const wilds = cards.length - naturals.length;
  if (naturals.length < 2 || wilds > 3) return false;
  return naturals.every((c) => c.rank === naturals[0].rank);
}

export function NewSheddingAndRummyBoard({
  gameMode,
  difficulty,
  playerName,
  seatLabels,
  customization,
  resetSignal,
  onHoldRule,
  onMatchComplete,
  onCharacterReact,
  onReturnLobby,
}: NewSheddingAndRummyBoardProps) {
  const seatCount = Math.max(2, seatLabels.length);
  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{
    won: boolean;
    headline: string;
    detail: string;
    showdownHands?: ShowdownHandEntry[];
  } | null>(null);

  const buildRmShowdown = (handsSnapshot: Card[][], winnerSeat: number): ShowdownHandEntry[] => {
    const cardPts = (c: Card): number => {
      if (c.rank === '2') return gameMode === 'canasta' ? 20 : 15;
      if (c.rank === 'A') return 15;
      if (['K', 'Q', 'J', '10', '9', '8'].includes(c.rank)) return 10;
      return gameMode === 'canasta' ? 5 : Number(c.rank) || 5;
    };
    return handsSnapshot
      .map((h, s) => {
        const pts = h.reduce((acc, c) => acc + cardPts(c), 0);
        const isWinner =
          gameMode === 'canasta' ? s % 2 === winnerSeat % 2 : s === winnerSeat;
        return {
          seat: s,
          entry: {
            name: seatLabels[s] ?? (s === 0 ? playerName : `Seat ${s + 1}`),
            cards: sortHand(h),
            scoreLabel: h.length === 0 ? 'Out! · 0 pts' : `-${pts} pts`,
            isWinner,
            subtitle:
              gameMode === 'canasta'
                ? s % 2 === 0
                  ? 'Your Team'
                  : 'Rivals'
                : `${h.length} card${h.length === 1 ? '' : 's'}`,
          } as ShowdownHandEntry,
        };
      })
      .sort((a, b) => Number(Boolean(b.entry.isWinner)) - Number(Boolean(a.entry.isWinner)) || a.seat - b.seat)
      .map((x) => x.entry);
  };
  const [selectedIds, setSelectedIds] = useState<string[]>([]);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('sets');
  const [replayTick, setReplayTick] = useState(0);
  const timerRef = useRef<number | null>(null);

  // ── Palace State ───────────────────────────────────────────────────────────
  const [palHands, setPalHands] = useState<Card[][]>([]);
  const [palUp, setPalUp] = useState<Card[][]>([]);
  const [palBlind, setPalBlind] = useState<Card[][]>([]);
  const [palStock, setPalStock] = useState<Card[]>([]);
  const [palPile, setPalPile] = useState<Card[]>([]);
  const [palTurn, setPalTurn] = useState(0);
  const [palLastActor, setPalLastActor] = useState<{seat: number; cardId: string; label: string} | null>(null);

  // ── Big Two State ──────────────────────────────────────────────────────────
  const [btHands, setBtHands] = useState<Card[][]>([]);
  const [btTablePlay, setBtTablePlay] = useState<{
    seat: number;
    cards: Card[];
    combo: BigTwoCombo;
  } | null>(null);
  const [btPasses, setBtPasses] = useState(0);
  const [btTurn, setBtTurn] = useState(0);

  // ── Yaniv State ────────────────────────────────────────────────────────────
  const [ynHands, setYnHands] = useState<Card[][]>([]);
  const [ynStock, setYnStock] = useState<Card[]>([]);
  const [ynDiscard, setYnDiscard] = useState<Card[]>([]);
  const [ynPrevDiscard, setYnPrevDiscard] = useState<Card | null>(null);
  const [ynStep, setYnStep] = useState<'discard' | 'draw'>('discard');
  const [ynTurn, setYnTurn] = useState(0);

  // ── Cribbage State ─────────────────────────────────────────────────────────
  const [crbPlayer, setCrbPlayer] = useState<Card[]>([]);
  const [crbBot, setCrbBot] = useState<Card[]>([]);
  const [crbCrib, setCrbCrib] = useState<Card[]>([]);
  const [crbStarter, setCrbStarter] = useState<Card | null>(null);
  const [crbPegPile, setCrbPegPile] = useState<Card[]>([]);
  const [crbPegSum, setCrbPegSum] = useState(0);
  const [crbPhase, setCrbPhase] = useState<'crib' | 'pegging' | 'showdown'>('crib');
  const [crbTurn, setCrbTurn] = useState(0);
  const [crbDealer, setCrbDealer] = useState<0 | 1>(0);
  const [crbScores, setCrbScores] = useState<[number, number]>([0, 0]);
  const [crbRoundHandSaved, setCrbRoundHandSaved] = useState<[Card[], Card[]]>([[], []]);

  // ── Contract Rummy & Canasta State ─────────────────────────────────────────
  const [rmHands, setRmHands] = useState<Card[][]>([]);
  const [rmStock, setRmStock] = useState<Card[]>([]);
  const [rmDiscard, setRmDiscard] = useState<Card[]>([]);
  const [rmMelds, setRmMelds] = useState<{owner: number; cards: Card[]; kind: string}[]>([]);
  const [rmTurn, setRmTurn] = useState(0);
  const [rmStep, setRmStep] = useState<'draw' | 'act'>('draw');
  const [rmContractRound, setRmContractRound] = useState<1 | 2 | 3>(1);
  const [rmScores, setRmScores] = useState<number[]>([]);
  const [rmLastActor, setRmLastActor] = useState<{seat: number; cardId: string; label: string} | null>(null);

  const clearTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  const setupCribbageRound = (nextDealer: 0 | 1, existingScores: [number, number]) => {
    const deck = shuffleDeck(createStandardDeck());
    setCrbPlayer(sortHand(deck.slice(0, 6)));
    setCrbBot(sortHand(deck.slice(6, 12)));
    setCrbStarter(deck[12]);
    setCrbCrib([]);
    setCrbPegPile([]);
    setCrbPegSum(0);
    setCrbDealer(nextDealer);
    setCrbPhase('crib');
    setCrbTurn(0);
    setCrbScores(existingScores);
    setSelectedIds([]);
    setBanner(
      `Cribbage (${existingScores[0]}–${existingScores[1]}) · Tap 2 cards to send to ${
        nextDealer === 0 ? 'Your' : `${seatLabels[1]}'s`
      } Crib.`,
    );
  };

  useEffect(() => {
    clearTimer();
    setSummary(null);
    setSelectedIds([]);
    onHoldRule(null);

    if (gameMode === 'palace') {
      const seats = Math.max(2, Math.min(5, seatCount));
      const deck = shuffleDeck(createStandardDeck());
      let cursor = 0;
      const blind: Card[][] = [];
      const up: Card[][] = [];
      const hand: Card[][] = [];
      for (let s = 0; s < seats; s++) {
        blind.push(deck.slice(cursor, cursor + 3));
        up.push(deck.slice(cursor + 3, cursor + 6));
        hand.push(sortHand(deck.slice(cursor + 6, cursor + 9)));
        cursor += 9;
      }
      setPalBlind(blind);
      setPalUp(up);
      setPalHands(hand);
      setPalStock(deck.slice(cursor));
      setPalPile([]);
      setPalTurn(0);
      setBanner('Palace · Play ≥ top rank (2=Reset, 7=Cap ≤7, 8=Skip, 10=Burn) or Pick Up.');
    } else if (gameMode === 'bigtwo') {
      const deck = shuffleDeck(createStandardDeck());
      const dealt = [0, 1, 2, 3].map((s) =>
        [...deck.slice(s * 13, (s + 1) * 13)].sort((a, b) => bigTwoSinglePower(a) - bigTwoSinglePower(b)),
      );
      const starter = Math.max(
        0,
        dealt.findIndex((h) => h.some((c) => c.suit === 'diamonds' && c.rank === '3')),
      );
      setBtHands(dealt);
      setBtTablePlay(null);
      setBtPasses(0);
      setBtTurn(starter);
      setBanner(
        starter === 0
          ? 'Big Two · You hold 3♦! Lead any Single, Pair, Triple, or 5-card Poker hand.'
          : `Big Two · ${seatLabels[starter]} holds 3♦ and leads first.`,
      );
    } else if (gameMode === 'yaniv') {
      const seats = Math.max(2, Math.min(5, seatCount));
      const deck = shuffleDeck(createStandardDeck());
      const dealt = Array.from({length: seats}, (_, s) =>
        sortHand(deck.slice(s * 5, (s + 1) * 5)),
      );
      const top = deck[seats * 5];
      setYnHands(dealt);
      setYnDiscard([top]);
      setYnPrevDiscard(top);
      setYnStock(deck.slice(seats * 5 + 1));
      setYnStep('discard');
      setYnTurn(0);
      setBanner('Yaniv · Select 1 card, matching Set, or 3+ Suit Run to discard, then Draw 1.');
    } else if (gameMode === 'cribbage') {
      setupCribbageRound(0, [0, 0]);
    } else if (gameMode === 'contractrummy') {
      const seats = Math.max(3, Math.min(5, seatCount));
      const d1 = createStandardDeck();
      const d2 = createStandardDeck().map((c) => ({...c, id: `d2-${c.id}`}));
      const deck = shuffleDeck([...d1, ...d2]);
      const dealt = Array.from({length: seats}, (_, s) =>
        sortHand(deck.slice(s * 10, (s + 1) * 10)),
      );
      setRmHands(dealt);
      setRmDiscard([deck[seats * 10]]);
      setRmStock(deck.slice(seats * 10 + 1));
      setRmMelds([]);
      setRmContractRound(1);
      setRmScores(Array(seats).fill(0));
      setRmStep('draw');
      setRmTurn(0);
      setBanner('Shanghai Contract R1 (2 Sets of 3+) · Draw from Stock or Discard to start.');
    } else if (gameMode === 'canasta') {
      const d1 = createStandardDeck();
      const d2 = createStandardDeck().map((c) => ({...c, id: `d2-${c.id}`}));
      const deck = shuffleDeck([...d1, ...d2]);
      const dealt = [0, 1, 2, 3].map((s) => sortHand(deck.slice(s * 11, (s + 1) * 11)));
      setRmHands(dealt);
      setRmDiscard([deck[44]]);
      setRmStock(deck.slice(45));
      setRmMelds([]);
      setRmScores([0, 0]);
      setRmStep('draw');
      setRmTurn(0);
      setBanner('Canasta (4P · 2s Wild) · Draw Stock/Pile, Meld 3+ Matching Ranks (7 = Canasta!), Discard 1.');
    }

    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, seatCount, difficulty, resetSignal, replayTick]);

  // ── PALACE BOT TURN ────────────────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'palace' || summary || palTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const seats = palHands.length;
      if (seats === 0) return;
      const hand = palHands[palTurn] ?? [];
      const up = palUp[palTurn] ?? [];
      const blind = palBlind[palTurn] ?? [];
      const source = hand.length > 0 ? 'hand' : up.length > 0 ? 'up' : 'blind';
      const pool = source === 'hand' ? hand : source === 'up' ? up : blind;

      if (pool.length === 0) {
        setSummary({
          won: false,
          headline: `${seatLabels[palTurn]} Cleared Palace First!`,
          detail: 'Rival emptied Hand, Armor, and Blind cards.',
        });
        onMatchComplete(false, 'palace');
        return;
      }

      const legal =
        source === 'blind'
          ? [pool[0]]
          : pool.filter((c) => isPalaceLegal(c, palPile));

      if (legal.length === 0) {
        const picked = [...hand, ...palPile];
        setPalHands((prev) => prev.map((h, i) => (i === palTurn ? sortHand(picked) : h)));
        setPalPile([]);
        setBanner(`${seatLabels[palTurn]} picked up ${palPile.length} pile cards.`);
        setPalTurn((palTurn + 1) % seats);
        return;
      }

      const chosen =
        source === 'blind'
          ? pool[0]
          : [...legal].sort((a, b) => palaceRankValue(a.rank) - palaceRankValue(b.rank))[0];

      if (source === 'blind' && !isPalaceLegal(chosen, palPile)) {
        const picked = [...hand, ...palPile, chosen];
        setPalBlind((prev) => prev.map((b, i) => (i === palTurn ? b.filter((c) => c.id !== chosen.id) : b)));
        setPalHands((prev) => prev.map((h, i) => (i === palTurn ? sortHand(picked) : h)));
        setPalPile([]);
        setBanner(`${seatLabels[palTurn]} flipped blind ${chosen.rank}${SUIT_SYMBOL[chosen.suit]} and picked up pile!`);
        setPalTurn((palTurn + 1) % seats);
        return;
      }

      const nextPile = chosen.rank === '10' ? [] : [...palPile, chosen];
      let nextStock = [...palStock];
      let nextHand = source === 'hand' ? hand.filter((c) => c.id !== chosen.id) : hand;
      while (source === 'hand' && nextHand.length < 3 && nextStock.length > 0) {
        nextHand = [...nextHand, nextStock.shift()!];
      }
      const nextUp = source === 'up' ? up.filter((c) => c.id !== chosen.id) : up;
      const nextBlind = source === 'blind' ? blind.filter((c) => c.id !== chosen.id) : blind;

      setPalHands((prev) => prev.map((h, i) => (i === palTurn ? sortHand(nextHand) : h)));
      setPalUp((prev) => prev.map((u, i) => (i === palTurn ? nextUp : u)));
      setPalBlind((prev) => prev.map((b, i) => (i === palTurn ? nextBlind : b)));
      setPalStock(nextStock);
      setPalPile(nextPile);
      setPalLastActor(
        nextPile.length > 0
          ? {
              seat: palTurn,
              cardId: chosen.id,
              label: `Played by ${seatLabels[palTurn]}`,
            }
          : null,
      );

      if (nextHand.length === 0 && nextUp.length === 0 && nextBlind.length === 0) {
        setSummary({
          won: false,
          headline: `${seatLabels[palTurn]} Won Palace!`,
          detail: 'All Hand, Face-Up, and Blind cards shed.',
        });
        onMatchComplete(false, 'palace');
        return;
      }

      const step = chosen.rank === '10' ? 0 : chosen.rank === '8' ? 2 : 1;
      setBanner(
        `${seatLabels[palTurn]} played ${chosen.rank}${SUIT_SYMBOL[chosen.suit]}${
          chosen.rank === '10' ? ' (Burn!)' : chosen.rank === '8' ? ' (Skip!)' : ''
        }`,
      );
      setPalTurn((palTurn + step) % seats);
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, palTurn, palHands, palUp, palBlind, palPile, summary]);

  const handlePalacePlay = (card: Card, layer: 'hand' | 'up' | 'blind') => {
    if (palTurn !== 0 || summary) return;
    if (layer === 'up' && (palHands[0].length > 0 || palStock.length > 0)) return;
    if (layer === 'blind' && (palHands[0].length > 0 || palUp[0].length > 0)) return;

    if (layer !== 'blind' && !isPalaceLegal(card, palPile)) {
      playInvalidBuzz(customization.soundEnabled);
      triggerHaptic('error', customization.hapticsEnabled);
      return;
    }

    if (layer === 'blind' && !isPalaceLegal(card, palPile)) {
      const picked = sortHand([...palHands[0], ...palPile, card]);
      setPalBlind((prev) => prev.map((b, i) => (i === 0 ? b.filter((c) => c.id !== card.id) : b)));
      setPalHands((prev) => prev.map((h, i) => (i === 0 ? picked : h)));
      setPalPile([]);
      playInvalidBuzz(customization.soundEnabled);
      setBanner(`Blind ${card.rank}${SUIT_SYMBOL[card.suit]} failed — picked up pile!`);
      setPalTurn(1 % palHands.length);
      return;
    }

    playCardSnap(customization.soundEnabled);
    const sameRankExtras =
      layer === 'hand' ? palHands[0].filter((c) => c.rank === card.rank && c.id !== card.id) : [];
    const playedGroup = [card, ...sameRankExtras];
    const nextPile = card.rank === '10' ? [] : [...palPile, ...playedGroup];
    const nextStock = [...palStock];
    let nextHand =
      layer === 'hand'
        ? palHands[0].filter((c) => !playedGroup.some((p) => p.id === c.id))
        : palHands[0];
    while (layer === 'hand' && nextHand.length < 3 && nextStock.length > 0) {
      nextHand = [...nextHand, nextStock.shift()!];
    }
    const nextUp = layer === 'up' ? palUp[0].filter((c) => c.id !== card.id) : palUp[0];
    const nextBlind = layer === 'blind' ? palBlind[0].filter((c) => c.id !== card.id) : palBlind[0];

    setPalHands((prev) => prev.map((h, i) => (i === 0 ? sortHand(nextHand) : h)));
    setPalUp((prev) => prev.map((u, i) => (i === 0 ? nextUp : u)));
    setPalBlind((prev) => prev.map((b, i) => (i === 0 ? nextBlind : b)));
    setPalStock(nextStock);
    setPalPile(nextPile);
    setPalLastActor(
      nextPile.length > 0
        ? {
            seat: 0,
            cardId: playedGroup[playedGroup.length - 1].id,
            label: `Played by ${playerName}`,
          }
        : null,
    );

    if (nextHand.length === 0 && nextUp.length === 0 && nextBlind.length === 0) {
      playTrumpChime(customization.soundEnabled);
      setSummary({
        won: true,
        headline: 'Palace Cleared!',
        detail: 'Emptied Hand, Armor, and Blind cards first!',
      });
      onMatchComplete(true, 'palace');
      return;
    }

    const step = card.rank === '10' ? 0 : card.rank === '8' ? 2 : 1;
    setBanner(
      `Played ${playedGroup.map((c) => c.rank + SUIT_SYMBOL[c.suit]).join('+')}${
        card.rank === '10' ? ' · Burned pile (Play again!)' : card.rank === '8' ? ' · Skipped next seat!' : ''
      }`,
    );
    setPalTurn((0 + step) % palHands.length);
  };

  // ── BIG TWO BOT TURN ───────────────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'bigtwo' || summary || btTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const hand = btHands[btTurn] ?? [];
      if (hand.length === 0) return;
      const activeCombo = btTablePlay?.combo ?? null;
      const targetSize = activeCombo?.size ?? 1;

      let playCards: Card[] | null = null;
      if (targetSize === 1) {
        const legal = hand.find((c) => beatsBigTwo(evaluateBigTwoCombo([c])!, activeCombo));
        if (legal) playCards = [legal];
      } else if (targetSize === 2) {
        for (let i = 0; i < hand.length - 1; i++) {
          if (hand[i].rank === hand[i + 1].rank) {
            const pair = [hand[i], hand[i + 1]];
            if (beatsBigTwo(evaluateBigTwoCombo(pair)!, activeCombo)) {
              playCards = pair;
              break;
            }
          }
        }
      } else if (targetSize === 3) {
        for (let i = 0; i < hand.length - 2; i++) {
          if (hand[i].rank === hand[i + 1].rank && hand[i + 1].rank === hand[i + 2].rank) {
            const trip = [hand[i], hand[i + 1], hand[i + 2]];
            if (beatsBigTwo(evaluateBigTwoCombo(trip)!, activeCombo)) {
              playCards = trip;
              break;
            }
          }
        }
      }

      if (playCards) {
        const combo = evaluateBigTwoCombo(playCards)!;
        const nextHand = hand.filter((c) => !playCards!.some((p) => p.id === c.id));
        setBtHands((prev) => prev.map((h, i) => (i === btTurn ? nextHand : h)));
        setBtTablePlay({seat: btTurn, cards: playCards, combo});
        setBtPasses(0);
        playCardDeal(customization.soundEnabled, 0);
        if (nextHand.length === 0) {
          setSummary({
            won: false,
            headline: `${seatLabels[btTurn]} Won Big Two!`,
            detail: `Finished with ${combo.label}.`,
          });
          onMatchComplete(false, 'bigtwo');
          return;
        }
        setBanner(`${seatLabels[btTurn]} played ${combo.label}.`);
        setBtTurn((btTurn + 1) % 4);
      } else {
        const nextPasses = btPasses + 1;
        if (nextPasses >= 3 && btTablePlay) {
          const controlSeat = btTablePlay.seat;
          setBtTablePlay(null);
          setBtPasses(0);
          setBanner(`${seatLabels[btTurn]} passed · ${seatLabels[controlSeat]} wins control!`);
          setBtTurn(controlSeat);
        } else {
          setBtPasses(nextPasses);
          setBanner(`${seatLabels[btTurn]} passed.`);
          setBtTurn((btTurn + 1) % 4);
        }
      }
    }, 1200);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, btTurn, btHands, btTablePlay, btPasses, summary]);

  const handleBigTwoPlay = () => {
    if (btTurn !== 0 || summary) return;
    const picked = (btHands[0] ?? []).filter((c) => selectedIds.includes(c.id));
    const combo = evaluateBigTwoCombo(picked);
    if (!combo || !beatsBigTwo(combo, btTablePlay?.combo ?? null)) {
      playInvalidBuzz(customization.soundEnabled);
      setBanner('Select a higher valid Single, Pair, Triple, or 5-card Poker hand.');
      return;
    }
    const nextHand = btHands[0].filter((c) => !selectedIds.includes(c.id));
    setBtHands((prev) => prev.map((h, i) => (i === 0 ? nextHand : h)));
    setBtTablePlay({seat: 0, cards: picked, combo});
    setBtPasses(0);
    setSelectedIds([]);
    playCardSnap(customization.soundEnabled);
    if (nextHand.length === 0) {
      playTrumpChime(customization.soundEnabled);
      setSummary({won: true, headline: 'Big Two Champion!', detail: `Cleared hand with ${combo.label}!`});
      onMatchComplete(true, 'bigtwo');
      return;
    }
    setBanner(`You played ${combo.label}!`);
    setBtTurn(1);
  };

  // ── YANIV BOT TURN ─────────────────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'yaniv' || summary || ynTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const hand = ynHands[ynTurn] ?? [];
      const sum = hand.reduce((s, c) => s + yanivCardValue(c), 0);
      if (sum <= 7 && Math.random() < 0.72) {
        // Bot calls Yaniv!
        const allSums = ynHands.map((h) => h.reduce((s, c) => s + yanivCardValue(c), 0));
        const assafBy = allSums.findIndex((v, idx) => idx !== ynTurn && v <= sum);
        const playerWon = assafBy === 0 || allSums[0] === Math.min(...allSums);
        setSummary({
          won: playerWon,
          headline: assafBy >= 0 ? `ASSAF! ${seatLabels[assafBy]} caught ${seatLabels[ynTurn]}!` : `${seatLabels[ynTurn]} Called Yaniv (${sum})!`,
          detail: allSums.map((v, i) => `${seatLabels[i]}: ${v}`).join(' · '),
        });
        onMatchComplete(playerWon, 'yaniv');
        return;
      }

      const sortedDesc = [...hand].sort((a, b) => yanivCardValue(b) - yanivCardValue(a));
      const drop = sortedDesc[0];
      const nextStock = [...ynStock];
      const drawn = nextStock.shift();
      const nextHand = sortHand(
        drawn ? [...hand.filter((c) => c.id !== drop.id), drawn] : hand.filter((c) => c.id !== drop.id),
      );
      setYnHands((prev) => prev.map((h, i) => (i === ynTurn ? nextHand : h)));
      setYnPrevDiscard(ynDiscard[ynDiscard.length - 1] ?? null);
      setYnDiscard((prev) => [...prev, drop]);
      setYnStock(nextStock);
      setBanner(`${seatLabels[ynTurn]} shed ${drop.rank}${SUIT_SYMBOL[drop.suit]} and drew 1.`);
      setYnTurn((ynTurn + 1) % ynHands.length);
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, ynTurn, ynHands, summary]);

  // ── CRIBBAGE BOT TURN ──────────────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'cribbage' || summary || crbPhase !== 'pegging' || crbTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const legal = crbBot.filter((c) => crbPegSum + cribPipValue(c.rank) <= 31);
      if (legal.length === 0) {
        const playerLegal = crbPlayer.some((c) => crbPegSum + cribPipValue(c.rank) <= 31);
        if (!playerLegal) {
          // Last card / Go +1 and reset count to 0
          const nextScores: [number, number] = [crbScores[0] + 1, crbScores[1]];
          setCrbScores(nextScores);
          setCrbPegSum(0);
          setCrbPegPile([]);
          if (crbPlayer.length === 0 && crbBot.length === 0) {
            finalizeCribbageShowdown(nextScores);
            return;
          }
          setBanner('Go (+1 to you) · Count resets to 0.');
          setCrbTurn(0);
        } else {
          setBanner(`${seatLabels[1]} says Go! Your turn.`);
          setCrbTurn(0);
        }
        return;
      }

      const chosen = legal[0];
      const nextSeq = [...crbPegPile, chosen];
      const newSum = crbPegSum + cribPipValue(chosen.rank);
      const peg = scoreCribbagePegging(nextSeq, newSum);
      const nextBot = crbBot.filter((c) => c.id !== chosen.id);
      const nextScores: [number, number] = [crbScores[0], crbScores[1] + peg.pts];
      setCrbBot(nextBot);
      setCrbPegPile(newSum === 31 ? [] : nextSeq);
      setCrbPegSum(newSum === 31 ? 0 : newSum);
      setCrbScores(nextScores);

      if (nextScores[1] >= 121) {
        setSummary({
          won: false,
          headline: `${seatLabels[1]} Pegged Out at 121!`,
          detail: `Final Cribbage Score: ${nextScores[0]} – ${nextScores[1]}`,
        });
        onMatchComplete(false, 'cribbage');
        return;
      }
      if (crbPlayer.length === 0 && nextBot.length === 0) {
        finalizeCribbageShowdown(nextScores);
        return;
      }
      setBanner(
        `${seatLabels[1]} pegged ${chosen.rank}${SUIT_SYMBOL[chosen.suit]} (Count ${newSum})${
          peg.note ? ` · ${peg.note}` : ''
        }`,
      );
      setCrbTurn(0);
    }, 1100);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, crbPhase, crbTurn, crbBot, crbPlayer, crbPegSum, summary]);

  const finalizeCribbageShowdown = (currentScores: [number, number]) => {
    if (!crbStarter) return;
    const pPts = scoreCribbageHand(crbRoundHandSaved[0], crbStarter);
    const bPts = scoreCribbageHand(crbRoundHandSaved[1], crbStarter);
    const cribPts = scoreCribbageHand(crbCrib, crbStarter);
    const nextScores: [number, number] = [
      currentScores[0] + pPts + (crbDealer === 0 ? cribPts : 0),
      currentScores[1] + bPts + (crbDealer === 1 ? cribPts : 0),
    ];
    setCrbScores(nextScores);
    setCrbPhase('showdown');
    if (nextScores[0] >= 121 || nextScores[1] >= 121) {
      const won = nextScores[0] >= nextScores[1];
      setSummary({
        won,
        headline: won ? 'Cribbage 121 Peg Victory!' : `${seatLabels[1]} Reached 121 First!`,
        detail: `Showdown: Hand +${pPts}, Bot +${bPts}, Crib +${cribPts} · Final ${nextScores[0]}–${nextScores[1]}`,
      });
      onMatchComplete(won, 'cribbage');
    } else {
      setBanner(
        `Showdown: Your Hand +${pPts}, ${seatLabels[1]} +${bPts}, Crib +${cribPts} (Total ${nextScores[0]}–${nextScores[1]}). Deal next hand!`,
      );
    }
  };

  // ── CONTRACT RUMMY & CANASTA BOT TURN ──────────────────────────────────────
  useEffect(() => {
    if ((gameMode !== 'contractrummy' && gameMode !== 'canasta') || summary || rmTurn === 0) {
      return;
    }
    timerRef.current = window.setTimeout(() => {
      const seats = rmHands.length;
      const hand = rmHands[rmTurn] ?? [];
      const nextStock = [...rmStock];
      const drawn = nextStock.shift();
      const updated = drawn ? [...hand, drawn] : [...hand];

      // Auto-meld valid 3+ group if bot has one in Canasta
      const nextMelds = [...rmMelds];
      let remaining = updated;
      if (gameMode === 'canasta') {
        const byRank = new Map<Rank, Card[]>();
        for (const c of updated) {
          if (c.rank === '2') continue;
          const arr = byRank.get(c.rank) ?? [];
          arr.push(c);
          byRank.set(c.rank, arr);
        }
        for (const [r, grp] of byRank.entries()) {
          if (grp.length >= 3) {
            nextMelds.push({owner: rmTurn, cards: grp, kind: `Set ${r}s`});
            remaining = remaining.filter((c) => c.rank !== r);
            break;
          }
        }
      }

      const discardCard = remaining[remaining.length - 1];
      const finalHand = discardCard ? remaining.filter((c) => c.id !== discardCard.id) : remaining;
      setRmHands((prev) => prev.map((h, i) => (i === rmTurn ? sortHand(finalHand) : h)));
      setRmMelds(nextMelds);
      if (discardCard) {
        setRmDiscard((prev) => [...prev, discardCard]);
        setRmLastActor({
          seat: rmTurn,
          cardId: discardCard.id,
          label: `Discarded by ${seatLabels[rmTurn]}`,
        });
      }
      setRmStock(nextStock);

      if (finalHand.length === 0 || nextStock.length === 0) {
        const won = rmScores[0] >= (rmScores[1] ?? 0);
        const snapshot = rmHands.map((h, i) => (i === rmTurn ? sortHand(finalHand) : h));
        setSummary({
          won,
          headline: `${seatLabels[rmTurn]} Closed the Deal`,
          detail: `Melds on table: ${nextMelds.length}.`,
          showdownHands: buildRmShowdown(snapshot, won ? 0 : rmTurn),
        });
        onMatchComplete(won, gameMode);
        return;
      }

      setBanner(
        `${seatLabels[rmTurn]} drew & discarded ${discardCard ? `${discardCard.rank}${SUIT_SYMBOL[discardCard.suit]}` : ''}.`,
      );
      setRmTurn((rmTurn + 1) % seats);
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, rmTurn, rmHands, rmStock, summary]);

  const activeHand: Card[] =
    gameMode === 'palace'
      ? palHands[0] ?? []
      : gameMode === 'bigtwo'
        ? btHands[0] ?? []
        : gameMode === 'yaniv'
          ? ynHands[0] ?? []
          : gameMode === 'cribbage'
            ? crbPlayer
            : rmHands[0] ?? [];

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-2.5 border-b border-white/10 text-xs">
        <span className="font-medium text-white/95">{banner}</span>
        {gameMode === 'palace' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Stock {palStock.length} · Pile {palPile.length}
          </span>
        )}
        {gameMode === 'yaniv' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Hand Total: {activeHand.reduce((s, c) => s + yanivCardValue(c), 0)} pts (≤7 calls Yaniv)
          </span>
        )}
        {gameMode === 'cribbage' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Pegs: You {crbScores[0]}/121 vs {seatLabels[1]} {crbScores[1]}/121
          </span>
        )}
        {(gameMode === 'contractrummy' || gameMode === 'canasta') && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            {gameMode === 'contractrummy'
              ? `Round ${rmContractRound}/3 · Deadwood ${rmScores[0] ?? 0}`
              : `Canastas: ${rmMelds.filter((m) => m.owner % 2 === 0 && m.cards.length >= 7).length} · Score ${rmScores[0] ?? 0}`}
          </span>
        )}
      </div>

      {/* PALACE BOARD */}
      {gameMode === 'palace' && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-center gap-6 py-2">
            <div className="flex flex-col items-center gap-1">
              <PlayingCard
                faceDown
                size="md"
                cardBack={customization.cardBack}
                roundedCorners={customization.roundedCorners}
              />
              <span className="text-[11px] text-white/75">Stock ({palStock.length})</span>
            </div>
            <div className="flex flex-col items-center gap-1">
              {palPile.length > 0 ? (
                (() => {
                  const topPal = palPile[palPile.length - 1];
                  const activePal = palLastActor?.cardId === topPal.id ? palLastActor : null;
                  return (
                    <PlayingCard
                      key={topPal.id}
                      card={topPal}
                      size="md"
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      entryDirection={
                        activePal ? getSeatEntryDirection(activePal.seat, seatCount) : 'deck'
                      }
                      isLatestPlay={Boolean(activePal)}
                    />
                  );
                })()
              ) : (
                <div className="w-16 h-24 rounded-xl border border-dashed border-white/30 flex items-center justify-center text-[11px] text-white/60">
                  Empty
                </div>
              )}
              <span className="text-[11px] text-[#F3D785]">Center Pile ({palPile.length})</span>
              {palPile.length > 0 && palLastActor?.cardId === palPile[palPile.length - 1].id && (
                <span className="text-[11px] font-semibold text-[#F3D785]">
                  {palLastActor.label}
                </span>
              )}
            </div>
          </div>

          <div className="p-2.5 rounded-xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3 text-xs">
              <span className="text-white/80">Your Armor:</span>
              {(palUp[0] ?? []).map((c) => (
                <PlayingCard
                  key={c.id}
                  card={c}
                  size="sm"
                  cardFace={customization.cardFace}
                  playable={palTurn === 0 && palHands[0]?.length === 0 && palStock.length === 0}
                  onClick={() => handlePalacePlay(c, 'up')}
                />
              ))}
              {(palBlind[0] ?? []).map((c) => (
                <PlayingCard
                  key={c.id}
                  faceDown
                  size="sm"
                  cardBack={customization.cardBack}
                  playable={
                    palTurn === 0 && palHands[0]?.length === 0 && palUp[0]?.length === 0
                  }
                  onClick={() => handlePalacePlay(c, 'blind')}
                />
              ))}
            </div>
            {palTurn === 0 && palPile.length > 0 && !summary && (
              <button
                type="button"
                onClick={() => {
                  const picked = sortHand([...(palHands[0] ?? []), ...palPile]);
                  setPalHands((prev) => prev.map((h, i) => (i === 0 ? picked : h)));
                  setPalPile([]);
                  setBanner(`Picked up ${palPile.length} pile cards.`);
                  setPalTurn(1 % palHands.length);
                }}
                className="px-3 py-1.5 bg-white/15 hover:bg-white/25 text-white text-xs font-semibold rounded-lg cursor-pointer"
              >
                Pick Up Pile ({palPile.length})
              </button>
            )}
          </div>
        </div>
      )}

      {/* BIG TWO CENTER TABLE */}
      {gameMode === 'bigtwo' && (
        <div className="py-3 flex flex-col items-center gap-3">
          <div className="min-h-[112px] flex flex-col items-center justify-center gap-2">
            {btTablePlay ? (
              <>
                <div className="flex items-center justify-center gap-2">
                  {btTablePlay.cards.map((c) => (
                    <PlayingCard
                      key={c.id}
                      card={c}
                      size="md"
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      entryDirection={getSeatEntryDirection(btTablePlay.seat, 4)}
                      isLatestPlay
                    />
                  ))}
                </div>
                <span className="text-[11px] font-semibold text-[#F3D785]">
                  Played by {btTablePlay.seat === 0 ? playerName : seatLabels[btTablePlay.seat]} · {btTablePlay.combo.label}
                </span>
              </>
            ) : (
              <span className="text-xs text-white/65">Open Table · Lead any Single, Pair, Triple, or 5-Card Hand</span>
            )}
          </div>
          {btTurn === 0 && !summary && (
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={selectedIds.length === 0}
                onClick={handleBigTwoPlay}
                className="px-4 py-2 bg-[#EED27E] disabled:opacity-40 text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
              >
                Play Selected ({selectedIds.length})
              </button>
              {btTablePlay && btTablePlay.seat !== 0 && (
                <button
                  type="button"
                  onClick={() => {
                    setSelectedIds([]);
                    const np = btPasses + 1;
                    if (np >= 3) {
                      const ctrl = btTablePlay.seat;
                      setBtTablePlay(null);
                      setBtPasses(0);
                      setBtTurn(ctrl);
                    } else {
                      setBtPasses(np);
                      setBtTurn(1);
                    }
                  }}
                  className="px-4 py-2 bg-white/15 text-white text-xs font-bold rounded-xl cursor-pointer"
                >
                  Pass
                </button>
              )}
            </div>
          )}
        </div>
      )}

      {/* YANIV CENTER */}
      {gameMode === 'yaniv' && (
        <div className="py-3 flex flex-col items-center gap-3">
          <div className="flex items-center justify-center gap-6">
            <div className="flex flex-col items-center gap-1">
              <PlayingCard
                faceDown
                size="md"
                cardBack={customization.cardBack}
                playable={ynTurn === 0 && ynStep === 'draw'}
                onClick={() => {
                  if (ynTurn !== 0 || ynStep !== 'draw') return;
                  const nextStock = [...ynStock];
                  const drawn = nextStock.shift();
                  if (drawn) {
                    setYnHands((prev) =>
                      prev.map((h, i) => (i === 0 ? sortHand([...h, drawn]) : h)),
                    );
                    setYnStock(nextStock);
                  }
                  setYnStep('discard');
                  setYnTurn(1 % ynHands.length);
                  playCardDeal(customization.soundEnabled, 0);
                }}
              />
              <span className="text-[11px] text-white/75">Stock ({ynStock.length})</span>
            </div>
            {ynPrevDiscard && (
              <div className="flex flex-col items-center gap-1">
                <PlayingCard
                  card={ynPrevDiscard}
                  size="md"
                  cardFace={customization.cardFace}
                  playable={ynTurn === 0 && ynStep === 'draw'}
                  onClick={() => {
                    if (ynTurn !== 0 || ynStep !== 'draw') return;
                    setYnHands((prev) =>
                      prev.map((h, i) => (i === 0 ? sortHand([...h, ynPrevDiscard]) : h)),
                    );
                    setYnStep('discard');
                    setYnTurn(1 % ynHands.length);
                    playCardSnap(customization.soundEnabled);
                  }}
                />
                <span className="text-[11px] text-[#F3D785]">
                  {ynStep === 'draw' ? 'Tap to Take Prev' : 'Open Discard'}
                </span>
              </div>
            )}
          </div>

          {ynTurn === 0 && !summary && (
            <div className="flex flex-wrap items-center gap-2">
              {ynStep === 'discard' && (
                <>
                  <button
                    type="button"
                    disabled={selectedIds.length === 0}
                    onClick={() => {
                      const picked = activeHand.filter((c) => selectedIds.includes(c.id));
                      if (!isValidYanivDiscard(picked)) {
                        playInvalidBuzz(customization.soundEnabled);
                        setBanner('Pick 1 card, same-rank Set, or 3+ same-suit Sequence.');
                        return;
                      }
                      const prevTop = ynDiscard[ynDiscard.length - 1] ?? null;
                      setYnPrevDiscard(prevTop);
                      setYnDiscard((prev) => [...prev, ...picked]);
                      setYnHands((prev) =>
                        prev.map((h, i) =>
                          i === 0 ? h.filter((c) => !selectedIds.includes(c.id)) : h,
                        ),
                      );
                      setSelectedIds([]);
                      setYnStep('draw');
                      playCardSnap(customization.soundEnabled);
                      setBanner('Now draw 1 card from Stock or Previous Discard.');
                    }}
                    className="px-4 py-2 bg-[#EED27E] disabled:opacity-40 text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
                  >
                    Discard Selected ({selectedIds.length})
                  </button>
                  {activeHand.reduce((s, c) => s + yanivCardValue(c), 0) <= 7 && (
                    <button
                      type="button"
                      onClick={() => {
                        const mySum = activeHand.reduce((s, c) => s + yanivCardValue(c), 0);
                        const allSums = ynHands.map((h) =>
                          h.reduce((s, c) => s + yanivCardValue(c), 0),
                        );
                        const assafSeat = allSums.findIndex((v, i) => i !== 0 && v <= mySum);
                        const won = assafSeat < 0;
                        playTrumpChime(customization.soundEnabled);
                        setSummary({
                          won,
                          headline: won ? `YANIV! Won with ${mySum} pts!` : `ASSAF! ${seatLabels[assafSeat]} held ${allSums[assafSeat]}!`,
                          detail: allSums.map((v, i) => `${seatLabels[i]}: ${v}`).join(' · '),
                        });
                        onMatchComplete(won, 'yaniv');
                      }}
                      className="px-4 py-2 bg-emerald-400 text-slate-950 text-xs font-bold rounded-xl cursor-pointer inline-flex items-center gap-1"
                    >
                      <Sparkles className="w-3.5 h-3.5" /> Call YANIV!
                    </button>
                  )}
                </>
              )}
            </div>
          )}
        </div>
      )}

      {/* CRIBBAGE PEGBOARD & COUNT */}
      {gameMode === 'cribbage' && (
        <div className="space-y-3">
          <div className="p-3 rounded-xl bg-black/30 border border-[#EED27E]/35 space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="text-[#F3D785] font-bold">
                Cribbage Pegboard · Count: {crbPegSum} / 31
              </span>
              {crbStarter && crbPhase !== 'crib' && (
                <span className="text-white/85">
                  Starter Cut: {crbStarter.rank}
                  {SUIT_SYMBOL[crbStarter.suit]}
                </span>
              )}
            </div>
            <div className="flex flex-wrap items-center gap-2 min-h-[78px]">
              {crbPegPile.map((c, idx) => (
                <PlayingCard
                  key={`${c.id}-${idx}`}
                  card={c}
                  size="sm"
                  cardFace={customization.cardFace}
                  isLatestPlay={idx === crbPegPile.length - 1}
                />
              ))}
              {crbPegPile.length === 0 && (
                <span className="text-xs text-white/60">
                  {crbPhase === 'crib'
                    ? 'Select 2 cards below to send to Crib.'
                    : crbPhase === 'showdown'
                      ? 'Showdown tallied!'
                      : 'Pegging pile clear (Count 0).'}
                </span>
              )}
            </div>
            {crbPhase === 'crib' && (
              <button
                type="button"
                disabled={selectedIds.length !== 2}
                onClick={() => {
                  const chosen = crbPlayer.filter((c) => selectedIds.includes(c.id));
                  const keepP = crbPlayer.filter((c) => !selectedIds.includes(c.id));
                  const botDrop = [...crbBot].sort((a, b) => cribPipValue(b.rank) - cribPipValue(a.rank)).slice(0, 2);
                  const keepB = crbBot.filter((c) => !botDrop.some((d) => d.id === c.id));
                  setCrbPlayer(keepP);
                  setCrbBot(keepB);
                  setCrbCrib([...chosen, ...botDrop]);
                  setCrbRoundHandSaved([keepP, keepB]);
                  setCrbPhase('pegging');
                  setCrbTurn(crbDealer === 0 ? 1 : 0);
                  setSelectedIds([]);
                  setBanner('Starter cut! Pegging phase started — keep sum ≤ 31.');
                }}
                className="px-4 py-2 bg-[#EED27E] disabled:opacity-40 text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
              >
                Send 2 to Crib ({selectedIds.length}/2)
              </button>
            )}
            {crbPhase === 'pegging' &&
              crbTurn === 0 &&
              crbPlayer.length > 0 &&
              crbPlayer.every((c) => crbPegSum + cribPipValue(c.rank) > 31) && (
                <button
                  type="button"
                  onClick={() => {
                    const botCanPlay = crbBot.some((c) => crbPegSum + cribPipValue(c.rank) <= 31);
                    if (!botCanPlay) {
                      const nextScores: [number, number] = [crbScores[0], crbScores[1] + 1];
                      setCrbScores(nextScores);
                      setCrbPegSum(0);
                      setCrbPegPile([]);
                      setCrbTurn(1);
                    } else {
                      setCrbTurn(1);
                    }
                  }}
                  className="px-3.5 py-1.5 bg-white/15 text-white text-xs font-bold rounded-lg cursor-pointer"
                >
                  Say Go (Count Reset)
                </button>
              )}
            {crbPhase === 'showdown' && !summary && (
              <button
                type="button"
                onClick={() => setupCribbageRound(crbDealer === 0 ? 1 : 0, crbScores)}
                className="px-4 py-2 bg-[#EED27E] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
              >
                Deal Next Cribbage Hand
              </button>
            )}
          </div>
        </div>
      )}

      {/* CONTRACT RUMMY & CANASTA TABLE */}
      {(gameMode === 'contractrummy' || gameMode === 'canasta') && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-center gap-6 py-2">
            <div className="flex flex-col items-center gap-1">
              <PlayingCard
                faceDown
                size="md"
                cardBack={customization.cardBack}
                playable={rmTurn === 0 && rmStep === 'draw'}
                onClick={() => {
                  if (rmTurn !== 0 || rmStep !== 'draw') return;
                  const nextStock = [...rmStock];
                  const drawn = nextStock.shift();
                  if (drawn) {
                    setRmHands((prev) =>
                      prev.map((h, i) => (i === 0 ? sortHand([...h, drawn]) : h)),
                    );
                    setRmStock(nextStock);
                  }
                  setRmStep('act');
                  playCardDeal(customization.soundEnabled, 0);
                  setBanner('Meld valid groups or select 1 card to Discard.');
                }}
              />
              <span className="text-[11px] text-white/75">Stock ({rmStock.length})</span>
            </div>
            {rmDiscard.length > 0 && (() => {
              const topRm = rmDiscard[rmDiscard.length - 1];
              const activeRm = rmLastActor?.cardId === topRm.id ? rmLastActor : null;
              return (
                <div className="flex flex-col items-center gap-1">
                  <PlayingCard
                    key={topRm.id}
                    card={topRm}
                    size="md"
                    cardFace={customization.cardFace}
                    playable={rmTurn === 0 && rmStep === 'draw'}
                    entryDirection={
                      activeRm ? getSeatEntryDirection(activeRm.seat, seatCount) : 'deck'
                    }
                    isLatestPlay={Boolean(activeRm)}
                    onClick={() => {
                      if (rmTurn !== 0 || rmStep !== 'draw') return;
                      const takeCards =
                        gameMode === 'canasta' ? rmDiscard : [rmDiscard[rmDiscard.length - 1]];
                      const nextDiscard = gameMode === 'canasta' ? [] : rmDiscard.slice(0, -1);
                      setRmHands((prev) =>
                        prev.map((h, i) => (i === 0 ? sortHand([...h, ...takeCards]) : h)),
                      );
                      setRmDiscard(nextDiscard);
                      setRmStep('act');
                      playCardSnap(customization.soundEnabled);
                    }}
                  />
                  <span className="text-[11px] text-[#F3D785]">
                    Discard Pile ({rmDiscard.length})
                  </span>
                  {activeRm && (
                    <span className="text-[11px] font-semibold text-[#F3D785]">{activeRm.label}</span>
                  )}
                </div>
              );
            })()}
          </div>

          {rmMelds.length > 0 && (
            <div className="p-2.5 rounded-xl bg-black/25 border border-white/10 flex flex-wrap gap-2">
              {rmMelds.map((m, idx) => (
                <button
                  key={idx}
                  type="button"
                  onClick={() => {
                    if (rmTurn !== 0 || rmStep !== 'act' || selectedIds.length === 0) return;
                    const picked = activeHand.filter((c) => selectedIds.includes(c.id));
                    const merged = [...m.cards, ...picked];
                    const ok =
                      gameMode === 'canasta'
                        ? isValidCanastaMeld(merged)
                        : isValidSetOrRun(merged, 3, 'either');
                    if (!ok) {
                      playInvalidBuzz(customization.soundEnabled);
                      return;
                    }
                    setRmMelds((prev) =>
                      prev.map((x, i) => (i === idx ? {...x, cards: merged} : x)),
                    );
                    setRmHands((prev) =>
                      prev.map((h, i) =>
                        i === 0 ? h.filter((c) => !selectedIds.includes(c.id)) : h,
                      ),
                    );
                    setSelectedIds([]);
                    playTrumpChime(customization.soundEnabled);
                  }}
                  className="px-2.5 py-1.5 rounded-lg bg-emerald-950/70 border border-emerald-400/35 text-[11px] text-white cursor-pointer"
                >
                  <Layers className="w-3 h-3 inline mr-1 text-[#EED27E]" />
                  {m.kind}: {m.cards.map((c) => `${c.rank}${SUIT_SYMBOL[c.suit]}`).join(' ')}
                  {gameMode === 'canasta' && m.cards.length >= 7 ? ' ★ CANASTA!' : ''}
                </button>
              ))}
            </div>
          )}

          {rmTurn === 0 && rmStep === 'act' && !summary && (
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                disabled={selectedIds.length < 3}
                onClick={() => {
                  const picked = activeHand.filter((c) => selectedIds.includes(c.id));
                  const ok =
                    gameMode === 'canasta'
                      ? isValidCanastaMeld(picked)
                      : isValidSetOrRun(
                          picked,
                          rmContractRound === 1 ? 3 : 4,
                          rmContractRound === 1 ? 'set' : rmContractRound === 3 ? 'run' : 'either',
                        );
                  if (!ok) {
                    playInvalidBuzz(customization.soundEnabled);
                    setBanner(
                      gameMode === 'canasta'
                        ? 'Canasta meld needs 3+ matching rank cards (2s wild).'
                        : 'Select a valid Set (3+) or Run (4+) for this Contract round!',
                    );
                    return;
                  }
                  const bonus =
                    gameMode === 'canasta'
                      ? picked.reduce((s, c) => s + canastaDeadwood(c), 0) +
                        (picked.length >= 7 ? (picked.some((c) => c.rank === '2') ? 300 : 500) : 0)
                      : 0;
                  setRmMelds((prev) => [
                    ...prev,
                    {owner: 0, cards: picked, kind: `Meld ${picked[0].rank}`},
                  ]);
                  if (gameMode === 'canasta') {
                    setRmScores((prev) => prev.map((s, i) => (i === 0 ? s + bonus : s)));
                  }
                  setRmHands((prev) =>
                    prev.map((h, i) =>
                      i === 0 ? h.filter((c) => !selectedIds.includes(c.id)) : h,
                    ),
                  );
                  setSelectedIds([]);
                  playTrumpChime(customization.soundEnabled);
                }}
                className="px-3.5 py-2 bg-emerald-400 disabled:opacity-40 text-slate-950 text-xs font-bold rounded-xl cursor-pointer inline-flex items-center gap-1"
              >
                <CheckCircle2 className="w-3.5 h-3.5" /> Lay Down Meld ({selectedIds.length})
              </button>
              <button
                type="button"
                disabled={selectedIds.length !== 1}
                onClick={() => {
                  const drop = activeHand.find((c) => c.id === selectedIds[0]);
                  if (!drop) return;
                  const nextHand = activeHand.filter((c) => c.id !== drop.id);
                  setRmHands((prev) => prev.map((h, i) => (i === 0 ? nextHand : h)));
                  setRmDiscard((prev) => [...prev, drop]);
                  setSelectedIds([]);
                  setRmStep('draw');
                  playCardSnap(customization.soundEnabled);

                  if (nextHand.length === 0) {
                    if (gameMode === 'contractrummy' && rmContractRound < 3) {
                      const nextR = (rmContractRound + 1) as 2 | 3;
                      const d1 = createStandardDeck();
                      const d2 = createStandardDeck().map((c) => ({...c, id: `d2-${c.id}`}));
                      const deck = shuffleDeck([...d1, ...d2]);
                      const dealt = Array.from({length: rmHands.length}, (_, s) =>
                        sortHand(deck.slice(s * 10, (s + 1) * 10)),
                      );
                      setRmHands(dealt);
                      setRmDiscard([deck[rmHands.length * 10]]);
                      setRmStock(deck.slice(rmHands.length * 10 + 1));
                      setRmMelds([]);
                      setRmContractRound(nextR);
                      setBanner(`Round ${nextR} Contract started!`);
                      return;
                    }
                    const snapshot = rmHands.map((h, i) => (i === 0 ? nextHand : h));
                    setSummary({
                      won: true,
                      headline: gameMode === 'canasta' ? 'Canasta Partnership Victory!' : 'Shanghai Contract Cleared!',
                      detail: 'You went out first and swept the round!',
                      showdownHands: buildRmShowdown(snapshot, 0),
                    });
                    onMatchComplete(true, gameMode);
                    return;
                  }
                  setRmTurn(1 % rmHands.length);
                }}
                className="px-4 py-2 bg-[#EED27E] disabled:opacity-40 text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
              >
                Discard Selected (1)
              </button>
            </div>
          )}
        </div>
      )}

      {/* PLAYER HAND DOCK */}
      <div className="pt-3 border-t border-white/10 space-y-2">
        <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
          <span className="font-semibold text-white">{playerName}&apos;s Hand</span>
          <div className="flex items-center gap-3">
            <ArrangeHandBar
              styles={['sets', 'sequences', 'color', 'rank']}
              activeStyle={arrangeStyle}
              onArrange={(style) => {
                setArrangeStyle(style);
                const sortFn = (h: Card[]) => arrangeHandByStyle(h, style);
                if (gameMode === 'palace') setPalHands((p) => p.map((h, i) => (i === 0 ? sortFn(h) : h)));
                else if (gameMode === 'bigtwo') setBtHands((p) => p.map((h, i) => (i === 0 ? sortFn(h) : h)));
                else if (gameMode === 'yaniv') setYnHands((p) => p.map((h, i) => (i === 0 ? sortFn(h) : h)));
                else if (gameMode === 'cribbage') setCrbPlayer((p) => sortFn(p));
                else setRmHands((p) => p.map((h, i) => (i === 0 ? sortFn(h) : h)));
                playCardSnap(customization.soundEnabled);
              }}
            />
            <span className="text-white/75 tabular-nums">{activeHand.length} cards</span>
          </div>
        </div>
        <div className="flex items-center -space-x-2 sm:-space-x-1.5 overflow-x-auto pb-2 pt-3 px-2">
          {activeHand.map((card, idx) => {
            const isSel = selectedIds.includes(card.id);
            const isCribbagePeg =
              gameMode === 'cribbage' &&
              crbPhase === 'pegging' &&
              crbTurn === 0 &&
              crbPegSum + cribPipValue(card.rank) <= 31;
            const isPalacePlayable =
              gameMode === 'palace' && palTurn === 0 && isPalaceLegal(card, palPile);

            const handleTap = () => {
              if (gameMode === 'palace') {
                handlePalacePlay(card, 'hand');
              } else if (gameMode === 'cribbage' && crbPhase === 'pegging') {
                if (!isCribbagePeg) {
                  playInvalidBuzz(customization.soundEnabled);
                  return;
                }
                const nextSeq = [...crbPegPile, card];
                const newSum = crbPegSum + cribPipValue(card.rank);
                const peg = scoreCribbagePegging(nextSeq, newSum);
                const nextPlayer = crbPlayer.filter((c) => c.id !== card.id);
                const nextScores: [number, number] = [crbScores[0] + peg.pts, crbScores[1]];
                setCrbPlayer(nextPlayer);
                setCrbPegPile(newSum === 31 ? [] : nextSeq);
                setCrbPegSum(newSum === 31 ? 0 : newSum);
                setCrbScores(nextScores);
                playCardSnap(customization.soundEnabled);
                if (nextScores[0] >= 121) {
                  setSummary({
                    won: true,
                    headline: 'Cribbage 121 Peg Victory!',
                    detail: `Final Score ${nextScores[0]} – ${nextScores[1]}`,
                  });
                  onMatchComplete(true, 'cribbage');
                  return;
                }
                if (nextPlayer.length === 0 && crbBot.length === 0) {
                  finalizeCribbageShowdown(nextScores);
                  return;
                }
                setBanner(
                  `Pegged ${card.rank}${SUIT_SYMBOL[card.suit]} (Count ${newSum})${
                    peg.note ? ` · ${peg.note}` : ''
                  }`,
                );
                setCrbTurn(1);
              } else {
                setSelectedIds((prev) =>
                  prev.includes(card.id) ? prev.filter((x) => x !== card.id) : [...prev, card.id],
                );
              }
            };

            return (
              <PlayingCard
                key={card.id}
                card={card}
                cardBack={customization.cardBack}
                cardFace={customization.cardFace}
                largeIndex={customization.largeIndex}
                roundedCorners={customization.roundedCorners}
                selected={isSel}
                playable={
                  gameMode === 'palace'
                    ? isPalacePlayable
                    : gameMode === 'cribbage' && crbPhase === 'pegging'
                      ? isCribbagePeg
                      : true
                }
                dealIndex={idx}
                onClick={handleTap}
                onSwipeUp={() => {
                  if (gameMode === 'palace' || (gameMode === 'cribbage' && crbPhase === 'pegging')) {
                    handleTap();
                  }
                }}
                onLongPress={() => {
                  triggerHaptic('tap', customization.hapticsEnabled);
                  onHoldRule(describeCardInGame(card, gameMode, null, 'spades', true));
                }}
              />
            );
          })}
        </div>
      </div>

      {summary && (
        <div className="p-4 rounded-xl bg-black/50 border border-[#EED27E]/60 text-center space-y-3">
          <div className="text-xs font-bold text-[#EED27E]">
            {summary.won ? 'Match Victory' : 'Match Complete'}
          </div>
          <div className="text-base font-bold text-white">{summary.headline}</div>
          <div className="text-xs text-emerald-100/80">{summary.detail}</div>
          {summary.showdownHands && summary.showdownHands.length > 0 && (
            <ShowdownHandsStrip
              entries={summary.showdownHands}
              cardFace={customization.cardFace}
            />
          )}
          <div className="flex flex-wrap items-center justify-center gap-2.5">
            <button
              type="button"
              onClick={() => setReplayTick((t) => t + 1)}
              className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
            >
              Play Again
            </button>
            {onReturnLobby && (
              <button
                type="button"
                onClick={onReturnLobby}
                className="px-4 py-2 rounded-xl bg-white/15 hover:bg-white/25 text-white text-xs font-bold cursor-pointer"
              >
                Exit to Lobby
              </button>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
