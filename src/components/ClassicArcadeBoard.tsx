import {CheckCircle2, Hand, RefreshCw, Zap} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {
  type CardArrangeStyle,
  RANK_POWER,
  SUITS,
  SUIT_LABEL,
  SUIT_SYMBOL,
  arrangeHandByStyle,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import {analyzeRummyHand, rummyCardPoints} from '../engine/gujaratRules';
import type {AIDifficulty, Card, DeckCustomization, GameMode, Rank, Suit} from '../types/game';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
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

export type ClassicArcadeMode =
  | 'ginrummy'
  | 'president'
  | 'euchre'
  | 'donkey'
  | 'speed'
  | 'war'
  | 'slapjack';

interface ClassicArcadeBoardProps {
  gameMode: ClassicArcadeMode;
  difficulty: AIDifficulty;
  playerName: string;
  seatLabels: string[];
  customization: DeckCustomization;
  resetSignal: number;
  onHoldRule: (note: string | null) => void;
  onMatchComplete: (won: boolean, gameMode: GameMode) => void;
  onCharacterReact?: CharacterReactionCallback;
  onReturnLobby?: () => void;
}

const PRES_RANK: Record<Rank, number> = {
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
  A: 14,
  '2': 15,
};

function euchrePower(card: Card, trump: Suit, leadSuit: Suit): number {
  const leftBowerSuit: Suit =
    trump === 'spades'
      ? 'clubs'
      : trump === 'clubs'
        ? 'spades'
        : trump === 'hearts'
          ? 'diamonds'
          : 'hearts';
  if (card.rank === 'J' && card.suit === trump) return 100;
  if (card.rank === 'J' && card.suit === leftBowerSuit) return 99;
  const effSuit = card.rank === 'J' && card.suit === leftBowerSuit ? trump : card.suit;
  const base = RANK_POWER[card.rank];
  if (effSuit === trump) return 50 + base;
  if (effSuit === leadSuit) return 20 + base;
  return base;
}

export function ClassicArcadeBoard({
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
}: ClassicArcadeBoardProps) {
  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{
    won: boolean;
    headline: string;
    detail: string;
    showdownHands?: ShowdownHandEntry[];
  } | null>(null);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('sets');
  const timerRef = useRef<number | null>(null);

  // ── 1. GIN RUMMY ───────────────────────────────────────────────────
  const [ginHand, setGinHand] = useState<Card[]>([]);
  const [ginBotHand, setGinBotHand] = useState<Card[]>([]);
  const [ginStock, setGinStock] = useState<Card[]>([]);
  const [ginDiscard, setGinDiscard] = useState<Card[]>([]);
  const [ginPhase, setGinPhase] = useState<'draw' | 'discard' | 'bot'>('draw');

  // ── 2. PRESIDENT ───────────────────────────────────────────────────
  const [presHands, setPresHands] = useState<Card[][]>([[], [], [], []]);
  const [presLastPlay, setPresLastPlay] = useState<{seat: number; card: Card} | null>(null);
  const [presTurn, setPresTurn] = useState(0);
  const [presPassCount, setPresPassCount] = useState(0);
  const [presOutOrder, setPresOutOrder] = useState<number[]>([]);

  // ── 3. EUCHRE ──────────────────────────────────────────────────────
  const [euchreHands, setEuchreHands] = useState<Card[][]>([[], [], [], []]);
  const [euchreTrump, setEuchreTrump] = useState<Suit>('spades');
  const [euchreNeedsTrump, setEuchreNeedsTrump] = useState(true);
  const [euchreTrick, setEuchreTrick] = useState<{seat: number; card: Card}[]>([]);
  const [euchreTricks, setEuchreTricks] = useState<[number, number]>([0, 0]);
  const [euchreTurn, setEuchreTurn] = useState(0);

  // ── 4. DONKEY (GADHA) ──────────────────────────────────────────────
  const [donkeyHands, setDonkeyHands] = useState<Card[][]>([[], [], [], []]);
  const [donkeyRounds, setDonkeyRounds] = useState(0);

  // ── 5. SPEED (SPIT) ────────────────────────────────────────────────
  const [speedPlayerHand, setSpeedPlayerHand] = useState<Card[]>([]);
  const [speedPlayerReserve, setSpeedPlayerReserve] = useState<Card[]>([]);
  const [speedBotCount, setSpeedBotCount] = useState(20);
  const [speedCenters, setSpeedCenters] = useState<[Card | null, Card | null]>([null, null]);
  const [speedReservePool, setSpeedReservePool] = useState<Card[]>([]);

  // ── 6. WAR (BATTLE) ────────────────────────────────────────────────
  const [warPlayerDeck, setWarPlayerDeck] = useState<Card[]>([]);
  const [warBotDeck, setWarBotDeck] = useState<Card[]>([]);
  const [warCards, setWarCards] = useState<{p: Card | null; b: Card | null}>({p: null, b: null});
  const [warWins, setWarWins] = useState<[number, number]>([0, 0]);

  // ── 7. SLAPJACK ────────────────────────────────────────────────────
  const [slapDeck, setSlapDeck] = useState<Card[]>([]);
  const [slapPile, setSlapPile] = useState<Card[]>([]);
  const [slapScore, setSlapScore] = useState<[number, number]>([0, 0]);

  const clearTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  const dealNew = () => {
    clearTimer();
    setSummary(null);
    onHoldRule(null);
    setArrangeStyle(
      gameMode === 'ginrummy' || gameMode === 'donkey'
        ? 'sets'
        : gameMode === 'president'
          ? 'rank'
          : 'color',
    );
    for (let i = 0; i < 3; i++) playCardDeal(customization.soundEnabled, i);
    const deck = shuffleDeck(createStandardDeck());

    if (gameMode === 'ginrummy') {
      setGinHand(sortHand(deck.slice(0, 10)));
      setGinBotHand(sortHand(deck.slice(10, 20)));
      setGinDiscard([deck[20]]);
      setGinStock(deck.slice(21));
      setGinPhase('draw');
      setBanner('Draw from Stock or Discard, then discard 1 card. Knock at ≤ 10 deadwood!');
      return;
    }

    if (gameMode === 'president') {
      setPresHands([
        sortHand(deck.slice(0, 13)),
        sortHand(deck.slice(13, 26)),
        sortHand(deck.slice(26, 39)),
        sortHand(deck.slice(39, 52)),
      ]);
      setPresLastPlay(null);
      setPresTurn(0);
      setPresPassCount(0);
      setPresOutOrder([]);
      setBanner('Your lead (2 burns & clears pile, 3 is lowest). Tap or slide up any card!');
      return;
    }

    if (gameMode === 'euchre') {
      const deck24 = shuffleDeck(
        deck.filter((c) => ['9', '10', 'J', 'Q', 'K', 'A'].includes(c.rank)),
      );
      setEuchreHands([
        sortHand(deck24.slice(0, 5)),
        sortHand(deck24.slice(5, 10)),
        sortHand(deck24.slice(10, 15)),
        sortHand(deck24.slice(15, 20)),
      ]);
      setEuchreTrump('spades');
      setEuchreNeedsTrump(true);
      setEuchreTrick([]);
      setEuchreTricks([0, 0]);
      setEuchreTurn(0);
      setBanner('Pick Trump suit for Euchre (Right & Left Bower active).');
      return;
    }

    if (gameMode === 'donkey') {
      const ranks4: Rank[] = ['A', 'K', 'Q', 'J'];
      const mini = shuffleDeck(
        SUITS.flatMap((s) => ranks4.map((r) => ({id: `${s}-${r}`, suit: s, rank: r}))),
      );
      setDonkeyHands([mini.slice(0, 4), mini.slice(4, 8), mini.slice(8, 12), mini.slice(12, 16)]);
      setDonkeyRounds(0);
      setBanner('Tap any card to pass clockwise · Collect 4 of a kind first!');
      return;
    }

    if (gameMode === 'speed') {
      setSpeedPlayerHand(deck.slice(0, 5));
      setSpeedPlayerReserve(deck.slice(5, 20));
      setSpeedBotCount(20);
      setSpeedCenters([deck[20], deck[21]]);
      setSpeedReservePool(deck.slice(22));
      setBanner('Play cards ±1 rank of either center pile as fast as you can!');
      return;
    }

    if (gameMode === 'war') {
      setWarPlayerDeck(deck.slice(0, 26));
      setWarBotDeck(deck.slice(26, 52));
      setWarCards({p: null, b: null});
      setWarWins([0, 0]);
      setBanner('Tap Battle Flip or slide the deck up to duel! First to 8 wins takes match.');
      return;
    }

    // Slapjack
    setSlapDeck(deck);
    setSlapPile([]);
    setSlapScore([0, 0]);
    setBanner('Watch the center pile — tap SLAP NOW whenever a Jack (J) appears!');
  };

  useEffect(() => {
    dealNew();
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, resetSignal]);

  // ── PRESIDENT LOOP ─────────────────────────────────────────────────
  const findNextActivePresSeat = (fromSeat: number, handsList: Card[][]): number => {
    for (let step = 1; step <= handsList.length; step++) {
      const candidate = (fromSeat + step) % handsList.length;
      if ((handsList[candidate]?.length ?? 0) > 0) return candidate;
    }
    return 0;
  };

  const finishPresidentPodium = (order: number[]) => {
    const place = order.indexOf(0) + 1;
    const titles = ['President (#1)', 'Vice President (#2)', 'Citizen (#3)', 'Scum (#4)'];
    const won = place === 1;
    playTrumpChime(customization.soundEnabled);
    onMatchComplete(won, 'president');
    setSummary({
      won,
      headline: won ? 'You Are President! (#1)' : `Finished ${titles[place - 1] ?? `#${place}`}`,
      detail: `Final Podium: ${order.map((s, idx) => `#${idx + 1} ${seatLabels[s]}`).join(' · ')}.`,
    });
  };

  const fastForwardPresident = () => {
    if (gameMode !== 'president' || summary) return;
    clearTimer();
    const order = [...presOutOrder];
    const remaining = presHands
      .map((h, seat) => ({seat, count: h.length}))
      .filter((x) => x.count > 0 && !order.includes(x.seat))
      .sort((a, b) => a.count - b.count);
    finishPresidentPodium([...order, ...remaining.map((r) => r.seat)]);
  };

  useEffect(() => {
    if (gameMode !== 'president' || summary) return;
    if (presTurn === 0 && (presHands[0]?.length ?? 0) > 0) return;

    timerRef.current = window.setTimeout(() => {
      const botHand = presHands[presTurn] ?? [];
      if (botHand.length === 0) {
        setPresTurn(findNextActivePresSeat(presTurn, presHands));
        return;
      }

      const activeSeats = presHands.filter((h) => h.length > 0).length;
      const minRank = presLastPlay ? PRES_RANK[presLastPlay.card.rank] : 0;
      const legal = [...botHand]
        .filter((c) => PRES_RANK[c.rank] > minRank)
        .sort((a, b) => PRES_RANK[a.rank] - PRES_RANK[b.rank]);

      if (legal.length === 0) {
        const nextPass = presPassCount + 1;
        if (nextPass >= Math.max(1, activeSeats - 1) && presLastPlay) {
          const resetSeat =
            (presHands[presLastPlay.seat]?.length ?? 0) > 0
              ? presLastPlay.seat
              : findNextActivePresSeat(presLastPlay.seat, presHands);
          setPresLastPlay(null);
          setPresPassCount(0);
          setPresTurn(resetSeat);
          setBanner(`${seatLabels[presTurn]} passed · Pile cleared! ${seatLabels[resetSeat]} leads.`);
        } else {
          setPresPassCount(nextPass);
          setPresTurn(findNextActivePresSeat(presTurn, presHands));
          setBanner(`${seatLabels[presTurn]} passed.`);
        }
        return;
      }

      const played = legal[0];
      const nextHands = presHands.map((h, i) =>
        i === presTurn ? h.filter((c) => c.id !== played.id) : h,
      );
      setPresHands(nextHands);
      playCardSnap(customization.soundEnabled);

      let nextOrder = presOutOrder;
      if (nextHands[presTurn].length === 0 && !nextOrder.includes(presTurn)) {
        nextOrder = [...nextOrder, presTurn];
        setPresOutOrder(nextOrder);
      }

      const remainingSeats = nextHands
        .map((h, idx) => ({idx, len: h.length}))
        .filter((x) => x.len > 0);
      if (remainingSeats.length <= 1) {
        const finalOrder =
          remainingSeats.length === 1 && !nextOrder.includes(remainingSeats[0].idx)
            ? [...nextOrder, remainingSeats[0].idx]
            : nextOrder;
        finishPresidentPodium(finalOrder);
        return;
      }

      const isBombTwo = played.rank === '2';
      if (isBombTwo) {
        setPresLastPlay(null);
        setPresPassCount(0);
        const leadNext =
          nextHands[presTurn].length > 0 ? presTurn : findNextActivePresSeat(presTurn, nextHands);
        setPresTurn(leadNext);
        setBanner(`${seatLabels[presTurn]} burned the pile with 2${SUIT_SYMBOL[played.suit]}!`);
      } else {
        setPresLastPlay({seat: presTurn, card: played});
        setPresPassCount(0);
        setPresTurn(findNextActivePresSeat(presTurn, nextHands));
        setBanner(
          nextHands[presTurn].length === 0
            ? `${seatLabels[presTurn]} finished #${nextOrder.length}!`
            : `${seatLabels[presTurn]} played ${played.rank}${SUIT_SYMBOL[played.suit]}.`,
        );
      }
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, presTurn, summary, presLastPlay, presPassCount, presOutOrder.length, presHands.map((h) => h.length).join(',')]);

  // ── EUCHRE LOOP ────────────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'euchre' || euchreNeedsTrump || summary) return;
    if (euchreTurn === 0 && euchreTrick.length < 4) return;

    if (euchreTrick.length === 4) {
      timerRef.current = window.setTimeout(() => {
        const lead = euchreTrick[0].card.suit;
        let best = euchreTrick[0];
        for (let i = 1; i < 4; i++) {
          if (
            euchrePower(euchreTrick[i].card, euchreTrump, lead) >
            euchrePower(best.card, euchreTrump, lead)
          ) {
            best = euchreTrick[i];
          }
        }
        const nextScores: [number, number] = [...euchreTricks] as [number, number];
        nextScores[best.seat % 2 === 0 ? 0 : 1] += 1;
        setEuchreTricks(nextScores);
        setEuchreTrick([]);

        if (nextScores[0] + nextScores[1] >= 5) {
          const won = nextScores[0] >= 3;
          playTrumpChime(customization.soundEnabled);
          onMatchComplete(won, 'euchre');
          setSummary({
            won,
            headline: won
              ? nextScores[0] === 5
                ? 'Euchre March! (5–0)'
                : 'Your Team Won the Hand!'
              : 'Euchred by Opponents',
            detail: `Tricks: You & ${seatLabels[2]} ${nextScores[0]} — Opponents ${nextScores[1]}.`,
          });
          return;
        }
        setEuchreTurn(best.seat);
        setBanner(`${seatLabels[best.seat]} won the Euchre trick.`);
      }, 1650);
      return () => clearTimer();
    }

    timerRef.current = window.setTimeout(() => {
      const botHand = euchreHands[euchreTurn] ?? [];
      const lead = euchreTrick[0]?.card.suit ?? null;
      const suited = lead ? botHand.filter((c) => c.suit === lead) : botHand;
      const pool = suited.length > 0 ? suited : botHand;
      const pick = pool[Math.floor(Math.random() * pool.length)];
      setEuchreHands((prev) =>
        prev.map((h, i) => (i === euchreTurn ? h.filter((c) => c.id !== pick.id) : h)),
      );
      setEuchreTrick((prev) => [...prev, {seat: euchreTurn, card: pick}]);
      playCardSnap(customization.soundEnabled);
      setEuchreTurn((euchreTurn + 1) % 4);
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, euchreNeedsTrump, euchreTurn, euchreTrick.length, summary]);

  // ── SPEED BOT LOOP ─────────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'speed' || summary) return;
    const interval = window.setInterval(() => {
      setSpeedBotCount((c) => {
        if (c <= 1) {
          clearInterval(interval);
          onMatchComplete(false, 'speed');
          setSummary({
            won: false,
            headline: `${seatLabels[1]} Finished Speed First!`,
            detail: 'Try sliding ±1 rank matches even faster next round.',
          });
          return 0;
        }
        return c - 1;
      });
    }, difficulty === 'grandmaster' ? 1900 : difficulty === 'tactical' ? 2700 : 3800);
    return () => window.clearInterval(interval);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, difficulty, summary]);

  // ── SLAPJACK AUTO-FLIP LOOP ────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'slapjack' || summary || slapDeck.length === 0) return;
    timerRef.current = window.setTimeout(() => {
      const next = slapDeck[0];
      setSlapDeck((d) => d.slice(1));
      setSlapPile((p) => [...p, next]);
      playCardSnap(customization.soundEnabled);
      if (slapDeck.length <= 1) {
        const won = slapScore[0] >= slapScore[1];
        onMatchComplete(won, 'slapjack');
        setSummary({
          won,
          headline: won ? 'Fastest Slap Winner!' : `${seatLabels[1]} Out-Slapped You`,
          detail: `Final Slaps: You ${slapScore[0]} — Bot ${slapScore[1]}.`,
        });
      }
    }, 1250);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, slapDeck.length, summary]);

  // ── GAME ACTIONS ───────────────────────────────────────────────────
  const ginAnalysis = gameMode === 'ginrummy' ? analyzeRummyHand(ginHand, '2') : null;

  const isSpeedLegal = (card: Card, center: Card | null): boolean => {
    if (!center) return false;
    const diff = Math.abs(RANK_POWER[card.rank] - RANK_POWER[center.rank]);
    return diff === 1 || diff === 12; // A <-> K wrap
  };

  const playSpeedCard = (card: Card) => {
    const matchIdx = isSpeedLegal(card, speedCenters[0])
      ? 0
      : isSpeedLegal(card, speedCenters[1])
        ? 1
        : -1;
    if (matchIdx === -1) {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', 'Off rank!');
      return;
    }
    const nextCenters: [Card | null, Card | null] = [...speedCenters] as [Card | null, Card | null];
    nextCenters[matchIdx] = card;
    setSpeedCenters(nextCenters);

    const trimmedHand = speedPlayerHand.filter((c) => c.id !== card.id);
    const refill = speedPlayerReserve[0];
    const nextReserve = refill ? speedPlayerReserve.slice(1) : [];
    const nextHand = refill ? [...trimmedHand, refill] : trimmedHand;
    setSpeedPlayerHand(nextHand);
    setSpeedPlayerReserve(nextReserve);
    playCardSnap(customization.soundEnabled);

    if (nextHand.length === 0 && nextReserve.length === 0) {
      playTrumpChime(customization.soundEnabled);
      onMatchComplete(true, 'speed');
      setSummary({
        won: true,
        headline: 'SPEED Victory!',
        detail: `You cleared all 20 cards before ${seatLabels[1]}.`,
      });
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-white/10 text-xs">
        <span className="font-medium text-white/90">{banner}</span>
        {gameMode === 'ginrummy' && ginAnalysis && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Deadwood: {ginAnalysis.deadwoodPoints} pts
          </span>
        )}
        {gameMode === 'war' && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Score: You {warWins[0]} — Bot {warWins[1]}
          </span>
        )}
        {gameMode === 'slapjack' && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Slaps: You {slapScore[0]} — Bot {slapScore[1]}
          </span>
        )}
      </div>

      {/* ─── 1. GIN RUMMY ─────────────────────────────────────────────── */}
      {gameMode === 'ginrummy' && ginAnalysis && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-center gap-6 py-4 rounded-2xl bg-black/25 border border-white/10">
            <div className="flex flex-col items-center gap-1.5">
              <PlayingCard
                faceDown
                cardBack={customization.cardBack}
                size="md"
                onClick={() => {
                  if (ginPhase !== 'draw' || ginStock.length === 0) return;
                  setGinHand((h) => arrangeHandByStyle([...h, ginStock[0]], arrangeStyle));
                  setGinStock((s) => s.slice(1));
                  setGinPhase('discard');
                  playCardDeal(customization.soundEnabled, 0);
                }}
              />
              <span className="text-xs text-white/80">Stock ({ginStock.length})</span>
            </div>
            {ginDiscard.length > 0 && (
              <div className="flex flex-col items-center gap-1.5">
                <PlayingCard
                  card={ginDiscard[ginDiscard.length - 1]}
                  cardFace={customization.cardFace}
                  size="md"
                  onClick={() => {
                    if (ginPhase !== 'draw') return;
                    const top = ginDiscard[ginDiscard.length - 1];
                    setGinDiscard((d) => d.slice(0, -1));
                    setGinHand((h) => arrangeHandByStyle([...h, top], arrangeStyle));
                    setGinPhase('discard');
                    playCardSnap(customization.soundEnabled);
                  }}
                />
                <span className="text-xs text-white/80">Open Discard</span>
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span>{ginPhase === 'draw' ? 'Step 1: Draw 1 card' : 'Step 2: Tap/slide 1 card to discard'}</span>
            <div className="flex flex-wrap items-center gap-2">
              <ArrangeHandBar
                styles={['sets', 'sequences', 'color']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  setGinHand((h) => arrangeHandByStyle(h, style));
                  playCardSnap(customization.soundEnabled);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
              />
              <button
                type="button"
                disabled={ginAnalysis.deadwoodPoints > 10}
                onClick={() => {
                  playTrumpChime(customization.soundEnabled);
                  onMatchComplete(true, 'ginrummy');
                  const oppAn = analyzeRummyHand(ginBotHand, '2');
                  const rows: ShowdownHandEntry[] = [
                    {
                      name: seatLabels[0] ?? playerName,
                      cards: sortHand(ginHand),
                      scoreLabel: ginAnalysis.deadwoodPoints === 0 ? 'GIN (0 DW)' : `${ginAnalysis.deadwoodPoints} DW`,
                      isWinner: true,
                      subtitle: `Melds ${ginAnalysis.pureSequences.length + ginAnalysis.impureSequences.length + ginAnalysis.sets.length}`,
                    },
                    {
                      name: seatLabels[1] ?? 'Opponent',
                      cards: sortHand(ginBotHand),
                      scoreLabel: oppAn.deadwoodPoints === 0 ? 'GIN (0 DW)' : `${oppAn.deadwoodPoints} DW`,
                      isWinner: false,
                      subtitle: `Melds ${oppAn.pureSequences.length + oppAn.impureSequences.length + oppAn.sets.length}`,
                    },
                  ];
                  setSummary({
                    won: true,
                    headline: ginAnalysis.deadwoodPoints === 0 ? 'GIN! (0 Deadwood)' : `Knocked at ${ginAnalysis.deadwoodPoints} pts!`,
                    detail: `Beat ${seatLabels[1]} cleanly.`,
                    showdownHands: rows,
                  });
                }}
                className="px-4 py-1.5 rounded-xl bg-emerald-400 text-slate-950 disabled:opacity-40 text-xs font-bold inline-flex items-center gap-1 cursor-pointer whitespace-nowrap shrink-0"
              >
                <CheckCircle2 className="w-3.5 h-3.5" />
                {ginAnalysis.deadwoodPoints === 0 ? 'Declare GIN!' : 'Knock (≤ 10)'}
              </button>
            </div>
          </div>

          <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
            {ginHand.map((card, i) => {
              const handleDrop = () => {
                if (ginPhase !== 'discard') return;
                setGinHand((h) => h.filter((c) => c.id !== card.id));
                setGinDiscard((d) => [...d, card]);
                setGinPhase('bot');
                playCardSnap(customization.soundEnabled);
                timerRef.current = window.setTimeout(() => {
                  const drawn = ginStock[0];
                  if (drawn) {
                    const bNext = [...ginBotHand, drawn];
                    bNext.sort((a, b) => rummyCardPoints(b.rank) - rummyCardPoints(a.rank));
                    setGinBotHand(bNext.slice(1));
                    setGinDiscard((d) => [...d, bNext[0]]);
                    setGinStock((s) => s.slice(1));
                  }
                  setGinPhase('draw');
                }, 1050);
              };
              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardFace={customization.cardFace}
                  size="md"
                  playable={ginPhase === 'discard'}
                  dealIndex={i}
                  onClick={handleDrop}
                  onSwipeUp={handleDrop}
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(card, 'ginrummy', 'spades', 'spades', true))
                  }
                />
              );
            })}
          </div>
        </div>
      )}

      {/* ─── 2. PRESIDENT ─────────────────────────────────────────────── */}
      {gameMode === 'president' && (
        <div className="space-y-4">
          <div className="grid grid-cols-3 gap-2 text-center text-xs">
            {[1, 2, 3].map((s) => {
              const outRank = presOutOrder.indexOf(s);
              return (
                <div
                  key={s}
                  className={`p-2 rounded-xl border ${
                    outRank >= 0
                      ? 'bg-emerald-950/50 border-emerald-400/50'
                      : presTurn === s
                        ? 'bg-white/15 border-[#EED27E]'
                        : 'bg-black/25 border-white/10'
                  }`}
                >
                  <div className="font-semibold truncate">{seatLabels[s]}</div>
                  <div className="text-white/75 tabular-nums">
                    {outRank >= 0 ? `#${outRank + 1} Finished` : `${presHands[s]?.length ?? 0} cards`}
                  </div>
                </div>
              );
            })}
          </div>

          <div className="py-5 rounded-2xl bg-black/25 border border-white/10 flex flex-col items-center gap-2 min-h-[140px]">
            {presLastPlay ? (
              <>
                <PlayingCard
                  key={presLastPlay.card.id}
                  card={presLastPlay.card}
                  cardFace={customization.cardFace}
                  size="md"
                  entryDirection={getSeatEntryDirection(presLastPlay.seat, 4)}
                  isLatestPlay
                />
                <span className="text-xs font-semibold text-[#F3D785]">
                  Played by {presLastPlay.seat === 0 ? playerName : seatLabels[presLastPlay.seat]} · Beat {presLastPlay.card.rank} (2 burns &amp; clears)
                </span>
              </>
            ) : (
              <span className="text-xs text-white/65">Open lead — play any card!</span>
            )}
          </div>

          {presHands[0].length === 0 && !summary && (
            <div className="p-4 rounded-2xl bg-emerald-950/60 border border-emerald-400/50 flex flex-wrap items-center justify-between gap-3 text-xs">
              <div>
                <div className="font-bold text-emerald-300">
                  Finished #{Math.max(1, presOutOrder.indexOf(0) + 1)}! Spectating Remaining Seats
                </div>
                <div className="text-white/80 mt-0.5">
                  Remaining rivals are playing out for Vice President & Scum...
                </div>
              </div>
              <button
                type="button"
                onClick={fastForwardPresident}
                className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] font-bold cursor-pointer inline-flex items-center gap-1.5"
              >
                <Zap className="w-3.5 h-3.5" />
                Fast-Forward Podium
              </button>
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span>
              {playerName}{' '}
              {presHands[0].length === 0
                ? `· Finished #${Math.max(1, presOutOrder.indexOf(0) + 1)}`
                : presTurn === 0
                  ? '· Your Turn'
                  : ''}
            </span>
            <div className="flex flex-wrap items-center gap-2">
              <ArrangeHandBar
                styles={['rank', 'sets', 'color']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  setPresHands((prev) =>
                    prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                  );
                  playCardSnap(customization.soundEnabled);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
              />
              {presTurn === 0 && presHands[0].length > 0 && presLastPlay && (
                <button
                  type="button"
                  onClick={() => {
                    const activeSeats = presHands.filter((h) => h.length > 0).length;
                    const nextPass = presPassCount + 1;
                    if (nextPass >= Math.max(1, activeSeats - 1)) {
                      const resetSeat =
                        (presHands[presLastPlay.seat]?.length ?? 0) > 0
                          ? presLastPlay.seat
                          : findNextActivePresSeat(presLastPlay.seat, presHands);
                      setPresLastPlay(null);
                      setPresPassCount(0);
                      setPresTurn(resetSeat);
                      setBanner(`You passed · Pile cleared! ${seatLabels[resetSeat]} leads.`);
                    } else {
                      setPresPassCount(nextPass);
                      setPresTurn(findNextActivePresSeat(0, presHands));
                      setBanner('You passed.');
                    }
                  }}
                  className="px-3.5 py-1.5 rounded-xl bg-white/15 text-xs font-semibold cursor-pointer whitespace-nowrap shrink-0"
                >
                  Pass Turn
                </button>
              )}
            </div>
          </div>

          <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
            {presHands[0].map((card, i) => {
              const legal = !presLastPlay || PRES_RANK[card.rank] > PRES_RANK[presLastPlay.card.rank];
              const isTurn = presTurn === 0 && !summary;
              const playPres = () => {
                if (!isTurn || !legal) return;
                const next = presHands.map((h, idx) =>
                  idx === 0 ? h.filter((c) => c.id !== card.id) : h,
                );
                setPresHands(next);
                playCardSnap(customization.soundEnabled);

                let nextOrder = presOutOrder;
                if (next[0].length === 0 && !nextOrder.includes(0)) {
                  nextOrder = [...nextOrder, 0];
                  setPresOutOrder(nextOrder);
                  playTrumpChime(customization.soundEnabled);
                }

                const remainingSeats = next
                  .map((h, idx) => ({idx, len: h.length}))
                  .filter((x) => x.len > 0);
                if (remainingSeats.length <= 1) {
                  const finalOrder =
                    remainingSeats.length === 1 && !nextOrder.includes(remainingSeats[0].idx)
                      ? [...nextOrder, remainingSeats[0].idx]
                      : nextOrder;
                  finishPresidentPodium(finalOrder);
                  return;
                }

                const isBombTwo = card.rank === '2';
                if (isBombTwo) {
                  setPresLastPlay(null);
                  setPresPassCount(0);
                  const nextLead = next[0].length > 0 ? 0 : findNextActivePresSeat(0, next);
                  setPresTurn(nextLead);
                  setBanner(
                    next[0].length === 0
                      ? `Cleared #${nextOrder.indexOf(0) + 1} with 2${SUIT_SYMBOL[card.suit]}! Spectating remaining seats...`
                      : `2${SUIT_SYMBOL[card.suit]} burned & cleared the pile! Lead again!`,
                  );
                } else {
                  setPresLastPlay({seat: 0, card});
                  setPresPassCount(0);
                  setPresTurn(findNextActivePresSeat(0, next));
                  if (next[0].length === 0) {
                    setBanner(
                      `Cleared #${nextOrder.indexOf(0) + 1}! Waiting for remaining players to finish...`,
                    );
                  }
                }
              };
              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardFace={customization.cardFace}
                  size="md"
                  playable={isTurn && legal}
                  dimmed={isTurn && !legal}
                  dealIndex={i}
                  onClick={playPres}
                  onSwipeUp={playPres}
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(card, 'president', 'spades', 'spades', legal))
                  }
                />
              );
            })}
          </div>
        </div>
      )}

      {/* ─── 3. EUCHRE ────────────────────────────────────────────────── */}
      {gameMode === 'euchre' && (
        <div className="space-y-4">
          {euchreNeedsTrump && (
            <div className="p-4 rounded-2xl bg-black/35 border border-[#EED27E]/50 space-y-2">
              <div className="text-xs font-semibold text-[#F3D785]">Choose Trump Suit:</div>
              <div className="flex flex-wrap gap-2">
                {SUITS.map((s) => (
                  <button
                    key={s}
                    type="button"
                    onClick={() => {
                      setEuchreTrump(s);
                      setEuchreNeedsTrump(false);
                      setBanner(`Trump is ${SUIT_LABEL[s]} ${SUIT_SYMBOL[s]}. Your lead!`);
                    }}
                    className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
                  >
                    {SUIT_SYMBOL[s]} {SUIT_LABEL[s]}
                  </button>
                ))}
              </div>
            </div>
          )}

          <div className="text-xs text-center text-[#F3D785] font-semibold tabular-nums">
            Tricks: You+{seatLabels[2]} {euchreTricks[0]} — Opponents {euchreTricks[1]} · Trump{' '}
            {SUIT_SYMBOL[euchreTrump]}
          </div>

          <div className="py-5 rounded-2xl bg-black/25 border border-white/10 flex flex-col items-center justify-center gap-2 min-h-[140px]">
            {euchreTrick.length === 0 ? (
              <span className="text-xs text-white/65">
                {euchreTurn === 0 ? 'Your lead · Pick a card below' : `Waiting for ${seatLabels[euchreTurn]}...`}
              </span>
            ) : (
              (() => {
                const trickCompleted = euchreTrick.length === 4;
                let previewWinnerSeat: number | null = null;
                if (trickCompleted) {
                  const lead = euchreTrick[0].card.suit;
                  let best = euchreTrick[0];
                  for (let i = 1; i < 4; i++) {
                    if (
                      euchrePower(euchreTrick[i].card, euchreTrump, lead) >
                      euchrePower(best.card, euchreTrump, lead)
                    ) {
                      best = euchreTrick[i];
                    }
                  }
                  previewWinnerSeat = best.seat;
                }
                return (
                  <>
                    {previewWinnerSeat !== null && (
                      <span className="text-[11px] font-bold text-[#F3D785]">
                        {seatLabels[previewWinnerSeat]} wins the trick
                      </span>
                    )}
                    <div className="flex flex-wrap items-center justify-center gap-4">
                      {euchreTrick.map((p, idx) => {
                        const isLatest = idx === euchreTrick.length - 1;
                        const isWinner = previewWinnerSeat === p.seat;
                        return (
                          <div key={p.card.id} className="flex flex-col items-center gap-1">
                            <PlayingCard
                              card={p.card}
                              cardFace={customization.cardFace}
                              size="md"
                              entryDirection={getSeatEntryDirection(p.seat, 4)}
                              isLatestPlay={trickCompleted ? isWinner : isLatest}
                            />
                            <span
                              className={`text-[11px] font-semibold ${
                                isWinner || (!trickCompleted && isLatest)
                                  ? 'text-[#F3D785]'
                                  : 'text-white/80'
                              }`}
                            >
                              {seatLabels[p.seat]}
                              {isWinner ? ' · Wins' : !trickCompleted && isLatest ? ' · Latest' : ''}
                            </span>
                          </div>
                        );
                      })}
                    </div>
                  </>
                );
              })()
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span>{playerName} {euchreTurn === 0 ? '· Your Turn' : ''}</span>
            <ArrangeHandBar
              styles={['color', 'rank']}
              activeStyle={arrangeStyle}
              onArrange={(style) => {
                setArrangeStyle(style);
                setEuchreHands((prev) =>
                  prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                );
                playCardSnap(customization.soundEnabled);
                triggerHaptic('tap', customization.hapticsEnabled);
              }}
            />
          </div>

          <div className="flex items-center justify-center gap-2">
            {euchreHands[0].map((card, i) => {
              const lead = euchreTrick[0]?.card.suit ?? null;
              const mustFollow = lead ? euchreHands[0].some((c) => c.suit === lead) : false;
              const legal = !mustFollow || card.suit === lead;
              const isTurn = !euchreNeedsTrump && euchreTurn === 0 && euchreTrick.length < 4 && !summary;
              const playCard = () => {
                if (!isTurn || !legal) return;
                setEuchreHands((h) =>
                  h.map((hand, idx) => (idx === 0 ? hand.filter((c) => c.id !== card.id) : hand)),
                );
                setEuchreTrick((t) => [...t, {seat: 0, card}]);
                setEuchreTurn(1);
                playCardSnap(customization.soundEnabled);
              };
              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardFace={customization.cardFace}
                  size="md"
                  playable={isTurn && legal}
                  dimmed={isTurn && !legal}
                  dealIndex={i}
                  onClick={playCard}
                  onSwipeUp={playCard}
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(card, 'euchre', euchreTrump, lead ?? euchreTrump, legal))
                  }
                />
              );
            })}
          </div>
        </div>
      )}

      {/* ─── 4. DONKEY (GADHA) ────────────────────────────────────────── */}
      {gameMode === 'donkey' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="text-white/75">
              Pass Round: {donkeyRounds} · Collect 4 matching ranks before any opponent!
            </span>
            <ArrangeHandBar
              styles={['sets', 'color']}
              activeStyle={arrangeStyle}
              onArrange={(style) => {
                setArrangeStyle(style);
                setDonkeyHands((prev) =>
                  prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                );
                playCardSnap(customization.soundEnabled);
                triggerHaptic('tap', customization.hapticsEnabled);
              }}
            />
          </div>
          <div className="flex items-center justify-center gap-3 py-4">
            {donkeyHands[0].map((card, i) => {
              const passCard = () => {
                if (summary) return;
                // Rotate 1 card clockwise across all 4 players simultaneously
                const passedFrom0 = card;
                const passedFromBots = [1, 2, 3].map((s) => {
                  const h = donkeyHands[s];
                  const counts: Record<string, number> = {};
                  h.forEach((c) => (counts[c.rank] = (counts[c.rank] ?? 0) + 1));
                  const sorted = [...h].sort((a, b) => counts[a.rank] - counts[b.rank]);
                  return sorted[0];
                });
                const next = [
                  [...donkeyHands[0].filter((c) => c.id !== passedFrom0.id), passedFromBots[2]],
                  [...donkeyHands[1].filter((c) => c.id !== passedFromBots[0].id), passedFrom0],
                  [...donkeyHands[2].filter((c) => c.id !== passedFromBots[1].id), passedFromBots[0]],
                  [...donkeyHands[3].filter((c) => c.id !== passedFromBots[2].id), passedFromBots[1]],
                ];
                setDonkeyHands(next);
                setDonkeyRounds((r) => r + 1);
                playCardSnap(customization.soundEnabled);

                const pWon = next[0].every((c) => c.rank === next[0][0].rank);
                const botWinner = [1, 2, 3].find((s) =>
                  next[s].every((c) => c.rank === next[s][0].rank),
                );
                if (pWon || botWinner) {
                  const won = pWon;
                  playTrumpChime(customization.soundEnabled);
                  onMatchComplete(won, 'donkey');
                  setSummary({
                    won,
                    headline: won ? '4-of-a-Kind! Not the Donkey!' : `${seatLabels[botWinner!]} Claimed 4-of-a-Kind!`,
                    detail: `Completed after ${donkeyRounds + 1} passes.`,
                  });
                }
              };
              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardFace={customization.cardFace}
                  size="lg"
                  playable={!summary}
                  dealIndex={i}
                  onClick={passCard}
                  onSwipeUp={passCard}
                  onLongPress={() => {
                    const count = donkeyHands[0].filter((c) => c.rank === card.rank).length;
                    onHoldRule(`${card.rank}${SUIT_SYMBOL[card.suit]} · You hold ${count}/4 of rank ${card.rank}.`);
                  }}
                />
              );
            })}
          </div>
        </div>
      )}

      {/* ─── 5. SPEED (SPIT) ──────────────────────────────────────────── */}
      {gameMode === 'speed' && (
        <div className="space-y-4">
          <div className="flex items-center justify-between text-xs text-white/80">
            <span>{seatLabels[1]} Remaining: {speedBotCount} cards</span>
            <span>Your Reserve: {speedPlayerReserve.length} cards</span>
          </div>

          <div className="py-5 rounded-2xl bg-black/25 border border-white/10 flex items-center justify-center gap-6">
            {speedCenters.map((c, idx) =>
              c ? <PlayingCard key={`${c.id}-${idx}`} card={c} cardFace={customization.cardFace} size="lg" /> : null,
            )}
          </div>

          <div className="flex justify-center">
            <button
              type="button"
              onClick={() => {
                if (speedReservePool.length < 2) return;
                setSpeedCenters([speedReservePool[0], speedReservePool[1]]);
                setSpeedReservePool((r) => r.slice(2));
                playCardDeal(customization.soundEnabled, 0);
              }}
              className="px-4 py-1.5 rounded-xl bg-white/10 text-xs font-semibold inline-flex items-center gap-1.5 cursor-pointer"
            >
              <RefreshCw className="w-3.5 h-3.5" />
              Flip Fresh Center Cards
            </button>
          </div>

          <div className="flex flex-wrap items-center justify-center gap-2">
            {speedPlayerHand.map((card, i) => {
              const legal = isSpeedLegal(card, speedCenters[0]) || isSpeedLegal(card, speedCenters[1]);
              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardFace={customization.cardFace}
                  size="md"
                  playable={legal}
                  dimmed={!legal}
                  dealIndex={i}
                  onClick={() => playSpeedCard(card)}
                  onSwipeUp={() => playSpeedCard(card)}
                />
              );
            })}
          </div>
        </div>
      )}

      {/* ─── 6. WAR (BATTLE) ──────────────────────────────────────────── */}
      {gameMode === 'war' && (
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-4 py-4">
            <div className="flex flex-col items-center gap-2">
              <span className="text-xs text-white/80">{seatLabels[1]} ({warBotDeck.length})</span>
              {warCards.b ? (
                <PlayingCard card={warCards.b} cardFace={customization.cardFace} size="lg" />
              ) : (
                <PlayingCard faceDown cardBack={customization.cardBack} size="lg" />
              )}
            </div>
            <div className="flex flex-col items-center gap-2">
              <span className="text-xs text-[#F3D785]">{playerName} ({warPlayerDeck.length})</span>
              {warCards.p ? (
                <PlayingCard card={warCards.p} cardFace={customization.cardFace} size="lg" />
              ) : (
                <PlayingCard faceDown cardBack={customization.cardBack} size="lg" />
              )}
            </div>
          </div>

          {!summary && (
            <div className="flex justify-center">
              <button
                type="button"
                onClick={() => {
                  const p = warPlayerDeck[0];
                  const b = warBotDeck[0];
                  if (!p || !b) return;
                  setWarCards({p, b});
                  setWarPlayerDeck((d) => d.slice(1));
                  setWarBotDeck((d) => d.slice(1));
                  playCardSnap(customization.soundEnabled);

                  const pPow = RANK_POWER[p.rank];
                  const bPow = RANK_POWER[b.rank];
                  let nextWins: [number, number] = [...warWins] as [number, number];
                  if (pPow > bPow) {
                    nextWins[0] += 1;
                    setBanner(`You won the battle (${p.rank} beats ${b.rank})!`);
                    onCharacterReact?.('happy', `${p.rank} wins duel!`, 'Whoa!');
                  } else if (bPow > pPow) {
                    nextWins[1] += 1;
                    setBanner(`${seatLabels[1]} won (${b.rank} beats ${p.rank}).`);
                    onCharacterReact?.('shock', `${b.rank} beat me!`, 'Haha, won!');
                  } else {
                    setBanner(`WAR Tie on ${p.rank}! Next duel decides!`);
                    onCharacterReact?.('think', 'WAR tie!');
                  }
                  setWarWins(nextWins);
                  if (nextWins[0] >= 8 || nextWins[1] >= 8 || warPlayerDeck.length <= 1) {
                    const won = nextWins[0] >= nextWins[1];
                    playTrumpChime(customization.soundEnabled);
                    onMatchComplete(won, 'war');
                    setSummary({
                      won,
                      headline: won ? 'War Won!' : `${seatLabels[1]} Won the War`,
                      detail: `Battles Won: ${nextWins[0]} vs ${nextWins[1]}.`,
                    });
                  }
                }}
                className="px-6 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
              >
                <Zap className="w-3.5 h-3.5" />
                Battle Flip
              </button>
            </div>
          )}
        </div>
      )}

      {/* ─── 7. SLAPJACK ──────────────────────────────────────────────── */}
      {gameMode === 'slapjack' && (
        <div className="space-y-4">
          <div className="py-6 flex flex-col items-center gap-3">
            <div className="text-xs text-white/75">Center Pile: {slapPile.length} cards</div>
            {slapPile.length > 0 ? (
              <PlayingCard
                card={slapPile[slapPile.length - 1]}
                cardFace={customization.cardFace}
                size="lg"
                onSwipeUp={() => {
                  const top = slapPile[slapPile.length - 1];
                  if (top?.rank === 'J') {
                    setSlapScore(([p, b]) => [p + slapPile.length, b]);
                    setSlapPile([]);
                    playTrumpChime(customization.soundEnabled);
                    setBanner('GREAT SLAP! You won the pile!');
                  }
                }}
              />
            ) : (
              <PlayingCard faceDown cardBack={customization.cardBack} size="lg" />
            )}
          </div>

          {!summary && (
            <div className="flex justify-center">
              <button
                type="button"
                onClick={() => {
                  const top = slapPile[slapPile.length - 1];
                  if (top?.rank === 'J') {
                    setSlapScore(([p, b]) => [p + slapPile.length, b]);
                    setSlapPile([]);
                    playTrumpChime(customization.soundEnabled);
                    triggerHaptic('win', customization.hapticsEnabled);
                    onCharacterReact?.('happy', 'Fast slap!', 'Whoa, quick hands!');
                    setBanner(`NICE SLAP! Collected ${slapPile.length} cards!`);
                  } else {
                    setSlapScore(([p, b]) => [Math.max(0, p - 2), b + 2]);
                    playInvalidBuzz(customization.soundEnabled);
                    onCharacterReact?.('shock', 'Not a Jack! -2', 'Too eager!');
                    setBanner('Not a Jack! -2 penalty.');
                  }
                }}
                className="px-7 py-3 rounded-2xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-sm font-bold inline-flex items-center gap-2 cursor-pointer"
              >
                <Hand className="w-4 h-4" />
                SLAP NOW!
              </button>
            </div>
          )}
        </div>
      )}

      {summary && (
        <div className="p-5 rounded-2xl bg-black/55 border border-[#EED27E]/60 text-center space-y-3">
          <div className="text-xs font-semibold text-[#EED27E]">
            {summary.won ? 'Victory' : 'Round Complete'}
          </div>
          <div className="font-display text-xl font-bold text-white">{summary.headline}</div>
          <p className="text-xs text-emerald-100/80">{summary.detail}</p>
          {summary.showdownHands && summary.showdownHands.length > 0 && (
            <ShowdownHandsStrip
              entries={summary.showdownHands}
              cardFace={customization.cardFace}
            />
          )}
          <div className="flex flex-wrap items-center justify-center gap-2.5">
            <button
              type="button"
              onClick={dealNew}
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
