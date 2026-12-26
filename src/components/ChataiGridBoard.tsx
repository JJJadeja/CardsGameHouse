import {AnimatePresence, motion} from 'framer-motion';
import {Check, Grid3X3, Menu, RefreshCw, Sparkles, Trophy} from 'lucide-react';
import {useEffect, useMemo, useRef, useState} from 'react';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {
  RANK_POWER,
  SUIT_SYMBOL,
  createStandardDeck,
  shuffleDeck,
} from '../engine/cards';
import type {AIDifficulty, Card, DeckCustomization, GameMode} from '../types/game';
import {playCardSnap, playMatchOutcome, playTrumpChime, triggerHaptic} from '../utils/feedback';
import {PlayingCard} from './PlayingCard';

interface ChataiGridBoardProps {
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

const BOARD_SIZE = 8;
const CELL_COUNT = 64;
const HAND_SIZE = 4;

function getCenterCells(numSeats: number): number[] {
  const colStart = numSeats >= 4 ? 2 : 3;
  const colEnd = numSeats >= 4 ? 5 : 4;
  const cells: number[] = [];
  for (let r = 3; r <= 4; r++) {
    for (let c = colStart; c <= colEnd; c++) {
      cells.push(r * BOARD_SIZE + c);
    }
  }
  return cells;
}

const AXES: {label: string; dr: number; dc: number}[] = [
  {label: 'Row', dr: 0, dc: 1},
  {label: 'Col', dr: 1, dc: 0},
  {label: 'Diag ↘', dr: 1, dc: 1},
  {label: 'Diag ↙', dr: 1, dc: -1},
];

interface ComboHit {
  axis: string;
  combo: string;
  shortTag: string;
  points: number;
  cells: number[];
}

interface MoveScore {
  baseSum: number;
  totalPoints: number;
  hits: ComboHit[];
  multiplier: number;
}

function evaluateLine(cards: Card[]): {combo: string; shortTag: string; points: number} {
  if (cards.length < 3) return {combo: '', shortTag: '', points: 0};
  const vals = cards.map((c) => RANK_POWER[c.rank]).sort((a, b) => a - b);
  const sameSuit = cards.every((c) => c.suit === cards[0].suit);
  const isSeq =
    (vals[0] + 1 === vals[1] && vals[1] + 1 === vals[2]) ||
    (vals[0] === 2 && vals[1] === 3 && vals[2] === 14);
  const isTrio = vals[0] === vals[1] && vals[1] === vals[2];
  const isPair = vals[0] === vals[1] || vals[1] === vals[2];

  if (isTrio) return {combo: `Trio (${cards[0].rank})`, shortTag: 'TRIO', points: 100};
  if (isSeq && sameSuit) return {combo: 'Pure Sequence', shortTag: 'PURE', points: 60};
  if (isSeq) return {combo: 'Sequence', shortTag: 'SEQ', points: 40};
  if (sameSuit) return {combo: 'Color', shortTag: 'CLR', points: 20};
  if (isPair) {
    const pairPow = vals[0] === vals[1] ? vals[0] : vals[1];
    const label = cards.find((c) => RANK_POWER[c.rank] === pairPow)?.rank ?? '';
    return {combo: `Double (${label})`, shortTag: 'DBL', points: 10};
  }
  return {combo: 'High Card', shortTag: '', points: 0};
}

function getValidCells(board: (Card | null)[]): Set<number> {
  const valid = new Set<number>();
  for (let r = 0; r < BOARD_SIZE; r++) {
    for (let c = 0; c < BOARD_SIZE; c++) {
      const idx = r * BOARD_SIZE + c;
      if (board[idx] !== null) continue;
      let touches = false;
      for (let dr = -1; dr <= 1 && !touches; dr++) {
        for (let dc = -1; dc <= 1 && !touches; dc++) {
          if (dr === 0 && dc === 0) continue;
          const nr = r + dr;
          const nc = c + dc;
          if (nr >= 0 && nr < BOARD_SIZE && nc >= 0 && nc < BOARD_SIZE) {
            if (board[nr * BOARD_SIZE + nc] !== null) touches = true;
          }
        }
      }
      if (touches) valid.add(idx);
    }
  }
  return valid;
}

function scorePlacement(
  board: (Card | null)[],
  cellIdx: number,
  card: Card,
  comboMultiplier: boolean,
): MoveScore {
  if (cellIdx < 0 || cellIdx >= CELL_COUNT || board[cellIdx] !== null) {
    return {baseSum: 0, totalPoints: 0, hits: [], multiplier: 1};
  }
  const r = Math.floor(cellIdx / BOARD_SIZE);
  const c = cellIdx % BOARD_SIZE;
  const hits: ComboHit[] = [];

  for (const axis of AXES) {
    for (let offset = -2; offset <= 0; offset++) {
      const cells: number[] = [];
      const cards: Card[] = [];
      let ok = true;
      for (let step = 0; step <= 2; step++) {
        const nr = r + (offset + step) * axis.dr;
        const nc = c + (offset + step) * axis.dc;
        if (nr < 0 || nr >= BOARD_SIZE || nc < 0 || nc >= BOARD_SIZE) {
          ok = false;
          break;
        }
        const nIdx = nr * BOARD_SIZE + nc;
        const nCard = nIdx === cellIdx ? card : board[nIdx];
        if (!nCard) {
          ok = false;
          break;
        }
        cells.push(nIdx);
        cards.push(nCard);
      }
      if (ok && cards.length === 3) {
        const ev = evaluateLine(cards);
        if (ev.points > 0) {
          hits.push({
            axis: axis.label,
            combo: ev.combo,
            shortTag: ev.shortTag,
            points: ev.points,
            cells,
          });
        }
      }
    }
  }

  const baseSum = hits.reduce((acc, h) => acc + h.points, 0);
  const multiplier = comboMultiplier && hits.length > 1 ? hits.length : 1;
  return {baseSum, totalPoints: baseSum * multiplier, hits, multiplier};
}

function chooseBotMove(
  board: (Card | null)[],
  hand: Card[],
  comboMultiplier: boolean,
  difficulty: AIDifficulty,
): {handIdx: number; cellIdx: number} | null {
  if (hand.length === 0) return null;
  const valid = Array.from(getValidCells(board));
  if (valid.length === 0) return null;

  const noise = difficulty === 'grandmaster' ? 3 : difficulty === 'tactical' ? 8 : 16;
  let best = {handIdx: 0, cellIdx: valid[0]};
  let bestScore = -99999;

  for (let hIdx = 0; hIdx < hand.length; hIdx++) {
    const card = hand[hIdx];
    for (const cellIdx of valid) {
      const ev = scorePlacement(board, cellIdx, card, comboMultiplier);
      let score = ev.totalPoints * 3 + ev.hits.length * 6;
      const r = Math.floor(cellIdx / BOARD_SIZE);
      const c = cellIdx % BOARD_SIZE;
      score -= (Math.abs(r - 3) + Math.abs(c - 3)) * 0.6;

      for (let dr = -1; dr <= 1; dr++) {
        for (let dc = -1; dc <= 1; dc++) {
          if (dr === 0 && dc === 0) continue;
          const nr = r + dr;
          const nc = c + dc;
          if (nr >= 0 && nr < BOARD_SIZE && nc >= 0 && nc < BOARD_SIZE) {
            const nb = board[nr * BOARD_SIZE + nc];
            if (!nb) continue;
            if (nb.rank === card.rank) score += 9;
            if (nb.suit === card.suit) score += 4;
            const diff = Math.abs(RANK_POWER[nb.rank] - RANK_POWER[card.rank]);
            if (
              diff === 1 ||
              diff === 2 ||
              (nb.rank === 'A' && (card.rank === '2' || card.rank === '3')) ||
              (card.rank === 'A' && (nb.rank === '2' || nb.rank === '3'))
            ) {
              score += 3.5;
            }
          }
        }
      }

      score += (Math.random() - 0.5) * noise;
      if (score > bestScore) {
        bestScore = score;
        best = {handIdx: hIdx, cellIdx};
      }
    }
  }
  return best;
}

function createInitialState(numSeats: number) {
  const deck = shuffleDeck(createStandardDeck());
  const board = Array<Card | null>(CELL_COUNT).fill(null);
  const centerCells = getCenterCells(numSeats);
  centerCells.forEach((cellIdx, i) => {
    board[cellIdx] = deck[i] ?? null;
  });
  let cursor = centerCells.length;
  const hands: Card[][] = [];
  for (let s = 0; s < numSeats; s++) {
    hands.push(deck.slice(cursor, cursor + HAND_SIZE));
    cursor += HAND_SIZE;
  }
  const drawPile = deck.slice(cursor);
  return {board, hands, drawPile};
}

export function ChataiGridBoard({
  difficulty,
  playerName,
  seatLabels,
  customization,
  resetSignal,
  onHoldRule,
  onMatchComplete,
  onCharacterReact,
}: ChataiGridBoardProps) {
  const numSeats = Math.max(2, Math.min(4, seatLabels.length));
  const centerSet = useMemo(() => new Set(getCenterCells(numSeats)), [numSeats]);
  const [comboMultiplier, setComboMultiplier] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);

  const initial = useMemo(() => createInitialState(numSeats), [numSeats]);
  const [board, setBoard] = useState<(Card | null)[]>(initial.board);
  const [hands, setHands] = useState<Card[][]>(initial.hands);
  const [drawPile, setDrawPile] = useState<Card[]>(initial.drawPile);
  const [scores, setScores] = useState<number[]>(() => Array(numSeats).fill(0));
  const [bestPlays, setBestPlays] = useState<{combo: string; points: number; cards: Card[]}[]>(() =>
    Array.from({length: numSeats}, () => ({combo: '—', points: 0, cards: []})),
  );
  const [selectedHandIdx, setSelectedHandIdx] = useState(0);
  const [turnSeat, setTurnSeat] = useState(0);
  const [lastPlacedCell, setLastPlacedCell] = useState<number | null>(null);
  const [scorePop, setScorePop] = useState<{cell: number; label: string; id: number} | null>(null);
  const [lastHits, setLastHits] = useState<{who: string; move: MoveScore} | null>(null);
  const [finished, setFinished] = useState<boolean | null>(null);
  const [banner, setBanner] = useState(
    'Pick a card from your hand and place it next to the board.',
  );
  const timerRef = useRef<number | null>(null);

  const resetMatch = () => {
    if (timerRef.current) window.clearTimeout(timerRef.current);
    const next = createInitialState(numSeats);
    setBoard(next.board);
    setHands(next.hands);
    setDrawPile(next.drawPile);
    setScores(Array(numSeats).fill(0));
    setBestPlays(Array.from({length: numSeats}, () => ({combo: '—', points: 0, cards: []})));
    setSelectedHandIdx(0);
    setTurnSeat(0);
    setLastPlacedCell(null);
    setScorePop(null);
    setLastHits(null);
    setFinished(null);
    setBanner('Pick a card from your hand and place it next to the board.');
    onHoldRule(null);
  };

  useEffect(() => {
    resetMatch();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [numSeats, resetSignal]);

  useEffect(() => {
    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
    };
  }, []);

  const validCells = useMemo(() => getValidCells(board), [board]);
  const filledCount = useMemo(() => board.filter(Boolean).length, [board]);
  const playerHand = hands[0] ?? [];
  const safeSelectedIdx = selectedHandIdx < playerHand.length ? selectedHandIdx : 0;
  const selectedCard = turnSeat === 0 && finished === null ? playerHand[safeSelectedIdx] ?? null : null;

  const placeMove = (seat: number, handIdx: number, cellIdx: number) => {
    if (finished !== null) return;
    const seatHand = hands[seat];
    const card = seatHand?.[handIdx];
    if (!seatHand || !card || board[cellIdx] !== null) return;

    const evalRes = scorePlacement(board, cellIdx, card, comboMultiplier);
    const nextBoard = [...board];
    nextBoard[cellIdx] = card;

    const nextScores = scores.map((sc, i) => (i === seat ? sc + evalRes.totalPoints : sc));

    const remaining = seatHand.filter((_, i) => i !== handIdx);
    let nextDraw = drawPile;
    if (nextDraw.length > 0 && remaining.length < HAND_SIZE) {
      remaining.push(nextDraw[0]);
      nextDraw = nextDraw.slice(1);
    }
    const nextHands = hands.map((h, i) => (i === seat ? remaining : h));

    setBoard(nextBoard);
    setHands(nextHands);
    setDrawPile(nextDraw);
    setScores(nextScores);
    setLastPlacedCell(cellIdx);
    if (evalRes.totalPoints > 0) {
      const tags = evalRes.hits.map((h) => h.shortTag).join('+');
      setScorePop({
        cell: cellIdx,
        label: evalRes.multiplier > 1 ? `+${evalRes.totalPoints} ×${evalRes.multiplier}` : `+${evalRes.totalPoints} ${tags}`,
        id: Date.now(),
      });
    } else {
      setScorePop(null);
    }
    setLastHits(
      evalRes.hits.length > 0
        ? {who: seat === 0 ? playerName : seatLabels[seat], move: evalRes}
        : null,
    );

    if (evalRes.hits.length > 0) {
      const topHit = [...evalRes.hits].sort((a, b) => b.points - a.points)[0];
      setBestPlays((prev) =>
        prev.map((bp, i) =>
          i === seat && topHit.points >= bp.points
            ? {
                combo: topHit.combo,
                points: topHit.points,
                cards: topHit.cells.map((idx) => nextBoard[idx]).filter((c): c is Card => c !== null),
              }
            : bp,
        ),
      );
      playTrumpChime(customization.soundEnabled);
    } else {
      playCardSnap(customization.soundEnabled);
    }
    triggerHaptic('tap', customization.hapticsEnabled);

    const hitText =
      evalRes.hits.length > 0
        ? `${evalRes.hits.map((h) => `${h.shortTag} ${h.points}`).join(' + ')}${
            evalRes.multiplier > 1 ? ` ×${evalRes.multiplier} = +${evalRes.totalPoints}!` : ` (+${evalRes.totalPoints})`
          }`
        : '';

    if (seat === 0) {
      setSelectedHandIdx(0);
      if (evalRes.totalPoints > 0) {
        setBanner(`You scored ${hitText}`);
        onCharacterReact?.(
          'happy',
          evalRes.hits.length > 1 ? `${evalRes.hits.length}× Combo!` : `+${evalRes.totalPoints} pts!`,
          'Nice move!',
        );
      } else {
        setBanner(`Placed ${card.rank}${SUIT_SYMBOL[card.suit]} · ${nextBoard.filter(Boolean).length}/52 placed`);
        onCharacterReact?.('think', 'Setting up a line...');
      }
    } else {
      setBanner(
        evalRes.totalPoints > 0
          ? `${seatLabels[seat]}: ${hitText}`
          : `${seatLabels[seat]} placed ${card.rank}${SUIT_SYMBOL[card.suit]}`,
      );
    }

    const nextValid = getValidCells(nextBoard);
    const boardDone = nextBoard.every((c) => c !== null) || nextValid.size === 0;
    const anyCardsLeft = nextHands.some((h) => h.length > 0);

    if (boardDone || !anyCardsLeft) {
      const myPts = nextScores[0] ?? 0;
      const bestOpp = Math.max(...nextScores.slice(1), 0);
      const won = myPts >= bestOpp;
      setFinished(won);
      setBanner(
        won
          ? `Victory! ${myPts} pts vs ${bestOpp} pts on the 8×8 Chatai board!`
          : `Round finished: ${myPts} pts vs ${bestOpp} pts`,
      );
      playMatchOutcome(customization.soundEnabled, won);
      onCharacterReact?.(won ? 'happy' : 'shock', won ? 'Chatai Win!' : 'Tough board!', won ? 'GG!' : 'Close!');
      onMatchComplete(won, 'chataigrid', won ? 140 : -40);
    } else {
      let nextSeat = (seat + 1) % numSeats;
      let tries = 0;
      while (tries < numSeats && nextHands[nextSeat].length === 0) {
        nextSeat = (nextSeat + 1) % numSeats;
        tries++;
      }
      setTurnSeat(nextSeat);
    }
  };

  useEffect(() => {
    if (finished !== null || turnSeat === 0) return;
    const botHand = hands[turnSeat] ?? [];
    if (botHand.length === 0) {
      let nextSeat = (turnSeat + 1) % numSeats;
      let tries = 0;
      while (tries < numSeats && (hands[nextSeat]?.length ?? 0) === 0) {
        nextSeat = (nextSeat + 1) % numSeats;
        tries++;
      }
      if (nextSeat !== turnSeat) setTurnSeat(nextSeat);
      return;
    }
    timerRef.current = window.setTimeout(() => {
      const move = chooseBotMove(board, botHand, comboMultiplier, difficulty);
      if (move) placeMove(turnSeat, move.handIdx, move.cellIdx);
    }, 640);
    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [turnSeat, filledCount, finished, numSeats, difficulty, comboMultiplier]);

  const topScore = Math.max(...scores, 0);

  return (
    <div className="space-y-3">
      {/* Clean Top Status & Menu */}
      <div className="flex items-center justify-between gap-2 pb-2.5 border-b border-white/10 text-xs relative">
        <div className="flex items-center gap-2 min-w-0">
          <Grid3X3 className="w-4 h-4 text-[#EED27E] shrink-0" />
          <div className="min-w-0">
            <div className="font-bold text-[#F3D785] truncate">
              Chatai 8×8 · {filledCount}/52 · Deck {drawPile.length}
            </div>
            <div className="text-[11px] text-white/80 truncate">{banner}</div>
          </div>
        </div>
        <div className="relative shrink-0">
          <button
            type="button"
            onClick={() => setMenuOpen((v) => !v)}
            aria-label="Table menu"
            className="inline-flex items-center justify-center w-9 h-9 rounded-lg bg-black/40 border border-[#EED27E]/45 text-[#EED27E] hover:border-[#EED27E] cursor-pointer"
          >
            <Menu className="w-4 h-4" />
          </button>
          {menuOpen && (
            <div className="absolute right-0 mt-1.5 w-48 rounded-xl bg-[#1A110B] border border-[#EED27E]/45 shadow-xl z-30 py-1 text-xs">
              <button
                type="button"
                onClick={() => {
                  setComboMultiplier((v) => !v);
                  setMenuOpen(false);
                }}
                className="w-full px-3 py-2 flex items-center justify-between text-left hover:bg-white/5 cursor-pointer"
              >
                <span className="text-[#F3D785] font-semibold">
                  {comboMultiplier ? 'Scoring: Combo ×N' : 'Scoring: Sum'}
                </span>
                <Check className={`w-3.5 h-3.5 ${comboMultiplier ? 'text-emerald-400' : 'text-white/30'}`} />
              </button>
              <button
                type="button"
                onClick={() => {
                  resetMatch();
                  setMenuOpen(false);
                }}
                className="w-full px-3 py-2 flex items-center gap-2 text-left text-white hover:bg-white/5 cursor-pointer border-t border-white/10"
              >
                <RefreshCw className="w-3.5 h-3.5 text-[#EED27E]" />
                <span>New Deal</span>
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Live Seat Scores */}
      <div className="flex flex-wrap items-center justify-center gap-2">
        {Array.from({length: numSeats}, (_, seat) => {
          const isTurn = turnSeat === seat && finished === null;
          return (
            <div
              key={seat}
              className={`flex items-center gap-2 px-3 py-1.5 rounded-xl bg-black/35 border text-xs ${
                isTurn
                  ? 'border-[#EED27E] shadow-[0_0_12px_rgba(238,210,126,0.28)]'
                  : 'border-white/15'
              }`}
            >
              <span className={`font-bold ${isTurn ? 'text-[#F3D785]' : 'text-white'}`}>
                {seat === 0 ? `${playerName} (You)` : seatLabels[seat]}
              </span>
              <span className="font-black text-emerald-300 tabular-nums">{scores[seat] ?? 0} pts</span>
              <span className="text-[10px] text-white/55 tabular-nums">
                {hands[seat]?.length ?? 0} cards
              </span>
            </div>
          );
        })}
      </div>

      {/* Last Multi-Combo Callout */}
      {lastHits && (
        <div className="flex flex-wrap items-center justify-center gap-1.5 text-[11px] bg-[#072116]/80 border border-[#EED27E]/35 rounded-xl px-3 py-1.5">
          <Sparkles className="w-3.5 h-3.5 text-[#EED27E]" />
          <span className="font-bold text-white">{lastHits.who}:</span>
          {lastHits.move.hits.map((h, i) => (
            <span
              key={i}
              className="px-1.5 py-0.5 rounded bg-emerald-950 border border-[#EED27E]/50 text-[#F3D785] font-bold"
            >
              {h.axis} {h.shortTag} +{h.points}
            </span>
          ))}
          <span className="font-black text-emerald-300 tabular-nums">
            {lastHits.move.multiplier > 1
              ? `×${lastHits.move.multiplier} = +${lastHits.move.totalPoints} pts`
              : `= +${lastHits.move.totalPoints} pts`}
          </span>
        </div>
      )}

      {/* Clean, Hint-Free Shared 8×8 Board */}
      <div className="flex justify-center w-full pb-1">
        <div className="w-full max-w-[360px] sm:max-w-[464px] grid grid-cols-8 gap-[2px] sm:gap-1.5 p-1.5 sm:p-2.5 rounded-2xl bg-[#062015]/75 border border-[#EED27E]/30">
          {board.map((card, idx) => {
            const isCenter = centerSet.has(idx);
            const isValid = validCells.has(idx) && selectedCard !== null && turnSeat === 0 && finished === null;
            const isLast = idx === lastPlacedCell;
            const isRed = card?.suit === 'hearts' || card?.suit === 'diamonds';

            return (
              <div key={idx} className="relative w-full min-w-0">
                <button
                  type="button"
                  disabled={!isValid}
                  onClick={() => placeMove(0, safeSelectedIdx, idx)}
                  className={`w-full min-w-0 aspect-[5/6] rounded-md sm:rounded-lg flex flex-col items-center justify-center transition-colors select-none overflow-hidden ${
                    card !== null
                      ? isLast
                        ? 'bg-[#FAF8F2] border-2 border-[#EED27E]'
                        : isCenter
                          ? 'bg-[#FAF8F2] border border-[#EED27E]/45'
                          : 'bg-[#FAF8F2] border border-[#C8BCA4]'
                      : isValid
                        ? 'bg-black/22 border border-white/20 hover:border-[#EED27E]/65 cursor-pointer'
                        : 'bg-black/22 border border-white/10 cursor-default'
                  }`}
                >
                  {card !== null && (
                    <motion.span
                      key={card.id}
                      initial={{scale: 0.45, y: isLast ? 14 : 0, opacity: isLast ? 0 : 1}}
                      animate={{scale: 1, y: 0, opacity: 1}}
                      transition={{type: 'spring', stiffness: 420, damping: 26}}
                      className="flex flex-col items-center justify-center"
                    >
                      <span
                        className={`text-[11px] sm:text-base font-black leading-none ${
                          isRed ? 'text-red-600' : 'text-slate-900'
                        }`}
                      >
                        {card.rank}
                      </span>
                      <span
                        className={`text-[10px] sm:text-sm leading-none mt-0.5 ${
                          isRed ? 'text-red-600' : 'text-slate-900'
                        }`}
                      >
                        {SUIT_SYMBOL[card.suit]}
                      </span>
                    </motion.span>
                  )}
                </button>
                <AnimatePresence>
                  {scorePop && scorePop.cell === idx && (
                    <motion.div
                      key={scorePop.id}
                      initial={{opacity: 1, y: -4, scale: 0.85}}
                      animate={{opacity: 0, y: -34, scale: 1.05}}
                      exit={{opacity: 0}}
                      transition={{duration: 1.25, ease: 'easeOut'}}
                      className="pointer-events-none absolute left-1/2 -translate-x-1/2 top-0 z-20 whitespace-nowrap rounded-md bg-[#0D4430] border border-[#EED27E] px-1.5 py-0.5 text-[9px] font-black text-[#F3D785] shadow-md"
                    >
                      {scorePop.label}
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>
            );
          })}
        </div>
      </div>

      {/* Player 4-Card Hand Picker */}
      <div className="flex flex-col items-center gap-2 pt-1 w-full">
        <div className="text-[11px] font-semibold text-white/80 text-center px-2">
          {turnSeat === 0 && finished === null && selectedCard
            ? `Your hand · Selected ${selectedCard.rank}${SUIT_SYMBOL[selectedCard.suit]} (tap an open slot)`
            : finished === null
              ? `${seatLabels[turnSeat]} is choosing a card...`
              : `Round finished · Your total: ${scores[0] ?? 0} pts`}
        </div>
        <div className="flex items-end justify-center gap-1.5 sm:gap-3 w-full max-w-[340px] sm:max-w-none pt-1">
          {playerHand.map((card, idx) => {
            const isSel = turnSeat === 0 && finished === null && idx === safeSelectedIdx;
            return (
              <button
                key={card.id}
                type="button"
                disabled={turnSeat !== 0 || finished !== null}
                onClick={() => {
                  setSelectedHandIdx(idx);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
                className={`shrink-0 rounded-xl transition-transform cursor-pointer ${
                  isSel
                    ? '-translate-y-1.5 ring-2 ring-[#EED27E] shadow-[0_0_14px_rgba(238,210,126,0.38)]'
                    : 'hover:-translate-y-1 opacity-90 hover:opacity-100'
                }`}
              >
                <PlayingCard
                  card={card}
                  cardFace={customization.cardFace}
                  size="sm"
                  playable={turnSeat === 0 && finished === null}
                />
              </button>
            );
          })}
        </div>
        <div className="flex flex-wrap justify-center gap-2 text-[10px] text-white/60 pt-0.5">
          <span>Trio 100</span>
          <span>·</span>
          <span>Pure Seq 60</span>
          <span>·</span>
          <span>Seq 40</span>
          <span>·</span>
          <span>Color 20</span>
          <span>·</span>
          <span>Double 10</span>
        </div>
      </div>

      {/* Showdown Result Panel */}
      {finished !== null && (
        <div className="rounded-2xl bg-[#072116]/95 border-2 border-[#EED27E] p-4 space-y-3">
          <div className="flex items-center justify-between flex-wrap gap-2">
            <div className="flex items-center gap-2">
              <Trophy className="w-5 h-5 text-[#EED27E]" />
              <span className="text-sm font-black text-[#F3D785]">
                {finished ? 'Chatai 8×8 Victory!' : 'Chatai Round Complete'}
              </span>
            </div>
            <button
              type="button"
              onClick={resetMatch}
              className="px-3 py-1.5 rounded-lg bg-[#EED27E] text-[#1A1306] text-xs font-black cursor-pointer hover:brightness-105"
            >
              Play Again
            </button>
          </div>
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-xs">
            {Array.from({length: numSeats}, (_, seat) => {
              const sc = scores[seat] ?? 0;
              const isWin = sc === topScore;
              const bp = bestPlays[seat];
              return (
                <div
                  key={seat}
                  className={`flex items-center justify-between gap-2 px-3 py-2 rounded-xl border ${
                    isWin ? 'bg-[#EED27E]/15 border-[#EED27E]' : 'bg-black/30 border-white/10'
                  }`}
                >
                  <div>
                    <div className="font-bold text-white">
                      {seat === 0 ? `${playerName} (You)` : seatLabels[seat]}
                      {isWin ? ' ★' : ''}
                    </div>
                    <div className="text-[11px] text-white/65">
                      Best hit: {bp?.combo ?? '—'}
                    </div>
                  </div>
                  <div className="text-sm font-black text-[#F3D785] tabular-nums">{sc} pts</div>
                </div>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
