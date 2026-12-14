import {motion} from 'motion/react';
import {useEffect, useRef, useState} from 'react';
import {SUIT_SYMBOL} from '../engine/cards';
import type {Card, CardBackStyle, CardFaceStyle, Rank} from '../types/game';

export type CardEntryDirection = 'south' | 'west' | 'north' | 'east' | 'deck';

export function getSeatEntryDirection(seatIndex: number, totalSeats = 4): CardEntryDirection {
  if (seatIndex <= 0) return 'south';
  if (totalSeats <= 2) return 'north';
  if (totalSeats === 3) return seatIndex === 1 ? 'west' : 'east';
  if (seatIndex === 1) return 'west';
  if (seatIndex >= totalSeats - 1) return 'east';
  return 'north';
}

function getEntryInitialOffset(dir?: CardEntryDirection): {x: number; y: number; scale: number} {
  switch (dir) {
    case 'south':
      return {x: 0, y: 54, scale: 0.9};
    case 'west':
      return {x: -60, y: 0, scale: 0.9};
    case 'east':
      return {x: 60, y: 0, scale: 0.9};
    case 'north':
      return {x: 0, y: -54, scale: 0.9};
    case 'deck':
      return {x: 0, y: -32, scale: 0.88};
    default:
      return {x: 0, y: -28, scale: 0.92};
  }
}

interface PlayingCardProps {
  card?: Card;
  faceDown?: boolean;
  cardBack?: CardBackStyle;
  cardFace?: CardFaceStyle;
  largeIndex?: boolean;
  roundedCorners?: 'sharp' | 'classic';
  playable?: boolean;
  dimmed?: boolean;
  selected?: boolean;
  size?: 'sm' | 'md' | 'lg';
  dealIndex?: number;
  entryDirection?: CardEntryDirection;
  isLatestPlay?: boolean;
  onClick?: () => void;
  onSwipeUp?: () => void;
  onLongPress?: () => void;
  onDragStateChange?: (draggingUp: boolean) => void;
}

const BACK_IMAGE_MAP: Partial<Record<CardBackStyle, string>> = {
  emerald_filigree: '/src/assets/images/deck_back_emerald_1795874432438.jpg',
  obsidian_bauhaus: '/src/assets/images/deck_back_obsidian_1795874432762.jpg',
};

interface PipCoordinate {
  x: number;
  y: number;
  inverted?: boolean;
}

const SUIT_COUNT_BY_RANK: Partial<Record<Rank, number>> = {
  '2': 2,
  '3': 3,
  '4': 4,
  '5': 5,
  '6': 6,
  '7': 7,
  '8': 8,
  '9': 9,
  '10': 10,
};

// Traditional playing card pip coordinate grid mapped cleanly by suit count
const PIP_LAYOUTS: Record<number, PipCoordinate[]> = {
  2: [
    {x: 50, y: 20, inverted: false},
    {x: 50, y: 80, inverted: true},
  ],
  3: [
    {x: 50, y: 18, inverted: false},
    {x: 50, y: 50, inverted: false},
    {x: 50, y: 82, inverted: true},
  ],
  4: [
    {x: 28, y: 20, inverted: false},
    {x: 72, y: 20, inverted: false},
    {x: 28, y: 80, inverted: true},
    {x: 72, y: 80, inverted: true},
  ],
  5: [
    {x: 28, y: 20, inverted: false},
    {x: 72, y: 20, inverted: false},
    {x: 50, y: 50, inverted: false},
    {x: 28, y: 80, inverted: true},
    {x: 72, y: 80, inverted: true},
  ],
  6: [
    {x: 28, y: 18, inverted: false},
    {x: 72, y: 18, inverted: false},
    {x: 28, y: 50, inverted: false},
    {x: 72, y: 50, inverted: false},
    {x: 28, y: 82, inverted: true},
    {x: 72, y: 82, inverted: true},
  ],
  7: [
    {x: 28, y: 18, inverted: false},
    {x: 72, y: 18, inverted: false},
    {x: 50, y: 34, inverted: false},
    {x: 28, y: 50, inverted: false},
    {x: 72, y: 50, inverted: false},
    {x: 28, y: 82, inverted: true},
    {x: 72, y: 82, inverted: true},
  ],
  8: [
    {x: 28, y: 18, inverted: false},
    {x: 72, y: 18, inverted: false},
    {x: 50, y: 34, inverted: false},
    {x: 28, y: 50, inverted: false},
    {x: 72, y: 50, inverted: false},
    {x: 50, y: 66, inverted: true},
    {x: 28, y: 82, inverted: true},
    {x: 72, y: 82, inverted: true},
  ],
  9: [
    {x: 28, y: 16, inverted: false},
    {x: 72, y: 16, inverted: false},
    {x: 28, y: 38, inverted: false},
    {x: 72, y: 38, inverted: false},
    {x: 50, y: 50, inverted: false},
    {x: 28, y: 62, inverted: true},
    {x: 72, y: 62, inverted: true},
    {x: 28, y: 84, inverted: true},
    {x: 72, y: 84, inverted: true},
  ],
  10: [
    {x: 28, y: 16, inverted: false},
    {x: 72, y: 16, inverted: false},
    {x: 50, y: 27, inverted: false},
    {x: 28, y: 38, inverted: false},
    {x: 72, y: 38, inverted: false},
    {x: 28, y: 62, inverted: true},
    {x: 72, y: 62, inverted: true},
    {x: 50, y: 73, inverted: true},
    {x: 28, y: 84, inverted: true},
    {x: 72, y: 84, inverted: true},
  ],
};

function getPipLayoutForRank(rank: Rank): PipCoordinate[] | null {
  const count = SUIT_COUNT_BY_RANK[rank];
  if (!count) return null;
  const layout = PIP_LAYOUTS[count];
  if (layout && layout.length === count) return layout;
  return Array.from({length: count}, (_, idx) => ({
    x: idx % 2 === 0 ? 35 : 65,
    y: 18 + Math.round((idx / Math.max(1, count - 1)) * 64),
    inverted: idx >= Math.ceil(count / 2),
  }));
}

function CourtArtwork({
  rank,
  suitSymbol,
  isRed,
  isDarkFace,
}: {
  rank: Rank;
  suitSymbol: string;
  isRed: boolean;
  isDarkFace: boolean;
}) {
  const crownFill = isRed ? '#DC2626' : isDarkFace ? '#F1F5F9' : '#0F172A';
  const tunicHex = isRed ? '#B91C1C' : '#1E3A8A';
  const accentGold = '#D4A843';
  const royalBg = isDarkFace
    ? 'bg-gradient-to-b from-amber-500/15 via-slate-800/45 to-amber-500/15 border-amber-400/50'
    : 'bg-gradient-to-b from-amber-100/85 via-amber-50/45 to-amber-100/85 border-amber-600/50';

  const emblemSvg =
    rank === 'K' ? (
      <svg viewBox="0 0 40 24" className="w-7 h-4 shrink-0 drop-shadow-xs" aria-hidden="true">
        <path
          d="M4 20 L6 8 L14 14 L20 3 L26 14 L34 8 L36 20 Z"
          fill={accentGold}
          stroke={crownFill}
          strokeWidth="1.5"
          strokeLinejoin="round"
        />
        <circle cx="20" cy="3" r="2.2" fill={crownFill} />
        <circle cx="20" cy="14" r="2" fill={tunicHex} />
        <circle cx="6" cy="8" r="1.4" fill={accentGold} />
        <circle cx="34" cy="8" r="1.4" fill={accentGold} />
      </svg>
    ) : rank === 'Q' ? (
      <svg viewBox="0 0 40 24" className="w-7 h-4 shrink-0 drop-shadow-xs" aria-hidden="true">
        <path
          d="M6 20 Q10 10 15 14 L20 4 L25 14 Q30 10 34 20 Z"
          fill="#FDE68A"
          stroke={crownFill}
          strokeWidth="1.4"
          strokeLinejoin="round"
        />
        <circle cx="20" cy="4" r="2.2" fill={tunicHex} />
        <circle cx="11" cy="12" r="1.6" fill={tunicHex} />
        <circle cx="29" cy="12" r="1.6" fill={tunicHex} />
      </svg>
    ) : (
      <svg viewBox="0 0 40 24" className="w-7 h-4 shrink-0 drop-shadow-xs" aria-hidden="true">
        <path
          d="M11 4 H29 L27 14 L20 21 L13 14 Z"
          fill={tunicHex}
          stroke={accentGold}
          strokeWidth="1.6"
          strokeLinejoin="round"
        />
        <path d="M20 7 V17 M15 11 H25" stroke="#FDE68A" strokeWidth="1.5" strokeLinecap="round" />
      </svg>
    );

  return (
    <div
      className={`w-full h-full rounded-[5px] border ${royalBg} flex flex-col items-center justify-between py-1 px-0.5 relative overflow-hidden shadow-inner`}
    >
      {/* Diagonal royal tunic sash */}
      <span
        aria-hidden="true"
        style={{backgroundColor: tunicHex}}
        className="pointer-events-none absolute -inset-x-4 top-1/2 -translate-y-1/2 h-4 -rotate-25 opacity-15"
      />
      {/* Fine filigree corner ticks */}
      <span className="absolute top-0.5 left-0.5 w-1.5 h-1.5 border-t border-l border-amber-500/75" />
      <span className="absolute top-0.5 right-0.5 w-1.5 h-1.5 border-t border-r border-amber-500/75" />
      <span className="absolute bottom-0.5 left-0.5 w-1.5 h-1.5 border-b border-l border-amber-500/75" />
      <span className="absolute bottom-0.5 right-0.5 w-1.5 h-1.5 border-b border-r border-amber-500/75" />

      {emblemSvg}

      <div className="relative z-10 flex items-center gap-0.5 leading-none px-1.5 py-0.5 rounded bg-white/75 dark:bg-black/35 border border-amber-500/40 shadow-xs">
        <span className="font-display font-extrabold text-sm sm:text-base drop-shadow-xs" style={{color: crownFill}}>
          {rank}
        </span>
        <span className="text-xs sm:text-sm drop-shadow-xs" style={{color: crownFill}}>
          {suitSymbol}
        </span>
      </div>

      <div className="rotate-180 opacity-85">{emblemSvg}</div>
    </div>
  );
}

export function PlayingCard({
  card,
  faceDown = false,
  cardBack = 'emerald_filigree',
  cardFace = 'ivory',
  largeIndex = false,
  roundedCorners = 'classic',
  playable = false,
  dimmed = false,
  selected = false,
  size = 'md',
  dealIndex = 0,
  entryDirection,
  isLatestPlay = false,
  onClick,
  onSwipeUp,
  onLongPress,
  onDragStateChange,
}: PlayingCardProps) {
  const [imgError, setImgError] = useState(false);
  const [dragOffset, setDragOffset] = useState<{x: number; y: number}>({x: 0, y: 0});
  const [isDragging, setIsDragging] = useState(false);
  const [dealSettled, setDealSettled] = useState(false);

  const pressStartRef = useRef<{x: number; y: number; time: number} | null>(null);
  const holdTimerRef = useRef<number | null>(null);
  const holdTriggeredRef = useRef(false);
  const movedRef = useRef(false);

  const dealDelaySec = Math.min(dealIndex * 0.055, 0.72);
  const entryOffset = getEntryInitialOffset(entryDirection);

  useEffect(() => {
    const settleMs = Math.round(dealDelaySec * 1000) + 460;
    const t = window.setTimeout(() => setDealSettled(true), settleMs);
    return () => window.clearTimeout(t);
  }, [dealDelaySec]);

  const clearHoldTimer = () => {
    if (holdTimerRef.current !== null) {
      window.clearTimeout(holdTimerRef.current);
      holdTimerRef.current = null;
    }
  };

  const dimensions =
    size === 'sm'
      ? 'w-14 h-20'
      : size === 'lg'
        ? 'w-24 h-36 sm:w-28 sm:h-40'
        : 'w-18 h-26 sm:w-20 sm:h-28';

  const radius = roundedCorners === 'sharp' ? 'rounded-md' : 'rounded-xl';

  if (faceDown || !card) {
    const backImg = BACK_IMAGE_MAP[cardBack];
    const fallbackBg =
      cardBack === 'crimson_arch'
        ? 'bg-[#7F1D1D] border-[#FDE68A]/60'
        : cardBack === 'linen_minimal'
          ? 'bg-[#E7E5E4] border-slate-400'
          : cardBack === 'obsidian_bauhaus'
            ? 'bg-[#1E293B] border-amber-200/45'
            : 'bg-[#0F5132] border-amber-200/55';

    return (
      <motion.div
        initial={{opacity: 0, x: entryOffset.x, y: entryOffset.y, scale: entryOffset.scale}}
        animate={{opacity: 1, x: 0, y: 0, scale: 1}}
        whileHover={onClick ? {y: -8, scale: 1.04} : undefined}
        transition={
          dealSettled
            ? {duration: 0.16, ease: [0.16, 1, 0.3, 1]}
            : {
                duration: entryDirection ? 0.42 : 0.36,
                ease: [0.16, 1, 0.3, 1],
                delay: dealDelaySec,
              }
        }
        onClick={onClick}
        className={`${dimensions} ${radius} relative overflow-hidden border card-3d-back select-none shrink-0 ${fallbackBg} ${onClick ? 'cursor-pointer' : ''} ${isLatestPlay ? 'ring-2 ring-[#EED27E] shadow-[0_0_18px_rgba(238,210,126,0.45)]' : ''}`}
      >
        {backImg && !imgError ? (
          <img
            src={backImg}
            alt="Card back design"
            referrerPolicy="no-referrer"
            onError={() => setImgError(true)}
            className="w-full h-full object-cover"
          />
        ) : (
          <div className="w-full h-full p-1 flex items-center justify-center relative">
            <div
              className={`w-full h-full border ${
                cardBack === 'linen_minimal' ? 'border-slate-500/55' : 'border-amber-200/65'
              } rounded-md flex items-center justify-center relative overflow-hidden`}
            >
              <svg
                viewBox="0 0 60 88"
                className="absolute inset-0 w-full h-full opacity-35"
                aria-hidden="true"
              >
                <defs>
                  <pattern id="backLattice" width="12" height="12" patternUnits="userSpaceOnUse">
                    <path
                      d="M6 0 L12 6 L6 12 L0 6 Z"
                      fill="none"
                      stroke={cardBack === 'linen_minimal' ? '#475569' : '#EED27E'}
                      strokeWidth="0.9"
                    />
                  </pattern>
                </defs>
                <rect width="60" height="88" fill="url(#backLattice)" />
              </svg>
              <div
                className={`relative z-10 w-7 h-7 rounded-full border flex items-center justify-center ${
                  cardBack === 'linen_minimal'
                    ? 'bg-slate-200/85 border-slate-500/65 text-slate-700'
                    : 'bg-black/45 border-amber-200/80 text-amber-200'
                }`}
              >
                <span className="text-sm font-display drop-shadow-xs">♠</span>
              </div>
            </div>
          </div>
        )}
        <div className="absolute inset-0 card-gloss-sheen pointer-events-none" />
        <div className="absolute inset-0.5 rounded-[inherit] border border-white/25 pointer-events-none" />
      </motion.div>
    );
  }

  const getSuitColor = () => {
    if (cardFace === 'night_slate') {
      if (card.suit === 'hearts' || card.suit === 'diamonds') return 'text-rose-400';
      return 'text-slate-100';
    }
    if (cardFace === 'four_color') {
      if (card.suit === 'hearts') return 'text-red-600';
      if (card.suit === 'diamonds') return 'text-blue-600';
      if (card.suit === 'clubs') return 'text-emerald-700';
      return 'text-slate-900';
    }
    return card.suit === 'hearts' || card.suit === 'diamonds' ? 'text-red-600' : 'text-slate-900';
  };

  const getFaceSurface = () => {
    if (cardFace === 'night_slate') return 'bg-[#172030] border-slate-600';
    if (cardFace === 'porcelain') return 'bg-white border-slate-300';
    return 'bg-[#FDFBF5] border-stone-300';
  };

  const suitColor = getSuitColor();
  const faceSurface = getFaceSurface();
  const suitSymbol = SUIT_SYMBOL[card.suit];
  const isRedSuit = card.suit === 'hearts' || card.suit === 'diamonds';
  const isCourt = card.rank === 'J' || card.rank === 'Q' || card.rank === 'K';
  const isAce = card.rank === 'A';
  const pips = getPipLayoutForRank(card.rank);
  const pipCount = pips?.length ?? 1;

  const hasInteractive = Boolean(onClick || onSwipeUp || onLongPress);

  const handlePointerDown = (e: React.PointerEvent) => {
    if (!hasInteractive) return;
    pressStartRef.current = {x: e.clientX, y: e.clientY, time: Date.now()};
    holdTriggeredRef.current = false;
    movedRef.current = false;

    if (onLongPress) {
      clearHoldTimer();
      holdTimerRef.current = window.setTimeout(() => {
        if (!movedRef.current) {
          holdTriggeredRef.current = true;
          onLongPress();
        }
      }, 360);
    }
  };

  const handlePointerMove = (e: React.PointerEvent) => {
    if (!pressStartRef.current || !hasInteractive) return;
    const dx = e.clientX - pressStartRef.current.x;
    const dy = e.clientY - pressStartRef.current.y;
    if (Math.hypot(dx, dy) > 8) {
      movedRef.current = true;
      clearHoldTimer();
      if (onSwipeUp && playable && !dimmed) {
        setIsDragging(true);
        setDragOffset({x: dx * 0.45, y: Math.min(20, Math.max(-110, dy))});
        onDragStateChange?.(dy < -42);
      }
    }
  };

  const handlePointerEnd = () => {
    clearHoldTimer();
    const wasDragging = isDragging;
    const finalY = dragOffset.y;
    setIsDragging(false);
    setDragOffset({x: 0, y: 0});
    onDragStateChange?.(false);

    if (!pressStartRef.current) return;
    pressStartRef.current = null;

    if (holdTriggeredRef.current) {
      holdTriggeredRef.current = false;
      return;
    }

    if (wasDragging && onSwipeUp && finalY < -42 && playable && !dimmed) {
      onSwipeUp();
      return;
    }

    if (!movedRef.current && onClick && !dimmed) {
      onClick();
    }
  };

  const pipSizeClass =
    size === 'sm'
      ? pipCount <= 5
        ? 'text-[9.5px]'
        : 'text-[8px]'
      : size === 'lg'
        ? 'text-base sm:text-lg'
        : 'text-[11px] sm:text-[13px]';

  const centerBoxInset =
    size === 'sm'
      ? 'inset-y-1.5 inset-x-3'
      : size === 'lg'
        ? 'inset-y-3 inset-x-5'
        : 'inset-y-2 inset-x-3.5 sm:inset-x-4';

  const cardInner = (
    <div className="relative w-full h-full flex flex-col justify-between p-1 sm:p-1.5 overflow-hidden rounded-[inherit]">
      {/* Subtle 3D lacquer gloss sheen */}
      <div className="absolute inset-0 card-gloss-sheen pointer-events-none z-10" />

      {/* Top-Left Jumbo Corner Index (Crisp in Overlapped Hand Fans) */}
      <div className={`relative z-20 leading-[0.9] font-extrabold tracking-tight tabular-nums flex flex-col items-center w-4 sm:w-4.5 ${suitColor}`}>
        <span className={largeIndex ? 'text-[15px] sm:text-base' : 'text-[12.5px] sm:text-[13.5px]'}>
          {card.rank}
        </span>
        <span className={largeIndex ? 'text-xs sm:text-sm' : 'text-[10px] sm:text-[11px]'}>{suitSymbol}</span>
      </div>

      {/* Authentic Center Pip Field across all card sizes */}
      <div
        className={`absolute ${centerBoxInset} rounded-[6px] border ${
          cardFace === 'night_slate'
            ? 'border-amber-400/25 bg-slate-900/35'
            : 'border-amber-700/25 bg-amber-50/25'
        } pointer-events-none overflow-hidden`}
      >
        {isAce ? (
          <div className="w-full h-full flex items-center justify-center relative">
            <svg viewBox="0 0 60 80" className="absolute inset-0 w-full h-full opacity-45" aria-hidden="true">
              <circle
                cx="30"
                cy="40"
                r="20"
                fill="none"
                stroke="#D4A843"
                strokeWidth="1.2"
                strokeDasharray={card.suit === 'spades' ? 'none' : '3 2'}
              />
              <circle cx="30" cy="40" r="15.5" fill="none" stroke="#D4A843" strokeWidth="0.7" opacity="0.65" />
            </svg>
            <div
              className={`relative leading-none flex items-center justify-center ${suitColor} ${
                size === 'lg' ? 'text-5xl' : size === 'sm' ? 'text-2xl' : 'text-3xl sm:text-4xl'
              }`}
            >
              <span
                className={`absolute rounded-full blur-md opacity-25 ${
                  isRedSuit ? 'bg-rose-400' : 'bg-amber-400'
                } ${size === 'lg' ? 'w-12 h-12' : 'w-7 h-7'}`}
                aria-hidden="true"
              />
              <span className="relative drop-shadow-sm">{suitSymbol}</span>
            </div>
          </div>
        ) : isCourt ? (
          <div className="w-full h-full">
            <CourtArtwork
              rank={card.rank}
              suitSymbol={suitSymbol}
              isRed={isRedSuit}
              isDarkFace={cardFace === 'night_slate'}
            />
          </div>
        ) : pips ? (
          <div className="absolute inset-0.5" data-suit-count={pips.length}>
            {pips.map((pip, idx) => (
              <span
                key={idx}
                style={{left: `${pip.x}%`, top: `${pip.y}%`}}
                className={`absolute -translate-x-1/2 -translate-y-1/2 leading-none drop-shadow-[0_1px_0_rgba(255,255,255,0.45)] ${pipSizeClass} ${suitColor} ${
                  pip.inverted ? 'rotate-180' : ''
                }`}
              >
                {suitSymbol}
              </span>
            ))}
          </div>
        ) : (
          <div className={`w-full h-full flex items-center justify-center leading-none ${suitColor} text-base`}>
            {suitSymbol}
          </div>
        )}
      </div>

      {/* Bottom-Right Inverted Corner Index */}
      <div
        className={`relative z-20 leading-[0.9] font-extrabold tracking-tight tabular-nums flex flex-col items-center w-4 sm:w-4.5 self-end rotate-180 ${suitColor}`}
      >
        <span className={largeIndex ? 'text-[15px] sm:text-base' : 'text-[12.5px] sm:text-[13.5px]'}>
          {card.rank}
        </span>
        <span className={largeIndex ? 'text-xs sm:text-sm' : 'text-[10px] sm:text-[11px]'}>{suitSymbol}</span>
      </div>
    </div>
  );

  const isDarkSurface = cardFace === 'night_slate';
  const depthClass =
    playable && !dimmed && hasInteractive
      ? isDarkSurface
        ? 'card-3d-dark card-3d-playable-dark ring-1 ring-[#EED27E]/85 cursor-grab active:cursor-grabbing'
        : 'card-3d-light card-3d-playable-light ring-1 ring-[#EED27E]/90 cursor-grab active:cursor-grabbing'
      : dimmed
        ? isDarkSurface
          ? 'card-3d-dark cursor-not-allowed'
          : 'card-3d-light cursor-not-allowed'
        : isDarkSurface
          ? 'card-3d-dark'
          : 'card-3d-light';

  const latestRing = isLatestPlay
    ? 'ring-2 ring-[#EED27E] shadow-[0_0_20px_rgba(238,210,126,0.48)]'
    : '';
  const sharedClass = `${dimensions} ${radius} ${faceSurface} ${depthClass} ${latestRing} border relative select-none shrink-0 text-left touch-none transition-shadow`;

  const targetY = isDragging ? dragOffset.y : selected ? -16 : playable ? -5 : 0;
  const targetX = isDragging ? dragOffset.x : 0;

  if (!hasInteractive) {
    return (
      <motion.div
        initial={{opacity: 0, x: entryOffset.x, y: entryOffset.y, scale: entryOffset.scale}}
        animate={{opacity: dimmed ? 0.5 : 1, y: targetY, x: targetX, scale: isLatestPlay ? 1.04 : 1}}
        transition={
          dealSettled
            ? {duration: 0.16, ease: [0.16, 1, 0.3, 1]}
            : {
                duration: entryDirection ? 0.42 : 0.36,
                ease: [0.16, 1, 0.3, 1],
                delay: dealDelaySec,
              }
        }
        aria-label={`${card.rank} of ${card.suit}`}
        className={sharedClass}
      >
        {cardInner}
      </motion.div>
    );
  }

  return (
    <motion.div
      role="button"
      tabIndex={dimmed ? -1 : 0}
      aria-disabled={dimmed}
      aria-label={`${card.rank} of ${card.suit}`}
      onKeyDown={(e) => {
        if ((e.key === 'Enter' || e.key === ' ') && !dimmed && onClick) {
          e.preventDefault();
          onClick();
        }
      }}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerEnd}
      onPointerCancel={handlePointerEnd}
      onContextMenu={(e) => e.preventDefault()}
      initial={{opacity: 0, x: entryOffset.x, y: entryOffset.y, scale: entryOffset.scale}}
      animate={{
        opacity: dimmed ? 0.5 : 1,
        x: targetX,
        y: targetY,
        scale: isDragging ? 1.08 : selected ? 1.04 : isLatestPlay ? 1.04 : 1,
      }}
      whileHover={playable && !dimmed && !isDragging ? {y: -15, scale: 1.05} : undefined}
      transition={
        isDragging
          ? {duration: 0}
          : dealSettled
            ? {duration: 0.16, ease: [0.16, 1, 0.3, 1]}
            : {
                duration: entryDirection ? 0.42 : 0.36,
                ease: [0.16, 1, 0.3, 1],
                delay: dealDelaySec,
              }
      }
      className={sharedClass}
    >
      {cardInner}
    </motion.div>
  );
}
