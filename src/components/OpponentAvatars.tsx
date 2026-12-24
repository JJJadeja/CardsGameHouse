import {AnimatePresence, motion} from 'motion/react';
import type {AIDifficulty, OpponentId} from '../types/game';

import {CharacterPuppetRig, type ToonMood} from './AnimatedToonCharacter';

export interface ToonOpponent {
  id: OpponentId;
  name: string;
  role: string;
  difficulty: AIDifficulty;
  styleNote: string;
  accentColor: string;
  banter: string[];
}

export const TOON_OPPONENTS: ToonOpponent[] = [
  {
    id: 'byte',
    name: 'Byte',
    role: 'Tactical Bot',
    difficulty: 'tactical',
    styleNote: 'Tracks played honours, defends leads, balanced tempo.',
    accentColor: '#38BDF8',
    banter: ['Odds calculated.', 'Clean follow play!', 'Watch that trump!'],
  },
];

export function OpponentSvg({
  mood = 'idle',
  className = 'w-20 h-20',
  useSeatedPose = false,
}: {
  id?: OpponentId;
  mood?: ToonMood;
  className?: string;
  useSeatedPose?: boolean;
}) {
  const spriteSrc = useSeatedPose
    ? '/assets/robot/robot_seat_clean.png'
    : mood === 'happy'
      ? '/assets/robot/robot_head_happy.png'
      : mood === 'think'
        ? '/assets/robot/robot_head_think.png'
        : mood === 'shock'
          ? '/assets/robot/robot_head_shock.png'
          : '/assets/robot/robot_head_idle.png';
  return (
    <img
      src={spriteSrc}
      alt="Byte"
      draggable={false}
      referrerPolicy="no-referrer"
      className={`${className} object-contain object-bottom select-none`}
    />
  );
}

export function AnimatedOpponentAvatar({
  id,
  className = 'w-16 h-16',
  isActiveTurn = false,
  mood = 'idle',
  index = 0,
  useSeatedPose = false,
}: {
  id: OpponentId;
  className?: string;
  isActiveTurn?: boolean;
  mood?: ToonMood;
  index?: number;
  useSeatedPose?: boolean;
}) {
  const effectiveMood: ToonMood = mood !== 'idle' ? mood : isActiveTurn ? 'think' : 'idle';
  const anim =
    effectiveMood === 'happy'
      ? {scaleY: [1, 1.045, 0.99, 1.03, 1], rotate: [0, -2.5, 2.5, 0]}
      : effectiveMood === 'shock'
        ? {x: [-3, 3, -2, 2, 0], scaleY: [1, 1.04, 0.97, 1]}
        : effectiveMood === 'think'
          ? {rotate: [-1.8, 1.8, -1.8], scaleY: [1, 1.015, 1]}
          : {scaleY: [1, 1.015, 1], rotate: [0, 0.9, 0, -0.9, 0]};

  if (id === 'byte' && useSeatedPose) {
    return (
      <div
        className={`inline-flex shrink-0 origin-bottom items-end justify-center rounded-2xl transition-shadow ${className} ${
          isActiveTurn ? 'drop-shadow-[0_0_12px_rgba(238,210,126,0.55)]' : ''
        }`}
      >
        <CharacterPuppetRig id="byte" activeTurn={isActiveTurn} mood={effectiveMood} />
      </div>
    );
  }

  return (
    <motion.div
      animate={anim}
      transition={{
        duration: effectiveMood === 'shock' ? 0.65 : isActiveTurn || effectiveMood === 'happy' ? 1.25 : 2.9,
        delay: (index % 4) * 0.2,
        repeat: Infinity,
        ease: 'easeInOut',
      }}
      className={`inline-flex shrink-0 origin-bottom items-end justify-center rounded-2xl transition-shadow ${
        isActiveTurn ? 'drop-shadow-[0_0_12px_rgba(238,210,126,0.55)]' : ''
      }`}
    >
      <OpponentSvg id={id} mood={effectiveMood} className={className} useSeatedPose={useSeatedPose} />
    </motion.div>
  );
}

export function OpponentStandee({
  opponent,
  mood = 'idle',
  size = 'md',
  isActiveTurn = false,
  speechBubble,
  miniCardCount,
  index = 0,
}: {
  opponent: ToonOpponent;
  mood?: ToonMood;
  size?: 'sm' | 'md';
  isActiveTurn?: boolean;
  speechBubble?: string | null;
  miniCardCount?: number;
  index?: number;
}) {
  const boxClass = size === 'sm' ? 'w-16 h-16 sm:w-20 sm:h-20' : 'w-22 h-22 sm:w-26 sm:h-26';
  const svgClass = size === 'sm' ? 'w-16 h-16 sm:w-20 sm:h-20' : 'w-22 h-22 sm:w-26 sm:h-26';
  const resolvedMood: ToonMood = mood !== 'idle' ? mood : isActiveTurn ? 'think' : 'idle';
  const fanStack = Math.min(5, Math.max(0, miniCardCount ?? 0));

  return (
    <div className="relative inline-flex flex-col items-center select-none">
      <AnimatePresence>
        {speechBubble && (
          <motion.div
            key={speechBubble}
            initial={{opacity: 0, y: 8, scale: 0.9}}
            animate={{opacity: 1, y: 0, scale: 1}}
            exit={{opacity: 0, y: 4, scale: 0.92}}
            transition={{duration: 0.18}}
            className="pointer-events-none absolute -top-6 left-1/2 -translate-x-1/2 z-30 whitespace-nowrap rounded-xl bg-[#FFFDF5] border-2 border-[#C9A44C] px-2.5 py-0.5 text-[10.5px] font-bold text-[#1A1306] shadow-lg"
          >
            {speechBubble}
            <span
              aria-hidden="true"
              className="absolute -bottom-1.5 left-1/2 -translate-x-1/2 w-2.5 h-2.5 rotate-45 bg-[#FFFDF5] border-r-2 border-b-2 border-[#C9A44C]"
            />
          </motion.div>
        )}
      </AnimatePresence>

      {/* Frameless Rival Character Sprite with Soft Radial Spotlight & Mini Card Fan */}
      <div className={`relative ${boxClass} flex items-end justify-center`}>
        <div
          aria-hidden="true"
          style={{
            background:
              resolvedMood === 'shock'
                ? 'radial-gradient(circle at 50% 52%, rgba(251, 113, 133, 0.38) 0%, transparent 70%)'
                : resolvedMood === 'happy'
                  ? 'radial-gradient(circle at 50% 52%, rgba(250, 204, 21, 0.40) 0%, transparent 70%)'
                  : isActiveTurn
                    ? 'radial-gradient(circle at 50% 52%, rgba(253, 224, 71, 0.38) 0%, transparent 70%)'
                    : 'radial-gradient(circle at 50% 52%, rgba(238, 210, 126, 0.14) 0%, transparent 70%)',
          }}
          className="pointer-events-none absolute inset-0 scale-110"
        />
        <AnimatedOpponentAvatar
          id={opponent.id}
          isActiveTurn={isActiveTurn}
          mood={resolvedMood}
          index={index}
          useSeatedPose={true}
          className={`${svgClass} drop-shadow-[0_10px_14px_rgba(0,0,0,0.68)]`}
        />
        {fanStack > 0 && (
          <div
            aria-label={`${miniCardCount} cards`}
            className="pointer-events-none absolute -right-2 bottom-1 flex items-end"
          >
            {Array.from({length: fanStack}).map((_, i) => {
              const isFront = i === fanStack - 1;
              return (
                <span
                  key={i}
                  style={{
                    transform: `rotate(${(i - (fanStack - 1) / 2) * 10}deg)`,
                    marginLeft: i === 0 ? 0 : -8,
                  }}
                  className={`inline-flex items-center justify-center w-4 h-5.5 rounded-[3px] border shadow-xs ${
                    isFront
                      ? isActiveTurn
                        ? 'bg-[#0E5E3A] border-[#FFF1A8] text-[#FFF8DC]'
                        : 'bg-[#0B462B] border-[#EED27E]/90 text-[#FFF8DC]'
                      : 'bg-[#07311E] border-[#EED27E]/75'
                  }`}
                >
                  {isFront && (
                    <span className="text-[8.5px] font-black leading-none">{miniCardCount}</span>
                  )}
                </span>
              );
            })}
          </div>
        )}
      </div>

      <div
        className={`-mt-2 z-10 max-w-[120px] px-2.5 py-0.5 rounded-md border shadow-[0_4px_10px_rgba(0,0,0,0.5)] text-center ${
          isActiveTurn
            ? 'bg-gradient-to-b from-[#FFF1B0] to-[#D4A843] border-white text-[#1D1304]'
            : 'bg-gradient-to-b from-[#EED27E] to-[#9E7827] border-[#FFF8D6]/80 text-[#1D1304]'
        }`}
      >
        <span className="block text-[10px] sm:text-[11px] font-display font-extrabold tracking-wide truncate uppercase">
          {opponent.name}
        </span>
      </div>
    </div>
  );
}
