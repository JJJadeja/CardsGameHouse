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
  {id: 'card_kid', name: 'JJ', role: 'Master of Every Game', expressionStyle: 'Layered blinking 2D rig'},
  {id: 'fouji', name: 'Exmen', role: 'Retired Army Veteran', expressionStyle: 'Layered blinking 2D rig'},
  {id: 'kano', name: 'Kano', role: 'Data Master', expressionStyle: 'Layered blinking 2D rig'},
  {id: 'vm', name: 'VM', role: 'The Landlord', expressionStyle: 'Layered blinking 2D rig'},
  {id: 'munnabhai', name: 'Munnabhai', role: 'Bank Accountant · Mindi Master', expressionStyle: 'Layered blinking 2D rig'},
  {id: 'jesal', name: 'Jesal', role: 'Building Contractor', expressionStyle: 'Animated bust portrait'},
  {id: 'byte', name: 'Byte', role: 'Tactical Bot', expressionStyle: 'Layered blinking visor rig'},
];

export const PLAYER_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/card_kid/card_kid_clean.png',
  happy: '/assets/card_kid/card_kid_clean.png',
  think: '/assets/card_kid/card_kid_clean.png',
  shock: '/assets/card_kid/card_kid_clean.png',
};

export const FOUJI_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/fouji/fouji_clean.png',
  happy: '/assets/fouji/fouji_clean.png',
  think: '/assets/fouji/fouji_clean.png',
  shock: '/assets/fouji/fouji_clean.png',
};

export const KANO_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/kano/kano_clean.png',
  happy: '/assets/kano/kano_clean.png',
  think: '/assets/kano/kano_clean.png',
  shock: '/assets/kano/kano_clean.png',
};

export const VM_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/vm/vm_clean.png',
  happy: '/assets/vm/vm_clean.png',
  think: '/assets/vm/vm_clean.png',
  shock: '/assets/vm/vm_clean.png',
};

export const MUNNABHAI_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/munnabhai/munnabhai_clean.png',
  happy: '/assets/munnabhai/munnabhai_clean.png',
  think: '/assets/munnabhai/munnabhai_clean.png',
  shock: '/assets/munnabhai/munnabhai_clean.png',
};

export const JESAL_TOON_ASSETS: Record<ToonMood, string> = {
  idle: '/assets/jesal/jesal_clean.png?v=2',
  happy: '/assets/jesal/jesal_clean.png?v=2',
  think: '/assets/jesal/jesal_clean.png?v=2',
  shock: '/assets/jesal/jesal_clean.png?v=2',
};

export const BYTE_CLEAN_ASSET = '/assets/robot/robot_seat_clean.png';

export type RigCharacterId = 'card_kid' | 'fouji' | 'kano' | 'byte' | 'vm' | 'munnabhai';

export interface CharacterRigSpec {
  displayName: string;
  body: string;
  head: string;
  blink: string;
  pivotOrigin: string;
  idleRot: [number, number, number];
  turnRot: [number, number, number];
  idleDur: number;
  turnDur: number;
  staggerMs: number;
  hasGlassesGlint?: boolean;
  hasVisorGlint?: boolean;
}

export const CHARACTER_RIG_SPECS: Record<RigCharacterId, CharacterRigSpec> = {
  card_kid: {
    displayName: 'JJ',
    body: '/assets/card_kid/card_kid_rig_body.png',
    head: '/assets/card_kid/card_kid_rig_head.png',
    blink: '/assets/card_kid/card_kid_rig_blink.png',
    pivotOrigin: '50% 48.8%',
    idleRot: [-1.9, 2.0, -1.9],
    turnRot: [-2.8, 2.6, -2.8],
    idleDur: 4.0,
    turnDur: 2.3,
    staggerMs: 300,
  },
  fouji: {
    displayName: 'Exmen',
    body: '/assets/fouji/fouji_rig_body.png',
    head: '/assets/fouji/fouji_rig_head.png',
    blink: '/assets/fouji/fouji_rig_blink.png',
    pivotOrigin: '50% 43.8%',
    idleRot: [-1.7, 1.7, -1.7],
    turnRot: [-2.6, 2.4, -2.6],
    idleDur: 4.4,
    turnDur: 2.4,
    staggerMs: 950,
  },
  kano: {
    displayName: 'Kano',
    body: '/assets/kano/kano_rig_body.png',
    head: '/assets/kano/kano_rig_head.png',
    blink: '/assets/kano/kano_rig_blink.png',
    pivotOrigin: '54.3% 46.9%',
    idleRot: [-2.0, 2.1, -2.0],
    turnRot: [-2.9, 2.8, -2.9],
    idleDur: 3.9,
    turnDur: 2.2,
    staggerMs: 1600,
  },
  byte: {
    displayName: 'Byte',
    body: '/assets/robot/robot_rig_body.png',
    head: '/assets/robot/robot_rig_head.png',
    blink: '/assets/robot/robot_rig_blink.png',
    pivotOrigin: '50% 38.7%',
    idleRot: [-1.5, 1.5, -1.5],
    turnRot: [-2.3, 2.3, -2.3],
    idleDur: 3.6,
    turnDur: 2.0,
    staggerMs: 2200,
    hasVisorGlint: true,
  },
  vm: {
    displayName: 'VM',
    body: '/assets/vm/vm_rig_body.png',
    head: '/assets/vm/vm_rig_head.png',
    blink: '/assets/vm/vm_rig_blink.png',
    pivotOrigin: '50% 49.2%',
    idleRot: [-2.0, 2.2, -2.0],
    turnRot: [-2.8, 1.9, -2.8],
    idleDur: 4.2,
    turnDur: 2.4,
    staggerMs: 1200,
    hasGlassesGlint: true,
  },
  munnabhai: {
    displayName: 'Munnabhai',
    body: '/assets/munnabhai/munnabhai_rig_body.png',
    head: '/assets/munnabhai/munnabhai_rig_head.png',
    blink: '/assets/munnabhai/munnabhai_rig_blink.png',
    pivotOrigin: '48.0% 60.2%',
    idleRot: [-1.7, 1.8, -1.7],
    turnRot: [-2.5, 2.5, -2.5],
    idleDur: 4.1,
    turnDur: 2.3,
    staggerMs: 1850,
  },
};

export const VM_RIG_ASSETS = {
  body: CHARACTER_RIG_SPECS.vm.body,
  head: CHARACTER_RIG_SPECS.vm.head,
  blink: CHARACTER_RIG_SPECS.vm.blink,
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
    const rigUrls = Object.values(CHARACTER_RIG_SPECS).flatMap((s) => [s.body, s.head, s.blink]);
    Array.from(
      new Set<string>([
        ...(Object.values(PLAYER_TOON_ASSETS) as string[]),
        ...(Object.values(FOUJI_TOON_ASSETS) as string[]),
        ...(Object.values(KANO_TOON_ASSETS) as string[]),
        ...(Object.values(VM_TOON_ASSETS) as string[]),
        ...(Object.values(MUNNABHAI_TOON_ASSETS) as string[]),
        ...(Object.values(JESAL_TOON_ASSETS) as string[]),
        ...rigUrls,
        BYTE_CLEAN_ASSET,
      ]),
    ).forEach((src) => {
      const img = new Image();
      img.src = src;
    });
  }, []);
}

function useNaturalBlink(initialDelayMs = 0): boolean {
  const [blinking, setBlinking] = useState(false);

  useEffect(() => {
    let cancelled = false;
    let timer: ReturnType<typeof setTimeout> | undefined;

    const schedule = () => {
      const waitMs = 2300 + Math.random() * 2700;
      timer = setTimeout(() => {
        if (cancelled) return;
        setBlinking(true);
        timer = setTimeout(() => {
          if (cancelled) return;
          setBlinking(false);
          if (Math.random() < 0.25) {
            timer = setTimeout(() => {
              if (cancelled) return;
              setBlinking(true);
              timer = setTimeout(() => {
                if (cancelled) return;
                setBlinking(false);
                schedule();
              }, 115);
            }, 130);
          } else {
            schedule();
          }
        }, 125);
      }, waitMs);
    };

    timer = setTimeout(schedule, initialDelayMs);
    return () => {
      cancelled = true;
      if (timer) clearTimeout(timer);
    };
  }, [initialDelayMs]);

  return blinking;
}

export function CharacterPuppetRig({
  id,
  activeTurn = false,
  mood = 'idle',
  className = '',
}: {
  id: RigCharacterId | 'jesal';
  activeTurn?: boolean;
  mood?: ToonMood;
  className?: string;
}) {
  const spec = id === 'jesal' ? null : CHARACTER_RIG_SPECS[id];
  const blinking = useNaturalBlink(spec?.staggerMs ?? 1500);

  if (!spec) {
    const bustRot =
      mood === 'happy'
        ? [-2.6, 2.8, -2.6]
        : mood === 'shock'
          ? [-2.0, 2.0, -2.0]
          : mood === 'think' || activeTurn
            ? [-2.1, 2.1, -2.1]
            : [-1.1, 1.2, -1.1];
    const bustDur = mood === 'happy' ? 1.05 : mood === 'shock' ? 0.55 : activeTurn ? 2.1 : 3.8;
    const bustBob = mood === 'happy' ? -3.0 : mood === 'shock' ? -2.2 : activeTurn ? -2.0 : -1.2;

    return (
      <div
        className={`relative w-full h-full select-none drop-shadow-[0_4px_8px_rgba(0,0,0,0.55)] ${className}`}
      >
        <motion.img
          src={JESAL_TOON_ASSETS[mood]}
          alt="Jesal animated character"
          draggable={false}
          referrerPolicy="no-referrer"
          style={{transformOrigin: '50% 96%'}}
          animate={{
            scaleY: [1, mood === 'happy' ? 1.032 : 1.022, 1],
            scaleX: [1, 0.995, 1],
            rotate: bustRot,
            y: [0, bustBob, 0],
          }}
          transition={{duration: bustDur, repeat: Infinity, ease: 'easeInOut'}}
          className="absolute inset-0 w-full h-full object-contain object-bottom pointer-events-none"
        />
      </div>
    );
  }

  const showBlink = blinking && mood !== 'shock';
  const headRot =
    mood === 'happy'
      ? ([spec.turnRot[0] * 1.15, spec.turnRot[1] * 1.15, spec.turnRot[0] * 1.15] as [number, number, number])
      : mood === 'shock'
        ? ([-1.4, 1.4, -1.4] as [number, number, number])
        : mood === 'think' || activeTurn
          ? spec.turnRot
          : spec.idleRot;
  const headDur =
    mood === 'happy' ? 1.1 : mood === 'shock' ? 0.55 : mood === 'think' || activeTurn ? spec.turnDur : spec.idleDur;
  const headBob = mood === 'happy' ? -3.0 : mood === 'shock' ? -2.2 : activeTurn ? -2.2 : -1.5;

  return (
    <div
      className={`relative w-full h-full select-none drop-shadow-[0_4px_8px_rgba(0,0,0,0.55)] ${className}`}
    >
      {/* Layer 1: Clean card-free torso, shoulders & neck cap (bottom-anchored breathing) */}
      <motion.img
        src={spec.body}
        alt=""
        aria-hidden="true"
        draggable={false}
        referrerPolicy="no-referrer"
        style={{transformOrigin: '50% 100%'}}
        animate={{
          scaleY: [1, mood === 'happy' ? 1.03 : 1.022, 1],
          scaleX: [1, 0.996, 1],
        }}
        transition={{
          duration: mood === 'happy' ? 1.25 : mood === 'shock' ? 0.9 : 3.1,
          repeat: Infinity,
          ease: 'easeInOut',
        }}
        className="absolute inset-0 w-full h-full object-contain object-bottom pointer-events-none"
      />

      {/* Layer 2: Independent neck-pivoted head + staggered eyelid/visor blink + optional lens/visor glint */}
      <motion.div
        style={{transformOrigin: spec.pivotOrigin}}
        animate={{rotate: headRot, y: [0, headBob, 0]}}
        transition={{duration: headDur, repeat: Infinity, ease: 'easeInOut'}}
        className="absolute inset-0 w-full h-full pointer-events-none"
      >
        <img
          src={spec.head}
          alt={`${spec.displayName} animated character`}
          draggable={false}
          referrerPolicy="no-referrer"
          className="absolute inset-0 w-full h-full object-contain object-bottom"
        />
        <img
          src={spec.blink}
          alt=""
          aria-hidden="true"
          draggable={false}
          referrerPolicy="no-referrer"
          className={`absolute inset-0 w-full h-full object-contain object-bottom transition-opacity duration-75 ${
            showBlink ? 'opacity-100' : 'opacity-0'
          }`}
        />
        {spec.hasGlassesGlint && (
          <>
            <div
              aria-hidden="true"
              className="absolute overflow-hidden rounded-[3px]"
              style={{left: '35.9%', top: '23.8%', width: '12.5%', height: '7.8%'}}
            >
              <motion.div
                animate={{x: ['-160%', '240%'], opacity: [0, 0.65, 0]}}
                transition={{duration: 1.1, repeat: Infinity, repeatDelay: 4.1, ease: 'easeInOut'}}
                className="w-2/3 h-full -skew-x-25 bg-gradient-to-r from-transparent via-white/75 to-transparent"
              />
            </div>
            <div
              aria-hidden="true"
              className="absolute overflow-hidden rounded-[3px]"
              style={{left: '51.6%', top: '23.8%', width: '12.5%', height: '7.8%'}}
            >
              <motion.div
                animate={{x: ['-160%', '240%'], opacity: [0, 0.65, 0]}}
                transition={{
                  duration: 1.1,
                  repeat: Infinity,
                  repeatDelay: 4.1,
                  delay: 0.08,
                  ease: 'easeInOut',
                }}
                className="w-2/3 h-full -skew-x-25 bg-gradient-to-r from-transparent via-white/75 to-transparent"
              />
            </div>
          </>
        )}
        {spec.hasVisorGlint && (
          <div
            aria-hidden="true"
            className="absolute overflow-hidden rounded-[12px]"
            style={{left: '36.5%', top: '19.5%', width: '27.0%', height: '12.5%'}}
          >
            <motion.div
              animate={{x: ['-140%', '260%'], opacity: [0, 0.5, 0]}}
              transition={{duration: 1.1, repeat: Infinity, repeatDelay: 4.1, ease: 'easeInOut'}}
              className="w-1/3 h-full -skew-x-22 bg-gradient-to-r from-transparent via-[#67E8F9]/70 to-transparent"
            />
          </div>
        )}
      </motion.div>
    </div>
  );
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
    characterId === 'card_kid' ||
    characterId === 'fouji' ||
    characterId === 'kano' ||
    characterId === 'vm' ||
    characterId === 'munnabhai' ||
    characterId === 'jesal';
  const heroSpriteSrc =
    characterId === 'fouji'
      ? FOUJI_TOON_ASSETS[mood]
      : characterId === 'kano'
        ? KANO_TOON_ASSETS[mood]
        : characterId === 'vm'
          ? VM_TOON_ASSETS[mood]
          : characterId === 'munnabhai'
            ? MUNNABHAI_TOON_ASSETS[mood]
            : characterId === 'jesal'
              ? JESAL_TOON_ASSETS[mood]
              : PLAYER_TOON_ASSETS[mood];
  const heroDisplayName =
    characterId === 'fouji'
      ? 'Exmen'
      : characterId === 'kano'
        ? 'Kano'
        : characterId === 'vm'
          ? 'VM'
          : characterId === 'munnabhai'
            ? 'Munnabhai'
            : characterId === 'jesal'
              ? 'Jesal'
              : 'JJ';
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
          animate={
            isCustomHeroSprite && !failed
              ? {scaleY: 1, scaleX: 1, rotate: 0, x: 0}
              : motionAnim
          }
          transition={
            isCustomHeroSprite && !failed
              ? {duration: 0.2, ease: 'easeOut'}
              : motionTransition
          }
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
          ) : !failed ? (
            <CharacterPuppetRig
              id={characterId as RigCharacterId}
              activeTurn={activeTurn}
              mood={mood}
            />
          ) : (
            <div className="w-20 h-20 flex items-center justify-center text-[#EED27E] font-display font-bold text-3xl drop-shadow">
              ♠
            </div>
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
      alt="JJ"
      draggable={false}
      referrerPolicy="no-referrer"
      className={`${className} object-cover object-top select-none`}
    />
  );
}

export function FoujiPortraitThumb({className = 'w-8 h-8'}: {className?: string}) {
  return (
    <img
      src={FOUJI_TOON_ASSETS.idle}
      alt="Exmen"
      draggable={false}
      referrerPolicy="no-referrer"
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
      referrerPolicy="no-referrer"
      className={`${className} object-cover object-top select-none`}
    />
  );
}

export function VmPortraitThumb({className = 'w-8 h-8'}: {className?: string}) {
  return (
    <img
      src={VM_TOON_ASSETS.idle}
      alt="VM"
      draggable={false}
      referrerPolicy="no-referrer"
      className={`${className} object-cover object-top select-none`}
    />
  );
}

export function MunnabhaiPortraitThumb({className = 'w-8 h-8'}: {className?: string}) {
  return (
    <img
      src={MUNNABHAI_TOON_ASSETS.idle}
      alt="Munnabhai"
      draggable={false}
      referrerPolicy="no-referrer"
      className={`${className} object-cover object-top select-none`}
    />
  );
}

export function JesalPortraitThumb({className = 'w-8 h-8'}: {className?: string}) {
  return (
    <img
      src={JESAL_TOON_ASSETS.idle}
      alt="Jesal"
      draggable={false}
      referrerPolicy="no-referrer"
      className={`${className} object-cover object-top select-none`}
    />
  );
}
