import {AlertTriangle, CheckCircle2, Eye, Sparkles} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {
  RANKS,
  RANK_POWER,
  SUITS,
  SUIT_LABEL,
  SUIT_SYMBOL,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import {
  type SatteLayout,
  type TeenPattiVariant,
  analyzeRummyHand,
  chooseSatteBotCard,
  evaluateTeenPattiHand,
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
import {PlayingCard} from './PlayingCard';

export type GujaratPartyMode =
  | 'teenpatti'
  | 'rummy'
  | 'sattepesatta'
  | 'bhabhi'
  | 'bluff'
  | 'andarbahar';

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
}: GujaratPartyBoardProps) {
  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{won: boolean; headline: string; detail: string} | null>(null);
  const timerRef = useRef<number | null>(null);

  // ── TEEN PATTI STATE ───────────────────────────────────────────────
  const [tpVariant, setTpVariant] = useState<TeenPattiVariant>('classic');
  const [tpHukamRank, setTpHukamRank] = useState<Rank>('9');
  const [tpHands, setTpHands] = useState<Card[][]>([[], [], [], []]);
  const [tpSeen, setTpSeen] = useState(false);
  const [tpPacked, setTpPacked] = useState<boolean[]>([false, false, false, false]);
  const [tpPot, setTpPot] = useState(80);
  const [tpStake, setTpStake] = useState(20);
  const [tpRevealedAll, setTpRevealedAll] = useState(false);

  // ── INDIAN RUMMY STATE ─────────────────────────────────────────────
  const [rummyHand, setRummyHand] = useState<Card[]>([]);
  const [rummyOppHand, setRummyOppHand] = useState<Card[]>([]);
  const [rummyDeck, setRummyDeck] = useState<Card[]>([]);
  const [rummyDiscard, setRummyDiscard] = useState<Card[]>([]);
  const [rummyWildRank, setRummyWildRank] = useState<Rank>('7');
  const [rummyPhase, setRummyPhase] = useState<'draw' | 'discard' | 'bot'>('draw');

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

  // ── BHABHI (THULLA) STATE ──────────────────────────────────────────
  const [bhabhiHands, setBhabhiHands] = useState<Card[][]>([[], [], [], []]);
  const [bhabhiPile, setBhabhiPile] = useState<{seat: number; card: Card}[]>([]);
  const [bhabhiTurn, setBhabhiTurn] = useState(0);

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

  // ── ANDAR BAHAR STATE ──────────────────────────────────────────────
  const [abJoker, setAbJoker] = useState<Card | null>(null);
  const [abDeck, setAbDeck] = useState<Card[]>([]);
  const [abAndar, setAbAndar] = useState<Card[]>([]);
  const [abBahar, setAbBahar] = useState<Card[]>([]);
  const [abBetSide, setAbBetSide] = useState<'andar' | 'bahar'>('andar');
  const [abStake, setAbStake] = useState(50);
  const [abNextSide, setAbNextSide] = useState<'andar' | 'bahar'>('andar');
  const [abDealing, setAbDealing] = useState(false);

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
    for (let i = 0; i < 3; i++) playCardDeal(customization.soundEnabled, i);

    const deck = shuffleDeck(createStandardDeck());

    if (gameMode === 'teenpatti') {
      const hukamCard = deck[12];
      setTpHukamRank(hukamCard.rank);
      setTpHands([deck.slice(0, 3), deck.slice(3, 6), deck.slice(6, 9), deck.slice(9, 12)]);
      setTpSeen(false);
      setTpPacked([false, false, false, false]);
      setTpPot(80);
      setTpStake(20);
      setTpRevealedAll(false);
      setBanner(
        tpVariant === 'hukam'
          ? `Pot 80 · Hukam Wild Rank: ${hukamCard.rank}s! Tap See Cards or Blind.`
          : `Pot 80 chips · Playing Blind (${tpVariant.toUpperCase()}). Tap See Cards or Chaal.`,
      );
      return;
    }

    if (gameMode === 'rummy') {
      setRummyHand(sortHand(deck.slice(0, 13)));
      setRummyOppHand(sortHand(deck.slice(13, 26)));
      setRummyWildRank(deck[26].rank);
      setRummyDiscard([deck[27]]);
      setRummyDeck(deck.slice(28));
      setRummyPhase('draw');
      setBanner(`Cut Wild Joker: ${deck[26].rank}s · Tap Stock or Discard to draw.`);
      return;
    }

    if (gameMode === 'sattepesatta') {
      const dealt = [
        sortHand(deck.slice(0, 13)),
        sortHand(deck.slice(13, 26)),
        sortHand(deck.slice(26, 39)),
        sortHand(deck.slice(39, 52)),
      ];
      const starterSeat = Math.max(
        0,
        dealt.findIndex((h) => h.some((c) => c.suit === 'hearts' && c.rank === '7')),
      );
      setSatteHands(dealt);
      setSatteLayout({spades: null, hearts: null, clubs: null, diamonds: null});
      setSatteHearts7Placed(false);
      setSatteTurn(starterSeat);
      setBanner(
        starterSeat === 0
          ? 'You hold 7♥ (Badam Satti)! Tap or slide up 7♥ to start.'
          : `${seatLabels[starterSeat]} holds 7♥ and starts the layout...`,
      );
      return;
    }

    if (gameMode === 'bhabhi') {
      const dealt = [
        sortHand(deck.slice(0, 13)),
        sortHand(deck.slice(13, 26)),
        sortHand(deck.slice(26, 39)),
        sortHand(deck.slice(39, 52)),
      ];
      const aceSeat = Math.max(
        0,
        dealt.findIndex((h) => h.some((c) => c.suit === 'spades' && c.rank === 'A')),
      );
      setBhabhiHands(dealt);
      setBhabhiPile([]);
      setBhabhiTurn(aceSeat);
      setBanner(
        aceSeat === 0
          ? 'You hold Ace of Spades (♠A)! Lead it to open Bhabhi.'
          : `${seatLabels[aceSeat]} leads with Ace of Spades...`,
      );
      return;
    }

    if (gameMode === 'bluff') {
      setBluffHands([
        sortHand(deck.slice(0, 13)),
        sortHand(deck.slice(13, 26)),
        sortHand(deck.slice(26, 39)),
        sortHand(deck.slice(39, 52)),
      ]);
      setBluffPile([]);
      setBluffRank('A');
      setBluffTurn(0);
      setBluffSelectedIds([]);
      setBluffLastClaim(null);
      setBanner('Your turn: pick 1–3 cards and Claim Aces (or Bluff!).');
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
  }, [gameMode, resetSignal]);

  // ── TEEN PATTI ACTIONS ─────────────────────────────────────────────
  const handleTeenPattiShow = () => {
    setTpSeen(true);
    setTpRevealedAll(true);
    const activeSeats = [0, 1, 2, 3].filter((s) => !tpPacked[s]);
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
      detail: `Winning Hand: ${winner.eval.label} · Your Hand: ${evaluateTeenPattiHand(tpHands[0], tpVariant).label}.`,
    });
  };

  const handleTeenPattiChaal = () => {
    const step = tpSeen ? tpStake * 2 : tpStake;
    const newPacked = [...tpPacked];
    let addedPot = step;
    [1, 2, 3].forEach((seat) => {
      if (newPacked[seat]) return;
      const botEval = evaluateTeenPattiHand(tpHands[seat], tpVariant);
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

    const remaining = [0, 1, 2, 3].filter((s) => !newPacked[s]);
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
      setRummyDiscard((prev) => prev.slice(0, -1));
      setRummyHand((prev) => sortHand([...prev, taken]));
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
      setRummyHand((prev) => sortHand([...prev, drawn]));
      setRummyPhase('discard');
      playCardDeal(customization.soundEnabled, 0);
      return;
    }
    const nextDeck = [...rummyDeck];
    const drawn = nextDeck.shift()!;
    setRummyDeck(nextDeck);
    setRummyHand((prev) => sortHand([...prev, drawn]));
    setRummyPhase('discard');
    playCardDeal(customization.soundEnabled, 0);
    setBanner(`Drew ${drawn.rank}${SUIT_SYMBOL[drawn.suit]}. Tap or slide 1 card up to discard.`);
  };

  const rummyDiscardCard = (card: Card) => {
    if (rummyPhase !== 'discard' || summary) return;
    const nextHand = rummyHand.filter((c) => c.id !== card.id);
    setRummyHand(nextHand);
    setRummyDiscard((prev) => [...prev, card]);
    playCardSnap(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);

    const postDiscardCheck = analyzeRummyHand(nextHand, rummyWildRank);
    if (postDiscardCheck.canDeclare) {
      playTrumpChime(customization.soundEnabled);
      onMatchComplete(true, 'rummy');
      setSummary({
        won: true,
        headline: 'Rummy Declared! (0 Deadwood)',
        detail: `Valid Pure Sequence + Melds completed!`,
      });
      return;
    }

    setRummyPhase('bot');
    setBanner(`${seatLabels[1]} is drawing & discarding...`);

    timerRef.current = window.setTimeout(() => {
      const botDeck = [...rummyDeck];
      const drawn = botDeck.shift();
      let botHand = [...rummyOppHand];
      if (drawn) {
        botHand = [...botHand, drawn];
        setRummyDeck(botDeck);
      }
      // Bot discards highest non-joker deadwood
      const botStats = analyzeRummyHand(botHand, rummyWildRank);
      const dropPool = botStats.deadwood.length > 0 ? botStats.deadwood : botHand;
      dropPool.sort((a, b) => rummyCardPoints(b.rank) - rummyCardPoints(a.rank));
      const dropped = dropPool[0] ?? botHand[0];
      const trimmedBot = botHand.filter((c) => c.id !== dropped.id);
      setRummyOppHand(trimmedBot);
      setRummyDiscard((prev) => [...prev, dropped]);
      playCardSnap(customization.soundEnabled);

      if (analyzeRummyHand(trimmedBot, rummyWildRank).canDeclare) {
        onMatchComplete(false, 'rummy');
        setSummary({
          won: false,
          headline: `${seatLabels[1]} Declared Rummy`,
          detail: `Your deadwood was ${postDiscardCheck.deadwoodPoints} pts.`,
        });
        return;
      }

      setRummyPhase('draw');
      setBanner(`${seatLabels[1]} discarded ${dropped.rank}${SUIT_SYMBOL[dropped.suit]}. Your draw.`);
    }, 650);
  };

  // ── SATTE PE SATTA LOOP & MOVES ────────────────────────────────────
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

    if (nextHands[seat].length === 0) {
      const won = seat === 0;
      playTrumpChime(customization.soundEnabled);
      onCharacterReact?.(
        won ? 'happy' : 'shock',
        won ? 'Satte cleared!' : 'Missed finish!',
        won ? 'Clean chain!' : 'Beat you to 0!',
      );
      onMatchComplete(won, 'sattepesatta');
      setSummary({
        won,
        headline: won ? 'Satte Pe Satta Cleared!' : `${seatLabels[seat]} Emptied First`,
        detail: `Winning card: ${card.rank}${SUIT_SYMBOL[card.suit]}.`,
      });
      return;
    }

    if (seat === 0 && card.suit === 'hearts' && card.rank === '7') {
      onCharacterReact?.('happy', 'Badam Satti!');
    }

    setSatteTurn((seat + 1) % 4);
    setBanner(`${seat === 0 ? 'You' : seatLabels[seat]} placed ${card.rank}${SUIT_SYMBOL[card.suit]}.`);
  };

  useEffect(() => {
    if (gameMode !== 'sattepesatta' || summary || satteTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const botHand = satteHands[satteTurn] ?? [];
      const move = chooseSatteBotCard(botHand, satteLayout, satteHearts7Placed, difficulty);
      if (move) {
        placeSatteCard(satteTurn, move);
      } else {
        setBanner(`${seatLabels[satteTurn]} passed (no legal chain card).`);
        setSatteTurn((satteTurn + 1) % 4);
      }
    }, 550);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, satteTurn, summary, satteHands]);

  // ── BHABHI (THULLA) LOOP & MOVES ───────────────────────────────────
  const findNextActiveBhabhiSeat = (fromSeat: number, updatedHands: Card[][]): number => {
    for (let step = 1; step <= 4; step++) {
      const cand = (fromSeat + step) % 4;
      if (updatedHands[cand].length > 0) return cand;
    }
    return 0;
  };

  const playBhabhiCard = (seat: number, card: Card) => {
    const leadSuit = bhabhiPile[0]?.card.suit ?? null;
    const nextHands = bhabhiHands.map((h, i) => (i === seat ? h.filter((c) => c.id !== card.id) : h));
    const nextPile = [...bhabhiPile, {seat, card}];
    playCardSnap(customization.soundEnabled);

    // Did someone fail to follow suit -> THULLA!
    if (leadSuit && card.suit !== leadSuit) {
      const suitPlays = nextPile.filter((p) => p.card.suit === leadSuit);
      suitPlays.sort((a, b) => RANK_POWER[b.card.rank] - RANK_POWER[a.card.rank]);
      const highestHolder = suitPlays[0].seat;

      const pickupCards = nextPile.map((p) => p.card);
      nextHands[highestHolder] = sortHand([...nextHands[highestHolder], ...pickupCards]);
      setBhabhiHands(nextHands);
      setBhabhiPile([]);
      playInvalidBuzz(customization.soundEnabled);
      if (highestHolder === 0) {
        onCharacterReact?.('shock', `Thulla! +${pickupCards.length} cards`, 'Enjoy that pile!');
      } else if (seat === 0) {
        onCharacterReact?.('happy', 'Sent Thulla!', 'Ouch, huge pile!');
      }
      setBanner(
        `THULLA by ${seat === 0 ? 'You' : seatLabels[seat]}! ${
          highestHolder === 0 ? 'You' : seatLabels[highestHolder]
        } picked up ${pickupCards.length} cards.`,
      );

      // Check if game down to 1 player holding cards
      const stillHolding = nextHands.filter((h) => h.length > 0);
      if (stillHolding.length <= 1) {
        const won = nextHands[0].length === 0;
        onMatchComplete(won, 'bhabhi');
        setSummary({
          won,
          headline: won ? 'You Got Away Safe!' : 'Left Holding the Bhabhi!',
          detail: won ? 'You shed all cards before the final pile.' : 'Last player left with cards is Bhabhi.',
        });
        return;
      }
      setBhabhiTurn(
        nextHands[highestHolder].length > 0
          ? highestHolder
          : findNextActiveBhabhiSeat(highestHolder, nextHands),
      );
      return;
    }

    const activePlayersCount = nextHands.filter((h) => h.length > 0).length;
    if (activePlayersCount <= 1) {
      const won = nextHands[0].length === 0;
      playTrumpChime(customization.soundEnabled);
      onMatchComplete(won, 'bhabhi');
      setSummary({
        won,
        headline: won ? 'You Got Away Safe!' : 'Left Holding the Bhabhi!',
        detail: 'Final hand settled!',
      });
      return;
    }

    // Complete trick normally -> clear pile, highest leads next
    const remainingSeats = bhabhiHands.filter((h) => h.length > 0).length;
    if (nextPile.length >= remainingSeats) {
      const suitPlays = nextPile.filter((p) => p.card.suit === (leadSuit ?? card.suit));
      suitPlays.sort((a, b) => RANK_POWER[b.card.rank] - RANK_POWER[a.card.rank]);
      const highSeat = suitPlays[0].seat;
      setBhabhiHands(nextHands);
      setBhabhiPile([]);
      const nextLead =
        nextHands[highSeat].length > 0 ? highSeat : findNextActiveBhabhiSeat(highSeat, nextHands);
      setBhabhiTurn(nextLead);
      setBanner(
        `Clean round! ${nextLead === 0 ? 'You lead next.' : `${seatLabels[nextLead]} leads next.`}`,
      );
      return;
    }

    setBhabhiHands(nextHands);
    setBhabhiPile(nextPile);
    const nextSeat = findNextActiveBhabhiSeat(seat, nextHands);
    setBhabhiTurn(nextSeat);
    setBanner(`${seat === 0 ? 'You' : seatLabels[seat]} played ${card.rank}${SUIT_SYMBOL[card.suit]}.`);
  };

  useEffect(() => {
    if (gameMode !== 'bhabhi' || summary || bhabhiTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      const botHand = bhabhiHands[bhabhiTurn] ?? [];
      if (botHand.length === 0) {
        setBhabhiTurn(findNextActiveBhabhiSeat(bhabhiTurn, bhabhiHands));
        return;
      }
      const aceSpades = botHand.find((c) => c.suit === 'spades' && c.rank === 'A');
      if (aceSpades && bhabhiPile.length === 0 && botHand.length === 13) {
        playBhabhiCard(bhabhiTurn, aceSpades);
        return;
      }
      const lead = bhabhiPile[0]?.card.suit ?? null;
      const suited = lead ? botHand.filter((c) => c.suit === lead) : botHand;
      const pool = suited.length > 0 ? suited : botHand;
      // Play mid/safe card if following, highest junk if throwing Thulla
      const sorted = [...pool].sort((a, b) => RANK_POWER[a.rank] - RANK_POWER[b.rank]);
      const pick = suited.length > 0 ? sorted[0] : sorted[sorted.length - 1];
      playBhabhiCard(bhabhiTurn, pick);
    }, 580);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, bhabhiTurn, summary, bhabhiPile.length]);

  // ── BLUFF (CHEAT) LOOP & MOVES ─────────────────────────────────────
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
    setBluffTurn(wasTruthful ? culpritSeat : challengerSeat);
  };

  useEffect(() => {
    if (gameMode !== 'bluff' || summary || bluffTurn === 0) return;
    timerRef.current = window.setTimeout(() => {
      // Bot might challenge player's claim first
      if (bluffLastClaim && bluffLastClaim.seat === 0 && Math.random() < 0.28) {
        resolveBluffChallenge(bluffTurn);
        return;
      }

      const hand = bluffHands[bluffTurn] ?? [];
      if (hand.length === 0) return;
      const honest = hand.filter((c) => c.rank === bluffRank);
      const played =
        honest.length > 0 ? honest.slice(0, 2) : [hand[Math.floor(Math.random() * hand.length)]];

      const nextHands = bluffHands.map((h, i) =>
        i === bluffTurn ? h.filter((c) => !played.some((p) => p.id === c.id)) : h,
      );
      setBluffHands(nextHands);
      setBluffPile((prev) => [...prev, ...played]);
      setBluffLastClaim({seat: bluffTurn, claimedRank: bluffRank, actualCards: played});
      playCardSnap(customization.soundEnabled);

      if (nextHands[bluffTurn].length === 0) {
        onMatchComplete(false, 'bluff');
        setSummary({
          won: false,
          headline: `${seatLabels[bluffTurn]} Cleared All Cards!`,
          detail: `Final claim: ${played.length}× ${bluffRank}.`,
        });
        return;
      }

      setBanner(
        `${seatLabels[bluffTurn]} placed ${played.length} card(s) claiming "${bluffRank}". Tap Call Bluff or play next!`,
      );
      setBluffTurn((bluffTurn + 1) % 4);
    }, 680);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, bluffTurn, summary]);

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
    timerRef.current = window.setTimeout(dealAndarBaharStep, 420);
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

          <div className="grid grid-cols-3 gap-2 text-center text-xs">
            {[1, 2, 3].map((seat) => (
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
                      ? evaluateTeenPattiHand(tpHands[seat], tpVariant, tpHukamRank).label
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

            {rummyDiscard.length > 0 && (
              <div className="flex flex-col items-center gap-1.5">
                <PlayingCard
                  card={rummyDiscard[rummyDiscard.length - 1]}
                  cardFace={customization.cardFace}
                  size="md"
                  onClick={() => rummyDraw(true)}
                />
                <span className="text-xs text-white/80">Open Discard</span>
              </div>
            )}

            <div className="px-4 py-3 rounded-xl bg-black/35 border border-[#EED27E]/40 text-xs space-y-1">
              <div className="font-semibold text-[#F3D785]">Cut Wild Joker: {rummyWildRank}</div>
              <div>Pure Sequences: {rummyAnalysis.pureSequences.length} (Need ≥ 1)</div>
              <div>Impure Seq: {rummyAnalysis.impureSequences.length} · Sets: {rummyAnalysis.sets.length}</div>
              <div>Deadwood: {rummyAnalysis.deadwoodPoints} pts</div>
            </div>
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between text-xs">
              <span className="font-semibold">
                {rummyPhase === 'draw'
                  ? 'Step 1: Tap Stock or Open Discard to draw 1 card'
                  : rummyPhase === 'discard'
                    ? 'Step 2: Tap or Slide Up 1 card from your hand to discard'
                    : `${seatLabels[1]} playing...`}
              </span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setRummyHand((h) => sortHand(h))}
                  className="px-3 py-1 rounded-lg bg-white/10 text-xs font-semibold cursor-pointer"
                >
                  Sort Hand
                </button>
                <button
                  type="button"
                  disabled={!rummyAnalysis.canDeclare}
                  onClick={() => {
                    playTrumpChime(customization.soundEnabled);
                    onMatchComplete(true, 'rummy');
                    setSummary({
                      won: true,
                      headline: 'Valid Rummy Declaration!',
                      detail: 'All 13 cards melded into valid Sequences and Sets.',
                    });
                  }}
                  className="px-3 py-1 rounded-lg bg-emerald-400 text-slate-950 disabled:opacity-40 text-xs font-bold inline-flex items-center gap-1 cursor-pointer"
                >
                  <CheckCircle2 className="w-3.5 h-3.5" />
                  Declare
                </button>
              </div>
            </div>

            <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
              {rummyHand.map((card, idx) => (
                <PlayingCard
                  key={card.id}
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
              ))}
            </div>
          </div>
        </div>
      )}

      {/* ─── 3. SATTE PE SATTA (BADAM SATTI) ────────────────────────────── */}
      {gameMode === 'sattepesatta' && (
        <div className="space-y-4">
          <div className="grid grid-cols-3 gap-2 text-center text-xs">
            {[1, 2, 3].map((seat) => (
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
            <div className="flex items-center justify-between text-xs">
              <span className="font-semibold">
                {playerName} {satteTurn === 0 ? '· Your Turn' : `· Waiting on ${seatLabels[satteTurn]}`}
              </span>
              {satteTurn === 0 &&
                !satteHands[0].some((c) => isLegalSatteMove(c, satteLayout, satteHearts7Placed)) && (
                  <button
                    type="button"
                    onClick={() => {
                      setBanner('You passed (no matching sequence card).');
                      onCharacterReact?.('shock', 'Stuck — passing!');
                      setSatteTurn(1);
                    }}
                    className="px-3.5 py-1.5 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold cursor-pointer"
                  >
                    Pass Turn
                  </button>
                )}
            </div>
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
          </div>
        </div>
      )}

      {/* ─── 4. BHABHI (THULLA / GET AWAY) ──────────────────────────────── */}
      {gameMode === 'bhabhi' && (
        <div className="space-y-4">
          <div className="grid grid-cols-3 gap-2 text-center text-xs">
            {[1, 2, 3].map((seat) => (
              <div
                key={seat}
                className={`rounded-xl px-2 py-2 border ${
                  bhabhiTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 tabular-nums">
                  {bhabhiHands[seat]?.length === 0 ? 'Safe!' : `${bhabhiHands[seat]?.length ?? 0} cards`}
                </div>
              </div>
            ))}
          </div>

          <div className="py-6 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-center gap-3 min-h-[140px]">
            {bhabhiPile.length === 0 ? (
              <p className="text-xs text-white/65">
                {bhabhiTurn === 0 ? 'Lead any card (or A♠ on opening round).' : `Waiting for ${seatLabels[bhabhiTurn]}...`}
              </p>
            ) : (
              bhabhiPile.map((p) => (
                <div key={p.card.id} className="flex flex-col items-center gap-1">
                  <PlayingCard card={p.card} cardFace={customization.cardFace} size="md" />
                  <span className="text-[11px] text-white/75">
                    {p.seat === 0 ? playerName : seatLabels[p.seat]}
                  </span>
                </div>
              ))
            )}
          </div>

          <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
            {bhabhiHands[0].map((card, idx) => {
              const lead = bhabhiPile[0]?.card.suit ?? null;
              const mustFollow = lead ? bhabhiHands[0].some((c) => c.suit === lead) : false;
              const isTurn = bhabhiTurn === 0 && !summary;
              const legal = !mustFollow || card.suit === lead;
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
        </div>
      )}

      {/* ─── 5. BLUFF (CHEAT) ───────────────────────────────────────────── */}
      {gameMode === 'bluff' && (
        <div className="space-y-4">
          <div className="grid grid-cols-3 gap-2 text-center text-xs">
            {[1, 2, 3].map((seat) => (
              <div
                key={seat}
                className={`rounded-xl px-2 py-2 border ${
                  bluffTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 tabular-nums">{bluffHands[seat]?.length ?? 0} cards</div>
              </div>
            ))}
          </div>

          <div className="p-4 rounded-2xl bg-black/25 border border-white/10 flex flex-col items-center gap-3">
            <div className="text-xs font-semibold text-[#F3D785] tabular-nums">
              Pile Size: {bluffPile.length} cards · Active Rank: {bluffRank}
            </div>
            {bluffPile.length > 0 && (
              <PlayingCard faceDown cardBack={customization.cardBack} size="md" />
            )}
            {bluffLastClaim && bluffLastClaim.seat !== 0 && !summary && (
              <button
                type="button"
                onClick={() => resolveBluffChallenge(0)}
                className="px-4 py-2 rounded-xl bg-rose-500 text-white text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer"
              >
                <AlertTriangle className="w-3.5 h-3.5" />
                Call Bluff on {seatLabels[bluffLastClaim.seat]}!
              </button>
            )}
          </div>

          {bluffTurn === 0 && !summary && (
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
                    playTrumpChime(customization.soundEnabled);
                    onMatchComplete(true, 'bluff');
                    setSummary({
                      won: true,
                      headline: 'You Cleared Your Hand!',
                      detail: `Successfully shed your final ${chosen.length} card(s)!`,
                    });
                    return;
                  }
                  setBluffTurn(1);
                  setBanner(`You claimed ${chosen.length}× ${bluffRank}.`);
                }}
                className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] disabled:opacity-40 text-xs font-bold cursor-pointer"
              >
                Play {bluffSelectedIds.length || ''} Claimed as {bluffRank}
              </button>
            </div>
          )}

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
                  playable={bluffTurn === 0}
                  selected={isSel}
                  dealIndex={idx}
                  onClick={() => {
                    if (bluffTurn !== 0) return;
                    setBluffSelectedIds((prev) =>
                      prev.includes(card.id)
                        ? prev.filter((id) => id !== card.id)
                        : prev.length < 3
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
        </div>
      )}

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
          <button
            type="button"
            onClick={dealNew}
            className="px-5 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
          >
            Play Again
          </button>
        </div>
      )}
    </div>
  );
}
