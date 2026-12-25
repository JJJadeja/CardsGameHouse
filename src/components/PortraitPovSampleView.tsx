import {ArrowLeft, Check, Eye, RotateCcw, Sparkles, Trophy, XCircle, AlertTriangle} from 'lucide-react';
import {AnimatePresence, motion} from 'motion/react';
import {useEffect, useRef, useState} from 'react';
import type {Card, DeckCustomization, RoomTheme} from '../types/game';
import {createStandardDeck, shuffleDeck} from '../engine/cards';
import {PlayingCard} from './PlayingCard';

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
}[] = [
  {
    id: 'mahogany_parlor',
    label: 'Mahogany',
    tagline: 'Walnut · Brass · Amber glow',
    accent: '#EED27E',
    imageUrl: '/assets/rooms/room_mahogany_parlor.jpg',
  },
  {
    id: 'royal_vip',
    label: 'Royal VIP',
    tagline: 'Ebony · Champagne · Marble',
    accent: '#F3D785',
    imageUrl: '/assets/rooms/room_royal_vip.jpg',
  },
  {
    id: 'heritage_teak',
    label: 'Teak Club',
    tagline: 'Carved teak · Copper · Palms',
    accent: '#F1B878',
    imageUrl: '/assets/rooms/room_heritage_teak.jpg',
  },
  {
    id: 'midnight_suite',
    label: 'Midnight',
    tagline: 'Skyline · Obsidian · Silver',
    accent: '#D2E0F2',
    imageUrl: '/assets/rooms/room_midnight_suite.jpg',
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

function ClayChip({
  amount,
  selected,
  disabled,
  onClick,
}: {
  amount: number;
  selected: boolean;
  disabled?: boolean;
  onClick: () => void;
}) {
  const color = amount >= 100 ? '#18181B' : amount >= 50 ? '#991B1B' : '#065F46';
  const dim = selected ? 'w-14 h-14 text-xs' : 'w-12 h-12 text-[11px]';
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={onClick}
      className={`${dim} rounded-full relative flex flex-col items-center justify-center transition-all cursor-pointer disabled:opacity-55 disabled:cursor-default shrink-0 ${
        selected
          ? 'scale-105 shadow-[0_7px_16px_rgba(0,0,0,0.65)] ring-2 ring-[#EED27E]'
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

export function PortraitPovSampleView({
  customization,
  onSelectRoomTheme,
  onClose,
}: PortraitPovSampleViewProps) {
  const [ante, setAnte] = useState<number>(100);
  const [phase, setPhase] = useState<'decision' | 'showdown'>('showdown');
  const [dealerCards, setDealerCards] = useState<Card[]>(INITIAL_DEALER);
  const [playerCards, setPlayerCards] = useState<Card[]>(INITIAL_PLAYER);
  const [dealerImage, setDealerImage] = useState<string>('/assets/fouji/fouji_clean.png');
  const [flashMsg, setFlashMsg] = useState<{
    outcome: FlashOutcome;
    title: string;
    detail: string;
    id: number;
  } | null>(null);
  const timerRef = useRef<number | null>(null);

  const activeRoomId: RoomTheme = customization.roomTheme ?? 'mahogany_parlor';
  const activeRoom = ROOM_SCENES.find((r) => r.id === activeRoomId) ?? ROOM_SCENES[0];

  const triggerFlash = (outcome: FlashOutcome, title: string, detail: string) => {
    if (timerRef.current) window.clearTimeout(timerRef.current);
    setFlashMsg({outcome, title, detail, id: Date.now()});
    timerRef.current = window.setTimeout(() => setFlashMsg(null), 2600);
  };

  useEffect(() => {
    return () => {
      if (timerRef.current) window.clearTimeout(timerRef.current);
    };
  }, []);

  const handleDeal = () => {
    const deck = shuffleDeck(createStandardDeck());
    setDealerCards(deck.slice(0, 3));
    setPlayerCards(deck.slice(3, 6));
    setPhase('decision');
    setFlashMsg(null);
  };

  const handlePlay = () => {
    setPhase('showdown');
    const de = evalThreeCard(dealerCards);
    const pe = evalThreeCard(playerCards);
    if (!de.qualifies) {
      triggerFlash('no_qualify', 'NO QUALIFY', `Ante +${ante} paid · Play returned`);
    } else if (pe.score >= de.score) {
      triggerFlash('win', `YOU WIN! +${ante * 2}`, `${pe.label} beats ${de.label}`);
    } else {
      triggerFlash('loss', `DEALER WINS · -${ante}`, `${de.label} beats ${pe.label}`);
    }
  };

  const handleFold = () => {
    setPhase('showdown');
    triggerFlash('loss', `FOLDED · -${ante}`, 'Ante forfeited to the house');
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
            <h1 className="font-display text-xl sm:text-2xl font-bold text-[#EED27E] flex items-center gap-2">
              <Eye className="w-5 h-5" />
              First-Person Club Room Preview
            </h1>
            <p className="text-xs text-emerald-100/70 mt-0.5">
              Generated 9:16 themed rooms · Opponents-only POV · Zero fake chair circle · Calm natural motion.
            </p>
          </div>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Theme & Test Controls */}
        <div className="lg:col-span-5 space-y-4">
          <div className="bg-[#150E0A] border border-[#EED27E]/30 rounded-2xl p-4 space-y-3">
            <h2 className="text-xs font-extrabold tracking-wider uppercase text-[#EED27E]">
              1. Switch Generated Room Theme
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
                        src={room.imageUrl}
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
            <h2 className="text-xs font-extrabold tracking-wider uppercase text-[#EED27E]">
              2. Preview Opponent in Real Chair
            </h2>
            <div className="grid grid-cols-4 gap-2">
              {dealerChoices.map((d) => {
                const active = dealerImage === d.src;
                return (
                  <button
                    key={d.label}
                    type="button"
                    onClick={() => setDealerImage(d.src)}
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
            <h2 className="text-xs font-extrabold tracking-wider uppercase text-[#EED27E]">
              3. Test Flashable Result Pop-Up
            </h2>
            <div className="grid grid-cols-3 gap-2">
              <button
                type="button"
                onClick={() => triggerFlash('win', `YOU WIN! +${ante * 2}`, 'Flush beats Pair')}
                className="py-2 px-2 rounded-xl bg-emerald-800/80 hover:bg-emerald-700 border border-[#EED27E]/60 text-[11px] font-bold text-[#FFF3C4] cursor-pointer flex items-center justify-center gap-1"
              >
                <Trophy className="w-3.5 h-3.5" />
                Win
              </button>
              <button
                type="button"
                onClick={() => triggerFlash('loss', `DEALER WINS · -${ante}`, 'Q-High beats 9-High')}
                className="py-2 px-2 rounded-xl bg-rose-900/80 hover:bg-rose-800 border border-rose-400/50 text-[11px] font-bold text-rose-100 cursor-pointer flex items-center justify-center gap-1"
              >
                <XCircle className="w-3.5 h-3.5" />
                Loss
              </button>
              <button
                type="button"
                onClick={() => triggerFlash('no_qualify', 'NO QUALIFY', `Ante +${ante} paid`)}
                className="py-2 px-2 rounded-xl bg-amber-900/80 hover:bg-amber-800 border border-amber-400/55 text-[11px] font-bold text-amber-100 cursor-pointer flex items-center justify-center gap-1"
              >
                <AlertTriangle className="w-3.5 h-3.5" />
                Push
              </button>
            </div>
          </div>
        </div>

        {/* Live 9:16 Phone Preview with Generated Room Scene */}
        <div className="lg:col-span-7 flex justify-center">
          <div className="w-[378px] max-w-full rounded-[40px] border-[7px] border-[#261D17] shadow-[0_32px_70px_rgba(0,0,0,0.85)] overflow-hidden relative flex flex-col" style={{height: '760px'}}>
            {/* Full-bleed Generated 9:16 Club Room Scene */}
            <img
              src={activeRoom.imageUrl}
              alt={activeRoom.label}
              className="absolute inset-0 w-full h-full object-cover select-none pointer-events-none"
            />
            {/* Top & Bottom subtle readability scrims */}
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-0"
              style={{
                background:
                  'linear-gradient(180deg, rgba(0,0,0,0.58) 0%, rgba(0,0,0,0) 14%, rgba(0,0,0,0) 84%, rgba(0,0,0,0.68) 100%)',
              }}
            />

            {/* Top Header */}
            <div className="relative z-20 flex items-center justify-between px-4 pt-3.5 pb-1">
              <div className="flex items-center gap-2">
                <span className="w-7 h-7 rounded-full bg-black/40 border border-white/20 flex items-center justify-center text-white/90">
                  <ArrowLeft className="w-3.5 h-3.5" />
                </span>
                <div>
                  <div className="text-[13px] font-extrabold text-[#F3D785] leading-tight drop-shadow">
                    3-Card Poker
                  </div>
                  <div className="text-[9.5px] text-white/80 leading-tight drop-shadow">
                    {activeRoom.label} · Dealer Qualifies Q+
                  </div>
                </div>
              </div>
              <button
                type="button"
                onClick={handleDeal}
                className="px-2.5 py-1 rounded-lg bg-[#1A110B]/85 border border-[#EED27E]/50 text-[10px] font-bold text-[#EED27E] flex items-center gap-1 cursor-pointer hover:bg-[#2A1B12]"
              >
                <RotateCcw className="w-3 h-3" />
                Deal
              </button>
            </div>

            {/* Opponent / Dealer seated naturally inside the REAL painted armchair — ZERO circle! */}
            <div className="relative z-20 flex flex-col items-center mt-14 pointer-events-none">
              <img
                src={dealerImage}
                alt="Dealer"
                className="w-[116px] h-[116px] object-contain object-bottom drop-shadow-[0_8px_14px_rgba(0,0,0,0.6)] pov-motion-calm"
              />
              <div className="flex items-center gap-1.5 px-3 py-0.5 rounded-full bg-gradient-to-b from-[#2A1910]/95 to-[#120A06]/95 border border-[#EED27E]/65 shadow-lg -mt-2 whitespace-nowrap">
                <span className="text-[10px] font-bold text-[#F7E5A8]">Dealer</span>
                <span className="text-[8.5px] font-extrabold px-1.5 py-[1px] rounded bg-[#0F5132] text-[#86EFAC] border border-[#34D399]/40">
                  Q+ Qual
                </span>
              </div>
            </div>

            {/* Playfield centered strictly inside the painted curved wood rail & cupholders */}
            <div className="relative z-20 flex-1 flex flex-col items-center justify-between px-7 pt-8 pb-4 min-h-0">
              {/* Dealer Hand (subtle 3D perspective lying flat on the tilted felt) */}
              <div className="flex flex-col items-center gap-1.5">
                <div className="text-[10.5px] font-bold text-white/95 drop-shadow">
                  Dealer {phase === 'showdown' ? `(${dealerEval.label})` : '(Hidden)'}
                </div>
                <div
                  className="flex items-center justify-center gap-2"
                  style={{transform: 'perspective(540px) rotateX(16deg)'}}
                >
                  {dealerCards.map((c, idx) => (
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

              {/* Flashable Floating Win / Loss Pop-Up */}
              <div className="relative z-30 h-12 w-full flex items-center justify-center">
                <AnimatePresence mode="wait">
                  {flashMsg && (
                    <motion.div
                      key={flashMsg.id}
                      initial={{opacity: 0, scale: 0.72, y: 8}}
                      animate={{opacity: 1, scale: 1, y: 0}}
                      exit={{opacity: 0, scale: 0.9, y: -6}}
                      transition={{type: 'spring', stiffness: 460, damping: 26}}
                      className={`px-4 py-1.5 rounded-2xl border shadow-[0_12px_30px_rgba(0,0,0,0.72)] backdrop-blur-md flex items-center gap-2 ${
                        flashMsg.outcome === 'win'
                          ? 'bg-gradient-to-r from-[#064E3B]/95 via-[#0F766E]/95 to-[#064E3B]/95 border-[#F3D785] text-[#FFF3C4]'
                          : flashMsg.outcome === 'loss'
                            ? 'bg-gradient-to-r from-[#450A0A]/95 via-[#7F1D1D]/95 to-[#450A0A]/95 border-[#FB7185]/85 text-rose-50'
                            : 'bg-gradient-to-r from-[#451A03]/95 via-[#78350F]/95 to-[#451A03]/95 border-[#FBBF24] text-amber-50'
                      }`}
                    >
                      <Sparkles className="w-3.5 h-3.5 shrink-0" />
                      <div className="text-center leading-tight">
                        <div className="text-[11.5px] font-black tracking-wide whitespace-nowrap">
                          {flashMsg.title}
                        </div>
                        <div className="text-[9px] font-medium opacity-90 whitespace-nowrap">
                          {flashMsg.detail}
                        </div>
                      </div>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>

              {/* Player Hand (upright & crisp closest to your eyes!) */}
              <div className="flex flex-col items-center gap-1.5">
                <div className="text-[10.5px] font-extrabold text-[#F3D785] drop-shadow">
                  Your Hand ({playerEval.label})
                </div>
                <div className="flex items-center justify-center gap-2">
                  {playerCards.map((c, idx) => (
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

              {/* Ante Chips & Actions */}
              <div className="flex flex-col items-center gap-2.5 w-full">
                <div className="flex items-center gap-2 px-2.5 py-1.5 rounded-full border border-[#EED27E]/35 bg-black/25 backdrop-blur-xs">
                  {[25, 50, 100].map((amt) => (
                    <ClayChip
                      key={amt}
                      amount={amt}
                      selected={ante === amt}
                      disabled={phase === 'decision'}
                      onClick={() => setAnte(amt)}
                    />
                  ))}
                </div>

                <div className="flex items-center justify-center gap-2.5 w-full">
                  {phase === 'decision' ? (
                    <>
                      <button
                        type="button"
                        onClick={handlePlay}
                        className="px-6 py-2 rounded-full bg-gradient-to-b from-[#34D399] to-[#059669] text-[#052E16] text-xs font-black shadow-lg cursor-pointer hover:brightness-110"
                      >
                        Play (+{ante})
                      </button>
                      <button
                        type="button"
                        onClick={handleFold}
                        className="px-6 py-2 rounded-full bg-black/50 border border-white/30 text-white text-xs font-bold cursor-pointer hover:bg-black/65"
                      >
                        Fold
                      </button>
                    </>
                  ) : (
                    <button
                      type="button"
                      onClick={handleDeal}
                      className="px-7 py-2 rounded-full bg-gradient-to-b from-[#F7E5A8] to-[#C9A44C] text-[#1A1204] text-xs font-black shadow-lg cursor-pointer hover:brightness-110"
                    >
                      Deal 3 Cards
                    </button>
                  )}
                </div>
              </div>
            </div>

            {/* Clean Opponents-Only Bottom Bar — ZERO standing player character */}
            <div className="relative z-20 px-4 pb-4 pt-1">
              <div className="w-full px-3.5 py-2 rounded-xl bg-[#0B1C15]/88 border border-[#EED27E]/45 backdrop-blur-sm flex items-center justify-between text-[10.5px] shadow-lg">
                <span className="font-bold text-[#F3D785]">Ante {ante} · Play Matches Ante</span>
                <span className="font-black text-white tabular-nums">₹2,450</span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
