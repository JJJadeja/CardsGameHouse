import {AlertTriangle, CheckCircle2, Eye, Sparkles} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {
  type CardArrangeStyle,
  RANKS,
  RANK_POWER,
  SUITS,
  SUIT_LABEL,
  SUIT_SYMBOL,
  arrangeHandByStyle,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import {
  type SatteLayout,
  type TeenPattiVariant,
  analyzeRummyHand,
  chooseSatteBotCard,
  evaluateChataayCombo,
  evaluateTeenPattiHand,
  findBestChataayMove,
  isLegalSatteMove,
  rummyCardPoints,
  satteRankNum,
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
import {ArrangeHandBar} from './ArrangeHandBar';
import {PlayingCard, getSeatEntryDirection} from './PlayingCard';
import {ShowdownHandsStrip, type ShowdownHandEntry} from './ShowdownHandsStrip';

export type GujaratPartyMode =
  | 'teenpatti'
  | 'rummy'
  | 'sattepesatta'
  | 'bhabhi'
  | 'bluff'
  | 'andarbahar'
  | 'chataay';

interface GujaratPartyBoardProps {
  gameMode: GujaratPartyMode;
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

const ORDERED_SATTE_RANKS: Rank[] = ['A', '2', '3', '4', '5', '6', '7', '8', '9', '10', 'J', 'Q', 'K'];

export function GujaratPartyBoard({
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
}: GujaratPartyBoardProps) {
  const totalPlayers = Math.max(2, seatLabels.length);
  const allSeats = Array.from({length: totalPlayers}, (_, i) => i);
  const rivalSeats = Array.from({length: totalPlayers - 1}, (_, i) => i + 1);

  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{
    won: boolean;
    headline: string;
    detail: string;
    showdownHands?: ShowdownHandEntry[];
  } | null>(null);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('sets');
  const timerRef = useRef<number | null>(null);

  const buildRummyShowdown = (
    myHand: Card[],
    oppHands: Card[][],
    winnerSeat: number,
  ): ShowdownHandEntry[] => {
    const all = [myHand, ...oppHands];
    return all
      .map((hand, s) => {
        const ev = analyzeRummyHand(hand, rummyWildRank);
        const isWinner = s === winnerSeat;
        return {
          seat: s,
          entry: {
            name: seatLabels[s] ?? (s === 0 ? playerName : `Bot ${s}`),
            cards: sortHand(hand),
            scoreLabel: isWinner ? 'Valid Show · 0 DW' : `${ev.deadwoodPoints} DW`,
            isWinner,
            subtitle: `Pure ${ev.pureSequences.length} · Seq ${ev.pureSequences.length + ev.impureSequences.length}`,
          } as ShowdownHandEntry,
        };
      })
      .sort((a, b) => (a.seat === winnerSeat ? -1 : b.seat === winnerSeat ? 1 : a.seat - b.seat))
      .map((x) => x.entry);
  };

  // ── TEEN PATTI STATE ───────────────────────────────────────────────
  const [tpVariant, setTpVariant] = useState<TeenPattiVariant>('classic');
  const [tpHukamRank, setTpHukamRank] = useState<Rank>('9');
  const [tpHands, setTpHands] = useState<Card[][]>([]);
  const [tpSeen, setTpSeen] = useState(false);
  const [tpPacked, setTpPacked] = useState<boolean[]>([]);
  const [tpPot, setTpPot] = useState(80);
  const [tpStake, setTpStake] = useState(20);
  const [tpRevealedAll, setTpRevealedAll] = useState(false);

  // ── INDIAN RUMMY STATE ─────────────────────────────────────────────
  const [rummyHand, setRummyHand] = useState<Card[]>([]);
  const [rummyOppHands, setRummyOppHands] = useState<Card[][]>([]);
  const [rummyDeck, setRummyDeck] = useState<Card[]>([]);
  const [rummyDiscard, setRummyDiscard] = useState<Card[]>([]);
  const [rummyWildRank, setRummyWildRank] = useState<Rank>('7');
  const [rummyPhase, setRummyPhase] = useState<'draw' | 'discard' | 'bot'>('draw');
  const [rummyOpeningDiscard, setRummyOpeningDiscard] = useState(true);
  const [rummyConfirmDiscardId, setRummyConfirmDiscardId] = useState<string | null>(null);

  // ── SATTE PE SATTA STATE ───────────────────────────────────────────
  const [satteHands, setSatteHands] = useState<Card[][]>([[], [], [], []]);
  const [satteLayout, setSatteLayout] = useState<SatteLayout>({
    spades: null,
    hearts: null,
    clubs: null,
    diamonds: null,
  });
  const [satteHearts7Placed, setSatteHearts7Placed] = useState(false);
  const [satteTurn, setSatteTurn] = useState(0);
  const [satteOutOrder, setSatteOutOrder] = useState<number[]>([]);

  // ── BHABHI (THULLA) STATE ──────────────────────────────────────────
  const [bhabhiHands, setBhabhiHands] = useState<Card[][]>([[], [], [], []]);
  const [bhabhiPile, setBhabhiPile] = useState<{seat: number; card: Card}[]>([]);
  const [bhabhiTurn, setBhabhiTurn] = useState(0);
  const [bhabhiTrickSeats, setBhabhiTrickSeats] = useState(4);
  const [bhabhiOutOrder, setBhabhiOutOrder] = useState<number[]>([]);
  const [bhabhiPendingResolve, setBhabhiPendingResolve] = useState(false);
  const [bhabhiHighlightSeat, setBhabhiHighlightSeat] = useState<number | null>(null);

  // ── BLUFF (CHEAT) STATE ────────────────────────────────────────────
  const [bluffHands, setBluffHands] = useState<Card[][]>([[], [], [], []]);
  const [bluffPile, setBluffPile] = useState<Card[]>([]);
  const [bluffRank, setBluffRank] = useState<Rank>('A');
  const [bluffTurn, setBluffTurn] = useState(0);
  const [bluffSelectedIds, setBluffSelectedIds] = useState<string[]>([]);
  const [bluffLastClaim, setBluffLastClaim] = useState<{
    seat: number;
    claimedRank: Rank;
    actualCards: Card[];
  } | null>(null);
  const [bluffOutOrder, setBluffOutOrder] = useState<number[]>([]);
  const [bluffPendingFinalSeat, setBluffPendingFinalSeat] = useState<number | null>(null);

  // ── ANDAR BAHAR STATE ──────────────────────────────────────────────
  const [abJoker, setAbJoker] = useState<Card | null>(null);
  const [abDeck, setAbDeck] = useState<Card[]>([]);
  const [abAndar, setAbAndar] = useState<Card[]>([]);
  const [abBahar, setAbBahar] = useState<Card[]>([]);
  const [abBetSide, setAbBetSide] = useState<'andar' | 'bahar'>('andar');
  const [abStake, setAbStake] = useState(50);
  const [abNextSide, setAbNextSide] = useState<'andar' | 'bahar'>('andar');
  const [abDealing, setAbDealing] = useState(false);

  // ── CHATAAY (MAT COMBO) STATE ──────────────────────────────────────
  const [chataayMat, setChataayMat] = useState<Card[]>([]);
  const [chataayHands, setChataayHands] = useState<Card[][]>([[], [], [], []]);
  const [chataayDeck, setChataayDeck] = useState<Card[]>([]);
  const [chataayScores, setChataayScores] = useState<number[]>([0, 0, 0, 0]);
  const [chataayTurn, setChataayTurn] = useState(0);
  const [chataaySelHandIds, setChataaySelHandIds] = useState<string[]>([]);
  const [chataaySelMatIds, setChataaySelMatIds] = useState<string[]>([]);
  const [chataayPasses, setChataayPasses] = useState(0);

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
    setArrangeStyle(gameMode === 'rummy' || gameMode === 'bluff' ? 'sets' : 'color');
    for (let i = 0; i < 3; i++) playCardDeal(customization.soundEnabled, i);

    const deck = shuffleDeck(createStandardDeck());

    if (gameMode === 'teenpatti') {
      const hukamIdx = totalPlayers * 3;
      const hukamCard = deck[hukamIdx];
      setTpHukamRank(hukamCard.rank);
      setTpHands(allSeats.map((s) => deck.slice(s * 3, s * 3 + 3)));
      setTpSeen(false);
      setTpPacked(allSeats.map(() => false));
      setTpPot(totalPlayers * 20);
      setTpStake(20);
      setTpRevealedAll(false);
      setBanner(
        tpVariant === 'hukam'
          ? `Pot ${totalPlayers * 20} · Hukam Wild Rank: ${hukamCard.rank}s! Tap See Cards or Blind.`
          : `Pot ${totalPlayers * 20} chips · Playing Blind (${tpVariant.toUpperCase()}). Tap See Cards or Chaal.`,
      );
      return;
    }

    if (gameMode === 'rummy') {
      const rummyShoe =
        totalPlayers >= 3
          ? shuffleDeck([
              ...createStandardDeck(),
              ...createStandardDeck().map((c) => ({...c, id: `${c.id}-d2`})),
            ])
          : deck;
      setRummyHand(sortHand(rummyShoe.slice(0, 13)));
      const oppHands = rivalSeats.map((s) => sortHand(rummyShoe.slice(s * 13, (s + 1) * 13)));
      setRummyOppHands(oppHands);
      const cutIdx = totalPlayers * 13;
      setRummyWildRank(rummyShoe[cutIdx].rank);
      setRummyDiscard([rummyShoe[cutIdx + 1]]);
      setRummyDeck(rummyShoe.slice(cutIdx + 2));
      setRummyPhase('draw');
      setRummyOpeningDiscard(true);
      setRummyConfirmDiscardId(null);
      setBanner(
        `${totalPlayers}P Indian Rummy (${totalPlayers >= 3 ? '2 Decks' : '1 Deck'}) · Cut Wild Joker: ${rummyShoe[cutIdx].rank}s · Tap Stock or Discard to draw.`,
      );
      return;
    }

    if (gameMode === 'sattepesatta') {
      const dealt: Card[][] = allSeats.map(() => []);
      deck.forEach((c, idx) => dealt[idx % totalPlayers].push(c));
      const sortedDealt = dealt.map((h) => sortHand(h));
      const starterSeat = Math.max(
        0,
        sortedDealt.findIndex((h) => h.some((c) => c.suit === 'hearts' && c.rank === '7')),
      );
      setSatteHands(sortedDealt);
      setSatteLayout({spades: null, hearts: null, clubs: null, diamonds: null});
      setSatteHearts7Placed(false);
      setSatteTurn(starterSeat);
      setSatteOutOrder([]);
      setBanner(
        starterSeat === 0
          ? 'You hold 7♥ (Badam Satti)! Tap or slide up 7♥ to start.'
          : `${seatLabels[starterSeat]} holds 7♥ and starts the layout...`,
      );
      return;
    }

    if (gameMode === 'bhabhi') {
      const dealt: Card[][] = allSeats.map(() => []);
      deck.forEach((c, idx) => dealt[idx % totalPlayers].push(c));
      const sortedDealt = dealt.map((h) => sortHand(h));
      const aceSeat = Math.max(
        0,
        sortedDealt.findIndex((h) => h.some((c) => c.suit === 'spades' && c.rank === 'A')),
      );
      setBhabhiHands(sortedDealt);
      setBhabhiPile([]);
      setBhabhiTurn(aceSeat);
      setBhabhiTrickSeats(totalPlayers);
      setBhabhiOutOrder([]);
      setBhabhiPendingResolve(false);
      setBhabhiHighlightSeat(null);
      setBanner(
        aceSeat === 0
          ? 'You hold Ace of Spades (♠A)! Lead ♠A to open Bhabhi.'
          : `${seatLabels[aceSeat]} leads with Ace of Spades...`,
      );
      return;
    }

    if (gameMode === 'bluff') {
      const dealt: Card[][] = allSeats.map(() => []);
      deck.forEach((c, idx) => dealt[idx % totalPlayers].push(c));
      setBluffHands(dealt.map((h) => sortHand(h)));
      setBluffPile([]);
      setBluffRank('A');
      setBluffTurn(0);
      setBluffSelectedIds([]);
      setBluffLastClaim(null);
      setBluffOutOrder([]);
      setBluffPendingFinalSeat(null);
      setBanner('Your turn: pick 1–3 cards and Claim Aces (or Bluff!).');
      return;
    }

    if (gameMode === 'chataay') {
      const mat = deck.slice(0, 4);
      const handsDyn = allSeats.map((s) =>
        s === 0 ? arrangeHandByStyle(deck.slice(4, 8), 'sets') : deck.slice(4 + s * 4, 8 + s * 4),
      );
      setChataayMat(mat);
      setChataayHands(handsDyn);
      setChataayDeck(deck.slice(4 + totalPlayers * 4));
      setChataayScores(allSeats.map(() => 0));
      setChataayTurn(0);
      setChataaySelHandIds([]);
      setChataaySelMatIds([]);
      setChataayPasses(0);
      setBanner('Chataay: Pick 1–2 Hand + 1–2 Mat cards to make Trail (100), Pure Seq (60), Seq (40), Color (20), or Pair (10)!');
      return;
    }

    // Andar Bahar
    setAbJoker(deck[0]);
    setAbDeck(deck.slice(1));
    setAbAndar([]);
    setAbBahar([]);
    setAbNextSide('andar');
    setAbDealing(false);
    setBanner(`Middle Joker is ${deck[0].rank}${SUIT_SYMBOL[deck[0].suit]}. Pick Andar or Bahar and Deal!`);
  };

  useEffect(() => {
    dealNew();
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, resetSignal, totalPlayers]);

  // ── TEEN PATTI ACTIONS ─────────────────────────────────────────────
  const handleTeenPattiShow = () => {
    setTpSeen(true);
    setTpRevealedAll(true);
    const activeSeats = allSeats.filter((s) => !tpPacked[s]);
    const evals = activeSeats.map((s) => ({
      seat: s,
      eval: evaluateTeenPattiHand(tpHands[s], tpVariant, tpHukamRank),
    }));
    evals.sort((a, b) => b.eval.score - a.eval.score);
    const winner = evals[0];
    const won = winner.seat === 0;
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.(
      won ? 'happy' : 'shock',
      won ? `Won ${tpPot} chips!` : `${winner.eval.label} beat me!`,
      won ? 'What a hand!' : 'Pot is mine!',
    );
    onMatchComplete(won, 'teenpatti', won ? tpPot : -tpStake);
    setSummary({
      won,
      headline: won ? `You Won ${tpPot} Chips!` : `${seatLabels[winner.seat]} Takes the Pot`,
      detail: `Winning Hand: ${winner.eval.label} · Your Hand: ${evaluateTeenPattiHand(tpHands[0], tpVariant, tpHukamRank).label}.`,
    });
  };

  const handleTeenPattiChaal = () => {
    const step = tpSeen ? tpStake * 2 : tpStake;
    const newPacked = [...tpPacked];
    let addedPot = step;
    rivalSeats.forEach((seat) => {
      if (newPacked[seat]) return;
      const botEval = evaluateTeenPattiHand(tpHands[seat], tpVariant, tpHukamRank);
      if (botEval.tier === 1 && Math.random() < (difficulty === 'casual' ? 0.55 : 0.35)) {
        newPacked[seat] = true;
      } else {
        addedPot += step;
      }
    });
    setTpPacked(newPacked);
    setTpPot((p) => p + addedPot);
    playCardSnap(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);

    const remaining = allSeats.filter((s) => !newPacked[s]);
    if (remaining.length === 1 && remaining[0] === 0) {
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.('happy', 'Everyone packed!', 'Too bold for us!');
      onMatchComplete(true, 'teenpatti', tpPot + addedPot);
      setSummary({
        won: true,
        headline: `Opponents Packed! (+${tpPot + addedPot} Chips)`,
        detail: 'Your Chaal pressure forced every bot out of the pot.',
      });
    } else {
      onCharacterReact?.('think', tpSeen ? 'Chaal in!' : 'Playing Blind!');
      setBanner(`Chaal placed (+${step}). ${remaining.length} players remain in pot (${tpPot + addedPot}).`);
    }
  };

  // ── INDIAN RUMMY ACTIONS ───────────────────────────────────────────
  const rummyAnalysis = gameMode === 'rummy' ? analyzeRummyHand(rummyHand, rummyWildRank) : null;

  const rummyDraw = (fromDiscard: boolean) => {
    if (rummyPhase !== 'draw' || summary) return;
    if (fromDiscard && rummyDiscard.length > 0) {
      const taken = rummyDiscard[rummyDiscard.length - 1];
      if (taken.rank === rummyWildRank && !rummyOpeningDiscard) {
        setBanner('Cannot pick a discarded Wild Joker — draw from Closed Stock.');
        return;
      }
      setRummyOpeningDiscard(false);
      setRummyConfirmDiscardId(null);
      setRummyDiscard((prev) => prev.slice(0, -1));
      setRummyHand((prev) => arrangeHandByStyle([...prev, taken], arrangeStyle));
      setRummyPhase('discard');
      playCardDeal(customization.soundEnabled, 0);
      setBanner(`Picked ${taken.rank}${SUIT_SYMBOL[taken.suit]}. Tap or slide a card up to discard.`);
      return;
    }
    if (rummyDeck.length === 0) {
      const recycled = shuffleDeck(rummyDiscard.slice(0, -1));
      const top = rummyDiscard[rummyDiscard.length - 1];
      if (recycled.length === 0) return;
      const drawn = recycled.shift()!;
      setRummyDeck(recycled);
      setRummyDiscard(top ? [top] : []);
      setRummyHand((prev) => arrangeHandByStyle([...prev, drawn], arrangeStyle));
      setRummyConfirmDiscardId(null);
      setRummyPhase('discard');
      playCardDeal(customization.soundEnabled, 0);
      return;
    }
    const nextDeck = [...rummyDeck];
    const drawn = nextDeck.shift()!;
    setRummyDeck(nextDeck);
    setRummyHand((prev) => arrangeHandByStyle([...prev, drawn], arrangeStyle));
    setRummyConfirmDiscardId(null);
    setRummyPhase('discard');
    playCardDeal(customization.soundEnabled, 0);
    setBanner(`Drew ${drawn.rank}${SUIT_SYMBOL[drawn.suit]}. Tap or slide 1 card up to discard.`);
  };

  const rummyDiscardCard = (card: Card) => {
    if (rummyPhase !== 'discard' || summary) return;
    const nextHand = rummyHand.filter((c) => c.id !== card.id);
    const postDiscardCheck = analyzeRummyHand(nextHand, rummyWildRank);
    if (!postDiscardCheck.canDeclare && card.rank === rummyWildRank && rummyConfirmDiscardId !== card.id) {
      setRummyConfirmDiscardId(card.id);
      setBanner(`${card.rank}${SUIT_SYMBOL[card.suit]} is a Wild Joker! Tap or slide it again to discard anyway.`);
      return;
    }
    setRummyConfirmDiscardId(null);
    setRummyOpeningDiscard(false);
    setRummyHand(nextHand);
    setRummyDiscard((prev) => [...prev, card]);
    playCardSnap(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
    if (postDiscardCheck.canDeclare) {
      playTrumpChime(customization.soundEnabled);
      onMatchComplete(true, 'rummy');
      setSummary({
        won: true,
        headline: 'Rummy Declared! (0 Deadwood)',
        detail: `Valid Pure Sequence + Melds completed!`,
        showdownHands: buildRummyShowdown(nextHand, rummyOppHands, 0),
      });
      return;
    }

    setRummyPhase('bot');
    setBanner(`${rummyOppHands.length > 1 ? 'Table rivals are' : `${seatLabels[1]} is`} drawing & discarding...`);

    timerRef.current = window.setTimeout(() => {
      let botDeck = [...rummyDeck];
      let nextDisc = [...rummyDiscard, card];
      const nextOppHands = rummyOppHands.map((oh) => [...oh]);

      for (let oi = 0; oi < nextOppHands.length; oi++) {
        if (botDeck.length === 0 && nextDisc.length > 1) {
          const top = nextDisc[nextDisc.length - 1];
          botDeck = shuffleDeck(nextDisc.slice(0, -1));
          nextDisc = [top];
        }
        const drawn = botDeck.shift();
        let bh = drawn ? [...nextOppHands[oi], drawn] : [...nextOppHands[oi]];
        const botStats = analyzeRummyHand(bh, rummyWildRank);
        const dropPool = botStats.deadwood.length > 0 ? botStats.deadwood : bh;
        const nonWildPool = dropPool.filter((c) => c.rank !== rummyWildRank);
        const pickPool = [...(nonWildPool.length > 0 ? nonWildPool : dropPool)];
        pickPool.sort((a, b) => rummyCardPoints(b.rank) - rummyCardPoints(a.rank));
        const dropped = pickPool[0] ?? bh[0];
        const trimmedBot = dropped ? bh.filter((c) => c.id !== dropped.id) : bh;
        nextOppHands[oi] = trimmedBot;
        if (dropped) nextDisc.push(dropped);
        if (analyzeRummyHand(trimmedBot, rummyWildRank).canDeclare) {
          setRummyOppHands(nextOppHands);
          setRummyDeck(botDeck);
          setRummyDiscard(nextDisc);
          onMatchComplete(false, 'rummy');
          setSummary({
            won: false,
            headline: `${seatLabels[oi + 1]} Declared Rummy`,
            detail: `Your deadwood was ${postDiscardCheck.deadwoodPoints} pts.`,
            showdownHands: buildRummyShowdown(nextHand, nextOppHands, oi + 1),
          });
          return;
        }
      }

      const lastDrop = nextDisc[nextDisc.length - 1];
      setRummyOppHands(nextOppHands);
      setRummyDeck(botDeck);
      setRummyDiscard(nextDisc);
      playCardSnap(customization.soundEnabled);
      setRummyPhase('draw');
      setBanner(`${seatLabels[totalPlayers - 1]} discarded ${lastDrop?.rank ?? ''}${lastDrop ? SUIT_SYMBOL[lastDrop.suit] : ''}. Your draw.`);
    }, 1050);
  };

  // ── SATTE PE SATTA LOOP & MOVES ────────────────────────────────────
  const findNextActiveSatteSeat = (fromSeat: number, list: Card[][]): number => {
    for (let step = 1; step <= totalPlayers; step++) {
      const cand = (fromSeat + step) % totalPlayers;
      if ((list[cand]?.length ?? 0) > 0) return cand;
    }
    return 0;
  };

  const finishSatteSummary = (order: number[], handsSnap: Card[][]) => {
    const remainingSeat = allSeats.find((s) => (handsSnap[s]?.length ?? 0) > 0 && !order.includes(s));
    const fullRank = remainingSeat !== undefined ? [...order, remainingSeat] : [...order];
    const yourRank = fullRank.indexOf(0) + 1;
    const won = yourRank === 1 || (yourRank > 0 && yourRank <= 2);
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.(
      yourRank === 1 ? 'happy' : yourRank >= 4 ? 'shock' : 'think',
      yourRank === 1 ? 'Satte #1 Champion!' : `Finished #${yourRank}!`,
      yourRank === 1 ? 'Clean chain!' : 'Close race!',
    );
    onMatchComplete(won, 'sattepesatta');
    const podiumStr = fullRank
      .map((s, idx) => `#${idx + 1} ${s === 0 ? playerName : seatLabels[s]}`)
      .join(' · ');
    setSummary({
      won,
      headline:
        yourRank === 1
          ? 'Satte Pe Satta #1 Winner!'
          : `Finished #${yourRank} (${fullRank[0] === 0 ? playerName : seatLabels[fullRank[0]]} #1)`,
      detail: `Final Podium: ${podiumStr}`,
    });
  };

  const placeSatteCard = (seat: number, card: Card) => {
    const nextLayout = {...satteLayout};
    const num = satteRankNum(card.rank);
    if (!nextLayout[card.suit]) {
      nextLayout[card.suit] = {low: num, high: num};
    } else {
      nextLayout[card.suit] = {
        low: Math.min(nextLayout[card.suit]!.low, num),
        high: Math.max(nextLayout[card.suit]!.high, num),
      };
    }

    const nextHands = satteHands.map((h, i) => (i === seat ? h.filter((c) => c.id !== card.id) : h));
    setSatteLayout(nextLayout);
    setSatteHands(nextHands);
    if (card.suit === 'hearts' && card.rank === '7') setSatteHearts7Placed(true);
    playCardSnap(customization.soundEnabled);

    let nextOrder = satteOutOrder;
    if (nextHands[seat].length === 0 && !satteOutOrder.includes(seat)) {
      nextOrder = [...satteOutOrder, seat];
      setSatteOutOrder(nextOrder);
      const stillIn = nextHands.filter((h) => h.length > 0).length;
      if (stillIn <= 1) {
        finishSatteSummary(nextOrder, nextHands);
        return;
      }
      if (seat === 0) {
        onCharacterReact?.('happy', `Finished #${nextOrder.length}!`, 'Wait for 2nd–4th!');
        setBanner(`You finished #${nextOrder.length}! Waiting on remaining seats for final placements...`);
      } else {
        setBanner(`${seatLabels[seat]} finished #${nextOrder.length}!`);
      }
      setSatteTurn(findNextActiveSatteSeat(seat, nextHands));
      return;
    }

    if (seat === 0 && card.suit === 'hearts' && card.rank === '7') {
      onCharacterReact?.('happy', 'Badam Satti!');
    }

    setSatteTurn(findNextActiveSatteSeat(seat, nextHands));
    setBanner(`${seat === 0 ? 'You' : seatLabels[seat]} placed ${card.rank}${SUIT_SYMBOL[card.suit]}.`);
  };

  const fastForwardSatte = () => {
    clearTimer();
    let curHands = satteHands.map((h) => [...h]);
    let curLayout: SatteLayout = {
      spades: satteLayout.spades ? {...satteLayout.spades} : null,
      hearts: satteLayout.hearts ? {...satteLayout.hearts} : null,
      clubs: satteLayout.clubs ? {...satteLayout.clubs} : null,
      diamonds: satteLayout.diamonds ? {...satteLayout.diamonds} : null,
    };
    let h7 = satteHearts7Placed;
    const order = [...satteOutOrder];
    let turn = satteTurn;
    for (let guard = 0; guard < 220; guard++) {
      if (curHands.filter((h) => h.length > 0).length <= 1) break;
      if (curHands[turn].length > 0) {
        const move = chooseSatteBotCard(curHands[turn], curLayout, h7, difficulty);
        if (move) {
          const n = satteRankNum(move.rank);
          const prevSlot = curLayout[move.suit];
          curLayout[move.suit] = prevSlot
            ? {low: Math.min(prevSlot.low, n), high: Math.max(prevSlot.high, n)}
            : {low: n, high: n};
          if (move.suit === 'hearts' && move.rank === '7') h7 = true;
          curHands[turn] = curHands[turn].filter((c) => c.id !== move.id);
          if (curHands[turn].length === 0 && !order.includes(turn)) order.push(turn);
        }
      }
      turn = findNextActiveSatteSeat(turn, curHands);
    }
    setSatteHands(curHands);
    setSatteLayout(curLayout);
    setSatteHearts7Placed(h7);
    setSatteOutOrder(order);
    finishSatteSummary(order, curHands);
  };

  useEffect(() => {
    if (gameMode !== 'sattepesatta' || summary || satteTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const botHand = satteHands[satteTurn] ?? [];
      if (botHand.length === 0) {
        setSatteTurn(findNextActiveSatteSeat(satteTurn, satteHands));
        return;
      }
      const move = chooseSatteBotCard(botHand, satteLayout, satteHearts7Placed, difficulty);
      if (move) {
        placeSatteCard(satteTurn, move);
      } else {
        setBanner(`${seatLabels[satteTurn]} passed (no legal chain card).`);
        setSatteTurn(findNextActiveSatteSeat(satteTurn, satteHands));
      }
    }, 1100);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, satteTurn, summary, satteHands]);

  // ── BHABHI (THULLA) LOOP & MOVES ───────────────────────────────────
  const findNextActiveBhabhiSeat = (fromSeat: number, updatedHands: Card[][]): number => {
    for (let step = 1; step <= totalPlayers; step++) {
      const cand = (fromSeat + step) % totalPlayers;
      if ((updatedHands[cand]?.length ?? 0) > 0) return cand;
    }
    return 0;
  };

  const finishBhabhiSummary = (outOrder: number[], handsSnap: Card[][]) => {
    const bhabhiSeat = allSeats.find((s) => (handsSnap[s]?.length ?? 0) > 0) ?? -1;
    const won = handsSnap[0].length === 0;
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.(
      won ? 'happy' : 'shock',
      won ? 'Safe from Bhabhi!' : 'Stuck as Bhabhi!',
      won ? 'Narrow escape!' : 'The Bhabhi!',
    );
    onMatchComplete(won, 'bhabhi');
    const safeLine = outOrder
      .map((s, idx) => `#${idx + 1} ${s === 0 ? playerName : seatLabels[s]}`)
      .join(' · ');
    const bhabhiLabel = bhabhiSeat >= 0 ? (bhabhiSeat === 0 ? playerName : seatLabels[bhabhiSeat]) : 'None';
    setSummary({
      won,
      headline: won ? `Got Away Safe (#${Math.max(1, outOrder.indexOf(0) + 1)} Out)!` : 'Left Holding the Bhabhi!',
      detail: `${safeLine ? `${safeLine} · ` : ''}Bhabhi (Last): ${bhabhiLabel}.`,
    });
  };

  const playBhabhiCard = (seat: number, card: Card) => {
    if (bhabhiPendingResolve || summary) return;
    const isFreshTrick = bhabhiPile.length === 0;
    const trickStartPlayers = isFreshTrick
      ? bhabhiHands.filter((h) => h.length > 0).length
      : bhabhiTrickSeats;
    if (isFreshTrick) setBhabhiTrickSeats(trickStartPlayers);

    const leadSuit = bhabhiPile[0]?.card.suit ?? null;
    const nextHands = bhabhiHands.map((h, i) => (i === seat ? h.filter((c) => c.id !== card.id) : h));
    const nextPile = [...bhabhiPile, {seat, card}];
    playCardSnap(customization.soundEnabled);

    // Did someone fail to follow suit -> THULLA! Keep pile visible briefly so player sees who threw Thulla
    if (leadSuit && card.suit !== leadSuit) {
      const suitPlays = nextPile.filter((p) => p.card.suit === leadSuit);
      suitPlays.sort((a, b) => RANK_POWER[b.card.rank] - RANK_POWER[a.card.rank]);
      const highestHolder = suitPlays[0].seat;

      const pickupCards = nextPile.map((p) => p.card);
      const gatheredHands = nextHands.map((h) => [...h]);
      gatheredHands[highestHolder] = sortHand([...gatheredHands[highestHolder], ...pickupCards]);
      let nextOrder = bhabhiOutOrder.filter((s) => gatheredHands[s].length === 0);
      allSeats.forEach((s) => {
        if (gatheredHands[s].length === 0 && !nextOrder.includes(s)) nextOrder.push(s);
      });

      setBhabhiHands(nextHands);
      setBhabhiPile(nextPile);
      setBhabhiPendingResolve(true);
      setBhabhiHighlightSeat(seat);
      playInvalidBuzz(customization.soundEnabled);
      if (highestHolder === 0) {
        onCharacterReact?.('shock', `Thulla! +${pickupCards.length} cards`, 'Enjoy that pile!');
      } else if (seat === 0) {
        onCharacterReact?.('happy', 'Sent Thulla!', 'Ouch, huge pile!');
      }
      setBanner(
        `THULLA by ${seat === 0 ? playerName : seatLabels[seat]}! ${
          highestHolder === 0 ? 'You' : seatLabels[highestHolder]
        } pick up ${pickupCards.length} cards.`,
      );

      clearTimer();
      timerRef.current = window.setTimeout(() => {
        setBhabhiHands(gatheredHands);
        setBhabhiPile([]);
        setBhabhiOutOrder(nextOrder);
        setBhabhiPendingResolve(false);
        setBhabhiHighlightSeat(null);

        const stillHolding = gatheredHands.filter((h) => h.length > 0);
        if (stillHolding.length <= 1) {
          finishBhabhiSummary(nextOrder, gatheredHands);
          return;
        }
        const nextLead =
          gatheredHands[highestHolder].length > 0
            ? highestHolder
            : findNextActiveBhabhiSeat(highestHolder, gatheredHands);
        setBhabhiTrickSeats(stillHolding.length);
        setBhabhiTurn(nextLead);
      }, 1550);
      return;
    }

    // Complete clean trick: hold visible so players clearly see last card & highest card before sweep
    if (nextPile.length >= trickStartPlayers) {
      const suitPlays = nextPile.filter((p) => p.card.suit === (leadSuit ?? card.suit));
      suitPlays.sort((a, b) => RANK_POWER[b.card.rank] - RANK_POWER[a.card.rank]);
      const highSeat = suitPlays[0].seat;

      let nextOrder = bhabhiOutOrder.filter((s) => nextHands[s].length === 0);
      allSeats.forEach((s) => {
        if (nextHands[s].length === 0 && !nextOrder.includes(s)) nextOrder.push(s);
      });
      setBhabhiHands(nextHands);
      setBhabhiPile(nextPile);
      setBhabhiPendingResolve(true);
      setBhabhiHighlightSeat(highSeat);

      const nextLeadPreview =
        nextHands[highSeat].length > 0 ? highSeat : findNextActiveBhabhiSeat(highSeat, nextHands);
      setBanner(
        `Clean trick · ${highSeat === 0 ? playerName : seatLabels[highSeat]} played highest (${nextLeadPreview === 0 ? 'Your lead next' : `${seatLabels[nextLeadPreview]} leads next`}).`,
      );

      clearTimer();
      timerRef.current = window.setTimeout(() => {
        setBhabhiPile([]);
        setBhabhiOutOrder(nextOrder);
        setBhabhiPendingResolve(false);
        setBhabhiHighlightSeat(null);

        const stillHolding = nextHands.filter((h) => h.length > 0);
        if (stillHolding.length <= 1) {
          finishBhabhiSummary(nextOrder, nextHands);
          return;
        }

        setBhabhiTrickSeats(stillHolding.length);
        setBhabhiTurn(nextLeadPreview);
        if (nextHands[0].length === 0 && bhabhiHands[0].length > 0) {
          onCharacterReact?.('happy', `Out #${nextOrder.indexOf(0) + 1}! Safe!`, 'Still fighting!');
          setBanner(`You finished #${nextOrder.indexOf(0) + 1} (Safe)! Waiting for remaining players to settle Bhabhi...`);
        }
      }, 1550);
      return;
    }

    setBhabhiHands(nextHands);
    setBhabhiPile(nextPile);
    const nextSeat = findNextActiveBhabhiSeat(seat, nextHands);
    setBhabhiTurn(nextSeat);
    setBanner(`${seat === 0 ? playerName : seatLabels[seat]} played ${card.rank}${SUIT_SYMBOL[card.suit]}.`);
  };

  const fastForwardBhabhi = () => {
    clearTimer();
    let curHands = bhabhiHands.map((h) => [...h]);
    let curPile = [...bhabhiPile];
    let curTurn = bhabhiTurn;
    let trickSeats = curPile.length === 0 ? curHands.filter((h) => h.length > 0).length : bhabhiTrickSeats;
    let order = [...bhabhiOutOrder];

    for (let guard = 0; guard < 350; guard++) {
      const stillHolding = curHands.filter((h) => h.length > 0);
      if (stillHolding.length <= 1) break;
      if (curHands[curTurn].length === 0) {
        curTurn = findNextActiveBhabhiSeat(curTurn, curHands);
        continue;
      }
      if (curPile.length === 0) trickSeats = stillHolding.length;
      const hand = curHands[curTurn];
      const lead = curPile[0]?.card.suit ?? null;
      const suited = lead ? hand.filter((c) => c.suit === lead) : hand;
      const pool = suited.length > 0 ? suited : hand;
      const sorted = [...pool].sort((a, b) => RANK_POWER[a.rank] - RANK_POWER[b.rank]);
      const pick = suited.length > 0 ? sorted[0] : sorted[sorted.length - 1];

      curHands[curTurn] = hand.filter((c) => c.id !== pick.id);
      curPile.push({seat: curTurn, card: pick});

      if (lead && pick.suit !== lead) {
        const sp = curPile.filter((p) => p.card.suit === lead).sort((a, b) => RANK_POWER[b.card.rank] - RANK_POWER[a.card.rank]);
        const victim = sp[0].seat;
        curHands[victim] = sortHand([...curHands[victim], ...curPile.map((p) => p.card)]);
        curPile = [];
        order = order.filter((s) => curHands[s].length === 0);
        allSeats.forEach((s) => {
          if (curHands[s].length === 0 && !order.includes(s)) order.push(s);
        });
        curTurn = curHands[victim].length > 0 ? victim : findNextActiveBhabhiSeat(victim, curHands);
      } else if (curPile.length >= trickSeats) {
        const sp = curPile.filter((p) => p.card.suit === (lead ?? pick.suit)).sort((a, b) => RANK_POWER[b.card.rank] - RANK_POWER[a.card.rank]);
        const high = sp[0].seat;
        curPile = [];
        order = order.filter((s) => curHands[s].length === 0);
        allSeats.forEach((s) => {
          if (curHands[s].length === 0 && !order.includes(s)) order.push(s);
        });
        curTurn = curHands[high].length > 0 ? high : findNextActiveBhabhiSeat(high, curHands);
      } else {
        curTurn = findNextActiveBhabhiSeat(curTurn, curHands);
      }
    }
    setBhabhiHands(curHands);
    setBhabhiPile([]);
    setBhabhiOutOrder(order);
    finishBhabhiSummary(order, curHands);
  };

  useEffect(() => {
    if (gameMode !== 'bhabhi' || summary || bhabhiTurn === 0 || bhabhiPendingResolve) return;
    timerRef.current = window.setTimeout(() => {
      const botHand = bhabhiHands[bhabhiTurn] ?? [];
      if (botHand.length === 0) {
        setBhabhiTurn(findNextActiveBhabhiSeat(bhabhiTurn, bhabhiHands));
        return;
      }
      const totalCardsInPlay = bhabhiHands.reduce((s, h) => s + h.length, 0);
      const aceSpades = botHand.find((c) => c.suit === 'spades' && c.rank === 'A');
      if (aceSpades && bhabhiPile.length === 0 && totalCardsInPlay === 52) {
        playBhabhiCard(bhabhiTurn, aceSpades);
        return;
      }
      const lead = bhabhiPile[0]?.card.suit ?? null;
      const suited = lead ? botHand.filter((c) => c.suit === lead) : botHand;
      const pool = suited.length > 0 ? suited : botHand;
      const sorted = [...pool].sort((a, b) => RANK_POWER[a.rank] - RANK_POWER[b.rank]);
      const pick = suited.length > 0 ? sorted[0] : sorted[sorted.length - 1];
      playBhabhiCard(bhabhiTurn, pick);
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, bhabhiTurn, summary, bhabhiPile.length, bhabhiHands, bhabhiPendingResolve]);

  // ── BLUFF (CHEAT) LOOP & MOVES ─────────────────────────────────────
  const findNextActiveBluffSeat = (fromSeat: number, list: Card[][]): number => {
    for (let step = 1; step <= totalPlayers; step++) {
      const cand = (fromSeat + step) % totalPlayers;
      if ((list[cand]?.length ?? 0) > 0) return cand;
    }
    return 0;
  };

  const finalizeBluffSafeSeat = (safeSeat: number, handsSnap: Card[][]) => {
    const nextOrder = bluffOutOrder.includes(safeSeat) ? bluffOutOrder : [...bluffOutOrder, safeSeat];
    setBluffOutOrder(nextOrder);
    setBluffPendingFinalSeat(null);
    setBluffLastClaim(null);
    const stillIn = handsSnap.filter((h) => h.length > 0);
    if (stillIn.length <= 1) {
      const won = handsSnap[0].length === 0;
      playTrumpChime(customization.soundEnabled);
      onMatchComplete(won, 'bluff');
      const rank = nextOrder.indexOf(0) + 1;
      setSummary({
        won,
        headline: won ? `Bluff Cleared (#${Math.max(1, rank)} Out)!` : 'Caught Last With Cards!',
        detail: `Finish order: ${nextOrder.map((s, idx) => `#${idx + 1} ${s === 0 ? playerName : seatLabels[s]}`).join(' · ')}`,
      });
      return;
    }
    if (safeSeat === 0) {
      onCharacterReact?.('happy', `Cleared #${nextOrder.length}!`, 'Watching the rest!');
      setBanner(`You cleared #${nextOrder.length} cleanly! Waiting on remaining players...`);
    } else {
      setBanner(`${seatLabels[safeSeat]} cleared #${nextOrder.length}!`);
    }
    setBluffTurn(findNextActiveBluffSeat(safeSeat, handsSnap));
  };

  const resolveBluffChallenge = (challengerSeat: number) => {
    if (!bluffLastClaim) return;
    const {seat: culpritSeat, claimedRank, actualCards} = bluffLastClaim;
    const wasTruthful = actualCards.every((c) => c.rank === claimedRank);
    const loserSeat = wasTruthful ? challengerSeat : culpritSeat;

    const updated = bluffHands.map((h, i) =>
      i === loserSeat ? sortHand([...h, ...bluffPile]) : h,
    );
    setBluffHands(updated);
    setBluffPile([]);
    setBluffLastClaim(null);
    setBluffPendingFinalSeat(null);
    playInvalidBuzz(customization.soundEnabled);
    if (loserSeat === 0) {
      onCharacterReact?.(
        'shock',
        wasTruthful ? 'Oops, honest play!' : 'Bluff busted!',
        'Pick up the pile!',
      );
    } else {
      onCharacterReact?.('happy', 'Caught the bluff!', 'Busted!');
    }
    setBanner(
      wasTruthful
        ? `Honest play! ${challengerSeat === 0 ? 'You' : seatLabels[challengerSeat]} picked up ${bluffPile.length} cards.`
        : `BLUFF CAUGHT! ${culpritSeat === 0 ? 'You' : seatLabels[culpritSeat]} picked up ${bluffPile.length} cards.`,
    );

    // If culprit had played their last cards honestly, they are now safely out!
    if (wasTruthful && updated[culpritSeat].length === 0) {
      finalizeBluffSafeSeat(culpritSeat, updated);
      return;
    }
    setBluffTurn(wasTruthful ? culpritSeat : challengerSeat);
  };

  useEffect(() => {
    if (gameMode !== 'bluff' || summary) return;

    // Handle pending final-card challenge window when Player 0 emptied hand
    if (bluffPendingFinalSeat === 0 && bluffLastClaim) {
      timerRef.current = window.setTimeout(() => {
        const truthful = bluffLastClaim.actualCards.every((c) => c.rank === bluffLastClaim.claimedRank);
        const challengeChance = truthful ? 0.25 : 0.65;
        if (Math.random() < challengeChance) {
          const botChallenger = findNextActiveBluffSeat(0, bluffHands);
          resolveBluffChallenge(botChallenger);
        } else {
          finalizeBluffSafeSeat(0, bluffHands);
        }
      }, 1200);
      return () => clearTimer();
    }

    if (bluffPendingFinalSeat !== null || bluffTurn === 0) return;

    timerRef.current = window.setTimeout(() => {
      const hand = bluffHands[bluffTurn] ?? [];
      if (bluffLastClaim && bluffLastClaim.seat !== bluffTurn) {
        const myMatch = hand.filter((c) => c.rank === bluffLastClaim.claimedRank).length;
        const impossible = bluffLastClaim.actualCards.length + myMatch > 4;
        const callChance = impossible
          ? 0.96
          : bluffLastClaim.actualCards.length >= 4
            ? 0.58
            : bluffLastClaim.actualCards.length === 3
              ? 0.36
              : bluffLastClaim.seat === 0
                ? 0.24
                : 0.16;
        if (Math.random() < callChance) {
          resolveBluffChallenge(bluffTurn);
          return;
        }
      }
      if (hand.length === 0) {
        setBluffTurn(findNextActiveBluffSeat(bluffTurn, bluffHands));
        return;
      }
      const honest = hand.filter((c) => c.rank === bluffRank).slice(0, 4);
      const others = hand.filter((c) => c.rank !== bluffRank);
      const played =
        honest.length > 0
          ? honest.length < 4 && others.length > 0 && Math.random() < 0.24
            ? [...honest, others[0]].slice(0, 4)
            : honest
          : (() => {
              const cnt =
                hand.length >= 10 && Math.random() < 0.08
                  ? Math.min(4, hand.length)
                  : hand.length >= 7 && Math.random() < 0.16
                    ? Math.min(3, hand.length)
                    : hand.length >= 4 && Math.random() < 0.34
                      ? 2
                      : 1;
              return [...hand].sort(() => Math.random() - 0.5).slice(0, cnt);
            })();

      const nextHands = bluffHands.map((h, i) =>
        i === bluffTurn ? h.filter((c) => !played.some((p) => p.id === c.id)) : h,
      );
      setBluffHands(nextHands);
      setBluffPile((prev) => [...prev, ...played]);
      setBluffLastClaim({seat: bluffTurn, claimedRank: bluffRank, actualCards: played});
      playCardSnap(customization.soundEnabled);

      if (nextHands[bluffTurn].length === 0) {
        setBluffPendingFinalSeat(bluffTurn);
        setBanner(
          `${seatLabels[bluffTurn]} placed their FINAL ${played.length} card(s) claiming "${bluffRank}"! Call Bluff or Let Them Out?`,
        );
        return;
      }

      setBanner(
        `${seatLabels[bluffTurn]} placed ${played.length} card(s) claiming "${bluffRank}". Tap Call Bluff or play next!`,
      );
      setBluffTurn(findNextActiveBluffSeat(bluffTurn, nextHands));
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, bluffTurn, bluffPendingFinalSeat, summary, bluffHands]);

  // ── CHATAAY (MAT COMBO) LOOP & MOVES ───────────────────────────────
  const refillChataaySlots = (
    curMat: Card[],
    curHands: Card[][],
    curDeck: Card[],
    usedHandSeat: number,
    usedHandIds: string[],
    usedMatIds: string[],
  ) => {
    const deck = [...curDeck];
    let nextMat = curMat.filter((c) => !usedMatIds.includes(c.id));
    while (nextMat.length < 4 && deck.length > 0) {
      nextMat.push(deck.shift()!);
    }
    const nextHands = curHands.map((h, s) => {
      if (s !== usedHandSeat) return h;
      const kept = h.filter((c) => !usedHandIds.includes(c.id));
      while (kept.length < 4 && deck.length > 0) {
        kept.push(deck.shift()!);
      }
      return s === 0 ? arrangeHandByStyle(kept, arrangeStyle) : kept;
    });
    return {nextMat, nextHands, nextDeck: deck};
  };

  const concludeChataay = (scores: number[]) => {
    const top = Math.max(...scores);
    const won = scores[0] === top;
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.(
      won ? 'happy' : 'shock',
      won ? `Won Chataay (${scores[0]} pts)!` : `Scored ${scores[0]} pts!`,
      won ? 'Mat Master!' : 'Got top score!',
    );
    onMatchComplete(won, 'chataay');
    setSummary({
      won,
      headline: won ? `Chataay Mat Champion (${scores[0]} pts)!` : `Chataay Complete (Top ${top} pts)`,
      detail: `Scores: ${seatLabels.map((n, i) => `${i === 0 ? playerName : n} ${scores[i]}`).join(' · ')}`,
    });
  };

  const submitChataayCombo = () => {
    if (gameMode !== 'chataay' || chataayTurn !== 0 || summary) return;
    const hCards = (chataayHands[0] ?? []).filter((c) => chataaySelHandIds.includes(c.id));
    const mCards = chataayMat.filter((c) => chataaySelMatIds.includes(c.id));
    if (hCards.length === 0 || mCards.length === 0) {
      playInvalidBuzz(customization.soundEnabled);
      setBanner('Pick at least 1 card from your Hand and 1 card from the Chataay Mat.');
      return;
    }
    const ev = evaluateChataayCombo([...hCards, ...mCards]);
    if (!ev.valid) {
      playInvalidBuzz(customization.soundEnabled);
      onCharacterReact?.('shock', ev.label);
      setBanner(ev.label);
      return;
    }

    const {nextMat, nextHands, nextDeck} = refillChataaySlots(
      chataayMat,
      chataayHands,
      chataayDeck,
      0,
      chataaySelHandIds,
      chataaySelMatIds,
    );
    const nextScores = chataayScores.map((sc, i) => (i === 0 ? sc + ev.points : sc));
    setChataayMat(nextMat);
    setChataayHands(nextHands);
    setChataayDeck(nextDeck);
    setChataayScores(nextScores);
    setChataaySelHandIds([]);
    setChataaySelMatIds([]);
    setChataayPasses(0);
    playTrumpChime(customization.soundEnabled);
    onCharacterReact?.('happy', ev.label, ev.points >= 60 ? 'Huge combo!' : undefined);

    if (nextDeck.length === 0 && nextHands.every((h) => !findBestChataayMove(h, nextMat))) {
      concludeChataay(nextScores);
      return;
    }
    setBanner(`You claimed ${ev.label}!`);
    setChataayTurn(1);
  };

  const passOrRefreshChataay = () => {
    if (gameMode !== 'chataay' || chataayTurn !== 0 || summary) return;
    const nextDeck = [...chataayDeck];
    let nextMat = [...chataayMat];
    if (nextDeck.length > 0 && nextMat.length > 0) {
      nextMat = [...nextMat.slice(1), nextDeck.shift()!];
    }
    const nextPasses = chataayPasses + 1;
    setChataayMat(nextMat);
    setChataayDeck(nextDeck);
    setChataaySelHandIds([]);
    setChataaySelMatIds([]);
    setChataayPasses(nextPasses);
    playCardSnap(customization.soundEnabled);
    if (nextDeck.length === 0 && nextPasses >= 4) {
      concludeChataay(chataayScores);
      return;
    }
    setBanner('Refreshed 1 Chataay Mat card & passed turn.');
    setChataayTurn(1);
  };

  useEffect(() => {
    if (gameMode !== 'chataay' || summary || chataayTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const botHand = chataayHands[chataayTurn] ?? [];
      const move = findBestChataayMove(botHand, chataayMat);
      if (move) {
        const {nextMat, nextHands, nextDeck} = refillChataaySlots(
          chataayMat,
          chataayHands,
          chataayDeck,
          chataayTurn,
          move.handCards.map((c) => c.id),
          move.matCards.map((c) => c.id),
        );
        const nextScores = chataayScores.map((sc, i) =>
          i === chataayTurn ? sc + move.evalResult.points : sc,
        );
        setChataayMat(nextMat);
        setChataayHands(nextHands);
        setChataayDeck(nextDeck);
        setChataayScores(nextScores);
        setChataayPasses(0);
        playCardSnap(customization.soundEnabled);
        if (nextDeck.length === 0 && nextHands.every((h) => !findBestChataayMove(h, nextMat))) {
          concludeChataay(nextScores);
          return;
        }
        setBanner(`${seatLabels[chataayTurn]} claimed ${move.evalResult.label}.`);
        setChataayTurn((chataayTurn + 1) % totalPlayers);
      } else {
        const nextDeck = [...chataayDeck];
        let nextMat = [...chataayMat];
        if (nextDeck.length > 0 && nextMat.length > 0) {
          nextMat = [...nextMat.slice(1), nextDeck.shift()!];
        }
        const nextPasses = chataayPasses + 1;
        setChataayMat(nextMat);
        setChataayDeck(nextDeck);
        setChataayPasses(nextPasses);
        if (nextDeck.length === 0 && nextPasses >= totalPlayers) {
          concludeChataay(chataayScores);
          return;
        }
        setBanner(`${seatLabels[chataayTurn]} had no combo and refreshed the mat.`);
        setChataayTurn((chataayTurn + 1) % totalPlayers);
      }
    }, 1150);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, chataayTurn, summary, chataayHands, chataayMat]);

  // ── ANDAR BAHAR DEAL STEP ──────────────────────────────────────────
  const dealAndarBaharStep = () => {
    if (!abJoker || abDeck.length === 0 || summary) return;
    const nextDeck = [...abDeck];
    const drawn = nextDeck.shift()!;
    const side = abNextSide;
    setAbDeck(nextDeck);
    if (side === 'andar') {
      setAbAndar((prev) => [...prev, drawn]);
    } else {
      setAbBahar((prev) => [...prev, drawn]);
    }
    setAbNextSide(side === 'andar' ? 'bahar' : 'andar');
    playCardSnap(customization.soundEnabled);

    if (drawn.rank === abJoker.rank) {
      setAbDealing(false);
      const won = side === abBetSide;
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.(
        won ? 'happy' : 'shock',
        won ? `${abBetSide.toUpperCase()} hit!` : 'Wrong side!',
        won ? 'Spot on call!' : 'Better luck next deal!',
      );
      onMatchComplete(won, 'andarbahar', won ? abStake : -abStake);
      setSummary({
        won,
        headline: `${side === 'andar' ? 'Andar' : 'Bahar'} Matched ${abJoker.rank}!`,
        detail: won
          ? `Your ${abBetSide.toUpperCase()} pick won +${abStake} chips!`
          : `${side.toUpperCase()} hit first (you picked ${abBetSide.toUpperCase()}).`,
      });
    } else {
      setBanner(
        `Dealt ${drawn.rank}${SUIT_SYMBOL[drawn.suit]} to ${
          side === 'andar' ? 'Andar' : 'Bahar'
        }. Still hunting ${abJoker.rank}!`,
      );
    }
  };

  useEffect(() => {
    if (gameMode !== 'andarbahar' || !abDealing || summary) return;
    timerRef.current = window.setTimeout(dealAndarBaharStep, 680);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, abDealing, abDeck.length, summary]);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-white/10 text-xs">
        <span className="font-medium text-white/90">{banner}</span>
        {gameMode === 'teenpatti' && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Pot: {tpPot} · Chips: {chips}
          </span>
        )}
        {gameMode === 'rummy' && rummyAnalysis && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Wild: {rummyWildRank}s · Pure Seq: {rummyAnalysis.pureSequences.length} · Deadwood:{' '}
            {rummyAnalysis.deadwoodPoints} pts
          </span>
        )}
        {gameMode === 'andarbahar' && (
          <span className="text-[#F3D785] font-semibold tabular-nums">
            Chips: {chips} · Stake: {abStake}
          </span>
        )}
      </div>

      {/* ─── 1. TEEN PATTI ──────────────────────────────────────────────── */}
      {gameMode === 'teenpatti' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="inline-flex p-0.5 bg-black/30 rounded-lg border border-white/10">
              {(['classic', 'muflis', 'ak47', 'hukam'] as TeenPattiVariant[]).map((v) => (
                <button
                  key={v}
                  type="button"
                  onClick={() => {
                    setTpVariant(v);
                    setBanner(
                      v === 'hukam'
                        ? `Teen Patti Hukam mode: all ${tpHukamRank}s act as Wild Jokers!`
                        : `Teen Patti variation set to ${v.toUpperCase()}.`,
                    );
                  }}
                  className={`px-3 py-1 text-xs font-semibold rounded-md uppercase cursor-pointer ${
                    tpVariant === v ? 'bg-[#EED27E] text-[#1A1306]' : 'text-slate-300'
                  }`}
                >
                  {v}
                </button>
              ))}
            </div>
            <span className="text-xs text-white/75">
              {tpSeen
                ? `Your Hand: ${evaluateTeenPattiHand(tpHands[0], tpVariant, tpHukamRank).label}`
                : tpVariant === 'hukam'
                  ? `Hukam Wild: ${tpHukamRank}s · Playing Blind`
                  : 'Playing Blind (2x cheaper Chaal!)'}
            </span>
          </div>

          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length <= 2 ? 'grid-cols-2' : rivalSeats.length === 3 ? 'grid-cols-3' : 'grid-cols-2 sm:grid-cols-5'}`}>
            {rivalSeats.map((seat) => (
              <div
                key={seat}
                className={`p-2.5 rounded-xl border ${
                  tpPacked[seat] ? 'bg-black/20 border-white/5 opacity-55' : 'bg-black/30 border-white/15'
                }`}
              >
                <div className="font-semibold mb-1.5">{seatLabels[seat]}</div>
                <div className="flex justify-center -space-x-4">
                  {(tpHands[seat] ?? []).map((c) => (
                    <PlayingCard
                      key={c.id}
                      card={c}
                      faceDown={!tpRevealedAll || tpPacked[seat]}
                      cardBack={customization.cardBack}
                      cardFace={customization.cardFace}
                      size="sm"
                    />
                  ))}
                </div>
                <div className="mt-1.5 text-[11px] text-emerald-100/75">
                  {tpPacked[seat]
                    ? 'Packed'
                    : tpRevealedAll
                      ? evaluateTeenPattiHand(tpHands[seat] ?? [], tpVariant, tpHukamRank).label
                      : 'Active'}
                </div>
              </div>
            ))}
          </div>

          <div className="py-4 flex flex-col items-center gap-3 border-t border-white/10">
            <div className="flex items-center justify-center gap-3">
              {tpHands[0].map((c, idx) => (
                <PlayingCard
                  key={c.id}
                  card={c}
                  faceDown={!tpSeen}
                  cardBack={customization.cardBack}
                  cardFace={customization.cardFace}
                  largeIndex={customization.largeIndex}
                  roundedCorners={customization.roundedCorners}
                  size="lg"
                  dealIndex={idx}
                  onClick={() => setTpSeen(true)}
                  onSwipeUp={() => setTpSeen(true)}
                  onLongPress={() => {
                    if (tpSeen) {
                      onHoldRule(
                        `${evaluateTeenPattiHand(tpHands[0], tpVariant, tpHukamRank).label} · ${describeCardInGame(
                          c,
                          'teenpatti',
                          'spades',
                          'spades',
                          true,
                        )}`,
                      );
                    } else {
                      onHoldRule('Blind Cards · Tap or slide up to See your 3 Patti hand.');
                    }
                  }}
                />
              ))}
            </div>

            {!summary && (
              <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
                {!tpSeen && (
                  <button
                    type="button"
                    onClick={() => setTpSeen(true)}
                    className="px-4 py-2 rounded-xl bg-white/15 border border-white/25 text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
                  >
                    <Eye className="w-3.5 h-3.5" />
                    See Cards
                  </button>
                )}
                <button
                  type="button"
                  onClick={handleTeenPattiChaal}
                  className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
                >
                  {tpSeen ? `Chaal (${tpStake * 2})` : `Blind (${tpStake})`}
                </button>
                <button
                  type="button"
                  onClick={handleTeenPattiShow}
                  className="px-5 py-2 rounded-xl bg-emerald-400 text-slate-950 text-xs font-bold cursor-pointer"
                >
                  Showdown
                </button>
                <button
                  type="button"
                  onClick={() => {
                    onMatchComplete(false, 'teenpatti', -tpStake);
                    setSummary({
                      won: false,
                      headline: 'You Packed',
                      detail: 'Saved remaining chips for the next Teen Patti deal.',
                    });
                  }}
                  className="px-4 py-2 rounded-xl bg-black/40 border border-white/15 text-xs font-semibold text-slate-200 cursor-pointer"
                >
                  Pack
                </button>
              </div>
            )}
          </div>
        </div>
      )}

      {/* ─── 2. INDIAN RUMMY (13-CARD) ──────────────────────────────────── */}
      {gameMode === 'rummy' && rummyAnalysis && (
        <div className="space-y-4">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length === 1 ? 'grid-cols-1 max-w-xs mx-auto' : rivalSeats.length === 2 ? 'grid-cols-2' : rivalSeats.length === 3 ? 'grid-cols-3' : 'grid-cols-2 sm:grid-cols-5'}`}>
            {rivalSeats.map((seat) => (
              <div
                key={seat}
                className={`rounded-xl px-2 py-1.5 border ${
                  rummyPhase === 'bot' ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 tabular-nums">{rummyOppHands[seat - 1]?.length ?? 13} cards</div>
              </div>
            ))}
          </div>

          <div className="py-4 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-center gap-6">
            <div className="flex flex-col items-center gap-1.5">
              <PlayingCard
                faceDown
                cardBack={customization.cardBack}
                size="md"
                onClick={() => rummyDraw(false)}
                onSwipeUp={() => rummyDraw(false)}
              />
              <span className="text-xs text-white/80">Closed Stock ({rummyDeck.length})</span>
            </div>

            {rummyDiscard.length > 0 && (() => {
              const topDiscard = rummyDiscard[rummyDiscard.length - 1];
              const topDiscardLocked = topDiscard.rank === rummyWildRank && !rummyOpeningDiscard;
              return (
                <div className="flex flex-col items-center gap-1.5">
                  <PlayingCard
                    card={topDiscard}
                    cardFace={customization.cardFace}
                    size="md"
                    onClick={() => rummyDraw(true)}
                  />
                  <span className={topDiscardLocked ? 'text-xs text-amber-300 font-semibold' : 'text-xs text-white/80'}>
                    {topDiscardLocked ? 'Wild (Locked)' : 'Open Discard'}
                  </span>
                </div>
              );
            })()}

            <div className="px-4 py-3 rounded-xl bg-black/35 border border-[#EED27E]/40 text-xs space-y-1">
              <div className="font-semibold text-[#F3D785]">Cut Wild Joker: {rummyWildRank}</div>
              <div>Pure Sequences: {rummyAnalysis.pureSequences.length} (Need ≥ 1)</div>
              <div>Impure Seq: {rummyAnalysis.impureSequences.length} · Sets: {rummyAnalysis.sets.length}</div>
              <div>Deadwood: {rummyAnalysis.deadwoodPoints} pts</div>
            </div>
          </div>

          <div className="space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="font-semibold">
                {rummyPhase === 'draw'
                  ? 'Step 1: Tap Stock or Open Discard to draw 1 card'
                  : rummyPhase === 'discard'
                    ? 'Step 2: Tap or Slide Up 1 card from your hand to discard'
                    : totalPlayers > 2
                      ? 'Rivals playing...'
                      : `${seatLabels[1]} playing...`}
              </span>
              <div className="flex flex-wrap items-center gap-2">
                <ArrangeHandBar
                  styles={['sets', 'sequences', 'color']}
                  activeStyle={arrangeStyle}
                  onArrange={(style) => {
                    setArrangeStyle(style);
                    setRummyHand((h) => arrangeHandByStyle(h, style));
                    playCardSnap(customization.soundEnabled);
                    triggerHaptic('tap', customization.hapticsEnabled);
                  }}
                />
                {(() => {
                  const winningDrop =
                    rummyHand.length === 14
                      ? rummyHand
                          .filter((c) => analyzeRummyHand(rummyHand.filter((x) => x.id !== c.id), rummyWildRank).canDeclare)
                          .sort((a, b) => {
                            const aw = a.rank === rummyWildRank ? 1 : 0;
                            const bw = b.rank === rummyWildRank ? 1 : 0;
                            if (aw !== bw) return aw - bw;
                            return rummyCardPoints(b.rank) - rummyCardPoints(a.rank);
                          })[0] ?? null
                      : null;
                  const canDeclareNow = rummyAnalysis.canDeclare || winningDrop !== null;
                  return (
                    <button
                      type="button"
                      disabled={!canDeclareNow}
                      onClick={() => {
                        if (winningDrop) {
                          setRummyHand((prev) => prev.filter((c) => c.id !== winningDrop.id));
                          setRummyDiscard((prev) => [...prev, winningDrop]);
                          setRummyOpeningDiscard(false);
                        }
                        playTrumpChime(customization.soundEnabled);
                        onMatchComplete(true, 'rummy');
                        const declaredMyHand = winningDrop
                          ? rummyHand.filter((c) => c.id !== winningDrop.id)
                          : rummyHand;
                        setSummary({
                          won: true,
                          headline: 'Valid Rummy Declaration!',
                          detail: winningDrop
                            ? `Dropped ${winningDrop.rank}${SUIT_SYMBOL[winningDrop.suit]} · All 13 cards melded into valid Sequences and Sets.`
                            : 'All 13 cards melded into valid Sequences and Sets.',
                          showdownHands: buildRummyShowdown(declaredMyHand, rummyOppHands, 0),
                        });
                      }}
                      className="px-3 py-1 rounded-lg bg-emerald-400 text-slate-950 disabled:opacity-40 text-xs font-bold inline-flex items-center gap-1 cursor-pointer whitespace-nowrap shrink-0"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      {winningDrop ? `Declare (Drop ${winningDrop.rank}${SUIT_SYMBOL[winningDrop.suit]})` : 'Declare'}
                    </button>
                  );
                })()}
              </div>
            </div>

            <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
              {rummyHand.map((card, idx) => (
                <div key={card.id} className="relative shrink-0">
                <PlayingCard
                  card={card}
                  cardFace={customization.cardFace}
                  largeIndex={customization.largeIndex}
                  roundedCorners={customization.roundedCorners}
                  playable={rummyPhase === 'discard'}
                  dealIndex={idx}
                  onClick={() => rummyDiscardCard(card)}
                  onSwipeUp={() => rummyDiscardCard(card)}
                  onLongPress={() => {
                    triggerHaptic('tap', customization.hapticsEnabled);
                    onHoldRule(
                      `${card.rank === rummyWildRank ? 'WILD JOKER! · ' : ''}${describeCardInGame(
                        card,
                        'rummy',
                        'spades',
                        'spades',
                        true,
                      )}`,
                    );
                  }}
                />
                  {card.rank === rummyWildRank && (
                    <span className="pointer-events-none absolute left-1 bottom-1 px-1 py-0.5 rounded bg-amber-400 text-stone-950 border border-amber-950/60 text-[8px] font-black leading-none tracking-tight">
                      JKR
                    </span>
                  )}
                  {rummyConfirmDiscardId === card.id && (
                    <span className="pointer-events-none absolute left-1 -top-2.5 px-1 py-0.5 rounded bg-amber-400 text-stone-950 border border-black/50 text-[8px] font-black leading-none">
                      AGAIN?
                    </span>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {/* ─── 3. SATTE PE SATTA (BADAM SATTI) ────────────────────────────── */}
      {gameMode === 'sattepesatta' && (
        <div className="space-y-4">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length <= 2 ? 'grid-cols-2' : rivalSeats.length === 3 ? 'grid-cols-3' : 'grid-cols-2 sm:grid-cols-5'}`}>
            {rivalSeats.map((seat) => (
              <div
                key={seat}
                className={`rounded-xl px-2 py-2 border ${
                  satteTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 tabular-nums">{satteHands[seat]?.length ?? 0} cards</div>
              </div>
            ))}
          </div>

          {/* 4 Suit Chains A..7..K */}
          <div className="p-3 sm:p-4 rounded-2xl bg-black/30 border border-white/10 space-y-2">
            {SUITS.map((suit) => {
              const slot = satteLayout[suit];
              return (
                <div key={suit} className="flex items-center gap-1.5 overflow-x-auto py-0.5">
                  <span
                    className={`w-6 text-center text-sm font-bold shrink-0 ${
                      suit === 'hearts' || suit === 'diamonds' ? 'text-rose-400' : 'text-slate-200'
                    }`}
                  >
                    {SUIT_SYMBOL[suit]}
                  </span>
                  {ORDERED_SATTE_RANKS.map((r, i) => {
                    const num = i + 1;
                    const placed = slot ? num >= slot.low && num <= slot.high : false;
                    return (
                      <div
                        key={r}
                        className={`w-7 h-9 rounded text-[11px] font-bold flex items-center justify-center shrink-0 border ${
                          placed
                            ? 'bg-[#FDFBF5] text-slate-900 border-amber-400'
                            : num === 7
                              ? 'border-dashed border-[#EED27E]/60 text-[#EED27E]/70 bg-black/25'
                              : 'border-white/10 text-white/25 bg-black/20'
                        }`}
                      >
                        {r}
                      </div>
                    );
                  })}
                </div>
              );
            })}
          </div>

          <div className="space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="font-semibold">
                {playerName} {satteTurn === 0 ? '· Your Turn' : `· Waiting on ${seatLabels[satteTurn]}`}
              </span>
              <div className="flex flex-wrap items-center gap-2">
                <ArrangeHandBar
                  styles={['color', 'sequences']}
                  activeStyle={arrangeStyle}
                  onArrange={(style) => {
                    setArrangeStyle(style);
                    setSatteHands((prev) =>
                      prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                    );
                    playCardSnap(customization.soundEnabled);
                    triggerHaptic('tap', customization.hapticsEnabled);
                  }}
                />
                {satteTurn === 0 &&
                  satteHands[0].length > 0 &&
                  !satteHands[0].some((c) => isLegalSatteMove(c, satteLayout, satteHearts7Placed)) && (
                    <button
                      type="button"
                      onClick={() => {
                        setBanner('You passed (no matching sequence card).');
                        onCharacterReact?.('shock', 'Stuck — passing!');
                        setSatteTurn(findNextActiveSatteSeat(0, satteHands));
                      }}
                      className="px-3.5 py-1.5 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold cursor-pointer whitespace-nowrap shrink-0"
                    >
                      Pass Turn
                    </button>
                  )}
              </div>
            </div>
            {satteHands[0].length === 0 && !summary ? (
              <div className="p-4 rounded-2xl bg-emerald-500/15 border border-emerald-400/50 flex flex-wrap items-center justify-between gap-3">
                <div className="text-xs">
                  <div className="font-bold text-emerald-200">
                    You Finished #{Math.max(1, satteOutOrder.indexOf(0) + 1)}!
                  </div>
                  <div className="text-white/80">Waiting for remaining players to settle 2nd–4th places...</div>
                </div>
                <button
                  type="button"
                  onClick={fastForwardSatte}
                  className="px-3.5 py-2 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold cursor-pointer whitespace-nowrap"
                >
                  ⚡ Fast-Forward Podium
                </button>
              </div>
            ) : (
              <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
                {satteHands[0].map((card, idx) => {
                  const isTurn = satteTurn === 0 && !summary;
                  const legal = isLegalSatteMove(card, satteLayout, satteHearts7Placed);
                  return (
                    <PlayingCard
                      key={card.id}
                      card={card}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      roundedCorners={customization.roundedCorners}
                      playable={isTurn && legal}
                      dimmed={isTurn && !legal}
                      dealIndex={idx}
                      onClick={() => isTurn && legal && placeSatteCard(0, card)}
                      onSwipeUp={() => isTurn && legal && placeSatteCard(0, card)}
                      onLongPress={() => {
                        triggerHaptic('tap', customization.hapticsEnabled);
                        onHoldRule(describeCardInGame(card, 'sattepesatta', 'hearts', 'hearts', legal));
                      }}
                    />
                  );
                })}
              </div>
            )}
          </div>
        </div>
      )}

      {/* ─── 4. BHABHI (THULLA / GET AWAY) ──────────────────────────────── */}
      {gameMode === 'bhabhi' && (
        <div className="space-y-4">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length <= 2 ? 'grid-cols-2' : rivalSeats.length === 3 ? 'grid-cols-3' : 'grid-cols-2 sm:grid-cols-5'}`}>
            {rivalSeats.map((seat) => {
              const outRank = bhabhiOutOrder.indexOf(seat);
              return (
                <div
                  key={seat}
                  className={`rounded-xl px-2 py-2 border ${
                    bhabhiTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                  }`}
                >
                  <div className="font-semibold truncate">{seatLabels[seat]}</div>
                  <div className="text-white/75 tabular-nums">
                    {bhabhiHands[seat]?.length === 0
                      ? `Safe #${outRank >= 0 ? outRank + 1 : '✓'}`
                      : `${bhabhiHands[seat]?.length ?? 0} cards`}
                  </div>
                </div>
              );
            })}
          </div>

          <div className="py-6 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-center gap-3 min-h-[140px]">
            {bhabhiPile.length === 0 ? (
              <p className="text-xs text-white/65">
                {bhabhiTurn === 0 ? 'Lead any card (♠A on opening round).' : `Waiting for ${seatLabels[bhabhiTurn]}...`}
              </p>
            ) : (
              bhabhiPile.map((p, idx) => {
                const isLatest = idx === bhabhiPile.length - 1;
                const isHighlight =
                  bhabhiHighlightSeat !== null ? bhabhiHighlightSeat === p.seat : isLatest;
                return (
                  <div key={p.card.id} className="flex flex-col items-center gap-1">
                    <PlayingCard
                      card={p.card}
                      cardFace={customization.cardFace}
                      size="md"
                      entryDirection={getSeatEntryDirection(p.seat, totalPlayers)}
                      isLatestPlay={isHighlight}
                    />
                    <span
                      className={`text-[11px] font-semibold ${
                        isHighlight ? 'text-[#F3D785]' : 'text-white/75'
                      }`}
                    >
                      {p.seat === 0 ? playerName : seatLabels[p.seat]}
                      {bhabhiHighlightSeat === p.seat
                        ? ' · High'
                        : !bhabhiPendingResolve && isLatest
                          ? ' · Latest'
                          : ''}
                    </span>
                  </div>
                );
              })
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs pt-1">
            <span className="font-semibold">
              {playerName}{' '}
              {bhabhiHands[0].length === 0
                ? `· Safe (#${Math.max(1, bhabhiOutOrder.indexOf(0) + 1)} Out)`
                : bhabhiTurn === 0
                  ? '· Your Turn'
                  : `· Waiting on ${seatLabels[bhabhiTurn]}`}
            </span>
            <ArrangeHandBar
              styles={['color', 'rank']}
              activeStyle={arrangeStyle}
              onArrange={(style) => {
                setArrangeStyle(style);
                setBhabhiHands((prev) =>
                  prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                );
                playCardSnap(customization.soundEnabled);
                triggerHaptic('tap', customization.hapticsEnabled);
              }}
            />
          </div>

          {bhabhiHands[0].length === 0 && !summary ? (
            <div className="p-4 rounded-2xl bg-emerald-500/15 border border-emerald-400/50 flex flex-wrap items-center justify-between gap-3">
              <div className="text-xs">
                <div className="font-bold text-emerald-200">
                  You Got Away #{Math.max(1, bhabhiOutOrder.indexOf(0) + 1)} (Safe)!
                </div>
                <div className="text-white/80">
                  Waiting for the remaining {bhabhiHands.filter((h) => h.length > 0).length} players to settle who gets stuck as Bhabhi...
                </div>
              </div>
              <button
                type="button"
                onClick={fastForwardBhabhi}
                className="px-3.5 py-2 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold cursor-pointer whitespace-nowrap"
              >
                ⚡ Fast-Forward Remaining
              </button>
            </div>
          ) : (
            <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
              {bhabhiHands[0].map((card, idx) => {
                const totalInPlay = bhabhiHands.reduce((s, h) => s + h.length, 0);
                const mustLeadAce =
                  totalInPlay === 52 &&
                  bhabhiPile.length === 0 &&
                  bhabhiHands[0].some((c) => c.suit === 'spades' && c.rank === 'A');
                const lead = bhabhiPile[0]?.card.suit ?? null;
                const mustFollow = lead ? bhabhiHands[0].some((c) => c.suit === lead) : false;
                const isTurn = bhabhiTurn === 0 && !bhabhiPendingResolve && !summary;
                const legal = mustLeadAce
                  ? card.suit === 'spades' && card.rank === 'A'
                  : !mustFollow || card.suit === lead;
                return (
                  <PlayingCard
                    key={card.id}
                    card={card}
                    cardFace={customization.cardFace}
                    largeIndex={customization.largeIndex}
                    roundedCorners={customization.roundedCorners}
                    playable={isTurn && legal}
                    dimmed={isTurn && !legal}
                    dealIndex={idx}
                    onClick={() => isTurn && legal && playBhabhiCard(0, card)}
                    onSwipeUp={() => isTurn && legal && playBhabhiCard(0, card)}
                    onLongPress={() => {
                      triggerHaptic('tap', customization.hapticsEnabled);
                      onHoldRule(describeCardInGame(card, 'bhabhi', 'spades', lead ?? 'spades', legal));
                    }}
                  />
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* ─── 5. BLUFF (CHEAT) ───────────────────────────────────────────── */}
      {gameMode === 'bluff' && (
        <div className="space-y-4">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length <= 2 ? 'grid-cols-2' : rivalSeats.length === 3 ? 'grid-cols-3' : 'grid-cols-2 sm:grid-cols-5'}`}>
            {rivalSeats.map((seat) => (
              <div
                key={seat}
                className={`rounded-xl px-2 py-2 border ${
                  bluffTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 tabular-nums">
                  {bluffHands[seat]?.length === 0 && bluffPendingFinalSeat !== seat
                    ? 'Safe!'
                    : `${bluffHands[seat]?.length ?? 0} cards`}
                </div>
              </div>
            ))}
          </div>

          <div className="p-4 rounded-2xl bg-black/25 border border-white/10 flex flex-col items-center gap-3">
            <div className="text-xs font-semibold text-[#F3D785] tabular-nums">
              Pile Size: {bluffPile.length} cards · Active Rank: {bluffRank}
            </div>
            {bluffPile.length > 0 && (
              <div className="flex flex-col items-center gap-1.5">
                <PlayingCard
                  key={`bluff-${bluffPile.length}`}
                  faceDown
                  cardBack={customization.cardBack}
                  size="md"
                  entryDirection={
                    bluffLastClaim ? getSeatEntryDirection(bluffLastClaim.seat, totalPlayers) : 'deck'
                  }
                  isLatestPlay={Boolean(bluffLastClaim)}
                />
                {bluffLastClaim && (
                  <span className="text-[11px] font-semibold text-[#F3D785]">
                    Played by {bluffLastClaim.seat === 0 ? playerName : seatLabels[bluffLastClaim.seat]} · Claimed {bluffLastClaim.claimedRank}
                  </span>
                )}
              </div>
            )}
            {bluffLastClaim && bluffLastClaim.seat !== 0 && !summary && (
              <div className="flex flex-wrap items-center justify-center gap-2">
                <button
                  type="button"
                  onClick={() => resolveBluffChallenge(0)}
                  className="px-4 py-2 rounded-xl bg-rose-500 text-white text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
                >
                  <AlertTriangle className="w-3.5 h-3.5" />
                  Call Bluff on {seatLabels[bluffLastClaim.seat]}!
                </button>
                {bluffPendingFinalSeat === bluffLastClaim.seat && (
                  <button
                    type="button"
                    onClick={() => finalizeBluffSafeSeat(bluffLastClaim.seat, bluffHands)}
                    className="px-4 py-2 rounded-xl bg-white/15 text-white text-xs font-semibold cursor-pointer"
                  >
                    Accept & Let Out
                  </button>
                )}
              </div>
            )}
          </div>

          {bluffTurn === 0 && bluffHands[0].length > 0 && bluffPendingFinalSeat === null && !summary && (
            <div className="flex flex-wrap items-center justify-between gap-2 bg-black/30 p-3 rounded-xl border border-white/10">
              <div className="flex items-center gap-2 text-xs">
                <span>Claim Rank:</span>
                <select
                  value={bluffRank}
                  onChange={(e) => setBluffRank(e.target.value as Rank)}
                  className="bg-[#09271D] text-white border border-white/20 rounded-lg px-2 py-1 text-xs"
                >
                  {RANKS.map((r) => (
                    <option key={r} value={r}>
                      {r}
                    </option>
                  ))}
                </select>
              </div>
              <button
                type="button"
                disabled={bluffSelectedIds.length === 0}
                onClick={() => {
                  const chosen = bluffHands[0].filter((c) => bluffSelectedIds.includes(c.id));
                  if (chosen.length === 0) return;
                  const nextHands = bluffHands.map((h, i) =>
                    i === 0 ? h.filter((c) => !bluffSelectedIds.includes(c.id)) : h,
                  );
                  setBluffHands(nextHands);
                  setBluffPile((prev) => [...prev, ...chosen]);
                  setBluffLastClaim({seat: 0, claimedRank: bluffRank, actualCards: chosen});
                  setBluffSelectedIds([]);
                  playCardSnap(customization.soundEnabled);
                  if (nextHands[0].length === 0) {
                    setBluffPendingFinalSeat(0);
                    setBanner(`You placed your FINAL ${chosen.length} card(s) as ${bluffRank}! Checking for challenges...`);
                    return;
                  }
                  setBluffTurn(findNextActiveBluffSeat(0, nextHands));
                  setBanner(`You claimed ${chosen.length}× ${bluffRank}.`);
                }}
                className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] disabled:opacity-40 text-xs font-bold cursor-pointer"
              >
                Play {bluffSelectedIds.length || ''} Claimed as {bluffRank}
              </button>
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs pt-1">
            <span className="font-semibold">
              {playerName} ({bluffHands[0]?.length ?? 0} cards)
            </span>
            <ArrangeHandBar
              styles={['sets', 'rank', 'color']}
              activeStyle={arrangeStyle}
              onArrange={(style) => {
                setArrangeStyle(style);
                setBluffHands((prev) =>
                  prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                );
                playCardSnap(customization.soundEnabled);
                triggerHaptic('tap', customization.hapticsEnabled);
              }}
            />
          </div>

          {bluffHands[0].length === 0 && bluffPendingFinalSeat !== 0 && !summary ? (
            <div className="p-4 rounded-2xl bg-emerald-500/15 border border-emerald-400/50 text-xs">
              <div className="font-bold text-emerald-200">
                You Cleared #{Math.max(1, bluffOutOrder.indexOf(0) + 1)} (Safe)!
              </div>
              <div className="text-white/80 mt-0.5">
                Waiting on remaining players — you can still watch their claims unfold!
              </div>
            </div>
          ) : (
            <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
              {bluffHands[0].map((card, idx) => {
                const isSel = bluffSelectedIds.includes(card.id);
                return (
                  <PlayingCard
                    key={card.id}
                    card={card}
                    cardFace={customization.cardFace}
                    largeIndex={customization.largeIndex}
                    roundedCorners={customization.roundedCorners}
                    playable={bluffTurn === 0 && bluffPendingFinalSeat === null}
                    selected={isSel}
                    dealIndex={idx}
                    onClick={() => {
                      if (bluffTurn !== 0 || bluffPendingFinalSeat !== null) return;
                      setBluffSelectedIds((prev) =>
                        prev.includes(card.id)
                          ? prev.filter((id) => id !== card.id)
                          : prev.length < 4
                            ? [...prev, card.id]
                            : prev,
                      );
                    }}
                    onLongPress={() => {
                      triggerHaptic('tap', customization.hapticsEnabled);
                      onHoldRule(describeCardInGame(card, 'bluff', 'spades', 'spades', true));
                    }}
                  />
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* ─── 6. CHATAAY (MAT COMBO) ────────────────────────────────────── */}
      {gameMode === 'chataay' && (() => {
        const previewSel = [
          ...(chataayHands[0] ?? []).filter((c) => chataaySelHandIds.includes(c.id)),
          ...chataayMat.filter((c) => chataaySelMatIds.includes(c.id)),
        ];
        const previewEval =
          chataaySelHandIds.length > 0 && chataaySelMatIds.length > 0
            ? evaluateChataayCombo(previewSel)
            : null;
        return (
          <div className="space-y-4">
            <div className={`grid gap-2 text-center text-xs ${totalPlayers === 2 ? 'grid-cols-2' : totalPlayers === 3 ? 'grid-cols-3' : 'grid-cols-4'}`}>
              {allSeats.map((seat) => (
                <div
                  key={seat}
                  className={`rounded-xl px-2 py-2 border ${
                    chataayTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                  }`}
                >
                  <div className="font-semibold truncate">{seat === 0 ? playerName : seatLabels[seat]}</div>
                  <div className="text-[#F3D785] font-bold tabular-nums">{chataayScores[seat] ?? 0} pts</div>
                </div>
              ))}
            </div>

            <div className="p-4 rounded-2xl bg-black/30 border border-[#EED27E]/35 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <span className="font-semibold text-[#F3D785]">
                  Central Chataay Mat · Stock ({chataayDeck.length})
                </span>
                <span className="text-white/75">
                  Trail 100 · Pure Seq 60 · Seq 40 · Color 20 · Pair 10
                </span>
              </div>
              <div className="flex flex-wrap items-center justify-center gap-3">
                {chataayMat.map((card, idx) => {
                  const sel = chataaySelMatIds.includes(card.id);
                  return (
                    <PlayingCard
                      key={card.id}
                      card={card}
                      cardFace={customization.cardFace}
                      largeIndex={customization.largeIndex}
                      playable={chataayTurn === 0 && !summary}
                      selected={sel}
                      dealIndex={idx}
                      size="md"
                      onClick={() => {
                        if (chataayTurn !== 0 || summary) return;
                        setChataaySelMatIds((prev) =>
                          prev.includes(card.id)
                            ? prev.filter((id) => id !== card.id)
                            : prev.length < 2
                              ? [...prev, card.id]
                              : prev,
                        );
                      }}
                      onLongPress={() =>
                        onHoldRule(describeCardInGame(card, 'chataay', 'spades', 'spades', true))
                      }
                    />
                  );
                })}
              </div>
              {chataayTurn === 0 && !summary && (
                <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
                  <button
                    type="button"
                    disabled={!previewEval?.valid}
                    onClick={submitChataayCombo}
                    className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] disabled:opacity-40 text-xs font-bold cursor-pointer"
                  >
                    {previewEval?.valid
                      ? `Claim ${previewEval.label}`
                      : 'Select 1–2 Hand + 1–2 Mat Cards'}
                  </button>
                  <button
                    type="button"
                    onClick={passOrRefreshChataay}
                    className="px-3.5 py-2 rounded-xl bg-white/10 border border-white/15 text-xs font-semibold text-white cursor-pointer"
                  >
                    Refresh Mat & Pass
                  </button>
                </div>
              )}
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 text-xs pt-1">
              <span className="font-semibold">
                {playerName} {chataayTurn === 0 ? '· Pick 1–2 Hand cards' : `· Waiting on ${seatLabels[chataayTurn]}`}
              </span>
              <ArrangeHandBar
                styles={['sets', 'sequences', 'color']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  setChataayHands((prev) =>
                    prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                  );
                  playCardSnap(customization.soundEnabled);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
              />
            </div>

            <div className="flex items-center justify-center gap-2 overflow-x-auto pb-2 pt-2">
              {(chataayHands[0] ?? []).map((card, idx) => {
                const sel = chataaySelHandIds.includes(card.id);
                return (
                  <PlayingCard
                    key={card.id}
                    card={card}
                    cardFace={customization.cardFace}
                    largeIndex={customization.largeIndex}
                    roundedCorners={customization.roundedCorners}
                    playable={chataayTurn === 0 && !summary}
                    selected={sel}
                    dealIndex={idx}
                    onClick={() => {
                      if (chataayTurn !== 0 || summary) return;
                      setChataaySelHandIds((prev) =>
                        prev.includes(card.id)
                          ? prev.filter((id) => id !== card.id)
                          : prev.length < 2
                            ? [...prev, card.id]
                            : prev,
                      );
                    }}
                    onLongPress={() =>
                      onHoldRule(describeCardInGame(card, 'chataay', 'spades', 'spades', true))
                    }
                  />
                );
              })}
            </div>
          </div>
        );
      })()}

      {/* ─── 6. ANDAR BAHAR (KATTI) ─────────────────────────────────────── */}
      {gameMode === 'andarbahar' && abJoker && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-center gap-6 py-3">
            <div className="flex flex-col items-center gap-1.5">
              <span className="text-xs font-semibold text-[#F3D785]">Middle Joker</span>
              <PlayingCard
                card={abJoker}
                cardFace={customization.cardFace}
                size="lg"
                onLongPress={() =>
                  onHoldRule(describeCardInGame(abJoker, 'andarbahar', 'spades', 'spades', true))
                }
              />
            </div>
            <div className="flex flex-col items-center gap-1.5">
              <span className="text-xs text-white/80">Slide Up / Tap Deck</span>
              <PlayingCard
                faceDown
                cardBack={customization.cardBack}
                size="lg"
                onClick={dealAndarBaharStep}
                onSwipeUp={dealAndarBaharStep}
              />
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div
              className={`p-3 rounded-2xl border ${
                abBetSide === 'andar' ? 'border-[#EED27E] bg-[#EED27E]/10' : 'border-white/10 bg-black/25'
              }`}
            >
              <div className="text-xs font-bold mb-2">ANDAR ({abAndar.length})</div>
              <div className="flex flex-wrap gap-1">
                {abAndar.slice(-6).map((c) => (
                  <PlayingCard key={c.id} card={c} cardFace={customization.cardFace} size="sm" />
                ))}
              </div>
            </div>
            <div
              className={`p-3 rounded-2xl border ${
                abBetSide === 'bahar' ? 'border-[#EED27E] bg-[#EED27E]/10' : 'border-white/10 bg-black/25'
              }`}
            >
              <div className="text-xs font-bold mb-2">BAHAR ({abBahar.length})</div>
              <div className="flex flex-wrap gap-1">
                {abBahar.slice(-6).map((c) => (
                  <PlayingCard key={c.id} card={c} cardFace={customization.cardFace} size="sm" />
                ))}
              </div>
            </div>
          </div>

          {!summary && (
            <div className="flex flex-wrap items-center justify-center gap-2.5 pt-2">
              <button
                type="button"
                disabled={abDealing}
                onClick={() => setAbBetSide('andar')}
                className={`px-4 py-2 rounded-xl text-xs font-bold cursor-pointer ${
                  abBetSide === 'andar' ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                Pick Andar
              </button>
              <button
                type="button"
                disabled={abDealing}
                onClick={() => setAbBetSide('bahar')}
                className={`px-4 py-2 rounded-xl text-xs font-bold cursor-pointer ${
                  abBetSide === 'bahar' ? 'bg-[#EED27E] text-[#1A1306]' : 'bg-white/10 text-white'
                }`}
              >
                Pick Bahar
              </button>
              {[25, 50, 100].map((s) => (
                <button
                  key={s}
                  type="button"
                  disabled={abDealing}
                  onClick={() => setAbStake(s)}
                  className={`px-3 py-2 rounded-xl text-xs font-semibold tabular-nums cursor-pointer ${
                    abStake === s ? 'bg-emerald-400 text-slate-950' : 'bg-black/35 text-white'
                  }`}
                >
                  {s}
                </button>
              ))}
              <button
                type="button"
                onClick={() => setAbDealing((d) => !d)}
                className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
              >
                <Sparkles className="w-3.5 h-3.5" />
                {abDealing ? 'Pause Deal' : 'Auto Deal'}
              </button>
            </div>
          )}
        </div>
      )}

      {summary && (
        <div className="p-5 rounded-2xl bg-black/55 border border-[#EED27E]/60 text-center space-y-3">
          <div className="text-xs font-semibold text-[#EED27E]">
            {summary.won ? 'Victory' : 'Round Summary'}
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
