import {motion} from 'motion/react';
import {useEffect, useRef, useState} from 'react';
import {SUIT_SYMBOL} from '../engine/cards';
import type {Card, CardBackStyle, CardFaceStyle} from '../types/game';

export type CardEntryDirection = 'south' | 'west' | 'north' | 'east' | 'deck';

export function getSeatEntryDirection(seatIndex: number, totalSeats = 4): CardEntryDirection {
  if (seatIndex <= 0) return 'south';
  if (totalSeats <= 2) return 'north';
  if (totalSeats === 3) return seatIndex === 1 ? 'west' : 'east';
  if (seatIndex === 1) return 'west';
  if (seatIndex >= totalSeats - 1) return 'east';
  return 'north';
}

function getEntryInitialOffset(dir?: CardEntryDirection): {
  x: number;
  y: number;
  scale: number;
  rotate: number;
} {
  switch (dir) {
    case 'south':
      return {x: 0, y: 62, scale: 0.88, rotate: -3};
    case 'west':
      return {x: -68, y: 8, scale: 0.88, rotate: -10};
    case 'east':
      return {x: 68, y: 8, scale: 0.88, rotate: 10};
    case 'north':
      return {x: 0, y: -62, scale: 0.88, rotate: 4};
    case 'deck':
      return {x: -14, y: -38, scale: 0.84, rotate: -6};
    default:
      return {x: 0, y: -26, scale: 0.9, rotate: -2};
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
  muted?: boolean;
  stackHeader?: boolean;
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


export function PlayingCard({
  card,
  faceDown = false,
  cardBack = 'emerald_filigree',
  cardFace = 'ivory',
  largeIndex = false,
  roundedCorners = 'classic',
  playable = false,
  dimmed = false,
  muted = false,
  stackHeader = false,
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
        initial={{
          opacity: 0,
          x: entryOffset.x,
          y: entryOffset.y,
          scale: entryOffset.scale,
          rotate: entryOffset.rotate,
        }}
        animate={{opacity: 1, x: 0, y: 0, scale: 1, rotate: 0}}
        whileHover={onClick ? {y: -7, scale: 1.035, rotate: -1} : undefined}
        transition={
          dealSettled
            ? {type: 'spring', stiffness: 380, damping: 28, mass: 0.7}
            : {
                type: 'spring',
                stiffness: 260,
                damping: 22,
                mass: 0.78,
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
  const isTen = card.rank === '10';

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

  const cornerRankSize =
    size === 'sm'
      ? largeIndex
        ? 'text-[17px]'
        : 'text-[15px]'
      : size === 'lg'
        ? largeIndex
          ? 'text-3xl sm:text-4xl'
          : 'text-2xl sm:text-3xl'
        : largeIndex
          ? 'text-[22px] sm:text-2xl'
          : 'text-[19px] sm:text-[21px]';

  const cornerSuitSize =
    size === 'sm'
      ? 'text-[11px]'
      : size === 'lg'
        ? 'text-lg sm:text-xl'
        : 'text-[13px] sm:text-[14px]';

  const centerSuitSize =
    size === 'sm'
      ? 'text-[30px]'
      : size === 'lg'
        ? 'text-6xl sm:text-7xl'
        : 'text-[42px] sm:text-[48px]';

  const suitTintBorder =
    cardFace === 'night_slate'
      ? isRedSuit
        ? 'border-rose-400/35 bg-rose-500/8'
        : 'border-slate-400/30 bg-slate-400/8'
      : cardFace === 'four_color'
        ? card.suit === 'hearts'
          ? 'border-red-500/30 bg-red-500/6'
          : card.suit === 'diamonds'
            ? 'border-blue-500/30 bg-blue-500/6'
            : card.suit === 'clubs'
              ? 'border-emerald-600/30 bg-emerald-600/6'
              : 'border-slate-800/25 bg-slate-900/5'
        : isRedSuit
          ? 'border-red-600/28 bg-red-600/5'
          : 'border-slate-900/22 bg-slate-900/4';

  const courtBadge =
    card.rank === 'K' ? '♛' : card.rank === 'Q' ? '♕' : card.rank === 'J' ? '✦' : null;

  const cardInner = (
    <div className="relative w-full h-full flex flex-col justify-between p-1 sm:p-1.5 overflow-hidden rounded-[inherit]">
      {/* Subtle 3D lacquer gloss sheen */}
      <div className="absolute inset-0 card-gloss-sheen pointer-events-none z-10" />

      {/* Subtle Suit-Tinted Inner Accent Border */}
      <div
        aria-hidden="true"
        className={`absolute inset-1 rounded-[7px] border pointer-events-none ${suitTintBorder}`}
      />

      {/* Top-Left Corner Index: horizontal rank + suit for stacked solitaire columns so suits never hide */}
      {stackHeader ? (
        <div
          className={`relative z-20 flex items-center justify-between leading-none font-black tabular-nums whitespace-nowrap px-0.5 pt-0.5 ${suitColor}`}
        >
          <span className={`${size === 'sm' ? 'text-[13px]' : 'text-[16px]'} ${isTen ? 'tracking-[-0.08em]' : 'tracking-[-0.02em]'}`}>
            {card.rank}
          </span>
          <span className={`${size === 'sm' ? 'text-[12px]' : 'text-[14px]'} leading-none`}>{suitSymbol}</span>
        </div>
      ) : (
        <div
          className={`relative z-20 leading-[0.88] font-black tabular-nums flex flex-col items-start pl-0.5 pt-0.5 ${suitColor}`}
        >
          <span className={`${cornerRankSize} ${isTen ? 'tracking-[-0.09em]' : 'tracking-[-0.02em]'}`}>
            {card.rank}
          </span>
          <span className={`${cornerSuitSize} leading-none mt-0.5`}>{suitSymbol}</span>
        </div>
      )}

      {/* Single Large Centered Suit Icon — Zero Multi-Pip Counting Clutter */}
      <div className="absolute inset-0 flex flex-col items-center justify-center pointer-events-none z-10 pt-2">
        {isAce && (
          <div
            aria-hidden="true"
            className={`absolute rounded-full border-2 border-[#D4A843]/55 ${
              size === 'lg' ? 'w-16 h-16' : size === 'sm' ? 'w-9 h-9' : 'w-12 h-12'
            }`}
          />
        )}
        {isCourt && courtBadge && (
          <span
            aria-hidden="true"
            className={`leading-none text-[#B8860B] dark:text-[#EED27E] -mb-0.5 drop-shadow-xs ${
              size === 'lg' ? 'text-base' : size === 'sm' ? 'text-[9px]' : 'text-xs'
            }`}
          >
            {courtBadge}
          </span>
        )}
        <span
          className={`leading-none font-bold drop-shadow-[0_1px_1px_rgba(0,0,0,0.10)] ${centerSuitSize} ${suitColor}`}
        >
          {suitSymbol}
        </span>
      </div>

      {/* Bottom-Right Inverted Enlarged Corner Index */}
      {!stackHeader && (
        <div
          className={`relative z-20 leading-[0.88] font-black tabular-nums flex flex-col items-start pl-0.5 pt-0.5 self-end rotate-180 ${suitColor}`}
        >
          <span className={`${cornerRankSize} ${isTen ? 'tracking-[-0.09em]' : 'tracking-[-0.02em]'}`}>
            {card.rank}
          </span>
          <span className={`${cornerSuitSize} leading-none mt-0.5`}>{suitSymbol}</span>
        </div>
      )}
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
        initial={{
          opacity: 0,
          x: entryOffset.x,
          y: entryOffset.y,
          scale: entryOffset.scale,
          rotate: entryOffset.rotate,
        }}
        animate={{opacity: 1, y: targetY, x: targetX, scale: isLatestPlay ? 1.04 : 1, rotate: 0}}
        transition={
          dealSettled
            ? {type: 'spring', stiffness: 380, damping: 28, mass: 0.7}
            : {
                type: 'spring',
                stiffness: 255,
                damping: 22,
                mass: 0.8,
                delay: dealDelaySec,
              }
        }
        aria-label={`${card.rank} of ${card.suit}`}
        className={`${sharedClass} ${dimmed || muted ? 'brightness-[0.84] saturate-[0.72]' : ''}`}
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
      initial={{
        opacity: 0,
        x: entryOffset.x,
        y: entryOffset.y,
        scale: entryOffset.scale,
        rotate: entryOffset.rotate,
      }}
      animate={{
        opacity: 1,
        x: targetX,
        y: targetY,
        scale: isDragging ? 1.08 : selected ? 1.045 : isLatestPlay ? 1.04 : 1,
        rotate: isDragging ? Math.max(-10, Math.min(10, dragOffset.x * 0.085)) : selected ? -1.5 : 0,
      }}
      whileHover={playable && !dimmed && !isDragging ? {y: -14, scale: 1.05, rotate: 0} : undefined}
      transition={
        isDragging
          ? {duration: 0}
          : dealSettled
            ? {type: 'spring', stiffness: 400, damping: 28, mass: 0.68}
            : {
                type: 'spring',
                stiffness: 260,
                damping: 22,
                mass: 0.78,
                delay: dealDelaySec,
              }
      }
      className={`${sharedClass} ${dimmed || muted ? 'brightness-[0.84] saturate-[0.72]' : ''}`}
    >
      {cardInner}
    </motion.div>
  );
}
