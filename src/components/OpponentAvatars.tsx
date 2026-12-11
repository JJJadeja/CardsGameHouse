import {AnimatePresence, motion} from 'motion/react';
import type {AIDifficulty, OpponentId} from '../types/game';

import type {ToonMood} from './AnimatedToonCharacter';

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
    id: 'felix',
    name: 'Felix',
    role: 'Clubhouse Cat',
    difficulty: 'casual',
    styleNote: 'Relaxed pace, playful leads, forgiving openings.',
    accentColor: '#F43F5E',
    banter: ['Purr-fect draw!', 'Let us keep this fun.', 'Oh, neat trump!'],
  },
  {
    id: 'byte',
    name: 'Byte',
    role: 'Tactical Bot',
    difficulty: 'tactical',
    styleNote: 'Tracks played honours, defends leads, balanced tempo.',
    accentColor: '#38BDF8',
    banter: ['Odds calculated.', 'Clean follow play!', 'Watch that trump!'],
  },
  {
    id: 'squawk',
    name: 'Capt. Squawk',
    role: 'Trickster Parrot',
    difficulty: 'tactical',
    styleNote: 'Unpredictable wild pivots and bold under-leads.',
    accentColor: '#F59E0B',
    banter: ['Surprise suit!', 'Arr, bold lead!', 'All hands on deck!'],
  },
  {
    id: 'hoot',
    name: 'Prof. Hoot',
    role: 'Grandmaster Owl',
    difficulty: 'grandmaster',
    styleNote: 'Card-counts voids, hoards late trumps, sharp endgames.',
    accentColor: '#C9A44C',
    banter: ['Counted every Spade.', 'Classic squeeze!', 'Careful now...'],
  },
];

export function OpponentSvg({
  id,
  mood = 'idle',
  className = 'w-20 h-20',
}: {
  id: OpponentId;
  mood?: ToonMood;
  className?: string;
}) {
  if (id === 'felix') {
    return (
      <svg viewBox="0 0 120 128" className={className} aria-hidden="true">
        <defs>
          <linearGradient id="felixVest" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#BE123C" />
            <stop offset="100%" stopColor="#6D0824" />
          </linearGradient>
        </defs>
        {/* Shoulders & Casino Waistcoat */}
        <path
          d="M18 124 C20 92, 34 84, 60 84 C86 84, 100 92, 102 124 Z"
          fill="url(#felixVest)"
          stroke="#F7DF8D"
          strokeWidth="2.5"
        />
        <polygon points="46,85 60,104 74,85" fill="#FFFDF7" />
        {/* Ruby Bowtie */}
        <polygon points="48,88 60,94 48,100" fill="#FB7185" stroke="#881337" strokeWidth="1.5" />
        <polygon points="72,88 60,94 72,100" fill="#FB7185" stroke="#881337" strokeWidth="1.5" />
        <circle cx="60" cy="94" r="3.5" fill="#FDE68A" />
        {/* Head & Ears (perked on happy, flattened on shock) */}
        <g transform={mood === 'shock' ? 'translate(0,3)' : ''}>
          <polygon points="30,44 26,14 48,30" fill="#1F2937" stroke="#F7DF8D" strokeWidth="2.2" />
          <polygon points="32,39 30,22 44,32" fill="#FDA4AF" />
          <polygon points="90,44 94,14 72,30" fill="#1F2937" stroke="#F7DF8D" strokeWidth="2.2" />
          <polygon points="88,39 90,22 76,32" fill="#FDA4AF" />
        </g>
        <circle cx="60" cy="56" r="30" fill="#273244" stroke="#F7DF8D" strokeWidth="2.5" />
        <ellipse cx="60" cy="64" rx="18" ry="14" fill="#F8FAFC" />

        {/* Felix Eyes by Mood */}
        {mood === 'happy' ? (
          <>
            <path d="M41 51 Q48 43 55 51" stroke="#10B981" strokeWidth="3.2" fill="none" strokeLinecap="round" />
            <path d="M65 51 Q72 43 79 51" stroke="#10B981" strokeWidth="3.2" fill="none" strokeLinecap="round" />
            <circle cx="40" cy="58" r="3.5" fill="#FDA4AF" opacity="0.65" />
            <circle cx="80" cy="58" r="3.5" fill="#FDA4AF" opacity="0.65" />
          </>
        ) : mood === 'shock' ? (
          <>
            <circle cx="48" cy="49" r="7.5" fill="#FEF08A" stroke="#0F172A" strokeWidth="1.5" />
            <circle cx="72" cy="49" r="7.5" fill="#FEF08A" stroke="#0F172A" strokeWidth="1.5" />
            <circle cx="48" cy="49" r="2.2" fill="#0F172A" />
            <circle cx="72" cy="49" r="2.2" fill="#0F172A" />
          </>
        ) : mood === 'think' ? (
          <>
            <circle cx="48" cy="50" r="6" fill="#10B981" />
            <circle cx="72" cy="50" r="6" fill="#10B981" />
            <circle cx="50.5" cy="48" r="2.8" fill="#0F172A" />
            <circle cx="74.5" cy="48" r="2.8" fill="#0F172A" />
            <line x1="41" y1="42" x2="54" y2="44" stroke="#F7DF8D" strokeWidth="2" strokeLinecap="round" />
            <line x1="66" y1="44" x2="79" y2="41" stroke="#F7DF8D" strokeWidth="2" strokeLinecap="round" />
          </>
        ) : (
          <>
            <circle cx="48" cy="50" r="6" fill="#10B981" />
            <circle cx="72" cy="50" r="6" fill="#10B981" />
            <circle cx="48" cy="50" r="2.8" fill="#0F172A" />
            <circle cx="72" cy="50" r="2.8" fill="#0F172A" />
            <circle cx="49.5" cy="48.5" r="1.3" fill="#FFFFFF" />
            <circle cx="73.5" cy="48.5" r="1.3" fill="#FFFFFF" />
          </>
        )}

        <polygon points="56,59 64,59 60,64" fill="#FB7185" />
        {/* Felix Mouth by Mood */}
        {mood === 'shock' ? (
          <ellipse cx="60" cy="70" rx="4.5" ry="5.5" fill="#9F1239" stroke="#1E293B" strokeWidth="1.6" />
        ) : mood === 'happy' ? (
          <path d="M50 66 Q60 76 70 66 Z" fill="#FB7185" stroke="#1E293B" strokeWidth="1.8" />
        ) : mood === 'think' ? (
          <path d="M54 68 Q60 66 66 69" stroke="#1E293B" strokeWidth="2" fill="none" strokeLinecap="round" />
        ) : (
          <path d="M52 67 Q56 71 60 66 Q64 71 68 67" stroke="#1E293B" strokeWidth="2" fill="none" strokeLinecap="round" />
        )}

        {/* Whiskers (raised on shock) */}
        <line x1="25" y1={mood === 'shock' ? '56' : '60'} x2="42" y2="62" stroke="#CBD5E1" strokeWidth="1.6" strokeLinecap="round" />
        <line x1="25" y1="67" x2="42" y2="66" stroke="#CBD5E1" strokeWidth="1.6" strokeLinecap="round" />
        <line x1="95" y1={mood === 'shock' ? '56' : '60'} x2="78" y2="62" stroke="#CBD5E1" strokeWidth="1.6" strokeLinecap="round" />
        <line x1="95" y1="67" x2="78" y2="66" stroke="#CBD5E1" strokeWidth="1.6" strokeLinecap="round" />

        {/* Fanned Playing Cards Held in Paw */}
        <g transform="translate(78, 88) rotate(10)">
          <rect x="0" y="0" width="22" height="30" rx="4" fill="#FFFFFF" stroke="#0F172A" strokeWidth="1.8" />
          <text x="5" y="12" fontSize="9" fontWeight="bold" fill="#DC2626">♥</text>
          <rect x="8" y="2" width="22" height="30" rx="4" fill="#FFFFFF" stroke="#0F172A" strokeWidth="1.8" />
          <text x="14" y="15" fontSize="10" fontWeight="bold" fill="#0F172A">A♠</text>
        </g>
      </svg>
    );
  }

  if (id === 'byte') {
    const visorAccent =
      mood === 'shock' ? '#FB7185' : mood === 'happy' ? '#FDE047' : mood === 'think' ? '#A7F3D0' : '#38BDF8';
    return (
      <svg viewBox="0 0 120 128" className={className} aria-hidden="true">
        <defs>
          <linearGradient id="byteArmor" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#64748B" />
            <stop offset="100%" stopColor="#334155" />
          </linearGradient>
        </defs>
        <path
          d="M18 124 C22 92, 34 84, 60 84 C86 84, 98 92, 102 124 Z"
          fill="#1E293B"
          stroke="#F7DF8D"
          strokeWidth="2.5"
        />
        <rect x="44" y="92" width="32" height="18" rx="6" fill="#0F172A" stroke={visorAccent} strokeWidth="1.8" />
        <circle cx="60" cy="101" r="4" fill={visorAccent} />
        {/* Antenna */}
        <line x1="60" y1="8" x2="60" y2="24" stroke="#F7DF8D" strokeWidth="3.5" />
        <circle cx="60" cy="9" r="5.5" fill={visorAccent} stroke="#FFFFFF" strokeWidth="1.5" />
        {/* Bot Head */}
        <rect x="26" y="24" width="68" height="58" rx="16" fill="url(#byteArmor)" stroke="#F7DF8D" strokeWidth="2.6" />
        <rect x="34" y="34" width="52" height="30" rx="9" fill="#09111E" stroke={visorAccent} strokeWidth="1.8" />

        {/* Byte LED Visor Face by Mood */}
        {mood === 'happy' ? (
          <>
            <path d="M40 49 Q47 41 54 49" stroke={visorAccent} strokeWidth="3" fill="none" strokeLinecap="round" />
            <path d="M66 49 Q73 41 80 49" stroke={visorAccent} strokeWidth="3" fill="none" strokeLinecap="round" />
            <path d="M46 56 Q60 64 74 56" stroke={visorAccent} strokeWidth="2.8" fill="none" strokeLinecap="round" />
          </>
        ) : mood === 'shock' ? (
          <>
            <text x="43" y="53" fontSize="14" fontWeight="bold" fill={visorAccent}>!</text>
            <text x="56" y="53" fontSize="13" fontWeight="bold" fill="#FFFFFF">?</text>
            <text x="69" y="53" fontSize="14" fontWeight="bold" fill={visorAccent}>!</text>
            <polyline points="44,59 50,56 56,60 62,56 68,60 75,57" stroke={visorAccent} strokeWidth="2" fill="none" />
          </>
        ) : mood === 'think' ? (
          <>
            <circle cx="45" cy="48" r="3.5" fill={visorAccent} />
            <circle cx="60" cy="48" r="3.5" fill={visorAccent} />
            <circle cx="75" cy="48" r="3.5" fill={visorAccent} />
            <line x1="47" y1="57" x2="73" y2="57" stroke={visorAccent} strokeWidth="2.4" strokeLinecap="round" />
          </>
        ) : (
          <>
            <circle cx="47" cy="48" r="5.5" fill="#38BDF8" />
            <circle cx="73" cy="48" r="5.5" fill="#38BDF8" />
            <circle cx="48.5" cy="46.5" r="1.8" fill="#E0F2FE" />
            <circle cx="74.5" cy="46.5" r="1.8" fill="#E0F2FE" />
            <path d="M47 57 Q60 63 73 57" stroke="#38BDF8" strokeWidth="2.6" fill="none" strokeLinecap="round" />
          </>
        )}

        {/* Ear Bolts */}
        <rect x="19" y="44" width="7" height="16" rx="3" fill="#EED27E" />
        <rect x="94" y="44" width="7" height="16" rx="3" fill="#EED27E" />
        <g transform="translate(80, 86) rotate(12)">
          <rect x="0" y="0" width="24" height="32" rx="4" fill="#FFFFFF" stroke={visorAccent} strokeWidth="2" />
          <text x="5" y="15" fontSize="11" fontWeight="bold" fill="#0F172A">K♦</text>
        </g>
      </svg>
    );
  }

  if (id === 'squawk') {
    return (
      <svg viewBox="0 0 120 128" className={className} aria-hidden="true">
        <path
          d="M16 124 C20 90, 34 82, 60 82 C86 82, 100 90, 104 124 Z"
          fill="#1E293B"
          stroke="#F7DF8D"
          strokeWidth="2.5"
        />
        <ellipse cx="26" cy="92" rx="10" ry="5" fill="#F59E0B" stroke="#FEF08A" strokeWidth="1.5" />
        <ellipse cx="94" cy="92" rx="10" ry="5" fill="#F59E0B" stroke="#FEF08A" strokeWidth="1.5" />
        <polygon points="48,84 60,108 72,84" fill="#F8FAFC" />
        <circle cx="60" cy="56" r="28" fill="#DC2626" stroke="#F7DF8D" strokeWidth="2.5" />

        {/* Eye Patches */}
        <circle cx="48" cy="52" r={mood === 'shock' ? 10 : 9} fill="#FFFDF7" />
        <circle cx="72" cy="52" r={mood === 'shock' ? 10 : 9} fill="#FFFDF7" />
        {mood === 'happy' ? (
          <>
            <path d="M42 53 Q48 46 54 53" stroke="#0F172A" strokeWidth="2.6" fill="none" strokeLinecap="round" />
            <path d="M66 53 Q72 46 78 53" stroke="#0F172A" strokeWidth="2.6" fill="none" strokeLinecap="round" />
          </>
        ) : mood === 'think' ? (
          <>
            <line x1="42" y1="51" x2="54" y2="51" stroke="#0F172A" strokeWidth="2.5" strokeLinecap="round" />
            <circle cx="74" cy="50" r="3.5" fill="#0F172A" />
          </>
        ) : mood === 'shock' ? (
          <>
            <circle cx="48" cy="52" r="2.2" fill="#0F172A" />
            <circle cx="72" cy="52" r="2.2" fill="#0F172A" />
          </>
        ) : (
          <>
            <circle cx="48" cy="52" r="4" fill="#0F172A" />
            <circle cx="72" cy="52" r="4" fill="#0F172A" />
            <circle cx="49.5" cy="50.5" r="1.4" fill="#FFFFFF" />
            <circle cx="73.5" cy="50.5" r="1.4" fill="#FFFFFF" />
          </>
        )}

        {/* Pirate Hat (tilts on shock/happy) */}
        <g transform={mood === 'shock' ? 'rotate(-8 60 32)' : mood === 'happy' ? 'rotate(4 60 32)' : ''}>
          <path d="M22 40 Q60 10 98 40 Q78 32 60 35 Q42 32 22 40 Z" fill="#0F172A" stroke="#F7DF8D" strokeWidth="2.4" />
          <circle cx="60" cy="24" r="5" fill="#FDE047" />
        </g>

        {/* Beak */}
        {mood === 'shock' ? (
          <>
            <path d="M51 59 Q60 51 69 59 L60 72 Z" fill="#F59E0B" stroke="#78350F" strokeWidth="2" />
            <ellipse cx="60" cy="70" rx="5.5" ry="6" fill="#7F1D1D" stroke="#F59E0B" strokeWidth="1.5" />
          </>
        ) : (
          <path d="M51 60 Q60 52 69 60 L60 76 Z" fill="#F59E0B" stroke="#78350F" strokeWidth="2" />
        )}

        <g transform="translate(80, 88) rotate(8)">
          <rect x="0" y="0" width="23" height="31" rx="4" fill="#FFFFFF" stroke="#0F172A" strokeWidth="1.8" />
          <text x="5" y="15" fontSize="11" fontWeight="bold" fill="#DC2626">Q♥</text>
        </g>
      </svg>
    );
  }

  return (
    <svg viewBox="0 0 120 128" className={className} aria-hidden="true">
      <path
        d="M16 124 C20 90, 34 82, 60 82 C86 82, 100 90, 104 124 Z"
        fill="#064E3B"
        stroke="#F7DF8D"
        strokeWidth="2.5"
      />
      <polygon points="48,84 60,104 72,84" fill="#FEF3C7" />
      <rect x="56" y="88" width="8" height="22" rx="3" fill="#B45309" />
      <circle cx="60" cy="56" r="29" fill="#78350F" stroke="#F7DF8D" strokeWidth="2.5" />
      <path d="M30 34 Q46 22 60 32 Q74 22 90 34" stroke="#EED27E" strokeWidth="4" fill="none" strokeLinecap="round" />

      {/* Spectacles (crooked on shock) */}
      <g transform={mood === 'shock' ? 'rotate(-7 60 52)' : ''}>
        <circle cx="47" cy="52" r="11" fill="#FEF3C7" stroke="#EED27E" strokeWidth="2.5" />
        <circle cx="73" cy="52" r="11" fill="#FEF3C7" stroke="#EED27E" strokeWidth="2.5" />
        <line x1="58" y1="52" x2="62" y2="52" stroke="#EED27E" strokeWidth="2.6" />
        {mood === 'happy' ? (
          <>
            <path d="M41 53 Q47 46 53 53" stroke="#0F172A" strokeWidth="2.6" fill="none" strokeLinecap="round" />
            <path d="M67 53 Q73 46 79 53" stroke="#0F172A" strokeWidth="2.6" fill="none" strokeLinecap="round" />
          </>
        ) : mood === 'think' ? (
          <>
            <circle cx="49" cy="50" r="4" fill="#0F172A" />
            <circle cx="75" cy="50" r="4" fill="#0F172A" />
          </>
        ) : mood === 'shock' ? (
          <>
            <circle cx="47" cy="52" r="2.2" fill="#0F172A" />
            <circle cx="73" cy="52" r="2.2" fill="#0F172A" />
          </>
        ) : (
          <>
            <circle cx="47" cy="52" r="4.5" fill="#0F172A" />
            <circle cx="73" cy="52" r="4.5" fill="#0F172A" />
            <circle cx="48.5" cy="50.5" r="1.5" fill="#FFFFFF" />
            <circle cx="74.5" cy="50.5" r="1.5" fill="#FFFFFF" />
          </>
        )}
      </g>

      {mood === 'shock' ? (
        <ellipse cx="60" cy="68" rx="5" ry="5.5" fill="#7F1D1D" stroke="#F59E0B" strokeWidth="1.6" />
      ) : (
        <polygon points="54,61 66,61 60,72" fill="#F59E0B" stroke="#451A03" strokeWidth="1.6" />
      )}

      <g transform="translate(80, 88) rotate(10)">
        <rect x="0" y="0" width="23" height="31" rx="4" fill="#FFFFFF" stroke="#0F172A" strokeWidth="1.8" />
        <text x="5" y="15" fontSize="11" fontWeight="bold" fill="#0F172A">A♠</text>
      </g>
    </svg>
  );
}

export function AnimatedOpponentAvatar({
  id,
  className = 'w-16 h-16',
  isActiveTurn = false,
  mood = 'idle',
  index = 0,
}: {
  id: OpponentId;
  className?: string;
  isActiveTurn?: boolean;
  mood?: ToonMood;
  index?: number;
}) {
  const effectiveMood: ToonMood = mood !== 'idle' ? mood : isActiveTurn ? 'think' : 'idle';
  const anim =
    effectiveMood === 'happy'
      ? {y: [0, -8, 0, -4, 0], rotate: [0, -3.5, 3.5, 0], scale: [1, 1.07, 1]}
      : effectiveMood === 'shock'
        ? {x: [-3.5, 3.5, -2.5, 2.5, 0], y: [0, -4, 0], scale: [1, 1.08, 0.97, 1]}
        : effectiveMood === 'think'
          ? {y: [0, -4, 0], rotate: [-2.5, 2.5, -2.5], scale: [1, 1.04, 1]}
          : {y: [0, -3, 0], rotate: [0, 1.1, 0, -1.1, 0]};

  return (
    <motion.div
      animate={anim}
      transition={{
        duration: effectiveMood === 'shock' ? 0.65 : isActiveTurn || effectiveMood === 'happy' ? 1.25 : 2.7,
        delay: (index % 4) * 0.2,
        repeat: Infinity,
        ease: 'easeInOut',
      }}
      className={`inline-flex items-center justify-center rounded-2xl transition-shadow ${
        isActiveTurn ? 'drop-shadow-[0_0_14px_rgba(238,210,126,0.65)]' : ''
      }`}
    >
      <OpponentSvg id={id} mood={effectiveMood} className={className} />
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
  const fanStack = Math.min(3, Math.max(0, miniCardCount ?? 0));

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
          className={`${svgClass} drop-shadow-[0_10px_14px_rgba(0,0,0,0.68)]`}
        />
        {fanStack > 0 && (
          <div
            aria-hidden="true"
            className="pointer-events-none absolute -right-2 bottom-1 flex items-center"
          >
            {Array.from({length: fanStack}).map((_, i) => (
              <span
                key={i}
                style={{
                  transform: `rotate(${(i - (fanStack - 1) / 2) * 12}deg)`,
                  marginLeft: i === 0 ? 0 : -6,
                }}
                className="w-3 h-4.5 rounded-[3px] bg-[#0B462B] border border-[#EED27E]/80 shadow-xs inline-block"
              />
            ))}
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
