import {AnimatePresence, motion} from 'motion/react';
import {useEffect, useState} from 'react';
import type {CharacterId} from '../types/game';
import {AnimatedOpponentAvatar} from './OpponentAvatars';

export type ToonMood = 'idle' | 'happy' | 'think' | 'shock';

export const CHARACTER_ROSTER: {
  id: CharacterId;
  name: string;
  role: string;
  expressionStyle: string;
}[] = [
  {id: 'card_kid', name: 'Card Kid', role: 'Clubhouse Pro', expressionStyle: '4 illustrated 2D poses'},
  {id: 'fouji', name: 'Fouji', role: 'Army Strategist', expressionStyle: '4 Indian Army 2D poses'},
  {id: 'kano', name: 'Kano', role: 'Cool Strategist', expressionStyle: '4 illustrated 2D poses'},
  {id: 'felix', name: 'Felix', role: 'Clubhouse Cat', expressionStyle: 'Smug wink & startled whiskers'},
  {id: 'byte', name: 'Byte', role: 'Tactical Bot', expressionStyle: 'LED visor ^ ^, ••• & !?!'},
  {id: 'squawk', name: 'Capt. Squawk', role: 'Trickster Parrot', expressionStyle: 'Tilted pirate hat & squawk'},
  {id: 'hoot', name: 'Prof. Hoot', role: 'Grandmaster Owl', expressionStyle: 'Wise brow & crooked specs'},
];

export const PLAYER_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/card_kid/card_kid_idle.png',
  happy: '/assets/card_kid/card_kid_happy.png',
  think: '/assets/card_kid/card_kid_think.png',
  shock: '/assets/card_kid/card_kid_shock.png',
};

export const FOUJI_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/fouji/fouji_idle.png',
  happy: '/assets/fouji/fouji_happy.png',
  think: '/assets/fouji/fouji_think.png',
  shock: '/assets/fouji/fouji_shock.png',
};

export const KANO_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/kano/kano_idle.png',
  happy: '/assets/kano/kano_happy.png',
  think: '/assets/kano/kano_think.png',
  shock: '/assets/kano/kano_shock.png',
};

export const TOON_MOOD_META: Record<
  ToonMood,
  {label: string; defaultBanter: string; auraColor: string; ribbonAccent: string}
> = {
  idle: {
    label: 'Ready',
    defaultBanter: 'Deal me in!',
    auraColor: 'rgba(238,210,126,0.28)',
    ribbonAccent: 'from-[#EED27E] via-[#D4AF37] to-[#987020]',
  },
  happy: {
    label: 'Happy',
    defaultBanter: 'What a hand!',
    auraColor: 'rgba(250,204,21,0.48)',
    ribbonAccent: 'from-[#FFF0A8] via-[#F2C94C] to-[#B78D33]',
  },
  think: {
    label: 'Thinking',
    defaultBanter: 'Hmm... my move!',
    auraColor: 'rgba(52,211,153,0.42)',
    ribbonAccent: 'from-[#A7F3D0] via-[#EED27E] to-[#8F6B21]',
  },
  shock: {
    label: 'Shocked',
    defaultBanter: 'Whoa, no way!',
    auraColor: 'rgba(251,113,133,0.45)',
    ribbonAccent: 'from-[#FECDD3] via-[#FB7185] to-[#9F1239]',
  },
};

const SPRITE_SIZE_CLASSES: Record<'sm' | 'md' | 'lg' | 'xl', string> = {
  sm: 'w-20 h-20',
  md: 'w-24 h-24 sm:w-28 sm:h-28',
  lg: 'w-32 h-32 sm:w-36 sm:h-36',
  xl: 'w-44 h-44',
};

function usePreloadedHeroSprites(): void {
  useEffect(() => {
    [
      ...(Object.values(PLAYER_TOON_ASSETS) as string[]),
      ...(Object.values(FOUJI_TOON_ASSETS) as string[]),
      ...(Object.values(KANO_TOON_ASSETS) as string[]),
    ].forEach((src) => {
      const img = new Image();
      img.src = src;
    });
  }, []);
}

interface AnimatedToonCharacterProps {
  characterId?: CharacterId;
  mood?: ToonMood;
  size?: 'sm' | 'md' | 'lg' | 'xl';
  nameplate?: string;
  activeTurn?: boolean;
  speechBubble?: string | null;
  onClick?: () => void;
  ariaLabel?: string;
  className?: string;
}

export function AnimatedToonCharacter({
  characterId = 'card_kid',
  mood = 'idle',
  size = 'md',
  nameplate,
  activeTurn = false,
  speechBubble,
  onClick,
  ariaLabel = 'Player 2D board-game character',
  className = '',
}: AnimatedToonCharacterProps) {
  usePreloadedHeroSprites();
  const [failed, setFailed] = useState(false);
  const isCustomHeroSprite =
    characterId === 'card_kid' || characterId === 'fouji' || characterId === 'kano';
  const heroSpriteSrc =
    characterId === 'fouji'
      ? FOUJI_TOON_ASSETS[mood]
      : characterId === 'kano'
        ? KANO_TOON_ASSETS[mood]
        : PLAYER_TOON_ASSETS[mood];
  const heroDisplayName =
    characterId === 'fouji' ? 'Fouji' : characterId === 'kano' ? 'Kano' : 'Card Kid';
  const meta = TOON_MOOD_META[mood];

  // Grounded posture animation anchored at the bottom seat/table edge (zero airborne Y levitation)
  const motionAnim =
    mood === 'happy'
      ? {scaleY: [1, 1.045, 0.99, 1.03, 1], scaleX: [1, 0.985, 1.015, 1], rotate: [0, -2.5, 2.5, 0]}
      : mood === 'think'
        ? {rotate: [-1.8, 1.8, -1.8], scaleY: [1, 1.015, 1]}
        : mood === 'shock'
          ? {x: [-3, 3, -2, 2, 0], scaleY: [1, 1.04, 0.97, 1.02, 1]}
          : {scaleY: [1, 1.018, 1], rotate: [0, 0.9, 0, -0.9, 0]};

  const motionTransition =
    mood === 'happy'
      ? {duration: 1.25, repeat: Infinity, ease: 'easeInOut' as const}
      : mood === 'think'
        ? {duration: 2.3, repeat: Infinity, ease: 'easeInOut' as const}
        : mood === 'shock'
          ? {duration: 0.7, repeat: Infinity, ease: 'easeInOut' as const}
          : {duration: 3.1, repeat: Infinity, ease: 'easeInOut' as const};

  const spriteContent = (
    <div className={`relative inline-flex flex-col items-center select-none ${className}`}>
      {/* Comic Speech Balloon */}
      <AnimatePresence>
        {speechBubble && (
          <motion.div
            key={speechBubble}
            initial={{opacity: 0, y: 8, scale: 0.88}}
            animate={{opacity: 1, y: 0, scale: 1}}
            exit={{opacity: 0, y: 4, scale: 0.92}}
            transition={{duration: 0.18}}
            className="pointer-events-none absolute -top-7 left-1/2 -translate-x-1/2 z-30 whitespace-nowrap rounded-xl bg-[#FFFDF5] border-2 border-[#C9A44C] px-2.5 py-1 text-[11px] font-bold text-[#1A1306] shadow-[0_6px_16px_rgba(0,0,0,0.45)]"
          >
            {speechBubble}
            <span
              aria-hidden="true"
              className="absolute -bottom-1.5 left-1/2 -translate-x-1/2 w-2.5 h-2.5 rotate-45 bg-[#FFFDF5] border-r-2 border-b-2 border-[#C9A44C]"
            />
          </motion.div>
        )}
      </AnimatePresence>

      {/* Seated Character Sprite Anchored at Bottom Edge */}
      <div className={`relative ${SPRITE_SIZE_CLASSES[size]} flex items-end justify-center`}>
        {/* Soft radial turn/mood spotlight behind shoulders */}
        <div
          aria-hidden="true"
          style={{
            background: `radial-gradient(circle at 50% 48%, ${
              activeTurn ? 'rgba(253, 224, 71, 0.34)' : meta.auraColor
            } 0%, transparent 68%)`,
          }}
          className="pointer-events-none absolute inset-0 scale-110 transition-opacity"
        />

        <motion.div
          animate={motionAnim}
          transition={motionTransition}
          className="relative w-full h-full origin-bottom flex items-end justify-center"
        >
          {!isCustomHeroSprite ? (
            <AnimatedOpponentAvatar
              id={characterId}
              mood={mood}
              isActiveTurn={activeTurn}
              useSeatedPose={true}
              className="w-full h-full drop-shadow-[0_4px_8px_rgba(0,0,0,0.55)]"
            />
          ) : (
            <AnimatePresence mode="wait">
              {!failed ? (
                <motion.img
                  key={`${characterId}-${mood}-sprite`}
                  src={heroSpriteSrc}
                  alt={`${heroDisplayName} ${meta.label} pose`}
                  draggable={false}
                  onError={() => setFailed(true)}
                  initial={{opacity: 0.45, scale: 0.94}}
                  animate={{opacity: 1, scale: 1}}
                  exit={{opacity: 0.45, scale: 0.94}}
                  transition={{duration: 0.16}}
                  className="w-full h-full object-contain object-bottom drop-shadow-[0_4px_8px_rgba(0,0,0,0.55)] select-none"
                />
              ) : (
                <div className="w-20 h-20 flex items-center justify-center text-[#EED27E] font-display font-bold text-3xl drop-shadow">
                  ♠
                </div>
              )}
            </AnimatePresence>
          )}

          {/* Happy burst star accents */}
          {mood === 'happy' && (
            <>
              <motion.svg
                aria-hidden="true"
                viewBox="0 0 24 24"
                animate={{scale: [0.8, 1.25, 0.8], rotate: [0, 22, 0]}}
                transition={{duration: 1.05, repeat: Infinity}}
                className="pointer-events-none absolute top-1 right-1 w-5 h-5 text-[#FDE047] drop-shadow"
                fill="currentColor"
              >
                <path d="M12 2l2.2 6.8L21 11l-6.8 2.2L12 20l-2.2-6.8L3 11l6.8-2.2z" />
              </motion.svg>
              <motion.svg
                aria-hidden="true"
                viewBox="0 0 24 24"
                animate={{scale: [1.1, 0.75, 1.1], rotate: [0, -18, 0]}}
                transition={{duration: 1.25, repeat: Infinity}}
                className="pointer-events-none absolute top-3 left-1 w-4 h-4 text-[#FEF08A] drop-shadow"
                fill="currentColor"
              >
                <path d="M12 2l2.2 6.8L21 11l-6.8 2.2L12 20l-2.2-6.8L3 11l6.8-2.2z" />
              </motion.svg>
            </>
          )}
        </motion.div>
      </div>

      {/* Gold Ribbon Nameplate Overlapping Character Waist */}
      {nameplate && (
        <div
          className={`-mt-2.5 z-10 max-w-[140px] px-3 py-0.5 rounded-md bg-gradient-to-b ${meta.ribbonAccent} border border-[#FFF8D6]/85 shadow-[0_4px_10px_rgba(0,0,0,0.5)] text-center`}
        >
          <span className="block text-[10px] sm:text-[11px] font-display font-extrabold tracking-wide text-[#1D1304] truncate uppercase">
            {nameplate}
          </span>
        </div>
      )}
    </div>
  );

  if (onClick) {
    return (
      <button
        type="button"
        onClick={onClick}
        aria-label={ariaLabel}
        className="cursor-pointer focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#EED27E] rounded-2xl transition-transform active:scale-95"
      >
        {spriteContent}
      </button>
    );
  }

  return spriteContent;
}

export function CardKidPortraitThumb({className = 'w-8 h-8'}: {className?: string}) {
  return (
    <img
      src={PLAYER_TOON_ASSETS.idle}
      alt="Card Kid"
      draggable={false}
      className={`${className} object-cover object-top select-none`}
    />
  );
}

export function FoujiPortraitThumb({className = 'w-8 h-8'}: {className?: string}) {
  return (
    <img
      src={FOUJI_TOON_ASSETS.idle}
      alt="Fouji"
      draggable={false}
      className={`${className} object-cover object-top select-none`}
    />
  );
}

export function KanoPortraitThumb({className = 'w-8 h-8'}: {className?: string}) {
  return (
    <img
      src={KANO_TOON_ASSETS.idle}
      alt="Kano"
      draggable={false}
      className={`${className} object-cover object-top select-none`}
    />
  );
}
