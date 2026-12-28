import {Sparkles} from 'lucide-react';
import {useEffect, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {RANK_POWER, createStandardDeck, shuffleDeck} from '../engine/cards';
import type {AIDifficulty, Card, DeckCustomization, GameMode, Rank} from '../types/game';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {
  playCardDeal,
  playCardSnap,
  playInvalidBuzz,
  playMatchOutcome,
  playTrumpChime,
} from '../utils/feedback';
import {PlayingCard} from './PlayingCard';

export type ExtendedSoloPartyMode = 'tripeaks' | 'golf' | 'memory' | 'highlow' | 'snap' | 'spoons';

const RANK_SEQ: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];
function isAdjacentRank(a: Rank, b: Rank): boolean {
  const ia = RANK_SEQ.indexOf(a);
  const ib = RANK_SEQ.indexOf(b);
  const diff = Math.abs(ia - ib);
  return diff === 1 || diff === 12;
}

interface ExtendedSoloPartyBoardProps {
  gameMode: ExtendedSoloPartyMode;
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

export function ExtendedSoloPartyBoard({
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
}: ExtendedSoloPartyBoardProps) {
  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{won: boolean; headline: string; detail: string} | null>(null);

  // ── 1. TRIPEAKS SOLITAIRE (4 rows: 3, 6, 9, 10 cards = 28 cards) ───
  const [tpRows, setTpRows] = useState<(Card | null)[][]>([]);
  const [tpStock, setTpStock] = useState<Card[]>([]);
  const [tpWaste, setTpWaste] = useState<Card[]>([]);
  const [tpStreak, setTpStreak] = useState(0);

  // ── 2. GOLF SOLITAIRE (7 columns × 5 cards = 35 cards) ─────────────
  const [golfCols, setGolfCols] = useState<Card[][]>([]);
  const [golfStock, setGolfStock] = useState<Card[]>([]);
  const [golfWaste, setGolfWaste] = useState<Card[]>([]);

  // ── 3. MEMORY MATCH (20 cards = 10 pairs) ──────────────────────────
  const [memCards, setMemCards] = useState<Card[]>([]);
  const [memFlipped, setMemFlipped] = useState<number[]>([]);
  const [memMatched, setMemMatched] = useState<Set<number>>(new Set());
  const [memTurns, setMemTurns] = useState(0);

  // ── 4. HIGH-LOW STREAK ─────────────────────────────────────────────
  const [hlDeck, setHlDeck] = useState<Card[]>([]);
  const [hlCurrent, setHlCurrent] = useState<Card | null>(null);
  const [hlPrev, setHlPrev] = useState<Card | null>(null);
  const [hlStreak, setHlStreak] = useState(0);
  const [hlStake, setHlStake] = useState(50);

  // ── 5. SNAP! ───────────────────────────────────────────────────────
  const [snapPiles, setSnapPiles] = useState<[Card[], Card[]]>([[], []]);
  const [snapCenters, setSnapCenters] = useState<[Card[], Card[]]>([[], []]);
  const [snapTurn, setSnapTurn] = useState<0 | 1>(0);
  const [snapScore, setSnapScore] = useState<[number, number]>([0, 0]);

  // ── 6. SPOONS ──────────────────────────────────────────────────────
  const [spHands, setSpHands] = useState<Card[][]>([[], [], [], []]);
  const [spDeck, setSpDeck] = useState<Card[]>([]);
  const [spBellOpen, setSpBellOpen] = useState(false);

  const dealNew = () => {
    setSummary(null);
    onHoldRule(null);
    for (let i = 0; i < 3; i++) playCardDeal(customization.soundEnabled, i);
    const deck = shuffleDeck(createStandardDeck());

    if (gameMode === 'tripeaks') {
      const r0: (Card | null)[] = [deck[0], null, null, deck[1], null, null, deck[2]];
      const r1: (Card | null)[] = [deck[3], deck[4], null, deck[5], deck[6], null, deck[7], deck[8]];
      const r2: (Card | null)[] = deck.slice(9, 18);
      const r3: (Card | null)[] = deck.slice(18, 28);
      setTpRows([r0, r1, r2, r3]);
      setTpWaste([deck[28]]);
      setTpStock(deck.slice(29));
      setTpStreak(0);
      setBanner('Clear all 3 Pyramid peaks by chaining cards ±1 rank onto the Waste!');
      return;
    }

    if (gameMode === 'golf') {
      setGolfCols(Array.from({length: 7}, (_, c) => deck.slice(c * 5, c * 5 + 5)));
      setGolfWaste([deck[35]]);
      setGolfStock(deck.slice(36));
      setBanner('Tap bottom column cards ±1 rank from the Waste card!');
      return;
    }

    if (gameMode === 'memory') {
      // Pick 10 pairs from same-color twin ranks
      const ranks10: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10'];
      const pairs: Card[] = [];
      ranks10.forEach((r, idx) => {
        const red = idx % 2 === 0;
        pairs.push({id: `m-${r}-a`, suit: red ? 'hearts' : 'spades', rank: r});
        pairs.push({id: `m-${r}-b`, suit: red ? 'diamonds' : 'clubs', rank: r});
      });
      setMemCards(shuffleDeck(pairs));
      setMemFlipped([]);
      setMemMatched(new Set());
      setMemTurns(0);
      setBanner('Flip two cards per turn to match all 10 rank pairs within 22 turns!');
      return;
    }

    if (gameMode === 'highlow') {
      setHlCurrent(deck[0]);
      setHlPrev(null);
      setHlDeck(deck.slice(1));
      setHlStreak(0);
      setBanner('Predict if the next card is Higher or Lower!');
      return;
    }

    if (gameMode === 'snap') {
      setSnapPiles([deck.slice(0, 26), deck.slice(26)]);
      setSnapCenters([[], []]);
      setSnapTurn(0);
      setSnapScore([0, 0]);
      setBanner('Tap Flip Card to deal—hit SNAP! fastest whenever both center ranks match!');
      return;
    }

    if (gameMode === 'spoons') {
      setSpHands([0, 1, 2, 3].map((s) => deck.slice(s * 4, s * 4 + 4)));
      setSpDeck(deck.slice(16));
      setSpBellOpen(false);
      setBanner('Tap any card to swap from deck until you collect 4-of-a-Kind!');
    }
  };

  useEffect(() => {
    dealNew();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, resetSignal]);

  // ── TRIPEAKS EXPOSED CHECK ─────────────────────────────────────────
  const isTpExposed = (r: number, c: number): boolean => {
    if (!tpRows[r]?.[c]) return false;
    if (r === 3) return true;
    const next = tpRows[r + 1];
    if (r === 0) {
      const base = c === 0 ? 0 : c === 3 ? 3 : 6;
      return !next[base] && !next[base + 1];
    }
    if (r === 1) {
      const mapIdx = [0, 1, -1, 3, 4, -1, 6, 7][c];
      if (mapIdx < 0) return false;
      return !next[mapIdx] && !next[mapIdx + 1];
    }
    return !next[c] && !next[c + 1];
  };

  // ── AUTOMATIC GAME OVER DETECTION (TRIPEAKS & GOLF) ────────────────
  useEffect(() => {
    if (summary) return;
    if (gameMode === 'tripeaks' && tpRows.length > 0 && tpStock.length === 0) {
      const wasteTop = tpWaste[tpWaste.length - 1];
      const anyLeft = tpRows.some((row) => row.some((c) => c !== null));
      if (!anyLeft || !wasteTop) return;
      let hasMove = false;
      for (let r = 0; r < tpRows.length && !hasMove; r++) {
        for (let c = 0; c < tpRows[r].length; c++) {
          const card = tpRows[r][c];
          if (card && isTpExposed(r, c) && isAdjacentRank(card.rank, wasteTop.rank)) {
            hasMove = true;
            break;
          }
        }
      }
      if (!hasMove) {
        const t = window.setTimeout(() => {
          playMatchOutcome(customization.soundEnabled, false);
          onCharacterReact?.('shock', 'No moves left!');
          onMatchComplete(false, 'tripeaks');
          setSummary({
            won: false,
            headline: 'Game Over — No Moves Left!',
            detail: `Stock is empty and no exposed card matches ±1 of ${wasteTop.rank}.`,
          });
        }, 550);
        return () => window.clearTimeout(t);
      }
    } else if (gameMode === 'golf' && golfCols.length > 0 && golfStock.length === 0) {
      const wasteTop = golfWaste[golfWaste.length - 1];
      const anyLeft = golfCols.some((col) => col.length > 0);
      if (!anyLeft || !wasteTop) return;
      const hasMove = golfCols.some((col) => {
        const top = col[col.length - 1];
        return top && isAdjacentRank(top.rank, wasteTop.rank);
      });
      if (!hasMove) {
        const t = window.setTimeout(() => {
          playMatchOutcome(customization.soundEnabled, false);
          onCharacterReact?.('shock', 'No moves left!');
          onMatchComplete(false, 'golf');
          setSummary({
            won: false,
            headline: 'Game Over — No Moves Left!',
            detail: `Stock is empty and no bottom card matches ±1 of ${wasteTop.rank}.`,
          });
        }, 550);
        return () => window.clearTimeout(t);
      }
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, summary, tpRows, tpStock, tpWaste, golfCols, golfStock, golfWaste]);

  const handleTriPeaksClick = (r: number, c: number, card: Card) => {
    const wasteTop = tpWaste[tpWaste.length - 1];
    if (!wasteTop || !isTpExposed(r, c) || !isAdjacentRank(card.rank, wasteTop.rank)) {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', 'Needs ±1 rank!');
      return;
    }
    const nextRows = tpRows.map((row, ri) =>
      ri === r ? row.map((item, ci) => (ci === c ? null : item)) : row,
    );
    const nextStreak = tpStreak + 1;
    setTpRows(nextRows);
    setTpWaste((w) => [...w, card]);
    setTpStreak(nextStreak);
    playCardSnap(customization.soundEnabled);
    if (nextStreak >= 3) {
      onCharacterReact?.('happy', `${nextStreak}× Streak!`);
    }

    if (nextRows.every((row) => row.every((x) => x === null))) {
      playTrumpChime(customization.soundEnabled);
      onMatchComplete(true, 'tripeaks');
      setSummary({
        won: true,
        headline: 'Three Peaks Cleared!',
        detail: `All 3 peaks cleared cleanly with ${tpStreak + 1} chain streak!`,
      });
    }
  };

  // ── GOLF SOLITAIRE CLICK ───────────────────────────────────────────
  const handleGolfPlay = (colIdx: number) => {
    const col = golfCols[colIdx];
    const card = col?.[col.length - 1];
    const wasteTop = golfWaste[golfWaste.length - 1];
    if (!card || !wasteTop || !isAdjacentRank(card.rank, wasteTop.rank)) {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', 'Needs ±1 rank!');
      return;
    }
    const nextCols = golfCols.map((c, idx) => (idx === colIdx ? c.slice(0, -1) : c));
    setGolfCols(nextCols);
    setGolfWaste((w) => [...w, card]);
    playCardSnap(customization.soundEnabled);

    if (nextCols.every((c) => c.length === 0)) {
      playTrumpChime(customization.soundEnabled);
      onMatchComplete(true, 'golf');
      setSummary({won: true, headline: 'Hole in One!', detail: 'Cleared all 35 tableau cards!'});
    }
  };

  // ── MEMORY MATCH CLICK ─────────────────────────────────────────────
  const handleMemoryFlip = (idx: number) => {
    if (memMatched.has(idx) || memFlipped.includes(idx) || memFlipped.length >= 2 || summary) return;
    playCardSnap(customization.soundEnabled);
    const nextFlipped = [...memFlipped, idx];
    setMemFlipped(nextFlipped);

    if (nextFlipped.length === 2) {
      const [a, b] = nextFlipped;
      const nextTurns = memTurns + 1;
      setMemTurns(nextTurns);

      if (memCards[a].rank === memCards[b].rank) {
        const nextMatched = new Set(memMatched);
        nextMatched.add(a);
        nextMatched.add(b);
        setMemMatched(nextMatched);
        setMemFlipped([]);
        playTrumpChime(customization.soundEnabled);
        onCharacterReact?.('happy', 'Pair matched!');
        if (nextMatched.size === memCards.length) {
          const won = nextTurns <= 22;
          onMatchComplete(won, 'memory');
          setSummary({
            won,
            headline: `All 10 Pairs Matched in ${nextTurns} Turns!`,
            detail: won ? 'Under the 22-turn par!' : 'Completed board — try beating 22 turns!',
          });
        }
      } else {
        window.setTimeout(() => {
          setMemFlipped([]);
        }, 1000);
      }
    }
  };

  // ── HIGH-LOW ACTION ────────────────────────────────────────────────
  const handleHighLowGuess = (dir: 'high' | 'low') => {
    if (!hlCurrent || hlDeck.length === 0 || summary) return;
    const nxt = hlDeck[0];
    setHlDeck((d) => d.slice(1));
    setHlPrev(hlCurrent);
    setHlCurrent(nxt);

    const curPow = RANK_POWER[hlCurrent.rank];
    const nxtPow = RANK_POWER[nxt.rank];
    if (nxtPow === curPow) {
      playCardSnap(customization.soundEnabled);
      setBanner(`Tie (${nxt.rank})! Streak preserved at ${hlStreak}.`);
      return;
    }

    const correct = dir === 'high' ? nxtPow > curPow : nxtPow < curPow;
    if (correct) {
      const nextStreak = hlStreak + 1;
      setHlStreak(nextStreak);
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.('happy', `${nxt.rank} streak ×${nextStreak}!`);
      setBanner(`Correct! ${nxt.rank} · Streak x${nextStreak} (+${hlStake * nextStreak} pot).`);
    } else {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', `Busted on ${nxt.rank}!`);
      onMatchComplete(false, 'highlow', -hlStake);
      setSummary({
        won: false,
        headline: `Busted on ${nxt.rank}!`,
        detail: `Predicted ${dir === 'high' ? 'Higher' : 'Lower'} than ${hlCurrent.rank}. Lost ${hlStake} chips.`,
      });
    }
  };

  // ── SNAP! BOT AUTO-FLIP + REACTION ─────────────────────────────────
  const isSnapMatch =
    snapCenters[0].length > 0 &&
    snapCenters[1].length > 0 &&
    snapCenters[0][snapCenters[0].length - 1].rank === snapCenters[1][snapCenters[1].length - 1].rank;

  useEffect(() => {
    if (gameMode !== 'snap' || summary) return;
    if (isSnapMatch) {
      const reactMs = difficulty === 'grandmaster' ? 850 : difficulty === 'tactical' ? 1250 : 1700;
      const t = window.setTimeout(() => {
        setSnapScore(([p, b]) => [p, b + snapCenters[0].length + snapCenters[1].length]);
        setSnapCenters([[], []]);
        playInvalidBuzz(customization.soundEnabled);
        onCharacterReact?.('shock', 'Too slow!', 'SNAP! Mine!');
        setBanner(`${seatLabels[1]} yelled SNAP first!`);
      }, reactMs);
      return () => window.clearTimeout(t);
    }

    if (snapTurn === 1) {
      const t = window.setTimeout(() => {
        if (snapPiles[1].length === 0) {
          const won = snapScore[0] >= snapScore[1];
          onMatchComplete(won, 'snap');
          setSummary({
            won,
            headline: won ? 'SNAP Victory!' : `${seatLabels[1]} Won SNAP`,
            detail: `Score: ${playerName} ${snapScore[0]} vs ${seatLabels[1]} ${snapScore[1]}`,
          });
          return;
        }
        const top = snapPiles[1][0];
        setSnapPiles(([p, b]) => [p, b.slice(1)]);
        setSnapCenters(([c0, c1]) => [c0, [...c1, top]]);
        setSnapTurn(0);
        playCardSnap(customization.soundEnabled);
      }, 1050);
      return () => window.clearTimeout(t);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, snapTurn, isSnapMatch, summary]);

  // ── SPOONS BELL WATCHER ────────────────────────────────────────────
  useEffect(() => {
    if (gameMode !== 'spoons' || summary || spBellOpen) return;
    const anyFour = spHands.some((h) => h.length === 4 && h.every((c) => c.rank === h[0].rank));
    if (anyFour) {
      setSpBellOpen(true);
      playTrumpChime(customization.soundEnabled);
      setBanner('FOUR-OF-A-KIND HIT! Tap GRAB SPOON right now!');
      const botMs = difficulty === 'grandmaster' ? 1250 : difficulty === 'tactical' ? 1850 : 2500;
      const t = window.setTimeout(() => {
        onMatchComplete(false, 'spoons');
        setSummary({
          won: false,
          headline: 'Too Slow on the Spoon!',
          detail: 'A Toon opponent grabbed the last Spoon before you reacted.',
        });
      }, botMs);
      return () => window.clearTimeout(t);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, spHands, spBellOpen, summary]);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-white/10 text-xs">
        <span className="font-medium text-white/95">{banner}</span>
        {gameMode === 'tripeaks' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">Chain Streak: {tpStreak}</span>
        )}
        {gameMode === 'memory' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Pairs: {memMatched.size / 2}/10 · Turns: {memTurns}/22
          </span>
        )}
        {gameMode === 'highlow' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Chips: {chips} · Streak: {hlStreak}
          </span>
        )}
        {gameMode === 'snap' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            {playerName} {snapScore[0]} — {snapScore[1]} {seatLabels[1]}
          </span>
        )}
      </div>

      {/* ─── 1. TRIPEAKS SOLITAIRE ─────────────────────────────────── */}
      {gameMode === 'tripeaks' && (
        <div className="space-y-4">
          <div className="flex flex-col items-center -space-y-8 py-2 overflow-x-auto">
            {tpRows.map((row, r) => (
              <div key={r} className="flex items-center justify-center gap-1">
                {row.map((card, c) =>
                  card ? (
                    <PlayingCard
                      key={card.id}
                      card={card}
                      faceDown={!isTpExposed(r, c)}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      size="sm"
                      playable={isTpExposed(r, c) && tpWaste.length > 0 && isAdjacentRank(card.rank, tpWaste[tpWaste.length - 1].rank)}
                      dimmed={isTpExposed(r, c) && tpWaste.length > 0 && !isAdjacentRank(card.rank, tpWaste[tpWaste.length - 1].rank)}
                      onClick={() => handleTriPeaksClick(r, c, card)}
                      onSwipeUp={() => handleTriPeaksClick(r, c, card)}
                      onLongPress={() =>
                        isTpExposed(r, c) &&
                        onHoldRule(describeCardInGame(card, 'tripeaks', 'spades', 'spades', true))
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
            <PlayingCard
              faceDown={tpStock.length > 0}
              cardBack={customization.cardBack}
              size="md"
              onClick={() => {
                if (tpStock.length === 0) return;
                setTpWaste((w) => [...w, tpStock[0]]);
                setTpStock((s) => s.slice(1));
                setTpStreak(0);
                playCardSnap(customization.soundEnabled);
              }}
            />
            {tpWaste.length > 0 && (
              <PlayingCard
                card={tpWaste[tpWaste.length - 1]}
                cardFace={customization.cardFace}
                size="md"
              />
            )}
            <span className="text-xs text-white/75 tabular-nums">Stock: {tpStock.length}</span>
          </div>
        </div>
      )}

      {/* ─── 2. GOLF SOLITAIRE ─────────────────────────────────────── */}
      {gameMode === 'golf' && (
        <div className="space-y-5">
          <div className="grid grid-cols-7 gap-1.5 overflow-x-auto pb-2">
            {golfCols.map((col, ci) => (
              <div key={ci} className="flex flex-col items-center -space-y-14 min-h-[180px]">
                {col.map((card, idx) => {
                  const isBottom = idx === col.length - 1;
                  const canPlay =
                    isBottom && golfWaste.length > 0 && isAdjacentRank(card.rank, golfWaste[golfWaste.length - 1].rank);
                  return (
                    <PlayingCard
                      key={card.id}
                      card={card}
                      cardFace={customization.cardFace}
                      size="sm"
                      playable={canPlay}
                      dimmed={isBottom && !canPlay}
                      onClick={() => isBottom && handleGolfPlay(ci)}
                      onSwipeUp={() => isBottom && handleGolfPlay(ci)}
                    />
                  );
                })}
              </div>
            ))}
          </div>

          <div className="flex items-center justify-center gap-5 pt-4 border-t border-white/10">
            <PlayingCard
              faceDown={golfStock.length > 0}
              cardBack={customization.cardBack}
              size="md"
              onClick={() => {
                if (golfStock.length === 0) return;
                setGolfWaste((w) => [...w, golfStock[0]]);
                setGolfStock((s) => s.slice(1));
                playCardSnap(customization.soundEnabled);
              }}
            />
            {golfWaste.length > 0 && (
              <PlayingCard card={golfWaste[golfWaste.length - 1]} cardFace={customization.cardFace} size="md" />
            )}
            <span className="text-xs text-white/75 tabular-nums">Stock: {golfStock.length}</span>
          </div>
        </div>
      )}

      {/* ─── 3. MEMORY MATCH ───────────────────────────────────────── */}
      {gameMode === 'memory' && (
        <div className="grid grid-cols-4 sm:grid-cols-5 gap-2.5 sm:gap-3 justify-items-center py-3">
          {memCards.map((card, idx) => {
            const revealed = memMatched.has(idx) || memFlipped.includes(idx);
            return (
              <PlayingCard
                key={`${card.id}-${idx}`}
                card={card}
                faceDown={!revealed}
                cardBack={customization.cardBack}
                cardFace={customization.cardFace}
                size="md"
                playable={!revealed && !summary}
                onClick={() => handleMemoryFlip(idx)}
              />
            );
          })}
        </div>
      )}

      {/* ─── 4. HIGH-LOW STREAK ────────────────────────────────────── */}
      {gameMode === 'highlow' && (
        <div className="py-6 flex flex-col items-center gap-5">
          <div className="flex items-center justify-center gap-6">
            {hlPrev && (
              <div className="flex flex-col items-center gap-1 opacity-70">
                <PlayingCard card={hlPrev} cardFace={customization.cardFace} size="md" />
                <span className="text-[11px] text-white/65">Previous</span>
              </div>
            )}
            {hlCurrent && (
              <div className="flex flex-col items-center gap-1">
                <PlayingCard
                  card={hlCurrent}
                  cardFace={customization.cardFace}
                  size="lg"
                  playable={!summary}
                  onSwipeUp={() => handleHighLowGuess('high')}
                />
                <span className="text-[11px] font-semibold text-[#F3D785]">Current Card</span>
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-center gap-3">
            <button
              type="button"
              disabled={Boolean(summary)}
              onClick={() => handleHighLowGuess('high')}
              className="px-5 py-2.5 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold cursor-pointer disabled:opacity-40"
            >
              Higher ▲
            </button>
            <button
              type="button"
              disabled={Boolean(summary)}
              onClick={() => handleHighLowGuess('low')}
              className="px-5 py-2.5 rounded-xl bg-rose-600 hover:bg-rose-500 text-white text-xs font-bold cursor-pointer disabled:opacity-40"
            >
              Lower ▼
            </button>
            {hlStreak > 0 && !summary && (
              <button
                type="button"
                onClick={() => {
                  const winChips = hlStake * hlStreak;
                  playTrumpChime(customization.soundEnabled);
                  onMatchComplete(true, 'highlow', winChips);
                  setSummary({
                    won: true,
                    headline: `Cashed Out +${winChips} Chips!`,
                    detail: `Banked a ${hlStreak}-card streak cleanly!`,
                  });
                }}
                className="px-5 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
              >
                Cash Out (+{hlStake * hlStreak})
              </button>
            )}
          </div>
          <div className="flex items-center gap-2 text-xs">
            <span>Stake:</span>
            {[25, 50, 100].map((v) => (
              <button
                key={v}
                type="button"
                onClick={() => setHlStake(v)}
                className={`px-2.5 py-1 rounded-lg border cursor-pointer ${
                  hlStake === v ? 'bg-[#EED27E] text-[#1A1306] border-[#EED27E] font-bold' : 'bg-black/30 border-white/15'
                }`}
              >
                {v}
              </button>
            ))}
          </div>
        </div>
      )}

      {/* ─── 5. SNAP! ──────────────────────────────────────────────── */}
      {gameMode === 'snap' && (
        <div className="py-5 flex flex-col items-center gap-5">
          <div className="flex items-center justify-center gap-6">
            <div className="flex flex-col items-center gap-1.5">
              {snapCenters[0].length > 0 ? (
                <PlayingCard card={snapCenters[0][snapCenters[0].length - 1]} cardFace={customization.cardFace} size="lg" />
              ) : (
                <div className="w-24 h-36 rounded-xl border border-dashed border-white/25 flex items-center justify-center text-xs text-white/50">
                  Your Pile
                </div>
              )}
              <span className="text-[11px] text-white/75">{playerName} ({snapPiles[0].length} left)</span>
            </div>

            <div className="flex flex-col items-center gap-1.5">
              {snapCenters[1].length > 0 ? (
                <PlayingCard card={snapCenters[1][snapCenters[1].length - 1]} cardFace={customization.cardFace} size="lg" />
              ) : (
                <div className="w-24 h-36 rounded-xl border border-dashed border-white/25 flex items-center justify-center text-xs text-white/50">
                  Bot Pile
                </div>
              )}
              <span className="text-[11px] text-white/75">{seatLabels[1]} ({snapPiles[1].length} left)</span>
            </div>
          </div>

          <div className="flex items-center gap-3">
            <button
              type="button"
              disabled={snapTurn !== 0 || Boolean(summary)}
              onClick={() => {
                if (snapPiles[0].length === 0) {
                  const won = snapScore[0] >= snapScore[1];
                  onMatchComplete(won, 'snap');
                  setSummary({
                    won,
                    headline: won ? 'SNAP Victory!' : 'SNAP Complete',
                    detail: `Score: ${playerName} ${snapScore[0]} vs ${seatLabels[1]} ${snapScore[1]}`,
                  });
                  return;
                }
                const top = snapPiles[0][0];
                setSnapPiles(([p, b]) => [p.slice(1), b]);
                setSnapCenters(([c0, c1]) => [[...c0, top], c1]);
                setSnapTurn(1);
                playCardSnap(customization.soundEnabled);
              }}
              className="px-5 py-2.5 rounded-xl bg-white text-slate-950 text-xs font-bold cursor-pointer disabled:opacity-40"
            >
              Flip Card
            </button>

            <button
              type="button"
              disabled={Boolean(summary)}
              onClick={() => {
                if (isSnapMatch) {
                  const pts = snapCenters[0].length + snapCenters[1].length;
                  setSnapScore(([p, b]) => [p + pts, b]);
                  setSnapCenters([[], []]);
                  playTrumpChime(customization.soundEnabled);
                  onCharacterReact?.('happy', `SNAP! +${pts}!`, 'Whoa, beat me to it!');
                  setBanner(`SNAP!! You scooped ${pts} cards!`);
                } else {
                  setSnapScore(([p, b]) => [Math.max(0, p - 2), b + 2]);
                  playInvalidBuzz(customization.soundEnabled);
                  onCharacterReact?.('shock', 'False SNAP! -2', 'No match!');
                  setBanner('False Snap! Ranks did not match (-2 penalty).');
                }
              }}
              className={`px-6 py-2.5 rounded-xl font-display font-extrabold text-xs cursor-pointer ${
                isSnapMatch
                  ? 'bg-rose-600 text-white ring-2 ring-[#EED27E] animate-pulse'
                  : 'bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306]'
              }`}
            >
              SNAP!
            </button>
          </div>
        </div>
      )}

      {/* ─── 6. SPOONS ─────────────────────────────────────────────── */}
      {gameMode === 'spoons' && (
        <div className="space-y-5">
          <div className="grid grid-cols-3 gap-2 text-center text-xs">
            {[1, 2, 3].map((seat) => (
              <div key={seat} className="rounded-xl px-2 py-2 bg-black/25 border border-white/10">
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 mt-0.5">Racing 4-of-a-Kind</div>
              </div>
            ))}
          </div>

          <div className="py-5 flex flex-col items-center gap-4">
            <button
              type="button"
              disabled={!spBellOpen || Boolean(summary)}
              onClick={() => {
                if (!spBellOpen) return;
                playTrumpChime(customization.soundEnabled);
                onMatchComplete(true, 'spoons');
                setSummary({
                  won: true,
                  headline: 'Spoon Grabbed First!',
                  detail: 'Lightning reflexes — you secured the Spoon ahead of the table!',
                });
              }}
              className={`px-7 py-3.5 rounded-2xl font-display font-black text-sm tracking-wider cursor-pointer transition-all ${
                spBellOpen
                  ? 'bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] ring-4 ring-rose-500 animate-bounce'
                  : 'bg-white/10 text-white/50 disabled:opacity-50'
              }`}
            >
              {spBellOpen ? '🥄 GRAB SPOON NOW!' : `Deck Left: ${spDeck.length} · Build 4-of-a-Kind`}
            </button>

            <div className="flex flex-wrap items-center justify-center gap-3">
              {(spHands[0] ?? []).map((card, idx) => (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardFace={customization.cardFace}
                  size="lg"
                  playable={!summary && !spBellOpen}
                  dealIndex={idx}
                  onClick={() => {
                    if (summary || spBellOpen) return;
                    const pool = spDeck.length > 0 ? [...spDeck] : shuffleDeck(createStandardDeck());
                    const nextCard = pool[0];
                    const remPool = [...pool.slice(1), card];
                    const nextHands = spHands.map((h, seat) => {
                      if (seat === 0) return h.map((c, j) => (j === idx ? nextCard : c));
                      // Bots swap a non-matching card from pool
                      const counts = new Map<Rank, number>();
                      h.forEach((c) => counts.set(c.rank, (counts.get(c.rank) ?? 0) + 1));
                      const swapIdx = h.findIndex((c) => (counts.get(c.rank) ?? 0) === 1);
                      const targetIdx = swapIdx >= 0 ? swapIdx : 0;
                      const bCard = remPool.shift() ?? nextCard;
                      return h.map((c, j) => (j === targetIdx ? bCard : c));
                    });
                    setSpDeck(remPool);
                    setSpHands(nextHands);
                    playCardSnap(customization.soundEnabled);
                  }}
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(card, 'spoons', 'spades', 'spades', true))
                  }
                />
              ))}
            </div>
          </div>
        </div>
      )}

      {summary && (
        <div className="p-4 rounded-2xl bg-[#0D2E23] border border-[#EED27E]/65 text-center space-y-2">
          <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#EED27E]">
            <Sparkles className="w-4 h-4" />
            {summary.won ? 'Victory' : 'Round Over'}
          </div>
          <h3 className="font-display text-lg font-bold text-white">{summary.headline}</h3>
          <p className="text-xs text-emerald-100/80">{summary.detail}</p>
          <div className="mt-1 flex flex-wrap items-center justify-center gap-2.5">
            <button
              type="button"
              onClick={dealNew}
              className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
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
