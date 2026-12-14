import {Layers, RefreshCw, Sparkles} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {
  type CardArrangeStyle,
  RANK_POWER,
  SUIT_LABEL,
  SUIT_SYMBOL,
  arrangeHandByStyle,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import type {AIDifficulty, Card, DeckCustomization, GameMode, Rank} from '../types/game';
import {playCardDeal, playCardSnap, playInvalidBuzz, playTrumpChime, triggerHaptic} from '../utils/feedback';
import {ArrangeHandBar} from './ArrangeHandBar';
import {PlayingCard, getSeatEntryDirection} from './PlayingCard';

export type ThosoRuleOption = 'option1' | 'option2';

interface ThosoBoardProps {
  difficulty: AIDifficulty;
  playerName: string;
  seatLabels: string[];
  customization: DeckCustomization;
  easyConfirmMode: 'one_tap' | 'confirm';
  resetSignal: number;
  onHoldRule: (note: string | null) => void;
  onMatchComplete: (won: boolean, gameMode: GameMode, chipDelta?: number) => void;
  onCharacterReact?: CharacterReactionCallback;
  onReturnLobby?: () => void;
}

function thosoRankNum(rank: Rank): number {
  if (rank === 'A') return 1;
  if (rank === 'J') return 11;
  if (rank === 'Q') return 12;
  if (rank === 'K') return 13;
  return Number(rank);
}

/**
 * Gujarati Thoso Phase-1 stacking rules:
 * - Same rank (e.g. 5 on 5) is NEVER allowed; suits do not matter.
 * - Option 1: Ascending (+1: 5 on 4, 6 on 5, ..., K on Q), PLUS Ace stacks on 2.
 * - Option 2: Bidirectional (±1: 4 on 3 or 5; 5 on 4 or 6), PLUS Ace stacks on King & 2 (and K/2 stack on Ace).
 */
export function canStackThosoCard(card: Card, targetTop: Card, option: ThosoRuleOption): boolean {
  const c = thosoRankNum(card.rank);
  const t = thosoRankNum(targetTop.rank);
  if (c === t) return false;
  if (option === 'option1') {
    if (c === t + 1) return true;
    if (c === 1 && t === 2) return true;
    return false;
  }
  if (Math.abs(c - t) === 1) return true;
  if (c === 1 && (t === 13 || t === 2)) return true;
  if (t === 1 && (c === 13 || c === 2)) return true;
  return false;
}

function buildThosoDeck(playerCount: number): Card[] {
  const deck1 = createStandardDeck();
  if (playerCount <= 4) {
    return shuffleDeck(deck1);
  }
  const deck2 = createStandardDeck().map((c) => ({...c, id: `d2-${c.id}`}));
  return shuffleDeck([...deck1, ...deck2]);
}

function findNextActiveSeat(from: number, hands: Card[][]): number {
  const n = hands.length;
  for (let step = 1; step <= n; step++) {
    const idx = (from + step) % n;
    if (hands[idx] && hands[idx].length > 0) return idx;
  }
  return from;
}

function chooseBestBotTarget(matches: number[], stacks: Card[][], difficulty: AIDifficulty): number {
  if (matches.length === 1) return matches[0];
  if (difficulty === 'casual') {
    return matches[Math.floor(Math.random() * matches.length)];
  }
  // Feed the seat closest to escaping (fewest cards) so nobody gets 0-card instant win
  return [...matches].sort((a, b) => stacks[a].length - stacks[b].length)[0];
}

export function ThosoBoard({
  difficulty,
  playerName,
  seatLabels,
  customization,
  easyConfirmMode,
  resetSignal,
  onHoldRule,
  onMatchComplete,
  onCharacterReact,
  onReturnLobby,
}: ThosoBoardProps) {
  const seatCount = Math.max(2, Math.min(6, seatLabels.length || 4));
  const timerRef = useRef<number | null>(null);
  const clearTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  const [ruleOption, setRuleOption] = useState<ThosoRuleOption>('option1');
  const [phase, setPhase] = useState<'draft' | 'bhabhi' | 'done'>('draft');
  const [drawDeck, setDrawDeck] = useState<Card[]>(() => buildThosoDeck(seatCount));
  const [stacks, setStacks] = useState<Card[][]>(() => Array.from({length: seatCount}, () => []));
  const [draftTurn, setDraftTurn] = useState(0);
  const [drawnCard, setDrawnCard] = useState<Card | null>(null);
  const [chainActive, setChainActive] = useState(false);

  // Phase 2 (Hidden-Hand Bhabhi from ♠A)
  const [hands, setHands] = useState<Card[][]>(() => Array.from({length: seatCount}, () => []));
  const [trickPile, setTrickPile] = useState<{seat: number; card: Card}[]>([]);
  const [bhabhiTurn, setBhabhiTurn] = useState(0);
  const [trickSeats, setTrickSeats] = useState(seatCount);
  const [outOrder, setOutOrder] = useState<number[]>([]);
  const [isOpeningTrick, setIsOpeningTrick] = useState(true);
  const [pendingTrickResolve, setPendingTrickResolve] = useState(false);
  const [trickHighlightSeat, setTrickHighlightSeat] = useState<number | null>(null);
  const [armedCardId, setArmedCardId] = useState<string | null>(null);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('color');
  const [banner, setBanner] = useState('Phase 1 · Tap Center Deck to draw 1 card onto your open stack.');
  const [summary, setSummary] = useState<{won: boolean; headline: string; detail: string} | null>(null);

  useEffect(() => {
    clearTimer();
    const deck = buildThosoDeck(seatCount);
    setDrawDeck(deck);
    setStacks(Array.from({length: seatCount}, () => []));
    setPhase('draft');
    setDraftTurn(0);
    setDrawnCard(null);
    setChainActive(false);
    setHands(Array.from({length: seatCount}, () => []));
    setTrickPile([]);
    setBhabhiTurn(0);
    setTrickSeats(seatCount);
    setOutOrder([]);
    setIsOpeningTrick(true);
    setPendingTrickResolve(false);
    setTrickHighlightSeat(null);
    setArmedCardId(null);
    setSummary(null);
    setBanner(
      `Phase 1 (${seatCount <= 4 ? '1 Deck · 52' : '2 Decks · 104'}) · Tap Center Deck to draw!`,
    );
    return () => clearTimer();
  }, [seatCount, resetSignal]);

  const finishThosoMatch = (finalHands: Card[][], finalOut: number[], customHeadline?: string) => {
    setPhase('done');
    const loserSeat = finalHands.findIndex((h) => h.length > 0);
    const won = finalHands[0].length === 0 || finalOut.includes(0);
    const pos = finalOut.indexOf(0);
    const headline =
      customHeadline ??
      (won
        ? pos === 0
          ? 'Thoso #1 Winner!'
          : `Safe (#${pos + 1} Out)!`
        : "You're the Thoso!");
    const loserName = loserSeat === 0 ? playerName : loserSeat > 0 ? seatLabels[loserSeat] : 'None';
    const safeNames = finalOut.map((s, idx) => `#${idx + 1} ${s === 0 ? playerName : seatLabels[s]}`).join(' · ');
    if (won) {
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.('happy', 'Safe in Thoso!');
    } else {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', 'Stuck as Thoso!');
    }
    setSummary({
      won,
      headline,
      detail: `${safeNames ? `${safeNames} · ` : ''}Last (Thoso): ${loserName}.`,
    });
    onMatchComplete(won, 'thoso');
  };

  const enterPhase2 = (finalStacks: Card[][]) => {
    const hiddenHands = finalStacks.map((st, idx) => (idx === 0 ? sortHand(st) : [...st]));
    const zeroSeats = hiddenHands
      .map((h, s) => (h.length === 0 ? s : -1))
      .filter((s) => s >= 0);

    setHands(hiddenHands);
    setOutOrder(zeroSeats);
    setTrickPile([]);
    setDrawnCard(null);
    setChainActive(false);

    const activeSeats = hiddenHands.filter((h) => h.length > 0).length;
    if (activeSeats <= 1 || zeroSeats.includes(0)) {
      const msg = zeroSeats.includes(0)
        ? '0 Cards Remaining — 1st Place Thoso Winner!'
        : 'Phase 1 Emptied the Table!';
      finishThosoMatch(hiddenHands, zeroSeats, msg);
      return;
    }

    const aceSpadeSeat = hiddenHands.findIndex((h) =>
      h.some((c) => c.suit === 'spades' && c.rank === 'A'),
    );
    const starter = aceSpadeSeat >= 0 ? aceSpadeSeat : hiddenHands.findIndex((h) => h.length > 0);
    setBhabhiTurn(Math.max(0, starter));
    setTrickSeats(activeSeats);
    setIsOpeningTrick(aceSpadeSeat >= 0);
    setPhase('bhabhi');

    const safePrefix =
      zeroSeats.length > 0
        ? `0-Card Safe: ${zeroSeats.map((s) => seatLabels[s]).join(', ')} · `
        : '';
    const leadName = starter === 0 ? 'You hold ♠A — Lead ♠A!' : `${seatLabels[starter]} leads ♠A!`;
    setBanner(`${safePrefix}Phase 2 Hidden Bhabhi · ${leadName}`);
    onCharacterReact?.(starter === 0 ? 'think' : 'idle', 'Phase 2 Bhabhi!');
  };

  const matchingSeatsForCard = (card: Card | undefined, fromSeat: number, curStacks: Card[][]): number[] => {
    if (!card) return [];
    const list: number[] = [];
    for (let s = 0; s < seatCount; s++) {
      if (s === fromSeat) continue;
      const top = curStacks[s]?.[curStacks[s].length - 1];
      if (top && canStackThosoCard(card, top, ruleOption)) {
        list.push(s);
      }
    }
    return list;
  };

  const handlePlayerDraw = () => {
    if (phase !== 'draft' || draftTurn !== 0 || drawnCard || chainActive || drawDeck.length === 0 || summary) {
      return;
    }
    const card = drawDeck[0];
    const nextDeck = drawDeck.slice(1);
    setDrawDeck(nextDeck);
    playCardDeal(customization.soundEnabled, 0);
    triggerHaptic('tap', customization.hapticsEnabled);

    const matches = matchingSeatsForCard(card, 0, stacks);
    if (matches.length === 0) {
      const nextStacks = stacks.map((st, i) => (i === 0 ? [...st, card] : st));
      setStacks(nextStacks);
      if (nextDeck.length === 0) {
        enterPhase2(nextStacks);
      } else {
        setBanner(`Drew ${card.rank}${SUIT_SYMBOL[card.suit]} · No match — placed on your stack.`);
        setDraftTurn(1 % seatCount);
      }
    } else {
      setDrawnCard(card);
      setBanner(
        `Drew ${card.rank}${SUIT_SYMBOL[card.suit]}! Tap a glowing stack (${matches.map((m) => seatLabels[m]).join(' or ')}) to pass it.`,
      );
    }
  };

  const handlePlayerPassToSeat = (targetSeat: number) => {
    if (phase !== 'draft' || draftTurn !== 0 || summary) return;
    if (drawnCard) {
      const top = stacks[targetSeat]?.[stacks[targetSeat].length - 1];
      if (!top || !canStackThosoCard(drawnCard, top, ruleOption)) {
        onHoldRule(`Cannot stack ${drawnCard.rank} on ${top?.rank ?? 'empty stack'} under ${ruleOption === 'option1' ? 'Option 1' : 'Option 2'}.`);
        playInvalidBuzz(customization.soundEnabled);
        return;
      }
      const nextStacks = stacks.map((st, i) => (i === targetSeat ? [...st, drawnCard] : st));
      setStacks(nextStacks);
      setDrawnCard(null);
      playCardSnap(customization.soundEnabled);
      triggerHaptic('tap', customization.hapticsEnabled);
      onCharacterReact?.('happy', `Passed ${drawnCard.rank}!`);

      const myTop = nextStacks[0][nextStacks[0].length - 1];
      const chainMatches = matchingSeatsForCard(myTop, 0, nextStacks);
      if (myTop && chainMatches.length > 0) {
        setChainActive(true);
        setBanner(
          `Chain available! Tap glowing stack to dump your top ${myTop.rank}${SUIT_SYMBOL[myTop.suit]} (or End Turn).`,
        );
      } else if (drawDeck.length === 0) {
        enterPhase2(nextStacks);
      } else {
        setBanner(`Passed ${drawnCard.rank}${SUIT_SYMBOL[drawnCard.suit]} to ${seatLabels[targetSeat]}.`);
        setDraftTurn(1 % seatCount);
      }
      return;
    }

    if (chainActive) {
      const myTop = stacks[0][stacks[0].length - 1];
      const targetTop = stacks[targetSeat]?.[stacks[targetSeat].length - 1];
      if (!myTop || !targetTop || !canStackThosoCard(myTop, targetTop, ruleOption)) {
        playInvalidBuzz(customization.soundEnabled);
        return;
      }
      const nextStacks = stacks.map((st, i) => {
        if (i === 0) return st.slice(0, -1);
        if (i === targetSeat) return [...st, myTop];
        return st;
      });
      setStacks(nextStacks);
      playCardSnap(customization.soundEnabled);
      onCharacterReact?.('happy', `Chained ${myTop.rank}!`);

      const nextTop = nextStacks[0][nextStacks[0].length - 1];
      const nextChains = matchingSeatsForCard(nextTop, 0, nextStacks);
      if (nextTop && nextChains.length > 0) {
        setBanner(
          `Chain continues! Uncovered ${nextTop.rank}${SUIT_SYMBOL[nextTop.suit]} can also dump onto ${nextChains.map((m) => seatLabels[m]).join(' or ')}.`,
        );
      } else {
        setChainActive(false);
        if (drawDeck.length === 0) {
          enterPhase2(nextStacks);
        } else {
          setBanner(`Chained ${myTop.rank}${SUIT_SYMBOL[myTop.suit]} to ${seatLabels[targetSeat]}!`);
          setDraftTurn(1 % seatCount);
        }
      }
    }
  };

  const handleEndChainTurn = () => {
    if (!chainActive) return;
    setChainActive(false);
    if (drawDeck.length === 0) {
      enterPhase2(stacks);
    } else {
      setDraftTurn(1 % seatCount);
      setBanner(`${seatLabels[1 % seatCount]} drawing...`);
    }
  };

  // Phase 1 Bot Turn Automation
  useEffect(() => {
    if (phase !== 'draft' || draftTurn === 0 || summary) return;
    clearTimer();
    timerRef.current = window.setTimeout(() => {
      if (drawDeck.length === 0) {
        enterPhase2(stacks);
        return;
      }
      const seat = draftTurn;
      const card = drawDeck[0];
      const nextDeck = drawDeck.slice(1);
      let nextStacks = stacks.map((st) => [...st]);

      const matches = matchingSeatsForCard(card, seat, nextStacks);
      let note = '';
      if (matches.length === 0) {
        nextStacks[seat].push(card);
        note = `${seatLabels[seat]} drew ${card.rank}${SUIT_SYMBOL[card.suit]} -> kept on own stack.`;
      } else {
        const target = chooseBestBotTarget(matches, nextStacks, difficulty);
        nextStacks[target].push(card);
        let chainCount = 0;
        while (nextStacks[seat].length > 0) {
          const botTop = nextStacks[seat][nextStacks[seat].length - 1];
          const chainMatches = matchingSeatsForCard(botTop, seat, nextStacks);
          if (chainMatches.length === 0) break;
          const chainTarget = chooseBestBotTarget(chainMatches, nextStacks, difficulty);
          nextStacks[seat].pop();
          nextStacks[chainTarget].push(botTop);
          chainCount += 1;
        }
        const targetName = target === 0 ? playerName : seatLabels[target];
        note = `${seatLabels[seat]} passed ${card.rank}${SUIT_SYMBOL[card.suit]} to ${targetName}${chainCount > 0 ? ` (+${chainCount} chain)` : ''}!`;
        if (target === 0) onCharacterReact?.('shock', 'Caught a stack!');
      }

      setDrawDeck(nextDeck);
      setStacks(nextStacks);
      playCardDeal(customization.soundEnabled, 0);

      if (nextDeck.length === 0) {
        enterPhase2(nextStacks);
      } else {
        setBanner(note);
        setDraftTurn((seat + 1) % seatCount);
      }
    }, 1050);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [phase, draftTurn, drawDeck, stacks, summary, ruleOption]);

  // Phase 2 Play Card Helper
  const playPhase2Card = (seat: number, card: Card) => {
    if (phase !== 'bhabhi' || summary || bhabhiTurn !== seat || pendingTrickResolve) return;

    const freshTrick = trickPile.length === 0;
    const expectedSeats = freshTrick ? hands.filter((h) => h.length > 0).length : trickSeats;
    if (freshTrick) setTrickSeats(expectedSeats);

    const leadSuit = trickPile[0]?.card.suit ?? null;
    const nextHands = hands.map((h, i) => (i === seat ? h.filter((c) => c.id !== card.id) : h));
    const nextPile = [...trickPile, {seat, card}];

    if (isOpeningTrick && card.suit === 'spades' && card.rank === 'A') {
      setIsOpeningTrick(false);
    }

    // Thoso / Thulla triggered! Keep visible 1550ms so players see who played the off-suit Thoso card
    if (leadSuit && card.suit !== leadSuit) {
      const leadPlays = nextPile.filter((p) => p.card.suit === leadSuit);
      const receiver = leadPlays.reduce((best, cur) =>
        RANK_POWER[cur.card.rank] > RANK_POWER[best.card.rank] ? cur : best,
      ).seat;

      const gatheredHands = nextHands.map((h, i) => {
        if (i !== receiver) return h;
        const merged = [...h, ...nextPile.map((p) => p.card)];
        return i === 0 ? arrangeHandByStyle(merged, arrangeStyle) : merged;
      });

      const nextOut = [...outOrder];
      gatheredHands.forEach((h, s) => {
        if (h.length === 0 && !nextOut.includes(s)) nextOut.push(s);
      });

      setHands(nextHands);
      setTrickPile(nextPile);
      setPendingTrickResolve(true);
      setTrickHighlightSeat(seat);
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.(receiver === 0 ? 'shock' : 'happy', 'THOSO!');
      setBanner(
        `THOSO! ${seat === 0 ? playerName : seatLabels[seat]} had no ${SUIT_LABEL[leadSuit]} — ${receiver === 0 ? 'You pick up' : `${seatLabels[receiver]} picks up`} ${nextPile.length} cards!`,
      );

      clearTimer();
      timerRef.current = window.setTimeout(() => {
        setHands(gatheredHands);
        setOutOrder(nextOut);
        setTrickPile([]);
        setPendingTrickResolve(false);
        setTrickHighlightSeat(null);

        if (gatheredHands.filter((h) => h.length > 0).length <= 1) {
          finishThosoMatch(gatheredHands, nextOut);
          return;
        }

        const nextLeader =
          gatheredHands[receiver].length > 0 ? receiver : findNextActiveSeat(receiver, gatheredHands);
        setBhabhiTurn(nextLeader);
      }, 1550);
      return;
    }

    // Complete clean trick (everyone followed suit): hold visible 1550ms before clearing
    if (nextPile.length >= expectedSeats) {
      const activeSuit = nextPile[0].card.suit;
      const highestSeat = nextPile.reduce((best, cur) =>
        RANK_POWER[cur.card.rank] > RANK_POWER[best.card.rank] ? cur : best,
      ).seat;

      const nextOut = [...outOrder];
      nextHands.forEach((h, s) => {
        if (h.length === 0 && !nextOut.includes(s)) nextOut.push(s);
      });

      setHands(nextHands);
      setTrickPile(nextPile);
      setPendingTrickResolve(true);
      setTrickHighlightSeat(highestSeat);
      playCardSnap(customization.soundEnabled);

      const nextLeader =
        nextHands[highestSeat].length > 0 ? highestSeat : findNextActiveSeat(highestSeat, nextHands);
      setBanner(
        `Clean ${SUIT_SYMBOL[activeSuit]} trick · ${highestSeat === 0 ? playerName : seatLabels[highestSeat]} played highest (${nextLeader === 0 ? 'Your lead!' : `${seatLabels[nextLeader]} leads.`})`,
      );

      clearTimer();
      timerRef.current = window.setTimeout(() => {
        setOutOrder(nextOut);
        setTrickPile([]);
        setPendingTrickResolve(false);
        setTrickHighlightSeat(null);

        if (nextHands.filter((h) => h.length > 0).length <= 1) {
          finishThosoMatch(nextHands, nextOut);
          return;
        }
        setBhabhiTurn(nextLeader);
      }, 1550);
      return;
    }

    // Continue current trick
    const nextOut = [...outOrder];
    nextHands.forEach((h, s) => {
      if (h.length === 0 && !nextOut.includes(s)) nextOut.push(s);
    });
    setHands(nextHands);
    setOutOrder(nextOut);
    setTrickPile(nextPile);
    playCardDeal(customization.soundEnabled, 0);

    if (nextHands.filter((h) => h.length > 0).length <= 1) {
      finishThosoMatch(nextHands, nextOut);
      return;
    }

    const nextSeat = findNextActiveSeat(seat, nextHands);
    setBhabhiTurn(nextSeat);
    setBanner(
      `${seat === 0 ? playerName : seatLabels[seat]} played ${card.rank}${SUIT_SYMBOL[card.suit]} · ${nextSeat === 0 ? 'Your turn' : `${seatLabels[nextSeat]}'s turn`}.`,
    );
  };

  // Phase 2 Bot Turn Automation
  useEffect(() => {
    if (phase !== 'bhabhi' || summary || bhabhiTurn === 0 || pendingTrickResolve) return;
    clearTimer();
    timerRef.current = window.setTimeout(() => {
      const botHand = hands[bhabhiTurn] ?? [];
      if (botHand.length === 0) {
        setBhabhiTurn(findNextActiveSeat(bhabhiTurn, hands));
        return;
      }
      if (trickPile.length === 0 && isOpeningTrick) {
        const aceSpades = botHand.find((c) => c.suit === 'spades' && c.rank === 'A');
        if (aceSpades) {
          playPhase2Card(bhabhiTurn, aceSpades);
          return;
        }
      }
      const lead = trickPile[0]?.card.suit ?? null;
      const matching = lead ? botHand.filter((c) => c.suit === lead) : botHand;
      let pick: Card;
      if (matching.length > 0) {
        const sorted = [...matching].sort((a, b) => RANK_POWER[a.rank] - RANK_POWER[b.rank]);
        pick = trickPile.length === 0 ? sorted[Math.floor(sorted.length / 2)] : sorted[0];
      } else {
        // Void: drop highest unwanted card to trigger Thoso!
        pick = [...botHand].sort((a, b) => RANK_POWER[b.rank] - RANK_POWER[a.rank])[0];
      }
      playPhase2Card(bhabhiTurn, pick);
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [phase, bhabhiTurn, trickPile, hands, summary, isOpeningTrick, pendingTrickResolve]);

  // Active highlights for Phase 1
  const activePassCard = drawnCard ?? (chainActive ? stacks[0][stacks[0].length - 1] : null);
  const matchingOpponents = activePassCard ? matchingSeatsForCard(activePassCard, 0, stacks) : [];
  const canToggleRuleOption =
    phase === 'draft' && !drawnCard && !chainActive && drawDeck.length === (seatCount <= 4 ? 52 : 104);

  return (
    <div className="space-y-3">
      {/* Header Banner + Option 1 / Option 2 Toggle */}
      <div className="flex flex-wrap items-center justify-between gap-2 pb-2.5 border-b border-white/10 text-xs">
        <div className="font-medium text-white/95 flex items-center gap-1.5">
          <Layers className="w-3.5 h-3.5 text-[#EED27E]" />
          <span>{banner}</span>
        </div>
        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            disabled={!canToggleRuleOption}
            onClick={() => setRuleOption('option1')}
            className={`px-2 py-1 rounded-lg border text-[11px] font-bold transition-colors ${
              ruleOption === 'option1'
                ? 'bg-[#EED27E] text-[#1A1306] border-[#FFF2BE]'
                : 'bg-black/30 text-emerald-100/75 border-white/15'
            } ${!canToggleRuleOption ? 'opacity-70 cursor-not-allowed' : 'cursor-pointer'}`}
            title="Option 1: +1 Ascending (5 on 4, 6 on 5) + Ace on 2"
          >
            Option 1 (+1 · A→2)
          </button>
          <button
            type="button"
            disabled={!canToggleRuleOption}
            onClick={() => setRuleOption('option2')}
            className={`px-2 py-1 rounded-lg border text-[11px] font-bold transition-colors ${
              ruleOption === 'option2'
                ? 'bg-[#EED27E] text-[#1A1306] border-[#FFF2BE]'
                : 'bg-black/30 text-emerald-100/75 border-white/15'
            } ${!canToggleRuleOption ? 'opacity-70 cursor-not-allowed' : 'cursor-pointer'}`}
            title="Option 2: ±1 Bidirectional (4 on 3 or 5) + Ace on K & 2"
          >
            Option 2 (±1 · A→K/2)
          </button>
          <span className="px-2 py-1 rounded-lg bg-black/35 border border-white/10 text-[#F3D785] font-bold tabular-nums">
            {phase === 'draft' ? `Deck ${drawDeck.length}` : 'Phase 2 · Bhabhi'}
          </span>
        </div>
      </div>

      {/* Phase 1: Visible Open Stacks & Center Draw Deck */}
      {phase === 'draft' && (
        <div className="space-y-3">
          {/* Opponents' Open Stacks (Clickable Targets when matching!) */}
          <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-5 gap-2">
            {Array.from({length: seatCount - 1}, (_, idx) => idx + 1).map((seat) => {
              const stack = stacks[seat] ?? [];
              const top = stack[stack.length - 1];
              const isMatchTarget = matchingOpponents.includes(seat);
              const isTurn = draftTurn === seat;
              return (
                <button
                  key={seat}
                  type="button"
                  disabled={!isMatchTarget}
                  onClick={() => handlePlayerPassToSeat(seat)}
                  className={`p-2 rounded-xl border text-left transition-all flex flex-col items-center gap-1.5 ${
                    isMatchTarget
                      ? 'bg-emerald-500/25 border-[#EED27E] ring-2 ring-[#EED27E]/70 scale-[1.03] cursor-pointer shadow-lg'
                      : isTurn
                        ? 'bg-white/15 border-[#EED27E]/60'
                        : 'bg-black/30 border-white/10'
                  }`}
                >
                  <div className="w-full flex items-center justify-between text-[10px]">
                    <span className="font-bold text-white truncate">{seatLabels[seat]}</span>
                    <span className="text-[#F3D785] tabular-nums">{stack.length}c</span>
                  </div>
                  {top ? (
                    <PlayingCard
                      card={top}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      roundedCorners={customization.roundedCorners}
                      size="sm"
                    />
                  ) : (
                    <div className="w-10 h-14 rounded-lg border border-dashed border-white/20 flex items-center justify-center text-[10px] text-white/40">
                      Empty
                    </div>
                  )}
                  {isMatchTarget && (
                    <span className="text-[10px] font-bold text-[#FFF2BE]">Tap to Give!</span>
                  )}
                </button>
              );
            })}
          </div>

          {/* Center Draw Deck + Active Drawn/Chain Area */}
          <div className="py-3 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-center gap-5">
            <button
              type="button"
              disabled={draftTurn !== 0 || drawnCard !== null || chainActive || drawDeck.length === 0}
              onClick={handlePlayerDraw}
              className={`flex flex-col items-center gap-1.5 p-2 rounded-xl border transition-all ${
                draftTurn === 0 && !drawnCard && !chainActive && drawDeck.length > 0
                  ? 'border-[#EED27E] bg-emerald-500/15 hover:scale-105 cursor-pointer ring-2 ring-[#EED27E]/50'
                  : 'border-white/10 bg-black/25 opacity-70 cursor-default'
              }`}
            >
              <PlayingCard
                card={drawDeck[0] ?? {id: 'empty', suit: 'spades', rank: 'A'}}
                cardBack={customization.cardBack}
                cardFace={customization.cardFace}
                largeIndex={customization.largeIndex}
                roundedCorners={customization.roundedCorners}
                faceDown
                size="sm"
              />
              <span className="text-[11px] font-bold text-[#F3D785] tabular-nums">
                {draftTurn === 0 && !drawnCard && !chainActive
                  ? `Tap to Draw (${drawDeck.length})`
                  : `Deck: ${drawDeck.length}`}
              </span>
            </button>

            {drawnCard && (
              <div className="flex flex-col items-center gap-1.5 px-4 py-2 rounded-xl bg-emerald-950/60 border border-[#EED27E]/70">
                <span className="text-[10px] font-bold uppercase tracking-wide text-[#EED27E]">
                  Drawn Card — Tap Opponent Above
                </span>
                <PlayingCard
                  card={drawnCard}
                  cardBack={customization.cardBack}
                  cardFace={customization.cardFace}
                  largeIndex={customization.largeIndex}
                  roundedCorners={customization.roundedCorners}
                  size="md"
                  playable
                />
              </div>
            )}

            {chainActive && stacks[0].length > 0 && (
              <div className="flex flex-col items-center gap-2 px-4 py-2 rounded-xl bg-amber-950/50 border border-[#EED27E]">
                <span className="text-[10px] font-bold text-[#FFF2BE] flex items-center gap-1">
                  <Sparkles className="w-3 h-3" /> Chain Your Top Stack Card!
                </span>
                <div className="flex items-center gap-2">
                  <PlayingCard
                    card={stacks[0][stacks[0].length - 1]}
                    cardBack={customization.cardBack}
                    cardFace={customization.cardFace}
                    largeIndex={customization.largeIndex}
                    roundedCorners={customization.roundedCorners}
                    size="sm"
                    playable
                  />
                  <button
                    type="button"
                    onClick={handleEndChainTurn}
                    className="px-3 py-1.5 rounded-lg bg-white/10 hover:bg-white/20 border border-white/20 text-xs font-semibold text-white cursor-pointer"
                  >
                    End Turn
                  </button>
                </div>
              </div>
            )}

            {/* Player's Own Open Stack */}
            <div className="flex flex-col items-center gap-1.5">
              <span className="text-[10px] font-bold text-emerald-100/80">
                Your Stack ({stacks[0].length} cards)
              </span>
              {stacks[0].length > 0 ? (
                <PlayingCard
                  card={stacks[0][stacks[0].length - 1]}
                  cardBack={customization.cardBack}
                  cardFace={customization.cardFace}
                  largeIndex={customization.largeIndex}
                  roundedCorners={customization.roundedCorners}
                  size="sm"
                  playable={chainActive}
                />
              ) : (
                <div className="w-12 h-16 rounded-lg border border-dashed border-emerald-400/40 flex items-center justify-center text-[10px] text-emerald-200/70">
                  0 Cards
                </div>
              )}
            </div>
          </div>
        </div>
      )}

      {/* Phase 2: Hidden-Hand Bhabhi (♠A Starts, Follow Color/Suit) */}
      {phase !== 'draft' && (
        <div className="space-y-3">
          {/* Opponent hidden counts */}
          <div className="flex flex-wrap justify-center gap-2">
            {Array.from({length: seatCount - 1}, (_, idx) => idx + 1).map((seat) => {
              const outRank = outOrder.indexOf(seat);
              return (
                <div
                  key={seat}
                  className={`px-2.5 py-1 rounded-xl border text-[11px] flex items-center gap-1.5 ${
                    bhabhiTurn === seat
                      ? 'bg-white/15 border-[#EED27E]'
                      : 'bg-black/30 border-white/10'
                  }`}
                >
                  <span className="font-semibold text-white">{seatLabels[seat]}</span>
                  <span className="text-[#F3D785] font-bold tabular-nums">
                    {hands[seat].length === 0
                      ? `Safe #${outRank >= 0 ? outRank + 1 : '?'}`
                      : `${hands[seat].length} hidden`}
                  </span>
                </div>
              );
            })}
          </div>

          {/* Center Bhabhi Trick Pile */}
          <div className="py-5 px-4 rounded-2xl bg-black/25 border border-white/10 min-h-[128px] flex flex-wrap items-center justify-center gap-3">
            {trickPile.length === 0 ? (
              <div className="text-xs text-emerald-100/70">
                {bhabhiTurn === 0
                  ? isOpeningTrick
                    ? 'You hold ♠A — Lead Ace of Spades!'
                    : 'Your lead — play any suit.'
                  : `Waiting for ${seatLabels[bhabhiTurn]}...`}
              </div>
            ) : (
              trickPile.map((p, idx) => {
                const isLatest = idx === trickPile.length - 1;
                const isHighlight =
                  trickHighlightSeat !== null ? trickHighlightSeat === p.seat : isLatest;
                return (
                  <div key={`${p.seat}-${p.card.id}`} className="flex flex-col items-center gap-1">
                    <PlayingCard
                      card={p.card}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      roundedCorners={customization.roundedCorners}
                      size="sm"
                      entryDirection={getSeatEntryDirection(p.seat, seatCount)}
                      isLatestPlay={isHighlight}
                    />
                    <span
                      className={`text-[10px] font-semibold ${
                        isHighlight ? 'text-[#F3D785]' : 'text-emerald-100/80'
                      }`}
                    >
                      {p.seat === 0 ? playerName : seatLabels[p.seat]}
                      {trickHighlightSeat === p.seat
                        ? ' · High'
                        : !pendingTrickResolve && isLatest
                          ? ' · Latest'
                          : ''}
                    </span>
                  </div>
                );
              })
            )}
          </div>

          {/* Player's Hidden Hand + Arrange Bar */}
          {hands[0].length > 0 ? (
            <div className="space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span className="text-xs font-semibold text-emerald-100/90">
                  Your Hidden Hand ({hands[0].length} cards) · Only You See These
                </span>
                <ArrangeHandBar
                  styles={['color', 'rank']}
                  activeStyle={arrangeStyle}
                  onArrange={(style) => {
                    setArrangeStyle(style);
                    setHands((prev) =>
                      prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                    );
                    triggerHaptic('tap', customization.hapticsEnabled);
                  }}
                />
              </div>

              <div className="flex flex-wrap justify-center -space-x-2 sm:-space-x-1.5 pb-1">
                {hands[0].map((card, idx) => {
                  const mustAceSpades =
                    isOpeningTrick &&
                    trickPile.length === 0 &&
                    hands[0].some((c) => c.suit === 'spades' && c.rank === 'A');
                  const lead = trickPile[0]?.card.suit ?? null;
                  const mustFollow = lead ? hands[0].some((c) => c.suit === lead) : false;
                  const legal = mustAceSpades
                    ? card.suit === 'spades' && card.rank === 'A'
                    : !mustFollow || card.suit === lead;
                  const isTurn = bhabhiTurn === 0 && !pendingTrickResolve && !summary;

                  return (
                    <div
                      key={`${card.id}-${idx}`}
                      className="transition-transform"
                      style={{zIndex: idx + 1}}
                    >
                      <PlayingCard
                        card={card}
                        cardBack={customization.cardBack}
                        cardFace={customization.cardFace}
                        largeIndex={customization.largeIndex}
                        roundedCorners={customization.roundedCorners}
                        size="md"
                        playable={isTurn && legal}
                        selected={armedCardId === card.id}
                        dimmed={isTurn && !legal}
                        onLongPress={() =>
                          onHoldRule(
                            describeCardInGame(card, 'thoso', 'spades', lead ?? 'spades', legal),
                          )
                        }
                        onSwipeUp={() => {
                          if (!isTurn || !legal) return;
                          setArmedCardId(null);
                          playPhase2Card(0, card);
                        }}
                        onClick={() => {
                          if (!isTurn) return;
                          if (!legal) {
                            onHoldRule(
                              mustAceSpades
                                ? 'Opening lead must be Ace of Spades (♠A)!'
                                : `Must follow ${SUIT_LABEL[lead!]} (${SUIT_SYMBOL[lead!]})!`,
                            );
                            playInvalidBuzz(customization.soundEnabled);
                            return;
                          }
                          if (easyConfirmMode === 'confirm' && armedCardId !== card.id) {
                            setArmedCardId(card.id);
                            return;
                          }
                          setArmedCardId(null);
                          playPhase2Card(0, card);
                        }}
                      />
                    </div>
                  );
                })}
              </div>
            </div>
          ) : (
            !summary && (
              <div className="py-3 text-center text-xs text-emerald-200 font-semibold">
                You are Safe (#{Math.max(1, outOrder.indexOf(0) + 1)})! Waiting for remaining seats...
              </div>
            )
          )}
        </div>
      )}

      {/* Match Result Banner */}
      {summary && (
        <div className="p-3.5 rounded-2xl bg-black/50 border border-[#EED27E]/60 flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="text-sm font-bold text-[#F3D785]">{summary.headline}</div>
            <div className="text-xs text-emerald-100/80">{summary.detail}</div>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => {
                const deck = buildThosoDeck(seatCount);
                setDrawDeck(deck);
                setStacks(Array.from({length: seatCount}, () => []));
                setPhase('draft');
                setDraftTurn(0);
                setDrawnCard(null);
                setChainActive(false);
                setHands(Array.from({length: seatCount}, () => []));
                setTrickPile([]);
                setSummary(null);
                setBanner('New Thoso Round · Tap Center Deck to draw!');
              }}
              className="px-3.5 py-2 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
            >
              <RefreshCw className="w-3.5 h-3.5" /> Deal Again
            </button>
            {onReturnLobby && (
              <button
                type="button"
                onClick={onReturnLobby}
                className="px-3.5 py-2 rounded-xl bg-white/15 hover:bg-white/25 text-white text-xs font-bold cursor-pointer"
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
