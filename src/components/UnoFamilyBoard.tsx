import {Sparkles, Zap} from 'lucide-react';
import {useEffect, useRef, useState} from 'react';
import {describeCardInGame} from '../data/gameRules';
import {getScaledPacing} from '../utils/gamePacing';
import {getEffectiveUnoTwists} from '../utils/storage';
import {
  type CardArrangeStyle,
  SUIT_SYMBOL,
  arrangeHandByStyle,
  createStandardDeck,
  shuffleDeck,
  sortHand,
} from '../engine/cards';
import type {AIDifficulty, Card, DeckCustomization, GameMode, Rank, Suit, UnoTwistSettings} from '../types/game';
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

export type UnoFamilyMode = 'uno' | 'gofish' | 'oldmaid' | 'thirtyone';

type UnoColor = 'red' | 'yellow' | 'green' | 'blue' | 'wild';
type UnoValue =
  | '0' | '1' | '2' | '3' | '4' | '5' | '6' | '7' | '8' | '9'
  | 'skip' | 'reverse' | '+2' | 'skipall'
  | 'wild' | '+4' | '+6' | 'swap' | 'shuffle';

interface UnoCard {
  id: string;
  color: UnoColor;
  value: UnoValue;
}

const UNO_COLORS: Exclude<UnoColor, 'wild'>[] = ['red', 'yellow', 'green', 'blue'];

const UNO_COLOR_STYLE: Record<
  UnoColor,
  {bg: string; text: string; cornerText: string; label: string; badge: string; badgeText: string}
> = {
  red: {
    bg: 'from-[#FF3B4E] via-[#D90429] to-[#7A0116] border-[#FFFDF8]',
    text: 'text-[#B80222]',
    cornerText: 'text-white drop-shadow-[0_1px_2px_rgba(0,0,0,0.65)]',
    label: 'Red',
    badge: 'bg-[#D90429]',
    badgeText: 'text-white',
  },
  yellow: {
    bg: 'from-[#FFE14D] via-[#F5B301] to-[#B37400] border-[#FFFDF8]',
    text: 'text-[#7A4B00]',
    cornerText: 'text-[#1F1200] drop-shadow-[0_1px_1px_rgba(255,255,255,0.5)]',
    label: 'Yellow',
    badge: 'bg-[#F5B301]',
    badgeText: 'text-[#1F1200]',
  },
  green: {
    bg: 'from-[#28DF78] via-[#00994D] to-[#004F27] border-[#FFFDF8]',
    text: 'text-[#006E37]',
    cornerText: 'text-white drop-shadow-[0_1px_2px_rgba(0,0,0,0.65)]',
    label: 'Green',
    badge: 'bg-[#00994D]',
    badgeText: 'text-white',
  },
  blue: {
    bg: 'from-[#3395FF] via-[#0059D6] to-[#00286E] border-[#FFFDF8]',
    text: 'text-[#003F9E]',
    cornerText: 'text-white drop-shadow-[0_1px_2px_rgba(0,0,0,0.65)]',
    label: 'Blue',
    badge: 'bg-[#0059D6]',
    badgeText: 'text-white',
  },
  wild: {
    bg: 'from-[#372B4A] via-[#1B1526] to-[#07050A] border-[#F3CF6B]',
    text: 'text-white',
    cornerText: 'text-[#FDE89F] drop-shadow-[0_1px_2px_rgba(0,0,0,0.85)]',
    label: 'Wild',
    badge: 'bg-[#1B1526]',
    badgeText: 'text-white',
  },
};

function unoSymbol(value: UnoValue): string {
  if (value === 'skip') return '⊘';
  if (value === 'skipall') return 'ALL';
  if (value === 'reverse') return '⇄';
  if (value === '+2') return '+2';
  if (value === 'wild') return 'W';
  if (value === '+4') return '+4';
  if (value === '+6') return '+6';
  if (value === 'swap') return '⇄H';
  if (value === 'shuffle') return 'SHF';
  return value;
}

function drawPenaltyPower(value: UnoValue): number {
  if (value === '+2') return 2;
  if (value === '+4') return 4;
  if (value === '+6') return 6;
  return 0;
}

function buildUnoDeck(twists: UnoTwistSettings): UnoCard[] {
  const deck: UnoCard[] = [];
  let seq = 0;
  for (const c of UNO_COLORS) {
    deck.push({id: `uno-${seq++}`, color: c, value: '0'});
    const numVals: UnoValue[] = ['1', '2', '3', '4', '5', '6', '7', '8', '9', 'skip', 'reverse', '+2'];
    for (const v of numVals) {
      deck.push({id: `uno-${seq++}`, color: c, value: v});
      deck.push({id: `uno-${seq++}`, color: c, value: v});
    }
    if (twists.skipEveryone) {
      deck.push({id: `uno-${seq++}`, color: c, value: 'skipall'});
    }
  }
  for (let i = 0; i < 4; i++) {
    deck.push({id: `uno-${seq++}`, color: 'wild', value: 'wild'});
    deck.push({id: `uno-${seq++}`, color: 'wild', value: '+4'});
  }
  if (twists.wildPlus6) {
    for (let i = 0; i < 2; i++) deck.push({id: `uno-${seq++}`, color: 'wild', value: '+6'});
  }
  if (twists.swapHands) {
    for (let i = 0; i < 2; i++) deck.push({id: `uno-${seq++}`, color: 'wild', value: 'swap'});
  }
  if (twists.shuffleHands) {
    for (let i = 0; i < 2; i++) deck.push({id: `uno-${seq++}`, color: 'wild', value: 'shuffle'});
  }
  for (let i = deck.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [deck[i], deck[j]] = [deck[j], deck[i]];
  }
  return deck;
}

function UnoCardView({
  card,
  playable = false,
  dimmed = false,
  size = 'md',
  onClick,
  onLongPress,
}: {
  card: UnoCard;
  playable?: boolean;
  dimmed?: boolean;
  size?: 'md' | 'lg';
  onClick?: () => void;
  onLongPress?: () => void;
}) {
  const st = UNO_COLOR_STYLE[card.color];
  const sym = unoSymbol(card.value);
  const isWild = card.color === 'wild';
  const dims = size === 'lg' ? 'w-22 h-32 sm:w-24 sm:h-36' : 'w-16 h-24 sm:w-18 sm:h-26';
  let holdTimer: number | null = null;

  return (
    <div
      role={onClick ? 'button' : undefined}
      tabIndex={onClick && !dimmed ? 0 : undefined}
      onPointerDown={() => {
        if (onLongPress) {
          holdTimer = window.setTimeout(onLongPress, 360);
        }
      }}
      onPointerUp={() => {
        if (holdTimer) window.clearTimeout(holdTimer);
      }}
      onPointerLeave={() => {
        if (holdTimer) window.clearTimeout(holdTimer);
      }}
      onClick={() => {
        if (onClick && !dimmed) onClick();
      }}
      onContextMenu={(e) => e.preventDefault()}
      className={`${dims} rounded-xl border-2 bg-gradient-to-br ${st.bg} relative overflow-hidden select-none shrink-0 flex flex-col justify-between p-1.5 transition-transform ${
        playable && !dimmed
          ? 'ring-2 ring-[#F3CF6B] shadow-[0_6px_0_rgba(0,0,0,0.48),0_0_18px_rgba(243,207,107,0.58)] -translate-y-1.5 hover:-translate-y-3 cursor-pointer'
          : dimmed
            ? 'opacity-100 brightness-[0.82] saturate-[0.92] shadow-[0_3px_0_rgba(0,0,0,0.42)] cursor-not-allowed'
            : 'shadow-[0_4px_0_rgba(0,0,0,0.45),0_10px_20px_rgba(0,0,0,0.48)]'
      }`}
    >
      <div className="absolute inset-0 bg-gradient-to-br from-white/30 via-white/5 to-transparent pointer-events-none" />
      <div
        className={`absolute inset-[3px] rounded-[9px] border pointer-events-none ${
          isWild ? 'border-[#F3CF6B]/55' : 'border-white/35'
        }`}
      />
      <span className={`relative z-10 text-[11px] font-display font-black leading-none ${st.cornerText}`}>
        {sym}
      </span>
      <div
        className={`relative z-10 mx-auto my-auto ${
          size === 'lg' ? 'w-14 h-20 sm:w-16 sm:h-22' : 'w-11 h-15 sm:w-12 sm:h-17'
        } rounded-[50%] -rotate-18 shadow-inner flex items-center justify-center overflow-hidden ${
          isWild
            ? 'bg-[#140F1D] border-2 border-[#F3CF6B]'
            : 'bg-[#FFFDF8] border border-black/15'
        }`}
      >
        {isWild && (
          <div className="absolute inset-0 grid grid-cols-2 grid-rows-2">
            <div className="bg-[#FF2E43]" />
            <div className="bg-[#1280FF]" />
            <div className="bg-[#12C967]" />
            <div className="bg-[#FFC814]" />
          </div>
        )}
        <span
          className={`relative z-10 font-display font-black rotate-18 ${
            sym.length >= 3
              ? size === 'lg'
                ? 'text-lg sm:text-xl'
                : 'text-xs sm:text-sm'
              : size === 'lg'
                ? 'text-2xl sm:text-3xl'
                : 'text-xl sm:text-2xl'
          } ${isWild ? 'text-white drop-shadow-[0_2px_4px_rgba(0,0,0,0.92)]' : `${st.text} drop-shadow-[0_1px_1px_rgba(0,0,0,0.18)]`}`}
        >
          {sym}
        </span>
      </div>
      <span className={`relative z-10 text-[11px] font-display font-black leading-none self-end rotate-180 ${st.cornerText}`}>
        {sym}
      </span>
    </div>
  );
}

function stripOldMaidPairs(hand: Card[]): {cleaned: Card[]; removedPairs: number} {
  const counts = new Map<Rank, Card[]>();
  for (const c of hand) {
    const arr = counts.get(c.rank) ?? [];
    arr.push(c);
    counts.set(c.rank, arr);
  }
  const kept: Card[] = [];
  let pairs = 0;
  for (const list of counts.values()) {
    pairs += Math.floor(list.length / 2);
    if (list.length % 2 === 1) kept.push(list[list.length - 1]);
  }
  return {cleaned: sortHand(kept), removedPairs: pairs};
}

function extractBooks(hand: Card[]): {remaining: Card[]; newBooks: Rank[]} {
  const byRank = new Map<Rank, Card[]>();
  for (const c of hand) {
    const list = byRank.get(c.rank) ?? [];
    list.push(c);
    byRank.set(c.rank, list);
  }
  const rem: Card[] = [];
  const books: Rank[] = [];
  for (const [rank, list] of byRank.entries()) {
    if (list.length === 4) books.push(rank);
    else rem.push(...list);
  }
  return {remaining: sortHand(rem), newBooks: books};
}

function thirtyOneCardVal(rank: Rank): number {
  if (rank === 'A') return 11;
  if (['K', 'Q', 'J', '10'].includes(rank)) return 10;
  return Number(rank);
}

function thirtyOneScore(hand: Card[]): number {
  if (hand.length === 3 && hand[0].rank === hand[1].rank && hand[1].rank === hand[2].rank) {
    return 30.5;
  }
  const bySuit: Record<Suit, number> = {spades: 0, hearts: 0, clubs: 0, diamonds: 0};
  for (const c of hand) bySuit[c.suit] += thirtyOneCardVal(c.rank);
  return Math.max(...Object.values(bySuit));
}

interface UnoFamilyBoardProps {
  gameMode: UnoFamilyMode;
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

export function UnoFamilyBoard({
  gameMode,
  playerName,
  seatLabels,
  customization,
  resetSignal,
  onHoldRule,
  onMatchComplete,
  onCharacterReact,
  onReturnLobby,
}: UnoFamilyBoardProps) {
  const totalPlayers = Math.max(2, seatLabels.length);
  const allSeats = Array.from({length: totalPlayers}, (_, i) => i);
  const rivalSeats = Array.from({length: totalPlayers - 1}, (_, i) => i + 1);

  const [banner, setBanner] = useState('');
  const [summary, setSummary] = useState<{won: boolean; headline: string; detail: string} | null>(null);
  const [arrangeStyle, setArrangeStyle] = useState<CardArrangeStyle>('sets');

  const unoTwists = getEffectiveUnoTwists(customization);
  const unoTwistKey = `${unoTwists.stacking}-${unoTwists.swapHands}-${unoTwists.shuffleHands}-${unoTwists.sevenZero}-${unoTwists.wildPlus6}-${unoTwists.skipEveryone}`;

  // ── 1. UNO STATE ───────────────────────────────────────────────────
  const [unoHands, setUnoHands] = useState<UnoCard[][]>([[], [], [], []]);
  const [unoDeck, setUnoDeck] = useState<UnoCard[]>([]);
  const [unoDiscard, setUnoDiscard] = useState<UnoCard[]>([]);
  const [unoColor, setUnoColor] = useState<Exclude<UnoColor, 'wild'>>('red');
  const [unoTurn, setUnoTurn] = useState(0);
  const [unoDir, setUnoDir] = useState<1 | -1>(1);
  const [unoCalled, setUnoCalled] = useState(false);
  const [unoWildCard, setUnoWildCard] = useState<UnoCard | null>(null);
  const [unoSwapPending, setUnoSwapPending] = useState<{card: UnoCard; chosenWild?: Exclude<UnoColor, 'wild'>} | null>(null);
  const [unoPendingStack, setUnoPendingStack] = useState<{amount: number; minPower: number} | null>(null);
  const [unoLastActor, setUnoLastActor] = useState<{cardId: string; label: string} | null>(null);
  const unoExtraDelayRef = useRef(0);

  // ── 2. GO FISH STATE ───────────────────────────────────────────────
  const [gfHands, setGfHands] = useState<Card[][]>([[], [], [], []]);
  const [gfPond, setGfPond] = useState<Card[]>([]);
  const [gfBooks, setGfBooks] = useState<Rank[][]>([[], [], [], []]);
  const [gfTurn, setGfTurn] = useState(0);
  const [gfTarget, setGfTarget] = useState(1);

  // ── 3. OLD MAID STATE ──────────────────────────────────────────────
  const [omHands, setOmHands] = useState<Card[][]>([[], [], [], []]);
  const [omTurn, setOmTurn] = useState(0);

  // ── 4. 31 (SCAT) STATE ─────────────────────────────────────────────
  const [toHands, setToHands] = useState<Card[][]>([[], [], [], []]);
  const [toDeck, setToDeck] = useState<Card[]>([]);
  const [toDiscard, setToDiscard] = useState<Card[]>([]);
  const [toTurn, setToTurn] = useState(0);
  const [toDrawn, setToDrawn] = useState(false);
  const [toKnocker, setToKnocker] = useState<number | null>(null);
  const [toLastActor, setToLastActor] = useState<{seat: number; cardId: string; label: string} | null>(null);

  const dealNew = () => {
    setSummary(null);
    onHoldRule(null);
    setArrangeStyle(gameMode === 'thirtyone' ? 'color' : 'sets');
    for (let i = 0; i < 3; i++) playCardDeal(customization.soundEnabled, i);

    if (gameMode === 'uno') {
      const deck = buildUnoDeck(unoTwists);
      const h = allSeats.map((s) => deck.slice(s * 7, s * 7 + 7));
      let idx = totalPlayers * 7;
      while (deck[idx]?.color === 'wild') idx++;
      const starter = deck[idx];
      const rem = [...deck.slice(totalPlayers * 7, idx), ...deck.slice(idx + 1)];
      setUnoHands(h);
      setUnoDiscard([starter]);
      setUnoDeck(rem);
      setUnoColor(starter.color === 'wild' ? 'red' : starter.color);
      setUnoTurn(0);
      setUnoDir(1);
      setUnoCalled(false);
      setUnoWildCard(null);
      setUnoSwapPending(null);
      setUnoPendingStack(null);
      setUnoLastActor(null);
      setBanner(`Match Color (${UNO_COLOR_STYLE[starter.color === 'wild' ? 'red' : starter.color].label}) or Value (${unoSymbol(starter.value)})!`);
      return;
    }

    const deck = shuffleDeck(createStandardDeck());

    if (gameMode === 'gofish') {
      const h = allSeats.map((s) => extractBooks(deck.slice(s * 5, s * 5 + 5)));
      setGfHands(h.map((x) => x.remaining));
      setGfBooks(h.map((x) => x.newBooks));
      setGfPond(deck.slice(totalPlayers * 5));
      setGfTurn(0);
      setGfTarget(1);
      setBanner('Pick a rival seat and tap any rank in your hand to ask for matching cards.');
      return;
    }

    if (gameMode === 'oldmaid') {
      const maidDeck = deck.filter((c) => !(c.rank === 'Q' && c.suit !== 'spades'));
      const raw: Card[][] = allSeats.map(() => []);
      maidDeck.forEach((c, i) => raw[i % totalPlayers].push(c));
      const cleaned = raw.map((h) => stripOldMaidPairs(h).cleaned);
      setOmHands(cleaned);
      setOmTurn(0);
      setBanner('Pairs cleared! Draw 1 face-down card from the previous neighbor.');
      return;
    }

    if (gameMode === 'thirtyone') {
      const h = allSeats.map((s) => sortHand(deck.slice(s * 3, s * 3 + 3)));
      setToHands(h);
      setToDiscard([deck[totalPlayers * 3]]);
      setToDeck(deck.slice(totalPlayers * 3 + 1));
      setToTurn(0);
      setToDrawn(false);
      setToKnocker(null);
      setToLastActor(null);
      setBanner('Draw from Stock or Discard, then discard 1 card—or Knock!');
    }
  };

  useEffect(() => {
    dealNew();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, resetSignal, totalPlayers, unoTwistKey]);

  // ── UNO LOGIC ──────────────────────────────────────────────────────
  const unoTop = unoDiscard[unoDiscard.length - 1];
  const isUnoLegal = (card: UnoCard) => {
    if (unoTwists.stacking && unoPendingStack) {
      return drawPenaltyPower(card.value) >= unoPendingStack.minPower;
    }
    if (!unoTop) return true;
    if (card.color === 'wild') return true;
    return card.color === unoColor || card.value === unoTop.value;
  };

  const acceptPendingStackDraw = (seat: number) => {
    if (!unoPendingStack) return;
    let workingDeck = [...unoDeck];
    let workingDiscard = [...unoDiscard];
    const drawn: UnoCard[] = [];
    for (let i = 0; i < unoPendingStack.amount; i++) {
      if (workingDeck.length === 0 && workingDiscard.length > 1) {
        const top = workingDiscard[workingDiscard.length - 1];
        workingDeck = workingDiscard.slice(0, -1).sort(() => Math.random() - 0.5);
        workingDiscard = [top];
      }
      const c = workingDeck.shift();
      if (c) drawn.push(c);
    }
    const nextHands = unoHands.map((h, i) => (i === seat ? [...h, ...drawn] : h));
    const pacing = getScaledPacing('uno', customization);
    unoExtraDelayRef.current = pacing.penaltyHoldMs;
    const victimName = seat === 0 ? 'YOU' : seatLabels[seat];
    setUnoHands(nextHands);
    setUnoDeck(workingDeck);
    setUnoDiscard(workingDiscard);
    setUnoPendingStack(null);
    setUnoTurn(((seat + unoDir) % totalPlayers + totalPlayers) % totalPlayers);
    playCardSnap(customization.soundEnabled);
    if (seat === 0) onCharacterReact?.('shock', `Drew +${unoPendingStack.amount}!`, 'Stacked!');
    setBanner(`Stack penalty! ${victimName} drew +${unoPendingStack.amount} cards & lost turn.`);
  };

  const applyUnoPlay = (
    seat: number,
    card: UnoCard,
    chosenWild?: Exclude<UnoColor, 'wild'>,
    swapTarget?: number,
  ) => {
    const nextColor: Exclude<UnoColor, 'wild'> =
      card.color === 'wild' ? (chosenWild ?? 'red') : card.color;

    let workingDeck = [...unoDeck];
    let workingDiscard = [...unoDiscard, card];
    const drawN = (n: number): UnoCard[] => {
      const drawn: UnoCard[] = [];
      for (let i = 0; i < n; i++) {
        if (workingDeck.length === 0 && workingDiscard.length > 1) {
          const top = workingDiscard[workingDiscard.length - 1];
          workingDeck = workingDiscard.slice(0, -1).sort(() => Math.random() - 0.5);
          workingDiscard = [top];
        }
        const c = workingDeck.shift();
        if (c) drawn.push(c);
      }
      return drawn;
    };

    let nextHands = unoHands.map((h, i) => (i === seat ? h.filter((c) => c.id !== card.id) : [...h]));

    // UNO shout penalty check when player drops to 1 card without pressing UNO!
    let unoNote = '';
    if (seat === 0 && nextHands[0].length === 1 && !unoCalled) {
      nextHands[0] = [...nextHands[0], ...drawN(2)];
      unoNote = ' Forgot to call Last Card (+2 cards)!';
    }
    if (seat === 0) setUnoCalled(false);

    if (nextHands[seat].length === 0) {
      setUnoHands(nextHands);
      setUnoDiscard(workingDiscard);
      setUnoDeck(workingDeck);
      setUnoPendingStack(null);
      const won = seat === 0;
      if (won) playTrumpChime(customization.soundEnabled);
      onMatchComplete(won, 'uno');
      setSummary({
        won,
        headline: won ? 'Last Card Victory!' : `${seatLabels[seat]} Called Out First`,
        detail: `${seatLabels[seat]} emptied their hand on ${UNO_COLOR_STYLE[nextColor].label} ${unoSymbol(card.value)}.`,
      });
      return;
    }

    let nextDir = unoDir;
    let step = 1;
    let hitVictim = -1;
    let effectNote = '';
    let nextPendingStack: {amount: number; minPower: number} | null = null;
    const pacing = getScaledPacing(gameMode, customization);
    let penaltyHoldMs = 0;
    const drawPow = drawPenaltyPower(card.value);

    if (card.value === 'reverse') {
      if (totalPlayers === 2) {
        step = 2;
        effectNote = ' · Reversed & skipped!';
      } else {
        nextDir = (unoDir * -1) as 1 | -1;
        effectNote = ' · Direction reversed!';
      }
      penaltyHoldMs = pacing.skipHoldMs;
    } else if (card.value === 'skip') {
      hitVictim = ((seat + nextDir) % totalPlayers + totalPlayers) % totalPlayers;
      step = 2;
      effectNote = ` · ${hitVictim === 0 ? 'YOU' : seatLabels[hitVictim]} skipped!`;
      penaltyHoldMs = pacing.skipHoldMs;
    } else if (card.value === 'skipall') {
      step = 0;
      effectNote = ' · Skipped everyone! Play again!';
      penaltyHoldMs = pacing.skipHoldMs;
    } else if (drawPow > 0) {
      if (unoTwists.stacking) {
        const prevAmt = unoPendingStack?.amount ?? 0;
        nextPendingStack = {amount: prevAmt + drawPow, minPower: drawPow};
        const nxt = ((seat + nextDir) % totalPlayers + totalPlayers) % totalPlayers;
        effectNote = ` · Stack is now +${nextPendingStack.amount} on ${nxt === 0 ? 'YOU' : seatLabels[nxt]}!`;
        penaltyHoldMs = pacing.penaltyHoldMs;
      } else {
        const victim = ((seat + nextDir) % totalPlayers + totalPlayers) % totalPlayers;
        hitVictim = victim;
        nextHands[victim] = [...nextHands[victim], ...drawN(drawPow)];
        step = 2;
        effectNote = ` → ${victim === 0 ? 'YOU' : seatLabels[victim]} drew +${drawPow}!`;
        penaltyHoldMs = pacing.penaltyHoldMs;
      }
    } else if (card.value === 'shuffle') {
      const pool = nextHands.flat().sort(() => Math.random() - 0.5);
      const dealt: UnoCard[][] = allSeats.map(() => []);
      pool.forEach((c, idx) => {
        dealt[(seat + idx) % totalPlayers].push(c);
      });
      nextHands = dealt;
      effectNote = ' · All hands shuffled & re-dealt!';
      penaltyHoldMs = pacing.penaltyHoldMs;
    } else if (card.value === 'swap' || (unoTwists.sevenZero && card.value === '7')) {
      const fallbackTarget = allSeats
        .filter((s) => s !== seat)
        .sort((a, b) => nextHands[a].length - nextHands[b].length)[0];
      const tgt = swapTarget !== undefined && swapTarget !== seat ? swapTarget : fallbackTarget;
      const tmp = nextHands[seat];
      nextHands[seat] = nextHands[tgt];
      nextHands[tgt] = tmp;
      effectNote = ` · Swapped hands with ${tgt === 0 ? 'YOU' : seatLabels[tgt]}!`;
      penaltyHoldMs = pacing.penaltyHoldMs;
    } else if (unoTwists.sevenZero && card.value === '0') {
      const rotated: UnoCard[][] = allSeats.map(() => []);
      allSeats.forEach((s) => {
        const dst = ((s + nextDir) % totalPlayers + totalPlayers) % totalPlayers;
        rotated[dst] = nextHands[s];
      });
      nextHands = rotated;
      effectNote = ' · 0 Twist! All hands rotated!';
      penaltyHoldMs = pacing.penaltyHoldMs;
    }

    if (unoNote) {
      onCharacterReact?.('shock', 'Forgot Last Card! +2', 'Gotcha! Draw 2!');
      penaltyHoldMs = Math.max(penaltyHoldMs, pacing.penaltyHoldMs);
    } else if (seat !== 0 && hitVictim === 0) {
      onCharacterReact?.(
        'shock',
        drawPow > 0 ? `Hit by +${drawPow}!` : 'Skipped!',
        'Haha, take that!',
      );
    } else if (seat === 0 && (drawPow > 0 || card.color === 'wild' || card.value === 'skipall')) {
      onCharacterReact?.(
        'happy',
        drawPow > 0 ? `Wild +${drawPow}!` : card.value === 'skipall' ? 'Skip all!' : 'Twist played!',
        drawPow > 0 ? 'Nooo!' : undefined,
      );
    }

    const nextTurn = ((seat + nextDir * step) % totalPlayers + totalPlayers) % totalPlayers;
    unoExtraDelayRef.current = penaltyHoldMs;

    setUnoHands(nextHands);
    setUnoDeck(workingDeck);
    setUnoDiscard(workingDiscard);
    setUnoColor(nextColor);
    setUnoDir(nextDir);
    setUnoPendingStack(nextPendingStack);
    setUnoTurn(nextTurn);
    setUnoLastActor({
      cardId: card.id,
      label: `Played by ${seat === 0 ? playerName : seatLabels[seat]}`,
    });
    playCardSnap(customization.soundEnabled);
    setBanner(
      `${seatLabels[seat]} played ${UNO_COLOR_STYLE[card.color].label} ${unoSymbol(card.value)}${card.color === 'wild' ? ` → ${UNO_COLOR_STYLE[nextColor].label}` : ''}${effectNote}${unoNote}`,
    );
  };

  useEffect(() => {
    if (gameMode !== 'uno' || summary || unoTurn === 0 || unoWildCard || unoSwapPending) return;
    const pacing = getScaledPacing('uno', customization);
    const waitMs = pacing.thinkMs + unoExtraDelayRef.current;
    unoExtraDelayRef.current = 0;
    const t = window.setTimeout(() => {
      const hand = unoHands[unoTurn] ?? [];
      const legal = hand.filter(isUnoLegal);
      if (legal.length > 0) {
        const picked =
          (unoTwists.stacking && unoPendingStack
            ? legal.sort((a, b) => drawPenaltyPower(a.value) - drawPenaltyPower(b.value))[0]
            : legal.find((c) => c.color !== 'wild') ?? legal[0]);
        const colorCounts: Record<Exclude<UnoColor, 'wild'>, number> = {red: 0, yellow: 0, green: 0, blue: 0};
        for (const c of hand) if (c.color !== 'wild') colorCounts[c.color]++;
        const bestWild = (Object.entries(colorCounts).sort((a, b) => b[1] - a[1])[0]?.[0] ?? 'red') as Exclude<UnoColor, 'wild'>;
        applyUnoPlay(unoTurn, picked, bestWild);
      } else if (unoTwists.stacking && unoPendingStack) {
        acceptPendingStackDraw(unoTurn);
      } else {
        const nextDeck = [...unoDeck];
        const drawn = nextDeck.shift();
        if (drawn) {
          setUnoHands((prev) => prev.map((h, i) => (i === unoTurn ? [...h, drawn] : h)));
          setUnoDeck(nextDeck);
        }
        unoExtraDelayRef.current = pacing.cardActionMs;
        setUnoTurn(((unoTurn + unoDir) % totalPlayers + totalPlayers) % totalPlayers);
        setBanner(`${seatLabels[unoTurn]} drew 1 card.`);
      }
    }, waitMs);
    return () => window.clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, unoTurn, summary, unoWildCard, unoSwapPending, unoPendingStack, customization.tableSpeed, customization.pauseOnAction]);

  // ── GO FISH BOT TURN ───────────────────────────────────────────────
  const checkGoFishEnd = (hands: Card[][], books: Rank[][], pond: Card[]) => {
    const totalBooks = books.reduce((s, b) => s + b.length, 0);
    if (totalBooks === 13 || (pond.length === 0 && hands.every((h) => h.length === 0))) {
      const playerBooks = books[0].length;
      const maxBot = Math.max(...rivalSeats.map((s) => books[s]?.length ?? 0));
      const won = playerBooks >= maxBot;
      if (won) playTrumpChime(customization.soundEnabled);
      onMatchComplete(won, 'gofish');
      setSummary({
        won,
        headline: won ? `Go Fish Winner (${playerBooks} Books!)` : 'Go Fish Complete',
        detail: `Books scored: ${seatLabels.map((n, i) => `${n} ${books[i]?.length ?? 0}`).join(' · ')}`,
      });
      return true;
    }
    return false;
  };

  const resolveGoFishAsk = (asker: number, target: number, rank: Rank) => {
    const targetHand = gfHands[target] ?? [];
    const matching = targetHand.filter((c) => c.rank === rank);
    let nextHands = gfHands.map((h) => [...h]);
    let nextPond = [...gfPond];
    let nextBooks = gfBooks.map((b) => [...b]);
    let goAgain = false;

    if (matching.length > 0) {
      nextHands[target] = nextHands[target].filter((c) => c.rank !== rank);
      nextHands[asker] = [...nextHands[asker], ...matching];
      goAgain = true;
      playCardSnap(customization.soundEnabled);
    } else {
      const drawn = nextPond.shift();
      if (drawn) {
        nextHands[asker] = [...nextHands[asker], drawn];
        if (drawn.rank === rank) goAgain = true;
      }
      playInvalidBuzz(customization.soundEnabled);
    }

    const ext = extractBooks(nextHands[asker]);
    nextHands[asker] = ext.remaining;
    if (ext.newBooks.length > 0) {
      nextBooks[asker] = [...nextBooks[asker], ...ext.newBooks];
      playTrumpChime(customization.soundEnabled);
    }

    for (let s = 0; s < totalPlayers; s++) {
      if (nextHands[s].length === 0 && nextPond.length > 0) {
        const pull = nextPond.slice(0, 3);
        nextPond = nextPond.slice(3);
        const re = extractBooks(pull);
        nextHands[s] = re.remaining;
        nextBooks[s] = [...nextBooks[s], ...re.newBooks];
      }
    }

    setGfHands(nextHands);
    setGfPond(nextPond);
    setGfBooks(nextBooks);

    if (checkGoFishEnd(nextHands, nextBooks, nextPond)) return;

    if (asker === 0) {
      if (ext.newBooks.length > 0) {
        onCharacterReact?.('happy', `Book of ${ext.newBooks[0]}s!`, 'Whoa, full book!');
      } else if (matching.length > 0) {
        onCharacterReact?.('happy', `Got ${matching.length}× ${rank}!`, 'Nice catch!');
      } else {
        onCharacterReact?.('shock', 'Go Fish...', 'Go Fish!');
      }
    } else if (target === 0 && matching.length > 0) {
      onCharacterReact?.('shock', `Lost my ${rank}s!`, 'Thanks for those!');
    }

    const nextSeat = goAgain ? asker : (asker + 1) % totalPlayers;
    setGfTurn(nextSeat);
    setBanner(
      matching.length > 0
        ? `${seatLabels[asker]} got ${matching.length}× ${rank} from ${seatLabels[target]}! Goes again.`
        : `${seatLabels[asker]} asked ${seatLabels[target]} for ${rank}s → Go Fish!`,
    );
  };

  useEffect(() => {
    if (gameMode !== 'gofish' || summary || gfTurn === 0) return;
    const t = window.setTimeout(() => {
      const hand = gfHands[gfTurn] ?? [];
      if (hand.length === 0) {
        setGfTurn((gfTurn + 1) % totalPlayers);
        return;
      }
      const askCard = hand[Math.floor(Math.random() * hand.length)];
      const targets = allSeats.filter((s) => s !== gfTurn && (gfHands[s]?.length ?? 0) > 0);
      const target = targets[Math.floor(Math.random() * targets.length)] ?? 0;
      resolveGoFishAsk(gfTurn, target, askCard.rank);
    }, getScaledPacing('gofish', customization).thinkMs);
    return () => window.clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, gfTurn, summary, gfHands, customization.tableSpeed]);

  // ── OLD MAID TURN ENGINE ───────────────────────────────────────────
  const findPrevActiveSeat = (hands: Card[][], current: number) => {
    for (let offset = 1; offset < totalPlayers; offset++) {
      const prev = (current - offset + totalPlayers) % totalPlayers;
      if ((hands[prev]?.length ?? 0) > 0) return prev;
    }
    return -1;
  };

  const findNextActiveSeat = (hands: Card[][], current: number) => {
    for (let offset = 1; offset <= totalPlayers; offset++) {
      const nxt = (current + offset) % totalPlayers;
      if ((hands[nxt]?.length ?? 0) > 0) return nxt;
    }
    return 0;
  };

  const executeOldMaidDraw = (drawer: number, cardIdx: number) => {
    const donor = findPrevActiveSeat(omHands, drawer);
    if (donor < 0 || donor === drawer) return;
    const donorHand = omHands[donor];
    const picked = donorHand[cardIdx] ?? donorHand[0];
    if (!picked) return;

    const nextHands = omHands.map((h, i) => {
      if (i === donor) return h.filter((c) => c.id !== picked.id);
      if (i === drawer) return stripOldMaidPairs([...h, picked]).cleaned;
      return h;
    });
    setOmHands(nextHands);
    playCardSnap(customization.soundEnabled);

    const active = nextHands.filter((h) => h.length > 0);
    if (active.length <= 1) {
      const loserSeat = nextHands.findIndex((h) => h.length > 0);
      const won = loserSeat !== 0;
      if (won) playTrumpChime(customization.soundEnabled);
      onMatchComplete(won, 'oldmaid');
      setSummary({
        won,
        headline: won ? 'Escaped Old Maid!' : 'Stuck With the Old Maid (Q♠)!',
        detail: `${seatLabels[loserSeat]} was left holding the lone Queen of Spades.`,
      });
      return;
    }

    if (drawer === 0) {
      if (picked.rank === 'Q' && picked.suit === 'spades') {
        onCharacterReact?.('shock', 'Oh no, Old Maid Q♠!', 'Haha, stuck with Q♠!');
      } else {
        onCharacterReact?.('happy', 'Safe draw!');
      }
    } else if (donor === 0 && picked.rank === 'Q' && picked.suit === 'spades') {
      onCharacterReact?.('happy', 'Dodged Old Maid!', 'Hey, I got Q♠!');
    }

    const nxt = findNextActiveSeat(nextHands, drawer);
    setOmTurn(nxt);
    setBanner(`${seatLabels[drawer]} drew from ${seatLabels[donor]}.`);
  };

  const fastForwardOldMaid = () => {
    if (gameMode !== 'oldmaid' || summary) return;
    const active = omHands
      .map((h, seat) => ({seat, h}))
      .filter((x) => x.h.length > 0);
    const loserSeat =
      active.find((x) => x.h.some((c) => c.rank === 'Q' && c.suit === 'spades'))?.seat ??
      active[0]?.seat ??
      1;
    const won = loserSeat !== 0;
    if (won) playTrumpChime(customization.soundEnabled);
    onMatchComplete(won, 'oldmaid');
    setSummary({
      won,
      headline: won ? 'You Dodged the Old Maid!' : 'Stuck With the Old Maid (Q♠)!',
      detail: `${seatLabels[loserSeat]} was left holding the lone Queen of Spades.`,
    });
  };

  useEffect(() => {
    if (gameMode !== 'oldmaid' || summary) return;
    if (omTurn === 0 && (omHands[0]?.length ?? 0) > 0) return;
    const t = window.setTimeout(() => {
      if ((omHands[omTurn]?.length ?? 0) === 0) {
        setOmTurn(findNextActiveSeat(omHands, omTurn));
        return;
      }
      const donor = findPrevActiveSeat(omHands, omTurn);
      if (donor < 0) return;
      const idx = Math.floor(Math.random() * omHands[donor].length);
      executeOldMaidDraw(omTurn, idx);
    }, getScaledPacing('oldmaid', customization).thinkMs);
    return () => window.clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, omTurn, summary, omHands, customization.tableSpeed]);

  // ── 31 (SCAT) ENGINE ───────────────────────────────────────────────
  const finishThirtyOne = (hands: Card[][]) => {
    const scores = hands.map(thirtyOneScore);
    const maxScore = Math.max(...scores);
    const won = scores[0] >= maxScore;
    if (won) playTrumpChime(customization.soundEnabled);
    onMatchComplete(won, 'thirtyone');
    setSummary({
      won,
      headline: won ? `Won 31 Showdown (${scores[0]} pts!)` : '31 Showdown Complete',
      detail: seatLabels.map((n, i) => `${n}: ${scores[i]}`).join(' · '),
    });
  };

  useEffect(() => {
    if (gameMode !== 'thirtyone' || summary || toTurn === 0) return;
    const t = window.setTimeout(() => {
      const hand = [...toHands[toTurn]];
      const topDisc = toDiscard[toDiscard.length - 1];
      let nextDeck = [...toDeck];
      let nextDiscard = [...toDiscard];

      // Check whether picking topDiscard boosts score
      let bestWithDisc = -1;
      let dropIdx = 0;
      if (topDisc) {
        const four = [...hand, topDisc];
        for (let i = 0; i < 4; i++) {
          const cand = thirtyOneScore(four.filter((_, j) => j !== i));
          if (cand > bestWithDisc) {
            bestWithDisc = cand;
            dropIdx = i;
          }
        }
      }

      const currentScore = thirtyOneScore(hand);
      if (toKnocker === null && currentScore >= 27 && Math.random() < 0.65) {
        setToKnocker(toTurn);
        setToTurn((toTurn + 1) % totalPlayers);
        onCharacterReact?.('shock', 'Rival knocked!', 'Final draw!');
        setBanner(`${seatLabels[toTurn]} KNOCKED! One final turn remaining.`);
        return;
      }

      let drawnFromDisc = false;
      let fourCards: Card[];
      if (topDisc && bestWithDisc > currentScore + 2) {
        fourCards = [...hand, topDisc];
        nextDiscard.pop();
        drawnFromDisc = true;
      } else {
        const stockCard = nextDeck.shift();
        if (!stockCard) {
          finishThirtyOne(toHands);
          return;
        }
        fourCards = [...hand, stockCard];
      }

      let bestScore = -1;
      let discardIdx = 0;
      for (let i = 0; i < fourCards.length; i++) {
        const sc = thirtyOneScore(fourCards.filter((_, j) => j !== i));
        if (sc > bestScore) {
          bestScore = sc;
          discardIdx = i;
        }
      }
      if (drawnFromDisc && discardIdx === 3) discardIdx = dropIdx === 3 ? 0 : dropIdx;

      const thrown = fourCards[discardIdx];
      const finalThree = sortHand(fourCards.filter((_, j) => j !== discardIdx));
      nextDiscard.push(thrown);

      const nextHands = toHands.map((h, i) => (i === toTurn ? finalThree : h));
      setToHands(nextHands);
      setToDeck(nextDeck);
      setToDiscard(nextDiscard);
      setToLastActor({
        seat: toTurn,
        cardId: thrown.id,
        label: `Discarded by ${seatLabels[toTurn]}`,
      });

      const nxt = (toTurn + 1) % totalPlayers;
      if (toKnocker !== null && nxt === toKnocker) {
        finishThirtyOne(nextHands);
        return;
      }
      setToTurn(nxt);
      setBanner(`${seatLabels[toTurn]} drew and discarded ${thrown.rank}${SUIT_SYMBOL[thrown.suit]}.`);
    }, 1200);
    return () => window.clearTimeout(t);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gameMode, toTurn, summary, toKnocker]);

  const omDonor = findPrevActiveSeat(omHands, 0);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2 pb-3 border-b border-white/10 text-xs">
        <span className="font-medium text-white/95">{banner}</span>
        {gameMode === 'uno' && (
          <div className="flex items-center gap-2 font-semibold text-[#F3D785]">
            <span className={`w-3 h-3 rounded-full inline-block ${UNO_COLOR_STYLE[unoColor].badge} ring-1 ring-white/60`} />
            <span>Active: {UNO_COLOR_STYLE[unoColor].label}</span>
            <span>· {unoDir === 1 ? '↻ CW' : '↺ CCW'}</span>
          </div>
        )}
        {gameMode === 'thirtyone' && (
          <span className="font-semibold text-[#F3D785] tabular-nums">
            Your Best Suit: {thirtyOneScore(toHands[0] ?? [])} / 31
          </span>
        )}
      </div>

      {/* ─── 1. UNO BOARD ──────────────────────────────────────────── */}
      {gameMode === 'uno' && (
        <div className="space-y-5">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length <= 2 ? 'grid-cols-2' : rivalSeats.length === 3 ? 'grid-cols-3' : 'grid-cols-2 sm:grid-cols-5'}`}>
            {rivalSeats.map((seat) => (
              <div
                key={seat}
                className={`rounded-xl px-2 py-2 border ${
                  unoTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 tabular-nums mt-0.5">
                  {unoHands[seat]?.length ?? 0} cards
                </div>
              </div>
            ))}
          </div>

          <div className="py-6 rounded-2xl bg-black/30 border border-white/10 flex flex-wrap items-center justify-center gap-6">
            <div className="flex flex-col items-center gap-1.5">
              <PlayingCard
                faceDown
                cardBack={customization.cardBack}
                size="md"
                onClick={() => {
                  if (unoTurn !== 0 || unoWildCard || unoSwapPending) return;
                  if (unoTwists.stacking && unoPendingStack) {
                    acceptPendingStackDraw(0);
                    return;
                  }
                  const nextDeck = [...unoDeck];
                  const drawn = nextDeck.shift();
                  if (drawn) {
                    setUnoHands((prev) => prev.map((h, i) => (i === 0 ? [...h, drawn] : h)));
                    setUnoDeck(nextDeck);
                    playCardSnap(customization.soundEnabled);
                  }
                  setUnoTurn(((0 + unoDir) % totalPlayers + totalPlayers) % totalPlayers);
                  setBanner('You drew 1 card.');
                }}
              />
              <span className="text-[11px] text-white/75">
                {unoPendingStack && unoTurn === 0 ? `Take +${unoPendingStack.amount}` : `Draw (${unoDeck.length})`}
              </span>
            </div>

            {unoTop && (
              <div className="flex flex-col items-center gap-1.5">
                <UnoCardView card={unoTop} size="lg" playable={Boolean(unoLastActor)} />
                <span className="text-[11px] font-semibold text-[#F3D785]">
                  Active: {UNO_COLOR_STYLE[unoColor].label}
                  {unoPendingStack ? ` · Stack +${unoPendingStack.amount}` : ''}
                </span>
                {unoLastActor && (
                  <span className="text-[11px] font-semibold text-white/90">
                    {unoLastActor.label}
                  </span>
                )}
              </div>
            )}

            <button
              type="button"
              onClick={() => {
                setUnoCalled(true);
                playTrumpChime(customization.soundEnabled);
                onCharacterReact?.('happy', 'LAST CARD!!', 'Only 1 card left?!');
                setBanner('Last Card called! Now play your second-to-last card.');
              }}
              disabled={unoHands[0]?.length > 2 || unoCalled}
              className={`px-4 py-2.5 rounded-xl font-display font-black text-xs tracking-wider cursor-pointer transition-all ${
                unoHands[0]?.length === 2 && !unoCalled
                  ? 'bg-gradient-to-b from-rose-500 to-red-700 text-white ring-2 ring-[#EED27E] animate-pulse'
                  : 'bg-white/10 text-white/60 disabled:opacity-40'
              }`}
            >
              {unoCalled ? 'LAST CARD ✓' : 'LAST CARD!'}
            </button>
          </div>

          {unoPendingStack && unoTurn === 0 && (
            <div className="p-3 rounded-xl bg-rose-950/75 border border-rose-400/70 flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-bold text-rose-100">
                Stacked +{unoPendingStack.amount}! Play a +{unoPendingStack.minPower}+ card to stack, or draw now.
              </span>
              <button
                type="button"
                onClick={() => acceptPendingStackDraw(0)}
                className="px-3 py-1.5 rounded-lg bg-rose-600 hover:bg-rose-500 text-white text-xs font-extrabold cursor-pointer"
              >
                Draw +{unoPendingStack.amount} Cards
              </button>
            </div>
          )}

          {unoWildCard && (
            <div className="p-3 rounded-xl bg-black/55 border border-[#EED27E]/65 flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-semibold text-[#F3D785]">Choose Active Color:</span>
              <div className="flex items-center gap-2">
                {UNO_COLORS.map((c) => (
                  <button
                    key={c}
                    type="button"
                    onClick={() => {
                      const card = unoWildCard;
                      setUnoWildCard(null);
                      if (card.value === 'swap') {
                        setUnoSwapPending({card, chosenWild: c});
                      } else {
                        applyUnoPlay(0, card, c);
                      }
                    }}
                    className={`px-3 py-1.5 rounded-lg text-xs font-extrabold cursor-pointer border border-white/60 shadow ${UNO_COLOR_STYLE[c].badge} ${UNO_COLOR_STYLE[c].badgeText}`}
                  >
                    {UNO_COLOR_STYLE[c].label}
                  </button>
                ))}
              </div>
            </div>
          )}

          {unoSwapPending && (
            <div className="p-3 rounded-xl bg-black/65 border border-[#EED27E]/80 flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-bold text-[#F3D785]">Swap Hands With:</span>
              <div className="flex flex-wrap items-center gap-2">
                {rivalSeats.map((s) => (
                  <button
                    key={s}
                    type="button"
                    onClick={() => {
                      const pending = unoSwapPending;
                      setUnoSwapPending(null);
                      applyUnoPlay(0, pending.card, pending.chosenWild, s);
                    }}
                    className="px-3 py-1.5 rounded-lg bg-[#EED27E] text-[#1A1204] text-xs font-extrabold cursor-pointer"
                  >
                    {seatLabels[s]} ({unoHands[s]?.length ?? 0})
                  </button>
                ))}
              </div>
            </div>
          )}

          <div className="pt-3 border-t border-white/10 space-y-2">
            <div className="flex justify-between text-xs">
              <span className="font-semibold">
                {playerName} {unoTurn === 0 ? '· Your Turn' : `· Waiting for ${seatLabels[unoTurn]}`}
              </span>
              <span className="text-white/75 tabular-nums">{unoHands[0]?.length ?? 0} cards</span>
            </div>
            <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
              {(unoHands[0] ?? []).map((card) => {
                const legal = unoTurn === 0 && !unoWildCard && !unoSwapPending && isUnoLegal(card);
                return (
                  <UnoCardView
                    key={card.id}
                    card={card}
                    playable={legal}
                    dimmed={unoTurn === 0 && !legal}
                    onClick={() => {
                      if (!legal) return;
                      if (card.color === 'wild') setUnoWildCard(card);
                      else if (unoTwists.sevenZero && card.value === '7') setUnoSwapPending({card});
                      else applyUnoPlay(0, card);
                    }}
                    onLongPress={() => {
                      triggerHaptic('tap', customization.hapticsEnabled);
                      onHoldRule(
                        `${UNO_COLOR_STYLE[card.color].label} ${unoSymbol(card.value)} · ${
                          card.value === 'swap'
                            ? 'Wild Swap: Change color & trade hands with any rival.'
                            : card.value === 'shuffle'
                              ? 'Wild Shuffle: Collect & re-deal everyone’s cards evenly.'
                              : card.value === '+6'
                                ? 'Wild Draw +6: Change color & hit next player with +6.'
                                : card.value === 'skipall'
                                  ? 'Skip Everyone: Skip all rivals & take another turn!'
                                  : card.color === 'wild'
                                    ? 'Wild: Plays anytime and chooses next color.'
                                    : legal
                                      ? `Matches ${UNO_COLOR_STYLE[unoColor].label} or ${unoTop ? unoSymbol(unoTop.value) : ''}.`
                                      : 'Locked until color or symbol matches.'
                        }`,
                      );
                    }}
                  />
                );
              })}
            </div>
          </div>
        </div>
      )}

      {/* ─── 2. GO FISH BOARD ──────────────────────────────────────── */}
      {gameMode === 'gofish' && (
        <div className="space-y-5">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length === 1 ? 'grid-cols-1' : rivalSeats.length === 2 ? 'grid-cols-2' : 'grid-cols-3'}`}>
            {rivalSeats.map((seat) => (
              <button
                key={seat}
                type="button"
                onClick={() => setGfTarget(seat)}
                className={`rounded-xl px-2 py-2.5 border cursor-pointer transition-colors ${
                  gfTarget === seat
                    ? 'bg-[#EED27E]/20 border-[#EED27E] text-white'
                    : 'bg-black/25 border-white/10 text-white/80 hover:bg-black/35'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-[11px] text-emerald-200/80 tabular-nums mt-0.5">
                  {gfHands[seat]?.length ?? 0} cards · {gfBooks[seat]?.length ?? 0} Books
                </div>
                {gfTarget === seat && (
                  <div className="text-[10px] font-bold text-[#F3D785] mt-0.5">Target Rival ✓</div>
                )}
              </button>
            ))}
          </div>

          <div className="py-5 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-between gap-4 text-xs">
            <div>
              <span className="font-semibold text-[#F3D785]">Pond Stock: {gfPond.length} cards</span>
              <p className="text-white/75 mt-1">
                Asking <strong className="text-white">{seatLabels[gfTarget]}</strong> — tap any card in your hand below!
              </p>
            </div>
            <div className="text-right">
              <span className="font-semibold text-emerald-300">Your Books: {gfBooks[0]?.length ?? 0}</span>
              <div className="text-[11px] text-white/70 mt-0.5">
                {(gfBooks[0] ?? []).join(', ') || 'None yet'}
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
            <span className="font-semibold">
              {playerName} ({gfHands[0]?.length ?? 0} cards)
            </span>
            <ArrangeHandBar
              styles={['sets', 'rank', 'color']}
              activeStyle={arrangeStyle}
              onArrange={(style) => {
                setArrangeStyle(style);
                setGfHands((prev) =>
                  prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                );
                playCardSnap(customization.soundEnabled);
                triggerHaptic('tap', customization.hapticsEnabled);
              }}
            />
          </div>

          <div className="pt-2 flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
            {(gfHands[0] ?? []).map((card, idx) => (
              <PlayingCard
                key={card.id}
                card={card}
                cardFace={customization.cardFace}
                roundedCorners={customization.roundedCorners}
                playable={gfTurn === 0 && !summary}
                dimmed={gfTurn !== 0}
                dealIndex={idx}
                onClick={() => gfTurn === 0 && !summary && resolveGoFishAsk(0, gfTarget, card.rank)}
                onSwipeUp={() => gfTurn === 0 && !summary && resolveGoFishAsk(0, gfTarget, card.rank)}
                onLongPress={() =>
                  onHoldRule(describeCardInGame(card, 'gofish', 'spades', 'spades', true))
                }
              />
            ))}
          </div>
        </div>
      )}

      {/* ─── 3. OLD MAID BOARD ─────────────────────────────────────── */}
      {gameMode === 'oldmaid' && (
        <div className="space-y-5">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length === 1 ? 'grid-cols-1' : rivalSeats.length === 2 ? 'grid-cols-2' : 'grid-cols-3'}`}>
            {rivalSeats.map((seat) => {
              const count = omHands[seat]?.length ?? 0;
              return (
                <div
                  key={seat}
                  className={`rounded-xl px-2 py-2 border ${
                    count === 0
                      ? 'bg-emerald-950/50 border-emerald-400/50'
                      : omTurn === seat
                        ? 'bg-white/15 border-[#EED27E]'
                        : 'bg-black/25 border-white/10'
                  }`}
                >
                  <div className="font-semibold truncate">{seatLabels[seat]}</div>
                  <div className="text-white/75 tabular-nums mt-0.5">
                    {count === 0 ? 'Safe ✓' : `${count} cards`}
                  </div>
                </div>
              );
            })}
          </div>

          {(omHands[0]?.length ?? 0) === 0 && !summary ? (
            <div className="p-4 rounded-2xl bg-emerald-950/60 border border-emerald-400/50 flex flex-wrap items-center justify-between gap-3 text-xs">
              <div>
                <div className="font-bold text-emerald-300">
                  Safe! Your pairs are cleared — Spectating Remaining Seats
                </div>
                <div className="text-white/80 mt-0.5">
                  Remaining players are drawing cards to decide who holds Q♠ Old Maid...
                </div>
              </div>
              <button
                type="button"
                onClick={fastForwardOldMaid}
                className="px-4 py-2 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] font-bold cursor-pointer inline-flex items-center gap-1.5"
              >
                <Zap className="w-3.5 h-3.5" />
                Fast-Forward Remaining
              </button>
            </div>
          ) : (
            <div className="py-6 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-col items-center gap-3">
              <span className="text-xs font-semibold text-[#F3D785]">
                {omTurn === 0 && omDonor >= 0
                  ? `Tap any face-down card from ${seatLabels[omDonor]}'s hand:`
                  : `Waiting for ${seatLabels[omTurn]}...`}
              </span>
              <div className="flex flex-wrap items-center justify-center gap-2">
                {omDonor >= 0 &&
                  (omHands[omDonor] ?? []).map((c, idx) => (
                    <PlayingCard
                      key={c.id}
                      faceDown
                      cardBack={customization.cardBack}
                      size="md"
                      onClick={() => omTurn === 0 && !summary && executeOldMaidDraw(0, idx)}
                    />
                  ))}
              </div>
            </div>
          )}

          <div className="pt-2 border-t border-white/10 space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="font-semibold">
                {(omHands[0]?.length ?? 0) === 0
                  ? 'Your Hand: Safe! (0 Unpaired Cards)'
                  : `Your Remaining Unpaired Cards (${omHands[0]?.length ?? 0})`}
              </span>
              <ArrangeHandBar
                styles={['sets', 'color']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  setOmHands((prev) =>
                    prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                  );
                  playCardSnap(customization.soundEnabled);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
              />
            </div>
            <div className="flex items-center gap-1.5 overflow-x-auto pb-2 pt-3 px-1">
              {(omHands[0] ?? []).map((card, idx) => (
                <PlayingCard
                  key={card.id}
                  card={card}
                  cardFace={customization.cardFace}
                  dealIndex={idx}
                  onLongPress={() =>
                    onHoldRule(describeCardInGame(card, 'oldmaid', 'spades', 'spades', true))
                  }
                />
              ))}
            </div>
          </div>
        </div>
      )}

      {/* ─── 4. 31 (SCAT / BLITZ) BOARD ────────────────────────────── */}
      {gameMode === 'thirtyone' && (
        <div className="space-y-5">
          <div className={`grid gap-2 text-center text-xs ${rivalSeats.length === 1 ? 'grid-cols-1' : rivalSeats.length === 2 ? 'grid-cols-2' : 'grid-cols-3'}`}>
            {rivalSeats.map((seat) => (
              <div
                key={seat}
                className={`rounded-xl px-2 py-2 border ${
                  toTurn === seat ? 'bg-white/15 border-[#EED27E]' : 'bg-black/25 border-white/10'
                }`}
              >
                <div className="font-semibold truncate">{seatLabels[seat]}</div>
                <div className="text-white/75 mt-0.5">
                  {toKnocker === seat ? 'KNOCKED!' : '3 cards'}
                </div>
              </div>
            ))}
          </div>

          <div className="py-5 px-4 rounded-2xl bg-black/25 border border-white/10 flex flex-wrap items-center justify-center gap-6">
            <div className="flex flex-col items-center gap-1.5">
              <PlayingCard
                faceDown
                cardBack={customization.cardBack}
                size="md"
                onClick={() => {
                  if (toTurn !== 0 || toDrawn || summary) return;
                  const drawn = toDeck[0];
                  if (!drawn) return;
                  setToDeck((d) => d.slice(1));
                  setToHands((h) => h.map((x, i) => (i === 0 ? sortHand([...x, drawn]) : x)));
                  setToDrawn(true);
                  playCardSnap(customization.soundEnabled);
                  setBanner('Now tap or slide 1 card in your hand to discard.');
                }}
              />
              <span className="text-[11px] text-white/75">Stock ({toDeck.length})</span>
            </div>

            {toDiscard.length > 0 && (() => {
              const topTo = toDiscard[toDiscard.length - 1];
              const activeTo = toLastActor?.cardId === topTo.id ? toLastActor : null;
              return (
                <div className="flex flex-col items-center gap-1.5">
                  <PlayingCard
                    key={topTo.id}
                    card={topTo}
                    cardFace={customization.cardFace}
                    size="md"
                    playable={toTurn === 0 && !toDrawn && !summary}
                    entryDirection={activeTo ? getSeatEntryDirection(activeTo.seat, 4) : 'deck'}
                    isLatestPlay={Boolean(activeTo)}
                    onClick={() => {
                      if (toTurn !== 0 || toDrawn || summary) return;
                      const drawn = toDiscard[toDiscard.length - 1];
                      setToDiscard((d) => d.slice(0, -1));
                      setToHands((h) => h.map((x, i) => (i === 0 ? sortHand([...x, drawn]) : x)));
                      setToDrawn(true);
                      playCardSnap(customization.soundEnabled);
                      setBanner('Now tap or slide 1 card in your hand to discard.');
                    }}
                  />
                  <span className="text-[11px] text-[#F3D785]">Discard Pile</span>
                  {activeTo && (
                    <span className="text-[11px] font-semibold text-[#F3D785]">{activeTo.label}</span>
                  )}
                </div>
              );
            })()}

            <button
              type="button"
              disabled={toTurn !== 0 || toDrawn || toKnocker !== null || Boolean(summary)}
              onClick={() => {
                setToKnocker(0);
                setToTurn(1);
                playTrumpChime(customization.soundEnabled);
                onCharacterReact?.('happy', 'KNOCK! Showdown!', 'Showdown time!');
                setBanner('You KNOCKED! Every opponent gets 1 last draw.');
              }}
              className="px-4 py-2.5 rounded-xl bg-gradient-to-b from-[#EED27E] to-[#B78D33] text-[#1A1306] font-display font-bold text-xs cursor-pointer disabled:opacity-40"
            >
              Knock ({thirtyOneScore(toHands[0] ?? [])} pts)
            </button>
          </div>

          <div className="pt-2 border-t border-white/10 space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
              <span className="font-semibold">
                {playerName} · Best Suit {thirtyOneScore(toHands[0] ?? [])} pts
              </span>
              <ArrangeHandBar
                styles={['color', 'sets']}
                activeStyle={arrangeStyle}
                onArrange={(style) => {
                  setArrangeStyle(style);
                  setToHands((prev) =>
                    prev.map((h, i) => (i === 0 ? arrangeHandByStyle(h, style) : h)),
                  );
                  playCardSnap(customization.soundEnabled);
                  triggerHaptic('tap', customization.hapticsEnabled);
                }}
              />
            </div>
            <div className="flex flex-wrap items-center justify-center gap-3">
            {(toHands[0] ?? []).map((card, idx) => (
              <PlayingCard
                key={card.id}
                card={card}
                cardFace={customization.cardFace}
                size="lg"
                playable={toTurn === 0 && toDrawn && !summary}
                dealIndex={idx}
                onClick={() => {
                  if (toTurn !== 0 || !toDrawn || summary) return;
                  const nextHand = sortHand(toHands[0].filter((c) => c.id !== card.id));
                  const nextHands = toHands.map((h, i) => (i === 0 ? nextHand : h));
                  setToHands(nextHands);
                  setToDiscard((d) => [...d, card]);
                  setToLastActor({seat: 0, cardId: card.id, label: `Discarded by ${playerName}`});
                  setToDrawn(false);
                  playCardSnap(customization.soundEnabled);
                  if (toKnocker !== null && 1 === toKnocker) {
                    finishThirtyOne(nextHands);
                    return;
                  }
                  setToTurn(1);
                }}
                onSwipeUp={() => {
                  if (toTurn !== 0 || !toDrawn || summary) return;
                  const nextHand = sortHand(toHands[0].filter((c) => c.id !== card.id));
                  const nextHands = toHands.map((h, i) => (i === 0 ? nextHand : h));
                  setToHands(nextHands);
                  setToDiscard((d) => [...d, card]);
                  setToLastActor({seat: 0, cardId: card.id, label: `Discarded by ${playerName}`});
                  setToDrawn(false);
                  playCardSnap(customization.soundEnabled);
                  if (toKnocker !== null && 1 === toKnocker) {
                    finishThirtyOne(nextHands);
                    return;
                  }
                  setToTurn(1);
                }}
                onLongPress={() =>
                  onHoldRule(describeCardInGame(card, 'thirtyone', 'spades', 'spades', true))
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
