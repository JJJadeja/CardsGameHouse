import {Eye, ShieldCheck} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {chooseWhistBotCard, getCurrentTrickWinner, getLegalWhistCards, type TrickPlay} from '../engine/aiBot';
import {
  type CardArrangeStyle,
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
  create30CardDeck,
  create32CardDeck,
  createChokdiDeck,
  twentyNineCardPoints,
  twentyNineTrickPower,
} from '../engine/gujaratRules';
import type {AIDifficulty, Card, DeckCustomization, GameMode, Suit} from '../types/game';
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

export type GujaratTrickMode = 'kachuful' | 'mindi' | 'teendopaanch' | 'courtpiece' | 'twentynine';

interface GujaratTricksBoardProps {
  gameMode: GujaratTrickMode;
  difficulty: AIDifficulty;
  playerName: string;
  seatLabels: string[];
  customization: DeckCustomization;
  easyConfirmMode: 'one_tap' | 'confirm';
  resetSignal: number;
  onHoldRule: (note: string | null) => void;
  onMatchComplete: (won: boolean, gameMode: GameMode) => void;
  onCharacterReact?: CharacterReactionCallback;
  onReturnLobby?: () => void;
}

const KACHUFUL_ROUNDS = [3, 4, 5, 4, 3];
const KACHUFUL_TRUMP_CYCLE: (Suit | null)[] = ['spades', 'diamonds', 'clubs', 'hearts', null];

function resolve29Winner(trick: TrickPlay[], trumpSuit: Suit): TrickPlay | null {
  if (trick.length === 0) return null;
  const leadSuit = trick[0].card.suit;
  let best = trick[0];
  for (let i = 1; i < trick.length; i++) {
    const cand = trick[i];
    const candTrump = cand.card.suit === trumpSuit;
    const bestTrump = best.card.suit === trumpSuit;
    if (candTrump && !bestTrump) {
      best = cand;
    } else if (candTrump === bestTrump) {
      if (candTrump || (cand.card.suit === leadSuit && best.card.suit === leadSuit)) {
        if (twentyNineTrickPower(cand.card.rank) > twentyNineTrickPower(best.card.rank)) {
          best = cand;
        }
      } else if (cand.card.suit === leadSuit && best.card.suit !== leadSuit) {
        best = cand;
      }
    }
  }
  return best;
}

function resolveMindiTrickWinner(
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

export function GujaratTricksBoard({
  gameMode,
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
}: GujaratTricksBoardProps) {
  const seatCount = Math.max(2, seatLabels.length);
  const numSeats = gameMode === 'teendopaanch' ? 3 : gameMode === 'mindi' ? (seatCount >= 6 ? 6 : 4) : 4;
  const [hands, setHands] = useState<Card[][]>([]);
  const [tricksWon, setTricksWon] = useState<number[]>([0, 0, 0, 0]);
  const [currentTrick, setCurrentTrick] = useState<TrickPlay[]>([]);
  const [playedHistory, setPlayedHistory] = useState<Card[]>([]);
  const [turnSeat, setTurnSeat] = useState<number>(0);
  const [trumpSuit, setTrumpSuit] = useState<Suit | null>('spades');
  const [banner, setBanner] = useState<string>('');
  const [selectedCardId, setSelectedCardId] = useState<string | null>(null);
  const [isSlidingToPlay, setIsSlidingToPlay] = useState(false);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('color');

  // Mode-specific states
  const [phase, setPhase] = useState<'setup' | 'play' | 'done'>('play');
  const [kachuRoundIdx, setKachuRoundIdx] = useState(0);
  const [kachuBids, setKachuBids] = useState<number[]>([1, 1, 1, 1]);
  const [kachuScores, setKachuScores] = useState<number[]>([0, 0, 0, 0]);

  const [mindiSubMode, setMindiSubMode] = useState<'hide' | 'cut'>('hide');
  const [mindiHiddenCard, setMindiHiddenCard] = useState<Card | null>(null);
  const [mindiPendingRest, setMindiPendingRest] = useState<Card[]>([]);
  const [mindiTotalTricks, setMindiTotalTricks] = useState<number>(13);
  const [mindiHiddenTrump, setMindiHiddenTrump] = useState<Suit>('hearts');
  const [mindiTrumpRevealed, setMindiTrumpRevealed] = useState(false);
  const [mindiRevealedCard, setMindiRevealedCard] = useState<Card | null>(null);
  const [mindiRevealOverlay, setMindiRevealOverlay] = useState<{
    card: Card;
    by: string;
    returned: boolean;
  } | null>(null);
  const [mindiHideOwnerSeat, setMindiHideOwnerSeat] = useState<number | null>(null);
  const [mindiTens, setMindiTens] = useState<[number, number]>([0, 0]);
  const [mindiTenCards, setMindiTenCards] = useState<[Card[], Card[]]>([[], []]);

  const [pendingCourtCards, setPendingCourtCards] = useState<Card[]>([]);
  const [twentyNineBid, setTwentyNineBid] = useState<number>(17);
  const [twentyNinePoints, setTwentyNinePoints] = useState<[number, number]>([0, 0]);

  const [summary, setSummary] = useState<{won: boolean; headline: string; detail: string} | null>(null);
  const timerRef = useRef<number | null>(null);

  const clearTimer = () => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  };

  useEffect(() => {
    if (!mindiRevealOverlay) return;
    const id = window.setTimeout(() => setMindiRevealOverlay(null), 3200);
    return () => window.clearTimeout(id);
  }, [mindiRevealOverlay]);

  const setupRound = (
    roundIdx = 0,
    carryKachuScores = [0, 0, 0, 0],
    overrideMindiMode?: 'hide' | 'cut',
  ) => {
    clearTimer();
    setSummary(null);
    setCurrentTrick([]);
    setPlayedHistory([]);
    setSelectedCardId(null);
    setTricksWon(Array(numSeats).fill(0));
    onHoldRule(null);

    for (let i = 0; i < 3; i++) {
      playCardDeal(customization.soundEnabled, i);
    }

    if (gameMode === 'kachuful') {
      const handSize = KACHUFUL_ROUNDS[roundIdx] ?? 3;
      const deck = shuffleDeck(createStandardDeck());
      const dealt = [
        sortHand(deck.slice(0, handSize)),
        sortHand(deck.slice(handSize, handSize * 2)),
        sortHand(deck.slice(handSize * 2, handSize * 3)),
        sortHand(deck.slice(handSize * 3, handSize * 4)),
      ];
      const rotatingTrump = KACHUFUL_TRUMP_CYCLE[roundIdx % KACHUFUL_TRUMP_CYCLE.length];
      setHands(dealt);
      setKachuRoundIdx(roundIdx);
      setKachuScores(carryKachuScores);
      setTrumpSuit(rotatingTrump);
      setTurnSeat(0);
      setPhase('setup');
      setBanner(
        `Round ${roundIdx + 1}/${KACHUFUL_ROUNDS.length} (${handSize} cards) · Trump: ${
          rotatingTrump ? `${SUIT_LABEL[rotatingTrump]} ${SUIT_SYMBOL[rotatingTrump]}` : 'No Trump'
        } · Place your exact bid!`,
      );
      return;
    }

    if (gameMode === 'mindi') {
      const seatsMindi = seatCount >= 6 ? 6 : 4;
      const activeMode = overrideMindiMode ?? mindiSubMode;
      const deck = shuffleDeck(createChokdiDeck(seatsMindi));
      const perSeat = deck.length / seatsMindi;
      const rivalHands = Array.from({length: seatsMindi - 1}, (_, i) =>
        sortHand(deck.slice((i + 1) * perSeat, (i + 2) * perSeat)),
      );
      setMindiTotalTricks(perSeat);
      setMindiTens([0, 0]);
      setMindiTenCards([[], []]);
      setMindiTrumpRevealed(false);
      setMindiRevealedCard(null);
      setMindiRevealOverlay(null);
      setMindiHideOwnerSeat(null);
      setTrumpSuit(null);
      setTurnSeat(0);

      if (activeMode === 'hide') {
        setHands([deck.slice(0, 5), ...rivalHands]);
        setMindiPendingRest(deck.slice(5, perSeat));
        setMindiHiddenCard(null);
        setPhase('setup');
        setBanner(
          `Mindi (${seatsMindi}P · Hide Mode): First 5 cards are face-down. Pick 1 blindly as Hidden Hukam!`,
        );
      } else {
        setHands([sortHand(deck.slice(0, perSeat)), ...rivalHands]);
        setMindiPendingRest([]);
        setMindiHiddenCard(null);
        setPhase('play');
        setBanner(
          `Mindi (${seatsMindi}P · Cut Mode): ${perSeat} cards dealt · First void cut sets Hukam!`,
        );
      }
      return;
    }

    if (gameMode === 'teendopaanch') {
      const deck = shuffleDeck(create30CardDeck());
      setHands([
        sortHand(deck.slice(0, 10)),
        sortHand(deck.slice(10, 20)),
        sortHand(deck.slice(20, 30)),
      ]);
      setTrumpSuit('spades');
      setTurnSeat(0);
      setPhase('setup');
      setBanner('30-card deck dealt (8–A + 7♠, 7♥). Choose Trump for your 5-trick target!');
      return;
    }

    if (gameMode === 'courtpiece') {
      const deck = shuffleDeck(createStandardDeck());
      setPendingCourtCards(sortHand(deck.slice(5, 13)));
      setHands([
        sortHand(deck.slice(0, 5)),
        sortHand(deck.slice(13, 26)),
        sortHand(deck.slice(26, 39)),
        sortHand(deck.slice(39, 52)),
      ]);
      setTrumpSuit('spades');
      setTurnSeat(0);
      setPhase('setup');
      setBanner('Inspect your opening 5 cards and choose Rang (Trump) before receiving the rest.');
      return;
    }

    // twentynine
    const deck32 = shuffleDeck(create32CardDeck());
    setHands([
      sortHand(deck32.slice(0, 8)),
      sortHand(deck32.slice(8, 16)),
      sortHand(deck32.slice(16, 24)),
      sortHand(deck32.slice(24, 32)),
    ]);
    setTwentyNineBid(17);
    setTwentyNinePoints([0, 0]);
    setTrumpSuit('spades');
    setTurnSeat(0);
    setPhase('setup');
    setBanner('Set your team bid (J=3, 9=2, A=1, 10=1) and choose Trump!');
  };

  useEffect(() => {
    setupRound(0, [0, 0, 0, 0]);
    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, resetSignal, numSeats]);

  // Bot trick execution & trick resolution loop
  useEffect(() => {
    if (phase !== 'play' || summary) return;
    if (turnSeat === 0 && currentTrick.length < numSeats) return;

    if (currentTrick.length === numSeats) {
      timerRef.current = window.setTimeout(() => {
        const effectiveTrump =
          gameMode === 'mindi'
            ? mindiTrumpRevealed
              ? mindiHiddenTrump
              : null
            : trumpSuit ?? currentTrick[0].card.suit;

        const winner =
          gameMode === 'twentynine'
            ? resolve29Winner(currentTrick, trumpSuit ?? 'spades')
            : gameMode === 'mindi'
              ? resolveMindiTrickWinner(currentTrick, effectiveTrump, numSeats >= 6)
              : getCurrentTrickWinner(currentTrick, effectiveTrump ?? currentTrick[0].card.suit);

        const winnerSeat = winner ? winner.seatIndex : 0;
        const nextTricks = [...tricksWon];
        nextTricks[winnerSeat] += 1;
        setTricksWon(nextTricks);

        // Update mode points
        let nextTens = mindiTens;
        if (gameMode === 'mindi') {
          const tensCards = currentTrick.filter((p) => p.card.rank === '10').map((p) => p.card);
          if (tensCards.length > 0) {
            const teamIdx = winnerSeat % 2 === 0 ? 0 : 1;
            nextTens = [...mindiTens] as [number, number];
            nextTens[teamIdx] += tensCards.length;
            setMindiTens(nextTens);
            setMindiTenCards((prev) =>
              teamIdx === 0
                ? [[...prev[0], ...tensCards], prev[1]]
                : [prev[0], [...prev[1], ...tensCards]],
            );
          }
        }

        let next29Pts = twentyNinePoints;
        if (gameMode === 'twentynine') {
          const pts = currentTrick.reduce((s, p) => s + twentyNineCardPoints(p.card), 0);
          const teamIdx = winnerSeat % 2 === 0 ? 0 : 1;
          next29Pts = [...twentyNinePoints] as [number, number];
          next29Pts[teamIdx] += pts;
          setTwentyNinePoints(next29Pts);
        }

        setCurrentTrick([]);

        // Check end conditions
        const totalTricks = nextTricks.reduce((a, b) => a + b, 0);

        if (gameMode === 'courtpiece') {
          const teamA = nextTricks[0] + nextTricks[2];
          const teamB = nextTricks[1] + nextTricks[3];
          if (teamA >= 7 || teamB >= 7) {
            const won = teamA >= 7;
            playTrumpChime(customization.soundEnabled);
            onMatchComplete(won, 'courtpiece');
            setPhase('done');
            setSummary({
              won,
              headline: won
                ? teamB === 0
                  ? 'Double Court! (7–0)'
                  : 'Court Piece Won!'
                : 'Opponents Reached 7 Tricks',
              detail: `Final Tricks: You & ${seatLabels[2]} ${teamA} — Opponents ${teamB}.`,
            });
            return;
          }
        }

        if (gameMode === 'kachuful') {
          const roundCards = KACHUFUL_ROUNDS[kachuRoundIdx] ?? 3;
          if (totalTricks >= roundCards) {
            const updatedScores = kachuScores.map((s, idx) =>
              nextTricks[idx] === kachuBids[idx] ? s + 10 + kachuBids[idx] : s,
            );
            setKachuScores(updatedScores);
            if (kachuRoundIdx + 1 < KACHUFUL_ROUNDS.length) {
              playTrumpChime(customization.soundEnabled);
              setupRound(kachuRoundIdx + 1, updatedScores);
              return;
            }
            const topScore = Math.max(...updatedScores);
            const won = updatedScores[0] === topScore;
            playTrumpChime(customization.soundEnabled);
            onMatchComplete(won, 'kachuful');
            setPhase('done');
            setSummary({
              won,
              headline: won ? 'Kachuful Champion!' : 'Kachuful Match Complete',
              detail: `Your score: ${updatedScores[0]} pts · Table best: ${topScore} pts.`,
            });
            return;
          }
        }

        if (gameMode === 'mindi' && totalTricks >= mindiTotalTricks) {
          const teamATens = nextTens[0];
          const teamBTens = nextTens[1];
          const teamATricks = nextTricks.reduce(
            (sum, val, seat) => (seat % 2 === 0 ? sum + val : sum),
            0,
          );
          const totalTens = numSeats >= 6 ? 8 : 4;
          const majorityTricks = Math.ceil(mindiTotalTricks / 2);
          const won = teamATens > teamBTens || (teamATens === teamBTens && teamATricks >= majorityTricks);
          playTrumpChime(customization.soundEnabled);
          onMatchComplete(won, 'mindi');
          setPhase('done');
          setSummary({
            won,
            headline:
              teamATens === totalTens
                ? `Mindi Kot! (All ${totalTens} Tens)`
                : won
                  ? 'Your Team Captured Mindi!'
                  : 'Opponents Won Mindi',
            detail: `Tens (Dehla): Your Team took ${teamATens} vs ${teamBTens} (Tricks ${teamATricks}–${mindiTotalTricks - teamATricks}).`,
          });
          return;
        }

        if (gameMode === 'teendopaanch' && totalTricks >= 10) {
          const won = nextTricks[0] >= 5;
          playTrumpChime(customization.soundEnabled);
          onMatchComplete(won, 'teendopaanch');
          setPhase('done');
          setSummary({
            won,
            headline: won ? '5+ Tricks Target Met!' : 'Short of 5-Trick Target',
            detail: `You won ${nextTricks[0]}/5 · ${seatLabels[1]} ${nextTricks[1]}/3 · ${seatLabels[2]} ${nextTricks[2]}/2.`,
          });
          return;
        }

        if (gameMode === 'twentynine' && totalTricks >= 8) {
          // Last trick adds +1 point in 29
          const bonusA = winnerSeat % 2 === 0 ? 1 : 0;
          const finalA = next29Pts[0] + bonusA;
          const won = finalA >= twentyNineBid;
          playTrumpChime(customization.soundEnabled);
          onMatchComplete(won, 'twentynine');
          setPhase('done');
          setSummary({
            won,
            headline: won ? `29 Bid Made (${finalA} pts)!` : `Missed Bid (${finalA}/${twentyNineBid})`,
            detail: `Team Points: ${finalA} vs Bid ${twentyNineBid} (Opponents ${29 - finalA}).`,
          });
          return;
        }

        setTurnSeat(winnerSeat);
        setBanner(`${seatLabels[winnerSeat]} won the trick and leads next.`);
        if (winnerSeat === 0) {
          playTrumpChime(customization.soundEnabled);
          const gotDehla = gameMode === 'mindi' && currentTrick.some((p) => p.card.rank === '10');
          onCharacterReact?.(
            'happy',
            gotDehla ? 'Got the Dehla!' : 'Trick won!',
            'Tough lead!',
          );
        } else if (
          gameMode === 'mindi' &&
          winnerSeat % 2 === 1 &&
          currentTrick.some((p) => p.card.rank === '10')
        ) {
          onCharacterReact?.('shock', 'Lost a 10!', 'Captured the Dehla!');
        } else if (
          gameMode === 'twentynine' &&
          winnerSeat % 2 === 1 &&
          currentTrick.reduce((s, p) => s + twentyNineCardPoints(p.card), 0) >= 3
        ) {
          onCharacterReact?.('shock', 'Big points lost!', 'Sweet 29 haul!');
        }
      }, 1650);
      return () => clearTimer();
    }

    timerRef.current = window.setTimeout(() => {
      const botHand = hands[turnSeat] ?? [];
      if (botHand.length === 0) {
        setTurnSeat((turnSeat + 1) % numSeats);
        return;
      }
      const isBotVoidInLead = Boolean(leadSuit) && !botHand.some((c) => c.suit === leadSuit);
      let nextHideOwner = mindiHideOwnerSeat;

      const currentWinner =
        leadSuit && currentTrick.length > 0
          ? resolveMindiTrickWinner(
              currentTrick,
              mindiTrumpRevealed ? mindiHiddenTrump : null,
              numSeats >= 6,
            )
          : null;
      const partnerWinning = Boolean(currentWinner && currentWinner.seatIndex % 2 === turnSeat % 2);
      const trickHasTen = currentTrick.some((p) => p.card.rank === '10');

      const botHasRevealRight =
        gameMode === 'mindi' &&
        mindiSubMode === 'hide' &&
        !mindiTrumpRevealed &&
        isBotVoidInLead &&
        (nextHideOwner === null || nextHideOwner === turnSeat);

      // In Gujarat Hide Mode: keep Hukam hidden & slough another color if partner is winning (or low-value trick),
      // without permanently locking out other void players who later want to reveal it.
      const botChoosesToReveal =
        botHasRevealRight && !partnerWinning && (trickHasTen || botHand.length <= 5);
      if (botChoosesToReveal) {
        nextHideOwner = turnSeat;
        setMindiHideOwnerSeat(turnSeat);
      }

      let revealedNow = mindiTrumpRevealed;
      let returnedHidden: Card | null = null;
      let effectiveTrump =
        gameMode === 'mindi'
          ? revealedNow
            ? mindiHiddenTrump
            : leadSuit ?? 'spades'
          : trumpSuit ?? (leadSuit ?? 'spades');

      if (botChoosesToReveal && mindiHiddenCard) {
        revealedNow = true;
        returnedHidden = mindiHiddenCard;
        setMindiHiddenTrump(mindiHiddenCard.suit);
        setTrumpSuit(mindiHiddenCard.suit);
        setMindiTrumpRevealed(true);
        setMindiRevealedCard(mindiHiddenCard);
        setMindiRevealOverlay({
          card: mindiHiddenCard,
          by: seatLabels[turnSeat],
          returned: true,
        });
        setMindiHiddenCard(null);
        effectiveTrump = mindiHiddenCard.suit;
        playTrumpChime(customization.soundEnabled);
        onCharacterReact?.(
          'shock',
          `Hukam ${SUIT_SYMBOL[mindiHiddenCard.suit]} revealed!`,
          `${seatLabels[turnSeat]} revealed Hukam!`,
          'happy',
          turnSeat,
        );
      }

      const decision = chooseWhistBotCard(
        botHand,
        currentTrick,
        effectiveTrump,
        playedHistory,
        difficulty,
      );

      if (
        gameMode === 'mindi' &&
        mindiSubMode === 'cut' &&
        !revealedNow &&
        leadSuit &&
        decision.card.suit !== leadSuit
      ) {
        const revealedSuit = decision.card.suit;
        setMindiHiddenTrump(revealedSuit);
        setTrumpSuit(revealedSuit);
        setMindiTrumpRevealed(true);
        setMindiRevealedCard(decision.card);
        setMindiRevealOverlay({
          card: decision.card,
          by: `${seatLabels[turnSeat]} (Cut)`,
          returned: false,
        });
        playTrumpChime(customization.soundEnabled);
        onCharacterReact?.(
          'shock',
          `Hukam ${SUIT_SYMBOL[revealedSuit]} revealed!`,
          `Cut! ${SUIT_LABEL[revealedSuit]} is Hukam!`,
          'happy',
          turnSeat,
        );
      }

      playCardSnap(customization.soundEnabled);
      setHands((prev) =>
        prev.map((h, i) => {
          if (i === turnSeat) return h.filter((c) => c.id !== decision.card.id);
          if (i === 0 && returnedHidden) return sortHand([...h, returnedHidden]);
          return h;
        }),
      );
      setCurrentTrick((prev) => [...prev, {seatIndex: turnSeat, card: decision.card}]);
      setPlayedHistory((prev) => [...prev, decision.card]);
      setBanner(
        isBotVoidInLead && gameMode === 'mindi' && mindiSubMode === 'hide' && !revealedNow
          ? `${seatLabels[turnSeat]} kept Hukam hidden & emptied ${SUIT_SYMBOL[decision.card.suit]} (${
              partnerWinning ? 'onto partner' : 'slough'
            }).`
          : `${seatLabels[turnSeat]} played ${decision.card.rank}${SUIT_SYMBOL[decision.card.suit]}`,
      );
      setTurnSeat((turnSeat + 1) % numSeats);
    }, 1150);

    return () => clearTimer();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [phase, turnSeat, currentTrick.length, summary]);

  const playerHand = hands[0] ?? [];
  const leadSuit = currentTrick.length > 0 ? currentTrick[0].card.suit : null;
  const legalCards = getLegalWhistCards(playerHand, leadSuit);
  const legalIds = new Set(legalCards.map((c) => c.id));
  const playerIsVoidInLead =
    Boolean(leadSuit) && !playerHand.some((c) => c.suit === leadSuit) && turnSeat === 0;

  const pickMindiHiddenCard = (card: Card) => {
    if (gameMode !== 'mindi' || phase !== 'setup') return;
    playTrumpChime(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
    const restOfFirst5 = (hands[0] ?? []).filter((c) => c.id !== card.id);
    const fullPlayHand = arrangeHandByStyle(
      [...restOfFirst5, ...mindiPendingRest],
      arrangeStyle,
      false,
    );
    setMindiHiddenCard(card);
    setMindiHiddenTrump(card.suit);
    setMindiTrumpRevealed(false);
    setTrumpSuit(null);
    setHands((prev) => prev.map((h, i) => (i === 0 ? fullPlayHand : h)));
    setMindiPendingRest([]);
    setPhase('play');
    setBanner(
      `Hidden Hukam locked blindly face-down! No one knows what card is hiding. ${
        numSeats >= 6 ? '6P 2-Deck · 2nd identical card big. ' : ''
      }Your lead!`,
    );
    onCharacterReact?.('think', 'Hukam hidden blindly!', 'Who cuts first?', 'think', 1);
  };

  const playPlayerCard = (card: Card) => {
    if (phase !== 'play' || turnSeat !== 0 || currentTrick.length >= numSeats || summary) return;
    if (!legalIds.has(card.id)) {
      playInvalidBuzz(customization.soundEnabled);
      triggerHaptic('error', customization.hapticsEnabled);
      setBanner(`Must follow ${SUIT_LABEL[leadSuit!]} (${SUIT_SYMBOL[leadSuit!]})`);
      onCharacterReact?.('shock', `Follow ${SUIT_SYMBOL[leadSuit!]}!`);
      return;
    }

    let returnedHidden: Card | null = null;
    const revealedNow = mindiTrumpRevealed;
    if (gameMode === 'mindi' && !revealedNow && playerIsVoidInLead) {
      if (mindiSubMode === 'cut') {
        const revealedSuit = card.suit;
        setMindiHiddenTrump(revealedSuit);
        setMindiTrumpRevealed(true);
        setMindiRevealedCard(card);
        setMindiRevealOverlay({card, by: 'You (Cut)', returned: false});
        setTrumpSuit(revealedSuit);
        playTrumpChime(customization.soundEnabled);
        setBanner(`Hukam revealed as ${SUIT_LABEL[revealedSuit]} ${SUIT_SYMBOL[revealedSuit]}!`);
        onCharacterReact?.('happy', 'Hukam cut!', 'Whoa, trump revealed!');
      } else if (mindiHideOwnerSeat === null) {
        // Player is First Void in game and chose to keep Hukam hidden & empty another color!
        setMindiHideOwnerSeat(0);
      }
    }

    playCardSnap(customization.soundEnabled);
    triggerHaptic('tap', customization.hapticsEnabled);
    setSelectedCardId(null);
    onHoldRule(null);

    const isClosingTrick = currentTrick.length + 1 >= numSeats;
    let nextSeat0 = playerHand.filter((c) => c.id !== card.id);
    if (
      gameMode === 'mindi' &&
      mindiSubMode === 'hide' &&
      !returnedHidden &&
      !revealedNow &&
      mindiHiddenCard &&
      isClosingTrick &&
      nextSeat0.length === 0
    ) {
      returnedHidden = mindiHiddenCard;
      setMindiTrumpRevealed(true);
      setMindiRevealedCard(mindiHiddenCard);
      setMindiRevealOverlay({card: mindiHiddenCard, by: 'Final Trick', returned: true});
      setTrumpSuit(mindiHiddenCard.suit);
      setMindiHiddenCard(null);
      playTrumpChime(customization.soundEnabled);
    }
    if (returnedHidden) {
      nextSeat0 = sortHand([...nextSeat0, returnedHidden]);
    }

    setHands((prev) => prev.map((h, i) => (i === 0 ? nextSeat0 : h)));
    setCurrentTrick((prev) => [...prev, {seatIndex: 0, card}]);
    setPlayedHistory((prev) => [...prev, card]);
    setTurnSeat(1);
    setBanner(
      gameMode === 'mindi' && mindiSubMode === 'hide' && !revealedNow && playerIsVoidInLead
        ? `Kept Hukam hidden & emptied ${SUIT_SYMBOL[card.suit]}!`
        : `You played ${card.rank}${SUIT_SYMBOL[card.suit]}.`,
    );
  };

  const handleCardTap = (card: Card, isLegal: boolean) => {
    onHoldRule(null);
    if (turnSeat === 0 && isLegal && easyConfirmMode === 'confirm' && selectedCardId !== card.id) {
      setSelectedCardId(card.id);
      triggerHaptic('tap', customization.hapticsEnabled);
      return;
    }
    playPlayerCard(card);
  };

  return (
    <div className="space-y-4">
      {/* Mode Status HUD */}
      <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-white/10 text-xs">
        <span className="font-medium text-white/90">{banner}</span>
        <div className="tabular-nums text-[#F3D785] font-semibold">
          {gameMode === 'kachuful' &&
            `Round ${kachuRoundIdx + 1}/5 · Your Score ${kachuScores[0]} pts · Bid ${kachuBids[0]}`}
          {gameMode === 'mindi' &&
            `Tens (Dehla): You ${mindiTens[0]}–${mindiTens[1]} Opp · Hukam: ${
              mindiTrumpRevealed
                ? `${SUIT_LABEL[mindiHiddenTrump]} ${SUIT_SYMBOL[mindiHiddenTrump]}`
                : mindiSubMode === 'hide'
                  ? 'Hidden'
                  : 'Uncut'
            }`}
          {gameMode === 'teendopaanch' &&
            `Target: ${tricksWon[0]}/5 · Trump: ${trumpSuit ? SUIT_SYMBOL[trumpSuit] : '-'}`}
          {gameMode === 'courtpiece' &&
            `Tricks: You+N ${tricksWon[0] + tricksWon[2]}/7 · Rang: ${
              trumpSuit ? `${SUIT_LABEL[trumpSuit]} ${SUIT_SYMBOL[trumpSuit]}` : '-'
            }`}
          {gameMode === 'twentynine' &&
            `Team Pts: ${twentyNinePoints[0]}/${twentyNineBid} · Trump: ${
              trumpSuit ? SUIT_SYMBOL[trumpSuit] : '-'
            }`}
        </div>
      </div>

      {gameMode === 'mindi' && (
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
                  if (mindiSubMode !== opt.id) {
                    setMindiSubMode(opt.id);
                    setupRound(0, [0, 0, 0, 0], opt.id);
                  }
                }}
                className={`px-3 py-1.5 text-xs font-bold rounded-md whitespace-nowrap shrink-0 cursor-pointer ${
                  mindiSubMode === opt.id
                    ? 'bg-[#EED27E] text-[#1A1306]'
                    : 'text-white/75 hover:text-white'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
          <div className="text-xs text-emerald-100/80 tabular-nums">
            {numSeats >= 6
              ? '6P · 2-Deck (17 cards · 8 Tens · 2nd identical big)'
              : '4P · 1-Deck (13 tricks · 4 Tens)'}
          </div>
          {(() => {
            const totalTens = numSeats >= 6 ? 8 : 4;
            const remaining = Math.max(0, totalTens - mindiTens[0] - mindiTens[1]);
            const usTricks = tricksWon.reduce((s, v, i) => (i % 2 === 0 ? s + v : s), 0);
            const oppTricks = tricksWon.reduce((s, v, i) => (i % 2 === 1 ? s + v : s), 0);
            const hukamLabel = mindiTrumpRevealed
              ? `Hukam ${SUIT_SYMBOL[mindiHiddenTrump]}`
              : mindiSubMode === 'hide'
                ? 'Hukam Hidden'
                : 'Cut';
            return (
              <div className="w-full flex flex-wrap items-center justify-center gap-2 px-3 py-2 rounded-xl bg-[#061911]/90 border border-[#EED27E]/45 text-xs tabular-nums">
                <div className="flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-emerald-950/80 border border-emerald-400/45">
                  <span className="text-[10px] font-black tracking-wide text-emerald-300">US MINDI</span>
                  <span className="font-black text-white">
                    {mindiTens[0]}/{totalTens}
                  </span>
                  {mindiTenCards[0].map((c, idx) => (
                    <span
                      key={`us-10-${c.id}-${idx}`}
                      className={`px-1 py-0.5 rounded bg-[#FFFBF0] border border-[#EED27E] text-[10px] font-black leading-none ${
                        c.suit === 'hearts' || c.suit === 'diamonds' ? 'text-red-600' : 'text-slate-900'
                      }`}
                    >
                      10{SUIT_SYMBOL[c.suit]}
                    </span>
                  ))}
                  <span className="text-[11px] font-semibold text-emerald-100/85">· {usTricks}T</span>
                </div>
                <span className="text-[11px] font-extrabold text-[#F3D785] px-1">
                  {hukamLabel} · {remaining > 0 ? `${remaining} left` : `All ${totalTens} out`}
                </span>
                <div className="flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-rose-950/75 border border-rose-400/45">
                  <span className="text-[10px] font-black tracking-wide text-rose-300">OPP MINDI</span>
                  <span className="font-black text-white">
                    {mindiTens[1]}/{totalTens}
                  </span>
                  {mindiTenCards[1].map((c, idx) => (
                    <span
                      key={`opp-10-${c.id}-${idx}`}
                      className={`px-1 py-0.5 rounded bg-[#FFFBF0] border border-[#EED27E] text-[10px] font-black leading-none ${
                        c.suit === 'hearts' || c.suit === 'diamonds' ? 'text-red-600' : 'text-slate-900'
                      }`}
                    >
                      10{SUIT_SYMBOL[c.suit]}
                    </span>
                  ))}
                  <span className="text-[11px] font-semibold text-rose-100/85">· {oppTricks}T</span>
                </div>
              </div>
            );
          })()}
        </div>
      )}

      {/* Setup Phase Controls (Bidding / Trump Picking) */}
      {phase === 'setup' && (
        <div className="p-4 rounded-2xl bg-black/35 border border-[#EED27E]/50 space-y-3">
          {gameMode === 'mindi' && (
            <>
              <div className="text-xs font-semibold text-[#F3D785] text-center">
                Tap any 1 face-down card to hide as Hukam (Bandh) — or switch to Cut (Katte) above.
                When you run out of the led suit, tap the Hidden card to reveal it.
              </div>
              <div className="flex flex-wrap gap-2 justify-center pt-1">
                {playerHand.map((c, idx) => (
                  <PlayingCard
                    key={`${c.id}-${idx}`}
                    card={c}
                    faceDown
                    cardBack={customization.cardBack}
                    cardFace={customization.cardFace}
                    playable
                    dealIndex={idx}
                    size="md"
                    onClick={() => pickMindiHiddenCard(c)}
                  />
                ))}
              </div>
            </>
          )}
          {gameMode === 'kachuful' && (
            <>
              <div className="text-xs font-semibold text-[#F3D785]">
                Predict Exact Tricks (0 – {KACHUFUL_ROUNDS[kachuRoundIdx]} cards)
              </div>
              <div className="flex flex-wrap items-center gap-2">
                {Array.from({length: (KACHUFUL_ROUNDS[kachuRoundIdx] ?? 3) + 1}).map((_, bidVal) => (
                  <button
                    key={bidVal}
                    type="button"
                    onClick={() => {
                      const botBids = [1, 2, 3].map((seat) => {
                        const h = hands[seat] ?? [];
                        const trumps = trumpSuit ? h.filter((c) => c.suit === trumpSuit).length : 0;
                        const aces = h.filter((c) => c.rank === 'A' || c.rank === 'K').length;
                        return Math.min(h.length, Math.max(0, Math.round((trumps + aces) * 0.65)));
                      });
                      setKachuBids([bidVal, botBids[0], botBids[1], botBids[2]]);
                      setPhase('play');
                      setBanner(`Bid locked: ${bidVal} tricks. Your lead!`);
                    }}
                    className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer tabular-nums"
                  >
                    Bid {bidVal}
                  </button>
                ))}
              </div>
            </>
          )}

          {(gameMode === 'teendopaanch' || gameMode === 'courtpiece' || gameMode === 'twentynine') && (
            <>
              {gameMode === 'twentynine' && (
                <div className="space-y-1.5">
                  <div className="text-xs font-semibold text-[#F3D785]">
                    Step 1: Choose Team Point Bid (Target 16–22)
                  </div>
                  <div className="flex flex-wrap gap-2">
                    {[16, 17, 18, 20, 22].map((b) => (
                      <button
                        key={b}
                        type="button"
                        onClick={() => setTwentyNineBid(b)}
                        className={`px-3 py-1.5 rounded-lg text-xs font-bold cursor-pointer tabular-nums ${
                          twentyNineBid === b
                            ? 'bg-[#EED27E] text-[#1A1306]'
                            : 'bg-white/10 text-white'
                        }`}
                      >
                        {b} pts
                      </button>
                    ))}
                  </div>
                </div>
              )}

              <div className="text-xs font-semibold text-[#F3D785]">
                {gameMode === 'courtpiece'
                  ? 'Inspect your 5 cards below and pick Rang (Trump):'
                  : 'Select Trump Suit (Hukam) to begin tricks:'}
              </div>
              <div className="flex flex-wrap gap-2">
                {SUITS.map((s) => (
                  <button
                    key={s}
                    type="button"
                    onClick={() => {
                      setTrumpSuit(s);
                      if (gameMode === 'courtpiece' && pendingCourtCards.length > 0) {
                        setHands((prev) =>
                          prev.map((h, i) => (i === 0 ? sortHand([...h, ...pendingCourtCards]) : h)),
                        );
                        setPendingCourtCards([]);
                      }
                      setPhase('play');
                      setBanner(
                        `Trump set to ${SUIT_LABEL[s]} ${SUIT_SYMBOL[s]}. Your lead!`,
                      );
                    }}
                    className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] text-xs font-bold cursor-pointer"
                  >
                    {SUIT_SYMBOL[s]} {SUIT_LABEL[s]}
                  </button>
                ))}
              </div>
            </>
          )}
        </div>
      )}

      {/* Opponent Seats */}
      <div className={`grid gap-2 text-center text-xs ${numSeats === 3 ? 'grid-cols-2' : 'grid-cols-3'}`}>
        {Array.from({length: numSeats - 1}).map((_, i) => {
          const seat = i + 1;
          const isPartner =
            (gameMode === 'mindi' && seat % 2 === 0) ||
            (seat === 2 && (gameMode === 'courtpiece' || gameMode === 'twentynine'));
          return (
            <div
              key={seat}
              className={`rounded-xl px-2 py-2 border ${
                turnSeat === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
              }`}
            >
              <div className="font-semibold truncate">
                {seatLabels[seat]}
                {isPartner ? ' (Partner)' : ''}
              </div>
              <div className="text-white/75 tabular-nums mt-0.5">
                {hands[seat]?.length ?? 0} cards · {tricksWon[seat]} won
                {gameMode === 'kachuful' ? ` (Bid ${kachuBids[seat]})` : ''}
              </div>
            </div>
          );
        })}
      </div>

      {/* Center Trick Felt */}
      <div
        className={`py-6 px-4 rounded-2xl border transition-colors flex flex-col items-center justify-center min-h-[165px] ${
          isSlidingToPlay ? 'bg-[#EED27E]/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
        }`}
      >
        {isSlidingToPlay && (
          <p className="text-xs font-semibold text-[#F3D785] mb-2">Release card above to play</p>
        )}
        {gameMode === 'mindi' &&
          mindiSubMode === 'hide' &&
          !mindiTrumpRevealed &&
          playerIsVoidInLead &&
          mindiHiddenCard && (
            <div className="mb-3 flex flex-col items-center gap-1.5">
              <button
                type="button"
                onClick={() => {
                  const revealedCard = mindiHiddenCard;
                  setMindiHideOwnerSeat(0);
                  setMindiTrumpRevealed(true);
                  setMindiRevealedCard(revealedCard);
                  setMindiRevealOverlay({card: revealedCard, by: 'You', returned: true});
                  setTrumpSuit(revealedCard.suit);
                  setMindiHiddenCard(null);
                  setHands((prev) =>
                    prev.map((h, i) => (i === 0 ? sortHand([...h, revealedCard]) : h)),
                  );
                  playTrumpChime(customization.soundEnabled);
                  setBanner(
                    `Hidden Hukam revealed: ${SUIT_LABEL[revealedCard.suit]} ${SUIT_SYMBOL[revealedCard.suit]}!`,
                  );
                  onCharacterReact?.('happy', 'Hukam open!', 'Watch that trump!');
                }}
                className="px-4 py-1.5 rounded-xl bg-[#EED27E] text-[#1A1306] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer whitespace-nowrap shrink-0"
              >
                <Eye className="w-3.5 h-3.5" />
                Reveal Hidden Hukam
              </button>
              <span className="text-[11px] text-emerald-100/80 text-center">
                Out of led suit — tap the Hidden card or button to reveal Hukam, or discard any other color!
              </span>
            </div>
          )}
        <div className="flex flex-wrap items-center justify-center gap-4">
          {gameMode === 'mindi' && mindiSubMode === 'hide' && !mindiTrumpRevealed && mindiHiddenCard && (() => {
            const canTapReveal = playerIsVoidInLead;
            const handleHiddenReveal = () => {
              if (!canTapReveal) return;
              const revealedCard = mindiHiddenCard;
              setMindiHideOwnerSeat(0);
              setMindiTrumpRevealed(true);
              setMindiRevealedCard(revealedCard);
              setMindiRevealOverlay({card: revealedCard, by: 'You', returned: true});
              setTrumpSuit(revealedCard.suit);
              setMindiHiddenCard(null);
              setHands((prev) =>
                prev.map((h, i) => (i === 0 ? sortHand([...h, revealedCard]) : h)),
              );
              playTrumpChime(customization.soundEnabled);
              setBanner(
                `Hidden Hukam revealed: ${SUIT_LABEL[revealedCard.suit]} ${SUIT_SYMBOL[revealedCard.suit]}!`,
              );
              onCharacterReact?.('happy', 'Hukam open!', 'Watch that trump!');
            };
            return (
              <button
                type="button"
                disabled={!canTapReveal}
                onClick={handleHiddenReveal}
                className={`flex flex-col items-center gap-1 pr-3 border-r border-white/15 ${
                  canTapReveal ? 'cursor-pointer' : 'cursor-default'
                }`}
              >
                <div className={canTapReveal ? 'rounded-lg ring-2 ring-[#EED27E]' : ''}>
                  <PlayingCard
                    card={mindiHiddenCard}
                    faceDown
                    cardBack={customization.cardBack}
                    size="sm"
                  />
                </div>
                <span className="text-[10px] text-[#F3D785] font-semibold">
                  {canTapReveal ? 'Tap to Reveal' : 'Hidden Hukam'}
                </span>
              </button>
            );
          })()}
          {gameMode === 'mindi' && mindiTrumpRevealed && mindiRevealedCard && (
            <button
              type="button"
              onClick={() =>
                setMindiRevealOverlay({
                  card: mindiRevealedCard,
                  by: 'Current Hukam',
                  returned: false,
                })
              }
              className="flex flex-col items-center gap-1 pr-3 border-r border-white/15 cursor-pointer"
            >
              <div className="rounded-lg ring-2 ring-[#EED27E]">
                <PlayingCard
                  card={mindiRevealedCard}
                  cardFace={customization.cardFace}
                  size="sm"
                />
              </div>
              <span className="text-[10px] text-[#F3D785] font-extrabold">
                Hukam {mindiRevealedCard.rank}
                {SUIT_SYMBOL[mindiRevealedCard.suit]}
              </span>
            </button>
          )}
          {currentTrick.length === 0 ? (
            <p className="text-xs text-white/65">
              {phase === 'setup'
                ? 'Complete round setup above to start playing.'
                : turnSeat === 0
                  ? 'Tap or slide a highlighted card upward to lead.'
                  : `Waiting for ${seatLabels[turnSeat]}...`}
            </p>
          ) : (
            (() => {
              const trickCompleted = currentTrick.length === numSeats;
              const effectiveTrumpForPreview =
                gameMode === 'mindi'
                  ? mindiTrumpRevealed
                    ? mindiHiddenTrump
                    : null
                  : trumpSuit ?? currentTrick[0].card.suit;
              const previewWinner = trickCompleted
                ? gameMode === 'twentynine'
                  ? resolve29Winner(currentTrick, trumpSuit ?? 'spades')
                  : gameMode === 'mindi'
                    ? resolveMindiTrickWinner(currentTrick, effectiveTrumpForPreview, numSeats >= 6)
                    : getCurrentTrickWinner(
                        currentTrick,
                        effectiveTrumpForPreview ?? currentTrick[0].card.suit,
                      )
                : null;
              const previewWinnerSeat = previewWinner ? previewWinner.seatIndex : null;
              return (
                <div className="flex flex-col items-center gap-2">
                  {previewWinnerSeat !== null && (
                    <span className="text-[11px] font-bold text-[#F3D785]">
                      {seatLabels[previewWinnerSeat]} wins the trick
                    </span>
                  )}
                  <div className="flex flex-wrap items-center justify-center gap-x-5 gap-y-6 py-3">
                    {currentTrick.map((play, idx) => {
                      const isLatest = idx === currentTrick.length - 1;
                      const isWinner = previewWinnerSeat === play.seatIndex;
                      const compassMotion =
                        play.seatIndex === 0
                          ? 'translate-y-1.5'
                          : play.seatIndex === 2
                            ? '-translate-y-1.5'
                            : '';
                      return (
                        <div
                          key={`${play.card.id}-${play.seatIndex}-${idx}`}
                          className={`flex flex-col items-center gap-1.5 transition-transform ${compassMotion}`}
                        >
                          <PlayingCard
                            card={play.card}
                            cardBack={customization.cardBack}
                            cardFace={customization.cardFace}
                            largeIndex={customization.largeIndex}
                            roundedCorners={customization.roundedCorners}
                            size="md"
                            entryDirection={getSeatEntryDirection(play.seatIndex, numSeats)}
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
                    })}
                  </div>
                </div>
              );
            })()
          )}
        </div>
      </div>

      {/* Player Hand */}
      <div className="pt-3 border-t border-white/10 space-y-2">
        <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
          <span className="font-semibold">
            {playerName}
            {phase === 'play' && turnSeat === 0 ? ' · Your Turn' : ''}
          </span>
          <div className="flex flex-wrap items-center gap-3">
            {!(gameMode === 'mindi' && phase === 'setup') && playerHand.length > 1 && (
              <ArrangeHandBar
                styles={['color', 'rank']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  setHands((prev) =>
                    prev.map((h, i) =>
                      i === 0
                        ? arrangeHandByStyle(h, style, gameMode === 'twentynine')
                        : h,
                    ),
                  );
                  playCardSnap(customization.soundEnabled);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
              />
            )}
            <span className="text-white/75 tabular-nums">
              {playerHand.length} cards · {tricksWon[0]} won
            </span>
          </div>
        </div>
        <div className="flex items-center -space-x-2 sm:-space-x-1.5 overflow-x-auto pb-2 pt-3 px-2">
          {playerHand.map((card, idx) => {
            const isTurn = phase === 'play' && turnSeat === 0 && currentTrick.length < numSeats && !summary;
            const isLegal = legalIds.has(card.id);
            return (
              <PlayingCard
                key={`${card.id}-${idx}`}
                card={card}
                cardBack={customization.cardBack}
                cardFace={customization.cardFace}
                largeIndex={customization.largeIndex}
                roundedCorners={customization.roundedCorners}
                playable={isTurn && isLegal}
                dimmed={isTurn && !isLegal}
                selected={selectedCardId === card.id}
                dealIndex={idx % 12}
                onDragStateChange={setIsSlidingToPlay}
                onClick={() => handleCardTap(card, isLegal)}
                onSwipeUp={() => playPlayerCard(card)}
                onLongPress={() => {
                  triggerHaptic('tap', customization.hapticsEnabled);
                  onHoldRule(
                    describeCardInGame(
                      card,
                      gameMode,
                      gameMode === 'mindi' && !mindiTrumpRevealed ? null : trumpSuit ?? 'spades',
                      leadSuit ?? 'spades',
                      isLegal,
                    ),
                  );
                }}
              />
            );
          })}
        </div>
      </div>

      {summary && (
        <div className="p-5 rounded-2xl bg-black/55 border border-[#EED27E]/60 text-center space-y-3">
          <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#EED27E]">
            <ShieldCheck className="w-4 h-4" />
            {summary.won ? 'Victory' : 'Round Complete'}
          </div>
          <div className="font-display text-xl font-bold text-white">{summary.headline}</div>
          <p className="text-xs text-emerald-100/80">{summary.detail}</p>
          <div className="flex flex-wrap items-center justify-center gap-2.5">
            <button
              type="button"
              onClick={() => setupRound(0, [0, 0, 0, 0])}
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
      {mindiRevealOverlay && (() => {
        const { card, by, returned } = mindiRevealOverlay;
        const isRed = card.suit === 'hearts' || card.suit === 'diamonds';
        const isCurrent = by === 'Current Hukam';
        return (
          <div
            role="dialog"
            aria-modal="true"
            aria-label={isCurrent ? 'Active Hukam card' : 'Hidden Hukam revealed'}
            onClick={() => setMindiRevealOverlay(null)}
            className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 cursor-pointer"
          >
            <div className="flex flex-col sm:flex-row items-center gap-4 max-w-sm rounded-2xl border-2 border-[#EED27E] bg-[#071F15]/95 px-5 py-4 shadow-2xl">
              <div className="rounded-xl ring-2 ring-[#EED27E] p-0.5 shrink-0">
                <PlayingCard
                  card={card}
                  cardFace={customization.cardFace}
                  size="md"
                />
              </div>
              <div className="flex flex-col items-center sm:items-start text-center sm:text-left gap-1">
                <span className="inline-block rounded-md border border-[#EED27E]/65 bg-[#EED27E]/15 px-2 py-0.5 text-[10px] font-black tracking-wider text-[#EED27E]">
                  {isCurrent ? 'ACTIVE HUKAM' : 'HIDDEN HUKAM REVEALED'}
                </span>
                <div
                  className={`font-display text-lg font-extrabold leading-tight ${
                    isRed ? 'text-red-300' : 'text-white'
                  }`}
                >
                  {card.rank}
                  {SUIT_SYMBOL[card.suit]} · {SUIT_LABEL[card.suit]} is Hukam!
                </div>
                <p className="text-xs font-medium text-emerald-100/90">
                  {isCurrent
                    ? 'Trump suit for the rest of this round'
                    : returned
                      ? `Revealed by ${by} · Returned to your hand`
                      : `Revealed by ${by}`}
                </p>
                <span className="pt-0.5 text-[10px] text-white/55">
                  Tap anywhere to continue
                </span>
              </div>
            </div>
          </div>
        );
      })()}
    </div>
  );
}
