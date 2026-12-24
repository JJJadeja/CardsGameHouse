import {Hand, Redo2, RotateCcw, Undo2} from 'lucide-react';
import {useEffect, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {SUIT_SYMBOL, createStandardDeck, shuffleDeck} from '../engine/cards';
import type {Card, DeckCustomization, Rank, Suit} from '../types/game';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {playCardDeal, playCardSnap, playCardUndo, playInvalidBuzz, playMatchOutcome, playTrumpChime, triggerHaptic} from '../utils/feedback';
import {PlayingCard} from './PlayingCard';

interface SolitaireBoardProps {
  customization: DeckCustomization;
  onWin: () => void;
  onCharacterReact?: CharacterReactionCallback;
  onReturnLobby?: () => void;
}

interface TableauCard {
  card: Card;
  faceUp: boolean;
}

const RANK_ORDER: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];
const FOUNDATION_SUITS: Suit[] = ['spades', 'hearts', 'clubs', 'diamonds'];

function isRed(suit: Suit): boolean {
  return suit === 'hearts' || suit === 'diamonds';
}

function rankIdx(rank: Rank): number {
  return RANK_ORDER.indexOf(rank);
}

export function SolitaireBoard({
  customization,
  onWin,
  onCharacterReact,
  onReturnLobby,
}: SolitaireBoardProps) {
  const [stock, setStock] = useState<Card[]>([]);
  const [waste, setWaste] = useState<Card[]>([]);
  const [foundations, setFoundations] = useState<Record<Suit, Card[]>>({
    spades: [],
    hearts: [],
    clubs: [],
    diamonds: [],
  });
  const [tableau, setTableau] = useState<TableauCard[][]>([[], [], [], [], [], [], []]);
  const [selected, setSelected] = useState<
    {source: 'waste'} | {source: 'tableau'; col: number; idx: number} | null
  >(null);
  const [moves, setMoves] = useState(0);
  const [won, setWon] = useState(false);
  const [stuckReason, setStuckReason] = useState<string | null>(null);
  const [holdHint, setHoldHint] = useState<string | null>(null);
  const [autoAligning, setAutoAligning] = useState(false);
  const [autoPaused, setAutoPaused] = useState(false);
  const [undoStack, setUndoStack] = useState<
    {
      stock: Card[];
      waste: Card[];
      foundations: Record<Suit, Card[]>;
      tableau: TableauCard[][];
      moves: number;
    }[]
  >([]);
  const [redoStack, setRedoStack] = useState<
    {
      stock: Card[];
      waste: Card[];
      foundations: Record<Suit, Card[]>;
      tableau: TableauCard[][];
      moves: number;
    }[]
  >([]);

  const takeSnapshot = () => ({
    stock: [...stock],
    waste: [...waste],
    foundations: {
      spades: [...foundations.spades],
      hearts: [...foundations.hearts],
      clubs: [...foundations.clubs],
      diamonds: [...foundations.diamonds],
    },
    tableau: tableau.map((col) => col.map((it) => ({...it}))),
    moves,
  });

  const pushUndo = () => {
    setUndoStack((prev) => [...prev.slice(-59), takeSnapshot()]);
    setRedoStack([]);
  };

  const handleUndo = () => {
    if (undoStack.length === 0) return;
    const prev = undoStack[undoStack.length - 1];
    setRedoStack((r) => [...r.slice(-59), takeSnapshot()]);
    setUndoStack((u) => u.slice(0, -1));
    setStock(prev.stock);
    setWaste(prev.waste);
    setFoundations(prev.foundations);
    setTableau(prev.tableau);
    setMoves((m) => m + 1);
    setSelected(null);
    setWon(false);
    setStuckReason(null);
    setAutoPaused(true);
    setAutoAligning(false);
    playCardUndo(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const handleRedo = () => {
    if (redoStack.length === 0) return;
    const next = redoStack[redoStack.length - 1];
    setUndoStack((u) => [...u.slice(-59), takeSnapshot()]);
    setRedoStack((r) => r.slice(0, -1));
    setStock(next.stock);
    setWaste(next.waste);
    setFoundations(next.foundations);
    setTableau(next.tableau);
    setMoves((m) => m + 1);
    setSelected(null);
    setAutoPaused(false);
    playCardUndo(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const dealSolitaire = () => {
    const deck = shuffleDeck(createStandardDeck());
    const cols: TableauCard[][] = [];
    let cursor = 0;
    for (let c = 0; c < 7; c++) {
      const col: TableauCard[] = [];
      for (let r = 0; r <= c; r++) {
        col.push({card: deck[cursor++], faceUp: r === c});
      }
      cols.push(col);
    }
    setTableau(cols);
    setStock(deck.slice(cursor));
    setWaste([]);
    setFoundations({spades: [], hearts: [], clubs: [], diamonds: []});
    setSelected(null);
    setMoves(0);
    setWon(false);
    setStuckReason(null);
    setHoldHint(null);
    setAutoAligning(false);
    setAutoPaused(false);
    setUndoStack([]);
    setRedoStack([]);
    playCardDeal(customization.soundEnabled, 0);
    triggerHaptic('deal', customization.hapticsEnabled);
  };

  useEffect(() => {
    dealSolitaire();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (won || tableau.every((c) => c.length === 0)) {
      setStuckReason(null);
      return;
    }
    const canToFound = (card: Card) => rankIdx(card.rank) === foundations[card.suit].length;
    const canToCol = (card: Card, dst: TableauCard[], allowEmpty: boolean) => {
      if (dst.length === 0) return allowEmpty && card.rank === 'K';
      const top = dst[dst.length - 1].card;
      return isRed(card.suit) !== isRed(top.suit) && rankIdx(card.rank) + 1 === rankIdx(top.rank);
    };

    let hasMove = false;
    // 1. Tableau top card to foundation
    for (const col of tableau) {
      const top = col[col.length - 1];
      if (top && top.faceUp && canToFound(top.card)) {
        hasMove = true;
        break;
      }
    }
    // 2. Meaningful tableau run to another column
    if (!hasMove) {
      for (let si = 0; si < tableau.length && !hasMove; si++) {
        const src = tableau[si];
        for (let ri = 0; ri < src.length && !hasMove; ri++) {
          if (!src[ri].faceUp) continue;
          const lead = src[ri].card;
          for (let di = 0; di < tableau.length; di++) {
            if (di === si) continue;
            const dst = tableau[di];
            if (dst.length === 0) {
              if (lead.rank === 'K' && ri > 0) {
                hasMove = true;
                break;
              }
            } else if (canToCol(lead, dst, false)) {
              hasMove = true;
              break;
            }
          }
        }
      }
    }
    // 3. Any card reachable in stock or waste
    if (!hasMove) {
      const pool = [...stock, ...waste];
      for (const card of pool) {
        if (canToFound(card) || tableau.some((dst) => canToCol(card, dst, true))) {
          hasMove = true;
          break;
        }
      }
    }

    if (hasMove) {
      setStuckReason(null);
      return;
    }

    const t = window.setTimeout(() => {
      setStuckReason('No legal moves left across tableau, foundations, or stock.');
      playMatchOutcome(customization.soundEnabled, false);
    }, 550);
    return () => window.clearTimeout(t);
  }, [tableau, stock, waste, foundations, won, customization.soundEnabled]);

  const checkWin = (nextFoundations: Record<Suit, Card[]>) => {
    const total = FOUNDATION_SUITS.reduce((sum, s) => sum + nextFoundations[s].length, 0);
    if (total === 52 && !won) {
      setWon(true);
      setAutoAligning(false);
      playTrumpChime(customization.soundEnabled);
      triggerHaptic('win', customization.hapticsEnabled);
      onWin();
    }
  };

  // Automatic foundation cascade when stock & waste are empty and all tableau cards are face-up & descending
  useEffect(() => {
    if (won || autoPaused || stock.length > 0 || waste.length > 0) {
      if (autoAligning) setAutoAligning(false);
      return;
    }
    const totalFound = FOUNDATION_SUITS.reduce((sum, s) => sum + foundations[s].length, 0);
    const remaining = tableau.reduce((sum, col) => sum + col.length, 0);
    const ready =
      totalFound < 52 &&
      remaining > 0 &&
      tableau.every(
        (col) =>
          col.every((it) => it.faceUp) &&
          col.every((it, i) => i === col.length - 1 || rankIdx(it.card.rank) > rankIdx(col[i + 1].card.rank)),
      );

    if (!ready) {
      if (autoAligning) setAutoAligning(false);
      return;
    }

    const timer = window.setTimeout(() => {
      let best: {colIdx: number; card: Card; rk: number} | null = null;
      tableau.forEach((col, colIdx) => {
        const top = col[col.length - 1];
        if (!top || !top.faceUp) return;
        const rk = rankIdx(top.card.rank);
        if (rk === foundations[top.card.suit].length && (!best || rk < best.rk)) {
          best = {colIdx, card: top.card, rk};
        }
      });
      if (!best) {
        setAutoAligning(false);
        return;
      }
      const pick: {colIdx: number; card: Card; rk: number} = best;
      if (!autoAligning) {
        pushUndo();
        setSelected(null);
        setAutoAligning(true);
      }
      const nextFoundations = {
        ...foundations,
        [pick.card.suit]: [...foundations[pick.card.suit], pick.card],
      };
      setFoundations(nextFoundations);
      setTableau((prev) => prev.map((col, i) => (i === pick.colIdx ? col.slice(0, -1) : col)));
      playCardSnap(customization.soundEnabled);
      checkWin(nextFoundations);
    }, autoAligning ? 105 : 280);

    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [won, autoPaused, autoAligning, stock, waste, tableau, foundations]);

  const handleDrawStock = () => {
    setSelected(null);
    setHoldHint(null);
    if (stock.length === 0) {
      if (waste.length === 0) return;
      pushUndo();
      setStock([...waste].reverse());
      setWaste([]);
      playCardDeal(customization.soundEnabled, 0);
      onCharacterReact?.('think', 'Cycling stock...');
      return;
    }
    pushUndo();
    const nextStock = [...stock];
    const drawn = nextStock.pop()!;
    setStock(nextStock);
    setWaste((prev) => [...prev, drawn]);
    setMoves((m) => m + 1);
    playCardSnap(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const tryMoveToFoundation = (card: Card, removeSource: () => void): boolean => {
    const pile = foundations[card.suit];
    const expectedIdx = pile.length;
    if (rankIdx(card.rank) !== expectedIdx) return false;

    pushUndo();
    const nextFoundations = {
      ...foundations,
      [card.suit]: [...pile, card],
    };
    setFoundations(nextFoundations);
    removeSource();
    setMoves((m) => m + 1);
    setAutoPaused(false);
    setSelected(null);
    playTrumpChime(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
    onCharacterReact?.('happy', 'Foundation +1!');
    checkWin(nextFoundations);
    return true;
  };

  const handleFoundationClick = (suit: Suit) => {
    if (!selected) return;
    if (selected.source === 'waste') {
      const card = waste[waste.length - 1];
      if (!card || card.suit !== suit) return;
      if (!tryMoveToFoundation(card, () => setWaste((prev) => prev.slice(0, -1)))) {
        playInvalidBuzz(customization.soundEnabled);
        onCharacterReact?.('shock', 'Cannot stack yet!');
      }
    } else {
      const col = tableau[selected.col];
      if (selected.idx !== col.length - 1) return;
      const card = col[selected.idx]?.card;
      if (!card || card.suit !== suit) return;
      if (
        !tryMoveToFoundation(card, () => {
          setTableau((prev) =>
            prev.map((c, ci) => {
              if (ci !== selected.col) return c;
              const trimmed = c.slice(0, -1);
              if (trimmed.length > 0 && !trimmed[trimmed.length - 1].faceUp) {
                trimmed[trimmed.length - 1] = {...trimmed[trimmed.length - 1], faceUp: true};
              }
              return trimmed;
            }),
          );
        })
      ) {
        playInvalidBuzz(customization.soundEnabled);
        onCharacterReact?.('shock', 'Blocked move!');
      }
    }
  };

  const handleTableauColumnClick = (targetCol: number) => {
    const targetPile = tableau[targetCol];
    if (!selected) {
      if (targetPile.length > 0) {
        setSelected({source: 'tableau', col: targetCol, idx: targetPile.length - 1});
      }
      return;
    }

    if (selected.source === 'tableau' && selected.col === targetCol) {
      const col = tableau[targetCol];
      if (selected.idx === col.length - 1) {
        const card = col[selected.idx].card;
        const moved = tryMoveToFoundation(card, () => {
          setTableau((prev) =>
            prev.map((c, ci) => {
              if (ci !== targetCol) return c;
              const trimmed = c.slice(0, -1);
              if (trimmed.length > 0 && !trimmed[trimmed.length - 1].faceUp) {
                trimmed[trimmed.length - 1] = {...trimmed[trimmed.length - 1], faceUp: true};
              }
              return trimmed;
            }),
          );
        });
        if (moved) return;
      }
      setSelected(null);
      return;
    }

    let movingCards: TableauCard[] = [];
    if (selected.source === 'waste') {
      const top = waste[waste.length - 1];
      if (!top) return;
      movingCards = [{card: top, faceUp: true}];
    } else {
      movingCards = tableau[selected.col].slice(selected.idx);
    }

    const leadCard = movingCards[0]?.card;
    if (!leadCard) return;

    const targetTop = targetPile[targetPile.length - 1]?.card;
    const legal = targetTop
      ? isRed(leadCard.suit) !== isRed(targetTop.suit) &&
        rankIdx(leadCard.rank) === rankIdx(targetTop.rank) - 1
      : leadCard.rank === 'K';

    if (!legal) {
      playInvalidBuzz(customization.soundEnabled);
      triggerHaptic('error', customization.hapticsEnabled);
      onCharacterReact?.('shock', 'Needs alternating suit!');
      setSelected(null);
      return;
    }

    pushUndo();
    setTableau((prev) =>
      prev.map((col, ci) => {
        if (ci === targetCol) return [...col, ...movingCards];
        if (selected.source === 'tableau' && ci === selected.col) {
          const trimmed = col.slice(0, selected.idx);
          if (trimmed.length > 0 && !trimmed[trimmed.length - 1].faceUp) {
            trimmed[trimmed.length - 1] = {...trimmed[trimmed.length - 1], faceUp: true};
          }
          return trimmed;
        }
        return col;
      }),
    );

    if (selected.source === 'waste') {
      setWaste((prev) => prev.slice(0, -1));
    }

    setSelected(null);
    setAutoPaused(false);
    setMoves((m) => m + 1);
    playCardSnap(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
  };

  const triggerHoldPeek = (card: Card) => {
    triggerHaptic('tap', customization.hapticsEnabled);
    setHoldHint(describeCardInGame(card, 'solitaire', 'spades', 'spades', true));
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-white/85">
        <span className={autoAligning ? 'tabular-nums font-bold text-[#EED27E]' : 'tabular-nums'}>
          {autoAligning
            ? `Auto-aligning to Foundations · ${FOUNDATION_SUITS.reduce((s, suit) => s + foundations[suit].length, 0)}/52`
            : `Klondike Solitaire · Moves ${moves} · Slide top card up for Foundation`}
        </span>
        <div className="flex items-center gap-1.5">
          <button
            type="button"
            disabled={undoStack.length === 0}
            onClick={handleUndo}
            className="px-2.5 py-1 rounded-lg border border-[#EED27E]/55 bg-[#1F1610] text-[#EED27E] disabled:opacity-35 disabled:border-white/15 disabled:text-white/40 font-bold inline-flex items-center gap-1 cursor-pointer disabled:cursor-not-allowed"
          >
            <Undo2 className="w-3.5 h-3.5" />
            Undo
          </button>
          <button
            type="button"
            disabled={redoStack.length === 0}
            onClick={handleRedo}
            className="px-2.5 py-1 rounded-lg border border-[#EED27E]/55 bg-[#1F1610] text-[#EED27E] disabled:opacity-35 disabled:border-white/15 disabled:text-white/40 font-bold inline-flex items-center gap-1 cursor-pointer disabled:cursor-not-allowed"
          >
            <Redo2 className="w-3.5 h-3.5" />
            Redo
          </button>
          <button
            type="button"
            onClick={dealSolitaire}
            className="px-3 py-1 rounded-lg bg-black/30 border border-white/15 hover:bg-black/45 inline-flex items-center gap-1.5 cursor-pointer"
          >
            <RotateCcw className="w-3.5 h-3.5" />
            New Deal
          </button>
        </div>
      </div>

      {holdHint && (
        <div className="px-3.5 py-2 rounded-xl bg-black/45 border border-[#EED27E]/60 text-xs text-[#F3D785] flex items-center justify-between gap-2">
          <span className="inline-flex items-center gap-1.5">
            <Hand className="w-3.5 h-3.5 shrink-0" />
            {holdHint}
          </span>
          <button
            type="button"
            onClick={() => setHoldHint(null)}
            className="text-white/60 hover:text-white cursor-pointer"
          >
            Dismiss
          </button>
        </div>
      )}

      {/* Top Row: Stock + Waste + 4 Foundations */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2.5">
          <div className="flex flex-col items-center gap-1">
            {stock.length > 0 ? (
              <PlayingCard
                faceDown
                cardBack={customization.cardBack}
                roundedCorners={customization.roundedCorners}
                size="sm"
                onClick={handleDrawStock}
              />
            ) : (
              <button
                type="button"
                onClick={handleDrawStock}
                className="w-14 h-20 rounded-xl border-2 border-dashed border-white/30 text-[11px] text-white/80 hover:border-white/60 flex items-center justify-center cursor-pointer"
              >
                Reset
              </button>
            )}
            <span className="text-[10px] text-white/65 tabular-nums">Stock {stock.length}</span>
          </div>

          <div className="flex flex-col items-center gap-1">
            {waste.length > 0 ? (
              <PlayingCard
                card={waste[waste.length - 1]}
                cardFace={customization.cardFace}
                largeIndex={customization.largeIndex}
                roundedCorners={customization.roundedCorners}
                playable
                selected={selected?.source === 'waste'}
                size="sm"
                onLongPress={() => triggerHoldPeek(waste[waste.length - 1])}
                onSwipeUp={() => {
                  const top = waste[waste.length - 1];
                  if (top) {
                    const ok = tryMoveToFoundation(top, () =>
                      setWaste((prev) => prev.slice(0, -1)),
                    );
                    if (!ok) {
                      playInvalidBuzz(customization.soundEnabled);
                      onCharacterReact?.('shock', 'Wrong foundation rank!');
                    }
                  }
                }}
                onClick={() => {
                  const top = waste[waste.length - 1];
                  if (selected?.source === 'waste' && top) {
                    const moved = tryMoveToFoundation(top, () => {
                      setWaste((prev) => prev.slice(0, -1));
                    });
                    if (!moved) setSelected(null);
                  } else {
                    setSelected({source: 'waste'});
                  }
                }}
              />
            ) : (
              <div className="w-14 h-20 rounded-xl border border-white/15 bg-black/15" />
            )}
            <span className="text-[10px] text-white/65">Waste</span>
          </div>
        </div>

        <div className="flex items-center gap-2">
          {FOUNDATION_SUITS.map((suit) => {
            const pile = foundations[suit];
            const top = pile[pile.length - 1];
            return (
              <button
                key={suit}
                type="button"
                onClick={() => handleFoundationClick(suit)}
                className="flex flex-col items-center gap-1 cursor-pointer"
              >
                {top ? (
                  <PlayingCard
                    card={top}
                    cardFace={customization.cardFace}
                    largeIndex={customization.largeIndex}
                    roundedCorners={customization.roundedCorners}
                    size="sm"
                  />
                ) : (
                  <div className="w-14 h-20 rounded-xl border border-dashed border-[#E7C66C]/45 bg-black/20 flex items-center justify-center text-lg text-[#E7C66C]/80">
                    {SUIT_SYMBOL[suit]}
                  </div>
                )}
                <span className="text-[10px] text-white/65 tabular-nums">{pile.length}/13</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* 7 Tableau Columns */}
      <div className="grid grid-cols-7 gap-1.5 sm:gap-3 pt-2 overflow-x-auto pb-4">
        {tableau.map((col, colIdx) => (
          <div key={colIdx} className="min-w-[54px] flex flex-col items-center">
            {col.length === 0 ? (
              <button
                type="button"
                onClick={() => handleTableauColumnClick(colIdx)}
                className="w-14 h-20 rounded-xl border border-dashed border-white/25 bg-black/15 text-xs text-white/50 hover:border-white/50 flex items-center justify-center cursor-pointer"
              >
                K
              </button>
            ) : (
              <div className="flex flex-col items-center">
                {col.map((item, cardIdx) => {
                  const isSel =
                    selected?.source === 'tableau' &&
                    selected.col === colIdx &&
                    cardIdx >= selected.idx;
                  const isTopOfCol = cardIdx === col.length - 1;
                  return (
                    <div
                      key={item.card.id}
                      style={{marginTop: cardIdx === 0 ? 0 : item.faceUp ? (col.length > 10 ? -54 : -46) : -60}}
                      className="relative"
                    >
                      {item.faceUp ? (
                        <PlayingCard
                          card={item.card}
                          cardFace={customization.cardFace}
                          largeIndex={customization.largeIndex}
                          roundedCorners={customization.roundedCorners}
                          stackHeader
                          playable
                          selected={isSel}
                          size="sm"
                          onLongPress={() => triggerHoldPeek(item.card)}
                          onSwipeUp={
                            isTopOfCol
                              ? () => {
                                  const ok = tryMoveToFoundation(item.card, () => {
                                    setTableau((prev) =>
                                      prev.map((c, ci) => {
                                        if (ci !== colIdx) return c;
                                        const trimmed = c.slice(0, -1);
                                        if (
                                          trimmed.length > 0 &&
                                          !trimmed[trimmed.length - 1].faceUp
                                        ) {
                                          trimmed[trimmed.length - 1] = {
                                            ...trimmed[trimmed.length - 1],
                                            faceUp: true,
                                          };
                                        }
                                        return trimmed;
                                      }),
                                    );
                                  });
                                  if (!ok) {
                                    playInvalidBuzz(customization.soundEnabled);
                                    onCharacterReact?.('shock', 'Wrong foundation rank!');
                                  }
                                }
                              : undefined
                          }
                          onClick={() => {
                            if (!selected) {
                              setSelected({source: 'tableau', col: colIdx, idx: cardIdx});
                            } else {
                              handleTableauColumnClick(colIdx);
                            }
                          }}
                        />
                      ) : (
                        <PlayingCard
                          faceDown
                          cardBack={customization.cardBack}
                          roundedCorners={customization.roundedCorners}
                          size="sm"
                        />
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        ))}
      </div>

      {stuckReason && !won && (
        <div className="p-4 rounded-2xl bg-[#2A1015]/95 border border-[#FB7185]/70 text-center space-y-2.5 shadow-xl">
          <div className="text-[10px] font-black tracking-[0.18em] text-[#FB7185] uppercase">
            Game Over
          </div>
          <div className="font-display text-lg font-bold text-white">No Moves Left!</div>
          <p className="text-xs text-rose-100/80">{stuckReason}</p>
          <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
            {undoStack.length > 0 && (
              <button
                type="button"
                onClick={handleUndo}
                className="px-4 py-2 rounded-xl border border-[#EED27E]/75 bg-[#1F1610] text-[#EED27E] text-xs font-bold inline-flex items-center gap-1 cursor-pointer hover:bg-[#2A1E15]"
              >
                <Undo2 className="w-3.5 h-3.5" />
                Undo Last Move
              </button>
            )}
            <button
              type="button"
              onClick={dealSolitaire}
              className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
            >
              New Deal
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

      {won && (
        <div className="p-4 rounded-2xl bg-black/50 border border-[#E7C66C]/60 text-center space-y-2">
          <div className="font-display text-lg font-bold text-[#F3D785]">
            Solitaire Complete in {moves} Moves
          </div>
          <div className="flex flex-wrap items-center justify-center gap-2.5">
            <button
              type="button"
              onClick={dealSolitaire}
              className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
            >
              Deal Another Hand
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
