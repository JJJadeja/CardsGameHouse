import {ArrowLeft, Check, Eye, RotateCcw, Trophy, XCircle, AlertTriangle, Volume2, VolumeX} from 'lucide-react';
import {AnimatePresence, motion} from 'motion/react';
import {useEffect, useRef, useState} from 'react';
import type {Card, DeckCustomization, RoomTheme} from '../types/game';
import {createStandardDeck, shuffleDeck} from '../engine/cards';
import {PlayingCard} from './PlayingCard';
import {MultiplayerSeatingSample} from './MultiplayerSeatingSample';

type FlashOutcome = 'win' | 'loss' | 'no_qualify';

interface PortraitPovSampleViewProps {
  customization: DeckCustomization;
  onSelectRoomTheme: (theme: RoomTheme) => void;
  onClose: () => void;
}

const ROOM_SCENES: {
  id: RoomTheme;
  label: string;
  tagline: string;
  accent: string;
  imageUrl: string;
  landscapeImageUrl: string;
  landscapeScale: number;
  landscapePivotY: string;
  dealerFilter: string;
  brassGradient: string;
  brassBorder: string;
  rivetColor: string;
}[] = [
  {
    id: 'mahogany_parlor',
    label: 'Mahogany Parlor',
    tagline: 'Walnut · Brass · Amber glow',
    accent: '#EED27E',
    imageUrl: '/assets/rooms/room_mahogany_parlor.jpg',
    landscapeImageUrl: '/assets/rooms/room_mahogany_parlor_land.jpg',
    landscapeScale: 1.12,
    landscapePivotY: '96%',
    dealerFilter: 'sepia(0.14) saturate(1.06) brightness(0.95) contrast(1.04)',
    brassGradient: 'linear-gradient(180deg, #FAEBBC 0%, #D9B25A 52%, #9E7524 100%)',
    brassBorder: '#3E260C',
    rivetColor: '#5D3C12',
  },
  {
    id: 'royal_vip',
    label: 'Royal VIP',
    tagline: 'Ebony · Champagne · Marble',
    accent: '#F3D785',
    imageUrl: '/assets/rooms/room_royal_vip.jpg',
    landscapeImageUrl: '/assets/rooms/room_royal_vip_land.jpg',
    landscapeScale: 1.26,
    landscapePivotY: '96%',
    dealerFilter: 'sepia(0.18) saturate(1.02) brightness(0.94) contrast(1.06)',
    brassGradient: 'linear-gradient(180deg, #FFF1BE 0%, #E0B85A 52%, #A87A20 100%)',
    brassBorder: '#3E260C',
    rivetColor: '#5D3C12',
  },
  {
    id: 'heritage_teak',
    label: 'Teak Club',
    tagline: 'Carved teak · Copper · Palms',
    accent: '#F1B878',
    imageUrl: '/assets/rooms/room_heritage_teak.jpg',
    landscapeImageUrl: '/assets/rooms/room_heritage_teak_land.jpg',
    landscapeScale: 1.14,
    landscapePivotY: '96%',
    dealerFilter: 'sepia(0.16) saturate(1.10) brightness(0.97) contrast(1.03)',
    brassGradient: 'linear-gradient(180deg, #F6D7AC 0%, #D5A160 52%, #A06D32 100%)',
    brassBorder: '#3E260C',
    rivetColor: '#5D3C12',
  },
  {
    id: 'midnight_suite',
    label: 'Midnight Suite',
    tagline: 'Skyline · Obsidian · Silver',
    accent: '#D2E0F2',
    imageUrl: '/assets/rooms/room_midnight_suite.jpg',
    landscapeImageUrl: '/assets/rooms/room_midnight_suite_land.jpg',
    landscapeScale: 1.32,
    landscapePivotY: '98%',
    dealerFilter: 'hue-rotate(190deg) saturate(0.76) brightness(0.92) contrast(1.07)',
    brassGradient: 'linear-gradient(180deg, #E7EEF6 0%, #C3D0DF 52%, #94A7BC 100%)',
    brassBorder: '#475569',
    rivetColor: '#64748B',
  },
];

const INITIAL_DEALER: Card[] = [
  {id: 'd-Q', suit: 'diamonds', rank: 'Q'},
  {id: 'h-8', suit: 'hearts', rank: '8'},
  {id: 's-7', suit: 'spades', rank: '7'},
];

const INITIAL_PLAYER: Card[] = [
  {id: 's-3', suit: 'spades', rank: '3'},
  {id: 'h-5', suit: 'hearts', rank: '5'},
  {id: 's-9', suit: 'spades', rank: '9'},
];

function rankPower(rank: Card['rank']): number {
  switch (rank) {
    case 'A': return 14;
    case 'K': return 13;
    case 'Q': return 12;
    case 'J': return 11;
    default: return Number(rank);
  }
}

function evalThreeCard(hand: Card[]): {score: number; label: string; qualifies: boolean} {
  const vals = hand.map((c) => rankPower(c.rank)).sort((a, b) => b - a);
  const suits = new Set(hand.map((c) => c.suit));
  const counts = new Map<number, number>();
  for (const v of vals) counts.set(v, (counts.get(v) ?? 0) + 1);
  const isFlush = suits.size === 1;
  const isStraight =
    (vals[0] - vals[1] === 1 && vals[1] - vals[2] === 1) ||
    (vals[0] === 14 && vals[1] === 3 && vals[2] === 2);
  const isTrips = counts.size === 1;
  const isPair = counts.size === 2;
  const highBonus = vals[0] * 256 + vals[1] * 16 + vals[2];
  if (isTrips) return {score: 50000 + highBonus, label: 'Three of a Kind', qualifies: true};
  if (isStraight && isFlush) return {score: 40000 + highBonus, label: 'Straight Flush', qualifies: true};
  if (isStraight) return {score: 30000 + highBonus, label: 'Straight', qualifies: true};
  if (isFlush) return {score: 20000 + highBonus, label: 'Flush', qualifies: true};
  if (isPair) {
    let pairVal = vals[0];
    for (const [k, v] of counts) if (v === 2) pairVal = k;
    return {score: 10000 + pairVal * 512 + highBonus, label: 'Pair', qualifies: true};
  }
  return {score: highBonus, label: 'High Card', qualifies: vals[0] >= 12};
}

function handDetail(hand: Card[], label: string): string {
  const high = [...hand].sort((a, b) => rankPower(b.rank) - rankPower(a.rank))[0]?.rank ?? '';
  if (label === 'High Card') return `${high}-High`;
  if (label === 'Pair') {
    const counts = new Map<string, number>();
    for (const c of hand) counts.set(c.rank, (counts.get(c.rank) ?? 0) + 1);
    for (const [r, n] of counts) if (n >= 2) return `Pair (${r})`;
  }
  return label;
}

function playParlorCue(kind: 'chip' | 'win' | 'loss' | 'push', enabled: boolean) {
  if (!enabled || typeof window === 'undefined') return;
  try {
    const AudioCtx = window.AudioContext || (window as unknown as {webkitAudioContext: typeof AudioContext}).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const now = ctx.currentTime;
    const notes =
      kind === 'chip'
        ? [1800]
        : kind === 'win'
          ? [523.25, 659.25, 783.99, 1046.5]
          : kind === 'push'
            ? [587.33, 659.25]
            : [392, 349.23, 293.66];
    notes.forEach((freq, idx) => {
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = kind === 'chip' ? 'triangle' : 'sine';
      osc.frequency.setValueAtTime(freq, now + idx * (kind === 'chip' ? 0 : 0.07));
      const peak = kind === 'chip' ? 0.05 : 0.07;
      const dur = kind === 'chip' ? 0.055 : 0.36;
      gain.gain.setValueAtTime(0.0001, now + idx * 0.07);
      gain.gain.exponentialRampToValueAtTime(peak, now + idx * 0.07 + 0.012);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + idx * 0.07 + dur);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now + idx * 0.07);
      osc.stop(now + idx * 0.07 + dur + 0.02);
    });
    window.setTimeout(() => ctx.close().catch(() => {}), 900);
  } catch {
    // Ignore autoplay errors gracefully
  }
}

function ClayChip({
  amount,
  selected,
  disabled,
  size = 'md',
  onClick,
}: {
  amount: number;
  selected: boolean;
  disabled?: boolean;
  size?: 'sm' | 'md';
  onClick?: () => void;
}) {
  const color = amount >= 100 ? '#18181B' : amount >= 50 ? '#991B1B' : '#065F46';
  const dim =
    size === 'sm'
      ? 'w-12 h-12 text-[10.5px]'
      : selected
        ? 'w-14 h-14 text-xs'
        : 'w-12 h-12 text-[11px]';
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={onClick}
      className={`${dim} rounded-full relative flex flex-col items-center justify-center transition-all cursor-pointer disabled:cursor-default shrink-0 ${
        selected
          ? 'scale-105 shadow-[0_7px_16px_rgba(0,0,0,0.68)] ring-2 ring-[#EED27E]'
          : 'shadow-[0_4px_10px_rgba(0,0,0,0.52)] hover:scale-105'
      }`}
      style={{
        background: `repeating-conic-gradient(#FFF7E6 0deg 16deg, ${color} 16deg 60deg)`,
      }}
    >
      <span className="w-[70%] h-[70%] rounded-full bg-gradient-to-br from-[#FFFBF0] to-[#E6D6B7] border border-[#14110B]/30 flex flex-col items-center justify-center leading-none">
        <span className="font-black text-[#14110B] tabular-nums">{amount}</span>
        <span className="text-[7px] font-bold tracking-wider text-[#5A4D35] mt-0.5">CHIP</span>
      </span>
    </button>
  );
}

function FeltLabel({
  title,
  rankTag,
  gold,
}: {
  title: string;
  rankTag?: string | null;
  gold?: boolean;
}) {
  return (
    <div className="flex items-center gap-1.5">
      <span
        className={`font-casino text-[9.5px] font-bold tracking-[0.16em] uppercase drop-shadow ${
          gold ? 'text-[#F6DC88]' : 'text-[#EDE6D6]/90'
        }`}
      >
        {title}
      </span>
      {rankTag && (
        <span className="px-2 py-[1.5px] rounded-full bg-[#071B13]/80 border border-[#EED27E]/45 text-[8px] font-extrabold tracking-[0.09em] uppercase text-[#FFF5D6]">
          {rankTag}
        </span>
      )}
    </div>
  );
}

function BettingRing({
  label,
  chipAmount,
  emptyCenterText,
  active = true,
}: {
  label: string;
  chipAmount: number | null;
  emptyCenterText?: string;
  active?: boolean;
}) {
  return (
    <div className="flex flex-col items-center gap-1">
      <div
        className={`w-14 h-14 rounded-full border border-dashed bg-black/20 flex items-center justify-center shadow-inner relative ${
          active || chipAmount !== null ? 'border-[#EED27E]/68' : 'border-[#EED27E]/30'
        }`}
      >
        <div className="absolute inset-1 rounded-full border border-[#EED27E]/22 pointer-events-none" />
        {chipAmount !== null ? (
          <ClayChip amount={chipAmount} selected size="sm" disabled />
        ) : emptyCenterText ? (
          <span
            className={`font-casino text-[9.5px] font-bold tracking-[0.04em] ${
              active ? 'text-[#EED27E]/80' : 'text-[#EED27E]/42'
            }`}
          >
            {emptyCenterText}
          </span>
        ) : (
          <span className="w-1.5 h-1.5 rotate-45 bg-[#EED27E]/30" />
        )}
      </div>
      <span className="font-casino text-[7px] font-bold tracking-[0.16em] uppercase text-[#EED27E]/80">
        {label}
      </span>
    </div>
  );
}

export function PortraitPovSampleView({
  customization,
  onSelectRoomTheme,
  onClose,
}: PortraitPovSampleViewProps) {
  const [ante, setAnte] = useState<number>(50);
  const [chips, setChips] = useState<number>(2450);
  const [lastDelta, setLastDelta] = useState<string>('Ready');
  const [soundOn, setSoundOn] = useState<boolean>(true);
  const [orientation, setOrientation] = useState<'portrait' | 'landscape' | 'seating'>('seating');
  const [phase, setPhase] = useState<'bet' | 'decision' | 'showdown'>('showdown');
  const [folded, setFolded] = useState<boolean>(false);
  const [dealerCards, setDealerCards] = useState<Card[]>(INITIAL_DEALER);
  const [playerCards, setPlayerCards] = useState<Card[]>(INITIAL_PLAYER);
  const [dealerChoice, setDealerChoice] = useState<{label: string; src: string}>({
    label: 'Exmen',
    src: '/assets/fouji/fouji_clean.png',
  });
  const [dealerReaction, setDealerReaction] = useState<string | null>(null);
  const [flashMsg, setFlashMsg] = useState<{
    outcome: FlashOutcome;
    title: string;
    detail: string;
    id: number;
  } | null>(null);
  const timerRef = useRef<number | null>(null);
  const reactTimerRef = useRef<number | null>(null);

  const activeRoomId: RoomTheme = customization.roomTheme ?? 'mahogany_parlor';
  const activeRoom = ROOM_SCENES.find((r) => r.id === activeRoomId) ?? ROOM_SCENES[0];

  const triggerReaction = (line: string) => {
    if (reactTimerRef.current) window.clearTimeout(reactTimerRef.current);
    setDealerReaction(line);
    reactTimerRef.current = window.setTimeout(() => setDealerReaction(null), 2200);
  };

  const triggerFlash = (outcome: FlashOutcome, title: string, detail: string) => {
    if (timerRef.current) window.clearTimeout(timerRef.current);
    setFlashMsg({outcome, title, detail, id: Date.now()});
    playParlorCue(outcome === 'win' ? 'win' : outcome === 'loss' ? 'loss' : 'push', soundOn);
    timerRef.current = window.setTimeout(() => setFlashMsg(null), 2600);
  };

  useEffect(() => {
    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
      if (reactTimerRef.current) window.clearTimeout(reactTimerRef.current);
    };
  }, []);

  const handleDeal = () => {
    const deck = shuffleDeck(createStandardDeck());
    setDealerCards(deck.slice(0, 3));
    setPlayerCards(deck.slice(3, 6));
    setFolded(false);
    setPhase('decision');
    setFlashMsg(null);
    setDealerReaction(null);
    playParlorCue('chip', soundOn);
  };

  const handlePlay = () => {
    setFolded(false);
    setPhase('showdown');
    const de = evalThreeCard(dealerCards);
    const pe = evalThreeCard(playerCards);
    const dDetail = handDetail(dealerCards, de.label);
    const pDetail = handDetail(playerCards, pe.label);
    if (!de.qualifies) {
      setChips((c) => c + ante);
      setLastDelta(`+${ante}`);
      triggerReaction('No qualify');
      triggerFlash('no_qualify', `NO QUALIFY · +${ante}`, 'Ante paid · Play returned');
    } else if (pe.score === de.score) {
      setLastDelta('0');
      triggerReaction('Tie hand');
      triggerFlash('no_qualify', 'PUSH · 0', `${pDetail} ties ${dDetail}`);
    } else if (pe.score > de.score) {
      setChips((c) => c + ante * 2);
      setLastDelta(`+${ante * 2}`);
      triggerReaction('Nice hand!');
      triggerFlash('win', `YOU WIN! +${ante * 2}`, `${pDetail} beats ${dDetail}`);
    } else {
      setChips((c) => Math.max(0, c - ante * 2));
      setLastDelta(`-${ante * 2}`);
      triggerReaction('House wins');
      triggerFlash('loss', `DEALER WINS · -${ante * 2}`, `${dDetail} beats ${pDetail}`);
    }
  };

  const handleFold = () => {
    setFolded(true);
    setPhase('showdown');
    setChips((c) => Math.max(0, c - ante));
    setLastDelta(`-${ante}`);
    triggerReaction('Good fold?');
    triggerFlash('loss', `FOLDED · -${ante}`, 'Ante forfeited to house');
  };

  const dealerEval = evalThreeCard(dealerCards);
  const playerEval = evalThreeCard(playerCards);

  const dealerChoices = [
    {label: 'Exmen', src: '/assets/fouji/fouji_clean.png'},
    {label: 'VM', src: '/assets/vm/vm_clean.png'},
    {label: 'Jesal', src: '/assets/jesal/jesal_clean.png?v=2'},
    {label: 'Munna', src: '/assets/munnabhai/munnabhai_clean.png'},
  ];

  return (
    <div className="max-w-6xl mx-auto px-4 sm:px-6 py-5 sm:py-7">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={onClose}
            className="px-3 py-2 rounded-xl bg-[#1E1510] hover:bg-[#2B1E16] border border-[#EED27E]/45 text-[#EED27E] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer transition-colors"
          >
            <ArrowLeft className="w-3.5 h-3.5" />
            Back to Games
          </button>
          <div>
            <h1 className="font-casino text-xl sm:text-2xl font-bold text-[#F3D785] flex items-center gap-2 tracking-wide">
              <Eye className="w-5 h-5" />
              First-Person Club Room Preview
            </h1>
            <p className="text-xs text-emerald-100/70 mt-0.5">
              Zero-jump crest banners · Room-tinted seated dealer · Inlaid betting rings · Luxury serif typography.
            </p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <div className="inline-flex items-center p-1 rounded-xl bg-[#1E1510] border border-[#EED27E]/35">
            {([
              {id: 'portrait', label: 'Portrait'},
              {id: 'landscape', label: 'Landscape'},
              {id: 'seating', label: '6P / 8P Seating'},
            ] as const).map((mode) => (
              <button
                key={mode.id}
                type="button"
                onClick={() => setOrientation(mode.id)}
                className={`px-3 py-1 rounded-lg text-xs font-bold transition-colors cursor-pointer whitespace-nowrap ${
                  orientation === mode.id
                    ? 'bg-[#EED27E] text-[#1A1204]'
                    : 'text-[#EED27E]/75 hover:text-[#F5DB89]'
                }`}
              >
                {mode.label}
              </button>
            ))}
          </div>
          <button
            type="button"
            onClick={() => setSoundOn((s) => !s)}
            className="px-3 py-2 rounded-xl bg-[#1E1510] border border-[#EED27E]/35 text-[#F3D785] text-xs font-bold inline-flex items-center gap-1.5 cursor-pointer hover:bg-[#2A1D15]"
          >
            {soundOn ? <Volume2 className="w-3.5 h-3.5" /> : <VolumeX className="w-3.5 h-3.5" />}
            {soundOn ? 'Sound On' : 'Muted'}
          </button>
        </div>
      </div>

      {orientation === 'seating' ? (
        <MultiplayerSeatingSample
          activeRoom={activeRoom}
          rooms={ROOM_SCENES}
          customization={customization}
          onSelectRoomTheme={onSelectRoomTheme}
        />
      ) : (
      <div className={orientation === 'landscape' ? 'space-y-5' : 'grid grid-cols-1 lg:grid-cols-12 gap-6 items-start'}>
        {/* Theme & Test Controls */}
        <div className={orientation === 'landscape' ? 'grid grid-cols-1 md:grid-cols-3 gap-4' : 'lg:col-span-5 space-y-4'}>
          <div className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-4 space-y-3">
            <h2 className="font-casino text-xs font-bold tracking-wider uppercase text-[#EED27E]">
              1. Switch Room Environment
            </h2>
            <div className="grid grid-cols-2 gap-2.5">
              {ROOM_SCENES.map((room) => {
                const active = activeRoomId === room.id;
                return (
                  <button
                    key={room.id}
                    type="button"
                    onClick={() => onSelectRoomTheme(room.id)}
                    className={`relative rounded-xl border p-1.5 text-left transition-all cursor-pointer ${
                      active
                        ? 'bg-[#0F3325] ring-1 ring-[#EED27E]/50'
                        : 'bg-[#1E1510] border-[#EED27E]/18 hover:border-[#EED27E]/50'
                    }`}
                    style={{borderColor: active ? room.accent : undefined}}
                  >
                    <div className="relative h-24 rounded-lg overflow-hidden mb-1.5 border border-white/10">
                      <img
                        src={orientation === 'landscape' ? room.landscapeImageUrl : room.imageUrl}
                        alt={room.label}
                        className="w-full h-full object-cover"
                      />
                      {active && (
                        <span
                          className="absolute top-1.5 right-1.5 w-5 h-5 rounded-full text-[#1A1204] flex items-center justify-center shadow"
                          style={{backgroundColor: room.accent}}
                        >
                          <Check className="w-3 h-3" strokeWidth={3} />
                        </span>
                      )}
                    </div>
                    <div className="px-0.5">
                      <div className="text-xs font-bold" style={{color: active ? room.accent : '#FFFFFF'}}>
                        {room.label}
                      </div>
                      <div className="text-[10px] text-white/60 truncate">{room.tagline}</div>
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-4 space-y-3">
            <h2 className="font-casino text-xs font-bold tracking-wider uppercase text-[#EED27E]">
              2. Preview Room-Tinted Dealer
            </h2>
            <div className="grid grid-cols-4 gap-2">
              {dealerChoices.map((d) => {
                const active = dealerChoice.label === d.label;
                return (
                  <button
                    key={d.label}
                    type="button"
                    onClick={() => setDealerChoice(d)}
                    className={`p-1.5 rounded-xl border flex flex-col items-center gap-1 cursor-pointer transition-colors ${
                      active
                        ? 'bg-[#0F3325] border-[#EED27E]'
                        : 'bg-[#1E1510] border-white/10 hover:border-[#EED27E]/45'
                    }`}
                  >
                    <img
                      src={d.src}
                      alt={d.label}
                      className="w-10 h-10 object-contain object-bottom"
                    />
                    <span className="text-[10px] font-bold text-white/90">{d.label}</span>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-4 space-y-3">
            <h2 className="font-casino text-xs font-bold tracking-wider uppercase text-[#EED27E]">
              3. Test Crest Pop-Up & Chime
            </h2>
            <div className="grid grid-cols-3 gap-2">
              <button
                type="button"
                onClick={() => triggerFlash('win', `YOU WIN! +${ante * 2}`, 'Flush beats Pair')}
                className="py-2 px-2 rounded-xl bg-gradient-to-b from-[#10B981] to-[#047857] border border-[#FFF6CE]/70 text-[11px] font-black text-[#032316] cursor-pointer flex items-center justify-center gap-1 shadow"
              >
                <Trophy className="w-3.5 h-3.5" />
                Win
              </button>
              <button
                type="button"
                onClick={() => triggerFlash('loss', `DEALER WINS · -${ante}`, 'Q-High beats 9-High')}
                className="py-2 px-2 rounded-xl bg-gradient-to-b from-[#991B1B] to-[#450A0A] border border-[#FB7185]/70 text-[11px] font-bold text-rose-50 cursor-pointer flex items-center justify-center gap-1 shadow"
              >
                <XCircle className="w-3.5 h-3.5" />
                Loss
              </button>
              <button
                type="button"
                onClick={() => triggerFlash('no_qualify', `NO QUALIFY · +${ante}`, 'Ante paid · Play returned')}
                className="py-2 px-2 rounded-xl bg-gradient-to-b from-[#B45309] to-[#451A03] border border-[#FEF08A]/70 text-[11px] font-bold text-amber-50 cursor-pointer flex items-center justify-center gap-1 shadow"
              >
                <AlertTriangle className="w-3.5 h-3.5" />
                Push
              </button>
            </div>
          </div>
        </div>

        {/* Live Phone Frame Preview (9:16 Portrait OR 16:9 Panoramic Landscape) */}
        <div className={orientation === 'landscape' ? 'flex justify-center' : 'lg:col-span-7 flex justify-center'}>
          {orientation === 'landscape' ? (
            <div className="w-full max-w-[920px] aspect-[16/9] rounded-[28px] border-[7px] border-[#261D17] shadow-[0_32px_70px_rgba(0,0,0,0.85)] overflow-hidden relative flex flex-col">
              {/* Full-bleed Generated 16:9 Wide Club Room Scene */}
              <img
                src={activeRoom.landscapeImageUrl}
                alt={activeRoom.label}
                style={{
                  transform: `scale(${activeRoom.landscapeScale})`,
                  transformOrigin: `50% ${activeRoom.landscapePivotY}`,
                }}
                className="absolute inset-0 w-full h-full object-cover select-none pointer-events-none transition-transform duration-300"
              />
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0"
                style={{
                  background:
                    'linear-gradient(180deg, rgba(0,0,0,0.62) 0%, rgba(0,0,0,0) 18%, rgba(0,0,0,0) 82%, rgba(0,0,0,0.7) 100%)',
                }}
              />
              {/* Top Header */}
              <div className="relative z-20 flex items-center justify-between px-5 pt-3 pb-1">
                <div className="flex items-center gap-2.5">
                  <span className="w-7 h-7 rounded-full bg-black/45 border border-[#EED27E]/30 flex items-center justify-center text-[#F3D785]">
                    <ArrowLeft className="w-3.5 h-3.5" />
                  </span>
                  <div>
                    <div className="font-casino text-[14.5px] font-extrabold text-[#F5DB89] leading-tight tracking-wide drop-shadow">
                      3-Card Poker
                    </div>
                    <div className="text-[9.5px] text-white/80 leading-tight drop-shadow">
                      {activeRoom.label} · Landscape · Q+ Qualifies
                    </div>
                  </div>
                </div>
                <button
                  type="button"
                  onClick={handleDeal}
                  className="px-2.5 py-1 rounded-lg bg-[#1A110B]/88 border border-[#EED27E]/50 text-[10px] font-bold text-[#EED27E] flex items-center gap-1 cursor-pointer hover:bg-[#2A1B12]"
                >
                  <RotateCcw className="w-3 h-3" />
                  Deal
                </button>
              </div>

              {/* Seated Dealer nestled behind the curved far rail */}
              <div className="relative z-20 flex flex-col items-center pointer-events-none">
                <div className="relative h-[108px] w-full flex items-end justify-center overflow-hidden">
                  <AnimatePresence>
                    {dealerReaction && (
                      <motion.div
                        initial={{opacity: 0, scale: 0.85, y: 4}}
                        animate={{opacity: 1, scale: 1, y: 0}}
                        exit={{opacity: 0, scale: 0.9, y: -3}}
                        transition={{duration: 0.16}}
                        className="absolute top-[8px] z-40 px-2.5 py-0.5 rounded-full bg-[#1C120C]/92 border border-[#EED27E]/65 text-[9.5px] font-bold text-[#FFF3C4] shadow-lg whitespace-nowrap"
                      >
                        {dealerReaction}
                      </motion.div>
                    )}
                  </AnimatePresence>
                  <img
                    src={dealerChoice.src}
                    alt="Dealer"
                    style={{filter: activeRoom.dealerFilter}}
                    className="w-[100px] h-[100px] translate-y-2 object-contain object-bottom drop-shadow-[0_10px_18px_rgba(0,0,0,0.65)] dealer-bottom-fade pov-motion-calm"
                  />
                </div>
                {/* Brushed brass nameplate inlaid dead-center on far wood rail */}
                <div
                  className="relative -mt-2.5 z-30 flex items-center gap-2 px-4 py-[3px] rounded-[7px] border-[1.25px] shadow-[0_8px_18px_rgba(0,0,0,0.72),inset_0_0_0_1px_rgba(255,255,255,0.36)] whitespace-nowrap"
                  style={{
                    backgroundImage: `repeating-linear-gradient(0deg, rgba(255,255,255,0.12) 0px, rgba(255,255,255,0.12) 1px, rgba(43,26,8,0.06) 1px, rgba(43,26,8,0.06) 3px), ${activeRoom.brassGradient}`,
                    borderColor: activeRoom.brassBorder,
                  }}
                >
                  <span className="w-[5px] h-[5px] rounded-full shrink-0 border border-black/40" style={{backgroundColor: activeRoom.rivetColor}} />
                  <span className="font-casino text-[10px] font-black tracking-[0.06em] text-[#231407]">
                    {dealerChoice.label} · Dealer
                  </span>
                  <span className="text-[7.5px] font-extrabold px-1.5 py-[1px] rounded bg-[#0E2B1E] text-[#D7F8E3] border border-[#5A3E14]">
                    Q+ Qual
                  </span>
                  <span className="w-[5px] h-[5px] rounded-full shrink-0 border border-black/40" style={{backgroundColor: activeRoom.rivetColor}} />
                </div>
              </div>

              {/* Wide Emerald Felt Playfield */}
              <div className="relative z-20 flex-1 flex flex-col items-center justify-center gap-2.5 px-12 pb-2 min-h-0">
                <div className="flex items-center justify-center gap-12">
                  {/* Dealer Hand */}
                  <div className="flex flex-col items-center gap-1">
                    <FeltLabel title="Dealer" rankTag={phase === 'showdown' ? dealerEval.label : null} />
                    <div className="flex items-center gap-2 drop-shadow-[0_8px_12px_rgba(0,0,0,0.52)]">
                      {phase === 'bet'
                        ? [0, 1, 2].map((idx) => (
                            <div key={`lds-${idx}`} className="w-[52px] h-[72px] rounded-md border border-dashed border-[#EED27E]/40 bg-black/15 flex items-center justify-center">
                              <span className="w-2 h-2 rotate-45 bg-[#EED27E]/28" />
                            </div>
                          ))
                        : dealerCards.map((c, idx) => (
                            <PlayingCard
                              key={`ld-${c.id}-${idx}`}
                              card={c}
                              faceDown={phase === 'decision'}
                              cardBack={customization.cardBack}
                              cardFace={customization.cardFace}
                              size="sm"
                            />
                          ))}
                    </div>
                  </div>
                  {/* Player Hand */}
                  <div className="flex flex-col items-center gap-1">
                    <FeltLabel title="Your Hand" rankTag={phase === 'bet' ? null : playerEval.label} gold />
                    <div className="flex items-center gap-2 drop-shadow-[0_10px_14px_rgba(0,0,0,0.58)]">
                      {phase === 'bet'
                        ? [0, 1, 2].map((idx) => (
                            <div key={`lps-${idx}`} className="w-[52px] h-[72px] rounded-md border border-dashed border-[#EED27E]/45 bg-black/15 flex items-center justify-center">
                              <span className="w-2 h-2 rotate-45 bg-[#EED27E]/30" />
                            </div>
                          ))
                        : playerCards.map((c, idx) => (
                            <PlayingCard
                              key={`lp-${c.id}-${idx}`}
                              card={c}
                              cardBack={customization.cardBack}
                              cardFace={customization.cardFace}
                              playable={phase === 'decision'}
                              size="sm"
                            />
                          ))}
                    </div>
                  </div>
                </div>

                {/* Fixed-height Flash Crest Slot */}
                <div className="h-10 flex items-center justify-center">
                  <AnimatePresence mode="wait">
                    {flashMsg && (
                      <motion.div
                        key={flashMsg.id}
                        initial={{opacity: 0, scale: 0.8}}
                        animate={{opacity: 1, scale: 1}}
                        exit={{opacity: 0, scale: 0.9}}
                        transition={{type: 'spring', stiffness: 460, damping: 28}}
                        className={`px-4 py-1 rounded-xl border-[1.5px] shadow-[0_10px_24px_rgba(0,0,0,0.72)] flex items-center gap-2 ${
                          flashMsg.outcome === 'win'
                            ? 'bg-gradient-to-r from-[#043628]/96 via-[#0A5C48]/98 to-[#043628]/96 border-[#F6D574] text-[#FFF5CE]'
                            : flashMsg.outcome === 'loss'
                              ? 'bg-gradient-to-r from-[#3B080A]/96 via-[#6E1418]/98 to-[#3B080A]/96 border-[#FB7185] text-[#FFE4E6]'
                              : 'bg-gradient-to-r from-[#3A1804]/96 via-[#683009]/98 to-[#3A1804]/96 border-[#FBBF24] text-[#FEF3C7]'
                        }`}
                      >
                        <span className="font-casino text-[11px] font-black tracking-[0.07em] whitespace-nowrap">{flashMsg.title}</span>
                        <span className="text-[9px] opacity-85 whitespace-nowrap">· {flashMsg.detail}</span>
                      </motion.div>
                    )}
                  </AnimatePresence>
                </div>

                {/* Single Horizontal Betting + Action Row */}
                <div className="flex flex-wrap items-center justify-center gap-5">
                  {phase === 'bet' ? (
                    <div className="flex items-center gap-2.5">
                      {[25, 50, 100].map((amt) => (
                        <ClayChip
                          key={amt}
                          amount={amt}
                          size="sm"
                          selected={ante === amt}
                          onClick={() => {
                            setAnte(amt);
                            playParlorCue('chip', soundOn);
                          }}
                        />
                      ))}
                    </div>
                  ) : (
                    <div className="flex items-center gap-4">
                      <BettingRing label="Ante" chipAmount={ante} />
                      <BettingRing
                        label={folded ? 'Fold' : 'Play'}
                        chipAmount={phase === 'showdown' && !folded ? ante : null}
                        active={phase === 'decision' || !folded}
                        emptyCenterText={folded ? '—' : `+${ante}`}
                      />
                    </div>
                  )}
                  <div className="flex items-center gap-2">
                    {phase === 'decision' ? (
                      <>
                        <button
                          type="button"
                          onClick={handlePlay}
                          className="font-casino px-5 py-1.5 rounded-full bg-gradient-to-b from-[#34D399] via-[#10B981] to-[#047857] border border-[#A7F3D0]/80 text-[#032316] text-[11px] font-black shadow cursor-pointer"
                        >
                          Play (+{ante})
                        </button>
                        <button
                          type="button"
                          onClick={handleFold}
                          className="font-casino px-5 py-1.5 rounded-full bg-gradient-to-b from-[#2F231C] via-[#1A120E] to-[#110B08] border border-[#B69148]/75 text-[#F5E6C3] text-[11px] font-black shadow cursor-pointer"
                        >
                          Fold
                        </button>
                      </>
                    ) : (
                      <>
                        <button
                          type="button"
                          onClick={handleDeal}
                          className="font-casino px-6 py-1.5 rounded-full bg-gradient-to-b from-[#F5DF8D] via-[#DFB042] to-[#B27C1A] border border-[#FFF6CF]/85 text-[#1E1205] text-[11px] font-black shadow cursor-pointer"
                        >
                          Deal 3 Cards
                        </button>
                        {phase === 'showdown' && (
                          <button
                            type="button"
                            onClick={() => {
                              setPhase('bet');
                              setFolded(false);
                              setFlashMsg(null);
                            }}
                            className="font-casino px-3.5 py-1.5 rounded-full bg-gradient-to-b from-[#2F231C] via-[#1A120E] to-[#110B08] border border-[#B69148]/75 text-[#F5E6C3] text-[10px] font-bold shadow cursor-pointer"
                          >
                            Ante
                          </button>
                        )}
                      </>
                    )}
                  </div>
                </div>
              </div>

              {/* Bottom Walnut-and-Gold Console Bar */}
              <div className="relative z-20 px-6 pb-3 pt-1">
                <div className="w-full px-5 py-1.5 rounded-2xl bg-gradient-to-b from-[#281A12]/96 to-[#130C08]/97 border border-[#EED27E]/50 shadow-[0_8px_20px_rgba(0,0,0,0.7)] flex items-center justify-between">
                  <div className="flex items-center gap-2">
                    <span className="text-[7px] font-bold tracking-[0.14em] uppercase text-[#EED27E]/60">Bankroll</span>
                    <span className="font-casino text-[12px] font-bold text-[#FFF3C4] tabular-nums">₹{chips.toLocaleString()}</span>
                  </div>
                  <span className="h-4 w-px bg-[#EED27E]/25" />
                  <div className="flex items-center gap-2">
                    <span className="text-[7px] font-bold tracking-[0.14em] uppercase text-[#EED27E]/60">Active Bet</span>
                    <span className="text-[10.5px] font-extrabold text-white/95 tabular-nums whitespace-nowrap">
                      {phase === 'decision'
                        ? `Ante ${ante} + Play`
                        : phase === 'showdown' && !folded
                          ? `Ante ${ante} + Play ${ante}`
                          : `Ante ${ante}`}
                    </span>
                  </div>
                  <span className="h-4 w-px bg-[#EED27E]/25" />
                  <div className="flex items-center gap-2">
                    <span className="text-[7px] font-bold tracking-[0.14em] uppercase text-[#EED27E]/60 whitespace-nowrap">Last Hand</span>
                    {lastDelta.startsWith('+') || lastDelta.startsWith('-') ? (
                      <span
                        className={`inline-block px-2 py-[1px] rounded-full text-[10px] font-extrabold tabular-nums border whitespace-nowrap ${
                          lastDelta.startsWith('+')
                            ? 'bg-[#064E3B]/90 border-[#34D399]/65 text-[#A7F3D0]'
                            : 'bg-[#7F1D1D]/88 border-[#FB7185]/65 text-[#FECDD3]'
                        }`}
                      >
                        {lastDelta}
                      </span>
                    ) : (
                      <span className="text-[10.5px] font-extrabold tabular-nums text-[#EED27E]">{lastDelta}</span>
                    )}
                  </div>
                </div>
              </div>
            </div>
          ) : (
          <div className="w-[378px] max-w-full rounded-[40px] border-[7px] border-[#261D17] shadow-[0_32px_70px_rgba(0,0,0,0.85)] overflow-hidden relative flex flex-col" style={{height: '760px'}}>
            {/* Full-bleed Generated 9:16 Club Room Scene */}
            <img
              src={activeRoom.imageUrl}
              alt={activeRoom.label}
              className="absolute inset-0 w-full h-full object-cover select-none pointer-events-none"
            />
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-0"
              style={{
                background:
                  'linear-gradient(180deg, rgba(0,0,0,0.62) 0%, rgba(0,0,0,0) 14%, rgba(0,0,0,0) 84%, rgba(0,0,0,0.72) 100%)',
              }}
            />

            {/* Top Header (Clean — zero duplicate round status) */}
            <div className="relative z-20 flex items-center justify-between px-4 pt-3.5 pb-1">
              <div className="flex items-center gap-2.5">
                <span className="w-7 h-7 rounded-full bg-black/45 border border-[#EED27E]/30 flex items-center justify-center text-[#F3D785]">
                  <ArrowLeft className="w-3.5 h-3.5" />
                </span>
                <div>
                  <div className="font-casino text-[14.5px] font-extrabold text-[#F5DB89] leading-tight tracking-wide drop-shadow">
                    3-Card Poker
                  </div>
                  <div className="text-[9.5px] text-white/80 leading-tight drop-shadow">
                    {activeRoom.label} · Q+ Qualifies
                  </div>
                </div>
              </div>
              <button
                type="button"
                onClick={handleDeal}
                className="px-2.5 py-1 rounded-lg bg-[#1A110B]/88 border border-[#EED27E]/50 text-[10px] font-bold text-[#EED27E] flex items-center gap-1 cursor-pointer hover:bg-[#2A1B12]"
              >
                <RotateCcw className="w-3 h-3" />
                Deal
              </button>
            </div>

            {/* Dealer seated deeper inside the painted chair, cropped cleanly behind the far curved wood rail */}
            <div className="relative z-20 flex flex-col items-center pointer-events-none">
              <div className="relative h-[204px] w-full flex items-end justify-center overflow-hidden">
                <AnimatePresence>
                  {dealerReaction && (
                    <motion.div
                      initial={{opacity: 0, scale: 0.85, y: 4}}
                      animate={{opacity: 1, scale: 1, y: 0}}
                      exit={{opacity: 0, scale: 0.9, y: -3}}
                      transition={{duration: 0.16}}
                      className="absolute top-[22px] z-40 px-2.5 py-0.5 rounded-full bg-[#1C120C]/92 border border-[#EED27E]/65 text-[9.5px] font-bold text-[#FFF3C4] shadow-lg whitespace-nowrap"
                    >
                      {dealerReaction}
                    </motion.div>
                  )}
                </AnimatePresence>
                <img
                  src={dealerChoice.src}
                  alt="Dealer"
                  style={{filter: activeRoom.dealerFilter}}
                  className="w-[144px] h-[144px] translate-y-2.5 object-contain object-bottom drop-shadow-[0_10px_18px_rgba(0,0,0,0.65)] dealer-bottom-fade pov-motion-calm"
                />
              </div>
              {/* Engraved brushed-brass nameplate inlaid dead-center onto the curved wooden rail */}
              <div
                className="relative -mt-3 z-30 flex items-center gap-2 px-4 py-[4px] rounded-[7px] border-[1.25px] shadow-[0_8px_18px_rgba(0,0,0,0.72),inset_0_0_0_1px_rgba(255,255,255,0.36)] whitespace-nowrap"
                style={{
                  backgroundImage: `repeating-linear-gradient(0deg, rgba(255,255,255,0.12) 0px, rgba(255,255,255,0.12) 1px, rgba(43,26,8,0.06) 1px, rgba(43,26,8,0.06) 3px), ${activeRoom.brassGradient}`,
                  borderColor: activeRoom.brassBorder,
                }}
              >
                <span
                  aria-hidden="true"
                  className="w-[5px] h-[5px] rounded-full shrink-0 border border-black/40 shadow-[inset_0_1px_1px_rgba(255,255,255,0.6)]"
                  style={{backgroundColor: activeRoom.rivetColor}}
                />
                <span className="font-casino text-[10.5px] font-black tracking-[0.06em] text-[#231407] drop-shadow-[0_1px_0_rgba(255,255,255,0.32)]">
                  {dealerChoice.label} · Dealer
                </span>
                <span className="text-[7.5px] font-extrabold px-1.5 py-[1px] rounded bg-[#0E2B1E] text-[#D7F8E3] border border-[#5A3E14] tracking-wide">
                  Q+ Qual
                </span>
                <span
                  aria-hidden="true"
                  className="w-[5px] h-[5px] rounded-full shrink-0 border border-black/40 shadow-[inset_0_1px_1px_rgba(255,255,255,0.6)]"
                  style={{backgroundColor: activeRoom.rivetColor}}
                />
              </div>
            </div>

            {/* Playfield centered strictly inside painted curved wood rail & cupholders */}
            <div className="relative z-20 flex-1 flex flex-col items-center justify-between px-7 pt-5 pb-3 min-h-0">
              {/* 1. Dealer Hand (subtle 3D perspective + soft radial contact shadow only when dealt) */}
              <div className="flex flex-col items-center gap-1.5 relative">
                <FeltLabel
                  title="Dealer"
                  rankTag={phase === 'showdown' ? dealerEval.label : null}
                />
                <div className="relative flex items-center justify-center">
                  {phase !== 'bet' && (
                    <div
                      aria-hidden="true"
                      className="pointer-events-none absolute -bottom-1.5 w-[112%] h-6 rounded-full"
                      style={{
                        background: 'radial-gradient(ellipse at center, rgba(0,0,0,0.48) 0%, rgba(0,0,0,0) 72%)',
                      }}
                    />
                  )}
                  <div
                    className="relative flex items-center justify-center gap-2 drop-shadow-[0_8px_12px_rgba(0,0,0,0.5)]"
                    style={{transform: 'perspective(520px) rotateX(18deg)'}}
                  >
                    {phase === 'bet'
                      ? [0, 1, 2].map((idx) => (
                          <div
                            key={`ds-${idx}`}
                            className="w-[56px] h-[78px] rounded-md border border-dashed border-[#EED27E]/40 bg-black/15 flex items-center justify-center"
                          >
                            <span className="w-2 h-2 rotate-45 bg-[#EED27E]/28" />
                          </div>
                        ))
                      : dealerCards.map((c, idx) => (
                          <PlayingCard
                            key={`d-${c.id}-${idx}`}
                            card={c}
                            faceDown={phase === 'decision'}
                            cardBack={customization.cardBack}
                            cardFace={customization.cardFace}
                            size="md"
                          />
                        ))}
                  </div>
                </div>
              </div>

              {/* 2. Fixed-height Flash Slot — ZERO vertical layout jump! */}
              <div className="relative z-30 h-14 w-full flex items-center justify-center">
                <AnimatePresence mode="wait">
                  {flashMsg && (
                    <motion.div
                      key={flashMsg.id}
                      initial={{opacity: 0, scale: 0.78, y: 6}}
                      animate={{opacity: 1, scale: 1, y: 0}}
                      exit={{opacity: 0, scale: 0.9, y: -5}}
                      transition={{type: 'spring', stiffness: 450, damping: 26}}
                      className={`relative overflow-hidden px-5 py-2 rounded-2xl border-[1.5px] shadow-[0_14px_32px_rgba(0,0,0,0.78)] flex items-center gap-2.5 ${
                        flashMsg.outcome === 'win'
                          ? 'bg-gradient-to-r from-[#043628]/96 via-[#0A5C48]/98 to-[#043628]/96 border-[#F6D574] text-[#FFF5CE]'
                          : flashMsg.outcome === 'loss'
                            ? 'bg-gradient-to-r from-[#3B080A]/96 via-[#6E1418]/98 to-[#3B080A]/96 border-[#FB7185] text-[#FFE4E6]'
                            : 'bg-gradient-to-r from-[#3A1804]/96 via-[#683009]/98 to-[#3A1804]/96 border-[#FBBF24] text-[#FEF3C7]'
                      }`}
                    >
                      {/* Metallic diagonal sheen sweep */}
                      <span
                        aria-hidden="true"
                        className="pointer-events-none absolute inset-y-0 left-0 w-1/3 bg-gradient-to-r from-transparent via-white/30 to-transparent pov-sheen-sweep"
                      />
                      <svg width="8" height="8" viewBox="0 0 8 8" className="shrink-0 opacity-95" aria-hidden="true">
                        <polygon points="4,0 8,4 4,8 0,4" fill="currentColor" />
                      </svg>
                      <div className="text-center leading-tight relative z-10">
                        <div className="font-casino text-[12.5px] font-black tracking-[0.09em] whitespace-nowrap">
                          {flashMsg.title}
                        </div>
                        <div className="text-[9px] font-semibold opacity-85 whitespace-nowrap tracking-wide mt-0.5">
                          {flashMsg.detail}
                        </div>
                      </div>
                      <svg width="8" height="8" viewBox="0 0 8 8" className="shrink-0 opacity-95" aria-hidden="true">
                        <polygon points="4,0 8,4 4,8 0,4" fill="currentColor" />
                      </svg>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>

              {/* 3. Player Hand (upright & crisp closest to your eyes) */}
              <div className="flex flex-col items-center gap-1.5">
                <FeltLabel title="Your Hand" rankTag={phase === 'bet' ? null : playerEval.label} gold />
                <div className="flex items-center justify-center gap-2.5 drop-shadow-[0_10px_14px_rgba(0,0,0,0.6)]">
                  {phase === 'bet'
                    ? [0, 1, 2].map((idx) => (
                        <div
                          key={`ps-${idx}`}
                          className="w-[56px] h-[78px] rounded-md border border-dashed border-[#EED27E]/45 bg-black/15 flex items-center justify-center"
                        >
                          <span className="w-2 h-2 rotate-45 bg-[#EED27E]/30" />
                        </div>
                      ))
                    : playerCards.map((c, idx) => (
                        <PlayingCard
                          key={`p-${c.id}-${idx}`}
                          card={c}
                          cardBack={customization.cardBack}
                          cardFace={customization.cardFace}
                          playable={phase === 'decision'}
                          size="md"
                        />
                      ))}
                </div>
              </div>

              {/* 4. Betting Zone anchored near thumb in front of Your Hand */}
              <div className="h-[76px] flex flex-col items-center justify-center gap-1.5">
                {phase === 'bet' ? (
                  <>
                    <FeltLabel title="Select Ante" gold />
                    <div className="flex items-center gap-3">
                      {[25, 50, 100].map((amt) => (
                        <ClayChip
                          key={amt}
                          amount={amt}
                          selected={ante === amt}
                          onClick={() => {
                            setAnte(amt);
                            playParlorCue('chip', soundOn);
                          }}
                        />
                      ))}
                    </div>
                  </>
                ) : (
                  <div className="flex items-center gap-6">
                    <BettingRing label="Ante" chipAmount={ante} />
                    <BettingRing
                      label={folded ? 'Fold' : 'Play'}
                      chipAmount={phase === 'showdown' && !folded ? ante : null}
                      active={phase === 'decision' || !folded}
                      emptyCenterText={folded ? '—' : `+${ante}`}
                    />
                  </div>
                )}
              </div>

              {/* 5. Beveled Casino Action Buttons (soft fading sheen) */}
              <div className="flex items-center justify-center gap-2.5 w-full pt-1">
                {phase === 'decision' ? (
                  <>
                    <button
                      type="button"
                      onClick={handlePlay}
                      className="font-casino px-6 py-2 rounded-full bg-gradient-to-b from-[#34D399] via-[#10B981] to-[#047857] border border-[#A7F3D0]/80 text-[#032316] text-[11px] font-black tracking-[0.08em] shadow-[0_7px_16px_rgba(0,0,0,0.55),inset_0_1px_0_rgba(255,255,255,0.28)] cursor-pointer hover:brightness-110 transition"
                    >
                      Play (+{ante})
                    </button>
                    <button
                      type="button"
                      onClick={handleFold}
                      className="font-casino px-6 py-2 rounded-full bg-gradient-to-b from-[#2F231C] via-[#1A120E] to-[#110B08] border border-[#B69148]/75 text-[#F5E6C3] text-[11px] font-black tracking-[0.08em] shadow-[0_7px_16px_rgba(0,0,0,0.55),inset_0_1px_0_rgba(255,255,255,0.14)] cursor-pointer hover:brightness-125 transition"
                    >
                      Fold
                    </button>
                  </>
                ) : (
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      onClick={handleDeal}
                      className="font-casino px-8 py-2 rounded-full bg-gradient-to-b from-[#F5DF8D] via-[#DFB042] to-[#B27C1A] border border-[#FFF6CF]/85 text-[#1E1205] text-[11px] font-black tracking-[0.09em] shadow-[0_8px_18px_rgba(0,0,0,0.6),inset_0_1px_0_rgba(255,255,255,0.28)] cursor-pointer hover:brightness-110 transition"
                    >
                      Deal 3 Cards
                    </button>
                    {phase === 'showdown' && (
                      <button
                        type="button"
                        onClick={() => {
                          setPhase('bet');
                          setFolded(false);
                          setFlashMsg(null);
                        }}
                        className="font-casino px-3.5 py-2 rounded-full bg-gradient-to-b from-[#2F231C] via-[#1A120E] to-[#110B08] border border-[#B69148]/75 text-[#F5E6C3] text-[10px] font-bold tracking-[0.07em] shadow cursor-pointer hover:brightness-125 transition"
                      >
                        Ante
                      </button>
                    )}
                  </div>
                )}
              </div>
            </div>

            {/* Walnut-and-Gold Bottom Console Bar */}
            <div className="relative z-20 px-3.5 pb-3.5 pt-1">
              <div className="w-full px-3.5 py-2 rounded-2xl bg-gradient-to-b from-[#281A12]/96 to-[#130C08]/97 border border-[#EED27E]/50 shadow-[0_8px_20px_rgba(0,0,0,0.7)] flex items-center justify-between">
                <div className="text-left">
                  <div className="text-[7px] font-bold tracking-[0.14em] uppercase text-[#EED27E]/60">
                    Bankroll
                  </div>
                  <div className="font-casino text-[12px] font-bold text-[#FFF3C4] tabular-nums">
                    ₹{chips.toLocaleString()}
                  </div>
                </div>
                <span className="h-5 w-px bg-[#EED27E]/25" />
                <div className="text-center">
                  <div className="text-[7px] font-bold tracking-[0.14em] uppercase text-[#EED27E]/60">
                    Active Bet
                  </div>
                  <div className="text-[10.5px] font-extrabold text-white/95 tabular-nums whitespace-nowrap">
                    {phase === 'decision'
                      ? `Ante ${ante} + Play`
                      : phase === 'showdown' && !folded
                        ? `Ante ${ante} + Play ${ante}`
                        : `Ante ${ante}`}
                  </div>
                </div>
                <span className="h-5 w-px bg-[#EED27E]/25" />
                <div className="text-right min-w-[58px]">
                  <div className="text-[7px] font-bold tracking-[0.14em] uppercase text-[#EED27E]/60 whitespace-nowrap">
                    Last Hand
                  </div>
                  {lastDelta.startsWith('+') || lastDelta.startsWith('-') ? (
                    <span
                      className={`inline-block mt-0.5 px-2 py-[1px] rounded-full text-[10px] font-extrabold tabular-nums border whitespace-nowrap ${
                        lastDelta.startsWith('+')
                          ? 'bg-[#064E3B]/90 border-[#34D399]/65 text-[#A7F3D0]'
                          : 'bg-[#7F1D1D]/88 border-[#FB7185]/65 text-[#FECDD3]'
                      }`}
                    >
                      {lastDelta}
                    </span>
                  ) : (
                    <div className="text-[10.5px] font-extrabold tabular-nums text-[#EED27E] whitespace-nowrap">
                      {lastDelta}
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
          )}
        </div>
      </div>
      )}
    </div>
  );
}
