import {Eye, ShieldCheck, Sparkles, Zap} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import type {CharacterReactionCallback} from '../data/gameSeatConfig';
import {chooseWhistBotCard, getLegalWhistCards, type TrickPlay} from '../engine/aiBot';
import {
  type CardArrangeStyle,
  RANKS,
  RANK_POWER,
  SUIT_LABEL,
  SUIT_SYMBOL,
  SUITS,
  arrangeHandByStyle,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import {
  analyzeMarriage21Hand,
  autoArrangeHazari,
  create30CardDeck,
  create32CardDeck,
  create56DoubleDeck,
  createChokdiDeck,
  createDoubleStandardDeck,
  evaluateHazariGroup,
  getMarriageMaalRole,
  twentyNineCardPoints,
  twentyNineTrickPower,
} from '../engine/gujaratRules';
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

export type IndianRegionalMode =
  | 'saataath'
  | 'twentyeight'
  | 'fiftysix'
  | 'hazari'
  | 'gulamchor'
  | 'marriage21'
  | 'mangatha'
  | 'chokdi';

interface IndianRegionalBoardProps {
  gameMode: IndianRegionalMode;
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

function resolveHighPointTrickWinner(trick: TrickPlay[], trumpSuit: Suit | null): TrickPlay | null {
  if (trick.length === 0) return null;
  const leadSuit = trick[0].card.suit;
  let best = trick[0];
  for (let i = 1; i < trick.length; i++) {
    const cand = trick[i];
    const candTrump = trumpSuit !== null && cand.card.suit === trumpSuit;
    const bestTrump = trumpSuit !== null && best.card.suit === trumpSuit;
    if (candTrump && !bestTrump) {
      best = cand;
    } else if (candTrump === bestTrump) {
      if (candTrump || (cand.card.suit === leadSuit && best.card.suit === leadSuit)) {
        // Strictly > ensures first identical card in 56 double-deck wins ties cleanly
        if (twentyNineTrickPower(cand.card.rank) > twentyNineTrickPower(best.card.rank)) {
          best = cand;
        }
      }
    }
  }
  return best;
}

function resolveChokdiTrickWinner(
  trick: TrickPlay[],
  trumpSuit: Suit | null,
  isDoubleDeck: boolean,
): TrickPlay | null {
  if (trick.length === 0) return null;
  const leadSuit = trick[0].card.suit;
  let best = trick[0];
  for (let i = 1; i < trick.length; i++) {
    const cand = trick[i];
    const candTrump = trumpSuit !== null && cand.card.suit === trumpSuit;
    const bestTrump = trumpSuit !== null && best.card.suit === trumpSuit;
    if (candTrump && !bestTrump) {
      best = cand;
    } else if (candTrump === bestTrump) {
      if (candTrump || (cand.card.suit === leadSuit && best.card.suit === leadSuit)) {
        // In 2-deck Chokdi (6P & 8P), >= means the second identical card beats the first
        const beats = isDoubleDeck
          ? RANK_POWER[cand.card.rank] >= RANK_POWER[best.card.rank]
          : RANK_POWER[cand.card.rank] > RANK_POWER[best.card.rank];
        if (beats) {
          best = cand;
        }
      }
    }
  }
  return best;
}

function stripMatchingPairs(hand: Card[]): Card[] {
  const counts: Record<string, Card[]> = {};
  for (const c of hand) {
    if (!counts[c.rank]) counts[c.rank] = [];
    counts[c.rank].push(c);
  }
  const leftovers: Card[] = [];
  for (const list of Object.values(counts)) {
    if (list.length % 2 === 1) {
      leftovers.push(list[list.length - 1]);
    }
  }
  return sortHand(leftovers);
}

export function IndianRegionalBoard({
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
}: IndianRegionalBoardProps) {
  const seatCount = Math.max(2, seatLabels.length);
  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{
    won: boolean;
    headline: string;
    detail: string;
    showdownHands?: ShowdownHandEntry[];
  } | null>(null);
  const [selectedCardId, setSelectedCardId] = useState<string | null>(null);
  const [isSlidingToPlay, setIsSlidingToPlay] = useState(false);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('color');
  const timerRef = useRef<number | null>(null);

  // ── TRICK MODES (saataath, twentyeight, fiftysix) ──────────────────
  const [phase, setPhase] = useState<'setup' | 'play' | 'done'>('play');
  const [hands, setHands] = useState<Card[][]>([]);
  const [pendingSaatCards, setPendingSaatCards] = useState<Card[]>([]);
  const [tricksWon, setTricksWon] = useState<number[]>([]);
  const [teamPoints, setTeamPoints] = useState<[number, number]>([0, 0]);
  const [currentTrick, setCurrentTrick] = useState<TrickPlay[]>([]);
  const [playedHistory, setPlayedHistory] = useState<Card[]>([]);
  const [turnSeat, setTurnSeat] = useState(0);
  const [trumpSuit, setTrumpSuit] = useState<Suit>('spades');
  const [hiddenTrumpRevealed, setHiddenTrumpRevealed] = useState(true);
  const [bidTarget, setBidTarget] = useState(18);

  // ── CHOKDI STATE (Hide vs Cut, 4P/6P/8P, Pure Tricks) ──────────────
  const [chokdiSubMode, setChokdiSubMode] = useState<'hide' | 'cut'>('hide');
  const [chokdiHiddenCard, setChokdiHiddenCard] = useState<Card | null>(null);
  const [chokdiTotalTricks, setChokdiTotalTricks] = useState(13);
  const [chokdiTeamTricks, setChokdiTeamTricks] = useState<[number, number]>([0, 0]);
  const [chokdiSatyuBy, setChokdiSatyuBy] = useState<'player' | 'rival' | null>(null);
  const [chokdiHideOwnerSeat, setChokdiHideOwnerSeat] = useState<number | null>(null);

  // ── HAZARI STATE ───────────────────────────────────────────────────
  const [hazariGroups, setHazariGroups] = useState<[Card[], Card[], Card[], Card[]]>([[], [], [], []]);
  const [hazariBotGroups, setHazariBotGroups] = useState<[Card[], Card[], Card[], Card[]][]>([]);
  const [hazariPickedSlot, setHazariPickedSlot] = useState<{groupIdx: number; cardId: string} | null>(null);
  const [hazariResults, setHazariResults] = useState<
    {round: number; playerLabel: string; bestRivalName: string; bestRivalLabel: string; wonRound: boolean; ptsWon: number}[]
  >([]);

  // ── GULAM CHOR STATE ───────────────────────────────────────────────
  const [chorHands, setChorHands] = useState<Card[][]>([]);
  const [chorTurn, setChorTurn] = useState(0);
  const [chorOutOrder, setChorOutOrder] = useState<number[]>([]);

  // ── 21-CARD MARRIAGE STATE ─────────────────────────────────────────
  const [m21Hand, setM21Hand] = useState<Card[]>([]);
  const [m21OppHand, setM21OppHand] = useState<Card[]>([]);
  const [m21Deck, setM21Deck] = useState<Card[]>([]);
  const [m21Discard, setM21Discard] = useState<Card[]>([]);
  const [m21Tiplu, setM21Tiplu] = useState<Card>({id: 't', suit: 'hearts', rank: '7'});
  const [m21Phase, setM21Phase] = useState<'draw' | 'discard' | 'bot'>('draw');

  // ── MANGATHA STATE ─────────────────────────────────────────────────
  const [mgRank, setMgRank] = useState<Rank>('A');
  const [mgSide, setMgSide] = useState<'ullae' | 'veliae'>('ullae');
  const [mgStake, setMgStake] = useState(50);
  const [mgDeck, setMgDeck] = useState<Card[]>([]);
  const [mgUllae, setMgUllae] = useState<Card[]>([]);
  const [mgVeliae, setMgVeliae] = useState<Card[]>([]);
  const [mgNextSide, setMgNextSide] = useState<'ullae' | 'veliae'>('ullae');
  const [mgDealing, setMgDealing] = useState(false);

  const clearTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  const dealNew = (overrideChokdiSubMode?: 'hide' | 'cut') => {
    clearTimer();
    setSummary(null);
    setSelectedCardId(null);
    setIsSlidingToPlay(false);
    setCurrentTrick([]);
    setPlayedHistory([]);
    setArrangeStyle(
      gameMode === 'marriage21' ? 'sequences' : gameMode === 'gulamchor' ? 'sets' : 'color',
    );
    onHoldRule(null);
    for (let i = 0; i < 3; i++) playCardDeal(customization.soundEnabled, i);

    if (gameMode === 'chokdi') {
      const players = seatCount >= 8 ? 8 : seatCount >= 6 ? 6 : 4;
      const deck = shuffleDeck(createChokdiDeck(players));
      const perSeat = deck.length / players;
      const activeMode = overrideChokdiSubMode ?? chokdiSubMode;
      const rivalHands = Array.from({length: players - 1}, (_, idx) =>
        sortHand(deck.slice((idx + 1) * perSeat, (idx + 2) * perSeat)),
      );
      setChokdiTotalTricks(perSeat);
      setChokdiTeamTricks([0, 0]);
      setChokdiSatyuBy(null);
      setChokdiHideOwnerSeat(null);
      setTricksWon(Array(players).fill(0));
      setTeamPoints([0, 0]);
      setTurnSeat(0);
      setChokdiHiddenCard(null);
      setHiddenTrumpRevealed(false);

      if (activeMode === 'hide') {
        setHands([deck.slice(0, 5), ...rivalHands]);
        setPendingSaatCards(deck.slice(5, perSeat));
        setPhase('setup');
        setBanner(
          `Chokdi (${players}P · Hide Mode): First 5 cards are face-down. Pick 1 blindly as Hidden Hukam!`,
        );
      } else {
        setHands([sortHand(deck.slice(0, perSeat)), ...rivalHands]);
        setPendingSaatCards([]);
        setTrumpSuit('spades');
        setPhase('play');
        setBanner(
          `Chokdi (${players}P · Cut Mode): ${perSeat} cards dealt · First void cut sets Hukam!`,
        );
      }
      return;
    }

    if (gameMode === 'saataath') {
      const deck = shuffleDeck(create30CardDeck());
      setHands([sortHand(deck.slice(0, 5)), sortHand(deck.slice(15, 30))]);
      setPendingSaatCards(deck.slice(5, 15));
      setTricksWon([0, 0]);
      setTeamPoints([0, 0]);
      setTurnSeat(0);
      setTrumpSuit('spades');
      setHiddenTrumpRevealed(true);
      setPhase('setup');
      setBanner('Saat-Aath (7-8): Inspect your opening 5 cards and choose Hukam (Trump) for 8 tricks.');
      return;
    }

    if (gameMode === 'twentyeight') {
      const deck = shuffleDeck(create32CardDeck());
      setHands([
        sortHand(deck.slice(0, 8)),
        sortHand(deck.slice(8, 16)),
        sortHand(deck.slice(16, 24)),
        sortHand(deck.slice(24, 32)),
      ]);
      setTricksWon([0, 0, 0, 0]);
      setTeamPoints([0, 0]);
      setTurnSeat(0);
      setTrumpSuit('spades');
      setHiddenTrumpRevealed(false);
      setBidTarget(18);
      setPhase('setup');
      setBanner('28 (Twenty-Eight): Pick your Bid (16–24) and set your Hidden Trump suit!');
      return;
    }

    if (gameMode === 'fiftysix') {
      const deck = shuffleDeck(create56DoubleDeck());
      const seats56 = seatCount >= 6 ? 6 : 4;
      const perSeat = 48 / seats56;
      const dealt = Array.from({length: seats56}, (_, idx) =>
        sortHand(deck.slice(idx * perSeat, (idx + 1) * perSeat)),
      );
      setHands(dealt);
      setTricksWon(Array(seats56).fill(0));
      setTeamPoints([0, 0]);
      setTurnSeat(0);
      setTrumpSuit('hearts');
      setHiddenTrumpRevealed(true);
      setBidTarget(30);
      setPhase('setup');
      setBanner(`56 (${seats56}P Teams): Set team Bid (28–42) & Hukam suit before leading.`);
      return;
    }

    if (gameMode === 'hazari') {
      const deck = shuffleDeck(createStandardDeck());
      const pGroups = autoArrangeHazari(deck.slice(0, 13));
      const bGroups = [
        autoArrangeHazari(deck.slice(13, 26)),
        autoArrangeHazari(deck.slice(26, 39)),
        autoArrangeHazari(deck.slice(39, 52)),
      ];
      setHazariGroups(pGroups);
      setHazariBotGroups(bGroups);
      setHazariPickedSlot(null);
      setHazariResults([]);
      setPhase('setup');
      setBanner('Hazari (1000 Pts): Swap any two cards across your 3+3+3+4 groups, then Reveal Showdown!');
      return;
    }

    if (gameMode === 'gulamchor') {
      const deck = shuffleDeck(
        createStandardDeck().filter((c) => !(c.suit === 'clubs' && c.rank === 'J')),
      );
      const count = Math.max(3, Math.min(6, seatCount));
      const rawHands: Card[][] = Array.from({length: count}, () => []);
      deck.forEach((c, idx) => rawHands[idx % count].push(c));
      const stripped = rawHands.map((h) => stripMatchingPairs(h));
      const initialOut = stripped
        .map((h, i) => (h.length === 0 ? i : -1))
        .filter((i) => i >= 0);
      const activeStart = Math.max(0, stripped.findIndex((h) => h.length > 0));
      setChorHands(stripped);
      setChorTurn(activeStart);
      setChorOutOrder(initialOut);
      setBanner(
        activeStart === 0
          ? 'Gulam Chor: Pairs auto-cleared! Tap a face-down card from your neighbor to draw.'
          : `${seatLabels[activeStart]} draws first from their neighbor...`,
      );
      return;
    }

    if (gameMode === 'marriage21') {
      const deck = shuffleDeck(createDoubleStandardDeck());
      setM21Hand(sortHand(deck.slice(0, 21)));
      setM21OppHand(sortHand(deck.slice(21, 42)));
      setM21Tiplu(deck[42]);
      setM21Discard([deck[43]]);
      setM21Deck(deck.slice(44));
      setM21Phase('draw');
      setBanner(
        `21-Card Marriage · Tiplu Cut: ${deck[42].rank}${SUIT_SYMBOL[deck[42].suit]}. Draw from Stock or Discard!`,
      );
      return;
    }

    // Mangatha
    const deck = shuffleDeck(createStandardDeck());
    setMgDeck(deck);
    setMgUllae([]);
    setMgVeliae([]);
    setMgNextSide('ullae');
    setMgDealing(false);
    setBanner('Mangatha: Choose your target Rank + Ullae (Inside) or Veliae (Outside), then Deal!');
  };

  useEffect(() => {
    dealNew();
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, resetSignal, seatCount]);

  // ── TRICK MODES (Saat-Aath, 28, 56) ACTIONS & LOOP ─────────────────
  const confirmTrickSetup = (chosenTrump: Suit) => {
    setTrumpSuit(chosenTrump);
    playTrumpChime(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
    if (gameMode === 'saataath') {
      const fullHand = arrangeHandByStyle([...hands[0], ...pendingSaatCards], arrangeStyle);
      setHands([fullHand, hands[1]]);
      setPendingSaatCards([]);
      setPhase('play');
      setBanner(`Hukam set to ${SUIT_LABEL[chosenTrump]}! Win 8 tricks to beat ${seatLabels[1]}.`);
      onCharacterReact?.('think', `Hukam ${SUIT_SYMBOL[chosenTrump]} locked!`, 'Game on!', 'think', 1);
      return;
    }
    if (gameMode === 'twentyeight') {
      setPhase('play');
      setHiddenTrumpRevealed(false);
      setBanner(
        `Bid ${bidTarget} pts · Hidden Trump locked face-down until someone cuts! Your lead.`,
      );
      onCharacterReact?.('think', `Secret ${SUIT_SYMBOL[chosenTrump]} set!`, 'Show us the trump!', 'think', 1);
      return;
    }
    setPhase('play');
    setBanner(
      `56 Bid ${bidTarget} pts · Hukam ${SUIT_LABEL[chosenTrump]} (${SUIT_SYMBOL[chosenTrump]}). Your lead!`,
    );
  };

  const claimChokdiSatyu = () => {
    if (gameMode !== 'chokdi' || chokdiSatyuBy !== 'player' || summary) return;
    clearTimer();
    setSummary({
      won: true,
      headline: 'Satyu Victory! (First 7 Straight)',
      detail: `You claimed Satyu after sweeping the first 7 tricks (${chokdiTeamTricks[0]}–${chokdiTeamTricks[1]} of ${chokdiTotalTricks}).`,
    });
    onCharacterReact?.('happy', 'Satyu claimed! 7 straight!', 'Clean opening sweep!', 'shock', 1);
    onMatchComplete(true, 'chokdi');
    setPhase('done');
  };

  const pickChokdiHiddenCard = (card: Card) => {
    if (gameMode !== 'chokdi' || phase !== 'setup') return;
    playTrumpChime(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
    const restOfFirst5 = (hands[0] ?? []).filter((c) => c.id !== card.id);
    const fullPlayHand = arrangeHandByStyle([...restOfFirst5, ...pendingSaatCards], arrangeStyle);
    setChokdiHiddenCard(card);
    setTrumpSuit(card.suit);
    setHiddenTrumpRevealed(false);
    setHands((prev) => prev.map((h, i) => (i === 0 ? fullPlayHand : h)));
    setPendingSaatCards([]);
    setPhase('play');
    setBanner(
      `Hukam hidden blindly face-down! No one knows the suit until revealed. ${
        hands.length >= 6 ? '2nd identical card wins. ' : ''
      }Your lead!`,
    );
    onCharacterReact?.('think', 'Hidden Hukam locked blindly!', 'Who cuts first?', 'think', 1);
  };

  const playTrickCard = (seat: number, card: Card) => {
    if (phase !== 'play' || summary || turnSeat !== seat || currentTrick.length >= hands.length) return;
    const leadSuit = currentTrick[0]?.card.suit ?? null;
    const isVoidCut = leadSuit !== null && card.suit !== leadSuit;
    let revealedNow = hiddenTrumpRevealed;
    let effectiveTrump: Suit = trumpSuit;
    let returnedHiddenCard: Card | null = null;

    if (gameMode === 'chokdi') {
      if (!hiddenTrumpRevealed && chokdiSubMode === 'cut' && isVoidCut) {
        effectiveTrump = card.suit;
        revealedNow = true;
        setTrumpSuit(card.suit);
        setHiddenTrumpRevealed(true);
        playTrumpChime(customization.soundEnabled);
        onCharacterReact?.(
          'shock',
          `Cut! ${SUIT_LABEL[card.suit]} ${SUIT_SYMBOL[card.suit]} is Hukam!`,
          `Hukam is ${SUIT_SYMBOL[card.suit]}!`,
          'happy',
          seat === 0 ? 1 : seat,
        );
      } else if (!hiddenTrumpRevealed && chokdiSubMode === 'hide' && isVoidCut) {
        // Gujarat Hide rule: do NOT force reveal on void — player can slough/empty another color onto partner's winning card.
        // Only the First Void player holds permission to reveal (via Reveal button for user, or tactical reveal for bot).
        if (chokdiHideOwnerSeat === null) {
          setChokdiHideOwnerSeat(seat);
        }
      }
    } else if (gameMode === 'twentyeight' && !hiddenTrumpRevealed && isVoidCut && card.suit === trumpSuit) {
      revealedNow = true;
      setHiddenTrumpRevealed(true);
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.(
        'shock',
        `Hidden Trump ${SUIT_SYMBOL[trumpSuit]} flipped!`,
        `Aha! ${SUIT_LABEL[trumpSuit]} is Trump!`,
        'happy',
        seat === 0 ? 1 : seat,
      );
    }

    const activeSeats = hands.length;
    const nextTrick = [...currentTrick, {seatIndex: seat, card}];
    const isTrickComplete = nextTrick.length >= activeSeats;
    let updatedHands = hands.map((h, i) => (i === seat ? h.filter((c) => c.id !== card.id) : h));
    if (
      gameMode === 'chokdi' &&
      chokdiSubMode === 'hide' &&
      !returnedHiddenCard &&
      !revealedNow &&
      chokdiHiddenCard &&
      isTrickComplete &&
      updatedHands[0].length === 0
    ) {
      // Return the hidden card into seat 0's hand right as trick 12/16 completes for the final trick
      returnedHiddenCard = chokdiHiddenCard;
      setHiddenTrumpRevealed(true);
      setChokdiHiddenCard(null);
      playTrumpChime(customization.soundEnabled);
    }
    if (returnedHiddenCard) {
      updatedHands = updatedHands.map((h, i) =>
        i === 0 ? sortHand([...h, returnedHiddenCard!]) : h,
      );
    }

    setHands(updatedHands);
    setCurrentTrick(nextTrick);
    setPlayedHistory((prev) => [...prev, card]);
    setSelectedCardId(null);
    playCardSnap(customization.soundEnabled);

    if (!isTrickComplete) {
      setTurnSeat((seat + 1) % activeSeats);
      return;
    }

    timerRef.current = window.setTimeout(() => {
      if (gameMode === 'chokdi') {
        const isDoubleDeck = activeSeats >= 6;
        const winner = resolveChokdiTrickWinner(
          nextTrick,
          revealedNow ? effectiveTrump : null,
          isDoubleDeck,
        );
        const winSeat = winner?.seatIndex ?? 0;
        const nextTricks = tricksWon.map((t, i) => (i === winSeat ? t + 1 : t));
        const playerTeam = winSeat % 2 === 0;
        const nextTeamTricks: [number, number] = [
          chokdiTeamTricks[0] + (playerTeam ? 1 : 0),
          chokdiTeamTricks[1] + (!playerTeam ? 1 : 0),
        ];
        setTricksWon(nextTricks);
        setChokdiTeamTricks(nextTeamTricks);
        setCurrentTrick([]);

        const totalPlayed = nextTricks.reduce((a, b) => a + b, 0);
        const targetNeeded = Math.ceil(chokdiTotalTricks / 2);

        let nextSatyuBy = chokdiSatyuBy;
        if (totalPlayed === 7) {
          if (nextTeamTricks[0] === 7 && nextTeamTricks[1] === 0) {
            nextSatyuBy = 'player';
            setChokdiSatyuBy('player');
            playTrumpChime(customization.soundEnabled);
          } else if (nextTeamTricks[1] === 7 && nextTeamTricks[0] === 0) {
            nextSatyuBy = 'rival';
            setChokdiSatyuBy('rival');
          }
        }

        if (totalPlayed >= chokdiTotalTricks) {
          const playerBaavanyu = nextTeamTricks[0] === chokdiTotalTricks;
          const rivalBaavanyu = nextTeamTricks[1] === chokdiTotalTricks;
          const won = playerBaavanyu
            ? true
            : rivalBaavanyu
              ? false
              : nextSatyuBy === 'player'
                ? true
                : nextSatyuBy === 'rival'
                  ? false
                  : nextTeamTricks[0] > nextTeamTricks[1];

          const headline = playerBaavanyu
            ? `Baavanyu! (${chokdiTotalTricks}–0 All-Tricks Sweep)`
            : rivalBaavanyu
              ? `Rival Baavanyu (0–${chokdiTotalTricks} Sweep)`
              : nextSatyuBy === 'player'
                ? 'Satyu Victory! (First 7 Straight)'
                : nextSatyuBy === 'rival'
                  ? 'Rival Satyu (First 7 Straight)'
                  : won
                    ? `Chokdi Victory (${nextTeamTricks[0]} Tricks)!`
                    : 'Rival Team Took Majority';

          const detail = playerBaavanyu
            ? `Baavanyu! Your team swept every single trick (${nextTeamTricks[0]}–0 of ${chokdiTotalTricks}).`
            : rivalBaavanyu
              ? `Rival team swept all ${chokdiTotalTricks} tricks for Baavanyu!`
              : nextSatyuBy === 'player'
                ? `Satyu achieved with the first 7 consecutive tricks (Final ${nextTeamTricks[0]}–${nextTeamTricks[1]} of ${chokdiTotalTricks}).`
                : nextSatyuBy === 'rival'
                  ? `Rival team locked Satyu in the first 7 tricks (Final ${nextTeamTricks[0]}–${nextTeamTricks[1]} of ${chokdiTotalTricks}).`
                  : `Final Tricks: Your Team ${nextTeamTricks[0]} · Rivals ${nextTeamTricks[1]} (Target ${targetNeeded} of ${chokdiTotalTricks}).`;

          if (playerBaavanyu) {
            onCharacterReact?.('happy', 'Baavanyu! All tricks swept!', 'Unbelievable sweep!', 'shock', 1);
          } else if (rivalBaavanyu) {
            onCharacterReact?.('shock', 'Swept for Baavanyu!', 'Every single trick!', 'happy', winSeat);
          }

          setSummary({won, headline, detail});
          onMatchComplete(won, 'chokdi');
          setPhase('done');
          return;
        }

        if (totalPlayed === 7 && nextSatyuBy === 'player') {
          onCharacterReact?.('happy', 'Satyu! First 7 tricks!', '7–0! Going for Baavanyu?', 'shock', 1);
          setBanner('Satyu (7–0)! Claim Satyu now or sweep all remaining tricks for Baavanyu!');
        } else if (totalPlayed === 7 && nextSatyuBy === 'rival') {
          onCharacterReact?.('shock', 'Rival Satyu (0–7)!', 'Chasing Baavanyu!', 'happy', winSeat);
          setBanner('Rivals hit Satyu (0–7)! Win a trick to stop their Baavanyu sweep!');
        } else {
          if (playerTeam) {
            onCharacterReact?.('happy', 'Trick won!', 'Good hand!', 'shock', 1);
          } else {
            onCharacterReact?.('shock', 'Rival team took trick!', 'Got it!', 'happy', winSeat);
          }
          setBanner(
            `${winSeat === 0 ? 'You' : seatLabels[winSeat]} won the trick (${nextTeamTricks[0]}–${nextTeamTricks[1]}).`,
          );
        }

        setTurnSeat(winSeat);
        return;
      }

      const winner = resolveHighPointTrickWinner(
        nextTrick,
        revealedNow ? trumpSuit : null,
      );
      const winSeat = winner?.seatIndex ?? 0;
      const nextTricks = tricksWon.map((t, i) => (i === winSeat ? t + 1 : t));
      const trickPts = nextTrick.reduce((s, p) => s + twentyNineCardPoints(p.card), 0);
      const playerTeam = winSeat % 2 === 0;
      const nextPts: [number, number] = [
        teamPoints[0] + (playerTeam ? trickPts : 0),
        teamPoints[1] + (!playerTeam ? trickPts : 0),
      ];
      setTricksWon(nextTricks);
      setTeamPoints(nextPts);
      setCurrentTrick([]);

      if (playerTeam) {
        onCharacterReact?.('happy', 'Nice trick!', 'Strong capture!', 'shock', 1);
      } else {
        onCharacterReact?.('shock', 'Lost that trick!', 'Our points!', 'happy', winSeat);
      }

      const totalPlayed = nextTricks.reduce((a, b) => a + b, 0);
      const maxTricks = gameMode === 'saataath' ? 15 : 8;
      if (totalPlayed >= maxTricks) {
        if (gameMode === 'saataath') {
          const won = nextTricks[0] >= 8;
          setSummary({
            won,
            headline: won ? 'Saat-Aath Victory (8+ Tricks)!' : 'Rival Hit 7+ Tricks',
            detail: `Final Tricks: You ${nextTricks[0]} · ${seatLabels[1]} ${nextTricks[1]} (Target 8).`,
          });
          onMatchComplete(won, 'saataath');
        } else {
          const won = nextPts[0] >= bidTarget;
          const labelMode = gameMode === 'fiftysix' ? '56' : '28';
          setSummary({
            won,
            headline: won ? `${labelMode} Contract Made!` : `${labelMode} Contract Short`,
            detail: `Your Team: ${nextPts[0]} pts (Bid ${bidTarget}) · Rivals: ${nextPts[1]} pts.`,
          });
          onMatchComplete(won, gameMode);
        }
        setPhase('done');
        return;
      }

      setTurnSeat(winSeat);
      setBanner(
        `${winSeat === 0 ? 'Your' : seatLabels[winSeat]} won the trick (+${trickPts} pts).`,
      );
    }, 1650);
  };

  useEffect(() => {
    if (
      (gameMode !== 'saataath' &&
        gameMode !== 'twentyeight' &&
        gameMode !== 'fiftysix' &&
        gameMode !== 'chokdi') ||
      phase !== 'play' ||
      summary ||
      turnSeat === 0 ||
      currentTrick.length >= hands.length
    ) {
      return;
    }
    timerRef.current = window.setTimeout(() => {
      const botHand = hands[turnSeat] ?? [];
      if (botHand.length === 0) return;
      const botLeadSuit = currentTrick[0]?.card.suit ?? null;
      const isBotVoid = Boolean(botLeadSuit) && !botHand.some((c) => c.suit === botLeadSuit);
      let nextHideOwner = chokdiHideOwnerSeat;
      if (
        gameMode === 'chokdi' &&
        chokdiSubMode === 'hide' &&
        !hiddenTrumpRevealed &&
        isBotVoid &&
        nextHideOwner === null
      ) {
        nextHideOwner = turnSeat;
        setChokdiHideOwnerSeat(turnSeat);
      }

      let useTrumpForBot = hiddenTrumpRevealed ? trumpSuit : botLeadSuit ?? 'spades';
      if (
        gameMode === 'chokdi' &&
        chokdiSubMode === 'hide' &&
        !hiddenTrumpRevealed &&
        isBotVoid &&
        nextHideOwner === turnSeat &&
        chokdiHiddenCard
      ) {
        const curWin = resolveChokdiTrickWinner(currentTrick, null, hands.length >= 6);
        const partnerWinning = Boolean(curWin && curWin.seatIndex % 2 === turnSeat % 2);
        // If partner isn't winning & few tricks left, bot with First-Void permission reveals Hukam; otherwise keeps it hidden and empties another suit!
        if (!partnerWinning && botHand.length <= 7) {
          setHiddenTrumpRevealed(true);
          setChokdiHiddenCard(null);
          setHands((prev) =>
            prev.map((h, i) => (i === 0 ? sortHand([...h, chokdiHiddenCard]) : h)),
          );
          useTrumpForBot = chokdiHiddenCard.suit;
          playTrumpChime(customization.soundEnabled);
          onCharacterReact?.(
            'shock',
            `Hidden Hukam ${chokdiHiddenCard.rank}${SUIT_SYMBOL[chokdiHiddenCard.suit]} flipped!`,
            `Hukam is ${SUIT_LABEL[chokdiHiddenCard.suit]}!`,
            'happy',
            turnSeat,
          );
        }
      }

      const decision = chooseWhistBotCard(
        botHand,
        currentTrick,
        useTrumpForBot,
        playedHistory,
        difficulty,
      );
      playTrickCard(turnSeat, decision.card);
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, phase, turnSeat, currentTrick.length, summary]);

  // ── HAZARI SWAP & SHOWDOWN ─────────────────────────────────────────
  const handleHazariTapCard = (groupIdx: number, cardId: string) => {
    if (phase !== 'setup') return;
    if (!hazariPickedSlot) {
      setHazariPickedSlot({groupIdx, cardId});
      triggerHaptic('tap', customization.hapticsEnabled);
      return;
    }
    if (hazariPickedSlot.groupIdx === groupIdx && hazariPickedSlot.cardId === cardId) {
      setHazariPickedSlot(null);
      return;
    }
    const next: [Card[], Card[], Card[], Card[]] = [
      [...hazariGroups[0]],
      [...hazariGroups[1]],
      [...hazariGroups[2]],
      [...hazariGroups[3]],
    ];
    const idxA = next[hazariPickedSlot.groupIdx].findIndex((c) => c.id === hazariPickedSlot.cardId);
    const idxB = next[groupIdx].findIndex((c) => c.id === cardId);
    if (idxA >= 0 && idxB >= 0) {
      const tmp = next[hazariPickedSlot.groupIdx][idxA];
      next[hazariPickedSlot.groupIdx][idxA] = next[groupIdx][idxB];
      next[groupIdx][idxB] = tmp;
      setHazariGroups(next);
      playCardSnap(customization.soundEnabled);
    }
    setHazariPickedSlot(null);
  };

  const revealHazariShowdown = () => {
    const rounds = [0, 1, 2, 3].map((rIdx) => {
      const pEval = evaluateHazariGroup(hazariGroups[rIdx]);
      const rivals = hazariBotGroups.map((bg, bIdx) => ({
        name: seatLabels[bIdx + 1] ?? `Seat ${bIdx + 2}`,
        ev: evaluateHazariGroup(bg[rIdx]),
      }));
      rivals.sort((a, b) => b.ev.score - a.ev.score);
      const topRival = rivals[0];
      const wonRound = pEval.score >= topRival.ev.score;
      const ptsWon =
        pEval.points + rivals.reduce((s, r) => s + r.ev.points, 0);
      return {
        round: rIdx + 1,
        playerLabel: pEval.label,
        bestRivalName: topRival.name,
        bestRivalLabel: topRival.ev.label,
        wonRound,
        ptsWon: wonRound ? ptsWon : 0,
      };
    });
    setHazariResults(rounds);
    setPhase('done');
    const totalPlayerPts = rounds.reduce((s, r) => s + r.ptsWon, 0);
    const wonMatch = rounds.filter((r) => r.wonRound).length >= 2 || totalPlayerPts >= 180;
    onCharacterReact?.(
      wonMatch ? 'happy' : 'shock',
      wonMatch ? `Scored ${totalPlayerPts} Hazari pts!` : `Scored ${totalPlayerPts} pts`,
      wonMatch ? 'What a hand!' : 'Got you!',
      wonMatch ? 'shock' : 'happy',
      1,
    );
    setSummary({
      won: wonMatch,
      headline: wonMatch ? `Hazari Victory · +${totalPlayerPts} Pts!` : `Hazari Complete · ${totalPlayerPts} Pts`,
      detail: `Won ${rounds.filter((r) => r.wonRound).length}/4 sub-hands toward 1,000 points.`,
    });
    onMatchComplete(wonMatch, 'hazari');
  };

  // ── GULAM CHOR DRAW & TURN LOOP ────────────────────────────────────
  const findNextNonEmptySeat = (fromSeat: number, list: Card[][]): number => {
    for (let step = 1; step <= list.length; step++) {
      const candidate = (fromSeat + step) % list.length;
      if ((list[candidate]?.length ?? 0) > 0) return candidate;
    }
    return 0;
  };

  const findPrevNonEmptySeat = (forSeat: number, list: Card[][]): number => {
    for (let step = 1; step <= list.length; step++) {
      const candidate = (forSeat - step + list.length) % list.length;
      if (candidate !== forSeat && (list[candidate]?.length ?? 0) > 0) return candidate;
    }
    return -1;
  };

  const finishGulamChorSummary = (loserSeat: number, outOrder: number[]) => {
    const lost = loserSeat === 0;
    const playerPlace = outOrder.includes(0) ? outOrder.indexOf(0) + 1 : outOrder.length + 1;
    if (!lost) playTrumpChime(customization.soundEnabled);
    setSummary({
      won: !lost,
      headline: lost
        ? 'Caught as Gulam Chor (♠J)!'
        : `Escaped Safely (#${playerPlace}) · ${seatLabels[loserSeat]} is Gulam Chor!`,
      detail: lost
        ? 'You were the last seat holding the lone ♠J!'
        : `Safe #${playerPlace}! ${seatLabels[loserSeat]} was left holding the lone ♠J thief.`,
    });
    onMatchComplete(!lost, 'gulamchor');
  };

  const fastForwardGulamChor = () => {
    if (gameMode !== 'gulamchor' || summary) return;
    clearTimer();
    const active = chorHands
      .map((h, seat) => ({seat, h}))
      .filter((x) => x.h.length > 0);
    const holder =
      active.find((x) => x.h.some((c) => c.suit === 'spades' && c.rank === 'J'))?.seat ??
      active[0]?.seat ??
      1;
    const others = active.map((x) => x.seat).filter((s) => s !== holder);
    finishGulamChorSummary(holder, [...chorOutOrder, ...others]);
  };

  const executeGulamChorDraw = (drawerSeat: number, cardIndexInDonor: number) => {
    const donorSeat = findPrevNonEmptySeat(drawerSeat, chorHands);
    if (donorSeat < 0) return;
    const donorHand = chorHands[donorSeat];
    const picked = donorHand[cardIndexInDonor % donorHand.length];
    if (!picked) return;

    const updatedDonor = donorHand.filter((c) => c.id !== picked.id);
    const drawerMerged = stripMatchingPairs([...chorHands[drawerSeat], picked]);
    const nextHands = chorHands.map((h, i) =>
      i === donorSeat ? updatedDonor : i === drawerSeat ? drawerMerged : h,
    );
    setChorHands(nextHands);
    playCardSnap(customization.soundEnabled);

    let nextOutOrder = [...chorOutOrder];
    if (nextHands[donorSeat].length === 0 && !nextOutOrder.includes(donorSeat)) {
      nextOutOrder.push(donorSeat);
    }
    if (nextHands[drawerSeat].length === 0 && !nextOutOrder.includes(drawerSeat)) {
      nextOutOrder.push(drawerSeat);
    }
    if (nextOutOrder.length !== chorOutOrder.length) {
      setChorOutOrder(nextOutOrder);
    }

    const isChorCard = picked.suit === 'spades' && picked.rank === 'J';
    if (isChorCard) {
      if (drawerSeat === 0) {
        onCharacterReact?.('shock', 'Oh no! Pulled ♠J Chor!', 'Hahaha! Keep him!', 'happy', donorSeat);
      } else {
        onCharacterReact?.(
          donorSeat === 0 ? 'happy' : 'idle',
          donorSeat === 0 ? 'Whew! Passed the Chor!' : 'Someone grabbed ♠J!',
          'Yikes! Got the Chor!',
          'shock',
          drawerSeat,
        );
      }
    }

    const activeIndices = nextHands
      .map((h, idx) => (h.length > 0 ? idx : -1))
      .filter((idx) => idx >= 0);

    if (activeIndices.length <= 1) {
      const loserSeat = activeIndices[0] ?? donorSeat;
      finishGulamChorSummary(loserSeat, nextOutOrder);
      return;
    }

    const nextTurn = findNextNonEmptySeat(drawerSeat, nextHands);
    setChorTurn(nextTurn);
    if (nextHands[0].length === 0) {
      setBanner(
        `You cleared all pairs (#${nextOutOrder.indexOf(0) + 1} Safe)! Watching remaining seats...`,
      );
    } else {
      setBanner(
        nextTurn === 0
          ? `Your turn: tap any card from ${seatLabels[findPrevNonEmptySeat(0, nextHands)]}!`
          : `${seatLabels[nextTurn]} is picking a card...`,
      );
    }
  };

  useEffect(() => {
    if (gameMode !== 'gulamchor' || summary) return;
    if (chorTurn === 0 && (chorHands[0]?.length ?? 0) > 0) return;
    timerRef.current = window.setTimeout(() => {
      if ((chorHands[chorTurn]?.length ?? 0) === 0) {
        setChorTurn(findNextNonEmptySeat(chorTurn, chorHands));
        return;
      }
      const donor = findPrevNonEmptySeat(chorTurn, chorHands);
      if (donor < 0) return;
      const len = chorHands[donor]?.length ?? 1;
      executeGulamChorDraw(chorTurn, Math.floor(Math.random() * len));
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, chorTurn, summary, chorHands.map((h) => h.length).join(',')]);

  // ── 21-CARD MARRIAGE DRAW / DISCARD ────────────────────────────────
  const m21Analysis = gameMode === 'marriage21' ? analyzeMarriage21Hand(m21Hand, m21Tiplu) : null;

  const drawM21 = (source: 'stock' | 'discard') => {
    if (m21Phase !== 'draw' || summary) return;
    if (source === 'stock') {
      if (m21Deck.length === 0) {
        const oppAn = analyzeMarriage21Hand(m21OppHand, m21Tiplu);
        const myWon = (m21Analysis?.maalPoints ?? 0) >= oppAn.maalPoints;
        const rows: ShowdownHandEntry[] = [
          {
            name: seatLabels[0] ?? playerName,
            cards: sortHand(m21Hand),
            scoreLabel: `${m21Analysis?.maalPoints ?? 0} Maal · ${m21Analysis?.meldCount ?? 0} Melds`,
            isWinner: myWon,
            subtitle: `Pure/Tun ${(m21Analysis?.pureSequences.length ?? 0) + (m21Analysis?.tunnella.length ?? 0)}`,
          },
          {
            name: seatLabels[1] ?? 'Opponent',
            cards: sortHand(m21OppHand),
            scoreLabel: `${oppAn.maalPoints} Maal · ${oppAn.meldCount} Melds`,
            isWinner: !myWon,
            subtitle: `Pure/Tun ${oppAn.pureSequences.length + oppAn.tunnella.length}`,
          },
        ].sort((a, b) => Number(Boolean(b.isWinner)) - Number(Boolean(a.isWinner)));
        setSummary({
          won: myWon,
          headline: 'Stock Exhausted!',
          detail: `Your Maal Pts: ${m21Analysis?.maalPoints ?? 0} · Melds: ${m21Analysis?.meldCount ?? 0}.`,
          showdownHands: rows,
        });
        onMatchComplete(myWon, 'marriage21');
        return;
      }
      const drawn = m21Deck[0];
      setM21Deck(m21Deck.slice(1));
      setM21Hand(arrangeHandByStyle([...m21Hand, drawn], arrangeStyle));
      playCardDeal(customization.soundEnabled, 0);
    } else if (m21Discard.length > 0) {
      const top = m21Discard[m21Discard.length - 1];
      setM21Discard(m21Discard.slice(0, -1));
      setM21Hand(arrangeHandByStyle([...m21Hand, top], arrangeStyle));
      playCardSnap(customization.soundEnabled);
    }
    setM21Phase('discard');
    setBanner('Now tap or slide up 1 unwanted card to discard.');
  };

  const discardM21 = (card: Card) => {
    if (m21Phase !== 'discard' || summary) return;
    const nextHand = m21Hand.filter((c) => c.id !== card.id);
    setM21Hand(nextHand);
    setM21Discard((prev) => [...prev, card]);
    playCardSnap(customization.soundEnabled);
    const nextAn = analyzeMarriage21Hand(nextHand, m21Tiplu);
    if (nextAn.canDeclare) {
      onCharacterReact?.('happy', 'Marriage Ready! Declare!', 'Uh oh, ready!', 'shock', 1);
    }
    setM21Phase('bot');
    setBanner(`${seatLabels[1]} is drawing & sorting 21 cards...`);
    timerRef.current = window.setTimeout(() => {
      if (m21Deck.length === 0) {
        setM21Phase('draw');
        return;
      }
      const oppDrawn = m21Deck[0];
      const oppRest = m21Deck.slice(1);
      const merged = [...m21OppHand, oppDrawn];
      const throwCard = merged[Math.floor(Math.random() * merged.length)];
      setM21Deck(oppRest);
      setM21OppHand(sortHand(merged.filter((c) => c.id !== throwCard.id)));
      setM21Discard((prev) => [...prev, throwCard]);
      setM21Phase('draw');
      setBanner(`${seatLabels[1]} discarded ${throwCard.rank}${SUIT_SYMBOL[throwCard.suit]}. Draw next!`);
    }, 1150);
  };

  // ── MANGATHA DEALING ───────────────────────────────────────────────
  const flipMangathaNext = () => {
    if (mgDealing || summary || mgDeck.length === 0) return;
    const card = mgDeck[0];
    const rest = mgDeck.slice(1);
    const side = mgNextSide;
    setMgDeck(rest);
    if (side === 'ullae') setMgUllae((prev) => [...prev, card]);
    else setMgVeliae((prev) => [...prev, card]);
    setMgNextSide(side === 'ullae' ? 'veliae' : 'ullae');
    playCardSnap(customization.soundEnabled);

    if (card.rank === mgRank) {
      const won = side === mgSide;
      onCharacterReact?.(
        won ? 'happy' : 'shock',
        won ? `${mgRank} hit ${side.toUpperCase()}! Won!` : `${mgRank} landed ${side}!`,
        won ? 'Lucky cut!' : 'Table takes it!',
        won ? 'shock' : 'happy',
        1,
      );
      setSummary({
        won,
        headline: won ? `Mangatha Hit on ${side.toUpperCase()}!` : `Landed on ${side.toUpperCase()}`,
        detail: `${card.rank}${SUIT_SYMBOL[card.suit]} matched your ${mgRank} target (${won ? `+${mgStake}` : `-${mgStake}`} chips).`,
      });
      onMatchComplete(won, 'mangatha', won ? mgStake : -mgStake);
    } else if (rest.length === 0) {
      setSummary({
        won: false,
        headline: 'Deck Finished',
        detail: `No ${mgRank} match appeared before deck ended.`,
      });
      onMatchComplete(false, 'mangatha', 0);
    }
  };

  const leadSuit = currentTrick[0]?.card.suit ?? null;
  const legalIds = new Set(
    hands[0] ? getLegalWhistCards(hands[0], leadSuit).map((c) => c.id) : [],
  );

  return (
    <div className="space-y-4">
      {/* Mode Status Strip */}
      <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-white/10 text-xs">
        <span className="text-white/90 font-medium">{banner}</span>
        {(gameMode === 'saataath' || gameMode === 'twentyeight' || gameMode === 'fiftysix') && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            {gameMode === 'saataath'
              ? `Hukam: ${SUIT_SYMBOL[trumpSuit]} · Tricks ${tricksWon[0] ?? 0} / 8`
              : `${hiddenTrumpRevealed ? `Trump: ${SUIT_SYMBOL[trumpSuit]}` : 'Trump: Hidden'} · Team ${teamPoints[0]} / ${bidTarget} pts`}
          </span>
        )}
        {gameMode === 'chokdi' && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            {hiddenTrumpRevealed ? `Hukam: ${SUIT_SYMBOL[trumpSuit]}` : chokdiSubMode === 'hide' ? 'Hukam: Hidden' : 'Hukam: Uncut'} · Team{' '}
            {chokdiTeamTricks[0]} / {Math.ceil(chokdiTotalTricks / 2)} Tricks
            {chokdiSatyuBy === 'player'
              ? ' · Satyu 7–0'
              : chokdiSatyuBy === 'rival'
                ? ' · Rival Satyu 0–7'
                : ''}
          </span>
        )}
        {gameMode === 'marriage21' && m21Analysis && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Tiplu: {m21Tiplu.rank}
            {SUIT_SYMBOL[m21Tiplu.suit]} · Maal: {m21Analysis.maalPoints} pts · Seq:{' '}
            {m21Analysis.pureSequences.length + m21Analysis.tunnella.length}
          </span>
        )}
        {gameMode === 'mangatha' && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Chips: {chips} · Pick: {mgRank} on {mgSide.toUpperCase()}
          </span>
        )}
      </div>

      {/* ─── CHOKDI (4 / 6 / 8P · HIDE OR CUT · PURE TRICKS) ─────────────── */}
      {gameMode === 'chokdi' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="inline-flex p-0.5 bg-black/35 rounded-lg border border-white/15">
              {(
                [
                  {id: 'hide', label: 'Hide (First 5)'},
                  {id: 'cut', label: 'Cut (Katte)'},
                ] as const
              ).map((opt) => (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => {
                    if (chokdiSubMode !== opt.id) {
                      setChokdiSubMode(opt.id);
                      dealNew(opt.id);
                    }
                  }}
                  className={`px-3 py-1.5 text-xs font-bold rounded-md whitespace-nowrap shrink-0 cursor-pointer ${
                    chokdiSubMode === opt.id
                      ? 'bg-[#EED27E] text-[#1A1306]'
                      : 'text-white/75 hover:text-white'
                  }`}
                >
                  {opt.label}
                </button>
              ))}
            </div>
            <div className="flex flex-wrap items-center gap-2">
              {phase === 'play' && chokdiSatyuBy === 'player' && !summary && (
                <button
                  type="button"
                  onClick={claimChokdiSatyu}
                  className="px-3 py-1.5 rounded-xl bg-amber-400 hover:bg-amber-300 text-[#1A1306] text-xs font-bold whitespace-nowrap shrink-0 cursor-pointer shadow"
                >
                  Claim Satyu (7–0)
                </button>
              )}
              <div className="text-xs text-emerald-100/80 tabular-nums">
                {hands.length >= 6
                  ? `${hands.length}P · 2-Deck (${chokdiTotalTricks} cards each · 2nd identical big)`
                  : '4P · 1-Deck (13 tricks · 7–0 Satyu · 13–0 Baavanyu)'}
              </div>
            </div>
          </div>

          {phase === 'setup' ? (
            <div className="p-4 rounded-2xl bg-black/30 border border-[#EED27E]/35 space-y-3 text-center">
              <div className="text-xs font-semibold text-[#F3D785]">
                Your first 5 cards are face-down. Tap any 1 card blindly to hide it as Hukam — no one
                (not even you!) knows what card is hiding until it is revealed.
              </div>
              <div className="flex flex-wrap gap-2 justify-center pt-1">
                {(hands[0] ?? []).map((c, idx) => (
                  <PlayingCard
                    key={`${c.id}-${idx}`}
                    card={c}
                    faceDown
                    cardBack={customization.cardBack}
                    cardFace={customization.cardFace}
                    playable
                    dealIndex={idx}
                    size="md"
                    onClick={() => pickChokdiHiddenCard(c)}
                  />
                ))}
              </div>
            </div>
          ) : (
            <>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-center text-xs">
                {seatLabels.slice(1, hands.length).map((name, idx) => {
                  const seat = idx + 1;
                  const sameTeam = seat % 2 === 0;
                  return (
                    <div
                      key={`${name}-${seat}`}
                      className={`p-2 rounded-xl border ${
                        turnSeat === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                      }`}
                    >
                      <div className="font-semibold truncate">
                        {name} {sameTeam ? '(Partner)' : '(Rival)'}
                      </div>
                      <div className="text-white/75 tabular-nums">
                        {hands[seat]?.length ?? 0} cards · {tricksWon[seat] ?? 0} tricks
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="py-5 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-col items-center justify-center gap-3 min-h-[150px] relative">
                {chokdiSubMode === 'hide' &&
                  !hiddenTrumpRevealed &&
                  chokdiHiddenCard &&
                  turnSeat === 0 &&
                  Boolean(leadSuit) &&
                  !(hands[0] ?? []).some((c) => c.suit === leadSuit) && (
                    <div className="flex flex-col items-center gap-1">
                      {chokdiHideOwnerSeat === null || chokdiHideOwnerSeat === 0 ? (
                        <>
                          <button
                            type="button"
                            onClick={() => {
                              const revealed = chokdiHiddenCard;
                              setChokdiHideOwnerSeat(0);
                              setHiddenTrumpRevealed(true);
                              setChokdiHiddenCard(null);
                              setHands((prev) =>
                                prev.map((h, i) => (i === 0 ? sortHand([...h, revealed]) : h)),
                              );
                              playTrumpChime(customization.soundEnabled);
                              setBanner(
                                `Hidden Hukam revealed: ${SUIT_LABEL[revealed.suit]} ${SUIT_SYMBOL[revealed.suit]}!`,
                              );
                              onCharacterReact?.('happy', 'Hukam open!', 'Watch that trump!');
                            }}
                            className="px-4 py-1.5 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0"
                          >
                            <Eye className="w-3.5 h-3.5" />
                            Reveal Hidden Hukam
                          </button>
                          <span className="text-[11px] text-emerald-100/80 text-center">
                            First-Void Right: Reveal Hukam now, or discard another color onto partner &amp; keep hidden!
                          </span>
                        </>
                      ) : (
                        <span className="text-[11px] text-amber-200/90 text-center">
                          Reveal Right belongs to {seatLabels[chokdiHideOwnerSeat]} (First Void) — discard any card to keep playing.
                        </span>
                      )}
                    </div>
                  )}

                <div className="flex flex-wrap items-center justify-center gap-3">
                  {chokdiSubMode === 'hide' && !hiddenTrumpRevealed && chokdiHiddenCard && (
                    <div className="flex flex-col items-center gap-1 pr-3 mr-2 border-r border-white/15">
                      <PlayingCard
                        card={chokdiHiddenCard}
                        faceDown
                        cardBack={customization.cardBack}
                        size="sm"
                      />
                      <span className="text-[10px] text-[#F3D785] font-semibold">Hidden Hukam</span>
                    </div>
                  )}

                  {currentTrick.length === 0 ? (
                    <p className="text-xs text-white/65">
                      {turnSeat === 0
                        ? `${playerName}'s lead · Tap or slide up a card (${chokdiTeamTricks[0]}–${chokdiTeamTricks[1]} tricks).`
                        : `Waiting for ${seatLabels[turnSeat] ?? 'Seat'}...`}
                    </p>
                  ) : (
                    (() => {
                      const trickCompleted = currentTrick.length >= hands.length;
                      const previewWinner = trickCompleted
                        ? resolveChokdiTrickWinner(
                            currentTrick,
                            hiddenTrumpRevealed ? trumpSuit : null,
                            hands.length >= 6,
                          )
                        : null;
                      const previewWinnerSeat = previewWinner?.seatIndex ?? null;
                      return currentTrick.map((play, idx) => {
                        const isLatest = idx === currentTrick.length - 1;
                        const isWinner = previewWinnerSeat === play.seatIndex;
                        const compassMotion =
                          play.seatIndex === 0
                            ? 'translate-y-2 -rotate-2'
                            : play.seatIndex === 1
                              ? '-translate-x-1 -rotate-5'
                              : play.seatIndex === 2
                                ? '-translate-y-2 rotate-2'
                                : 'translate-x-1 rotate-5';
                        return (
                          <div
                            key={`${play.card.id}-${idx}`}
                            className={`flex flex-col items-center gap-1 transition-transform ${compassMotion}`}
                          >
                            <PlayingCard
                              card={play.card}
                              cardBack={customization.cardBack}
                              cardFace={customization.cardFace}
                              largeIndex={customization.largeIndex}
                              roundedCorners={customization.roundedCorners}
                              size="md"
                              entryDirection={getSeatEntryDirection(play.seatIndex, hands.length)}
                              isLatestPlay={trickCompleted ? isWinner : isLatest}
                            />
                            <span
                              className={`text-[11px] font-semibold ${
                                isWinner || (!trickCompleted && isLatest)
                                  ? 'text-[#F3D785]'
                                  : 'text-white/85'
                              }`}
                            >
                              {seatLabels[play.seatIndex]}
                              {isWinner ? ' · Wins' : !trickCompleted && isLatest ? ' · Latest' : ''}
                            </span>
                          </div>
                        );
                      });
                    })()
                  )}
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 text-xs pt-1">
                <span className="font-semibold">
                  {playerName} {turnSeat === 0 ? '· Your Turn' : ''}
                </span>
                <ArrangeHandBar
                  styles={['color', 'rank']}
                  activeStyle={arrangeStyle}
                  onArrange={(style) => {
                    setArrangeStyle(style);
                    setHands((prev) =>
                      prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                    );
                    playCardSnap(customization.soundEnabled);
                    triggerHaptic('tap', customization.hapticsEnabled);
                  }}
                />
              </div>

              <div className="flex items-center -space-x-2 sm:-space-x-1.5 overflow-x-auto pb-2 pt-2 px-2">
                {(hands[0] ?? []).map((card, idx) => {
                  const canPlay =
                    turnSeat === 0 && !summary && currentTrick.length < hands.length && legalIds.has(card.id);
                  return (
                    <PlayingCard
                      key={`${card.id}-${idx}`}
                      card={card}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      roundedCorners={customization.roundedCorners}
                      playable={canPlay}
                      dimmed={turnSeat === 0 && !legalIds.has(card.id)}
                      selected={selectedCardId === card.id}
                      dealIndex={idx % 12}
                      onDragStateChange={setIsSlidingToPlay}
                      onClick={() => {
                        if (!canPlay) return;
                        if (easyConfirmMode === 'confirm' && selectedCardId !== card.id) {
                          setSelectedCardId(card.id);
                          return;
                        }
                        playTrickCard(0, card);
                      }}
                      onSwipeUp={() => canPlay && playTrickCard(0, card)}
                      onLongPress={() =>
                        onHoldRule(
                          describeCardInGame(
                            card,
                            'chokdi',
                            hiddenTrumpRevealed ? trumpSuit : null,
                            leadSuit ?? trumpSuit,
                            legalIds.has(card.id),
                          ),
                        )
                      }
                    />
                  );
                })}
              </div>
              {isSlidingToPlay && (
                <p className="text-center text-xs text-[#F3D785]">Release to play card</p>
              )}
            </>
          )}
        </div>
      )}

      {/* ─── 1. TRICK MODES: SAAT-AATH, 28, 56 ──────────────────────────── */}
      {(gameMode === 'saataath' || gameMode === 'twentyeight' || gameMode === 'fiftysix') && (
        <div className="space-y-4">
          {phase === 'setup' ? (
            <div className="p-4 rounded-2xl bg-black/30 border border-[#EED27E]/35 space-y-4">
              {gameMode !== 'saataath' && (
                <div className="space-y-1.5">
                  <div className="text-xs font-semibold text-[#F3D785]">
                    Choose Team Point Bid ({gameMode === 'fiftysix' ? '28–42' : '16–24'} pts)
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    {(gameMode === 'fiftysix' ? [28, 30, 34, 38, 42] : [16, 18, 20, 22, 24]).map((b) => (
                      <button
                        key={b}
                        type="button"
                        onClick={() => setBidTarget(b)}
                        className={`px-3 py-1.5 rounded-lg text-xs font-bold tabular-nums cursor-pointer ${
                          bidTarget === b
                            ? 'bg-[#EED27E] text-[#1A1306]'
                            : 'bg-white/10 text-white hover:bg-white/20'
                        }`}
                      >
                        {b} pts
                      </button>
                    ))}
                  </div>
                </div>
              )}

              <div className="space-y-1.5">
                <div className="text-xs font-semibold text-[#F3D785]">
                  {gameMode === 'twentyeight'
                    ? 'Select Hidden Trump Suit (Kept Secret Until Cut)'
                    : 'Select Hukam (Trump) Suit & Deal'}
                </div>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-2">
                  {SUITS.map((s) => (
                    <button
                      key={s}
                      type="button"
                      onClick={() => confirmTrickSetup(s)}
                      className="py-2.5 px-3 rounded-xl bg-white/10 hover:bg-[#EED27E] hover:text-[#1A1306] text-xs font-bold border border-white/15 cursor-pointer"
                    >
                      {SUIT_SYMBOL[s]} {SUIT_LABEL[s]}
                    </button>
                  ))}
                </div>
              </div>

              <div className="flex flex-wrap gap-1.5 justify-center pt-1">
                {hands[0]?.map((c) => (
                  <PlayingCard
                    key={c.id}
                    card={c}
                    cardBack={customization.cardBack}
                    cardFace={customization.cardFace}
                    size="sm"
                  />
                ))}
              </div>
            </div>
          ) : (
            <>
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 text-center text-xs">
                {seatLabels.slice(1, hands.length).map((name, idx) => {
                  const seat = idx + 1;
                  return (
                    <div
                      key={`${name}-${seat}`}
                      className={`p-2 rounded-xl border ${
                        turnSeat === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                      }`}
                    >
                      <div className="font-semibold truncate">{name}</div>
                      <div className="text-white/75 tabular-nums">
                        {hands[seat]?.length ?? 0} cards · {tricksWon[seat] ?? 0} won
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="py-5 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-center gap-3 min-h-[150px]">
                {currentTrick.length === 0 ? (
                  <p className="text-xs text-white/65">
                    {turnSeat === 0
                      ? `${playerName}'s lead · Tap or slide up a card to start trick.`
                      : `Waiting for ${seatLabels[turnSeat] ?? 'Rival'}...`}
                  </p>
                ) : (
                  (() => {
                    const trickCompleted = currentTrick.length >= hands.length;
                    const previewWinner = trickCompleted
                      ? resolveHighPointTrickWinner(
                          currentTrick,
                          hiddenTrumpRevealed ? trumpSuit : null,
                        )
                      : null;
                    const previewWinnerSeat = previewWinner?.seatIndex ?? null;
                    return currentTrick.map((play, idx) => {
                      const isLatest = idx === currentTrick.length - 1;
                      const isWinner = previewWinnerSeat === play.seatIndex;
                      return (
                        <div key={play.card.id} className="flex flex-col items-center gap-1">
                          <PlayingCard
                            card={play.card}
                            cardBack={customization.cardBack}
                            cardFace={customization.cardFace}
                            size="md"
                            entryDirection={getSeatEntryDirection(play.seatIndex, hands.length)}
                            isLatestPlay={trickCompleted ? isWinner : isLatest}
                          />
                          <span
                            className={`text-[11px] font-semibold ${
                              isWinner || (!trickCompleted && isLatest)
                                ? 'text-[#F3D785]'
                                : 'text-white/80'
                            }`}
                          >
                            {seatLabels[play.seatIndex]}
                            {isWinner ? ' · Wins' : !trickCompleted && isLatest ? ' · Latest' : ''}
                          </span>
                        </div>
                      );
                    });
                  })()
                )}
              </div>

              <div className="flex flex-wrap items-center justify-between gap-2 text-xs pt-1">
                <span className="font-semibold">
                  {playerName} {turnSeat === 0 ? '· Your Turn' : ''}
                </span>
                <ArrangeHandBar
                  styles={['color', 'rank']}
                  activeStyle={arrangeStyle}
                  onArrange={(style) => {
                    const use29 = gameMode === 'twentyeight' || gameMode === 'fiftysix';
                    setArrangeStyle(style);
                    setHands((prev) =>
                      prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style, use29) : h)),
                    );
                    playCardSnap(customization.soundEnabled);
                    triggerHaptic('tap', customization.hapticsEnabled);
                  }}
                />
              </div>

              <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-2">
                {(hands[0] ?? []).map((card, idx) => {
                  const canPlay =
                    turnSeat === 0 && !summary && currentTrick.length < hands.length && legalIds.has(card.id);
                  return (
                    <PlayingCard
                      key={card.id}
                      card={card}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      roundedCorners={customization.roundedCorners}
                      playable={canPlay}
                      dimmed={turnSeat === 0 && !legalIds.has(card.id)}
                      selected={selectedCardId === card.id}
                      dealIndex={idx}
                      onDragStateChange={setIsSlidingToPlay}
                      onClick={() => {
                        if (!canPlay) return;
                        if (easyConfirmMode === 'confirm' && selectedCardId !== card.id) {
                          setSelectedCardId(card.id);
                          return;
                        }
                        playTrickCard(0, card);
                      }}
                      onSwipeUp={() => canPlay && playTrickCard(0, card)}
                      onLongPress={() =>
                        onHoldRule(
                          describeCardInGame(
                            card,
                            gameMode,
                            trumpSuit,
                            leadSuit ?? trumpSuit,
                            legalIds.has(card.id),
                          ),
                        )
                      }
                    />
                  );
                })}
              </div>
              {isSlidingToPlay && (
                <p className="text-center text-xs text-[#F3D785]">Release to play card</p>
              )}
            </>
          )}
        </div>
      )}

      {/* ─── 2. HAZARI (1000 POINTS) ────────────────────────────────────── */}
      {gameMode === 'hazari' && (
        <div className="space-y-4">
          {phase === 'setup' && (
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs text-emerald-100/80">
                {hazariPickedSlot
                  ? 'Tap another card in any slot to swap!'
                  : 'Tap any two cards across groups to swap, then Reveal.'}
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => {
                    const all = hazariGroups.flat();
                    setHazariGroups(autoArrangeHazari(all));
                    setHazariPickedSlot(null);
                  }}
                  className="px-3 py-1.5 rounded-lg bg-white/10 text-xs font-semibold cursor-pointer"
                >
                  Auto-Arrange
                </button>
                <button
                  type="button"
                  onClick={revealHazariShowdown}
                  className="px-4 py-1.5 rounded-lg bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
                >
                  Reveal Showdown
                </button>
              </div>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
            {hazariGroups.map((group, gIdx) => {
              const ev = evaluateHazariGroup(group);
              const res = hazariResults[gIdx];
              return (
                <div
                  key={gIdx}
                  className={`p-3 rounded-2xl border space-y-2 ${
                    res
                      ? res.wonRound
                        ? 'bg-emerald-950/50 border-emerald-400/50'
                        : 'bg-red-950/35 border-red-400/40'
                      : 'bg-black/25 border-white/10'
                  }`}
                >
                  <div className="flex items-center justify-between text-xs">
                    <span className="font-bold text-[#F3D785]">
                      Group {gIdx + 1} ({group.length} cards)
                    </span>
                    <span className="text-white/85 font-semibold">{ev.label}</span>
                  </div>
                  <div className="flex items-center gap-1.5">
                    {group.map((card) => {
                      const isSel =
                        hazariPickedSlot?.groupIdx === gIdx && hazariPickedSlot?.cardId === card.id;
                      return (
                        <PlayingCard
                          key={card.id}
                          card={card}
                          cardBack={customization.cardBack}
                          cardFace={customization.cardFace}
                          selected={isSel}
                          playable={phase === 'setup'}
                          size="sm"
                          onClick={() => handleHazariTapCard(gIdx, card.id)}
                          onLongPress={() =>
                            onHoldRule(describeCardInGame(card, 'hazari', 'spades', 'spades', true))
                          }
                        />
                      );
                    })}
                  </div>
                  {res && (
                    <div className="text-[11px] text-emerald-100/80">
                      {res.wonRound
                        ? `Won Round ${res.round} (+${res.ptsWon} pts) vs ${res.bestRivalName} (${res.bestRivalLabel})`
                        : `Beaten by ${res.bestRivalName}'s ${res.bestRivalLabel}`}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* ─── 3. GULAM CHOR (CATCH THE JACK) ─────────────────────────────── */}
      {gameMode === 'gulamchor' && (
        <div className="space-y-4">
          <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 text-xs">
            {chorHands.map((h, seat) => {
              if (seat === 0) return null;
              const isDonor = chorTurn === 0 && findPrevNonEmptySeat(0, chorHands) === seat;
              return (
                <div
                  key={seat}
                  className={`p-3 rounded-xl border text-center space-y-2 ${
                    h.length === 0
                      ? 'bg-emerald-950/50 border-emerald-400/50'
                      : isDonor
                        ? 'bg-[#EED27E]/15 border-[#EED27E]'
                        : chorTurn === seat
                          ? 'bg-white/15 border-white/40'
                          : 'bg-black/25 border-white/10'
                  }`}
                >
                  <div className="font-semibold">
                    {seatLabels[seat]} · {h.length === 0 ? 'Safe ✓' : `${h.length} cards`}
                  </div>
                  {isDonor && h.length > 0 && (chorHands[0]?.length ?? 0) > 0 ? (
                    <div className="flex flex-wrap justify-center gap-1">
                      {h.map((c, idx) => (
                        <PlayingCard
                          key={c.id}
                          card={c}
                          faceDown
                          cardBack={customization.cardBack}
                          playable
                          size="sm"
                          onClick={() => executeGulamChorDraw(0, idx)}
                        />
                      ))}
                    </div>
                  ) : (
                    <div className="text-[11px] text-white/60">
                      {h.length === 0
                        ? `Safe (#${Math.max(1, chorOutOrder.indexOf(seat) + 1)})`
                        : chorTurn === seat
                          ? 'Drawing...'
                          : 'Waiting'}
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          {(chorHands[0]?.length ?? 0) === 0 && !summary && (
            <div className="p-4 rounded-2xl bg-emerald-950/60 border border-emerald-400/50 flex flex-wrap items-center justify-between gap-3 text-xs">
              <div>
                <div className="font-bold text-emerald-300">
                  Safe (#{Math.max(1, chorOutOrder.indexOf(0) + 1)})! Spectating Remaining Players
                </div>
                <div className="text-white/80 mt-0.5">
                  Remaining seats are drawing cards to see who ends stuck with ♠J Chor...
                </div>
              </div>
              <button
                type="button"
                onClick={fastForwardGulamChor}
                className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] font-bold cursor-pointer inline-flex items-center gap-1.5"
              >
                <Zap className="w-3.5 h-3.5" />
                Fast-Forward Remaining
              </button>
            </div>
          )}

          <div className="pt-2 border-t border-white/10 space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="font-semibold text-[#F3D785]">
                {(chorHands[0]?.length ?? 0) === 0
                  ? `Safe! (#${Math.max(1, chorOutOrder.indexOf(0) + 1)} Cleared)`
                  : `Your Unpaired Cards (${chorHands[0]?.length ?? 0})`}
              </span>
              <ArrangeHandBar
                styles={['sets', 'color']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  setChorHands((prev) =>
                    prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                  );
                  playCardSnap(customization.soundEnabled);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
              />
            </div>
            <div className="flex items-center gap-1.5 overflow-x-auto pb-2">
              {(chorHands[0] ?? []).map((card) => (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardBack={customization.cardBack}
                  cardFace={customization.cardFace}
                  largeIndex={customization.largeIndex}
                  size="md"
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(card, 'gulamchor', 'spades', 'spades', true))
                  }
                />
              ))}
            </div>
          </div>
        </div>
      )}

      {/* ─── 4. 21-CARD MARRIAGE (PAPLU) ────────────────────────────────── */}
      {gameMode === 'marriage21' && m21Analysis && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-center gap-4 py-3">
            <div className="text-center space-y-1">
              <div className="text-[11px] text-white/70">Tiplu (Wild)</div>
              <PlayingCard
                card={m21Tiplu}
                cardBack={customization.cardBack}
                cardFace={customization.cardFace}
                size="sm"
              />
            </div>

            <button
              type="button"
              disabled={m21Phase !== 'draw'}
              onClick={() => drawM21('stock')}
              className={`p-3 rounded-xl border text-center cursor-pointer ${
                m21Phase === 'draw'
                  ? 'bg-[#EED27E]/15 border-[#EED27E] text-white'
                  : 'bg-black/25 border-white/10 text-white/60'
              }`}
            >
              <div className="text-xs font-bold">Draw Stock</div>
              <div className="text-[11px] text-white/70 tabular-nums">{m21Deck.length} left</div>
            </button>

            {m21Discard.length > 0 && (
              <div className="text-center space-y-1">
                <div className="text-[11px] text-white/70">Open Discard</div>
                <PlayingCard
                  card={m21Discard[m21Discard.length - 1]}
                  cardBack={customization.cardBack}
                  cardFace={customization.cardFace}
                  playable={m21Phase === 'draw'}
                  size="sm"
                  onClick={() => drawM21('discard')}
                />
              </div>
            )}

            <button
              type="button"
              disabled={!m21Analysis.canDeclare}
              onClick={() => {
                playTrumpChime(customization.soundEnabled);
                const oppAn = analyzeMarriage21Hand(m21OppHand, m21Tiplu);
                const rows: ShowdownHandEntry[] = [
                  {
                    name: seatLabels[0] ?? playerName,
                    cards: sortHand(m21Hand),
                    scoreLabel: `Marriage · ${m21Analysis.maalPoints} Maal`,
                    isWinner: true,
                    subtitle: `Pure/Tun ${m21Analysis.pureSequences.length + m21Analysis.tunnella.length}`,
                  },
                  {
                    name: seatLabels[1] ?? 'Opponent',
                    cards: sortHand(m21OppHand),
                    scoreLabel: `${oppAn.maalPoints} Maal · ${oppAn.meldCount} Melds`,
                    isWinner: false,
                    subtitle: `Pure/Tun ${oppAn.pureSequences.length + oppAn.tunnella.length}`,
                  },
                ];
                setSummary({
                  won: true,
                  headline: '21-Card Marriage Declared!',
                  detail: `${m21Analysis.pureSequences.length + m21Analysis.tunnella.length} pure sequences/tunnella + ${m21Analysis.maalPoints} Maal pts!`,
                  showdownHands: rows,
                });
                onMatchComplete(true, 'marriage21');
              }}
              className="px-4 py-2.5 rounded-xl bg-emerald-400 disabled:opacity-40 text-slate-950 text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
            >
              <ShieldCheck className="w-4 h-4" />
              Declare Show
            </button>
          </div>

          <div className="flex flex-wrap gap-2 text-[11px] text-emerald-100/85 justify-center">
            <span>Pure Seq: {m21Analysis.pureSequences.length}</span>
            <span>·</span>
            <span>Tunnella: {m21Analysis.tunnella.length}</span>
            <span>·</span>
            <span>Sets: {m21Analysis.sets.length}</span>
            <span>·</span>
            <span>Maal Bonus: {m21Analysis.maalPoints} pts</span>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs pt-1">
            <span className="font-semibold">
              {playerName} ({m21Hand.length} cards)
            </span>
            <ArrangeHandBar
              styles={['sets', 'sequences', 'color']}
              activeStyle={arrangeStyle}
              onArrange={(style) => {
                setArrangeStyle(style);
                setM21Hand((h) => arrangeHandByStyle(h, style));
                playCardSnap(customization.soundEnabled);
                triggerHaptic('tap', customization.hapticsEnabled);
              }}
            />
          </div>

          <div className="flex items-center gap-1 overflow-x-auto pb-2 pt-2">
            {m21Hand.map((card, idx) => {
              const maal = getMarriageMaalRole(card, m21Tiplu);
              return (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardBack={customization.cardBack}
                  cardFace={customization.cardFace}
                  playable={m21Phase === 'discard'}
                  selected={Boolean(maal)}
                  dealIndex={idx % 10}
                  size="sm"
                  onClick={() => discardM21(card)}
                  onSwipeUp={() => discardM21(card)}
                  onLongPress={() =>
                    onHoldRule(
                      maal
                        ? `${card.rank}${SUIT_SYMBOL[card.suit]} · ${maal.label}`
                        : describeCardInGame(card, 'marriage21', m21Tiplu.suit, m21Tiplu.suit, true),
                    )
                  }
                />
              );
            })}
          </div>
        </div>
      )}

      {/* ─── 5. MANGATHA (CUT & DEAL) ───────────────────────────────────── */}
      {gameMode === 'mangatha' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-1">
              {RANKS.map((r) => (
                <button
                  key={r}
                  type="button"
                  disabled={mgUllae.length > 0 || mgVeliae.length > 0}
                  onClick={() => setMgRank(r)}
                  className={`px-2 py-1 text-xs font-bold rounded-md cursor-pointer disabled:opacity-60 ${
                    mgRank === r ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                  }`}
                >
                  {r}
                </button>
              ))}
            </div>
            <div className="inline-flex p-0.5 bg-black/30 rounded-lg border border-white/10">
              {(['ullae', 'veliae'] as const).map((side) => (
                <button
                  key={side}
                  type="button"
                  disabled={mgUllae.length > 0 || mgVeliae.length > 0}
                  onClick={() => setMgSide(side)}
                  className={`px-3 py-1 text-xs font-bold rounded-md uppercase cursor-pointer ${
                    mgSide === side ? 'bg-[#EED27E] text-[#1A1306]' : 'text-white/75'
                  }`}
                >
                  {side === 'ullae' ? 'Ullae (In)' : 'Veliae (Out)'}
                </button>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div
              className={`p-3 rounded-2xl border ${
                mgSide === 'ullae' ? 'bg-[#EED27E]/10 border-[#EED27E]' : 'bg-black/25 border-white/10'
              }`}
            >
              <div className="text-xs font-bold text-[#F3D785] mb-2">
                ULLAE (INSIDE) · {mgUllae.length}
              </div>
              <div className="flex flex-wrap gap-1 min-h-[72px]">
                {mgUllae.slice(-6).map((c) => (
                  <PlayingCard
                    key={c.id}
                    card={c}
                    cardBack={customization.cardBack}
                    cardFace={customization.cardFace}
                    size="sm"
                  />
                ))}
              </div>
            </div>

            <div
              className={`p-3 rounded-2xl border ${
                mgSide === 'veliae' ? 'bg-[#EED27E]/10 border-[#EED27E]' : 'bg-black/25 border-white/10'
              }`}
            >
              <div className="text-xs font-bold text-[#F3D785] mb-2">
                VELIAE (OUTSIDE) · {mgVeliae.length}
              </div>
              <div className="flex flex-wrap gap-1 min-h-[72px]">
                {mgVeliae.slice(-6).map((c) => (
                  <PlayingCard
                    key={c.id}
                    card={c}
                    cardBack={customization.cardBack}
                    cardFace={customization.cardFace}
                    size="sm"
                  />
                ))}
              </div>
            </div>
          </div>

          {!summary && (
            <div className="flex flex-wrap items-center justify-center gap-3">
              {[25, 50, 100].map((amt) => (
                <button
                  key={amt}
                  type="button"
                  onClick={() => setMgStake(amt)}
                  className={`px-3 py-1.5 rounded-lg text-xs font-bold tabular-nums cursor-pointer ${
                    mgStake === amt ? 'bg-white text-slate-950' : 'bg-white/10 text-white'
                  }`}
                >
                  {amt} Chips
                </button>
              ))}
              <button
                type="button"
                onClick={flipMangathaNext}
                className="px-5 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
              >
                <Eye className="w-3.5 h-3.5" />
                Deal Next ({mgNextSide.toUpperCase()})
              </button>
            </div>
          )}
        </div>
      )}

      {summary && (
        <div className="p-4 rounded-2xl bg-black/55 border border-[#EED27E]/60 text-center space-y-3">
          <div className="inline-flex items-center gap-1.5 text-xs font-bold text-[#F3D785]">
            <Sparkles className="w-4 h-4" />
            {summary.won ? 'Round Won' : 'Round Complete'}
          </div>
          <h4 className="font-display text-lg font-bold">{summary.headline}</h4>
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
              onClick={() => dealNew()}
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
