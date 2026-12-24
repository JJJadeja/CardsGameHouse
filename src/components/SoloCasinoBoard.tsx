import {Sparkles} from 'lucide-react';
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
  playCardSnap,
  playInvalidBuzz,
  playTrumpChime,
  triggerHaptic,
} from '../utils/feedback';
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
  const [spiderCols, setSpiderCols] = useState<{card: Card; faceUp: boolean}[][]>([]);
  const [spiderStock, setSpiderStock] = useState<Card[]>([]);
  const [spiderCleared, setSpiderCleared] = useState(0);
  const [spiderSel, setSpiderSel] = useState<{col: number; idx: number} | null>(null);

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
      // 104-card 2-suit Spider using Spades & Hearts doubled for crisp 8-run play
      const doubleDeck = shuffleDeck([
        ...RANK_SEQ.flatMap((r, i) => [
          {id: `sp1-${i}`, suit: 'spades' as Suit, rank: r},
          {id: `sp2-${i}`, suit: 'spades' as Suit, rank: r},
          {id: `sp3-${i}`, suit: 'spades' as Suit, rank: r},
          {id: `sp4-${i}`, suit: 'spades' as Suit, rank: r},
          {id: `ht1-${i}`, suit: 'hearts' as Suit, rank: r},
          {id: `ht2-${i}`, suit: 'hearts' as Suit, rank: r},
          {id: `ht3-${i}`, suit: 'hearts' as Suit, rank: r},
          {id: `ht4-${i}`, suit: 'hearts' as Suit, rank: r},
        ]),
      ]);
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
      setBanner('2-Suit Spider · Build K→A same-suit sequences to clear 8 runs.');
      return;
    }

    if (gameMode === 'freecell') {
      const cols: Card[][] = Array.from({length: 8}, () => []);
      deck.forEach((c, idx) => cols[idx % 8].push(c));
      setFcCols(cols);
      setFcCells([null, null, null, null]);
      setFcFound({spades: [], hearts: [], clubs: [], diamonds: []});
      setFcSel(null);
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
  }, [gameMode, resetSignal, totalPlayers]);

  // ── SPIDER HELPERS ─────────────────────────────────────────────────
  const canMoveSpiderRun = (col: {card: Card; faceUp: boolean}[], startIdx: number): boolean => {
    for (let i = startIdx; i < col.length - 1; i++) {
      if (!col[i].faceUp) return false;
      if (col[i].card.suit !== col[i + 1].card.suit) return false;
      if (rIdx(col[i].card.rank) !== rIdx(col[i + 1].card.rank) + 1) return false;
    }
    return col[startIdx]?.faceUp ?? false;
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

    const nextCols = spiderCols.map((col, ci) => {
      if (ci === spiderSel.col) {
        const rem = col.slice(0, spiderSel.idx);
        if (rem.length > 0 && !rem[rem.length - 1].faceUp) {
          rem[rem.length - 1] = {...rem[rem.length - 1], faceUp: true};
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
        }
      }
    }

    const totalCleared = spiderCleared + clearedNow;
    setSpiderCols(nextCols);
    setSpiderCleared(totalCleared);
    setSpiderSel(null);
    playCardSnap(customization.soundEnabled);

    if (totalCleared >= 8) {
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.('happy', 'All 8 Spider runs!');
      onMatchComplete(true, 'spider');
      setSummary({
        won: true,
        headline: 'Spider Complete! (8 Runs Cleared)',
        detail: 'Every King-to-Ace sequence cleared cleanly.',
      });
    }
  };

  // ── FREECELL HELPERS ───────────────────────────────────────────────
  const fcTryFoundation = (card: Card, removeFn: () => void): boolean => {
    const pile = fcFound[card.suit];
    if (rIdx(card.rank) !== pile.length) return false;
    const nextFound = {...fcFound, [card.suit]: [...pile, card]};
    setFcFound(nextFound);
    removeFn();
    setFcSel(null);
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.('happy', 'Foundation +1!');
    const total = SUITS.reduce((s, suit) => s + nextFound[suit].length, 0);
    if (total === 52) {
      onMatchComplete(true, 'freecell');
      setSummary({won: true, headline: 'FreeCell Solved!', detail: 'All 52 cards moved to Foundations.'});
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
          {gameMode === 'spider' && `Cleared Runs: ${spiderCleared}/8 · Stock: ${spiderStock.length}`}
          {gameMode === 'pyramid' && `Stock: ${pyrStock.length}`}
          {(gameMode === 'holdem' || gameMode === 'baccarat' || gameMode === 'videopoker') &&
            `Chips: ${chips}`}
        </span>
      </div>

      {/* ─── 1. SPIDER SOLITAIRE ──────────────────────────────────────── */}
      {gameMode === 'spider' && (
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <button
              type="button"
              disabled={spiderStock.length < 10}
              onClick={() => {
                const dealTen = spiderStock.slice(0, 10);
                setSpiderCols((cols) => cols.map((col, i) => [...col, {card: dealTen[i], faceUp: true}]));
                setSpiderStock((s) => s.slice(10));
                playCardDeal(customization.soundEnabled, 0);
              }}
              className="px-3.5 py-1.5 rounded-xl bg-[#EED27E] text-[#1A1306] disabled:opacity-40 text-xs font-bold cursor-pointer"
            >
              Deal Row ({Math.floor(spiderStock.length / 10)} left)
            </button>
            <span className="text-xs text-white/70">Tap movable card or run, then target column</span>
          </div>

          <div className="grid grid-cols-5 sm:grid-cols-10 gap-1.5 overflow-x-auto pb-2">
            {spiderCols.map((col, colIdx) => (
              <div key={colIdx} className="min-w-[54px] flex flex-col items-center">
                {col.length === 0 ? (
                  <button
                    type="button"
                    onClick={() => handleSpiderColTap(colIdx)}
                    className="w-14 h-20 rounded-xl border border-dashed border-white/25 text-xs text-white/40 cursor-pointer"
                  >
                    Empty
                  </button>
                ) : (
                  col.map((item, idx) => (
                    <div key={item.card.id} style={{marginTop: idx === 0 ? 0 : item.faceUp ? -52 : -62}}>
                      {item.faceUp ? (
                        <PlayingCard
                          card={item.card}
                          cardFace={customization.cardFace}
                          size="sm"
                          playable={canMoveSpiderRun(col, idx)}
                          selected={spiderSel?.col === colIdx && idx >= spiderSel.idx}
                          onClick={() => handleSpiderColTap(colIdx, idx)}
                          onLongPress={() =>
                            onHoldRule(describeCardInGame(item.card, 'spider', 'spades', 'spades', true))
                          }
                        />
                      ) : (
                        <PlayingCard faceDown cardBack={customization.cardBack} size="sm" />
                      )}
                    </div>
                  ))
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {/* ─── 2. FREECELL ──────────────────────────────────────────────── */}
      {gameMode === 'freecell' && (
        <div className="space-y-4">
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
                      <PlayingCard card={top} cardFace={customization.cardFace} size="sm" />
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
                      <div key={c.id} style={{marginTop: idx === 0 ? 0 : -52}}>
                        <PlayingCard
                          card={c}
                          cardFace={customization.cardFace}
                          size="sm"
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
        <div className="p-5 rounded-2xl bg-black/55 border border-[#EED27E]/60 text-center space-y-3">
          <div className="text-xs font-semibold text-[#EED27E]">
            {summary.won ? 'Victory' : 'Hand Summary'}
          </div>
          <div className="font-display text-xl font-bold text-white">{summary.headline}</div>
          <p className="text-xs text-emerald-100/80">{summary.detail}</p>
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
