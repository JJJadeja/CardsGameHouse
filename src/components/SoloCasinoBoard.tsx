import {Redo2, Sparkles, Undo2} from 'lucide-react';
import {useEffect, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {SUITS, SUIT_SYMBOL, createStandardDeck, shuffleDeck} from '../engine/cards';
import {
  evaluateBaccaratTotal,
  evaluateBestHoldemHand,
  evaluateFiveCardPoker,
} from '../engine/gujaratRules';
import type {AIDifficulty, Card, DeckCustomization, GameMode, Rank, Suit} from '../types/game';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {
  playCardDeal,
  playCardFlip,
  playCardSnap,
  playCardUndo,
  playInvalidBuzz,
  playMatchOutcome,
  playRunClear,
  playTrumpChime,
  triggerHaptic,
} from '../utils/feedback';
import {getEffectiveSpiderSuits} from '../utils/storage';
import {PlayingCard} from './PlayingCard';

export type SoloCasinoMode =
  | 'spider'
  | 'freecell'
  | 'pyramid'
  | 'holdem'
  | 'baccarat'
  | 'videopoker';

interface SoloCasinoBoardProps {
  gameMode: SoloCasinoMode;
  difficulty: AIDifficulty;
  playerName: string;
  seatLabels: string[];
  chips: number;
  customization: DeckCustomization;
  resetSignal: number;
  onHoldRule: (note: string | null) => void;
  onMatchComplete: (won: boolean, gameMode: GameMode, chipDelta?: number) => void;
  onCharacterReact?: CharacterReactionCallback;
  onReturnLobby?: () => void;
}

const RANK_SEQ: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];
function rIdx(rank: Rank): number {
  return RANK_SEQ.indexOf(rank);
}
function pyramidVal(rank: Rank): number {
  return rIdx(rank) + 1;
}
function isRedSuit(suit: Suit): boolean {
  return suit === 'hearts' || suit === 'diamonds';
}

export function SoloCasinoBoard({
  gameMode,
  difficulty,
  playerName,
  seatLabels,
  chips,
  customization,
  resetSignal,
  onHoldRule,
  onMatchComplete,
  onCharacterReact,
  onReturnLobby,
}: SoloCasinoBoardProps) {
  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{won: boolean; headline: string; detail: string} | null>(null);

  // ── 1. SPIDER SOLITAIRE ────────────────────────────────────────────
  const spiderSuits = getEffectiveSpiderSuits(customization);
  const [spiderCols, setSpiderCols] = useState<{card: Card; faceUp: boolean}[][]>([]);
  const [spiderStock, setSpiderStock] = useState<Card[]>([]);
  const [spiderCleared, setSpiderCleared] = useState(0);
  const [spiderSel, setSpiderSel] = useState<{col: number; idx: number} | null>(null);
  const [spiderUndo, setSpiderUndo] = useState<
    {cols: {card: Card; faceUp: boolean}[][]; stock: Card[]; cleared: number}[]
  >([]);
  const [spiderRedo, setSpiderRedo] = useState<
    {cols: {card: Card; faceUp: boolean}[][]; stock: Card[]; cleared: number}[]
  >([]);
  const [spiderDealWave, setSpiderDealWave] = useState<Record<string, number>>({});
  const [spiderFlipId, setSpiderFlipId] = useState<string | null>(null);
  const [spiderRunPop, setSpiderRunPop] = useState<number | null>(null);
  const [spiderMoves, setSpiderMoves] = useState(0);
  const [fcMoves, setFcMoves] = useState(0);

  // ── 2. FREECELL ────────────────────────────────────────────────────
  const [fcCols, setFcCols] = useState<Card[][]>([]);
  const [fcCells, setFcCells] = useState<(Card | null)[]>([null, null, null, null]);
  const [fcFound, setFcFound] = useState<Record<Suit, Card[]>>({
    spades: [],
    hearts: [],
    clubs: [],
    diamonds: [],
  });
  const [fcSel, setFcSel] = useState<{type: 'col'; col: number} | {type: 'cell'; idx: number} | null>(
    null,
  );
  const [fcUndo, setFcUndo] = useState<
    {cols: Card[][]; cells: (Card | null)[]; found: Record<Suit, Card[]>}[]
  >([]);
  const [fcRedo, setFcRedo] = useState<
    {cols: Card[][]; cells: (Card | null)[]; found: Record<Suit, Card[]>}[]
  >([]);
  const [fcAutoAligning, setFcAutoAligning] = useState(false);
  const [fcAutoPaused, setFcAutoPaused] = useState(false);

  // ── 3. PYRAMID SOLITAIRE ───────────────────────────────────────────
  const [pyrRows, setPyrRows] = useState<(Card | null)[][]>([]);
  const [pyrStock, setPyrStock] = useState<Card[]>([]);
  const [pyrWaste, setPyrWaste] = useState<Card[]>([]);
  const [pyrSel, setPyrSel] = useState<{source: 'pyr'; row: number; col: number} | {source: 'waste'} | null>(
    null,
  );

  // ── 4. TEXAS HOLD'EM ───────────────────────────────────────────────
  const totalPlayers = Math.max(2, seatLabels.length);
  const [holdemPlayer, setHoldemPlayer] = useState<Card[]>([]);
  const [holdemBots, setHoldemBots] = useState<Card[][]>([]);
  const [holdemBoard, setHoldemBoard] = useState<Card[]>([]);
  const [holdemDeck, setHoldemDeck] = useState<Card[]>([]);
  const [holdemStage, setHoldemStage] = useState<'preflop' | 'flop' | 'turn' | 'river' | 'show'>('preflop');
  const [holdemPot, setHoldemPot] = useState(60);

  // ── 5. BACCARAT ────────────────────────────────────────────────────
  const [bacPlayer, setBacPlayer] = useState<Card[]>([]);
  const [bacBanker, setBacBanker] = useState<Card[]>([]);
  const [bacSide, setBacSide] = useState<'player' | 'banker' | 'tie'>('player');
  const [bacStake, setBacStake] = useState(50);

  // ── 6. VIDEO POKER ─────────────────────────────────────────────────
  const [vpHand, setVpHand] = useState<Card[]>([]);
  const [vpDeck, setVpDeck] = useState<Card[]>([]);
  const [vpHeld, setVpHeld] = useState<boolean[]>([false, false, false, false, false]);
  const [vpStage, setVpStage] = useState<'hold' | 'done'>('hold');

  const dealNew = () => {
    setSummary(null);
    onHoldRule(null);
    for (let i = 0; i < 3; i++) playCardDeal(customization.soundEnabled, i);
    const deck = shuffleDeck(createStandardDeck());

    if (gameMode === 'spider') {
      const activeSuits: Suit[] =
        spiderSuits === 1
          ? ['spades']
          : spiderSuits === 4
            ? ['spades', 'hearts', 'diamonds', 'clubs']
            : ['spades', 'hearts'];
      const copiesPerSuit = 8 / activeSuits.length;
      const doubleDeck = shuffleDeck(
        activeSuits.flatMap((suit) =>
          Array.from({length: copiesPerSuit}, (_, c) =>
            RANK_SEQ.map((r, i) => ({id: `${suit}-${c}-${i}`, suit, rank: r})),
          ).flat(),
        ),
      );
      const cols: {card: Card; faceUp: boolean}[][] = Array.from({length: 10}, () => []);
      let cur = 0;
      for (let c = 0; c < 10; c++) {
        const count = c < 4 ? 6 : 5;
        for (let r = 0; r < count; r++) {
          cols[c].push({card: doubleDeck[cur++], faceUp: r === count - 1});
        }
      }
      setSpiderCols(cols);
      setSpiderStock(doubleDeck.slice(cur));
      setSpiderCleared(0);
      setSpiderSel(null);
      setSpiderUndo([]);
      setSpiderRedo([]);
      setSpiderDealWave({});
      setSpiderFlipId(null);
      setSpiderRunPop(null);
      setSpiderMoves(0);
      setBanner(`${spiderSuits}-Suit Spider · Build K→A same-suit sequences to clear 8 runs.`);
      return;
    }

    if (gameMode === 'freecell') {
      const cols: Card[][] = Array.from({length: 8}, () => []);
      deck.forEach((c, idx) => cols[idx % 8].push(c));
      setFcCols(cols);
      setFcCells([null, null, null, null]);
      setFcFound({spades: [], hearts: [], clubs: [], diamonds: []});
      setFcSel(null);
      setFcUndo([]);
      setFcRedo([]);
      setFcAutoAligning(false);
      setFcAutoPaused(false);
      setFcMoves(0);
      setBanner('All 52 cards open · Tap or slide bottom cards upward to Foundation.');
      return;
    }

    if (gameMode === 'pyramid') {
      const rows: (Card | null)[][] = [];
      let cur = 0;
      for (let r = 0; r < 7; r++) {
        const row: (Card | null)[] = [];
        for (let c = 0; c <= r; c++) row.push(deck[cur++]);
        rows.push(row);
      }
      setPyrRows(rows);
      setPyrStock(deck.slice(cur));
      setPyrWaste([]);
      setPyrSel(null);
      setBanner('Pair exposed cards totaling 13 (Kings clear in 1 tap!).');
      return;
    }

    if (gameMode === 'holdem') {
      setHoldemPlayer([deck[0], deck[1]]);
      const bots: Card[][] = [];
      for (let s = 1; s < totalPlayers; s++) {
        bots.push([deck[s * 2], deck[s * 2 + 1]]);
      }
      setHoldemBots(bots);
      setHoldemBoard([]);
      setHoldemDeck(deck.slice(totalPlayers * 2));
      setHoldemStage('preflop');
      setHoldemPot(totalPlayers * 20);
      setBanner(`Pre-Flop (${totalPlayers}P) · Pot ${totalPlayers * 20} chips. Check/Call or Raise!`);
      return;
    }

    if (gameMode === 'baccarat') {
      setBacPlayer([]);
      setBacBanker([]);
      setBanner('Choose Player, Banker, or Tie and tap Deal Hand.');
      return;
    }

    // Video Poker
    setVpHand(deck.slice(0, 5));
    setVpDeck(deck.slice(5));
    setVpHeld([false, false, false, false, false]);
    setVpStage('hold');
    setBanner('Tap cards to HOLD, then Draw replacements (Jacks or Better pays!).');
  };

  useEffect(() => {
    dealNew();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, resetSignal, totalPlayers, spiderSuits]);

  // ── AUTOMATIC GAME OVER DETECTION (NO MOVES LEFT) ─────────────────
  useEffect(() => {
    if (summary) return;
    let stuckReason: string | null = null;

    if (gameMode === 'spider' && spiderCols.length > 0 && spiderCleared < 8) {
      if (spiderStock.length < 10) {
        const hasEmpty = spiderCols.some((c) => c.length === 0);
        let hasMove = hasEmpty && spiderCols.some((c) => c.length > 1);
        if (!hasMove) {
          const wouldCompleteRun = (
            dst: {card: Card; faceUp: boolean}[],
            moving: {card: Card; faceUp: boolean}[],
          ) => {
            if (dst.length + moving.length < 13) return false;
            const combined = [...dst, ...moving];
            const last13 = combined.slice(combined.length - 13);
            const suit = last13[0].card.suit;
            if (!last13.every((it) => it.faceUp && it.card.suit === suit)) return false;
            for (let i = 0; i < 13; i++) {
              if (rIdx(last13[i].card.rank) !== 12 - i) return false;
            }
            return true;
          };
          const sigOf = (colsState: {card: Card; faceUp: boolean}[][]) =>
            colsState
              .map((col) => {
                let fd = 0;
                while (fd < col.length && !col[fd].faceUp) fd++;
                const fu = col
                  .slice(fd)
                  .map((it) => `${it.card.rank}${it.card.suit[0]}`)
                  .join(',');
                return `${fd}:${fu}`;
              })
              .join('|');

          const sameSuitPairs = (colsState: {card: Card; faceUp: boolean}[][]) => {
            let total = 0;
            for (const col of colsState) {
              for (let k = 0; k < col.length - 1; k++) {
                const a = col[k];
                const b = col[k + 1];
                if (a.faceUp && b.faceUp && a.card.suit === b.card.suit && rIdx(a.card.rank) === rIdx(b.card.rank) + 1) {
                  total += 1;
                }
              }
            }
            return total;
          };

          const startPairs = sameSuitPairs(spiderCols);
          const MAX_STATES = 160;
          const visited = new Set<string>();
          const queue: {card: Card; faceUp: boolean}[][][] = [spiderCols];
          visited.add(sigOf(spiderCols));

          for (let qi = 0; qi < queue.length && !hasMove; qi++) {
            const state = queue[qi];
            if (state.some((c) => c.length === 0) && state.some((c) => c.length > 1)) {
              hasMove = true;
              break;
            }
            for (let si = 0; si < state.length && !hasMove; si++) {
              const col = state[si];
              for (let ri = 0; ri < col.length && !hasMove; ri++) {
                if (!canMoveSpiderRun(col, ri)) continue;
                const leadCard = col[ri].card;
                const leadRank = rIdx(leadCard.rank);
                const moving = col.slice(ri);
                const prevSlot = ri > 0 ? col[ri - 1] : null;
                const prevCard = prevSlot && prevSlot.faceUp ? prevSlot.card : null;
                const exposesFaceDown = prevSlot !== null && !prevSlot.faceUp;
                const emptiesCol = ri === 0;

                for (let di = 0; di < state.length; di++) {
                  if (di === si) continue;
                  const dst = state[di];
                  const dstTop = dst[dst.length - 1]?.card;
                  if (!dstTop || rIdx(dstTop.rank) !== leadRank + 1) continue;

                  const nextState = state.map((c, idx) =>
                    idx === si ? col.slice(0, ri) : idx === di ? [...dst, ...moving] : c,
                  );
                  const completes = wouldCompleteRun(dst, moving);
                  const diffParentRank = prevCard === null || rIdx(prevCard.rank) !== rIdx(dstTop.rank);

                  if (completes || exposesFaceDown || emptiesCol || diffParentRank || sameSuitPairs(nextState) > startPairs) {
                    hasMove = true;
                    break;
                  }

                  if (visited.size < MAX_STATES) {
                    const sig = sigOf(nextState);
                    if (!visited.has(sig)) {
                      visited.add(sig);
                      queue.push(nextState);
                    }
                  }
                }
              }
            }
          }
        }
        if (!hasMove) {
          stuckReason = `No legal moves left and 0 deal rows remaining. (${spiderCleared}/8 runs cleared)`;
        }
      }
    } else if (gameMode === 'freecell' && fcCols.length > 0) {
      const totalFound = SUITS.reduce((s, suit) => s + fcFound[suit].length, 0);
      if (totalFound < 52) {
        const canFound = (card: Card) => rIdx(card.rank) === fcFound[card.suit].length;
        const canStack = (card: Card, dst: Card[]) => {
          if (dst.length === 0) return true;
          const top = dst[dst.length - 1];
          return isRedSuit(card.suit) !== isRedSuit(top.suit) && rIdx(card.rank) === rIdx(top.rank) - 1;
        };
        let hasMove = fcCells.some((c) => c === null) || fcCols.some((c) => c.length === 0);
        if (!hasMove) {
          for (const c of fcCells) {
            if (c && (canFound(c) || fcCols.some((col) => canStack(c, col)))) {
              hasMove = true;
              break;
            }
          }
        }
        if (!hasMove) {
          for (let si = 0; si < fcCols.length && !hasMove; si++) {
            const top = fcCols[si][fcCols[si].length - 1];
            if (!top) continue;
            if (canFound(top)) {
              hasMove = true;
              break;
            }
            for (let di = 0; di < fcCols.length; di++) {
              if (di !== si && canStack(top, fcCols[di])) {
                hasMove = true;
                break;
              }
            }
          }
        }
        if (!hasMove) {
          stuckReason = 'All 4 free cells and columns are blocked with no moves left.';
        }
      }
    } else if (gameMode === 'pyramid' && pyrRows.length > 0) {
      const exposed: Card[] = [];
      for (let r = 0; r < pyrRows.length; r++) {
        for (let c = 0; c < pyrRows[r].length; c++) {
          const card = pyrRows[r][c];
          if (!card) continue;
          const exp = r === 6 || (!pyrRows[r + 1]?.[c] && !pyrRows[r + 1]?.[c + 1]);
          if (exp) exposed.push(card);
        }
      }
      if (exposed.length > 0) {
        let hasMove = exposed.some((c) => pyramidVal(c.rank) === 13);
        if (!hasMove) {
          for (let i = 0; i < exposed.length && !hasMove; i++) {
            for (let j = i + 1; j < exposed.length; j++) {
              if (pyramidVal(exposed[i].rank) + pyramidVal(exposed[j].rank) === 13) {
                hasMove = true;
                break;
              }
            }
          }
        }
        if (!hasMove) {
          const pool = [...pyrStock, ...pyrWaste];
          for (const pc of pool) {
            const pv = pyramidVal(pc.rank);
            if (exposed.some((ex) => pyramidVal(ex.rank) + pv === 13)) {
              hasMove = true;
              break;
            }
          }
        }
        if (!hasMove) {
          stuckReason = 'No Kings or pairs summing to 13 remain across the Pyramid or stock.';
        }
      }
    }

    if (!stuckReason) return;
    const reason = stuckReason;
    const t = window.setTimeout(() => {
      playMatchOutcome(customization.soundEnabled, false);
      onCharacterReact?.('shock', 'No moves left!');
      if (gameMode === 'pyramid') onMatchComplete(false, 'pyramid');
      setSummary({
        won: false,
        headline: 'Game Over — No Moves Left!',
        detail: reason,
      });
    }, 550);
    return () => window.clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [
    gameMode, summary,
    spiderCols, spiderStock, spiderCleared,
    fcCols, fcCells, fcFound,
    pyrRows, pyrStock, pyrWaste,
  ]);

  // ── FREECELL AUTO-ALIGN CASCADE (ALL CARDS UNLOCKED & DESCENDING) ──
  useEffect(() => {
    if (gameMode !== 'freecell' || summary || fcCols.length === 0 || fcAutoPaused) {
      if (fcAutoAligning) setFcAutoAligning(false);
      return;
    }
    const totalFound = SUITS.reduce((s, suit) => s + fcFound[suit].length, 0);
    const remaining = fcCells.filter(Boolean).length + fcCols.reduce((s, col) => s + col.length, 0);
    const allDescending =
      totalFound < 52 &&
      remaining > 0 &&
      fcCols.every((col) =>
        col.every((card, i) => i === col.length - 1 || rIdx(card.rank) > rIdx(col[i + 1].rank)),
      );

    if (!allDescending) {
      if (fcAutoAligning) setFcAutoAligning(false);
      return;
    }

    const stepDelay = fcAutoAligning ? 105 : 280;
    const timer = window.setTimeout(() => {
      // Find lowest-ranked exposed card (free cell or column bottom) playable to its suit foundation
      let best: {fromCell: boolean; idx: number; card: Card; rank: number} | null = null;
      fcCells.forEach((card, idx) => {
        if (!card) return;
        const rk = rIdx(card.rank);
        if (rk === fcFound[card.suit].length && (!best || rk < best.rank)) {
          best = {fromCell: true, idx, card, rank: rk};
        }
      });
      fcCols.forEach((col, idx) => {
        const card = col[col.length - 1];
        if (!card) return;
        const rk = rIdx(card.rank);
        if (rk === fcFound[card.suit].length && (!best || rk < best.rank)) {
          best = {fromCell: false, idx, card, rank: rk};
        }
      });

      if (!best) {
        setFcAutoAligning(false);
        return;
      }

      const pick: {fromCell: boolean; idx: number; card: Card; rank: number} = best;
      if (!fcAutoAligning) {
        setFcUndo((prev) => [...prev.slice(-59), snapshotFc()]);
        setFcRedo([]);
        setFcSel(null);
        setFcAutoAligning(true);
      }

      const nextFound = {
        ...fcFound,
        [pick.card.suit]: [...fcFound[pick.card.suit], pick.card],
      };
      setFcFound(nextFound);
      if (pick.fromCell) {
        setFcCells((prev) => prev.map((c, i) => (i === pick.idx ? null : c)));
      } else {
        setFcCols((prev) => prev.map((col, i) => (i === pick.idx ? col.slice(0, -1) : col)));
      }
      const nextTotal = totalFound + 1;
      playCardSnap(customization.soundEnabled);
      setBanner(
        `Auto-aligning ${pick.card.rank}${SUIT_SYMBOL[pick.card.suit]} → Foundation (${nextTotal}/52)`,
      );

      if (nextTotal >= 52) {
        setFcAutoAligning(false);
        playTrumpChime(customization.soundEnabled);
        triggerHaptic('win', customization.hapticsEnabled);
        onCharacterReact?.('happy', 'Auto-aligned to Victory!');
        onMatchComplete(true, 'freecell');
        setSummary({
          won: true,
          headline: 'FreeCell Solved!',
          detail: 'All 52 cards auto-aligned cleanly to Foundations.',
        });
      }
    }, stepDelay);

    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, summary, fcCols, fcCells, fcFound, fcAutoPaused, fcAutoAligning]);

  // ── SPIDER HELPERS ─────────────────────────────────────────────────
  const canMoveSpiderRun = (col: {card: Card; faceUp: boolean}[], startIdx: number): boolean => {
    for (let i = startIdx; i < col.length - 1; i++) {
      if (!col[i].faceUp) return false;
      if (col[i].card.suit !== col[i + 1].card.suit) return false;
      if (rIdx(col[i].card.rank) !== rIdx(col[i + 1].card.rank) + 1) return false;
    }
    return col[startIdx]?.faceUp ?? false;
  };

  /** Walks up from tappedIdx to grab the entire same-suit descending run (e.g. 4♥-3♥-2♥). */
  const getSpiderRunStart = (col: {card: Card; faceUp: boolean}[], tappedIdx: number): number | null => {
    if (!canMoveSpiderRun(col, tappedIdx)) return null;
    let start = tappedIdx;
    while (start > 0) {
      const prev = col[start - 1];
      const curr = col[start];
      if (!prev.faceUp || prev.card.suit !== curr.card.suit || rIdx(prev.card.rank) !== rIdx(curr.card.rank) + 1) {
        break;
      }
      start -= 1;
    }
    return start;
  };

  const handleSpiderColTap = (targetCol: number, cardIdx?: number) => {
    if (summary) return;
    if (!spiderSel) {
      const col = spiderCols[targetCol];
      if (!col || col.length === 0) return;
      const idx = cardIdx ?? col.length - 1;
      if (canMoveSpiderRun(col, idx)) {
        setSpiderSel({col: targetCol, idx});
      }
      return;
    }

    if (spiderSel.col === targetCol) {
      setSpiderSel(null);
      return;
    }

    const srcCol = spiderCols[spiderSel.col];
    const moving = srcCol.slice(spiderSel.idx);
    const destCol = spiderCols[targetCol];
    const destTop = destCol[destCol.length - 1];
    const legal = !destTop || rIdx(destTop.card.rank) === rIdx(moving[0].card.rank) + 1;

    if (!legal) {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', 'Needs descending rank!');
      setSpiderSel(null);
      return;
    }

    const pushSpiderUndo = () => {
      const snap = {
        cols: spiderCols.map((c) => c.map((it) => ({...it}))),
        stock: [...spiderStock],
        cleared: spiderCleared,
      };
      setSpiderUndo((prev) => [...prev.slice(-59), snap]);
      setSpiderRedo([]);
    };

    pushSpiderUndo();
    setSpiderMoves((m) => m + 1);

    let flippedNowId: string | null = null;
    const nextCols = spiderCols.map((col, ci) => {
      if (ci === spiderSel.col) {
        const rem = col.slice(0, spiderSel.idx);
        if (rem.length > 0 && !rem[rem.length - 1].faceUp) {
          rem[rem.length - 1] = {...rem[rem.length - 1], faceUp: true};
          flippedNowId = rem[rem.length - 1].card.id;
        }
        return rem;
      }
      if (ci === targetCol) return [...col, ...moving];
      return col;
    });

    // Check completed K..A run in destination
    let clearedNow = 0;
    const targetAfter = nextCols[targetCol];
    if (targetAfter.length >= 13) {
      const tail = targetAfter.slice(-13);
      const validRun =
        tail.every((t) => t.faceUp && t.card.suit === tail[0].card.suit) &&
        tail[0].card.rank === 'K' &&
        tail.every((t, i) => rIdx(t.card.rank) === 12 - i);
      if (validRun) {
        clearedNow = 1;
        onCharacterReact?.('happy', 'K→A Run cleared!');
        nextCols[targetCol] = targetAfter.slice(0, -13);
        if (nextCols[targetCol].length > 0 && !nextCols[targetCol][nextCols[targetCol].length - 1].faceUp) {
          nextCols[targetCol][nextCols[targetCol].length - 1].faceUp = true;
          flippedNowId = nextCols[targetCol][nextCols[targetCol].length - 1].card.id;
        }
      }
    }

    const totalCleared = spiderCleared + clearedNow;
    setSpiderCols(nextCols);
    setSpiderCleared(totalCleared);
    setSpiderSel(null);
    if (flippedNowId) {
      setSpiderFlipId(flippedNowId);
      window.setTimeout(() => setSpiderFlipId((cur) => (cur === flippedNowId ? null : cur)), 340);
    }
    if (clearedNow > 0) {
      const popKey = Date.now();
      setSpiderRunPop(popKey);
      window.setTimeout(() => setSpiderRunPop((cur) => (cur === popKey ? null : cur)), 1400);
      playRunClear(customization.soundEnabled);
      triggerHaptic('win', customization.hapticsEnabled);
    } else if (flippedNowId) {
      playCardSnap(customization.soundEnabled);
      window.setTimeout(() => playCardFlip(customization.soundEnabled), 55);
      triggerHaptic('tap', customization.hapticsEnabled);
    } else {
      playCardSnap(customization.soundEnabled);
      triggerHaptic('tap', customization.hapticsEnabled);
    }

    if (totalCleared >= 8) {
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.('happy', 'All 8 Spider runs!');
      onMatchComplete(true, 'spider');
      setSummary({
        won: true,
        headline: 'Spider Complete! (8 Runs Cleared)',
        detail: `Every King-to-Ace sequence cleared in ${spiderMoves + 1} moves.`,
      });
    }
  };

  const handleSpiderDealRow = () => {
    if (spiderStock.length < 10 || summary) return;
    const snap = {
      cols: spiderCols.map((c) => c.map((it) => ({...it}))),
      stock: [...spiderStock],
      cleared: spiderCleared,
    };
    setSpiderUndo((prev) => [...prev.slice(-59), snap]);
    setSpiderRedo([]);
    setSpiderMoves((m) => m + 1);
    const dealTen = spiderStock.slice(0, 10);
    const wave: Record<string, number> = {};
    dealTen.forEach((c, i) => {
      wave[c.id] = i;
      playCardDeal(customization.soundEnabled, i);
    });
    setSpiderDealWave(wave);
    setSpiderCols((cols) => cols.map((col, i) => [...col, {card: dealTen[i], faceUp: true}]));
    setSpiderStock((s) => s.slice(10));
    setSpiderSel(null);
    triggerHaptic('deal', customization.hapticsEnabled);
    window.setTimeout(() => setSpiderDealWave({}), 900);
  };

  const handleSpiderUndo = () => {
    if (spiderUndo.length === 0) return;
    const prev = spiderUndo[spiderUndo.length - 1];
    const cur = {
      cols: spiderCols.map((c) => c.map((it) => ({...it}))),
      stock: [...spiderStock],
      cleared: spiderCleared,
    };
    setSpiderRedo((r) => [...r.slice(-59), cur]);
    setSpiderUndo((u) => u.slice(0, -1));
    setSpiderCols(prev.cols);
    setSpiderStock(prev.stock);
    setSpiderCleared(prev.cleared);
    setSpiderMoves((m) => m + 1);
    setSpiderSel(null);
    setSummary(null);
    playCardUndo(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const handleSpiderRedo = () => {
    if (spiderRedo.length === 0) return;
    const next = spiderRedo[spiderRedo.length - 1];
    const cur = {
      cols: spiderCols.map((c) => c.map((it) => ({...it}))),
      stock: [...spiderStock],
      cleared: spiderCleared,
    };
    setSpiderUndo((u) => [...u.slice(-59), cur]);
    setSpiderRedo((r) => r.slice(0, -1));
    setSpiderCols(next.cols);
    setSpiderStock(next.stock);
    setSpiderCleared(next.cleared);
    setSpiderMoves((m) => m + 1);
    setSpiderSel(null);
    playCardUndo(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  // ── FREECELL HELPERS ───────────────────────────────────────────────
  const snapshotFc = () => ({
    cols: fcCols.map((c) => [...c]),
    cells: [...fcCells],
    found: {
      spades: [...fcFound.spades],
      hearts: [...fcFound.hearts],
      clubs: [...fcFound.clubs],
      diamonds: [...fcFound.diamonds],
    },
  });

  const pushFcUndo = () => {
    setFcUndo((prev) => [...prev.slice(-59), snapshotFc()]);
    setFcRedo([]);
  };

  const handleFcUndo = () => {
    if (fcUndo.length === 0) return;
    const prev = fcUndo[fcUndo.length - 1];
    setFcRedo((r) => [...r.slice(-59), snapshotFc()]);
    setFcUndo((u) => u.slice(0, -1));
    setFcCols(prev.cols);
    setFcCells(prev.cells);
    setFcFound(prev.found);
    setFcMoves((m) => m + 1);
    setFcSel(null);
    setFcAutoPaused(true);
    setFcAutoAligning(false);
    setSummary(null);
    playCardUndo(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const handleFcRedo = () => {
    if (fcRedo.length === 0) return;
    const next = fcRedo[fcRedo.length - 1];
    setFcUndo((u) => [...u.slice(-59), snapshotFc()]);
    setFcRedo((r) => r.slice(0, -1));
    setFcCols(next.cols);
    setFcCells(next.cells);
    setFcFound(next.found);
    setFcMoves((m) => m + 1);
    setFcSel(null);
    setFcAutoPaused(false);
    playCardUndo(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const fcTryFoundation = (card: Card, removeFn: () => void): boolean => {
    const pile = fcFound[card.suit];
    if (rIdx(card.rank) !== pile.length) return false;
    pushFcUndo();
    setFcMoves((m) => m + 1);
    setFcAutoPaused(false);
    const nextFound = {...fcFound, [card.suit]: [...pile, card]};
    setFcFound(nextFound);
    removeFn();
    setFcSel(null);
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.('happy', 'Foundation +1!');
    const total = SUITS.reduce((s, suit) => s + nextFound[suit].length, 0);
    if (total === 52) {
      onMatchComplete(true, 'freecell');
      setSummary({won: true, headline: 'FreeCell Solved!', detail: `All 52 cards moved to Foundations in ${fcMoves + 1} moves.`});
    }
    return true;
  };

  const handleFcColTap = (targetCol: number) => {
    if (!fcSel) {
      if (fcCols[targetCol].length > 0) setFcSel({type: 'col', col: targetCol});
      return;
    }
    let moving: Card | undefined;
    if (fcSel.type === 'cell') moving = fcCells[fcSel.idx] ?? undefined;
    else moving = fcCols[fcSel.col][fcCols[fcSel.col].length - 1];
    if (!moving) return setFcSel(null);

    const destTop = fcCols[targetCol][fcCols[targetCol].length - 1];
    const legal =
      !destTop ||
      (isRedSuit(moving.suit) !== isRedSuit(destTop.suit) &&
        rIdx(moving.rank) === rIdx(destTop.rank) - 1);

    if (!legal) {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', 'Illegal column stack!');
      setFcSel(null);
      return;
    }

    pushFcUndo();
    setFcMoves((m) => m + 1);
    setFcAutoPaused(false);

    if (fcSel.type === 'cell') {
      const idx = fcSel.idx;
      setFcCells((prev) => prev.map((c, i) => (i === idx ? null : c)));
      setFcCols((prev) => prev.map((col, ci) => (ci === targetCol ? [...col, moving!] : col)));
    } else {
      const src = fcSel.col;
      setFcCols((prev) =>
        prev.map((col, ci) =>
          ci === src ? col.slice(0, -1) : ci === targetCol ? [...col, moving!] : col,
        ),
      );
    }
    setFcSel(null);
    playCardSnap(customization.soundEnabled);
  };

  // ── PYRAMID HELPERS ────────────────────────────────────────────────
  const isPyramidExposed = (row: number, col: number): boolean => {
    if (!pyrRows[row]?.[col]) return false;
    if (row === 6) return true;
    return !pyrRows[row + 1]?.[col] && !pyrRows[row + 1]?.[col + 1];
  };

  const clearPyramidTargets = (
    first: {source: 'pyr'; row: number; col: number} | {source: 'waste'},
    second?: {source: 'pyr'; row: number; col: number} | {source: 'waste'},
  ) => {
    const nextRows = pyrRows.map((r) => [...r]);
    let trimWaste = 0;

    [first, second].forEach((t) => {
      if (!t) return;
      if (t.source === 'pyr') nextRows[t.row][t.col] = null;
      else trimWaste++;
    });

    setPyrRows(nextRows);
    if (trimWaste > 0) setPyrWaste((prev) => prev.slice(0, -trimWaste));
    setPyrSel(null);
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.('happy', 'Cleared 13!');

    const remaining = nextRows.flat().filter(Boolean).length;
    if (remaining === 0) {
      onMatchComplete(true, 'pyramid');
      setSummary({
        won: true,
        headline: 'Pyramid Cleared!',
        detail: 'All 28 pyramid cards removed cleanly.',
      });
    }
  };

  const handlePyramidSelect = (
    target: {source: 'pyr'; row: number; col: number} | {source: 'waste'},
    card: Card,
  ) => {
    if (pyramidVal(card.rank) === 13) {
      clearPyramidTargets(target);
      return;
    }
    if (!pyrSel) {
      setPyrSel(target);
      return;
    }
    const firstCard =
      pyrSel.source === 'pyr'
        ? pyrRows[pyrSel.row][pyrSel.col]
        : pyrWaste[pyrWaste.length - 1];
    if (!firstCard || (pyrSel.source === 'waste' && target.source === 'waste')) {
      setPyrSel(null);
      return;
    }
    if (pyramidVal(firstCard.rank) + pyramidVal(card.rank) === 13) {
      clearPyramidTargets(pyrSel, target);
    } else {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', 'Must sum to 13!');
      setPyrSel(target);
    }
  };

  // ── HOLD'EM ADVANCE ────────────────────────────────────────────────
  const advanceHoldem = (raiseChips = 0) => {
    const nextPot = holdemPot + raiseChips * totalPlayers;
    setHoldemPot(nextPot);
    playCardSnap(customization.soundEnabled);
    if (raiseChips > 0) {
      onCharacterReact?.('think', `Raised +${raiseChips}!`, 'Bold bet!');
    }

    if (holdemStage === 'preflop') {
      setHoldemBoard(holdemDeck.slice(0, 3));
      setHoldemDeck(holdemDeck.slice(3));
      setHoldemStage('flop');
      setBanner(`Flop dealt · Pot ${nextPot}.`);
    } else if (holdemStage === 'flop') {
      setHoldemBoard((b) => [...b, holdemDeck[0]]);
      setHoldemDeck(holdemDeck.slice(1));
      setHoldemStage('turn');
      setBanner(`Turn dealt · Pot ${nextPot}.`);
    } else if (holdemStage === 'turn') {
      setHoldemBoard((b) => [...b, holdemDeck[0]]);
      setHoldemDeck(holdemDeck.slice(1));
      setHoldemStage('river');
      setBanner(`River dealt · Final action for ${nextPot} chips.`);
    } else if (holdemStage === 'river') {
      setHoldemStage('show');
      const pEval = evaluateBestHoldemHand([...holdemPlayer, ...holdemBoard]);
      const botEvals = holdemBots.map((bh, idx) => ({
        seat: idx + 1,
        label: seatLabels[idx + 1] ?? `Seat ${idx + 2}`,
        eval: evaluateBestHoldemHand([...bh, ...holdemBoard]),
      }));
      const topBot = botEvals.reduce((best, cur) => (cur.eval.score > best.eval.score ? cur : best), botEvals[0]);
      const won = !topBot || pEval.score >= topBot.eval.score;
      onCharacterReact?.(
        won ? 'happy' : 'shock',
        won ? `${pEval.label}!` : `Outdrawn by ${topBot.eval.label}!`,
        won ? 'Nice hand!' : 'Got the pot!',
      );
      onMatchComplete(won, 'holdem', won ? nextPot : -Math.round(nextPot / 2));
      setSummary({
        won,
        headline: won ? `You Won ${nextPot} Chips! (${pEval.label})` : `${topBot.label} Wins (${topBot.eval.label})`,
        detail: `Your Best 5: ${pEval.label} · ${botEvals.map((b) => `${b.label}: ${b.eval.label}`).join(' · ')}`,
      });
    }
  };

  // ── BACCARAT DEAL ──────────────────────────────────────────────────
  const dealBaccarat = () => {
    const deck = shuffleDeck(createStandardDeck());
    const p = [deck[0], deck[2]];
    const b = [deck[1], deck[3]];
    let idx = 4;
    const pTot = evaluateBaccaratTotal(p);
    const bTot = evaluateBaccaratTotal(b);
    if (pTot < 8 && bTot < 8) {
      if (pTot <= 5) p.push(deck[idx++]);
      if (bTot <= 5) b.push(deck[idx++]);
    }
    setBacPlayer(p);
    setBacBanker(b);
    const finalP = evaluateBaccaratTotal(p);
    const finalB = evaluateBaccaratTotal(b);
    const winner: 'player' | 'banker' | 'tie' =
      finalP > finalB ? 'player' : finalB > finalP ? 'banker' : 'tie';
    const won = bacSide === winner;
    const delta = won ? (winner === 'tie' ? bacStake * 8 : bacStake) : -bacStake;
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.(won ? 'happy' : 'shock', won ? `Natural ${Math.max(finalP, finalB)}!` : 'Banker edged it!');
    onMatchComplete(won, 'baccarat', delta);
    setSummary({
      won,
      headline: `${winner.toUpperCase()} Wins (${finalP} vs ${finalB})`,
      detail: won ? `You won +${delta} chips!` : `Bet on ${bacSide.toUpperCase()} missed.`,
    });
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-white/10 text-xs">
        <span className="font-medium text-white/90">{banner}</span>
        <span className="text-[#F3D785] font-semibold tabular-nums">
          {gameMode === 'spider' && `Moves: ${spiderMoves} · Runs: ${spiderCleared}/8 · Stock: ${spiderStock.length}`}
          {gameMode === 'freecell' && `Moves: ${fcMoves} · Free: ${fcCells.filter((c) => !c).length}/4`}
          {gameMode === 'pyramid' && `Stock: ${pyrStock.length}`}
          {(gameMode === 'holdem' || gameMode === 'baccarat' || gameMode === 'videopoker') &&
            `Chips: ${chips}`}
        </span>
      </div>

      {/* ─── 1. SPIDER SOLITAIRE ──────────────────────────────────────── */}
      {gameMode === 'spider' && (
        <div className="space-y-3 relative">
          {/* Top bar: difficulty label + 8 golden run-slot pips */}
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <span className="text-xs font-bold text-[#F3D785]">
                {spiderSuits}-Suit Spider
              </span>
              <div className="flex items-center gap-1" aria-label={`${spiderCleared} of 8 runs cleared`}>
                {Array.from({length: 8}, (_, i) => (
                  <span
                    key={i}
                    className={`w-4 h-5 rounded-[4px] border text-[9px] font-black flex items-center justify-center transition-all duration-300 ${
                      i < spiderCleared
                        ? 'bg-gradient-to-b from-[#F5DA8A] to-[#C89D3D] border-[#FFF1C2] text-[#1A1205] shadow-[0_0_8px_rgba(238,210,126,0.55)] scale-105'
                        : 'bg-black/30 border-[#EED27E]/25 text-white/25'
                    }`}
                  >
                    {i < spiderCleared ? '♠' : '·'}
                  </span>
                ))}
              </div>
            </div>
            <span className="text-[11px] text-white/65">
              Tap card or run, then target column
            </span>
          </div>

          {spiderRunPop !== null && (
            <div
              key={spiderRunPop}
              className="pointer-events-none absolute top-10 left-1/2 -translate-x-1/2 z-30 px-4 py-1.5 rounded-xl bg-gradient-to-r from-[#C89D3D] via-[#F7DE8F] to-[#C89D3D] text-[#1A1205] text-xs font-black shadow-[0_10px_28px_rgba(0,0,0,0.65)] animate-spider-run-pop"
            >
              ★ K→A Run Cleared! ({spiderCleared}/8)
            </div>
          )}

          {/* 10 Tableau Columns */}
          <div className="grid grid-cols-5 sm:grid-cols-10 gap-1.5 overflow-x-auto pb-2 min-h-[260px]">
            {spiderCols.map((col, colIdx) => (
              <div key={colIdx} className="min-w-[54px] flex flex-col items-center">
                {col.length === 0 ? (
                  <button
                    type="button"
                    onClick={() => handleSpiderColTap(colIdx)}
                    className="w-14 h-20 rounded-xl border border-dashed border-[#EED27E]/30 bg-black/20 hover:border-[#EED27E]/70 text-xs text-white/40 cursor-pointer transition-colors"
                  >
                    Empty
                  </button>
                ) : (
                  col.map((item, idx) => {
                    const dealColIdx = spiderDealWave[item.card.id];
                    const isDealing = dealColIdx !== undefined;
                    const isFlipping = spiderFlipId === item.card.id;
                    const isMovable = item.faceUp && canMoveSpiderRun(col, idx);
                    const overlapTop = idx === 0 ? 0 : item.faceUp ? (col.length > 12 ? -56 : col.length > 8 ? -52 : -46) : -60;
                    return (
                      <div
                        key={item.card.id}
                        style={{
                          marginTop: overlapTop,
                          animationDelay: isDealing ? `${dealColIdx * 38}ms` : undefined,
                        }}
                        className={`relative ${isDealing ? 'animate-spider-deal' : ''} ${
                          isFlipping ? 'animate-spider-flip' : ''
                        } transition-transform duration-150`}
                      >
                        {item.faceUp ? (
                          <>
                            <PlayingCard
                              card={item.card}
                              cardFace={customization.cardFace}
                              size="sm"
                              stackHeader
                              muted={!isMovable}
                              playable={isMovable}
                              selected={spiderSel?.col === colIdx && idx >= spiderSel.idx}
                              onClick={() => handleSpiderColTap(colIdx, idx)}
                              onLongPress={() => {
                                const runStart = getSpiderRunStart(col, idx);
                                if (runStart !== null && col.length - runStart > 1) {
                                  const lead = col[runStart].card;
                                  const tail = col[col.length - 1].card;
                                  setSpiderSel({col: colIdx, idx: runStart});
                                  playCardSnap(customization.soundEnabled);
                                  triggerHaptic('tap', customization.hapticsEnabled);
                                  setBanner(
                                    `Selected ${col.length - runStart} cards (${lead.rank}${SUIT_SYMBOL[lead.suit]}→${tail.rank}${SUIT_SYMBOL[tail.suit]}) · Tap target column`,
                                  );
                                } else {
                                  onHoldRule(describeCardInGame(item.card, 'spider', 'spades', 'spades', true));
                                }
                              }}
                            />
                            {spiderSel?.col === colIdx &&
                              idx === spiderSel.idx &&
                              col.length - spiderSel.idx > 1 && (
                                <span className="pointer-events-none absolute -top-2 -right-2 z-20 px-1.5 py-0.5 rounded-full bg-[#EED27E] text-[#1A1205] text-[9px] font-black border border-[#1A1205]/40 shadow tabular-nums">
                                  ×{col.length - spiderSel.idx}
                                </span>
                              )}
                          </>
                        ) : (
                          <PlayingCard faceDown cardBack={customization.cardBack} size="sm" />
                        )}
                      </div>
                    );
                  })
                )}
              </div>
            ))}
          </div>

          {/* Bottom Dock: Undo/Redo + Stacked Face-Down Deal Deck */}
          <div className="flex items-center justify-between gap-3 px-3 py-2.5 rounded-2xl bg-[#140C08]/90 border border-[#EED27E]/35 shadow-[0_8px_24px_rgba(0,0,0,0.45)]">
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={spiderUndo.length === 0}
                onClick={handleSpiderUndo}
                className="px-3 py-1.5 rounded-xl border border-[#EED27E]/55 bg-[#1F1610] text-[#EED27E] disabled:opacity-35 disabled:border-white/15 disabled:text-white/40 text-xs font-bold inline-flex items-center gap-1 cursor-pointer disabled:cursor-not-allowed transition-colors hover:bg-[#2A1E15]"
              >
                <Undo2 className="w-3.5 h-3.5" />
                Undo
              </button>
              <button
                type="button"
                disabled={spiderRedo.length === 0}
                onClick={handleSpiderRedo}
                className="px-3 py-1.5 rounded-xl border border-[#EED27E]/55 bg-[#1F1610] text-[#EED27E] disabled:opacity-35 disabled:border-white/15 disabled:text-white/40 text-xs font-bold inline-flex items-center gap-1 cursor-pointer disabled:cursor-not-allowed transition-colors hover:bg-[#2A1E15]"
              >
                <Redo2 className="w-3.5 h-3.5" />
                Redo
              </button>
            </div>

            <div className="flex items-center gap-3">
              <div className="text-right hidden sm:block">
                <div className="text-[11px] font-bold text-[#F3D785]">
                  {spiderStock.length >= 10
                    ? `Deal Deck · ${Math.floor(spiderStock.length / 10)} rows left`
                    : 'Deck Empty'}
                </div>
                <div className="text-[10px] text-white/55">
                  {spiderStock.length >= 10
                    ? 'Tap deck to deal 10 cards'
                    : `${spiderCleared}/8 runs cleared`}
                </div>
              </div>

              {spiderStock.length >= 10 ? (
                <button
                  type="button"
                  onClick={handleSpiderDealRow}
                  title={`Deal 10 cards (${Math.floor(spiderStock.length / 10)} deals remaining)`}
                  className="relative h-20 flex items-center cursor-pointer group focus:outline-none rounded-xl animate-spider-deck-pulse"
                  style={{width: `${56 + (Math.min(5, Math.floor(spiderStock.length / 10)) - 1) * 10}px`}}
                >
                  {Array.from({length: Math.min(5, Math.floor(spiderStock.length / 10))}, (_, idx) => (
                    <div
                      key={idx}
                      style={{left: `${idx * 10}px`}}
                      className="absolute top-0 transition-transform duration-200 group-hover:-translate-y-1.5 group-active:scale-95"
                    >
                      <PlayingCard faceDown cardBack={customization.cardBack} size="sm" />
                    </div>
                  ))}
                  <span className="absolute -bottom-1.5 right-0 px-1.5 py-0.5 rounded-full bg-[#EED27E] text-[#1A1205] text-[10px] font-black shadow-md border border-[#1A1205]/40 tabular-nums">
                    +{Math.floor(spiderStock.length / 10)}
                  </span>
                </button>
              ) : (
                <div className="w-14 h-20 rounded-xl border border-dashed border-[#EED27E]/30 bg-black/25 flex items-center justify-center text-[10px] font-bold text-white/35">
                  Empty
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* ─── 2. FREECELL ──────────────────────────────────────────────── */}
      {gameMode === 'freecell' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={fcUndo.length === 0}
                onClick={handleFcUndo}
                className="px-2.5 py-1.5 rounded-xl border border-[#EED27E]/55 bg-[#1F1610] text-[#EED27E] disabled:opacity-35 disabled:border-white/15 disabled:text-white/40 text-xs font-bold inline-flex items-center gap-1 cursor-pointer disabled:cursor-not-allowed"
              >
                <Undo2 className="w-3.5 h-3.5" />
                Undo
              </button>
              <button
                type="button"
                disabled={fcRedo.length === 0}
                onClick={handleFcRedo}
                className="px-2.5 py-1.5 rounded-xl border border-[#EED27E]/55 bg-[#1F1610] text-[#EED27E] disabled:opacity-35 disabled:border-white/15 disabled:text-white/40 text-xs font-bold inline-flex items-center gap-1 cursor-pointer disabled:cursor-not-allowed"
              >
                <Redo2 className="w-3.5 h-3.5" />
                Redo
              </button>
            </div>
            <span className={fcAutoAligning ? 'text-xs font-bold text-[#EED27E] inline-flex items-center gap-1' : 'text-xs text-white/70'}>
              {fcAutoAligning ? (
                <>
                  <Sparkles className="w-3.5 h-3.5" />
                  Auto-aligning {SUITS.reduce((s, suit) => s + fcFound[suit].length, 0)}/52
                </>
              ) : (
                `Free Cells: ${fcCells.filter((c) => !c).length}/4`
              )}
            </span>
          </div>
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-1.5">
              {fcCells.map((c, idx) => (
                <div key={idx}>
                  {c ? (
                    <PlayingCard
                      card={c}
                      cardFace={customization.cardFace}
                      size="sm"
                      playable
                      selected={fcSel?.type === 'cell' && fcSel.idx === idx}
                      onClick={() => setFcSel({type: 'cell', idx})}
                      onSwipeUp={() =>
                        fcTryFoundation(c, () =>
                          setFcCells((prev) => prev.map((x, i) => (i === idx ? null : x))),
                        )
                      }
                    />
                  ) : (
                    <button
                      type="button"
                      onClick={() => {
                        if (fcSel?.type === 'col') {
                          const src = fcCols[fcSel.col];
                          const card = src[src.length - 1];
                          if (!card) return;
                          pushFcUndo();
                          setFcMoves((m) => m + 1);
                          setFcAutoPaused(false);
                          setFcCells((prev) => prev.map((x, i) => (i === idx ? card : x)));
                          setFcCols((prev) =>
                            prev.map((col, ci) => (ci === fcSel.col ? col.slice(0, -1) : col)),
                          );
                          setFcSel(null);
                          playCardSnap(customization.soundEnabled);
                        }
                      }}
                      className="w-14 h-20 rounded-xl border border-dashed border-white/30 bg-black/20 text-[10px] text-white/60 cursor-pointer"
                    >
                      Free
                    </button>
                  )}
                </div>
              ))}
            </div>

            <div className="flex items-center gap-1.5">
              {SUITS.map((suit) => {
                const top = fcFound[suit][fcFound[suit].length - 1];
                return (
                  <button
                    key={suit}
                    type="button"
                    onClick={() => {
                      if (!fcSel) return;
                      if (fcSel.type === 'cell') {
                        const card = fcCells[fcSel.idx];
                        if (card && card.suit === suit) {
                          fcTryFoundation(card, () =>
                            setFcCells((prev) => prev.map((x, i) => (i === fcSel.idx ? null : x))),
                          );
                        }
                      } else {
                        const card = fcCols[fcSel.col][fcCols[fcSel.col].length - 1];
                        if (card && card.suit === suit) {
                          fcTryFoundation(card, () =>
                            setFcCols((prev) =>
                              prev.map((col, ci) => (ci === fcSel.col ? col.slice(0, -1) : col)),
                            ),
                          );
                        }
                      }
                    }}
                    className="cursor-pointer"
                  >
                    {top ? (
                      <div key={top.id} className="animate-card-land">
                        <PlayingCard card={top} cardFace={customization.cardFace} size="sm" />
                      </div>
                    ) : (
                      <div className="w-14 h-20 rounded-xl border border-[#EED27E]/45 bg-black/25 flex items-center justify-center text-[#EED27E]">
                        {SUIT_SYMBOL[suit]}
                      </div>
                    )}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="grid grid-cols-4 sm:grid-cols-8 gap-1.5 overflow-x-auto pb-3">
            {fcCols.map((col, colIdx) => (
              <div key={colIdx} className="min-w-[54px] flex flex-col items-center">
                {col.length === 0 ? (
                  <button
                    type="button"
                    onClick={() => handleFcColTap(colIdx)}
                    className="w-14 h-20 rounded-xl border border-dashed border-white/25 text-xs text-white/40 cursor-pointer"
                  >
                    Col
                  </button>
                ) : (
                  col.map((c, idx) => {
                    const isBottom = idx === col.length - 1;
                    return (
                      <div key={c.id} style={{marginTop: idx === 0 ? 0 : col.length > 10 ? -54 : -48}}>
                        <PlayingCard
                          card={c}
                          cardFace={customization.cardFace}
                          size="sm"
                          stackHeader
                          muted={!isBottom}
                          playable={isBottom}
                          selected={isBottom && fcSel?.type === 'col' && fcSel.col === colIdx}
                          onClick={isBottom ? () => handleFcColTap(colIdx) : undefined}
                          onSwipeUp={
                            isBottom
                              ? () =>
                                  fcTryFoundation(c, () =>
                                    setFcCols((prev) =>
                                      prev.map((cl, ci) => (ci === colIdx ? cl.slice(0, -1) : cl)),
                                    ),
                                  )
                              : undefined
                          }
                          onLongPress={() =>
                            onHoldRule(describeCardInGame(c, 'freecell', 'spades', 'spades', isBottom))
                          }
                        />
                      </div>
                    );
                  })
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {/* ─── 3. PYRAMID SOLITAIRE ─────────────────────────────────────── */}
      {gameMode === 'pyramid' && (
        <div className="space-y-4">
          <div className="flex flex-col items-center -space-y-7 py-2 overflow-x-auto">
            {pyrRows.map((row, r) => (
              <div key={r} className="flex items-center justify-center gap-1.5">
                {row.map((card, c) =>
                  card ? (
                    <PlayingCard
                      key={card.id}
                      card={card}
                      cardFace={customization.cardFace}
                      size="sm"
                      playable={isPyramidExposed(r, c)}
                      dimmed={!isPyramidExposed(r, c)}
                      selected={pyrSel?.source === 'pyr' && pyrSel.row === r && pyrSel.col === c}
                      onClick={() => isPyramidExposed(r, c) && handlePyramidSelect({source: 'pyr', row: r, col: c}, card)}
                      onSwipeUp={() =>
                        isPyramidExposed(r, c) &&
                        pyramidVal(card.rank) === 13 &&
                        clearPyramidTargets({source: 'pyr', row: r, col: c})
                      }
                      onLongPress={() =>
                        onHoldRule(describeCardInGame(card, 'pyramid', 'spades', 'spades', isPyramidExposed(r, c)))
                      }
                    />
                  ) : (
                    <div key={`${r}-${c}`} className="w-14 h-20 opacity-0 pointer-events-none" />
                  ),
                )}
              </div>
            ))}
          </div>

          <div className="flex items-center justify-center gap-5 pt-4 border-t border-white/10">
            {pyrStock.length > 0 ? (
              <PlayingCard
                faceDown
                cardBack={customization.cardBack}
                size="sm"
                onClick={() => {
                  setPyrWaste((w) => [...w, pyrStock[0]]);
                  setPyrStock((s) => s.slice(1));
                  playCardSnap(customization.soundEnabled);
                }}
              />
            ) : (
              <button
                type="button"
                disabled={pyrWaste.length === 0}
                onClick={() => {
                  if (pyrWaste.length > 0) {
                    setPyrStock([...pyrWaste]);
                    setPyrWaste([]);
                    playCardSnap(customization.soundEnabled);
                  }
                }}
                className="w-14 h-20 rounded-xl border border-dashed border-[#EED27E]/60 bg-black/30 text-[10px] font-bold text-[#F3D785] flex flex-col items-center justify-center gap-1 hover:bg-black/45 disabled:opacity-40 cursor-pointer"
              >
                <span>↻</span>
                <span>Recycle</span>
              </button>
            )}
            {pyrWaste.length > 0 && (
              <PlayingCard
                card={pyrWaste[pyrWaste.length - 1]}
                cardFace={customization.cardFace}
                size="sm"
                playable
                selected={pyrSel?.source === 'waste'}
                onClick={() => handlePyramidSelect({source: 'waste'}, pyrWaste[pyrWaste.length - 1])}
              />
            )}
          </div>
        </div>
      )}

      {/* ─── 4. TEXAS HOLD'EM POKER ───────────────────────────────────── */}
      {gameMode === 'holdem' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-center gap-3">
            {holdemBots.map((botHand, idx) => (
              <div key={idx} className="flex flex-col items-center gap-1.5 px-2.5 py-2 rounded-xl bg-black/25 border border-white/10">
                <div className="text-[11px] font-semibold text-white/80">
                  {seatLabels[idx + 1] ?? `Seat ${idx + 2}`}
                  {holdemStage === 'show' ? ` · ${evaluateBestHoldemHand([...botHand, ...holdemBoard]).label}` : ''}
                </div>
                <div className="flex -space-x-2">
                  {botHand.map((c) => (
                    <PlayingCard
                      key={c.id}
                      card={c}
                      faceDown={holdemStage !== 'show'}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      size="sm"
                    />
                  ))}
                </div>
              </div>
            ))}
          </div>

          <div className="py-5 px-3 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-center gap-2 min-h-[130px]">
            {holdemBoard.length === 0 ? (
              <span className="text-xs text-white/60">Community Board (Flop · Turn · River)</span>
            ) : (
              holdemBoard.map((c) => (
                <PlayingCard key={c.id} card={c} cardFace={customization.cardFace} size="md" />
              ))
            )}
          </div>

          <div className="flex flex-col items-center gap-3">
            <div className="text-xs font-semibold text-[#F3D785]">
              {playerName}
              {holdemBoard.length >= 3
                ? ` · ${evaluateBestHoldemHand([...holdemPlayer, ...holdemBoard]).label}`
                : ''}
            </div>
            <div className="flex gap-3">
              {holdemPlayer.map((c) => (
                <PlayingCard
                  key={c.id}
                  card={c}
                  cardFace={customization.cardFace}
                  size="lg"
                  onSwipeUp={() => holdemStage !== 'show' && advanceHoldem(0)}
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(c, 'holdem', 'spades', 'spades', true))
                  }
                />
              ))}
            </div>
            {holdemStage !== 'show' && (
              <div className="flex flex-wrap gap-2.5">
                <button
                  type="button"
                  onClick={() => advanceHoldem(0)}
                  className="px-4 py-2 rounded-xl bg-white text-slate-950 text-xs font-bold cursor-pointer"
                >
                  Check / Call
                </button>
                <button
                  type="button"
                  onClick={() => advanceHoldem(40)}
                  className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
                >
                  Bet +40
                </button>
                <button
                  type="button"
                  onClick={() => {
                    onMatchComplete(false, 'holdem', -Math.round(holdemPot / 2));
                    setHoldemStage('show');
                    setSummary({won: false, headline: 'Hand Folded', detail: 'Saved remaining chips.'});
                  }}
                  className="px-4 py-2 rounded-xl bg-black/40 border border-white/15 text-xs text-slate-200 cursor-pointer"
                >
                  Fold
                </button>
              </div>
            )}
          </div>
        </div>
      )}

      {/* ─── 5. BACCARAT ──────────────────────────────────────────────── */}
      {gameMode === 'baccarat' && (
        <div className="space-y-4">
          <div className="grid grid-cols-2 gap-4">
            <div className="p-3 rounded-2xl bg-black/25 border border-white/10 text-center space-y-2">
              <div className="text-xs font-bold text-[#F3D785]">
                PLAYER ({evaluateBaccaratTotal(bacPlayer)})
              </div>
              <div className="flex justify-center gap-2 min-h-[104px]">
                {bacPlayer.map((c) => (
                  <PlayingCard key={c.id} card={c} cardFace={customization.cardFace} size="md" />
                ))}
              </div>
            </div>
            <div className="p-3 rounded-2xl bg-black/25 border border-white/10 text-center space-y-2">
              <div className="text-xs font-bold text-[#F3D785]">
                BANKER ({evaluateBaccaratTotal(bacBanker)})
              </div>
              <div className="flex justify-center gap-2 min-h-[104px]">
                {bacBanker.map((c) => (
                  <PlayingCard key={c.id} card={c} cardFace={customization.cardFace} size="md" />
                ))}
              </div>
            </div>
          </div>

          {!summary && (
            <div className="flex flex-wrap items-center justify-center gap-2.5">
              {(['player', 'banker', 'tie'] as const).map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => setBacSide(s)}
                  className={`px-4 py-2 rounded-xl text-xs font-bold uppercase cursor-pointer ${
                    bacSide === s ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                  }`}
                >
                  {s === 'tie' ? 'Tie (8:1)' : s}
                </button>
              ))}
              {[25, 50, 100].map((amt) => (
                <button
                  key={amt}
                  type="button"
                  onClick={() => setBacStake(amt)}
                  className={`px-3 py-2 rounded-xl text-xs font-semibold tabular-nums cursor-pointer ${
                    bacStake === amt ? 'bg-emerald-400 text-slate-950' : 'bg-black/35 text-white'
                  }`}
                >
                  {amt}
                </button>
              ))}
              <button
                type="button"
                onClick={dealBaccarat}
                className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
              >
                <Sparkles className="w-3.5 h-3.5" />
                Deal Hand
              </button>
            </div>
          )}
        </div>
      )}

      {/* ─── 6. VIDEO POKER (JACKS OR BETTER) ─────────────────────────── */}
      {gameMode === 'videopoker' && (
        <div className="space-y-4">
          <div className="text-center text-xs font-semibold text-[#F3D785]">
            Live Hand: {evaluateFiveCardPoker(vpHand).label}
          </div>
          <div className="flex flex-wrap items-center justify-center gap-2.5">
            {vpHand.map((card, i) => (
              <div key={card.id} className="flex flex-col items-center gap-1.5">
                <PlayingCard
                  card={card}
                  cardFace={customization.cardFace}
                  size="lg"
                  playable={vpStage === 'hold'}
                  selected={vpHeld[i]}
                  onClick={() =>
                    vpStage === 'hold' &&
                    setVpHeld((prev) => prev.map((h, idx) => (idx === i ? !h : h)))
                  }
                  onSwipeUp={() =>
                    vpStage === 'hold' &&
                    setVpHeld((prev) => prev.map((h, idx) => (idx === i ? !h : h)))
                  }
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(card, 'videopoker', 'spades', 'spades', true))
                  }
                />
                <span className="text-[11px] font-bold text-[#EED27E]">
                  {vpHeld[i] ? 'HELD' : 'Tap to Hold'}
                </span>
              </div>
            ))}
          </div>
          {vpStage === 'hold' && (
            <div className="flex justify-center">
              <button
                type="button"
                onClick={() => {
                  let cursor = 0;
                  const finalHand = vpHand.map((c, idx) => (vpHeld[idx] ? c : vpDeck[cursor++]));
                  setVpHand(finalHand);
                  setVpStage('done');
                  const ev = evaluateFiveCardPoker(finalHand);
                  const won = ev.tier >= 2 || ev.label === 'Jacks or Better';
                  const delta = won ? ev.tier * 40 : -25;
                  playTrumpChime(customization.soundEnabled);
                  onCharacterReact?.(won ? 'happy' : 'shock', won ? `${ev.label}!` : 'No pair!');
                  onMatchComplete(won, 'videopoker', delta);
                  setSummary({
                    won,
                    headline: won ? `${ev.label}! (+${delta} Chips)` : `${ev.label} — No Payout`,
                    detail: 'Jacks or Better or higher earns chip payouts.',
                  });
                }}
                className="px-6 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
              >
                Draw Replacements
              </button>
            </div>
          )}
        </div>
      )}

      {summary && (
        <div
          className={`p-5 rounded-2xl text-center space-y-3 border ${
            summary.won
              ? 'bg-black/55 border-[#EED27E]/60'
              : summary.headline.includes('No Moves Left')
              ? 'bg-[#2A1015]/95 border-[#FB7185]/70'
              : 'bg-black/55 border-[#EED27E]/60'
          }`}
        >
          <div
            className={`text-xs font-black tracking-[0.14em] uppercase ${
              summary.won
                ? 'text-[#EED27E]'
                : summary.headline.includes('No Moves Left')
                ? 'text-[#FB7185]'
                : 'text-[#EED27E]'
            }`}
          >
            {summary.won
              ? 'Victory'
              : summary.headline.includes('No Moves Left')
              ? 'Game Over'
              : 'Hand Summary'}
          </div>
          <div className="font-display text-xl font-bold text-white">{summary.headline}</div>
          <p className="text-xs text-emerald-100/80">{summary.detail}</p>
          <div className="flex flex-wrap items-center justify-center gap-2.5">
            {!summary.won &&
              ((gameMode === 'spider' && spiderUndo.length > 0) ||
                (gameMode === 'freecell' && fcUndo.length > 0)) && (
                <button
                  type="button"
                  onClick={() => {
                    if (gameMode === 'spider') handleSpiderUndo();
                    else handleFcUndo();
                  }}
                  className="px-4 py-2 rounded-xl border border-[#EED27E]/75 bg-[#1F1610] text-[#EED27E] text-xs font-bold inline-flex items-center gap-1 cursor-pointer hover:bg-[#2A1E15]"
                >
                  <Undo2 className="w-3.5 h-3.5" />
                  Undo Last Move
                </button>
              )}
            <button
              type="button"
              onClick={() => {
                if (!summary.won && summary.headline.includes('No Moves Left') && (gameMode === 'spider' || gameMode === 'freecell')) {
                  onMatchComplete(false, gameMode);
                }
                dealNew();
              }}
              className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
            >
              {summary.headline.includes('No Moves Left') ? 'New Deal' : 'Play Again'}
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
