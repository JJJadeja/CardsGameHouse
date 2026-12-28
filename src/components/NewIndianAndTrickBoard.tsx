import {Crown, Eye, Sparkles} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {chooseWhistBotCard, getLegalWhistCards, type TrickPlay} from '../engine/aiBot';
import {
  type CardArrangeStyle,
  RANK_POWER,
  SUIT_LABEL,
  SUIT_SYMBOL,
  SUITS,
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

export type NewIndianTrickMode =
  | 'kaaliteeri'
  | 'seep'
  | 'bidwhist'
  | 'minibridge'
  | 'sevenupdown'
  | 'threecardpoker'
  | 'omaha';

interface NewIndianAndTrickBoardProps {
  gameMode: NewIndianTrickMode;
  difficulty: AIDifficulty;
  playerName: string;
  seatLabels: string[];
  chips: number;
  customization: DeckCustomization;
  easyConfirmMode: 'one_tap' | 'confirm';
  resetSignal: number;
  onHoldRule: (note: string | null) => void;
  onMatchComplete: (won: boolean, gameMode: GameMode, chipDelta?: number) => void;
  onCharacterReact?: CharacterReactionCallback;
  onReturnLobby?: () => void;
}

// ── Kaali Teeri helpers ────────────────────────────────────────────────────────
function kaaliTeeriPoints(card: Card): number {
  if (card.suit === 'spades' && card.rank === '3') return 30;
  if (card.rank === 'A' || card.rank === '10') return 10;
  if (card.rank === '5') return 5;
  return 0;
}

function createKaaliTeeriDeck(players: number): Card[] {
  let deck = createStandardDeck();
  if (players === 5) {
    // Drop 2♣ & 2♦ so 50 cards deal 10 each cleanly
    deck = deck.filter((c) => !(c.rank === '2' && (c.suit === 'clubs' || c.suit === 'diamonds')));
  } else if (players === 6) {
    // Drop all four 2s so 48 cards deal 8 each cleanly
    deck = deck.filter((c) => c.rank !== '2');
  }
  return shuffleDeck(deck);
}

// ── Seep helpers ───────────────────────────────────────────────────────────────
function seepCardRankValue(rank: Rank): number {
  if (rank === 'A') return 1;
  if (rank === 'J') return 11;
  if (rank === 'Q') return 12;
  if (rank === 'K') return 13;
  return Number(rank);
}

function seepCardPoints(card: Card): number {
  if (card.suit === 'spades') return seepCardRankValue(card.rank);
  if (card.suit === 'diamonds' && card.rank === '10') return 6;
  if (card.rank === 'A') return 1;
  return 0;
}

interface SeepFloorGroup {
  id: string;
  cards: Card[];
  value: number;
  isHouse: boolean;
  ownerTeam: number | null;
}

function resolveTrickWinnerCustom(
  trick: TrickPlay[],
  trump: Suit | null,
  downtownAceLow = false,
): TrickPlay | null {
  if (trick.length === 0) return null;
  const lead = trick[0].card.suit;
  const pow = (r: Rank): number => {
    if (!downtownAceLow) return RANK_POWER[r];
    if (r === 'A') return 14;
    if (r === '2') return 13;
    return 15 - RANK_POWER[r];
  };
  let best = trick[0];
  for (let i = 1; i < trick.length; i++) {
    const c = trick[i];
    const cT = trump !== null && c.card.suit === trump;
    const bT = trump !== null && best.card.suit === trump;
    if (cT && !bT) {
      best = c;
    } else if (cT === bT && c.card.suit === best.card.suit) {
      if (pow(c.card.rank) > pow(best.card.rank)) best = c;
    } else if (!cT && !bT && c.card.suit === lead && best.card.suit !== lead) {
      best = c;
    }
  }
  return best;
}

// ── 3-Card Poker & Omaha Evaluators ────────────────────────────────────────────
function evaluateThreeCardHand(cards: Card[]): {tier: number; score: number; label: string} {
  const vals = cards.map((c) => RANK_POWER[c.rank]).sort((a, b) => b - a);
  const sameSuit = cards.every((c) => c.suit === cards[0].suit);
  const asc = [...vals].sort((a, b) => a - b);
  const isSeq =
    (asc[0] + 1 === asc[1] && asc[1] + 1 === asc[2]) ||
    (asc[0] === 2 && asc[1] === 3 && asc[2] === 14);
  const seqHigh = asc[0] === 2 && asc[1] === 3 && asc[2] === 14 ? 3 : asc[2];
  const isTrips = vals[0] === vals[1] && vals[1] === vals[2];
  const hasPair = vals[0] === vals[1] || vals[1] === vals[2];
  const pairRank = vals[0] === vals[1] ? vals[0] : vals[1];
  const kicker = vals[0] === vals[1] ? vals[2] : vals[0];
  const baseScore = vals[0] * 400 + vals[1] * 25 + vals[2];

  if (isSeq && sameSuit) return {tier: 6, score: 6_000_000 + seqHigh, label: 'Straight Flush'};
  if (isTrips) return {tier: 5, score: 5_000_000 + vals[0], label: 'Three of a Kind'};
  if (isSeq) return {tier: 4, score: 4_000_000 + seqHigh, label: 'Straight'};
  if (sameSuit) return {tier: 3, score: 3_000_000 + baseScore, label: 'Flush'};
  if (hasPair) return {tier: 2, score: 2_000_000 + pairRank * 30 + kicker, label: 'Pair'};
  return {tier: 1, score: 1_000_000 + baseScore, label: 'High Card'};
}

function evaluateFiveCardPoker(cards: Card[]): {score: number; label: string} {
  const vals = cards.map((c) => RANK_POWER[c.rank]).sort((a, b) => b - a);
  const flush = cards.every((c) => c.suit === cards[0].suit);
  const counts = new Map<number, number>();
  for (const v of vals) counts.set(v, (counts.get(v) ?? 0) + 1);
  const groups = Array.from(counts.entries()).sort((a, b) => b[1] - a[1] || b[0] - a[0]);

  const uniqueAsc = Array.from(new Set(vals)).sort((a, b) => a - b);
  let straightHigh = 0;
  if (uniqueAsc.length === 5) {
    if (uniqueAsc[4] - uniqueAsc[0] === 4) straightHigh = uniqueAsc[4];
    else if (uniqueAsc.join(',') === '2,3,4,5,14') straightHigh = 5;
  }

  const tie = vals.reduce((acc, v, idx) => acc + v * Math.pow(15, 4 - idx), 0);
  if (flush && straightHigh > 0) {
    return {
      score: 9_000_000 + straightHigh,
      label: straightHigh === 14 ? 'Royal Flush' : 'Straight Flush',
    };
  }
  if (groups[0][1] === 4) {
    return {score: 8_000_000 + groups[0][0] * 20 + groups[1][0], label: 'Four of a Kind'};
  }
  if (groups[0][1] === 3 && groups[1]?.[1] === 2) {
    return {score: 7_000_000 + groups[0][0] * 20 + groups[1][0], label: 'Full House'};
  }
  if (flush) return {score: 6_000_000 + tie / 100, label: 'Flush'};
  if (straightHigh > 0) return {score: 5_000_000 + straightHigh, label: 'Straight'};
  if (groups[0][1] === 3) return {score: 4_000_000 + groups[0][0] * 500 + tie / 1000, label: 'Three of a Kind'};
  if (groups[0][1] === 2 && groups[1]?.[1] === 2) {
    return {
      score: 3_000_000 + groups[0][0] * 400 + groups[1][0] * 20 + (groups[2]?.[0] ?? 0),
      label: 'Two Pair',
    };
  }
  if (groups[0][1] === 2) return {score: 2_000_000 + groups[0][0] * 1000 + tie / 1000, label: 'One Pair'};
  return {score: 1_000_000 + tie / 100, label: 'High Card'};
}

function evaluateOmahaStrict(hole4: Card[], board5: Card[]): {score: number; label: string} {
  if (hole4.length < 2 || board5.length < 3) {
    return {score: 0, label: 'Waiting for Flop'};
  }
  let best = {score: -1, label: 'High Card'};
  for (let h1 = 0; h1 < hole4.length; h1++) {
    for (let h2 = h1 + 1; h2 < hole4.length; h2++) {
      for (let b1 = 0; b1 < board5.length; b1++) {
        for (let b2 = b1 + 1; b2 < board5.length; b2++) {
          for (let b3 = b2 + 1; b3 < board5.length; b3++) {
            const ev = evaluateFiveCardPoker([hole4[h1], hole4[h2], board5[b1], board5[b2], board5[b3]]);
            if (ev.score > best.score) best = ev;
          }
        }
      }
    }
  }
  return best;
}

export function NewIndianAndTrickBoard({
  gameMode,
  difficulty,
  playerName,
  seatLabels,
  chips,
  customization,
  easyConfirmMode,
  resetSignal,
  onHoldRule,
  onMatchComplete,
  onCharacterReact,
  onReturnLobby,
}: NewIndianAndTrickBoardProps) {
  const seatCount = Math.max(2, seatLabels.length);
  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{won: boolean; headline: string; detail: string} | null>(null);
  const [selectedCardId, setSelectedCardId] = useState<string | null>(null);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('color');
  const [replayTick, setReplayTick] = useState(0);
  const timerRef = useRef<number | null>(null);

  // ── Shared Trick-Family States (kaaliteeri, bidwhist, minibridge) ─────────
  const [phase, setPhase] = useState<'setup' | 'kitty' | 'play' | 'done'>('setup');
  const [hands, setHands] = useState<Card[][]>([]);
  const [currentTrick, setCurrentTrick] = useState<TrickPlay[]>([]);
  const [tricksWon, setTricksWon] = useState<number[]>([]);
  const [teamPoints, setTeamPoints] = useState<[number, number]>([0, 0]);
  const [playedHistory, setPlayedHistory] = useState<Card[]>([]);
  const [turnSeat, setTurnSeat] = useState(0);
  const [trumpSuit, setTrumpSuit] = useState<Suit | null>('spades');

  // Kaali Teeri
  const [ktBid, setKtBid] = useState(160);
  const [ktPartnerRank, setKtPartnerRank] = useState<Rank>('A');
  const [ktPartnerSuit, setKtPartnerSuit] = useState<Suit>('hearts');
  const [ktPartnerSeat, setKtPartnerSeat] = useState<number | null>(null);
  const [ktPartnerRevealed, setKtPartnerRevealed] = useState(false);

  // Bid Whist
  const [bwBid, setBwBid] = useState(3);
  const [bwDirection, setBwDirection] = useState<'uptown' | 'downtown' | 'notrump'>('uptown');
  const [bwKitty, setBwKitty] = useState<Card[]>([]);
  const [bwDiscardSel, setBwDiscardSel] = useState<string[]>([]);

  // Mini-Bridge
  const [mbBidTricks, setMbBidTricks] = useState(2); // 1..4 -> 7..10
  const [mbDummyOpen, setMbDummyOpen] = useState(false);

  // ── Seep State ─────────────────────────────────────────────────────────────
  const [seepFloor, setSeepFloor] = useState<SeepFloorGroup[]>([]);
  const [seepSelectedHandId, setSeepSelectedHandId] = useState<string | null>(null);
  const [seepSelectedFloorIds, setSeepSelectedFloorIds] = useState<string[]>([]);
  const [seepTeamPoints, setSeepTeamPoints] = useState<[number, number]>([0, 0]);
  const [seepSweeps, setSeepSweeps] = useState<[number, number]>([0, 0]);
  const [seepTurn, setSeepTurn] = useState(0);

  // ── 7 Up – 7 Down State ────────────────────────────────────────────────────
  const [sudDeck, setSudDeck] = useState<Card[]>([]);
  const [sudHistory, setSudHistory] = useState<Card[]>([]);
  const [sudBet, setSudBet] = useState(50);
  const [sudStreak, setSudStreak] = useState(0);
  const [sudLastCard, setSudLastCard] = useState<Card | null>(null);

  // ── 3-Card Poker State ─────────────────────────────────────────────────────
  const [tcpAnte, setTcpAnte] = useState(50);
  const [tcpPairPlus, setTcpPairPlus] = useState(25);
  const [tcpPlayer, setTcpPlayer] = useState<Card[]>([]);
  const [tcpDealer, setTcpDealer] = useState<Card[]>([]);
  const [tcpPhase, setTcpPhase] = useState<'bet' | 'decision' | 'showdown'>('bet');

  // ── Omaha Hold'em State ────────────────────────────────────────────────────
  const [omahaDeck, setOmahaDeck] = useState<Card[]>([]);
  const [omahaHands, setOmahaHands] = useState<Card[][]>([]);
  const [omahaBoard, setOmahaBoard] = useState<Card[]>([]);
  const [omahaStreet, setOmahaStreet] = useState<'preflop' | 'flop' | 'turn' | 'river' | 'showdown'>('preflop');
  const [omahaPot, setOmahaPot] = useState(0);
  const [omahaFolded, setOmahaFolded] = useState<boolean[]>([]);

  const clearTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  useEffect(() => {
    clearTimer();
    setSummary(null);
    setSelectedCardId(null);
    onHoldRule(null);
    setPlayedHistory([]);
    setCurrentTrick([]);

    if (gameMode === 'kaaliteeri') {
      const deck = createKaaliTeeriDeck(seatCount);
      const perSeat = Math.floor(deck.length / seatCount);
      const dealt = Array.from({length: seatCount}, (_, s) =>
        sortHand(deck.slice(s * perSeat, (s + 1) * perSeat)),
      );
      setHands(dealt);
      setTricksWon(Array(seatCount).fill(0));
      setTeamPoints([0, 0]);
      setTrumpSuit('spades');
      setKtBid(160);
      setKtPartnerSuit('hearts');
      setKtPartnerRank('A');
      setKtPartnerSeat(null);
      setKtPartnerRevealed(false);
      setTurnSeat(0);
      setPhase('setup');
      setBanner('Kaali Teeri (3♠ = 30 pts) · Place your Bid, pick Trump & secret Partner card.');
    } else if (gameMode === 'seep') {
      const deck = shuffleDeck(createStandardDeck());
      const seats = seatCount === 2 ? 2 : 4;
      const floor = deck.slice(0, 4).map((c, idx) => ({
        id: `fl-${idx}-${c.id}`,
        cards: [c],
        value: seepCardRankValue(c.rank),
        isHouse: false,
        ownerTeam: null,
      }));
      const dealt = Array.from({length: seats}, (_, s) =>
        sortHand(deck.slice(4 + s * 12, 4 + (s + 1) * 12)),
      );
      setSeepFloor(floor);
      setHands(dealt);
      setSeepSelectedHandId(null);
      setSeepSelectedFloorIds([]);
      setSeepTeamPoints([0, 0]);
      setSeepSweeps([0, 0]);
      setSeepTurn(0);
      setPhase('play');
      setBanner('Seep · Select a hand card to Capture matching/summing floor cards, Build House (9–12), or Throw.');
    } else if (gameMode === 'bidwhist') {
      const deck = shuffleDeck(createStandardDeck());
      const dealt = [0, 1, 2, 3].map((s) => sortHand(deck.slice(s * 12, (s + 1) * 12)));
      setHands(dealt);
      setBwKitty(deck.slice(48, 52));
      setBwDiscardSel([]);
      setTricksWon([0, 0, 0, 0]);
      setTrumpSuit('spades');
      setBwBid(3);
      setBwDirection('uptown');
      setTurnSeat(0);
      setPhase('setup');
      setBanner('Bid Whist · Set Contract (1–7), Trump & Uptown/Downtown, then swap the 4-card Kitty.');
    } else if (gameMode === 'minibridge') {
      const deck = shuffleDeck(createStandardDeck());
      const dealt = [0, 1, 2, 3].map((s) => sortHand(deck.slice(s * 13, (s + 1) * 13)));
      setHands(dealt);
      setTricksWon([0, 0, 0, 0]);
      setTrumpSuit('spades');
      setMbBidTricks(2);
      setMbDummyOpen(false);
      setTurnSeat(1); // West leads after contract
      setPhase('setup');
      setBanner('Mini-Bridge · Inspect your hand & partner Dummy contract (7–10 tricks).');
    } else if (gameMode === 'sevenupdown') {
      const deck = shuffleDeck(createStandardDeck());
      setSudDeck(deck);
      setSudHistory([]);
      setSudBet(50);
      setSudStreak(0);
      setSudLastCard(null);
      setBanner('7 Up – 7 Down · Pick stake & call Below 7, Lucky 7 (4x), or Above 7.');
    } else if (gameMode === 'threecardpoker') {
      setTcpAnte(50);
      setTcpPairPlus(25);
      setTcpPlayer([]);
      setTcpDealer([]);
      setTcpPhase('bet');
      setBanner('3-Card Royal · Place Ante + Pair Bonus and deal 3 cards.');
    } else if (gameMode === 'omaha') {
      const deck = shuffleDeck(createStandardDeck());
      const activeSeats = Math.max(2, Math.min(6, seatCount));
      const dealt = Array.from({length: activeSeats}, (_, s) =>
        sortHand(deck.slice(s * 4, (s + 1) * 4)),
      );
      setOmahaHands(dealt);
      setOmahaDeck(deck.slice(activeSeats * 4));
      setOmahaBoard([]);
      setOmahaStreet('preflop');
      setOmahaPot(activeSeats * 25);
      setOmahaFolded(Array(activeSeats).fill(false));
      setBanner("Omaha Hold'em · 4 hole cards dealt. Remember: strictly 2 hole + 3 board!");
    }

    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, seatCount, difficulty, resetSignal, replayTick]);

  // ── KAALI TEERI / BID WHIST / MINI-BRIDGE TRICK LOOP ───────────────────────
  useEffect(() => {
    if (
      (gameMode !== 'kaaliteeri' && gameMode !== 'bidwhist' && gameMode !== 'minibridge') ||
      phase !== 'play' ||
      summary
    ) {
      return;
    }

    const totalPlayers = gameMode === 'kaaliteeri' ? hands.length : 4;
    if (totalPlayers === 0) return;

    if (currentTrick.length >= totalPlayers) {
      timerRef.current = window.setTimeout(() => {
        const effTrump =
          gameMode === 'bidwhist' && bwDirection === 'notrump' ? null : trumpSuit;
        const winner = resolveTrickWinnerCustom(
          currentTrick,
          effTrump,
          gameMode === 'bidwhist' && bwDirection === 'downtown',
        );
        const winSeat = winner?.seatIndex ?? 0;

        const nextTricks = [...tricksWon];
        nextTricks[winSeat] = (nextTricks[winSeat] ?? 0) + 1;
        setTricksWon(nextTricks);

        let nextPts: [number, number] = [...teamPoints];
        if (gameMode === 'kaaliteeri') {
          const trickValue = currentTrick.reduce((s, p) => s + kaaliTeeriPoints(p.card), 0);
          const isBidderSide = winSeat === 0 || (ktPartnerSeat !== null && winSeat === ktPartnerSeat);
          nextPts = isBidderSide
            ? [teamPoints[0] + trickValue, teamPoints[1]]
            : [teamPoints[0], teamPoints[1] + trickValue];
          setTeamPoints(nextPts);
        }

        const nextHist = [...playedHistory, ...currentTrick.map((t) => t.card)];
        setPlayedHistory(nextHist);
        setCurrentTrick([]);

        const remaining = hands.every((h) => h.length === 0);
        if (remaining) {
          setPhase('done');
          if (gameMode === 'kaaliteeri') {
            const won = nextPts[0] >= ktBid;
            const detail = `Bidder Team ${nextPts[0]} pts vs Rivals ${nextPts[1]} pts (Target ${ktBid})`;
            setSummary({won, headline: won ? 'Kaali Teeri Bid Made!' : 'Set on Kaali Teeri!', detail});
            onMatchComplete(won, 'kaaliteeri');
          } else if (gameMode === 'bidwhist') {
            const ourTricks = nextTricks[0] + nextTricks[2];
            const target = 6 + bwBid;
            const won = ourTricks >= target;
            setSummary({
              won,
              headline: won ? `Bid Whist Contract (${target}) Made!` : `Missed ${target}-Trick Bid`,
              detail: `Your Partnership won ${ourTricks} of 12 tricks (${bwDirection.toUpperCase()}).`,
            });
            onMatchComplete(won, 'bidwhist');
          } else {
            const ourTricks = nextTricks[0] + nextTricks[2];
            const target = 6 + mbBidTricks;
            const won = ourTricks >= target;
            setSummary({
              won,
              headline: won ? `Contract ${target} Made!` : `Down ${target - ourTricks} Trick(s)`,
              detail: `South + Dummy North took ${ourTricks}/13 tricks.`,
            });
            onMatchComplete(won, 'minibridge');
          }
          return;
        }

        setTurnSeat(winSeat);
        setBanner(
          winSeat === 0
            ? 'You won the trick · Your lead.'
            : `${seatLabels[winSeat] ?? `Seat ${winSeat + 1}`} won the trick.`,
        );
        onCharacterReact?.(winSeat === 0 ? 'happy' : 'think', winSeat === 0 ? 'Took it!' : undefined);
      }, 1650);
      return () => clearTimer();
    }

    // Mini-Bridge lets South control Dummy North (seat 2) too!
    const humanControlsSeat = turnSeat === 0 || (gameMode === 'minibridge' && turnSeat === 2);
    if (humanControlsSeat) return;

    timerRef.current = window.setTimeout(() => {
      const botHand = hands[turnSeat] ?? [];
      if (botHand.length === 0) return;
      const {card: chosen} = chooseWhistBotCard(
        botHand,
        currentTrick,
        trumpSuit ?? 'spades',
        playedHistory,
        difficulty,
      );
      if (
        gameMode === 'kaaliteeri' &&
        !ktPartnerRevealed &&
        chosen.suit === ktPartnerSuit &&
        chosen.rank === ktPartnerRank
      ) {
        setKtPartnerRevealed(true);
        setKtPartnerSeat(turnSeat);
        onCharacterReact?.('happy', `${seatLabels[turnSeat]} is Secret Partner!`);
      }
      if (gameMode === 'minibridge' && !mbDummyOpen) {
        setMbDummyOpen(true);
      }
      setHands((prev) =>
        prev.map((h, i) => (i === turnSeat ? h.filter((c) => c.id !== chosen.id) : h)),
      );
      setCurrentTrick((prev) => [...prev, {seatIndex: turnSeat, card: chosen}]);
      setTurnSeat((turnSeat + 1) % totalPlayers);
      playCardDeal(customization.soundEnabled, 0);
    }, 1150);

    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [
    gameMode,
    phase,
    turnSeat,
    currentTrick.length,
    hands,
    summary,
    trumpSuit,
    ktPartnerRevealed,
    mbDummyOpen,
  ]);

  const handlePlayTrickCard = (seat: number, card: Card) => {
    const totalPlayers = gameMode === 'kaaliteeri' ? hands.length : 4;
    if (phase !== 'play' || summary || turnSeat !== seat || currentTrick.length >= totalPlayers) return;
    const leadSuit = currentTrick.length > 0 ? currentTrick[0].card.suit : null;
    const legal = getLegalWhistCards(hands[seat] ?? [], leadSuit);
    if (!legal.some((c) => c.id === card.id)) {
      playInvalidBuzz(customization.soundEnabled);
      triggerHaptic('error', customization.hapticsEnabled);
      return;
    }
    if (easyConfirmMode === 'confirm' && selectedCardId !== card.id) {
      setSelectedCardId(card.id);
      return;
    }
    setSelectedCardId(null);
    playCardSnap(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
    if (
      gameMode === 'kaaliteeri' &&
      !ktPartnerRevealed &&
      card.suit === ktPartnerSuit &&
      card.rank === ktPartnerRank
    ) {
      setKtPartnerRevealed(true);
      setKtPartnerSeat(seat);
    }
    setHands((prev) => prev.map((h, i) => (i === seat ? h.filter((c) => c.id !== card.id) : h)));
    setCurrentTrick((prev) => [...prev, {seatIndex: seat, card}]);
    setTurnSeat((seat + 1) % totalPlayers);
  };

  // ── SEEP BOT TURN ──────────────────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'seep' || summary || seepTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const seats = hands.length;
      const botHand = hands[seepTurn] ?? [];
      if (botHand.length === 0) {
        if (hands.every((h) => h.length === 0)) {
          const won = seepTeamPoints[0] >= seepTeamPoints[1];
          setSummary({
            won,
            headline: won ? 'Seep Team Victory!' : 'Rivals Took Seep!',
            detail: `Your Team: ${seepTeamPoints[0]} pts (${seepSweeps[0]} sweeps) vs Rivals: ${seepTeamPoints[1]} pts`,
          });
          onMatchComplete(won, 'seep');
        }
        return;
      }

      const teamIdx = seepTurn % 2;
      let capturedGroup: SeepFloorGroup | null = null;
      let usedHand: Card | null = null;

      // 1. Direct single-group value match
      for (const c of botHand) {
        const val = seepCardRankValue(c.rank);
        const found = seepFloor.find((g) => g.value === val);
        if (found) {
          usedHand = c;
          capturedGroup = found;
          break;
        }
      }

      if (usedHand && capturedGroup) {
        const gainedCards = [usedHand, ...capturedGroup.cards];
        const nextFloor = seepFloor.filter((g) => g.id !== capturedGroup!.id);
        const sweepBonus = nextFloor.length === 0 ? 50 : 0;
        const pts = gainedCards.reduce((s, x) => s + seepCardPoints(x), 0) + sweepBonus;
        const nextPts: [number, number] = [...seepTeamPoints];
        nextPts[teamIdx] += pts;
        const nextSweeps: [number, number] = [...seepSweeps];
        if (sweepBonus > 0) nextSweeps[teamIdx] += 1;

        setSeepFloor(nextFloor);
        setSeepTeamPoints(nextPts);
        setSeepSweeps(nextSweeps);
        setHands((prev) =>
          prev.map((h, i) => (i === seepTurn ? h.filter((c) => c.id !== usedHand!.id) : h)),
        );
        setBanner(
          `${seatLabels[seepTurn]} captured ${capturedGroup.cards.length} floor card(s)${sweepBonus > 0 ? ' +50 SEEP!' : ''}.`,
        );
      } else {
        const thrown = botHand[0];
        setSeepFloor((prev) => [
          ...prev,
          {
            id: `fl-${Date.now()}-${thrown.id}`,
            cards: [thrown],
            value: seepCardRankValue(thrown.rank),
            isHouse: false,
            ownerTeam: null,
          },
        ]);
        setHands((prev) =>
          prev.map((h, i) => (i === seepTurn ? h.filter((c) => c.id !== thrown.id) : h)),
        );
        setBanner(`${seatLabels[seepTurn]} threw ${thrown.rank}${SUIT_SYMBOL[thrown.suit]} to floor.`);
      }

      const nextSeat = (seepTurn + 1) % seats;
      setSeepTurn(nextSeat);
    }, 1200);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, seepTurn, hands, seepFloor, summary]);

  // Check Seep end when player clears last card
  useEffect(() => {
    if (gameMode !== 'seep' || summary || hands.length === 0) return;
    if (hands.every((h) => h.length === 0)) {
      const floorRemainder = seepFloor.flatMap((g) => g.cards).reduce((s, c) => s + seepCardPoints(c), 0);
      const finalPts: [number, number] = [seepTeamPoints[0] + floorRemainder, seepTeamPoints[1]];
      const won = finalPts[0] >= finalPts[1];
      setSummary({
        won,
        headline: won ? 'Seep Match Won!' : 'Rivals Outscored You',
        detail: `Final Score: ${finalPts[0]} pts vs ${finalPts[1]} pts · Sweeps: ${seepSweeps[0]}`,
      });
      onMatchComplete(won, 'seep');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, hands]);

  const handleSeepCapture = () => {
    if (seepTurn !== 0 || summary || !seepSelectedHandId) return;
    const card = (hands[0] ?? []).find((c) => c.id === seepSelectedHandId);
    if (!card) return;
    const targetVal = seepCardRankValue(card.rank);
    const chosenGroups = seepFloor.filter((g) => seepSelectedFloorIds.includes(g.id));
    if (chosenGroups.length === 0) return;

    // Can match multiple equal-value groups OR subset whose values sum to targetVal
    const sumVal = chosenGroups.reduce((s, g) => s + g.value, 0);
    const allMatchVal = chosenGroups.every((g) => g.value === targetVal);
    if (!allMatchVal && sumVal !== targetVal) {
      playInvalidBuzz(customization.soundEnabled);
      setBanner(`Selected floor total is ${sumVal}, must equal ${targetVal} (${card.rank}).`);
      return;
    }

    const capturedCards = [card, ...chosenGroups.flatMap((g) => g.cards)];
    const nextFloor = seepFloor.filter((g) => !seepSelectedFloorIds.includes(g.id));
    const sweepBonus = nextFloor.length === 0 ? 50 : 0;
    const pts = capturedCards.reduce((s, x) => s + seepCardPoints(x), 0) + sweepBonus;

    playTrumpChime(customization.soundEnabled);
    triggerHaptic('win', customization.hapticsEnabled);
    setSeepFloor(nextFloor);
    setSeepTeamPoints(([a, b]) => [a + pts, b]);
    if (sweepBonus > 0) setSeepSweeps(([a, b]) => [a + 1, b]);
    setHands((prev) => prev.map((h, i) => (i === 0 ? h.filter((c) => c.id !== card.id) : h)));
    setSeepSelectedHandId(null);
    setSeepSelectedFloorIds([]);
    setBanner(`Captured ${capturedCards.length} cards (+${pts} pts${sweepBonus ? ' SEEP SWEEP!' : ''})!`);
    setSeepTurn(1 % hands.length);
  };

  const handleSeepBuildHouse = () => {
    if (seepTurn !== 0 || summary || !seepSelectedHandId) return;
    const card = (hands[0] ?? []).find((c) => c.id === seepSelectedHandId);
    if (!card) return;
    const chosenGroups = seepFloor.filter((g) => seepSelectedFloorIds.includes(g.id));
    if (chosenGroups.length !== 1) {
      setBanner('Pick 1 floor card + 1 hand card to build a House (9–12).');
      return;
    }
    const total = seepCardRankValue(card.rank) + chosenGroups[0].value;
    if (total < 9 || total > 12) {
      playInvalidBuzz(customization.soundEnabled);
      setBanner(`House value (${total}) must be between 9 and 12.`);
      return;
    }
    const remainingHand = (hands[0] ?? []).filter((c) => c.id !== card.id);
    if (!remainingHand.some((c) => seepCardRankValue(c.rank) === total)) {
      playInvalidBuzz(customization.soundEnabled);
      setBanner(`You must hold a ${total} in hand to build a ${total}-House.`);
      return;
    }

    playCardSnap(customization.soundEnabled);
    setSeepFloor((prev) =>
      prev.map((g) =>
        g.id === chosenGroups[0].id
          ? {...g, cards: [...g.cards, card], value: total, isHouse: true, ownerTeam: 0}
          : g,
      ),
    );
    setHands((prev) => prev.map((h, i) => (i === 0 ? remainingHand : h)));
    setSeepSelectedHandId(null);
    setSeepSelectedFloorIds([]);
    setBanner(`Built a ${total}-House on the floor!`);
    setSeepTurn(1 % hands.length);
  };

  const handleSeepThrow = () => {
    if (seepTurn !== 0 || summary || !seepSelectedHandId) return;
    const card = (hands[0] ?? []).find((c) => c.id === seepSelectedHandId);
    if (!card) return;
    playCardSnap(customization.soundEnabled);
    setSeepFloor((prev) => [
      ...prev,
      {
        id: `fl-${Date.now()}-${card.id}`,
        cards: [card],
        value: seepCardRankValue(card.rank),
        isHouse: false,
        ownerTeam: null,
      },
    ]);
    setHands((prev) => prev.map((h, i) => (i === 0 ? h.filter((c) => c.id !== card.id) : h)));
    setSeepSelectedHandId(null);
    setSeepSelectedFloorIds([]);
    setBanner(`Placed ${card.rank}${SUIT_SYMBOL[card.suit]} onto the floor.`);
    setSeepTurn(1 % hands.length);
  };

  // ── 7 UP – 7 DOWN ACTION ──────────────────────────────────────────────────
  const handleSudPick = (choice: 'down' | 'seven' | 'up') => {
    let deck = sudDeck;
    if (deck.length === 0) deck = shuffleDeck(createStandardDeck());
    const [drawn, ...rest] = deck;
    const val = drawn.rank === 'A' ? 1 : RANK_POWER[drawn.rank];
    const hit =
      (choice === 'down' && val < 7) ||
      (choice === 'seven' && val === 7) ||
      (choice === 'up' && val > 7);

    const delta = hit ? (choice === 'seven' ? sudBet * 3 : sudBet) : -sudBet;
    setSudDeck(rest);
    setSudLastCard(drawn);
    setSudHistory((prev) => [drawn, ...prev].slice(0, 8));
    setSudStreak((prev) => (hit ? prev + 1 : 0));
    if (hit) {
      playTrumpChime(customization.soundEnabled);
      triggerHaptic('win', customization.hapticsEnabled);
      onCharacterReact?.('happy', choice === 'seven' ? 'LUCKY 7! 4x!' : `Hit ${drawn.rank}!`);
      setBanner(`Revealed ${drawn.rank}${SUIT_SYMBOL[drawn.suit]} (val ${val}) · +${delta} chips!`);
    } else {
      playInvalidBuzz(customization.soundEnabled);
      triggerHaptic('error', customization.hapticsEnabled);
      onCharacterReact?.('shock', `Missed on ${drawn.rank}!`);
      setBanner(`Revealed ${drawn.rank}${SUIT_SYMBOL[drawn.suit]} (val ${val}) · ${delta} chips.`);
    }
    onMatchComplete(hit, 'sevenupdown', delta);
  };

  // ── 3-CARD POKER ACTIONS ──────────────────────────────────────────────────
  const handleTcpDeal = () => {
    const deck = shuffleDeck(createStandardDeck());
    setTcpPlayer(sortHand(deck.slice(0, 3)));
    setTcpDealer(sortHand(deck.slice(3, 6)));
    setTcpPhase('decision');
    playCardDeal(customization.soundEnabled, 0);
    setBanner('3 cards dealt! Peek at your hand and choose Play or Fold.');
  };

  const handleTcpResolve = (playHand: boolean) => {
    setTcpPhase('showdown');
    const pEval = evaluateThreeCardHand(tcpPlayer);
    const dEval = evaluateThreeCardHand(tcpDealer);
    const dealerHigh = Math.max(...tcpDealer.map((c) => RANK_POWER[c.rank]));
    const dealerQualifies = dEval.tier >= 2 || dealerHigh >= 12; // Q-high+

    const ppMult =
      pEval.tier === 6
        ? 40
        : pEval.tier === 5
          ? 30
          : pEval.tier === 4
            ? 6
            : pEval.tier === 3
              ? 3
              : pEval.tier === 2
                ? 1
                : -1;
    const ppDelta = tcpPairPlus > 0 ? tcpPairPlus * ppMult : 0;

    let mainDelta = -tcpAnte;
    let outcomeText = 'Folded Ante.';
    let won = false;
    if (playHand) {
      if (!dealerQualifies) {
        mainDelta = tcpAnte; // Ante pays 1:1, Play pushes
        won = true;
        outcomeText = `Dealer ${dEval.label} did not qualify (Q+ needed) · Ante wins 1:1!`;
      } else if (pEval.score > dEval.score) {
        mainDelta = tcpAnte * 2;
        won = true;
        outcomeText = `Your ${pEval.label} beat Dealer ${dEval.label}!`;
      } else if (pEval.score === dEval.score) {
        mainDelta = 0;
        won = true;
        outcomeText = `Push (${pEval.label} ties Dealer).`;
      } else {
        mainDelta = -tcpAnte * 2;
        outcomeText = `Dealer ${dEval.label} beat your ${pEval.label}.`;
      }
    }
    const net = mainDelta + ppDelta;
    if (net >= 0) playTrumpChime(customization.soundEnabled);
    else playInvalidBuzz(customization.soundEnabled);
    setBanner(`${outcomeText} Pair Bonus: ${ppDelta >= 0 ? `+${ppDelta}` : ppDelta} · Net ${net >= 0 ? `+${net}` : net}`);
    onMatchComplete(won, 'threecardpoker', net);
  };

  // ── OMAHA ACTIONS ─────────────────────────────────────────────────────────
  const advanceOmahaStreet = (raiseAmount: number) => {
    if (omahaStreet === 'showdown') return;
    const nextPot = omahaPot + raiseAmount;
    setOmahaPot(nextPot);
    const folded = [...omahaFolded];

    if (omahaStreet === 'preflop') {
      setOmahaBoard(omahaDeck.slice(0, 3));
      setOmahaStreet('flop');
      playCardDeal(customization.soundEnabled, 0);
      setBanner('Flop dealt (3 board cards) · Evaluate exact 2 hole + 3 board!');
    } else if (omahaStreet === 'flop') {
      setOmahaBoard(omahaDeck.slice(0, 4));
      setOmahaStreet('turn');
      playCardDeal(customization.soundEnabled, 0);
      setBanner('Turn card dealt · Bet or Check for River.');
    } else if (omahaStreet === 'turn') {
      setOmahaBoard(omahaDeck.slice(0, 5));
      setOmahaStreet('river');
      playCardDeal(customization.soundEnabled, 0);
      setBanner('River card dealt! Final street before Showdown.');
    } else {
      setOmahaStreet('showdown');
      const board5 = omahaDeck.slice(0, 5);
      let bestSeat = 0;
      let bestEval = evaluateOmahaStrict(omahaHands[0] ?? [], board5);
      for (let s = 1; s < omahaHands.length; s++) {
        if (folded[s]) continue;
        const ev = evaluateOmahaStrict(omahaHands[s], board5);
        if (ev.score > bestEval.score) {
          bestEval = ev;
          bestSeat = s;
        }
      }
      const won = bestSeat === 0;
      const pEval = evaluateOmahaStrict(omahaHands[0] ?? [], board5);
      setSummary({
        won,
        headline: won ? `Omaha Pot Won (${bestEval.label})!` : `${seatLabels[bestSeat]} Won with ${bestEval.label}`,
        detail: `Your best strict 2+3 hand: ${pEval.label} · Pot: ${nextPot} chips`,
      });
      onMatchComplete(won, 'omaha', won ? nextPot : -Math.round(nextPot / omahaHands.length));
    }
  };

  // ── RENDERING ─────────────────────────────────────────────────────────────
  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-2.5 border-b border-white/10 text-xs">
        <span className="font-medium text-white/95">{banner}</span>
        {gameMode === 'kaaliteeri' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Team {teamPoints[0]} / {ktBid} pts · ♠3=30 ·{' '}
            {ktPartnerRevealed
              ? `Partner: ${seatLabels[ktPartnerSeat ?? 0]}`
              : `Secret Partner: ${ktPartnerRank}${SUIT_SYMBOL[ktPartnerSuit]}`}
          </span>
        )}
        {gameMode === 'seep' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Score {seepTeamPoints[0]} – {seepTeamPoints[1]} · Sweeps {seepSweeps[0]}
          </span>
        )}
        {gameMode === 'bidwhist' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Tricks {(tricksWon[0] ?? 0) + (tricksWon[2] ?? 0)} / {6 + bwBid} ·{' '}
            {bwDirection === 'notrump' ? 'No-Trump' : `${SUIT_LABEL[trumpSuit ?? 'spades']} (${bwDirection})`}
          </span>
        )}
        {gameMode === 'minibridge' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Our Tricks {(tricksWon[0] ?? 0) + (tricksWon[2] ?? 0)} / {6 + mbBidTricks} ·{' '}
            {trumpSuit ? `${SUIT_LABEL[trumpSuit]} ${SUIT_SYMBOL[trumpSuit]}` : 'No-Trump'}
          </span>
        )}
        {gameMode === 'sevenupdown' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Chips {chips} · Streak {sudStreak}
          </span>
        )}
        {gameMode === 'omaha' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Pot {omahaPot} · {omahaStreet.toUpperCase()}
          </span>
        )}
      </div>

      {/* KAALI TEERI / BID WHIST / MINI-BRIDGE SETUP PHASE */}
      {phase === 'setup' && gameMode === 'kaaliteeri' && (
        <div className="p-4 rounded-xl bg-black/30 border border-[#EED27E]/40 space-y-3">
          <div className="text-xs font-semibold text-[#F3D785] flex items-center gap-1.5">
            <Crown className="w-3.5 h-3.5" /> Auction Bid, Trump & Secret Partner Call
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span className="text-white/80">Target Bid:</span>
            {[150, 160, 180, 200, 220].map((b) => (
              <button
                key={b}
                type="button"
                onClick={() => setKtBid(b)}
                className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                  ktBid === b ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                {b}
              </button>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span className="text-white/80">Trump:</span>
            {SUITS.map((s) => (
              <button
                key={s}
                type="button"
                onClick={() => setTrumpSuit(s)}
                className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                  trumpSuit === s ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                {SUIT_SYMBOL[s]} {SUIT_LABEL[s]}
              </button>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span className="text-white/80">Call Secret Partner Card:</span>
            {SUITS.map((s) => (
              <button
                key={s}
                type="button"
                onClick={() => setKtPartnerSuit(s)}
                className={`px-2 py-1 rounded-lg font-bold cursor-pointer ${
                  ktPartnerSuit === s ? 'bg-emerald-300 text-slate-950' : 'bg-white/10 text-white'
                }`}
              >
                {SUIT_SYMBOL[s]}
              </button>
            ))}
            {(['A', 'K', 'Q', '10'] as Rank[]).map((r) => (
              <button
                key={r}
                type="button"
                onClick={() => setKtPartnerRank(r)}
                className={`px-2 py-1 rounded-lg font-bold cursor-pointer ${
                  ktPartnerRank === r ? 'bg-emerald-300 text-slate-950' : 'bg-white/10 text-white'
                }`}
              >
                {r}
              </button>
            ))}
          </div>
          <button
            type="button"
            onClick={() => {
              playTrumpChime(customization.soundEnabled);
              setPhase('play');
              setBanner(
                `Bid ${ktBid} · Trump ${SUIT_SYMBOL[trumpSuit ?? 'spades']} · Partner holds ${ktPartnerRank}${SUIT_SYMBOL[ktPartnerSuit]}. Your lead!`,
              );
            }}
            className="px-4 py-2 bg-[#EED27E] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
          >
            Lock Bid & Start Tricks
          </button>
        </div>
      )}

      {phase === 'setup' && gameMode === 'bidwhist' && (
        <div className="p-4 rounded-xl bg-black/30 border border-[#EED27E]/40 space-y-3">
          <div className="text-xs font-semibold text-[#F3D785]">
            Bid Whist Contract · Choose Tricks, Trump & Uptown/Downtown
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span>Bid (+6 book):</span>
            {[1, 2, 3, 4, 5, 6].map((b) => (
              <button
                key={b}
                type="button"
                onClick={() => setBwBid(b)}
                className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                  bwBid === b ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                {b} ({6 + b})
              </button>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span>Direction:</span>
            {(['uptown', 'downtown', 'notrump'] as const).map((dir) => (
              <button
                key={dir}
                type="button"
                onClick={() => setBwDirection(dir)}
                className={`px-2.5 py-1 rounded-lg font-bold uppercase cursor-pointer ${
                  bwDirection === dir ? 'bg-emerald-300 text-slate-950' : 'bg-white/10 text-white'
                }`}
              >
                {dir === 'notrump' ? 'No-Trump' : dir}
              </button>
            ))}
            {bwDirection !== 'notrump' &&
              SUITS.map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => setTrumpSuit(s)}
                  className={`px-2 py-1 rounded-lg font-bold cursor-pointer ${
                    trumpSuit === s ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                  }`}
                >
                  {SUIT_SYMBOL[s]}
                </button>
              ))}
          </div>
          <button
            type="button"
            onClick={() => {
              setHands((prev) =>
                prev.map((h, i) => (i === 0 ? sortHand([...h, ...bwKitty]) : h)),
              );
              setPhase('kitty');
              setBanner('Picked up 4-card Kitty! Tap 4 unwanted cards to discard back down to 12.');
            }}
            className="px-4 py-2 bg-[#EED27E] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
          >
            Claim Kitty (+4 Cards)
          </button>
        </div>
      )}

      {phase === 'kitty' && gameMode === 'bidwhist' && (
        <div className="p-3 rounded-xl bg-black/35 border border-[#EED27E]/50 flex flex-wrap items-center justify-between gap-2 text-xs">
          <span>
            Select 4 cards in your hand below to bury in the Kitty ({bwDiscardSel.length}/4 selected)
          </span>
          <button
            type="button"
            disabled={bwDiscardSel.length !== 4}
            onClick={() => {
              setHands((prev) =>
                prev.map((h, i) => (i === 0 ? h.filter((c) => !bwDiscardSel.includes(c.id)) : h)),
              );
              setBwDiscardSel([]);
              setPhase('play');
              setTurnSeat(0);
              setBanner('Kitty buried · Your lead!');
            }}
            className="px-3.5 py-1.5 bg-[#EED27E] disabled:opacity-40 text-[#1A1306] font-bold rounded-lg cursor-pointer"
          >
            Bury 4 Cards & Lead
          </button>
        </div>
      )}

      {phase === 'setup' && gameMode === 'minibridge' && (
        <div className="p-4 rounded-xl bg-black/30 border border-[#EED27E]/40 space-y-3">
          <div className="text-xs font-semibold text-[#F3D785]">
            Mini-Bridge Contract · Your HCP:{' '}
            {(hands[0] ?? []).reduce(
              (s, c) =>
                s + (c.rank === 'A' ? 4 : c.rank === 'K' ? 3 : c.rank === 'Q' ? 2 : c.rank === 'J' ? 1 : 0),
              0,
            )}{' '}
            pts
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span>Contract Tricks:</span>
            {[1, 2, 3, 4].map((lvl) => (
              <button
                key={lvl}
                type="button"
                onClick={() => setMbBidTricks(lvl)}
                className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                  mbBidTricks === lvl ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                {lvl} ({6 + lvl} tricks)
              </button>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <span>Trump:</span>
            {SUITS.map((s) => (
              <button
                key={s}
                type="button"
                onClick={() => setTrumpSuit(s)}
                className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                  trumpSuit === s ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                {SUIT_SYMBOL[s]} {SUIT_LABEL[s]}
              </button>
            ))}
            <button
              type="button"
              onClick={() => setTrumpSuit(null)}
              className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                trumpSuit === null ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
              }`}
            >
              No-Trump (NT)
            </button>
          </div>
          <button
            type="button"
            onClick={() => {
              setPhase('play');
              setTurnSeat(1);
              setBanner('West makes opening lead, then Dummy North flips face-up!');
            }}
            className="px-4 py-2 bg-[#EED27E] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
          >
            Declare Contract & Start
          </button>
        </div>
      )}

      {/* MINI-BRIDGE VISIBLE DUMMY (North Seat 2) */}
      {gameMode === 'minibridge' && phase === 'play' && mbDummyOpen && (
        <div className="p-3 rounded-xl bg-black/25 border border-emerald-400/35 space-y-2">
          <div className="flex items-center justify-between text-xs">
            <span className="font-semibold text-emerald-200 flex items-center gap-1.5">
              <Eye className="w-3.5 h-3.5" /> Dummy Hand ({seatLabels[2]}) ·{' '}
              {turnSeat === 2 ? 'Tap a card for Dummy to play!' : 'Open View'}
            </span>
            <span className="text-white/70 tabular-nums">{(hands[2] ?? []).length} cards</span>
          </div>
          <div className="flex items-center -space-x-2 overflow-x-auto pb-1 pt-2 px-1">
            {(hands[2] ?? []).map((card, idx) => {
              const lead = currentTrick[0]?.card.suit ?? null;
              const legalIds = new Set(getLegalWhistCards(hands[2] ?? [], lead).map((c) => c.id));
              const isTurn = turnSeat === 2 && !summary && currentTrick.length < 4;
              const isLegal = legalIds.has(card.id);
              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  size="sm"
                  cardFace={customization.cardFace}
                  largeIndex={customization.largeIndex}
                  roundedCorners={customization.roundedCorners}
                  playable={isTurn && isLegal}
                  dimmed={isTurn && !isLegal}
                  dealIndex={idx}
                  onClick={() => isTurn && handlePlayTrickCard(2, card)}
                />
              );
            })}
          </div>
        </div>
      )}

      {/* CENTER TRICK PILE FOR KAALI TEERI / BID WHIST / MINI-BRIDGE */}
      {(gameMode === 'kaaliteeri' || gameMode === 'bidwhist' || gameMode === 'minibridge') &&
        phase !== 'setup' && (
          <div className="min-h-[140px] flex flex-col items-center justify-center gap-2 py-2">
            {currentTrick.length === 0 ? (
              <p className="text-xs text-white/70">
                {turnSeat === 0
                  ? 'Your lead · Tap or Slide Up a card'
                  : turnSeat === 2 && gameMode === 'minibridge'
                    ? 'Dummy lead · Tap a card from North Dummy'
                    : `Waiting for ${seatLabels[turnSeat] ?? 'seat'}...`}
              </p>
            ) : (
              (() => {
                const totalPlayers = gameMode === 'kaaliteeri' ? hands.length : 4;
                const trickCompleted = currentTrick.length >= totalPlayers;
                const effTrump =
                  gameMode === 'bidwhist' && bwDirection === 'notrump' ? null : trumpSuit;
                const previewWinner = trickCompleted
                  ? resolveTrickWinnerCustom(
                      currentTrick,
                      effTrump,
                      gameMode === 'bidwhist' && bwDirection === 'downtown',
                    )
                  : null;
                const previewWinnerSeat = previewWinner?.seatIndex ?? null;
                return (
                  <div className="flex flex-col items-center gap-2">
                    {previewWinnerSeat !== null && (
                      <span className="text-[11px] font-bold text-[#F3D785]">
                        {seatLabels[previewWinnerSeat] ?? `Seat ${previewWinnerSeat + 1}`} wins the trick
                      </span>
                    )}
                    <div className="flex flex-wrap items-center justify-center gap-4">
                      {currentTrick.map((play, idx) => {
                        const isLatest = idx === currentTrick.length - 1;
                        const isWinner = previewWinnerSeat === play.seatIndex;
                        return (
                          <div key={`${play.card.id}-${idx}`} className="flex flex-col items-center gap-1">
                            <PlayingCard
                              card={play.card}
                              cardFace={customization.cardFace}
                              largeIndex={customization.largeIndex}
                              roundedCorners={customization.roundedCorners}
                              size="md"
                              entryDirection={getSeatEntryDirection(play.seatIndex, totalPlayers)}
                              isLatestPlay={trickCompleted ? isWinner : isLatest}
                            />
                            <span
                              className={`text-[11px] font-semibold ${
                                isWinner || (!trickCompleted && isLatest)
                                  ? 'text-[#F3D785]'
                                  : 'text-white/80'
                              }`}
                            >
                              {seatLabels[play.seatIndex] ?? `Seat ${play.seatIndex + 1}`}
                              {isWinner ? ' · Wins' : !trickCompleted && isLatest ? ' · Latest' : ''}
                            </span>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                );
              })()
            )}
          </div>
        )}

      {/* SEEP FLOOR */}
      {gameMode === 'seep' && (
        <div className="space-y-3">
          <div className="p-3 rounded-xl bg-black/25 border border-white/10 space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="text-white/85 font-semibold">
                Floor Cards & Houses (Tap floor targets after picking a hand card)
              </span>
              <span className="text-[#F3D785] tabular-nums">{seepFloor.length} piles</span>
            </div>
            <div className="flex flex-wrap items-center gap-3 pt-1">
              {seepFloor.length === 0 ? (
                <span className="text-xs text-emerald-200/80">Floor clear! Sweep ready.</span>
              ) : (
                seepFloor.map((grp) => {
                  const sel = seepSelectedFloorIds.includes(grp.id);
                  return (
                    <button
                      key={grp.id}
                      type="button"
                      onClick={() =>
                        setSeepSelectedFloorIds((prev) =>
                          prev.includes(grp.id) ? prev.filter((x) => x !== grp.id) : [...prev, grp.id],
                        )
                      }
                      className={`p-1.5 rounded-xl border transition-all cursor-pointer flex flex-col items-center gap-1 ${
                        sel
                          ? 'bg-[#EED27E]/25 border-[#EED27E]'
                          : 'bg-black/30 border-white/15 hover:border-white/35'
                      }`}
                    >
                      <div className="flex items-center -space-x-4">
                        {grp.cards.map((c) => (
                          <PlayingCard
                            key={c.id}
                            card={c}
                            size="sm"
                            cardFace={customization.cardFace}
                            largeIndex={customization.largeIndex}
                            roundedCorners={customization.roundedCorners}
                          />
                        ))}
                      </div>
                      <span className="text-[10px] font-bold text-[#F3D785]">
                        {grp.isHouse ? `House ${grp.value}` : `Val ${grp.value}`}
                      </span>
                    </button>
                  );
                })
              )}
            </div>
          </div>

          {seepTurn === 0 && !summary && (
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                disabled={!seepSelectedHandId || seepSelectedFloorIds.length === 0}
                onClick={handleSeepCapture}
                className="px-3.5 py-2 bg-[#EED27E] disabled:opacity-40 text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
              >
                Capture Match / Sum
              </button>
              <button
                type="button"
                disabled={!seepSelectedHandId || seepSelectedFloorIds.length !== 1}
                onClick={handleSeepBuildHouse}
                className="px-3.5 py-2 bg-emerald-400 disabled:opacity-40 text-slate-950 text-xs font-bold rounded-xl cursor-pointer"
              >
                Build House (9–12)
              </button>
              <button
                type="button"
                disabled={!seepSelectedHandId}
                onClick={handleSeepThrow}
                className="px-3.5 py-2 bg-white/10 disabled:opacity-40 text-white text-xs font-semibold rounded-xl cursor-pointer"
              >
                Throw Loose Card
              </button>
            </div>
          )}
        </div>
      )}

      {/* 7 UP – 7 DOWN TABLE */}
      {gameMode === 'sevenupdown' && (
        <div className="py-4 flex flex-col items-center gap-4">
          <div className="flex items-center gap-2 text-xs">
            <span className="text-white/80">Stake:</span>
            {[25, 50, 100, 250].map((amt) => (
              <button
                key={amt}
                type="button"
                onClick={() => setSudBet(amt)}
                className={`px-3 py-1 rounded-lg font-bold cursor-pointer tabular-nums ${
                  sudBet === amt ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                {amt}
              </button>
            ))}
          </div>

          <div className="flex items-center justify-center gap-5">
            <PlayingCard
              faceDown
              size="lg"
              cardBack={customization.cardBack}
              roundedCorners={customization.roundedCorners}
            />
            {sudLastCard ? (
              <PlayingCard
                card={sudLastCard}
                size="lg"
                cardFace={customization.cardFace}
                largeIndex={customization.largeIndex}
                roundedCorners={customization.roundedCorners}
              />
            ) : (
              <div className="w-20 h-28 rounded-xl border border-dashed border-white/30 flex items-center justify-center text-xs text-white/55">
                Pick Call
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-center gap-3">
            <button
              type="button"
              onClick={() => handleSudPick('down')}
              className="px-5 py-2.5 bg-sky-400 text-slate-950 text-xs font-bold rounded-xl cursor-pointer"
            >
              7 DOWN (A–6) · 1:1
            </button>
            <button
              type="button"
              onClick={() => handleSudPick('seven')}
              className="px-5 py-2.5 bg-[#EED27E] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer inline-flex items-center gap-1"
            >
              <Sparkles className="w-3.5 h-3.5" /> LUCKY 7 (=7) · 4x
            </button>
            <button
              type="button"
              onClick={() => handleSudPick('up')}
              className="px-5 py-2.5 bg-emerald-400 text-slate-950 text-xs font-bold rounded-xl cursor-pointer"
            >
              7 UP (8–K) · 1:1
            </button>
          </div>

          {sudHistory.length > 0 && (
            <div className="flex items-center gap-1.5 text-[11px] text-white/75">
              <span>Recent:</span>
              {sudHistory.map((c, idx) => (
                <span key={`${c.id}-${idx}`} className="px-1.5 py-0.5 rounded bg-black/35">
                  {c.rank}
                  {SUIT_SYMBOL[c.suit]}
                </span>
              ))}
            </div>
          )}
        </div>
      )}

      {/* 3-CARD POKER TABLE */}
      {gameMode === 'threecardpoker' && (
        <div className="py-3 flex flex-col items-center gap-4">
          <div className="flex flex-wrap items-center justify-center gap-3 text-xs">
            <span>Ante:</span>
            {[25, 50, 100].map((a) => (
              <button
                key={a}
                type="button"
                disabled={tcpPhase === 'decision'}
                onClick={() => setTcpAnte(a)}
                className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                  tcpAnte === a ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                {a}
              </button>
            ))}
            <span>Pair Bonus:</span>
            {[0, 25, 50].map((p) => (
              <button
                key={p}
                type="button"
                disabled={tcpPhase === 'decision'}
                onClick={() => setTcpPairPlus(p)}
                className={`px-2.5 py-1 rounded-lg font-bold cursor-pointer ${
                  tcpPairPlus === p ? 'bg-emerald-300 text-slate-950' : 'bg-white/10 text-white'
                }`}
              >
                {p === 0 ? 'Off' : p}
              </button>
            ))}
          </div>

          {tcpPhase !== 'bet' && (
            <div className="grid sm:grid-cols-2 gap-6 items-center">
              <div className="flex flex-col items-center gap-2">
                <span className="text-xs text-white/80 font-semibold">
                  Dealer {tcpPhase === 'showdown' ? `(${evaluateThreeCardHand(tcpDealer).label})` : '(Q+ Qualifies)'}
                </span>
                <div className="flex items-center gap-2">
                  {tcpDealer.map((c) => (
                    <PlayingCard
                      key={c.id}
                      card={c}
                      faceDown={tcpPhase !== 'showdown'}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      size="md"
                    />
                  ))}
                </div>
              </div>
              <div className="flex flex-col items-center gap-2">
                <span className="text-xs text-[#F3D785] font-semibold">
                  {playerName} ({evaluateThreeCardHand(tcpPlayer).label})
                </span>
                <div className="flex items-center gap-2">
                  {tcpPlayer.map((c) => (
                    <PlayingCard
                      key={c.id}
                      card={c}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      size="md"
                    />
                  ))}
                </div>
              </div>
            </div>
          )}

          <div className="flex items-center gap-3">
            {tcpPhase !== 'decision' ? (
              <button
                type="button"
                onClick={handleTcpDeal}
                className="px-5 py-2.5 bg-[#EED27E] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
              >
                {tcpPhase === 'bet' ? 'Deal 3-Card Hand' : 'Deal Next Hand'}
              </button>
            ) : (
              <>
                <button
                  type="button"
                  onClick={() => handleTcpResolve(true)}
                  className="px-5 py-2.5 bg-emerald-400 text-slate-950 text-xs font-bold rounded-xl cursor-pointer"
                >
                  Play (+{tcpAnte})
                </button>
                <button
                  type="button"
                  onClick={() => handleTcpResolve(false)}
                  className="px-5 py-2.5 bg-white/15 text-white text-xs font-bold rounded-xl cursor-pointer"
                >
                  Fold
                </button>
              </>
            )}
          </div>
        </div>
      )}

      {/* OMAHA HOLD'EM TABLE */}
      {gameMode === 'omaha' && (
        <div className="space-y-4">
          <div className="p-3 rounded-xl bg-black/25 border border-white/10 flex flex-col items-center gap-2">
            <span className="text-xs font-semibold text-[#F3D785]">
              Community Board (Strictly 2 Hole + 3 Board) · Your Best:{' '}
              {evaluateOmahaStrict(omahaHands[0] ?? [], omahaBoard).label}
            </span>
            <div className="flex flex-wrap items-center justify-center gap-2 min-h-[92px]">
              {omahaBoard.length === 0 ? (
                <span className="text-xs text-white/60">Pre-Flop · Tap Bet or Check to deal the Flop</span>
              ) : (
                omahaBoard.map((c, idx) => (
                  <PlayingCard
                    key={c.id}
                    card={c}
                    size="md"
                    cardFace={customization.cardFace}
                    largeIndex={customization.largeIndex}
                    dealIndex={idx}
                  />
                ))
              )}
            </div>
          </div>

          {omahaStreet === 'showdown' && (
            <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 text-xs">
              {omahaHands.slice(1).map((h, i) => {
                const seat = i + 1;
                const ev = evaluateOmahaStrict(h, omahaBoard);
                return (
                  <div key={seat} className="p-2 rounded-lg bg-black/30 border border-white/10">
                    <div className="font-semibold text-white">{seatLabels[seat]}</div>
                    <div className="text-[#F3D785]">{ev.label}</div>
                  </div>
                );
              })}
            </div>
          )}

          <div className="flex flex-wrap items-center justify-center gap-3">
            {omahaStreet !== 'showdown' && (
              <>
                <button
                  type="button"
                  onClick={() => advanceOmahaStreet(0)}
                  className="px-4 py-2 bg-white text-slate-950 text-xs font-bold rounded-xl cursor-pointer"
                >
                  Check / Call
                </button>
                <button
                  type="button"
                  onClick={() => advanceOmahaStreet(50)}
                  className="px-4 py-2 bg-[#EED27E] text-[#1A1306] text-xs font-bold rounded-xl cursor-pointer"
                >
                  Bet +50
                </button>
                <button
                  type="button"
                  onClick={() => advanceOmahaStreet(150)}
                  className="px-4 py-2 bg-emerald-400 text-slate-950 text-xs font-bold rounded-xl cursor-pointer"
                >
                  Pot Raise +150
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setOmahaStreet('showdown');
                    setSummary({
                      won: false,
                      headline: 'Folded Omaha Hand',
                      detail: `Gave up pot of ${omahaPot} chips.`,
                    });
                    onMatchComplete(false, 'omaha', -25);
                  }}
                  className="px-4 py-2 bg-white/10 text-white text-xs font-semibold rounded-xl cursor-pointer"
                >
                  Fold
                </button>
              </>
            )}
          </div>
        </div>
      )}

      {/* PLAYER HAND DOCK FOR CARD-HAND GAMES */}
      {(gameMode === 'kaaliteeri' ||
        gameMode === 'seep' ||
        gameMode === 'bidwhist' ||
        gameMode === 'minibridge' ||
        gameMode === 'omaha') && (
        <div className="pt-3 border-t border-white/10 space-y-2">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="font-semibold text-white">{playerName}&apos;s Hand</span>
            <div className="flex items-center gap-3">
              <ArrangeHandBar
                styles={gameMode === 'seep' ? ['rank', 'color'] : ['color', 'rank']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  if (gameMode === 'omaha') {
                    setOmahaHands((prev) =>
                      prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                    );
                  } else {
                    setHands((prev) =>
                      prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                    );
                  }
                  playCardSnap(customization.soundEnabled);
                }}
              />
              <span className="text-white/75 tabular-nums">
                {(gameMode === 'omaha' ? omahaHands[0] : hands[0])?.length ?? 0} cards
              </span>
            </div>
          </div>
          <div className="flex items-center -space-x-2 sm:-space-x-1.5 overflow-x-auto pb-2 pt-3 px-2">
            {(gameMode === 'omaha' ? omahaHands[0] ?? [] : hands[0] ?? []).map((card, idx) => {
              const isTrick =
                gameMode === 'kaaliteeri' || gameMode === 'bidwhist' || gameMode === 'minibridge';
              const lead = currentTrick[0]?.card.suit ?? null;
              const legalTrickIds = new Set(
                isTrick ? getLegalWhistCards(hands[0] ?? [], lead).map((c) => c.id) : [],
              );
              const totalPlayers = gameMode === 'kaaliteeri' ? hands.length : 4;
              const canPlayTrick =
                isTrick && phase === 'play' && turnSeat === 0 && !summary && currentTrick.length < totalPlayers;
              const isKittyPick = gameMode === 'bidwhist' && phase === 'kitty';
              const isSeepTurn = gameMode === 'seep' && seepTurn === 0 && !summary;

              const isLegal = isTrick
                ? legalTrickIds.has(card.id)
                : isKittyPick || isSeepTurn || gameMode === 'omaha';
              const selected =
                selectedCardId === card.id ||
                seepSelectedHandId === card.id ||
                bwDiscardSel.includes(card.id);

              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardBack={customization.cardBack}
                  cardFace={customization.cardFace}
                  largeIndex={customization.largeIndex}
                  roundedCorners={customization.roundedCorners}
                  playable={(canPlayTrick && isLegal) || isKittyPick || isSeepTurn}
                  dimmed={canPlayTrick && !isLegal}
                  selected={selected}
                  dealIndex={idx}
                  onClick={() => {
                    if (isKittyPick) {
                      setBwDiscardSel((prev) =>
                        prev.includes(card.id)
                          ? prev.filter((x) => x !== card.id)
                          : prev.length < 4
                            ? [...prev, card.id]
                            : prev,
                      );
                    } else if (isSeepTurn) {
                      setSeepSelectedHandId((prev) => (prev === card.id ? null : card.id));
                    } else if (canPlayTrick) {
                      handlePlayTrickCard(0, card);
                    }
                  }}
                  onSwipeUp={() => {
                    if (canPlayTrick && isLegal) handlePlayTrickCard(0, card);
                  }}
                  onLongPress={() => {
                    triggerHaptic('tap', customization.hapticsEnabled);
                    onHoldRule(
                      describeCardInGame(
                        card,
                        gameMode,
                        trumpSuit,
                        trumpSuit ?? 'spades',
                        isLegal,
                      ),
                    );
                  }}
                />
              );
            })}
          </div>
        </div>
      )}

      {summary && (
        <div className="p-4 rounded-xl bg-black/50 border border-[#EED27E]/60 text-center space-y-3">
          <div className="text-xs font-bold text-[#EED27E]">
            {summary.won ? 'Round Victory' : 'Round Complete'}
          </div>
          <div className="text-base font-bold text-white">{summary.headline}</div>
          <div className="text-xs text-emerald-100/80">{summary.detail}</div>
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
